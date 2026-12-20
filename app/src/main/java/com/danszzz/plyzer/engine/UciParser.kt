package com.danszzz.plyzer.engine

/**
 * Parser for UCI protocol stdout lines produced by Stockfish.
 */
object UciParser {

    fun parseLine(line: String, generationId: Long = 0L, jobId: String = "MAIN"): EngineEvent? {
        val trimmed = line.trim()
        if (trimmed.isEmpty()) return null

        return when {
            trimmed == "uciok" -> EngineEvent.UciOk
            trimmed == "readyok" -> EngineEvent.Ready(generationId, jobId)
            trimmed.startsWith("bestmove") -> parseBestMove(trimmed, generationId, jobId)
            trimmed.startsWith("info") -> parseInfoLine(trimmed, generationId, jobId)
            else -> null
        }
    }

    private fun parseBestMove(line: String, generationId: Long, jobId: String): EngineEvent.BestMove? {
        val tokens = line.split("\\s+".toRegex())
        if (tokens.size < 2) return null
        val bestMove = tokens[1]
        var ponder: String? = null
        val ponderIdx = tokens.indexOf("ponder")
        if (ponderIdx != -1 && ponderIdx + 1 < tokens.size) {
            ponder = tokens[ponderIdx + 1]
        }
        return EngineEvent.BestMove(move = bestMove, ponder = ponder, generationId = generationId, jobId = jobId)
    }

    private fun parseInfoLine(line: String, generationId: Long, jobId: String): EngineEvent.Info? {
        val tokens = line.split("\\s+".toRegex())
        if (tokens.size < 2) return null

        var depth = 0
        var seldepth = 0
        var multipv = 1
        var scoreCp: Int? = null
        var scoreMate: Int? = null
        var nodes = 0L
        var nps = 0L
        var timeMs = 0L
        val pvList = mutableListOf<String>()

        var i = 1
        while (i < tokens.size) {
            when (tokens[i]) {
                "depth" -> {
                    if (i + 1 < tokens.size) {
                        depth = tokens[i + 1].toIntOrNull() ?: depth
                        i++
                    }
                }
                "seldepth" -> {
                    if (i + 1 < tokens.size) {
                        seldepth = tokens[i + 1].toIntOrNull() ?: seldepth
                        i++
                    }
                }
                "multipv" -> {
                    if (i + 1 < tokens.size) {
                        multipv = tokens[i + 1].toIntOrNull() ?: multipv
                        i++
                    }
                }
                "score" -> {
                    if (i + 2 < tokens.size) {
                        val scoreType = tokens[i + 1]
                        val scoreVal = tokens[i + 2].toIntOrNull()
                        if (scoreVal != null) {
                            if (scoreType == "cp") {
                                scoreCp = scoreVal
                            } else if (scoreType == "mate") {
                                scoreMate = scoreVal
                            }
                        }
                        i += 2
                    }
                }
                "nodes" -> {
                    if (i + 1 < tokens.size) {
                        nodes = tokens[i + 1].toLongOrNull() ?: nodes
                        i++
                    }
                }
                "nps" -> {
                    if (i + 1 < tokens.size) {
                        nps = tokens[i + 1].toLongOrNull() ?: nps
                        i++
                    }
                }
                "time" -> {
                    if (i + 1 < tokens.size) {
                        timeMs = tokens[i + 1].toLongOrNull() ?: timeMs
                        i++
                    }
                }
                "pv" -> {
                    for (j in (i + 1) until tokens.size) {
                        val moveToken = tokens[j]
                        if (moveToken.isNotBlank()) {
                            pvList.add(moveToken)
                        }
                    }
                    break
                }
            }
            i++
        }

        val infoLine = EngineInfoLine(
            depth = depth,
            seldepth = seldepth,
            multipv = multipv,
            scoreCp = scoreCp,
            scoreMate = scoreMate,
            nodes = nodes,
            nps = nps,
            timeMs = timeMs,
            pv = pvList
        )
        return EngineEvent.Info(infoLine = infoLine, generationId = generationId, jobId = jobId)
    }
}
