package com.danszzz.plyzer.viewmodel

import androidx.annotation.StringRes
import com.danszzz.plyzer.R
import com.danszzz.plyzer.analysis.ClassificationConfig

enum class AppLanguage(val tag: String, val displayName: String) {
    ENGLISH("en", "English (Default)"),
    INDONESIAN("id", "Bahasa Indonesia")
}

enum class ArrowColorScheme(val label: String) {
    CLASSIC("Classic"),
    GREEN("Green")
}

enum class AnimationSpeed(val multiplier: Float, @StringRes val labelRes: Int) {
    OFF(0.0f, R.string.anim_speed_off),
    FAST(0.6f, R.string.anim_speed_fast),
    NORMAL(1.0f, R.string.anim_speed_normal),
    SLOW(1.5f, R.string.anim_speed_slow)
}

data class AppSettings(
    val playerRating: Int = ClassificationConfig.RATING_DEFAULT,
    val appLanguage: AppLanguage = AppLanguage.ENGLISH,
    val animationSpeed: AnimationSpeed = AnimationSpeed.NORMAL,
    val multiPv: Int = 3,
    val maxArrows: Int = 3,
    val showScoreLabels: Boolean = true,
    val showMoveNameOnArrows: Boolean = true,
    val arrowColorScheme: ArrowColorScheme = ArrowColorScheme.CLASSIC,
    val analysisDepth: Int = 18,
    val useMovetimeLimit: Boolean = false,
    val analysisMovetimeMs: Long = 1500L,
    val threads: Int = maxOf(1, Runtime.getRuntime().availableProcessors() / 2),
    val hashMb: Int = 64,
    val minDepthForArrows: Int = 8,
    val hideWorseCandidates: Boolean = false,
    val hideCandidateEpThreshold: Double = 0.20,
    val pieceScale: Float = 0.85f,
    val showRedArrowForBadMoves: Boolean = true
)
