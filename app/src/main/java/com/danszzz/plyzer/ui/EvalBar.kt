package com.danszzz.plyzer.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.danszzz.plyzer.analysis.CandidateLine
import com.danszzz.plyzer.utils.ScoreFormatter
import com.github.bhlangonijr.chesslib.Side
import kotlin.math.exp

@Composable
fun EvalBar(
    topCandidate: CandidateLine?,
    sideToMove: Side,
    isFlipped: Boolean,
    modifier: Modifier = Modifier
) {
    val scoreCp = topCandidate?.scoreCp
    val scoreMate = topCandidate?.scoreMate

    // Calculate physical score from White's perspective for physical bar height ratio
    val whiteCp: Int? = if (scoreMate != null) {
        if (sideToMove == Side.WHITE) scoreMate else -scoreMate
    } else if (scoreCp != null) {
        if (sideToMove == Side.WHITE) scoreCp else -scoreCp
    } else {
        0
    }

    // Height ratio for White segment: 1 / (1 + exp(-0.00368 * cpWhite))
    val whiteRatioRaw: Double = when {
        scoreMate != null -> {
            val mateFromWhite = if (sideToMove == Side.WHITE) scoreMate else -scoreMate
            if (mateFromWhite > 0) 1.0 else 0.0
        }
        whiteCp != null -> {
            1.0 / (1.0 + exp(-0.00368 * whiteCp))
        }
        else -> 0.5
    }

    val clampedWhiteRatio = whiteRatioRaw.toFloat().coerceIn(0.03f, 0.97f)

    val animatedWhiteRatio by animateFloatAsState(
        targetValue = clampedWhiteRatio,
        animationSpec = tween(durationMillis = 250),
        label = "EvalBarWhiteRatio"
    )

    // Formatted text for score from side-to-move's perspective
    val scoreText = ScoreFormatter.formatScore(scoreCp, scoreMate)

    // Fixed segment colors: White = #F5F5F5, Black = #262522
    val whiteSegmentColor = Color(0xFFF5F5F5)
    val blackSegmentColor = Color(0xFF262522)

    // Segment positions: White is at bottom when normal, top when flipped
    val topColor = if (isFlipped) whiteSegmentColor else blackSegmentColor
    val bottomColor = if (isFlipped) blackSegmentColor else whiteSegmentColor

    val topRatio = if (isFlipped) animatedWhiteRatio else (1f - animatedWhiteRatio)
    val bottomRatio = 1f - topRatio

    val isWhiteLeading = (whiteCp ?: 0) >= 0
    val topTextColor = if (isFlipped) Color.Black else Color.White
    val bottomTextColor = if (isFlipped) Color.White else Color.Black

    val turnDotColor = if (sideToMove == Side.WHITE) Color.White else Color.Black
    val turnDotBorderColor = if (sideToMove == Side.WHITE) Color.Black else Color.White

    Box(
        modifier = modifier
            .width(24.dp)
            .fillMaxHeight()
            .clip(RoundedCornerShape(4.dp))
            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(4.dp)),
        contentAlignment = Alignment.Center
    ) {
        Column(modifier = Modifier.fillMaxHeight().fillMaxWidth()) {
            // Top Segment
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(topRatio.coerceAtLeast(0.03f))
                    .background(topColor),
                contentAlignment = Alignment.TopCenter
            ) {
                if ((!isFlipped && !isWhiteLeading) || (isFlipped && isWhiteLeading)) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(top = 2.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(turnDotColor)
                                .border(0.5.dp, turnDotBorderColor, CircleShape)
                        )
                        Spacer(modifier = Modifier.height(1.dp))
                        Text(
                            text = scoreText,
                            fontSize = 8.sp,
                            fontWeight = FontWeight.Bold,
                            color = topTextColor
                        )
                    }
                }
            }

            // Bottom Segment
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(bottomRatio.coerceAtLeast(0.03f))
                    .background(bottomColor),
                contentAlignment = Alignment.BottomCenter
            ) {
                if ((!isFlipped && isWhiteLeading) || (isFlipped && !isWhiteLeading)) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(bottom = 2.dp)
                    ) {
                        Text(
                            text = scoreText,
                            fontSize = 8.sp,
                            fontWeight = FontWeight.Bold,
                            color = bottomTextColor
                        )
                        Spacer(modifier = Modifier.height(1.dp))
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(turnDotColor)
                                .border(0.5.dp, turnDotBorderColor, CircleShape)
                        )
                    }
                }
            }
        }
    }
}
