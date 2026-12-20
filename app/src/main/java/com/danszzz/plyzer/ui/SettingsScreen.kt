package com.danszzz.plyzer.ui

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.danszzz.plyzer.R
import com.danszzz.plyzer.viewmodel.AppLanguage
import com.danszzz.plyzer.viewmodel.AppSettings
import com.danszzz.plyzer.viewmodel.ArrowColorScheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    currentSettings: AppSettings,
    onSettingsChanged: (AppSettings) -> Unit,
    onResetToDefaults: () -> Unit = {},
    onRequestRestart: () -> Unit,
    onBackTapped: () -> Unit
) {
    var settings by remember(currentSettings) { mutableStateOf(currentSettings) }
    var showRestartDialog by remember { mutableStateOf(false) }
    var showResetDialog by remember { mutableStateOf(false) }
    val context = LocalContext.current

    fun updateAndNotify(newSettings: AppSettings) {
        settings = newSettings
        onSettingsChanged(newSettings)
    }

    if (showRestartDialog) {
        AlertDialog(
            onDismissRequest = { showRestartDialog = false },
            title = { Text(stringResource(R.string.restart_dialog_title)) },
            text = { Text(stringResource(R.string.restart_dialog_message)) },
            confirmButton = {
                Button(
                    onClick = {
                        showRestartDialog = false
                        onRequestRestart()
                    }
                ) {
                    Text(stringResource(R.string.restart_now))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showRestartDialog = false
                    }
                ) {
                    Text(stringResource(R.string.restart_later))
                }
            }
        )
    }

    if (showResetDialog) {
        AlertDialog(
            onDismissRequest = { showResetDialog = false },
            title = { Text(stringResource(R.string.reset_defaults_title)) },
            text = { Text(stringResource(R.string.reset_defaults_message)) },
            confirmButton = {
                Button(
                    onClick = {
                        showResetDialog = false
                        onResetToDefaults()
                    }
                ) {
                    Text(stringResource(R.string.reset_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetDialog = false }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.settings_title)) },
                navigationIcon = {
                    IconButton(onClick = {
                        onSettingsChanged(settings)
                        onBackTapped()
                    }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.cancel))
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(16.dp)
                .verticalScroll(rememberScrollState())
        ) {
            Text(stringResource(R.string.settings_section_eval_player), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)

            // Rating Pemain
            Text(stringResource(R.string.settings_player_rating, settings.playerRating), style = MaterialTheme.typography.bodyLarge)
            Slider(
                value = settings.playerRating.toFloat(),
                onValueChange = { updateAndNotify(settings.copy(playerRating = it.toInt())) },
                valueRange = 400f..2800f,
                steps = 23
            )

            Spacer(modifier = Modifier.height(8.dp))
            // App Language Selection
            Text(stringResource(R.string.settings_app_language), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
            AppLanguage.entries.forEach { language ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp)
                ) {
                    RadioButton(
                        selected = settings.appLanguage == language,
                        onClick = {
                            if (settings.appLanguage != language) {
                                updateAndNotify(settings.copy(appLanguage = language))
                                val prefs = context.getSharedPreferences("locale_prefs", Context.MODE_PRIVATE)
                                prefs.edit().putString("app_language", language.tag).commit()
                                showRestartDialog = true
                            }
                        }
                    )
                    Text(
                        text = if (language == AppLanguage.ENGLISH) stringResource(R.string.settings_lang_english) else stringResource(R.string.settings_lang_indonesian),
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
            Text(stringResource(R.string.settings_section_arrows_display), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)

            // Piece Scale Slider (0.60 to 0.95)
            Text("Piece Scale: ${(settings.pieceScale * 100).toInt()}%", style = MaterialTheme.typography.bodyLarge)
            Slider(
                value = settings.pieceScale,
                onValueChange = { updateAndNotify(settings.copy(pieceScale = it)) },
                valueRange = 0.60f..0.95f,
                steps = 6
            )

            Spacer(modifier = Modifier.height(8.dp))
            // Piece Animation Speed Selection
            Text(stringResource(R.string.settings_piece_animation), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
            com.danszzz.plyzer.viewmodel.AnimationSpeed.entries.forEach { speed ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp)
                ) {
                    RadioButton(
                        selected = settings.animationSpeed == speed,
                        onClick = { updateAndNotify(settings.copy(animationSpeed = speed)) }
                    )
                    Text(stringResource(speed.labelRes), style = MaterialTheme.typography.bodyMedium)
                }
            }

            // MultiPV count
            Text(stringResource(R.string.settings_multipv_count, settings.multiPv), style = MaterialTheme.typography.bodyLarge)
            Slider(
                value = settings.multiPv.toFloat(),
                onValueChange = { updateAndNotify(settings.copy(multiPv = it.toInt())) },
                valueRange = 1f..5f,
                steps = 3
            )

            // Max visible arrows
            Text(stringResource(R.string.settings_max_arrows, settings.maxArrows), style = MaterialTheme.typography.bodyLarge)
            Slider(
                value = settings.maxArrows.toFloat(),
                onValueChange = { updateAndNotify(settings.copy(maxArrows = it.toInt())) },
                valueRange = 1f..5f,
                steps = 3
            )

            // Show score labels
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(stringResource(R.string.settings_show_score_labels), style = MaterialTheme.typography.bodyLarge)
                Switch(
                    checked = settings.showScoreLabels,
                    onCheckedChange = { updateAndNotify(settings.copy(showScoreLabels = it)) }
                )
            }

            // Show move name on arrows
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(stringResource(R.string.settings_show_move_name_on_arrows), style = MaterialTheme.typography.bodyLarge)
                Switch(
                    checked = settings.showMoveNameOnArrows,
                    onCheckedChange = { updateAndNotify(settings.copy(showMoveNameOnArrows = it)) }
                )
            }

            // Red arrows for bad moves
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(stringResource(R.string.settings_red_arrows_bad_moves), style = MaterialTheme.typography.bodyLarge)
                Switch(
                    checked = settings.showRedArrowForBadMoves,
                    onCheckedChange = { updateAndNotify(settings.copy(showRedArrowForBadMoves = it)) }
                )
            }

            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = stringResource(R.string.settings_score_explanation_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.outline,
                modifier = Modifier.padding(horizontal = 4.dp)
            )

            Spacer(modifier = Modifier.height(8.dp))
            // Arrow Color Scheme
            Text(stringResource(R.string.settings_arrow_color_preset), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
            ArrowColorScheme.entries.forEach { scheme ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp)
                ) {
                    RadioButton(
                        selected = settings.arrowColorScheme == scheme,
                        onClick = { updateAndNotify(settings.copy(arrowColorScheme = scheme)) }
                    )
                    Text(
                        text = if (scheme == ArrowColorScheme.CLASSIC) stringResource(R.string.settings_preset_classic) else stringResource(R.string.settings_preset_green),
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
            Text(stringResource(R.string.settings_section_analysis_limits), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)

            // Depth Limit
            Text(stringResource(R.string.settings_analysis_depth, settings.analysisDepth), style = MaterialTheme.typography.bodyLarge)
            Slider(
                value = settings.analysisDepth.toFloat(),
                onValueChange = { updateAndNotify(settings.copy(analysisDepth = it.toInt())) },
                valueRange = 8f..30f,
                steps = 21
            )

            // Min Depth for Arrows
            Text(stringResource(R.string.settings_min_depth_arrows, settings.minDepthForArrows), style = MaterialTheme.typography.bodyLarge)
            Slider(
                value = settings.minDepthForArrows.toFloat(),
                onValueChange = { updateAndNotify(settings.copy(minDepthForArrows = it.toInt())) },
                valueRange = 4f..15f,
                steps = 10
            )

            // Hide worse candidates
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(stringResource(R.string.settings_hide_worse_candidates), style = MaterialTheme.typography.bodyLarge)
                Switch(
                    checked = settings.hideWorseCandidates,
                    onCheckedChange = { updateAndNotify(settings.copy(hideWorseCandidates = it)) }
                )
            }

            if (settings.hideWorseCandidates) {
                Text(stringResource(R.string.settings_hide_threshold, settings.hideCandidateEpThreshold), style = MaterialTheme.typography.bodyMedium)
                Slider(
                    value = settings.hideCandidateEpThreshold.toFloat(),
                    onValueChange = { updateAndNotify(settings.copy(hideCandidateEpThreshold = it.toDouble())) },
                    valueRange = 0.05f..0.50f,
                    steps = 8
                )
            }

            Spacer(modifier = Modifier.height(16.dp))
            Text(stringResource(R.string.settings_section_engine_performance), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)

            // Threads
            Text(stringResource(R.string.settings_threads, settings.threads), style = MaterialTheme.typography.bodyLarge)
            Slider(
                value = settings.threads.toFloat(),
                onValueChange = { updateAndNotify(settings.copy(threads = it.toInt())) },
                valueRange = 1f..8f,
                steps = 6
            )

            // Hash MB
            Text(stringResource(R.string.settings_hash_memory, settings.hashMb), style = MaterialTheme.typography.bodyLarge)
            Slider(
                value = settings.hashMb.toFloat(),
                onValueChange = { updateAndNotify(settings.copy(hashMb = it.toInt())) },
                valueRange = 16f..256f,
                steps = 14
            )

            Spacer(modifier = Modifier.height(16.dp))
            OutlinedButton(
                onClick = { showResetDialog = true },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(stringResource(R.string.reset_defaults))
            }

            Spacer(modifier = Modifier.height(24.dp))
            Text(stringResource(R.string.about_title), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)

            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Start
            ) {
                androidx.compose.foundation.Image(
                    painter = androidx.compose.ui.res.painterResource(id = R.drawable.ic_launcher_foreground),
                    contentDescription = "Plyzer Logo",
                    modifier = Modifier.size(64.dp)
                )

                Spacer(modifier = Modifier.width(16.dp))

                Column {
                    Text(
                        text = stringResource(R.string.app_name),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "v${com.danszzz.plyzer.BuildConfig.VERSION_NAME}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = stringResource(R.string.about_powered_by),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.outline
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = stringResource(R.string.about_credits, com.danszzz.plyzer.utils.Credits.CREATOR, com.danszzz.plyzer.utils.Credits.AI_1, com.danszzz.plyzer.utils.Credits.AI_2),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2
                    )
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}
