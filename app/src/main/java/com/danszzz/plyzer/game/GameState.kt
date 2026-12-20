package com.danszzz.plyzer.game

import com.danszzz.plyzer.analysis.UserMoveEvaluation
import com.github.bhlangonijr.chesslib.Board
import com.github.bhlangonijr.chesslib.Side
import com.github.bhlangonijr.chesslib.move.Move

/**
 * Data class representing a played move in history.
 */
data class PlayedMove(
    val moveNumber: Int,
    val ply: Int,
    val side: Side,
    val move: Move,
    val san: String,
    val fenBefore: String,
    val fenAfter: String,
    var evaluation: UserMoveEvaluation? = null
)

/**
 * Complete immutable snapshot of current game state.
 */
data class GameState(
    val board: Board = Board(),
    val fen: String = board.fen,
    val sideToMove: Side = board.sideToMove,
    val moveHistory: List<PlayedMove> = emptyList(),
    val isCheck: Boolean = board.isKingAttacked,
    val isCheckmate: Boolean = board.isMated,
    val isStalemate: Boolean = (!board.isKingAttacked && board.legalMoves().isEmpty()),
    val isDraw: Boolean = board.isDraw || board.isInsufficientMaterial || (!board.isKingAttacked && board.legalMoves().isEmpty()),
    val gameResultText: String? = null,
    val lastMove: Move? = null,
    val lastMoveSan: String? = null,
    val lastMoveEvaluation: UserMoveEvaluation? = null,
    val previewIndex: Int? = null
) {
    val isGameOver: Boolean get() = isCheckmate || isStalemate || isDraw

    val activeFen: String get() {
        return if (previewIndex != null && previewIndex in moveHistory.indices) {
            moveHistory[previewIndex].fenAfter
        } else if (previewIndex == -1) {
            moveHistory.firstOrNull()?.fenBefore ?: fen
        } else {
            fen
        }
    }

    val activeBoard: Board get() {
        val b = Board()
        b.loadFromFen(activeFen)
        return b
    }
}
