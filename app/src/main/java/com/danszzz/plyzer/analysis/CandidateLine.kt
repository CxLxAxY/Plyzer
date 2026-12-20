package com.danszzz.plyzer.analysis

/**
 * Single candidate move line from MultiPV analysis.
 */
data class CandidateLine(
    val multipv: Int,
    val moveUci: String,
    val moveSan: String,
    val scoreCp: Int?,
    val scoreMate: Int?,
    val depth: Int,
    val pv: List<String>,
    val expectedPoints: Double = 0.5,
    val epLossVsBest: Double = 0.0,
    val label: MoveLabel = MoveLabel.BEST
)
