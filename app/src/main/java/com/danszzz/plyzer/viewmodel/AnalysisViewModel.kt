package com.danszzz.plyzer.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.danszzz.plyzer.R
import com.danszzz.plyzer.analysis.AnalysisCache
import com.danszzz.plyzer.analysis.CandidateLine
import com.danszzz.plyzer.analysis.MoveClassifier
import com.danszzz.plyzer.analysis.OpeningBook
import com.danszzz.plyzer.analysis.PositionAnalysisResult
import com.danszzz.plyzer.data.SettingsRepository
import com.danszzz.plyzer.engine.EngineEvent
import com.danszzz.plyzer.engine.StockfishEngine
import com.danszzz.plyzer.game.GameRepository
import com.danszzz.plyzer.game.GameState
import com.danszzz.plyzer.utils.UiText
import com.github.bhlangonijr.chesslib.Board
import com.github.bhlangonijr.chesslib.Piece
import com.github.bhlangonijr.chesslib.PieceType
import com.github.bhlangonijr.chesslib.Side
import com.github.bhlangonijr.chesslib.Square
import com.github.bhlangonijr.chesslib.move.Move
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap

data class AnalysisUiState(
    val gameState: GameState = GameState(),
    val settings: AppSettings = AppSettings(),
    val candidateLines: List<CandidateLine> = emptyList(),
    val currentDepth: Int = 0,
    val isAnalyzing: Boolean = false,
    val isLowDepth: Boolean = false,
    val engineError: String? = null,
    val rawLogLines: List<String> = emptyList(),
    val isLogPanelExpanded: Boolean = false,
    val selectedCandidateIndex: Int? = null,
    val selectedSquare: Square? = null,
    val legalMoveSquares: List<Square> = emptyList(),
    val promotionSquareFrom: Square? = null,
    val promotionSquareTo: Square? = null,
    val isBoardFlipped: Boolean = false,
    val userNotification: String? = null
)

class AnalysisViewModel(application: Application) : AndroidViewModel(application) {

    private val settingsRepository = SettingsRepository(application)
    private val gameRepository = GameRepository()
    private val engine = StockfishEngine(application)
    private val cache = AnalysisCache()

    private val _uiState = MutableStateFlow(AnalysisUiState())
    val uiState: StateFlow<AnalysisUiState> = _uiState.asStateFlow()

    private var activeGenerationId: Long = 0L
    private val currentDepthLines = ConcurrentHashMap<Int, CandidateLine>()
    private var lastObservedDepth = 0

    private var logCollectorJob: Job? = null
    private var eventCollectorJob: Job? = null
    private var lastCandidateUpdateTime = 0L

    init {
        OpeningBook.initialize(application)
        observeGameState()
        observeSettingsAndSavedSession()
    }

    private fun observeSettingsAndSavedSession() {
        viewModelScope.launch {
            // Restore UI state & active game state
            val (isLogExpanded, isFlipped) = settingsRepository.getUIState()
            val (savedFen, savedPgn) = settingsRepository.getSavedGame()

            if (!savedFen.isNullOrEmpty() && savedFen.isNotBlank()) {
                runCatching {
                    gameRepository.resetGame(savedFen)
                }
            }

            _uiState.update {
                it.copy(
                    isLogPanelExpanded = isLogExpanded,
                    isBoardFlipped = isFlipped
                )
            }

            // Observe persistent DataStore settings
            settingsRepository.settingsFlow.collect { persistentSettings ->
                val oldSettings = _uiState.value.settings
                _uiState.update { it.copy(settings = persistentSettings) }

                if (oldSettings.threads != persistentSettings.threads ||
                    oldSettings.hashMb != persistentSettings.hashMb ||
                    oldSettings.multiPv != persistentSettings.multiPv
                ) {
                    engine.applyOptions(persistentSettings.threads, persistentSettings.hashMb, persistentSettings.multiPv)
                    triggerAnalysisForCurrentPosition()
                }
            }
        }

        startEngineAndAnalysis()
    }


    private fun observeGameState() {
        viewModelScope.launch {
            gameRepository.gameState.collect { gState ->
                _uiState.update { it.copy(gameState = gState) }
            }
        }
    }

    private fun startEngineAndAnalysis() {
        viewModelScope.launch(Dispatchers.IO) {
            val settings = settingsRepository.loadInitialSettings()
            _uiState.update { it.copy(settings = settings) }

            val success = engine.startEngine(
                threads = settings.threads,
                hashMb = settings.hashMb,
                multiPv = settings.multiPv
            )

            if (success) {
                _uiState.update { it.copy(engineError = null) }
                listenEngineOutputs()
                triggerAnalysisForCurrentPosition()
            }
        }
    }

    private fun listenEngineOutputs() {
        logCollectorJob?.cancel()
        logCollectorJob = viewModelScope.launch(Dispatchers.Default) {
            var linesBuffer = mutableListOf<String>()
            var lastLogUpdate = System.currentTimeMillis()

            engine.rawLogFlow.collect { line ->
                linesBuffer.add(line)
                if (linesBuffer.size > 200) {
                    linesBuffer = linesBuffer.takeLast(200).toMutableList()
                }
                val now = System.currentTimeMillis()
                if (now - lastLogUpdate > 250) { // Throttle log state updates to 4 fps for smooth performance
                    lastLogUpdate = now
                    val snapshot = linesBuffer.toList()
                    _uiState.update { it.copy(rawLogLines = snapshot) }
                }
            }
        }

        eventCollectorJob?.cancel()
        eventCollectorJob = viewModelScope.launch(Dispatchers.Default) {
            engine.eventFlow.collect { event ->
                when (event) {
                    is EngineEvent.Error -> {
                        _uiState.update { it.copy(engineError = event.message, isAnalyzing = false) }
                    }
                    is EngineEvent.Info -> {
                        if (event.generationId == activeGenerationId) {
                            handleEngineInfo(event.infoLine)
                        }
                    }
                    is EngineEvent.BestMove -> {
                        if (event.generationId == activeGenerationId) {
                            _uiState.update { it.copy(isAnalyzing = false) }
                        }
                    }
                    else -> {}
                }
            }
        }
    }

    private fun handleEngineInfo(info: com.danszzz.plyzer.engine.EngineInfoLine) {
        if (info.pv.isEmpty()) return

        val currentBoard = _uiState.value.gameState.activeBoard
        val firstMoveUci = info.pv.first()
        val moveSan = convertUciToSan(currentBoard, firstMoveUci)

        val candidate = CandidateLine(
            multipv = info.multipv,
            moveUci = firstMoveUci,
            moveSan = moveSan,
            scoreCp = info.scoreCp,
            scoreMate = info.scoreMate,
            depth = info.depth,
            pv = info.pv
        )

        // Store candidate for current depth
        if (info.depth > lastObservedDepth) {
            lastObservedDepth = info.depth
            currentDepthLines.clear()
        }

        currentDepthLines[info.multipv] = candidate

        val targetMultiPv = _uiState.value.settings.multiPv
        val legalMovesCount = currentBoard.legalMoves().size
        val expectedLinesCount = minOf(targetMultiPv, legalMovesCount)
        val availableLines = currentDepthLines.values.toList()

        val now = System.currentTimeMillis()
        // Render candidates when expected lines count reached or 300ms passed
        if ((availableLines.size >= expectedLinesCount || (now - lastCandidateUpdateTime > 300)) &&
            info.depth >= _uiState.value.settings.minDepthForArrows
        ) {
            lastCandidateUpdateTime = now
            val sideToMove = currentBoard.sideToMove
            val ranked = MoveClassifier.rankCandidateLines(
                lines = availableLines,
                sideToMove = sideToMove,
                playerRating = _uiState.value.settings.playerRating
            )

            val finalCandidates = if (_uiState.value.settings.hideWorseCandidates) {
                ranked.filter { it.epLossVsBest <= _uiState.value.settings.hideCandidateEpThreshold }
            } else {
                ranked
            }

            _uiState.update {
                it.copy(
                    candidateLines = finalCandidates,
                    currentDepth = info.depth,
                    isAnalyzing = true
                )
            }

            val result = PositionAnalysisResult(
                fen = currentBoard.fen,
                candidateLines = ranked,
                depth = info.depth,
                bestMove = ranked.firstOrNull()?.moveUci,
                isComplete = false
            )
            cache.put(result)
        }
    }

    private fun triggerAnalysisForCurrentPosition() {
        val activeBoard = _uiState.value.gameState.activeBoard
        val fen = activeBoard.fen

        if (_uiState.value.gameState.isGameOver) {
            engine.stopAnalysis()
            _uiState.update { it.copy(candidateLines = emptyList(), isAnalyzing = false) }
            return
        }

        val cached = cache.get(fen)
        if (cached != null && cached.depth >= _uiState.value.settings.analysisDepth) {
            _uiState.update {
                it.copy(
                    candidateLines = cached.candidateLines,
                    currentDepth = cached.depth,
                    isAnalyzing = false
                )
            }
            return
        }

        currentDepthLines.clear()
        lastObservedDepth = 0

        val settings = _uiState.value.settings
        activeGenerationId = engine.startAnalysis(
            fen = fen,
            depth = settings.analysisDepth,
            movetimeMs = if (settings.useMovetimeLimit) settings.analysisMovetimeMs else 1500L,
            multiPv = settings.multiPv
        )
        _uiState.update { it.copy(isAnalyzing = true, candidateLines = cached?.candidateLines ?: emptyList()) }
    }

    fun onSquareTapped(square: Square) {
        val currentState = _uiState.value
        val selected = currentState.selectedSquare
        val board = currentState.gameState.activeBoard

        if (selected == null) {
            val piece = board.getPiece(square)
            if (piece != Piece.NONE && piece.pieceSide == board.sideToMove) {
                val legalSquares = board.legalMoves()
                    .filter { it.from == square }
                    .map { it.to }
                _uiState.update { it.copy(selectedSquare = square, legalMoveSquares = legalSquares) }
            }
        } else {
            if (selected == square) {
                _uiState.update { it.copy(selectedSquare = null, legalMoveSquares = emptyList()) }
                return
            }

            val legalMove = board.legalMoves().find { it.from == selected && it.to == square }
            if (legalMove != null) {
                val movedPiece = board.getPiece(selected)
                val isPawnPromotion = movedPiece.pieceType == PieceType.PAWN &&
                        (square.rank == com.github.bhlangonijr.chesslib.Rank.RANK_8 || square.rank == com.github.bhlangonijr.chesslib.Rank.RANK_1)

                if (isPawnPromotion) {
                    _uiState.update {
                        it.copy(
                            promotionSquareFrom = selected,
                            promotionSquareTo = square,
                            selectedSquare = null,
                            legalMoveSquares = emptyList()
                        )
                    }
                } else {
                    executeUserMove(selected, square, Piece.NONE)
                }
            } else {
                val piece = board.getPiece(square)
                if (piece != Piece.NONE && piece.pieceSide == board.sideToMove) {
                    val legalSquares = board.legalMoves()
                        .filter { it.from == square }
                        .map { it.to }
                    _uiState.update { it.copy(selectedSquare = square, legalMoveSquares = legalSquares) }
                } else {
                    _uiState.update { it.copy(selectedSquare = null, legalMoveSquares = emptyList()) }
                }
            }
        }
    }

    fun onPromotionSelected(promotionPiece: Piece) {
        val from = _uiState.value.promotionSquareFrom ?: return
        val to = _uiState.value.promotionSquareTo ?: return
        _uiState.update { it.copy(promotionSquareFrom = null, promotionSquareTo = null) }
        executeUserMove(from, to, promotionPiece)
    }

    private fun executeUserMove(from: Square, to: Square, promotionPiece: Piece) {
        val boardBefore = _uiState.value.gameState.activeBoard
        val fenBefore = boardBefore.fen
        val prevAnalysis = cache.get(fenBefore)

        val success = gameRepository.makeMove(from, to, promotionPiece)
        if (!success) return

        _uiState.update {
            it.copy(
                selectedSquare = null,
                legalMoveSquares = emptyList(),
                selectedCandidateIndex = null
            )
        }

        val playedMove = _uiState.value.gameState.moveHistory.lastOrNull() ?: return
        val opponentPrevLoss = _uiState.value.gameState.moveHistory.getOrNull(_uiState.value.gameState.moveHistory.size - 2)?.evaluation?.epLoss ?: 0.0

        // Classify move immediately with best available evaluation
        val initialEval = MoveClassifier.classifyMove(
            boardBefore = boardBefore,
            move = playedMove.move,
            san = playedMove.san,
            prevAnalysis = prevAnalysis,
            newAnalysis = null,
            opponentPrevLoss = opponentPrevLoss,
            playerRating = _uiState.value.settings.playerRating
        )
        gameRepository.updateLastMoveEvaluation(initialEval)

        val isLowDepth = prevAnalysis != null && prevAnalysis.depth < 12
        _uiState.update { it.copy(isLowDepth = isLowDepth) }

        // Auto-save game state (FEN & PGN)
        settingsRepository.saveGameState(
            fen = _uiState.value.gameState.activeFen,
            pgn = gameRepository.exportPgn()
        )

        // Start analysis for new position
        triggerAnalysisForCurrentPosition()
    }

    fun onUndoTapped() {
        val success = gameRepository.undoMove()
        if (success) {
            _uiState.update {
                it.copy(
                    selectedSquare = null,
                    legalMoveSquares = emptyList(),
                    selectedCandidateIndex = null
                )
            }
            settingsRepository.saveGameState(
                fen = _uiState.value.gameState.activeFen,
                pgn = gameRepository.exportPgn()
            )
            triggerAnalysisForCurrentPosition()
        }
    }

    fun onNewGameTapped() {
        gameRepository.resetGame()
        _uiState.update {
            it.copy(
                selectedSquare = null,
                legalMoveSquares = emptyList(),
                selectedCandidateIndex = null,
                userNotification = getApplication<Application>().getString(R.string.new_game_started)
            )
        }
        settingsRepository.saveGameState(
            fen = _uiState.value.gameState.activeFen,
            pgn = gameRepository.exportPgn()
        )
        triggerAnalysisForCurrentPosition()
    }

    fun onFlipBoardTapped() {
        val newFlipped = !_uiState.value.isBoardFlipped
        _uiState.update { it.copy(isBoardFlipped = newFlipped) }
        settingsRepository.saveUIState(
            isLogExpanded = _uiState.value.isLogPanelExpanded,
            isFlipped = newFlipped
        )
    }

    fun onCandidateTapped(index: Int?) {
        _uiState.update {
            it.copy(selectedCandidateIndex = if (it.selectedCandidateIndex == index) null else index)
        }
    }

    fun onSettingsChanged(newSettings: AppSettings) {
        val oldSettings = _uiState.value.settings
        _uiState.update { it.copy(settings = newSettings) }
        settingsRepository.updateSettings(newSettings)

        if (oldSettings.threads != newSettings.threads ||
            oldSettings.hashMb != newSettings.hashMb ||
            oldSettings.multiPv != newSettings.multiPv
        ) {
            viewModelScope.launch(Dispatchers.IO) {
                engine.applyOptions(newSettings.threads, newSettings.hashMb, newSettings.multiPv)
                triggerAnalysisForCurrentPosition()
            }
        }
    }

    fun resetSettingsToDefaults() {
        settingsRepository.resetToDefaults()
        val defaultSettings = AppSettings()
        _uiState.update { it.copy(settings = defaultSettings) }
        engine.applyOptions(defaultSettings.threads, defaultSettings.hashMb, defaultSettings.multiPv)
        triggerAnalysisForCurrentPosition()
    }

    fun toggleLogPanel() {
        val newExpanded = !_uiState.value.isLogPanelExpanded
        _uiState.update { it.copy(isLogPanelExpanded = newExpanded) }
        settingsRepository.saveUIState(
            isLogExpanded = newExpanded,
            isFlipped = _uiState.value.isBoardFlipped
        )
    }

    fun onRetryEngine() {
        _uiState.update { it.copy(engineError = null) }
        startEngineAndAnalysis()
    }

    fun clearNotification() {
        _uiState.update { it.copy(userNotification = null) }
    }

    fun onPasteFen(fen: String): Boolean {
        val cleanFen = fen.trim()
        return try {
            val testBoard = Board()
            testBoard.loadFromFen(cleanFen)
            gameRepository.resetGame(cleanFen)
            _uiState.update {
                it.copy(
                    selectedSquare = null,
                    legalMoveSquares = emptyList(),
                    selectedCandidateIndex = null,
                    userNotification = getApplication<Application>().getString(R.string.fen_pasted_success)
                )
            }
            settingsRepository.saveGameState(
                fen = cleanFen,
                pgn = gameRepository.exportPgn()
            )
            triggerAnalysisForCurrentPosition()
            true
        } catch (_: Exception) {
            _uiState.update { it.copy(userNotification = getApplication<Application>().getString(R.string.fen_invalid_format)) }
            false
        }
    }

    fun flushWritesOnStop() {
        viewModelScope.launch(Dispatchers.IO) {
            settingsRepository.flushWrites()
        }
    }

    private fun convertUciToSan(board: Board, uciMove: String): String {
        if (uciMove.length < 4) return uciMove
        try {
            val fromSquare = Square.fromValue(uciMove.substring(0, 2).uppercase())
            val toSquare = Square.fromValue(uciMove.substring(2, 4).uppercase())
            var promotion = Piece.NONE
            if (uciMove.length >= 5) {
                val promoChar = uciMove[4].lowercaseChar()
                val side = board.sideToMove
                promotion = when (promoChar) {
                    'q' -> if (side == Side.WHITE) Piece.WHITE_QUEEN else Piece.BLACK_QUEEN
                    'r' -> if (side == Side.WHITE) Piece.WHITE_ROOK else Piece.BLACK_ROOK
                    'b' -> if (side == Side.WHITE) Piece.WHITE_BISHOP else Piece.BLACK_BISHOP
                    'n' -> if (side == Side.WHITE) Piece.WHITE_KNIGHT else Piece.BLACK_KNIGHT
                    else -> Piece.NONE
                }
            }
            val matched = board.legalMoves().find {
                it.from == fromSquare && it.to == toSquare && (promotion == Piece.NONE || it.promotion == promotion)
            }
            if (matched != null) {
                return gameRepository.generateSan(board, matched)
            }
        } catch (_: Exception) {}
        return uciMove
    }

    fun getExportPgn(): String = gameRepository.exportPgn()

    fun getExportFen(): String = _uiState.value.gameState.activeFen

    override fun onCleared() {
        super.onCleared()
        engine.stopEngine()
    }
}
