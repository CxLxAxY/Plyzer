package com.danszzz.plyzer.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.danszzz.plyzer.analysis.CandidateLine
import com.danszzz.plyzer.utils.ScoreFormatter
import com.danszzz.plyzer.viewmodel.ArrowColorScheme
import com.github.bhlangonijr.chesslib.Board
import com.github.bhlangonijr.chesslib.Piece
import com.github.bhlangonijr.chesslib.Side
import com.github.bhlangonijr.chesslib.Square
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

data class BadgeBounds(val center: Offset, val width: Float, val height: Float)

@Composable
fun ArrowOverlay(
    board: Board,
    candidateLines: List<CandidateLine>,
    maxArrows: Int,
    showScoreLabels: Boolean,
    showMoveNameOnArrows: Boolean = true,
    arrowColorScheme: ArrowColorScheme,
    sideToMove: Side,
    isFlipped: Boolean,
    selectedCandidateIndex: Int?,
    modifier: Modifier = Modifier
) {
    val textMeasurer = rememberTextMeasurer()
    val visibleLines = candidateLines.take(maxArrows)

    Canvas(modifier = modifier.fillMaxSize()) {
        val squareSizePx = size.width / 8f
        val existingBadges = mutableListOf<BadgeBounds>()

        // 1. Draw Source Square Origin Frames (Section B)
        val drawnOriginSquares = mutableSetOf<Square>()
        for ((index, line) in visibleLines.withIndex()) {
            val fromSq = parseUciSquare(line.moveUci, 0)
            if (fromSq != null && !drawnOriginSquares.contains(fromSq)) {
                drawnOriginSquares.add(fromSq)
                val rank = index + 1
                val baseColor = when (rank) {
                    1 -> Color(0xFF1E1A17)
                    2 -> Color(0xFF4D4D4D)
                    3 -> Color(0xFF7A7A7A)
                    else -> Color(0xFF9A9A9A)
                }

                val col = if (isFlipped) (7 - fromSq.file.ordinal) else fromSq.file.ordinal
                val row = if (isFlipped) fromSq.rank.ordinal else (7 - fromSq.rank.ordinal)
                val topLeft = Offset(col * squareSizePx, row * squareSizePx)

                // Fill
                drawRect(
                    color = baseColor.copy(alpha = 0.12f),
                    topLeft = topLeft,
                    size = Size(squareSizePx, squareSizePx)
                )

                // Stroke
                drawRect(
                    color = baseColor.copy(alpha = 0.85f),
                    topLeft = topLeft,
                    size = Size(squareSizePx, squareSizePx),
                    style = Stroke(width = squareSizePx * 0.04f)
                )
            }
        }

        // 2. Collinear Check & Arrow Rendering (Section A & C)
        val sortedLinesWithIndex = visibleLines.mapIndexed { idx, line -> idx to line }
            .sortedByDescending { it.first }

        for ((index, line) in sortedLinesWithIndex) {
            val rank = index + 1
            val isSelected = selectedCandidateIndex == null || selectedCandidateIndex == index

            val (baseColor, alpha) = when (rank) {
                1 -> Color(0xFF1E1A17) to 0.90f
                2 -> Color(0xFF4D4D4D) to 0.75f
                3 -> Color(0xFF7A7A7A) to 0.60f
                else -> Color(0xFF9A9A9A) to 0.50f
            }

            val opacity = if (isSelected) alpha else 0.15f
            val arrowColor = baseColor.copy(alpha = opacity)

            val strokeWidth = when (rank) {
                1 -> squareSizePx * 0.16f
                2 -> squareSizePx * 0.12f
                3 -> squareSizePx * 0.09f
                else -> squareSizePx * 0.07f
            }

            val fromSquare = parseUciSquare(line.moveUci, 0)
            val toSquare = parseUciSquare(line.moveUci, 2)

            if (fromSquare != null && toSquare != null) {
                var startPos = getSquareCenter(fromSquare, squareSizePx, isFlipped)
                var endPos = getSquareCenter(toSquare, squareSizePx, isFlipped)

                val dx = endPos.x - startPos.x
                val dy = endPos.y - startPos.y
                val angle = atan2(dy.toDouble(), dx.toDouble()).toFloat()

                // Check collinearity with other arrows and shift perpendicular if needed (Section C)
                val isCollinear = visibleLines.indices.any { otherIdx ->
                    if (otherIdx == index) false
                    else {
                        val otherLine = visibleLines[otherIdx]
                        val otherFrom = parseUciSquare(otherLine.moveUci, 0)
                        val otherTo = parseUciSquare(otherLine.moveUci, 2)
                        if (otherFrom != null && otherTo != null) {
                            val sameFrom = (fromSquare == otherFrom)
                            val collinearSlope = abs(abs(angle) - abs(atan2((getSquareCenter(otherTo, squareSizePx, isFlipped).y - getSquareCenter(otherFrom, squareSizePx, isFlipped).y).toDouble(), (getSquareCenter(otherTo, squareSizePx, isFlipped).x - getSquareCenter(otherFrom, squareSizePx, isFlipped).x).toDouble()).toFloat())) < 0.1f
                            sameFrom && collinearSlope
                        } else false
                    }
                }

                if (isCollinear) {
                    val perpAngle = angle + (Math.PI / 2.0).toFloat()
                    val shift = squareSizePx * 0.06f * (if (rank % 2 == 1) 1f else -1f)
                    val shiftOffset = Offset(shift * cos(perpAngle), shift * sin(perpAngle))
                    startPos += shiftOffset
                    endPos += shiftOffset
                }

                // Section A: Stop arrow inside square if target is occupied
                val isTargetOccupied = board.getPiece(toSquare) != Piece.NONE
                val effectiveEndPos = if (isTargetOccupied) {
                    Offset(
                        x = endPos.x - 0.35f * squareSizePx * cos(angle),
                        y = endPos.y - 0.35f * squareSizePx * sin(angle)
                    )
                } else {
                    endPos
                }

                // Draw candidate arrow
                drawCandidateArrow(
                    start = startPos,
                    end = effectiveEndPos,
                    color = arrowColor,
                    strokeWidth = strokeWidth
                )

                // Draw score label at 55% fraction from start to end (Section C)
                if (showScoreLabels) {
                    val scoreText = if (showMoveNameOnArrows) {
                        "${line.moveSan} ${ScoreFormatter.formatScore(line.scoreCp, line.scoreMate)}"
                    } else {
                        ScoreFormatter.formatScore(line.scoreCp, line.scoreMate)
                    }

                    var labelPos = Offset(
                        x = startPos.x + (effectiveEndPos.x - startPos.x) * 0.55f,
                        y = startPos.y + (effectiveEndPos.y - startPos.y) * 0.55f
                    )

                    val perpAngle = angle + (Math.PI / 2.0).toFloat()
                    val textStyle = TextStyle(color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    val layoutResult = textMeasurer.measure(scoreText, textStyle)
                    val labelWidth = layoutResult.size.width + 16.dp.toPx()
                    val labelHeight = layoutResult.size.height + 8.dp.toPx()

                    var attempts = 0
                    while (attempts < 3) {
                        val collision = existingBadges.any { badge ->
                            abs(badge.center.x - labelPos.x) < (labelWidth + badge.width) * 0.45f &&
                                    abs(badge.center.y - labelPos.y) < (labelHeight + badge.height) * 0.45f
                        }
                        if (!collision) break

                        val shift = labelHeight * 0.8f * (if (attempts % 2 == 0) 1f else -1f)
                        labelPos = Offset(
                            x = labelPos.x + shift * cos(perpAngle),
                            y = labelPos.y + shift * sin(perpAngle)
                        )
                        attempts++
                    }

                    existingBadges.add(BadgeBounds(labelPos, labelWidth, labelHeight))

                    drawScoreBadge(
                        text = scoreText,
                        center = labelPos,
                        opacity = opacity,
                        textMeasurer = textMeasurer
                    )
                }
            }
        }
    }
}

private fun DrawScope.drawCandidateArrow(
    start: Offset,
    end: Offset,
    color: Color,
    strokeWidth: Float
) {
    val dx = end.x - start.x
    val dy = end.y - start.y
    val angle = atan2(dy.toDouble(), dx.toDouble()).toFloat()

    val headSize = strokeWidth * 2.4f
    val adjustedEnd = Offset(
        x = end.x - headSize * 0.6f * cos(angle),
        y = end.y - headSize * 0.6f * sin(angle)
    )

    // Draw main line
    drawLine(
        color = color,
        start = start,
        end = adjustedEnd,
        strokeWidth = strokeWidth
    )

    // Draw triangle arrow head path
    val path = Path().apply {
        moveTo(end.x, end.y)
        lineTo(
            end.x - headSize * cos(angle - Math.PI / 6).toFloat(),
            end.y - headSize * sin(angle - Math.PI / 6).toFloat()
        )
        lineTo(
            end.x - headSize * cos(angle + Math.PI / 6).toFloat(),
            end.y - headSize * sin(angle + Math.PI / 6).toFloat()
        )
        close()
    }

    // Section A: Draw contrasting white outline on arrow head
    drawPath(
        path = path,
        color = Color.White.copy(alpha = 0.6f),
        style = Stroke(width = 1.5.dp.toPx())
    )

    // Draw filled arrow head
    drawPath(path = path, color = color, style = Fill)
}

private fun DrawScope.drawScoreBadge(
    text: String,
    center: Offset,
    opacity: Float,
    textMeasurer: TextMeasurer
) {
    val textStyle = TextStyle(
        color = Color.White,
        fontSize = 10.sp,
        fontWeight = FontWeight.Bold
    )
    val textLayout = textMeasurer.measure(text, textStyle)
    val paddingX = 6.dp.toPx()
    val paddingY = 3.dp.toPx()
    val badgeWidth = textLayout.size.width + paddingX * 2
    val badgeHeight = textLayout.size.height + paddingY * 2

    val topLeft = Offset(center.x - badgeWidth / 2, center.y - badgeHeight / 2)

    drawRoundRect(
        color = Color(0xDD000000).copy(alpha = 0.85f * opacity),
        topLeft = topLeft,
        size = Size(badgeWidth, badgeHeight),
        cornerRadius = CornerRadius(6.dp.toPx())
    )

    drawRoundRect(
        color = Color.White.copy(alpha = opacity),
        topLeft = topLeft,
        size = Size(badgeWidth, badgeHeight),
        cornerRadius = CornerRadius(6.dp.toPx()),
        style = Stroke(width = 1.dp.toPx())
    )

    drawText(
        textLayoutResult = textLayout,
        topLeft = Offset(topLeft.x + paddingX, topLeft.y + paddingY)
    )
}

fun parseUciSquare(uci: String, startIndex: Int): Square? {
    if (uci.length < startIndex + 2) return null
    val sqStr = uci.substring(startIndex, startIndex + 2).uppercase()
    return try {
        Square.fromValue(sqStr)
    } catch (_: Exception) {
        null
    }
}

fun getSquareCenter(square: Square, squareSizePx: Float, isFlipped: Boolean): Offset {
    val file = square.file.ordinal
    val rank = square.rank.ordinal

    val col = if (isFlipped) (7 - file) else file
    val row = if (isFlipped) rank else (7 - rank)

    return Offset(
        x = col * squareSizePx + squareSizePx / 2f,
        y = row * squareSizePx + squareSizePx / 2f
    )
}
