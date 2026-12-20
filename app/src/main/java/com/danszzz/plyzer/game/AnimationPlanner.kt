package com.danszzz.plyzer.game

import com.github.bhlangonijr.chesslib.Board
import com.github.bhlangonijr.chesslib.Piece
import com.github.bhlangonijr.chesslib.PieceType
import com.github.bhlangonijr.chesslib.Side
import com.github.bhlangonijr.chesslib.Square
import com.github.bhlangonijr.chesslib.move.Move
import kotlin.math.abs

enum class AnimationDirection { FORWARD, BACKWARD }

enum class PieceAnimType { MOVE, CAPTURE, CASTLING, PROMOTE }

data class PieceAnimation(
    val piece: Piece,
    val fromSquare: Square,
    val toSquare: Square,
    val animType: PieceAnimType = PieceAnimType.MOVE,
    val capturedPiece: Piece = Piece.NONE,
    val capturedSquare: Square = Square.NONE,
    val promotedPiece: Piece = Piece.NONE
)

data class AnimationPlan(
    val animations: List<PieceAnimation>,
    val direction: AnimationDirection = AnimationDirection.FORWARD,
    val distanceInSquares: Int = 1,
    val durationMs: Int = 180
)

object AnimationPlanner {

    fun planAnimation(
        boardBefore: Board,
        move: Move,
        boardAfter: Board,
        direction: AnimationDirection = AnimationDirection.FORWARD,
        speedMultiplier: Float = 1.0f
    ): AnimationPlan {
        if (speedMultiplier <= 0f) {
            return AnimationPlan(emptyList(), direction, 0, 0)
        }

        val movedPiece = boardBefore.getPiece(move.from)
        if (movedPiece == Piece.NONE) {
            return AnimationPlan(emptyList(), direction, 0, 0)
        }

        val dFile = abs(move.to.file.ordinal - move.from.file.ordinal)
        val dRank = abs(move.to.rank.ordinal - move.from.rank.ordinal)

        val distanceInSquares = if (movedPiece.pieceType == PieceType.KNIGHT && dFile + dRank == 3) {
            2
        } else {
            maxOf(dFile, dRank)
        }

        val durationMs = calculateDurationMs(distanceInSquares, speedMultiplier)

        val directCaptured = boardBefore.getPiece(move.to)
        val isEnPassant = movedPiece.pieceType == PieceType.PAWN &&
                dFile == 1 && dRank == 1 && directCaptured == Piece.NONE

        val isCastling = movedPiece.pieceType == PieceType.KING && dFile == 2

        val animList = mutableListOf<PieceAnimation>()

        if (isCastling) {
            // King move
            animList.add(
                PieceAnimation(
                    piece = movedPiece,
                    fromSquare = move.from,
                    toSquare = move.to,
                    animType = PieceAnimType.CASTLING
                )
            )

            // Rook move
            val (rookFrom, rookTo) = when (move.to) {
                Square.G1 -> Square.H1 to Square.F1
                Square.C1 -> Square.A1 to Square.D1
                Square.G8 -> Square.H8 to Square.F8
                Square.C8 -> Square.A8 to Square.D8
                else -> Square.NONE to Square.NONE
            }

            if (rookFrom != Square.NONE) {
                val rookPiece = boardBefore.getPiece(rookFrom)
                animList.add(
                    PieceAnimation(
                        piece = rookPiece,
                        fromSquare = rookFrom,
                        toSquare = rookTo,
                        animType = PieceAnimType.CASTLING
                    )
                )
            }
        } else {
            val isPromotion = move.promotion != Piece.NONE

            val capturedPiece: Piece
            val capturedSquare: Square

            if (isEnPassant) {
                capturedSquare = Square.encode(move.from.rank, move.to.file)
                capturedPiece = if (boardBefore.sideToMove == Side.WHITE) Piece.BLACK_PAWN else Piece.WHITE_PAWN
            } else {
                capturedSquare = if (directCaptured != Piece.NONE) move.to else Square.NONE
                capturedPiece = directCaptured
            }

            val type = when {
                isPromotion -> PieceAnimType.PROMOTE
                capturedPiece != Piece.NONE -> PieceAnimType.CAPTURE
                else -> PieceAnimType.MOVE
            }

            animList.add(
                PieceAnimation(
                    piece = movedPiece,
                    fromSquare = move.from,
                    toSquare = move.to,
                    animType = type,
                    capturedPiece = capturedPiece,
                    capturedSquare = capturedSquare,
                    promotedPiece = move.promotion
                )
            )
        }

        return AnimationPlan(
            animations = animList,
            direction = direction,
            distanceInSquares = distanceInSquares,
            durationMs = durationMs
        )
    }

    fun calculateDurationMs(distanceInSquares: Int, speedMultiplier: Float): Int {
        if (speedMultiplier <= 0f) return 0
        val baseMs = (140 + 22 * distanceInSquares).coerceIn(140, 320)
        return (baseMs * speedMultiplier).toInt()
    }
}
