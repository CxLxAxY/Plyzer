package com.danszzz.plyzer.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.res.Configuration
import android.os.Build
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.danszzz.plyzer.R
import com.danszzz.plyzer.viewmodel.AnalysisViewModel
import com.github.bhlangonijr.chesslib.Square

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(
    viewModel: AnalysisViewModel,
    onRequestRestart: () -> Unit = {}
) {
    val uiState by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }

    var isSettingsOpen by remember { mutableStateOf(false) }
    var isMenuExpanded by remember { mutableStateOf(false) }
    var isPasteFenDialogOpen by remember { mutableStateOf(false) }
    var pasteFenText by remember { mutableStateOf("") }

    val configuration = LocalConfiguration.current
    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE

    LaunchedEffect(uiState.userNotification) {
        val msg = uiState.userNotification
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearNotification()
        }
    }

    if (isSettingsOpen) {
        SettingsScreen(
            currentSettings = uiState.settings,
            onSettingsChanged = { viewModel.onSettingsChanged(it) },
            onResetToDefaults = { viewModel.resetSettingsToDefaults() },
            onRequestRestart = onRequestRestart,
            onBackTapped = { isSettingsOpen = false }
        )
        return
    }

    // Engine error dialog with Retry button
    if (uiState.engineError != null) {
        AlertDialog(
            onDismissRequest = {},
            title = { Text(stringResource(R.string.engine_error_title), color = MaterialTheme.colorScheme.error) },
            text = { Text(uiState.engineError ?: "") },
            confirmButton = {
                Button(onClick = { viewModel.onRetryEngine() }) {
                    Text(stringResource(R.string.retry_engine))
                }
            }
        )
    }

    // Pawn Promotion Dialog
    if (uiState.promotionSquareFrom != null && uiState.promotionSquareTo != null) {
        PromotionDialog(
            sideToMove = uiState.gameState.activeBoard.sideToMove,
            onPieceSelected = { viewModel.onPromotionSelected(it) },
            onDismiss = {}
        )
    }

    // Paste FEN Dialog
    if (isPasteFenDialogOpen) {
        AlertDialog(
            onDismissRequest = { isPasteFenDialogOpen = false },
            title = { Text(stringResource(R.string.paste_fen_dialog_title)) },
            text = {
                Column {
                    OutlinedTextField(
                        value = pasteFenText,
                        onValueChange = { pasteFenText = it },
                        label = { Text(stringResource(R.string.paste_fen_hint)) },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val success = viewModel.onPasteFen(pasteFenText)
                        if (success) {
                            isPasteFenDialogOpen = false
                            pasteFenText = ""
                        }
                    }
                ) {
                    Text(stringResource(R.string.paste))
                }
            },
            dismissButton = {
                TextButton(onClick = { isPasteFenDialogOpen = false }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = stringResource(R.string.app_name),
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.titleMedium
                    )
                },
                actions = {
                    IconButton(onClick = { viewModel.onUndoTapped() }) {
                        Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = stringResource(R.string.action_undo))
                    }
                    IconButton(onClick = { viewModel.onFlipBoardTapped() }) {
                        Icon(Icons.Default.Refresh, contentDescription = stringResource(R.string.action_flip))
                    }
                    IconButton(onClick = { viewModel.onNewGameTapped() }) {
                        Icon(Icons.Default.Add, contentDescription = stringResource(R.string.action_new_game))
                    }
                    Box {
                        IconButton(onClick = { isMenuExpanded = true }) {
                            Icon(Icons.Default.MoreVert, contentDescription = "More Options")
                        }
                        DropdownMenu(
                            expanded = isMenuExpanded,
                            onDismissRequest = { isMenuExpanded = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.action_copy_fen)) },
                                leadingIcon = { Icon(Icons.Default.ContentCopy, contentDescription = null) },
                                onClick = {
                                    isMenuExpanded = false
                                    runCatching {
                                        val fen = viewModel.getExportFen()
                                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                        clipboard.setPrimaryClip(ClipData.newPlainText("Chess FEN", fen))
                                        if (Build.VERSION.SDK_INT < 33) {
                                            Toast.makeText(context, context.getString(R.string.fen_copied), Toast.LENGTH_SHORT).show()
                                        }
                                    }
                                }
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.action_copy_pgn)) },
                                leadingIcon = { Icon(Icons.Default.ContentCopy, contentDescription = null) },
                                onClick = {
                                    isMenuExpanded = false
                                    runCatching {
                                        val pgn = viewModel.getExportPgn()
                                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                        clipboard.setPrimaryClip(ClipData.newPlainText("Chess PGN", pgn))
                                        if (Build.VERSION.SDK_INT < 33) {
                                            Toast.makeText(context, context.getString(R.string.pgn_copied), Toast.LENGTH_SHORT).show()
                                        }
                                    }
                                }
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.action_paste_fen)) },
                                leadingIcon = { Icon(Icons.Default.ContentPaste, contentDescription = null) },
                                onClick = {
                                    isMenuExpanded = false
                                    runCatching {
                                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                        val clipData = clipboard.primaryClip
                                        val pasted = if (clipData != null && clipData.itemCount > 0) {
                                            clipData.getItemAt(0).coerceToText(context)?.toString() ?: ""
                                        } else ""
                                        pasteFenText = pasted
                                    }
                                    isPasteFenDialogOpen = true
                                }
                            )
                        }
                    }
                    IconButton(onClick = { isSettingsOpen = true }) {
                        Icon(Icons.Default.Settings, contentDescription = stringResource(R.string.action_settings))
                    }
                }
            )
        }
    ) { innerPadding ->
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 6.dp)
        ) {
            val totalWidth = maxWidth
            val totalHeight = maxHeight

            if (isLandscape) {
                // Landscape Layout
                Row(
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val boardSideDp = minOf(totalWidth * 0.5f, totalHeight)

                    Row(
                        modifier = Modifier.width(boardSideDp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        EvalBar(
                            topCandidate = uiState.candidateLines.firstOrNull(),
                            sideToMove = uiState.gameState.activeBoard.sideToMove,
                            isFlipped = uiState.isBoardFlipped,
                            modifier = Modifier.padding(end = 4.dp)
                        )

                        BoardView(
                            board = uiState.gameState.activeBoard,
                            selectedSquare = uiState.selectedSquare,
                            legalMoveSquares = uiState.legalMoveSquares,
                            lastMove = uiState.gameState.lastMove,
                            lastMoveEval = uiState.gameState.lastMoveEvaluation,
                            candidateLines = uiState.candidateLines,
                            maxArrows = uiState.settings.maxArrows,
                            showScoreLabels = uiState.settings.showScoreLabels,
                            showMoveNameOnArrows = uiState.settings.showMoveNameOnArrows,
                            arrowColorScheme = uiState.settings.arrowColorScheme,
                            isFlipped = uiState.isBoardFlipped,
                            selectedCandidateIndex = uiState.selectedCandidateIndex,
                            onSquareTapped = { viewModel.onSquareTapped(it) },
                            pieceScale = uiState.settings.pieceScale,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        MoveFeedbackCard(
                            evaluation = uiState.gameState.lastMoveEvaluation,
                            playedMove = uiState.gameState.moveHistory.lastOrNull(),
                            isLowDepth = uiState.isLowDepth
                        )

                        CandidatePanel(
                            candidateLines = uiState.candidateLines,
                            currentDepth = uiState.currentDepth,
                            isAnalyzing = uiState.isAnalyzing,
                            sideToMove = uiState.gameState.activeBoard.sideToMove,
                            selectedCandidateIndex = uiState.selectedCandidateIndex,
                            onCandidateTapped = { viewModel.onCandidateTapped(it) }
                        )

                        MoveList(
                            moveHistory = uiState.gameState.moveHistory,
                            previewIndex = uiState.gameState.previewIndex,
                            onMoveTapped = { viewModel.onSquareTapped(Square.NONE) }
                        )

                        EngineLogPanel(
                            logLines = uiState.rawLogLines,
                            isExpanded = uiState.isLogPanelExpanded,
                            onToggleExpand = { viewModel.toggleLogPanel() },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            } else {
                // Portrait Fit-To-Screen Layout: NO root verticalScroll!
                val evalBarWidthDp = 22.dp
                val fixedBelowDp = 52.dp + (22.dp + (uiState.candidateLines.size * 28).dp) + 36.dp + 20.dp + (if (uiState.isLogPanelExpanded) 96.dp else 36.dp)
                val availableWidthDp = totalWidth - evalBarWidthDp - 8.dp
                val availableHeightDp = totalHeight - fixedBelowDp

                val boardSideDp = minOf(availableWidthDp, availableHeightDp).coerceAtLeast(180.dp)

                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    // Papan & Eval Bar Area
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(boardSideDp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        EvalBar(
                            topCandidate = uiState.candidateLines.firstOrNull(),
                            sideToMove = uiState.gameState.activeBoard.sideToMove,
                            isFlipped = uiState.isBoardFlipped,
                            modifier = Modifier.padding(end = 4.dp)
                        )

                        BoardView(
                            board = uiState.gameState.activeBoard,
                            selectedSquare = uiState.selectedSquare,
                            legalMoveSquares = uiState.legalMoveSquares,
                            lastMove = uiState.gameState.lastMove,
                            lastMoveEval = uiState.gameState.lastMoveEvaluation,
                            candidateLines = uiState.candidateLines,
                            maxArrows = uiState.settings.maxArrows,
                            showScoreLabels = uiState.settings.showScoreLabels,
                            showMoveNameOnArrows = uiState.settings.showMoveNameOnArrows,
                            arrowColorScheme = uiState.settings.arrowColorScheme,
                            isFlipped = uiState.isBoardFlipped,
                            selectedCandidateIndex = uiState.selectedCandidateIndex,
                            onSquareTapped = { viewModel.onSquareTapped(it) },
                            pieceScale = uiState.settings.pieceScale,
                            modifier = Modifier.width(boardSideDp)
                        )
                    }

                    MoveFeedbackCard(
                        evaluation = uiState.gameState.lastMoveEvaluation,
                        playedMove = uiState.gameState.moveHistory.lastOrNull(),
                        isLowDepth = uiState.isLowDepth
                    )

                    CandidatePanel(
                        candidateLines = uiState.candidateLines,
                        currentDepth = uiState.currentDepth,
                        isAnalyzing = uiState.isAnalyzing,
                        sideToMove = uiState.gameState.activeBoard.sideToMove,
                        selectedCandidateIndex = uiState.selectedCandidateIndex,
                        onCandidateTapped = { viewModel.onCandidateTapped(it) }
                    )

                    MoveList(
                        moveHistory = uiState.gameState.moveHistory,
                        previewIndex = uiState.gameState.previewIndex,
                        onMoveTapped = { viewModel.onSquareTapped(Square.NONE) }
                    )

                    EngineLogPanel(
                        logLines = uiState.rawLogLines,
                        isExpanded = uiState.isLogPanelExpanded,
                        onToggleExpand = { viewModel.toggleLogPanel() },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}
