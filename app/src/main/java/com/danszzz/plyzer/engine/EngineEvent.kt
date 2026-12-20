package com.danszzz.plyzer.engine

/**
 * Parsed info line output from UCI Stockfish engine.
 */
data class EngineInfoLine(
    val depth: Int = 0,
    val seldepth: Int = 0,
    val multipv: Int = 1,
    val scoreCp: Int? = null,
    val scoreMate: Int? = null,
    val nodes: Long = 0L,
    val nps: Long = 0L,
    val timeMs: Long = 0L,
    val pv: List<String> = emptyList()
)

/**
 * Structured UCI events emitted by Stockfish engine stream.
 */
sealed interface EngineEvent {
    data class Info(val infoLine: EngineInfoLine, val generationId: Long, val jobId: String = "MAIN") : EngineEvent
    data class BestMove(val move: String, val ponder: String?, val generationId: Long, val jobId: String = "MAIN") : EngineEvent
    data class Ready(val generationId: Long, val jobId: String = "MAIN") : EngineEvent
    data class Error(val message: String) : EngineEvent
    object UciOk : EngineEvent
}
