package com.danszzz.plyzer.game

import com.danszzz.plyzer.analysis.UserMoveEvaluation
import com.github.bhlangonijr.chesslib.Board
import com.github.bhlangonijr.chesslib.Piece
import com.github.bhlangonijr.chesslib.PieceType
import com.github.bhlangonijr.chesslib.Side
import com.github.bhlangonijr.chesslib.Square
import com.github.bhlangonijr.chesslib.move.Move
import com.github.bhlangonijr.chesslib.move.MoveGenerator
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Manages chess rules, board state, move history, and preview navigation.
 */
class GameRepository {

    private val _gameState = MutableStateFlow(GameState())
    val gameState: StateFlow<GameState> = _gameState.asStateFlow()

    fun getBoard(): Board = _gameState.value.board.clone()

    fun resetGame(fen: String? = null) {
        val newBoard = Board()
        if (fen != null) {
            newBoard.loadFromFen(fen)
        }
        _gameState.value = GameState(
            board = newBoard,
            fen = newBoard.fen,
            sideToMove = newBoard.sideToMove,
            moveHistory = emptyList(),
            isCheck = newBoard.isKingAttacked,
            isCheckmate = newBoard.isMated,
            isStalemate = !newBoard.isKingAttacked && newBoard.legalMoves().isEmpty(),
            isDraw = newBoard.isDraw || newBoard.isInsufficientMaterial,
            gameResultText = null,
            lastMove = null,
            lastMoveSan = null,
            lastMoveEvaluation = null,
            previewIndex = null
        )
    }

    /**
     * Attempts to execute a move. Returns true if move is legal and executed.
     */
    fun makeMove(from: Square, to: Square, promotionPiece: Piece = Piece.NONE): Boolean {
        val currentBoard = _gameState.value.board.clone()
        val legalMoves = currentBoard.legalMoves()

        val move = Move(from, to, promotionPiece)
        val matchedMove = legalMoves.find {
            it.from == from && it.to == to && (promotionPiece == Piece.NONE || it.promotion == promotionPiece)
        } ?: return false

        val san = generateSan(currentBoard, matchedMove)
        val fenBefore = currentBoard.fen
        val side = currentBoard.sideToMove

        val success = currentBoard.doMove(matchedMove)
        if (!success) return false

        val fenAfter = currentBoard.fen
        val history = _gameState.value.moveHistory.toMutableList()
        val ply = history.size + 1
        val moveNumber = (ply + 1) / 2

        val playedMove = PlayedMove(
            moveNumber = moveNumber,
            ply = ply,
            side = side,
            move = matchedMove,
            san = san,
            fenBefore = fenBefore,
            fenAfter = fenAfter
        )
        history.add(playedMove)

        val isCheck = currentBoard.isKingAttacked
        val isMate = currentBoard.isMated
        val isStale = !currentBoard.isKingAttacked && currentBoard.legalMoves().isEmpty()
        val isDraw = currentBoard.isDraw || currentBoard.isInsufficientMaterial || isStale

        val resultText = when {
            isMate -> if (side == Side.WHITE) "Skakmat! Putih Menang (1-0)" else "Skakmat! Hitam Menang (0-1)"
            isStale -> "Stalemate / Remis (1/2-1/2)"
            isDraw -> "Remis (1/2-1/2)"
            else -> null
        }

        _gameState.value = GameState(
            board = currentBoard,
            fen = fenAfter,
            sideToMove = currentBoard.sideToMove,
            moveHistory = history,
            isCheck = isCheck,
            isCheckmate = isMate,
            isStalemate = isStale,
            isDraw = isDraw,
            gameResultText = resultText,
            lastMove = matchedMove,
            lastMoveSan = san,
            lastMoveEvaluation = null,
            previewIndex = null
        )
        return true
    }

    fun undoMove(): Boolean {
        val currentHistory = _gameState.value.moveHistory
        if (currentHistory.isEmpty()) return false

        val newHistory = currentHistory.dropLast(1)
        val newBoard = Board()
        if (newHistory.isNotEmpty()) {
            newBoard.loadFromFen(newHistory.last().fenAfter)
        }

        val lastPlayed = newHistory.lastOrNull()

        _gameState.value = GameState(
            board = newBoard,
            fen = newBoard.fen,
            sideToMove = newBoard.sideToMove,
            moveHistory = newHistory,
            isCheck = newBoard.isKingAttacked,
            isCheckmate = newBoard.isMated,
            isStalemate = !newBoard.isKingAttacked && newBoard.legalMoves().isEmpty(),
            isDraw = newBoard.isDraw || newBoard.isInsufficientMaterial,
            gameResultText = null,
            lastMove = lastPlayed?.move,
            lastMoveSan = lastPlayed?.san,
            lastMoveEvaluation = lastPlayed?.evaluation,
            previewIndex = null
        )
        return true
    }

    fun setPreviewIndex(index: Int?) {
        _gameState.value = _gameState.value.copy(previewIndex = index)
    }

    fun updateLastMoveEvaluation(evaluation: UserMoveEvaluation) {
        val current = _gameState.value
        val history = current.moveHistory.toMutableList()
        if (history.isNotEmpty()) {
            val lastIdx = history.lastIndex
            val updatedLast = history[lastIdx].copy(evaluation = evaluation)
            history[lastIdx] = updatedLast
        }
        _gameState.value = current.copy(
            moveHistory = history,
            lastMoveEvaluation = evaluation
        )
    }

    /**
     * Generates standard SAN (Standard Algebraic Notation) representation for a legal move.
     */
    fun generateSan(board: Board, move: Move): String {
        val piece = board.getPiece(move.from)
        val pieceType = piece.pieceType
        val legalMoves = board.legalMoves()

        val isCapture = board.getPiece(move.to) != Piece.NONE ||
                (pieceType == PieceType.PAWN && move.from.file != move.to.file)

        val cloneBoard = board.clone()
        cloneBoard.doMove(move)
        val isCheck = cloneBoard.isKingAttacked
        val isMate = cloneBoard.isMated

        val suffix = when {
            isMate -> "#"
            isCheck -> "+"
            else -> ""
        }

        // Castling
        if (pieceType == PieceType.KING) {
            if (move.from == Square.E1 && move.to == Square.G1) return "O-O$suffix"
            if (move.from == Square.E1 && move.to == Square.C1) return "O-O-O$suffix"
            if (move.from == Square.E8 && move.to == Square.G8) return "O-O$suffix"
            if (move.from == Square.E8 && move.to == Square.C8) return "O-O-O$suffix"
        }

        // Pawn move
        if (pieceType == PieceType.PAWN) {
            val fromFile = move.from.value().lowercase().substring(0, 1)
            val toSquareName = move.to.value().lowercase()
            val promotionSuffix = if (move.promotion != Piece.NONE) {
                "=" + move.promotion.pieceType.name.substring(0, 1)
            } else ""

            return if (isCapture) {
                "${fromFile}x${toSquareName}${promotionSuffix}${suffix}"
            } else {
                "${toSquareName}${promotionSuffix}${suffix}"
            }
        }

        // Piece move (N, B, R, Q, K)
        val pieceChar = when (pieceType) {
            PieceType.KNIGHT -> "N"
            PieceType.BISHOP -> "B"
            PieceType.ROOK -> "R"
            PieceType.QUEEN -> "Q"
            PieceType.KING -> "K"
            else -> ""
        }

        val destinationStr = move.to.value().lowercase()

        // Disambiguation check
        val ambiguousSamePieceMoves = legalMoves.filter {
            it.from != move.from && it.to == move.to && board.getPiece(it.from) == piece
        }

        val disambiguation = if (ambiguousSamePieceMoves.isNotEmpty()) {
            val sameFileExists = ambiguousSamePieceMoves.any { it.from.file == move.from.file }
            val sameRankExists = ambiguousSamePieceMoves.any { it.from.rank == move.from.rank }

            when {
                !sameFileExists -> move.from.file.name.lowercase()
                !sameRankExists -> move.from.rank.name.substring(5) // e.g. RANK_1 -> 1
                else -> move.from.value().lowercase()
            }
        } else ""

        val capStr = if (isCapture) "x" else ""
        return "${pieceChar}${disambiguation}${capStr}${destinationStr}${suffix}"
    }

    fun exportPgn(): String {
        val history = _gameState.value.moveHistory
        val sb = StringBuilder()
        sb.append("[Event \"Plyzer\"]\n")
        sb.append("[Site \"Android\"]\n")
        sb.append("[Date \"${java.text.SimpleDateFormat("yyyy.MM.dd", java.util.Locale.US).format(java.util.Date())}\"]\n")
        sb.append("[White \"User\"]\n")
        sb.append("[Black \"User\"]\n")
        sb.append("[Result \"${_gameState.value.gameResultText ?: "*"}\"]\n\n")

        for (i in history.indices step 2) {
            val moveNum = (i / 2) + 1
            val whiteMove = history[i].san
            val blackMove = history.getOrNull(i + 1)?.san ?: ""
            sb.append("$moveNum. $whiteMove $blackMove ".trimEnd()).append(" ")
        }
        return sb.toString().trim()
    }
}
