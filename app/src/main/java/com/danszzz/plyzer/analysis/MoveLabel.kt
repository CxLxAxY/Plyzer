package com.danszzz.plyzer.analysis

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import com.danszzz.plyzer.R

/**
 * Quality labels for user moves with associated badge PNGs and hex colors.
 */
enum class MoveLabel(
    @StringRes val stringRes: Int,
    @DrawableRes val iconRes: Int,
    val symbol: String,
    val colorHex: Long
) {
    BOOK(R.string.label_book, R.drawable.badge_book, "📖", 0xFFAA8560),
    BRILLIANT(R.string.label_brilliant, R.drawable.badge_brilliant, "!!", 0xFF06AAA3),
    GREAT(R.string.label_great, R.drawable.badge_great, "!", 0xFF4E8AAD),
    TRICKY(R.string.label_tricky, R.drawable.badge_tricky, "!?", 0xFF9762D0),
    BEST(R.string.label_best, R.drawable.badge_best, "★", 0xFF8BB837),
    EXCELLENT(R.string.label_excellent, R.drawable.badge_excellent, "✓", 0xFF8BB939),
    GOOD(R.string.label_good, R.drawable.badge_good, "👍", 0xFF8FAB86),
    INACCURACY(R.string.label_inaccuracy, R.drawable.badge_inaccuracy, "?!", 0xFFEEBA4A),
    MISTAKE(R.string.label_mistake, R.drawable.badge_mistake, "?", 0xFFE9870B),
    BLUNDER(R.string.label_blunder, R.drawable.badge_blunder, "??", 0xFFD71D29),
    MISS(R.string.label_miss, R.drawable.badge_miss, "X", 0xFFF6604E);
}
