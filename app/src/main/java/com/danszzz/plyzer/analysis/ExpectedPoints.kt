package com.danszzz.plyzer.analysis

import kotlin.math.abs
import kotlin.math.exp
import java.util.Locale

/**
 * Expected Points (EP) calculation and evaluation score formatting.
 */
object ExpectedPoints {

    /**
     * Converts evaluation to Expected Points (0.00 to 1.00) from perspective of player.
     */
    fun fromScore(
        scoreCp: Int?,
        scoreMate: Int?,
        playerRating: Int = ClassificationConfig.RATING_DEFAULT
    ): Double {
        if (scoreMate != null) {
            return if (scoreMate > 0) 1.0 else 0.0
        }
        val cp = scoreCp ?: 0
        val k = ClassificationConfig.calculateK(playerRating)
        val ep = 1.0 / (1.0 + exp(-k * cp))
        return ep.coerceIn(0.0, 1.0)
    }

    /**
     * Formats evaluation score for display (e.g. +0.3, -1.2, M3, -M2).
     */
    fun formatScore(scoreCp: Int?, scoreMate: Int?): String {
        if (scoreMate != null) {
            return if (scoreMate > 0) "M$scoreMate" else "-M${abs(scoreMate)}"
        }
        val cp = scoreCp ?: 0
        val pawns = cp / 100.0
        val formatted = String.format(Locale.US, "%.1f", pawns)
        return if (pawns > 0) "+$formatted" else formatted
    }
}
