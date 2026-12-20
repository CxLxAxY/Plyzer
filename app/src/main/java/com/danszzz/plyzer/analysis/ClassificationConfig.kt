package com.danszzz.plyzer.analysis

/**
 * Configuration constants for Expected Points (EP) calculation and move classification.
 */
object ClassificationConfig {

    const val RATING_MIN = 400
    const val RATING_MAX = 2800
    const val RATING_DEFAULT = 1200

    const val K_RATING_400 = 0.0028
    const val K_RATING_2500 = 0.0042

    // Loss thresholds (upper bounds inclusive)
    const val LOSS_BEST_MAX = 0.005
    const val LOSS_EXCELLENT_MAX = 0.02
    const val LOSS_GOOD_MAX = 0.05
    const val LOSS_INACCURACY_MAX = 0.10
    const val LOSS_MISTAKE_MAX = 0.20

    // Special label thresholds
    const val MISS_OPPONENT_LOSS_MIN = 0.10
    const val MISS_USER_LOSS_MIN = 0.10
    const val FORCED_WIN_EP_MIN = 0.90

    // Opening Phase Thresholds
    const val OPENING_SOFT_MAX = 12
    const val OPENING_HARD_MAX = 20
    const val EARLY_TRADE_THRESHOLD = 40
    const val MIN_DEVELOPED_MINORS = 3

    // Brilliant (!!) Gates Thresholds
    const val BRILLIANT_MIN_DEPTH = 14
    const val BRILLIANT_MAX_LOSS = 0.02
    const val SACRIFICE_MIN_NET = 2 // Net material loss >= 2 (at least 1 piece N/B/R/Q)
    const val EP_AFTER_MIN = 0.50
    const val EP_BEFORE_MAX = 0.90
    const val SHALLOW_DEPTH = 6
    const val SHALLOW_EP_MARGIN = 0.10

    const val GREAT_MAX_LOSS = 0.02
    const val GREAT_MIN_SECOND_BEST_DIFF = 0.15
    const val GREAT_TURNING_POINT_BEFORE_EP_MAX = 0.50
    const val GREAT_TURNING_POINT_AFTER_EP_MIN = 0.65

    // Tricky (!?) Gates Thresholds (Heuristics)
    val TRICKY_BASE_LABELS = setOf(MoveLabel.GOOD, MoveLabel.INACCURACY)
    const val TRICKY_SACRIFICE_MIN = 1 // Material drop >= 1
    const val TRICKY_POST_SACRIFICE_EP_MIN = 0.40
    const val TRICKY_MATE_THREAT_PLY = 3
    const val TRICKY_ONLY_MOVE_GAP = 0.12
    const val TRICKY_RESPONSES_EP_DROP = 0.15
    const val TRICKY_SHALLOW_EP_MARGIN = 0.03

    /**
     * Calculates steepness parameter k for given rating using linear interpolation.
     */
    fun calculateK(rating: Int): Double {
        val clamped = rating.coerceIn(RATING_MIN, RATING_MAX)
        if (clamped <= 400) return K_RATING_400
        if (clamped >= 2500) return K_RATING_2500
        return K_RATING_400 + (clamped - 400) * (K_RATING_2500 - K_RATING_400) / (2500 - 400)
    }
}
