package com.danszzz.plyzer.analysis

import java.util.concurrent.ConcurrentHashMap

data class PositionAnalysisResult(
    val fen: String,
    val candidateLines: List<CandidateLine>,
    val depth: Int,
    val bestMove: String?,
    val isComplete: Boolean = false
)

/**
 * Thread-safe cache storing Stockfish evaluation results keyed by normalized FEN.
 */
class AnalysisCache {

    private val cache = ConcurrentHashMap<String, PositionAnalysisResult>()

    fun get(fen: String): PositionAnalysisResult? {
        val key = OpeningBook.toEpd(fen)
        return cache[key]
    }

    fun put(result: PositionAnalysisResult) {
        val key = OpeningBook.toEpd(result.fen)
        val existing = cache[key]
        if (existing == null || result.depth >= existing.depth) {
            cache[key] = result
        }
    }

    fun clear() {
        cache.clear()
    }

    val size: Int get() = cache.size
}
