package com.danszzz.plyzer.utils

import java.util.Locale
import kotlin.math.abs

object ScoreFormatter {

    /**
     * Formats CP or Mate evaluation score from the side to move's view.
     * CP score in centipawns -> "+0.3", "-1.2", "+0.0"
     * Mate score -> "M3", "-M3"
     */
    fun formatScore(scoreCp: Int?, scoreMate: Int?): String {
        return when {
            scoreMate != null -> if (scoreMate > 0) "M$scoreMate" else "-M${abs(scoreMate)}"
            scoreCp != null -> {
                val pawns = scoreCp / 100.0
                if (abs(pawns) < 0.001) "+0.0" else String.format(Locale.ROOT, "%+.1f", pawns)
            }
            else -> "+0.0"
        }
    }
}
