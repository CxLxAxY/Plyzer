package com.danszzz.plyzer.analysis

import com.danszzz.plyzer.R
import com.danszzz.plyzer.utils.UiText
import com.github.bhlangonijr.chesslib.Board
import com.github.bhlangonijr.chesslib.Piece
import com.github.bhlangonijr.chesslib.PieceType
import com.github.bhlangonijr.chesslib.Side
import com.github.bhlangonijr.chesslib.Square
import com.github.bhlangonijr.chesslib.move.Move
import kotlin.math.abs

data class UserMoveEvaluation(
    val moveUci: String,
    val moveSan: String,
    val label: MoveLabel,
    val epLoss: Double,
    val epBefore: Double,
    val epAfter: Double,
    val engineBestMoveSan: String?,
    val isMissedWin: Boolean = false,
    val explanationText: UiText = UiText.StringResource(R.string.eval_exp_best),
    val baseLabel: MoveLabel = label,
    val trapDetail: String? = null
)

/**
 * Evaluates move quality using Expected Points (EP) loss, Book matching, 7 Brilliant gates, and 5 Tricky gates.
 */
object MoveClassifier {

    fun classifyMove(
        boardBefore: Board,
        move: Move,
        san: String,
        prevAnalysis: PositionAnalysisResult?,
        newAnalysis: PositionAnalysisResult?,
        opponentPrevLoss: Double = 0.0,
        playerRating: Int = ClassificationConfig.RATING_DEFAULT,
        shallowAnalysis: PositionAnalysisResult? = null
    ): UserMoveEvaluation {
        val moveUci = move.toString()

        val boardAfter = boardBefore.clone()
        boardAfter.doMove(move)

        val fenBefore = boardBefore.fen
        val fenAfter = boardAfter.fen

        val playerSide = boardBefore.sideToMove
        val opponentSide = if (playerSide == Side.WHITE) Side.BLACK else Side.WHITE

        // 1. CHECK BOOK FIRST
        if (OpeningBook.isBookMove(fenBefore, fenAfter)) {
            val openingName = OpeningBook.getOpeningName(fenAfter) ?: ""
            val exp = if (openingName.isNotBlank()) {
                UiText.StringResource(R.string.eval_exp_book, listOf(openingName))
            } else {
                UiText.StringResource(R.string.eval_exp_book_default)
            }
            return UserMoveEvaluation(
                moveUci = moveUci,
                moveSan = san,
                label = MoveLabel.BOOK,
                epLoss = 0.0,
                epBefore = 0.5,
                epAfter = 0.5,
                engineBestMoveSan = null,
                explanationText = exp
            )
        }

        // EP Before Move (from player's perspective)
        val rank1Before = prevAnalysis?.candidateLines?.firstOrNull()
        val epBefore = if (rank1Before != null) {
            ExpectedPoints.fromScore(rank1Before.scoreCp, rank1Before.scoreMate, playerRating)
        } else 0.5

        val engineBestSan = rank1Before?.moveSan ?: rank1Before?.moveUci

        // Candidate match in previous analysis
        val candidateMatch = prevAnalysis?.candidateLines?.find { it.moveUci == moveUci }

        // EP After Move (from player's perspective)
        val epAfter: Double = if (candidateMatch != null) {
            ExpectedPoints.fromScore(candidateMatch.scoreCp, candidateMatch.scoreMate, playerRating)
        } else if (newAnalysis != null && newAnalysis.candidateLines.isNotEmpty()) {
            val nextRank1 = newAnalysis.candidateLines.first()
            val cpUser = nextRank1.scoreCp?.unaryMinus()
            val mateUser = nextRank1.scoreMate?.unaryMinus()
            ExpectedPoints.fromScore(cpUser, mateUser, playerRating)
        } else {
            epBefore
        }

        val loss = (epBefore - epAfter).coerceAtLeast(0.0)

        // 2. CHECK MISS (X)
        val isMiss = opponentPrevLoss >= ClassificationConfig.MISS_OPPONENT_LOSS_MIN &&
                loss >= ClassificationConfig.MISS_USER_LOSS_MIN
        val isMissedWin = isMiss && (epBefore >= ClassificationConfig.FORCED_WIN_EP_MIN || (rank1Before?.scoreMate ?: 0) > 0)

        if (isMiss) {
            val exp = if (isMissedWin) {
                UiText.StringResource(R.string.eval_exp_missed_win, listOf(engineBestSan ?: ""))
            } else {
                UiText.StringResource(R.string.eval_exp_miss_general)
            }
            return UserMoveEvaluation(
                moveUci = moveUci,
                moveSan = san,
                label = MoveLabel.MISS,
                epLoss = loss,
                epBefore = epBefore,
                epAfter = epAfter,
                engineBestMoveSan = engineBestSan,
                isMissedWin = isMissedWin,
                explanationText = exp
            )
        }

        // 3. CHECK BRILLIANT (!!)
        val isBrilliant = checkBrilliantGates(
            boardBefore = boardBefore,
            move = move,
            fenBefore = fenBefore,
            fenAfter = fenAfter,
            loss = loss,
            epBefore = epBefore,
            epAfter = epAfter,
            prevAnalysis = prevAnalysis,
            newAnalysis = newAnalysis,
            candidateMatch = candidateMatch,
            shallowAnalysis = shallowAnalysis,
            playerSide = playerSide,
            opponentSide = opponentSide
        )

        if (isBrilliant) {
            return UserMoveEvaluation(
                moveUci = moveUci,
                moveSan = san,
                label = MoveLabel.BRILLIANT,
                epLoss = loss,
                epBefore = epBefore,
                epAfter = epAfter,
                engineBestMoveSan = engineBestSan,
                explanationText = UiText.StringResource(R.string.eval_exp_brilliant)
            )
        }

        // 4. CHECK GREAT (!)
        val isTopChoice = (candidateMatch != null && candidateMatch.multipv == 1) || loss <= ClassificationConfig.GREAT_MAX_LOSS
        val rank2Before = prevAnalysis?.candidateLines?.getOrNull(1)
        val rank2Ep = if (rank2Before != null) {
            ExpectedPoints.fromScore(rank2Before.scoreCp, rank2Before.scoreMate, playerRating)
        } else 0.0

        val isOnlyGoodMove = rank2Before != null && (epBefore - rank2Ep) >= ClassificationConfig.GREAT_MIN_SECOND_BEST_DIFF
        val isTurningPoint = epBefore <= ClassificationConfig.GREAT_TURNING_POINT_BEFORE_EP_MAX &&
                epAfter >= ClassificationConfig.GREAT_TURNING_POINT_AFTER_EP_MIN

        val isNotBook = !OpeningBook.isBookMove(fenBefore, fenAfter)
        val hasMinDepth = (prevAnalysis?.depth ?: 0) >= ClassificationConfig.BRILLIANT_MIN_DEPTH

        if (isNotBook && hasMinDepth && isTopChoice && (isOnlyGoodMove || isTurningPoint)) {
            val exp = if (isOnlyGoodMove) {
                UiText.StringResource(R.string.eval_exp_great_only)
            } else {
                UiText.StringResource(R.string.eval_exp_great_turning)
            }
            return UserMoveEvaluation(
                moveUci = moveUci,
                moveSan = san,
                label = MoveLabel.GREAT,
                epLoss = loss,
                epBefore = epBefore,
                epAfter = epAfter,
                engineBestMoveSan = engineBestSan,
                explanationText = exp
            )
        }

        // 5. BASE LOSS-BASED LABELS
        val standardLabel = when {
            loss < ClassificationConfig.LOSS_BEST_MAX || (candidateMatch != null && candidateMatch.multipv == 1) -> MoveLabel.BEST
            loss <= ClassificationConfig.LOSS_EXCELLENT_MAX -> MoveLabel.EXCELLENT
            loss <= ClassificationConfig.LOSS_GOOD_MAX -> MoveLabel.GOOD
            loss <= ClassificationConfig.LOSS_INACCURACY_MAX -> MoveLabel.INACCURACY
            loss <= ClassificationConfig.LOSS_MISTAKE_MAX -> MoveLabel.MISTAKE
            else -> MoveLabel.BLUNDER
        }

        // 6. CHECK TRICKY (!?)
        val (isTricky, trapDetail) = checkTrickyGates(
            boardBefore = boardBefore,
            move = move,
            standardLabel = standardLabel,
            epBefore = epBefore,
            epAfter = epAfter,
            prevAnalysis = prevAnalysis,
            newAnalysis = newAnalysis,
            shallowAnalysis = shallowAnalysis,
            playerSide = playerSide,
            opponentSide = opponentSide
        )

        if (isTricky) {
            val trickyExp = if (standardLabel == MoveLabel.GOOD) {
                UiText.StringResource(R.string.eval_exp_tricky_good)
            } else {
                UiText.StringResource(R.string.eval_exp_tricky_inaccuracy)
            }
            return UserMoveEvaluation(
                moveUci = moveUci,
                moveSan = san,
                label = MoveLabel.TRICKY,
                epLoss = loss,
                epBefore = epBefore,
                epAfter = epAfter,
                engineBestMoveSan = engineBestSan,
                explanationText = trickyExp,
                baseLabel = standardLabel,
                trapDetail = trapDetail
            )
        }

        val explanationUiText = when (standardLabel) {
            MoveLabel.BEST -> UiText.StringResource(R.string.eval_exp_best)
            MoveLabel.EXCELLENT -> UiText.StringResource(R.string.eval_exp_excellent)
            MoveLabel.GOOD -> UiText.StringResource(R.string.eval_exp_good)
            MoveLabel.INACCURACY -> UiText.StringResource(R.string.eval_exp_inaccuracy, listOf(loss))
            MoveLabel.MISTAKE -> UiText.StringResource(R.string.eval_exp_mistake, listOf(loss, engineBestSan ?: ""))
            MoveLabel.BLUNDER -> UiText.StringResource(R.string.eval_exp_blunder, listOf(loss, engineBestSan ?: ""))
            else -> UiText.StringResource(R.string.eval_exp_best)
        }

        return UserMoveEvaluation(
            moveUci = moveUci,
            moveSan = san,
            label = standardLabel,
            epLoss = loss,
            epBefore = epBefore,
            epAfter = epAfter,
            engineBestMoveSan = engineBestSan,
            explanationText = explanationUiText,
            baseLabel = standardLabel
        )
    }

    private fun checkTrickyGates(
        boardBefore: Board,
        move: Move,
        standardLabel: MoveLabel,
        epBefore: Double,
        epAfter: Double,
        prevAnalysis: PositionAnalysisResult?,
        newAnalysis: PositionAnalysisResult?,
        shallowAnalysis: PositionAnalysisResult?,
        playerSide: Side,
        opponentSide: Side
    ): Pair<Boolean, String?> {
        // T1: Base label must be GOOD or INACCURACY
        if (standardLabel !in ClassificationConfig.TRICKY_BASE_LABELS) return false to null

        // T2: Tactical Threat (a, b, or c)
        var trapType = ""

        // T2a: Sacrifice
        val matBefore = calculateMaterial(boardBefore, playerSide) - calculateMaterial(boardBefore, opponentSide)
        val simBoard = boardBefore.clone()
        simBoard.doMove(move)

        val pv = newAnalysis?.candidateLines?.firstOrNull()?.pv
        var netLoss = 0
        if (pv != null && pv.isNotEmpty()) {
            var plyCount = 0
            for (pvUci in pv) {
                if (plyCount >= 6) break
                val legalMove = parseAndFindMove(simBoard, pvUci) ?: break
                simBoard.doMove(legalMove)
                plyCount++
            }
            val matAfter = calculateMaterial(simBoard, playerSide) - calculateMaterial(simBoard, opponentSide)
            netLoss = matBefore - matAfter
        }

        val isSacrifice = netLoss >= ClassificationConfig.TRICKY_SACRIFICE_MIN && epAfter >= ClassificationConfig.TRICKY_POST_SACRIFICE_EP_MIN
        if (isSacrifice) {
            trapType = "Sacrifice"
        }

        // T2b: Fork
        val isFork = !isSacrifice && checkForkThreat(boardBefore, move, playerSide, opponentSide)
        if (isFork) {
            trapType = "Fork"
        }

        // T2c: Mate Threat
        val isMateThreat = !isSacrifice && !isFork && checkMateThreat(newAnalysis)
        if (isMateThreat) {
            trapType = "Mate threat"
        }

        if (!isSacrifice && !isFork && !isMateThreat) return false to null

        // T3: Opponent in Difficult Position (MultiPV gap in newAnalysis)
        if (newAnalysis == null || newAnalysis.candidateLines.size < 2) return false to null
        val oppRank1 = newAnalysis.candidateLines[0]
        val oppRank2 = newAnalysis.candidateLines[1]

        val oppEp1 = ExpectedPoints.fromScore(oppRank1.scoreCp, oppRank1.scoreMate)
        val oppEp2 = ExpectedPoints.fromScore(oppRank2.scoreCp, oppRank2.scoreMate)
        val gap12 = oppEp1 - oppEp2

        var oppDropCount = 0
        for (i in 1 until minOf(3, newAnalysis.candidateLines.size)) {
            val line = newAnalysis.candidateLines[i]
            val epI = ExpectedPoints.fromScore(line.scoreCp, line.scoreMate)
            if (oppEp1 - epI >= ClassificationConfig.TRICKY_RESPONSES_EP_DROP) {
                oppDropCount++
            }
        }

        val oppDifficult = gap12 >= ClassificationConfig.TRICKY_ONLY_MOVE_GAP || oppDropCount >= 2
        if (!oppDifficult) return false to null

        // T4: Hard to find at rating (shallow analysis)
        if (shallowAnalysis != null && shallowAnalysis.candidateLines.isNotEmpty()) {
            val shallowTop = shallowAnalysis.candidateLines.first()
            if (shallowTop.moveUci == move.toString()) return false to null
            val shallowMatch = shallowAnalysis.candidateLines.find { it.moveUci == move.toString() }
            if (shallowMatch != null) {
                val topEp = ExpectedPoints.fromScore(shallowTop.scoreCp, shallowTop.scoreMate)
                val moveEp = ExpectedPoints.fromScore(shallowMatch.scoreCp, shallowMatch.scoreMate)
                if ((topEp - moveEp) < ClassificationConfig.TRICKY_SHALLOW_EP_MARGIN) return false to null
            }
        }

        val bestResponseSan = oppRank1.moveSan
        val trapDetail = "$trapType ($bestResponseSan)"

        return true to trapDetail
    }

    private fun checkForkThreat(boardBefore: Board, move: Move, playerSide: Side, opponentSide: Side): Boolean {
        val sim = boardBefore.clone()
        sim.doMove(move)

        val attackerSq = move.to
        val attackerPiece = sim.getPiece(attackerSq)
        val attackerVal = getPieceValue(attackerPiece.pieceType)

        var attackedCount = 0
        for (sq in Square.entries) {
            if (sq == Square.NONE || sq == attackerSq) continue
            val target = sim.getPiece(sq)
            if (target != Piece.NONE && target.pieceSide == opponentSide) {
                if (sim.isSquareAttackedBy(listOf(sq), playerSide)) {
                    val targetVal = if (target.pieceType == PieceType.KING) 10 else getPieceValue(target.pieceType)
                    val isUndefended = !sim.isSquareAttackedBy(listOf(sq), opponentSide)
                    if (isUndefended || targetVal >= attackerVal) {
                        attackedCount++
                    }
                }
            }
        }
        return attackedCount >= 2
    }

    private fun checkMateThreat(newAnalysis: PositionAnalysisResult?): Boolean {
        if (newAnalysis == null) return false
        val rank1 = newAnalysis.candidateLines.firstOrNull() ?: return false
        val mate = rank1.scoreMate ?: return false
        return mate < 0 && abs(mate) <= ClassificationConfig.TRICKY_MATE_THREAT_PLY
    }

    private fun getPieceValue(type: PieceType): Int {
        return when (type) {
            PieceType.PAWN -> 1
            PieceType.KNIGHT -> 3
            PieceType.BISHOP -> 3
            PieceType.ROOK -> 5
            PieceType.QUEEN -> 9
            else -> 0
        }
    }

    private fun checkBrilliantGates(
        boardBefore: Board,
        move: Move,
        fenBefore: String,
        fenAfter: String,
        loss: Double,
        epBefore: Double,
        epAfter: Double,
        prevAnalysis: PositionAnalysisResult?,
        newAnalysis: PositionAnalysisResult?,
        candidateMatch: CandidateLine?,
        shallowAnalysis: PositionAnalysisResult?,
        playerSide: Side,
        opponentSide: Side
    ): Boolean {
        // G0: Opening Phase Gate - Brilliant BLOCKED during opening phase
        if (isOpeningPhase(boardBefore)) return false

        // G1: Not Book & Depth >= min depth (14)
        if (OpeningBook.isBookMove(fenBefore, fenAfter)) return false
        val depth = prevAnalysis?.depth ?: 0
        if (depth < ClassificationConfig.BRILLIANT_MIN_DEPTH) return false

        // G2: Quality: Top choice or loss <= 0.02
        val isTopChoice = (candidateMatch != null && candidateMatch.multipv == 1) || loss <= ClassificationConfig.BRILLIANT_MAX_LOSS
        if (!isTopChoice) return false

        // G5: Sound position
        if (epAfter < ClassificationConfig.EP_AFTER_MIN) return false
        if (epAfter < epBefore - 0.02) return false

        // G6: Not already winning
        if (epBefore >= ClassificationConfig.EP_BEFORE_MAX) return false
        if ((prevAnalysis?.candidateLines?.firstOrNull()?.scoreMate ?: 0) > 0) return false

        // G3 & G4: Material Sacrifice Gates
        val pv = newAnalysis?.candidateLines?.firstOrNull()?.pv
            ?: candidateMatch?.pv
            ?: return false

        if (pv.size < 4) return false

        val matBefore = calculateMaterial(boardBefore, playerSide) - calculateMaterial(boardBefore, opponentSide)

        // Simulate PV for quiet position
        val simBoard = boardBefore.clone()
        simBoard.doMove(move)

        var playerPieceLost = false
        var plyCount = 0

        for (pvUci in pv) {
            if (plyCount >= 10) break
            val legalMove = parseAndFindMove(simBoard, pvUci) ?: break

            val currentMover = simBoard.sideToMove
            val targetPiece = simBoard.getPiece(legalMove.to)

            if (currentMover == playerSide && targetPiece != Piece.NONE) {
                if (targetPiece.pieceType != PieceType.PAWN && targetPiece.pieceType != PieceType.NONE) {
                    playerPieceLost = true
                }
            }

            simBoard.doMove(legalMove)
            plyCount++

            if (simBoard.isMated) break

            if (plyCount >= 6) {
                val isQuiet = !simBoard.isKingAttacked &&
                        simBoard.getPiece(legalMove.to) == Piece.NONE &&
                        legalMove.promotion == Piece.NONE
                if (isQuiet) break
            }
        }

        if (!playerPieceLost) return false

        val matAfter = calculateMaterial(simBoard, playerSide) - calculateMaterial(simBoard, opponentSide)
        val netLoss = matBefore - matAfter

        // G3: Net loss >= 2
        if (netLoss < ClassificationConfig.SACRIFICE_MIN_NET) return false

        // G4: Not a simple trade or recapture
        if (matAfter >= matBefore - 1) return false

        // G7: Shallow analysis test ("hard to find")
        if (shallowAnalysis != null && shallowAnalysis.candidateLines.isNotEmpty()) {
            val shallowTop = shallowAnalysis.candidateLines.first()
            if (shallowTop.moveUci == move.toString()) return false
            val shallowMatch = shallowAnalysis.candidateLines.find { it.moveUci == move.toString() }
            if (shallowMatch != null) {
                val topEp = ExpectedPoints.fromScore(shallowTop.scoreCp, shallowTop.scoreMate)
                val moveEp = ExpectedPoints.fromScore(shallowMatch.scoreCp, shallowMatch.scoreMate)
                if ((topEp - moveEp) < ClassificationConfig.SHALLOW_EP_MARGIN) return false
            }
        }

        return true
    }

    fun isOpeningPhase(board: Board): Boolean {
        val fen = board.fen
        if (OpeningBook.isBookMove(fen, fen)) return true

        val fullmove = board.moveCounter
        if (fullmove > ClassificationConfig.OPENING_HARD_MAX) return false

        val nonPawnMat = calculateNonPawnMaterial(board)
        val devComplete = isDevelopmentComplete(board)

        if (fullmove <= ClassificationConfig.OPENING_SOFT_MAX && !devComplete && nonPawnMat > ClassificationConfig.EARLY_TRADE_THRESHOLD) {
            return true
        }

        return false
    }

    fun isDevelopmentComplete(board: Board): Boolean {
        val whiteMinors = countVacatedMinors(board, Side.WHITE)
        val blackMinors = countVacatedMinors(board, Side.BLACK)

        val whiteCastlingDoneOrLost = isCastlingDoneOrLost(board, Side.WHITE)
        val blackCastlingDoneOrLost = isCastlingDoneOrLost(board, Side.BLACK)

        val whiteComplete = whiteMinors >= ClassificationConfig.MIN_DEVELOPED_MINORS && whiteCastlingDoneOrLost
        val blackComplete = blackMinors >= ClassificationConfig.MIN_DEVELOPED_MINORS && blackCastlingDoneOrLost

        return whiteComplete && blackComplete
    }

    fun countVacatedMinors(board: Board, side: Side): Int {
        val startingSquares = if (side == Side.WHITE) {
            listOf(Square.B1, Square.C1, Square.F1, Square.G1)
        } else {
            listOf(Square.B8, Square.C8, Square.F8, Square.G8)
        }
        var vacated = 0
        for (sq in startingSquares) {
            val p = board.getPiece(sq)
            if (p == Piece.NONE || p.pieceSide != side) {
                vacated++
            }
        }
        return vacated
    }

    fun isCastlingDoneOrLost(board: Board, side: Side): Boolean {
        val kingSquare = board.getKingSquare(side)
        val hasCastled = if (side == Side.WHITE) {
            kingSquare == Square.G1 || kingSquare == Square.C1
        } else {
            kingSquare == Square.G8 || kingSquare == Square.C8
        }
        if (hasCastled) return true

        val rights = board.getCastleRight(side)
        return rights == null || rights == com.github.bhlangonijr.chesslib.CastleRight.NONE
    }

    fun calculateNonPawnMaterial(board: Board): Int {
        var total = 0
        for (sq in Square.entries) {
            if (sq == Square.NONE) continue
            val p = board.getPiece(sq)
            if (p != Piece.NONE) {
                val valPiece = when (p.pieceType) {
                    PieceType.KNIGHT -> 3
                    PieceType.BISHOP -> 3
                    PieceType.ROOK -> 5
                    PieceType.QUEEN -> 9
                    else -> 0
                }
                total += valPiece
            }
        }
        return total
    }

    fun calculateMaterial(board: Board, side: Side): Int {
        var total = 0
        for (sq in Square.entries) {
            if (sq == Square.NONE) continue
            val piece = board.getPiece(sq)
            if (piece != Piece.NONE && piece.pieceSide == side) {
                val pieceVal = when (piece.pieceType) {
                    PieceType.PAWN -> 1
                    PieceType.KNIGHT -> 3
                    PieceType.BISHOP -> 3
                    PieceType.ROOK -> 5
                    PieceType.QUEEN -> 9
                    else -> 0
                }
                total += pieceVal
            }
        }
        return total
    }

    private fun parseAndFindMove(board: Board, uci: String): Move? {
        if (uci.length < 4) return null
        return try {
            val from = Square.fromValue(uci.substring(0, 2).uppercase())
            val to = Square.fromValue(uci.substring(2, 4).uppercase())
            board.legalMoves().find { it.from == from && it.to == to }
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Ranks candidate lines based on scoreForMover (descending).
     */
    fun rankCandidateLines(
        lines: List<CandidateLine>,
        sideToMove: Side,
        playerRating: Int = ClassificationConfig.RATING_DEFAULT
    ): List<CandidateLine> {
        if (lines.isEmpty()) return emptyList()

        val sorted = lines.sortedWith { line1, line2 ->
            val s1 = calculateMoverScore(line1)
            val s2 = calculateMoverScore(line2)
            s2.compareTo(s1)
        }

        val rank1MoverEp = ExpectedPoints.fromScore(
            sorted.first().scoreCp,
            sorted.first().scoreMate,
            playerRating
        )

        return sorted.mapIndexed { index, line ->
            val moverEp = ExpectedPoints.fromScore(line.scoreCp, line.scoreMate, playerRating)
            val lossVsBest = (rank1MoverEp - moverEp).coerceAtLeast(0.0)

            val label = if (index == 0 || lossVsBest < ClassificationConfig.LOSS_BEST_MAX) {
                MoveLabel.BEST
            } else if (lossVsBest <= ClassificationConfig.LOSS_EXCELLENT_MAX) {
                MoveLabel.EXCELLENT
            } else if (lossVsBest <= ClassificationConfig.LOSS_GOOD_MAX) {
                MoveLabel.GOOD
            } else if (lossVsBest <= ClassificationConfig.LOSS_INACCURACY_MAX) {
                MoveLabel.INACCURACY
            } else if (lossVsBest <= ClassificationConfig.LOSS_MISTAKE_MAX) {
                MoveLabel.MISTAKE
            } else {
                MoveLabel.BLUNDER
            }

            line.copy(
                multipv = index + 1,
                expectedPoints = moverEp,
                epLossVsBest = lossVsBest,
                label = label
            )
        }
    }

    private fun calculateMoverScore(line: CandidateLine): Double {
        if (line.scoreMate != null) {
            val mate = line.scoreMate
            return if (mate > 0) 100000.0 - mate else -100000.0 - mate
        }
        return (line.scoreCp ?: 0).toDouble()
    }
}
