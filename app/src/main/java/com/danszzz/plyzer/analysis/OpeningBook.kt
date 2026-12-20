package com.danszzz.plyzer.analysis

import android.content.Context
import com.github.bhlangonijr.chesslib.Board
import com.github.bhlangonijr.chesslib.move.Move
import java.io.BufferedReader
import java.io.InputStreamReader
import java.util.concurrent.ConcurrentHashMap

data class Opening(
    val eco: String,
    val name: String,
    val plyCount: Int
)

/**
 * Opening book database using Lichess chess-openings TSV assets.
 */
object OpeningBook {

    const val START_EPD = "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq -"

    private val exactBookMap = ConcurrentHashMap<String, Opening>()
    private val reachableBookEpds = ConcurrentHashMap.newKeySet<String>()
    private var isInitialized = false

    /**
     * Converts a FEN string to an EPD string (first 4 fields with en passant normalized to '-').
     */
    fun toEpd(fen: String): String {
        val parts = fen.trim().split("\\s+".toRegex())
        return if (parts.size >= 4) {
            "${parts[0]} ${parts[1]} ${parts[2]} -"
        } else {
            fen.trim()
        }
    }

    /**
     * Initializes the opening database by reading asset files a.tsv to e.tsv.
     */
    @Synchronized
    fun initialize(context: Context) {
        if (isInitialized) return
        try {
            val filenames = listOf("openings/a.tsv", "openings/b.tsv", "openings/c.tsv", "openings/d.tsv", "openings/e.tsv")
            val allLines = mutableListOf<String>()
            for (filename in filenames) {
                try {
                    context.assets.open(filename).use { inputStream ->
                        val reader = BufferedReader(InputStreamReader(inputStream, Charsets.UTF_8))
                        allLines.addAll(reader.readLines())
                    }
                } catch (_: Exception) {}
            }
            loadFromTsvLines(allLines)
            isInitialized = true
        } catch (_: Exception) {}
    }

    /**
     * Loads openings from raw TSV lines, sorting shortest lines first.
     */
    fun loadFromTsvLines(lines: List<String>) {
        val parsedEntries = mutableListOf<Triple<String, String, List<String>>>()

        for (line in lines) {
            val parts = line.split("\t")
            if (parts.size < 3) continue
            val eco = parts[0].trim()
            val name = parts[1].trim()
            val movesStr = parts[2].trim()

            val sanTokens = movesStr.replace("\\d+\\.+".toRegex(), " ")
                .split("\\s+".toRegex())
                .filter { it.isNotBlank() }

            parsedEntries.add(Triple(eco, name, sanTokens))
        }

        // Rule I: Sort lines by ply count (shortest lines FIRST)
        val sortedEntries = parsedEntries.sortedBy { it.third.size }

        for ((eco, name, sanTokens) in sortedEntries) {
            parseAndIndexMoves(eco, name, sanTokens)
        }

        isInitialized = true
    }

    private fun parseAndIndexMoves(eco: String, name: String, sanTokens: List<String>) {
        val board = Board()
        val plyCount = sanTokens.size

        for ((index, san) in sanTokens.withIndex()) {
            val move = findMoveForSan(board, san) ?: break
            board.doMove(move)
            val epd = toEpd(board.fen)
            reachableBookEpds.add(epd)

            // Rule I: DO NOT overwrite an existing opening name for the same EPD!
            // Only set exact name for line ending
            if (index == sanTokens.lastIndex && !exactBookMap.containsKey(epd)) {
                exactBookMap[epd] = Opening(eco, name, plyCount)
            }
        }
    }

    private fun findMoveForSan(board: Board, san: String): Move? {
        val repo = com.danszzz.plyzer.game.GameRepository()
        val legalMoves = board.legalMoves()
        val cleanSan = san.replace("[+#?!]".toRegex(), "").trim()

        for (move in legalMoves) {
            val genSan = repo.generateSan(board, move).replace("[+#?!]".toRegex(), "").trim()
            if (genSan.equals(cleanSan, ignoreCase = true)) {
                return move
            }
        }
        return null
    }

    fun isBookMove(fenBefore: String, fenAfter: String): Boolean {
        val beforeOk = isBookPosition(fenBefore)
        val afterOk = isBookPosition(fenAfter)
        return beforeOk && afterOk
    }

    fun isBookPosition(fen: String): Boolean {
        val epd = toEpd(fen)
        return epd == START_EPD || exactBookMap.containsKey(epd) || reachableBookEpds.contains(epd)
    }

    fun getOpeningName(fenAfter: String): String? {
        val epd = toEpd(fenAfter)
        val exact = exactBookMap[epd]
        if (exact != null) {
            return "${exact.name} (${exact.eco})"
        }
        return null
    }

    fun clear() {
        exactBookMap.clear()
        reachableBookEpds.clear()
        isInitialized = false
    }
}
