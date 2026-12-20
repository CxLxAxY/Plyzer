package com.danszzz.plyzer.ui

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.sp
import com.danszzz.plyzer.R
import com.danszzz.plyzer.analysis.CandidateLine
import com.danszzz.plyzer.analysis.MoveLabel
import com.danszzz.plyzer.analysis.UserMoveEvaluation
import com.danszzz.plyzer.game.AnimationDirection
import com.danszzz.plyzer.game.AnimationPlan
import com.danszzz.plyzer.game.AnimationPlanner
import com.danszzz.plyzer.game.PieceAnimType
import com.danszzz.plyzer.viewmodel.AnimationSpeed
import com.danszzz.plyzer.viewmodel.ArrowColorScheme
import com.github.bhlangonijr.chesslib.Board
import com.github.bhlangonijr.chesslib.Piece
import com.github.bhlangonijr.chesslib.Square
import com.github.bhlangonijr.chesslib.move.Move
import kotlin.math.roundToInt

private val FILE_NAMES = listOf("a", "b", "c", "d", "e", "f", "g", "h")
private val RANK_NAMES = listOf("1", "2", "3", "4", "5", "6", "7", "8")

@Composable
fun BoardView(
    board: Board,
    selectedSquare: Square?,
    legalMoveSquares: List<Square>,
    lastMove: Move?,
    lastMoveEval: UserMoveEvaluation?,
    candidateLines: List<CandidateLine>,
    maxArrows: Int,
    showScoreLabels: Boolean,
    showMoveNameOnArrows: Boolean = true,
    arrowColorScheme: ArrowColorScheme,
    isFlipped: Boolean,
    selectedCandidateIndex: Int?,
    onSquareTapped: (Square) -> Unit,
    pieceScale: Float = 0.85f,
    animationSpeed: AnimationSpeed = AnimationSpeed.NORMAL,
    showRedArrowForBadMoves: Boolean = true,
    showBetterMoveArrow: Boolean = false,
    modifier: Modifier = Modifier
) {
    val textMeasurer = rememberTextMeasurer()

    // 12 Piece ImageBitmaps
    val wp = ImageBitmap.imageResource(id = R.drawable.piece_wp)
    val wn = ImageBitmap.imageResource(id = R.drawable.piece_wn)
    val wb = ImageBitmap.imageResource(id = R.drawable.piece_wb)
    val wr = ImageBitmap.imageResource(id = R.drawable.piece_wr)
    val wq = ImageBitmap.imageResource(id = R.drawable.piece_wq)
    val wk = ImageBitmap.imageResource(id = R.drawable.piece_wk)

    val bp = ImageBitmap.imageResource(id = R.drawable.piece_bp)
    val bn = ImageBitmap.imageResource(id = R.drawable.piece_bn)
    val bb = ImageBitmap.imageResource(id = R.drawable.piece_bb)
    val br = ImageBitmap.imageResource(id = R.drawable.piece_br)
    val bq = ImageBitmap.imageResource(id = R.drawable.piece_bq)
    val bk = ImageBitmap.imageResource(id = R.drawable.piece_bk)

    fun getPieceImageBitmap(piece: Piece): ImageBitmap? {
        return when (piece) {
            Piece.WHITE_PAWN -> wp
            Piece.WHITE_KNIGHT -> wn
            Piece.WHITE_BISHOP -> wb
            Piece.WHITE_ROOK -> wr
            Piece.WHITE_QUEEN -> wq
            Piece.WHITE_KING -> wk
            Piece.BLACK_PAWN -> bp
            Piece.BLACK_KNIGHT -> bn
            Piece.BLACK_BISHOP -> bb
            Piece.BLACK_ROOK -> br
            Piece.BLACK_QUEEN -> bq
            Piece.BLACK_KING -> bk
            else -> null
        }
    }

    // Animation progress state (0f..1f)
    val animatable = remember { Animatable(1f) }
    var currentPlan = remember { mutableStateOf<AnimationPlan?>(null) }

    LaunchedEffect(lastMove, board.fen) {
        if (lastMove != null && animationSpeed.multiplier > 0f) {
            val plan = AnimationPlanner.planAnimation(
                boardBefore = board,
                move = lastMove,
                boardAfter = board,
                direction = AnimationDirection.FORWARD,
                speedMultiplier = animationSpeed.multiplier
            )
            currentPlan.value = plan
            if (plan.durationMs > 0) {
                runCatching {
                    animatable.snapTo(0f)
                    animatable.animateTo(
                        targetValue = 1f,
                        animationSpec = tween(durationMillis = plan.durationMs, easing = FastOutSlowInEasing)
                    )
                }
            } else {
                animatable.snapTo(1f)
            }
        } else {
            animatable.snapTo(1f)
        }
    }

    val lightSquareColor = Color(0xFFEEEED2)
    val darkSquareColor = Color(0xFF769656)
    val selectedSquareColor = Color(0x806495ED)
    val lastMoveSquareColor = Color(0x80B8860B)
    val legalMoveDotColor = Color(0x60000000)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(1f)
            .clipToBounds()
            .pointerInput(isFlipped) {
                detectTapGestures { offset ->
                    val squareSizePx = size.width / 8f
                    val col = (offset.x / squareSizePx).toInt().coerceIn(0, 7)
                    val row = (offset.y / squareSizePx).toInt().coerceIn(0, 7)

                    val fileIndex = if (isFlipped) (7 - col) else col
                    val rankIndex = if (isFlipped) row else (7 - row)

                    val file = com.github.bhlangonijr.chesslib.File.allFiles[fileIndex]
                    val rank = com.github.bhlangonijr.chesslib.Rank.allRanks[rankIndex]
                    val square = Square.encode(rank, file)
                    onSquareTapped(square)
                }
            }
    ) {
        // Draw 8x8 Board & Layered Elements
        Canvas(modifier = Modifier.fillMaxSize()) {
            val squareSizePx = size.width / 8f
            val pieceSizePx = (squareSizePx * pieceScale.coerceIn(0.60f, 0.95f)).toInt()
            val pieceOffsetPx = (squareSizePx - pieceSizePx) / 2f

            val visibleCandidates = candidateLines.take(maxArrows)
            val progress = animatable.value
            val isAnimating = progress < 1f
            val plan = currentPlan.value

            val animatingFromSquares = if (isAnimating && plan != null) plan.animations.map { it.fromSquare }.toSet() else emptySet()
            val animatingToSquares = if (isAnimating && plan != null) plan.animations.map { it.toSquare }.toSet() else emptySet()

            // Step 1: Draw Board Squares, Last Move, Candidate Fills
            for (row in 0..7) {
                for (col in 0..7) {
                    val fileIndex = if (isFlipped) (7 - col) else col
                    val rankIndex = if (isFlipped) row else (7 - row)

                    val isLight = (fileIndex + rankIndex) % 2 != 0
                    val baseColor = if (isLight) lightSquareColor else darkSquareColor
                    val square = Square.encode(com.github.bhlangonijr.chesslib.Rank.allRanks[rankIndex], com.github.bhlangonijr.chesslib.File.allFiles[fileIndex])
                    val topLeft = Offset(col * squareSizePx, row * squareSizePx)

                    // 1) Board square rect
                    drawRect(
                        color = baseColor,
                        topLeft = topLeft,
                        size = Size(squareSizePx, squareSizePx)
                    )

                    // 2) Last move highlight (appears IMMEDIATELY at animation start)
                    if (lastMove != null && (square == lastMove.from || square == lastMove.to)) {
                        drawRect(
                            color = lastMoveSquareColor,
                            topLeft = topLeft,
                            size = Size(squareSizePx, squareSizePx)
                        )
                    }

                    // Selected square highlight
                    if (!isAnimating && square == selectedSquare) {
                        drawRect(
                            color = selectedSquareColor,
                            topLeft = topLeft,
                            size = Size(squareSizePx, squareSizePx)
                        )
                    }

                    // 3) Candidate target square transparent fill (hide during animation)
                    if (!isAnimating) {
                        visibleCandidates.forEachIndexed { index, candidate ->
                            val targetSq = parseUciSquare(candidate.moveUci, 2)
                            if (targetSq == square) {
                                val rank = index + 1
                                val isSelected = selectedCandidateIndex == null || selectedCandidateIndex == index
                                val alpha = if (isSelected) (if (rank == 1) 0.35f else 0.15f) else 0.08f

                                val isBadCandidate = candidate.label == MoveLabel.MISTAKE || candidate.label == MoveLabel.BLUNDER
                                val fillColor = if (isBadCandidate && showRedArrowForBadMoves) {
                                    Color(0xFFE5383B).copy(alpha = alpha)
                                } else if (arrowColorScheme == ArrowColorScheme.CLASSIC) {
                                    Color(0xFF4CAF50).copy(alpha = alpha)
                                } else {
                                    Color(0xFF8BC34A).copy(alpha = alpha)
                                }

                                drawRect(
                                    color = fillColor,
                                    topLeft = topLeft,
                                    size = Size(squareSizePx, squareSizePx)
                                )
                            }
                        }
                    }
                }
            }

            // Step 5: Draw Static Pieces (skipping animating pieces)
            for (row in 0..7) {
                for (col in 0..7) {
                    val fileIndex = if (isFlipped) (7 - col) else col
                    val rankIndex = if (isFlipped) row else (7 - row)
                    val square = Square.encode(com.github.bhlangonijr.chesslib.Rank.allRanks[rankIndex], com.github.bhlangonijr.chesslib.File.allFiles[fileIndex])
                    val topLeft = Offset(col * squareSizePx, row * squareSizePx)

                    // Skip drawing piece if currently animating from/to this square
                    if (isAnimating && (animatingFromSquares.contains(square) || animatingToSquares.contains(square))) {
                        continue
                    }

                    val piece = board.getPiece(square)
                    val img = getPieceImageBitmap(piece)
                    if (img != null) {
                        val pieceLeft = topLeft.x + pieceOffsetPx
                        val pieceTop = topLeft.y + pieceOffsetPx

                        drawImage(
                            image = img,
                            dstOffset = IntOffset(pieceLeft.toInt(), pieceTop.toInt()),
                            dstSize = IntSize(pieceSizePx, pieceSizePx),
                            filterQuality = FilterQuality.High
                        )
                    }
                }
            }

            // Step 5b: Draw Moving Pieces Animated Overlay (ON TOP of static pieces)
            if (isAnimating && plan != null) {
                val easedProgress = FastOutSlowInEasing.transform(progress)

                for (anim in plan.animations) {
                    val fromCenter = getSquareCenter(anim.fromSquare, squareSizePx, isFlipped)
                    val toCenter = getSquareCenter(anim.toSquare, squareSizePx, isFlipped)

                    val currX = fromCenter.x + (toCenter.x - fromCenter.x) * easedProgress
                    val currY = fromCenter.y + (toCenter.y - fromCenter.y) * easedProgress

                    val movingPiece = if (anim.animType == PieceAnimType.PROMOTE && progress >= 0.85f) {
                        anim.promotedPiece
                    } else {
                        anim.piece
                    }

                    val img = getPieceImageBitmap(movingPiece)
                    if (img != null) {
                        val drawLeft = currX - pieceSizePx / 2f
                        val drawTop = currY - pieceSizePx / 2f

                        drawImage(
                            image = img,
                            dstOffset = IntOffset(drawLeft.toInt(), drawTop.toInt()),
                            dstSize = IntSize(pieceSizePx, pieceSizePx),
                            filterQuality = FilterQuality.High
                        )
                    }

                    // Handle Captured Piece Fade-Out
                    if (anim.capturedPiece != Piece.NONE && anim.capturedSquare != Square.NONE) {
                        val capCenter = getSquareCenter(anim.capturedSquare, squareSizePx, isFlipped)
                        val capImg = getPieceImageBitmap(anim.capturedPiece)
                        if (capImg != null) {
                            val capAlpha = if (progress < 0.7f) 1f else (1f - (progress - 0.7f) / 0.3f)
                            val capLeft = capCenter.x - pieceSizePx / 2f
                            val capTop = capCenter.y - pieceSizePx / 2f

                            drawImage(
                                image = capImg,
                                dstOffset = IntOffset(capLeft.toInt(), capTop.toInt()),
                                dstSize = IntSize(pieceSizePx, pieceSizePx),
                                alpha = capAlpha,
                                filterQuality = FilterQuality.High
                            )
                        }
                    }
                }
            }

            // Step 6: Candidate target square thick border & Legal Move Dots (when not animating)
            if (!isAnimating) {
                for (row in 0..7) {
                    for (col in 0..7) {
                        val fileIndex = if (isFlipped) (7 - col) else col
                        val rankIndex = if (isFlipped) row else (7 - row)
                        val square = Square.encode(com.github.bhlangonijr.chesslib.Rank.allRanks[rankIndex], com.github.bhlangonijr.chesslib.File.allFiles[fileIndex])
                        val topLeft = Offset(col * squareSizePx, row * squareSizePx)

                        visibleCandidates.forEachIndexed { index, candidate ->
                            val targetSq = parseUciSquare(candidate.moveUci, 2)
                            if (targetSq == square && index == 0) {
                                drawRect(
                                    color = Color(0xFF2E7D32),
                                    topLeft = topLeft,
                                    size = Size(squareSizePx, squareSizePx),
                                    style = Stroke(width = squareSizePx * 0.06f)
                                )
                            }
                        }

                        // Legal Move Dots/Rings
                        if (legalMoveSquares.contains(square)) {
                            val pieceOnSquare = board.getPiece(square)
                            if (pieceOnSquare == Piece.NONE) {
                                drawCircle(
                                    color = legalMoveDotColor,
                                    radius = squareSizePx * 0.15f,
                                    center = Offset(topLeft.x + squareSizePx / 2f, topLeft.y + squareSizePx / 2f)
                                )
                            } else {
                                drawCircle(
                                    color = legalMoveDotColor,
                                    radius = squareSizePx * 0.42f,
                                    center = Offset(topLeft.x + squareSizePx / 2f, topLeft.y + squareSizePx / 2f),
                                    style = Stroke(width = squareSizePx * 0.08f)
                                )
                            }
                        }
                    }
                }
            }

            // Step 7: Coordinates (font size = 0.14 * squareSizePx)
            for (row in 0..7) {
                for (col in 0..7) {
                    val fileIndex = if (isFlipped) (7 - col) else col
                    val rankIndex = if (isFlipped) row else (7 - row)
                    val topLeft = Offset(col * squareSizePx, row * squareSizePx)

                    val isLight = (fileIndex + rankIndex) % 2 != 0
                    val coordColor = (if (isLight) darkSquareColor else lightSquareColor).copy(alpha = 0.85f)
                    val coordStyle = TextStyle(
                        fontSize = (squareSizePx * 0.14f).sp,
                        fontWeight = FontWeight.Normal,
                        color = coordColor
                    )

                    if (col == 0) {
                        val rankLabel = RANK_NAMES[rankIndex]
                        drawText(
                            textLayoutResult = textMeasurer.measure(rankLabel, coordStyle),
                            topLeft = Offset(topLeft.x + squareSizePx * 0.05f, topLeft.y + squareSizePx * 0.05f)
                        )
                    }
                    if (row == 7) {
                        val fileLabel = FILE_NAMES[fileIndex]
                        val textLayout = textMeasurer.measure(fileLabel, coordStyle)
                        drawText(
                            textLayoutResult = textLayout,
                            topLeft = Offset(
                                topLeft.x + squareSizePx - textLayout.size.width - squareSizePx * 0.05f,
                                topLeft.y + squareSizePx - textLayout.size.height - squareSizePx * 0.05f
                            )
                        )
                    }
                }
            }
        }

        // Candidate Arrows Overlay (visible when not animating)
        if (animatable.value >= 1f) {
            ArrowOverlay(
                board = board,
                candidateLines = candidateLines,
                maxArrows = maxArrows,
                showScoreLabels = showScoreLabels,
                showMoveNameOnArrows = showMoveNameOnArrows,
                arrowColorScheme = arrowColorScheme,
                sideToMove = board.sideToMove,
                isFlipped = isFlipped,
                selectedCandidateIndex = selectedCandidateIndex,
                modifier = Modifier.fillMaxSize()
            )
        }

        // Last Move Badge (visible when not animating)
        if (animatable.value >= 1f && lastMove != null && lastMoveEval != null) {
            val toSquare = lastMove.to
            val fileIndex = if (isFlipped) (7 - toSquare.file.ordinal) else toSquare.file.ordinal
            val rankIndex = if (isFlipped) toSquare.rank.ordinal else (7 - toSquare.rank.ordinal)

            MoveBadgeOverlay(
                label = lastMoveEval.label,
                col = fileIndex,
                row = rankIndex
            )
        }
    }
}

@Composable
fun MoveBadgeOverlay(
    label: MoveLabel,
    col: Int,
    row: Int
) {
    val context = LocalContext.current

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val squareSizePx = constraints.maxWidth / 8f
        val badgeDiameterPx = (squareSizePx * 0.32f).roundToInt().coerceAtLeast(1)

        val scaledBitmap = remember(label, badgeDiameterPx) {
            runCatching {
                val opts = BitmapFactory.Options().apply {
                    inSampleSize = (512 / badgeDiameterPx.coerceAtLeast(1)).takeHighestOneBit().coerceAtLeast(1)
                }
                val raw = BitmapFactory.decodeResource(context.resources, label.iconRes, opts)
                if (raw != null) {
                    val scaled = Bitmap.createScaledBitmap(raw, badgeDiameterPx, badgeDiameterPx, true)
                    if (scaled != raw) {
                        raw.recycle()
                    }
                    scaled.asImageBitmap()
                } else null
            }.getOrNull()
        }

        Canvas(modifier = Modifier.fillMaxSize()) {
            val topLeftX = col * squareSizePx + squareSizePx - badgeDiameterPx
            val topLeftY = row * squareSizePx

            if (scaledBitmap != null) {
                drawImage(
                    image = scaledBitmap,
                    dstOffset = IntOffset(topLeftX.roundToInt(), topLeftY.roundToInt()),
                    filterQuality = FilterQuality.High
                )
            }
        }
    }
}
