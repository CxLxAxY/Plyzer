package com.danszzz.plyzer.data

import android.content.Context
import android.util.Log
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.danszzz.plyzer.BuildConfig
import com.danszzz.plyzer.viewmodel.AnimationSpeed
import com.danszzz.plyzer.viewmodel.AppLanguage
import com.danszzz.plyzer.viewmodel.AppSettings
import com.danszzz.plyzer.viewmodel.ArrowColorScheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

object SettingsKeys {
    val PLAYER_RATING = intPreferencesKey("player_rating")
    val APP_LANGUAGE = stringPreferencesKey("app_language")
    val ANIMATION_SPEED = stringPreferencesKey("animation_speed")
    val MULTI_PV = intPreferencesKey("multi_pv")
    val MAX_ARROWS = intPreferencesKey("max_arrows")
    val SHOW_SCORE_LABELS = booleanPreferencesKey("show_score_labels")
    val SHOW_MOVE_NAME_ON_ARROWS = booleanPreferencesKey("show_move_name_on_arrows")
    val ARROW_COLOR_SCHEME = stringPreferencesKey("arrow_color_scheme")
    val SHOW_RED_ARROW_BAD_MOVES = booleanPreferencesKey("show_red_arrow_bad_moves")
    val PIECE_SCALE = floatPreferencesKey("piece_scale")
    val ANALYSIS_DEPTH = intPreferencesKey("analysis_depth")
    val USE_MOVETIME_LIMIT = booleanPreferencesKey("use_movetime_limit")
    val ANALYSIS_MOVETIME_MS = longPreferencesKey("analysis_movetime_ms")
    val THREADS = intPreferencesKey("threads")
    val HASH_MB = intPreferencesKey("hash_mb")
    val MIN_DEPTH_FOR_ARROWS = intPreferencesKey("min_depth_for_arrows")
    val HIDE_WORSE_CANDIDATES = booleanPreferencesKey("hide_worse_candidates")
    val HIDE_CANDIDATE_EP_THRESHOLD = doublePreferencesKey("hide_candidate_ep_threshold")
    val IS_LOG_PANEL_EXPANDED = booleanPreferencesKey("is_log_panel_expanded")
    val IS_BOARD_FLIPPED = booleanPreferencesKey("is_board_flipped")
    val ACTIVE_FEN = stringPreferencesKey("active_fen")
    val ACTIVE_PGN = stringPreferencesKey("active_pgn")
}

class SettingsRepository(private val context: Context) {

    private val dataStore = context.settingsDataStore
    private val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    val settingsFlow: Flow<AppSettings> = dataStore.data.map { prefs ->
        val defaults = AppSettings()

        val rating = (prefs[SettingsKeys.PLAYER_RATING] ?: defaults.playerRating).coerceIn(400, 2800)

        val langStr = prefs[SettingsKeys.APP_LANGUAGE]
        val language = runCatching { AppLanguage.valueOf(langStr ?: "") }.getOrDefault(defaults.appLanguage)

        val speedStr = prefs[SettingsKeys.ANIMATION_SPEED]
        val animSpeed = runCatching { AnimationSpeed.valueOf(speedStr ?: "") }.getOrDefault(defaults.animationSpeed)

        val schemeStr = prefs[SettingsKeys.ARROW_COLOR_SCHEME]
        val arrowScheme = runCatching { ArrowColorScheme.valueOf(schemeStr ?: "") }.getOrDefault(defaults.arrowColorScheme)

        val settings = AppSettings(
            playerRating = rating,
            appLanguage = language,
            animationSpeed = animSpeed,
            multiPv = (prefs[SettingsKeys.MULTI_PV] ?: defaults.multiPv).coerceIn(1, 5),
            maxArrows = (prefs[SettingsKeys.MAX_ARROWS] ?: defaults.maxArrows).coerceIn(1, 5),
            showScoreLabels = prefs[SettingsKeys.SHOW_SCORE_LABELS] ?: defaults.showScoreLabels,
            showMoveNameOnArrows = prefs[SettingsKeys.SHOW_MOVE_NAME_ON_ARROWS] ?: defaults.showMoveNameOnArrows,
            arrowColorScheme = arrowScheme,
            analysisDepth = (prefs[SettingsKeys.ANALYSIS_DEPTH] ?: defaults.analysisDepth).coerceIn(8, 30),
            useMovetimeLimit = prefs[SettingsKeys.USE_MOVETIME_LIMIT] ?: defaults.useMovetimeLimit,
            analysisMovetimeMs = (prefs[SettingsKeys.ANALYSIS_MOVETIME_MS] ?: defaults.analysisMovetimeMs).coerceIn(100L, 10000L),
            threads = (prefs[SettingsKeys.THREADS] ?: defaults.threads).coerceIn(1, 16),
            hashMb = (prefs[SettingsKeys.HASH_MB] ?: defaults.hashMb).coerceIn(16, 1024),
            minDepthForArrows = (prefs[SettingsKeys.MIN_DEPTH_FOR_ARROWS] ?: defaults.minDepthForArrows).coerceIn(4, 20),
            hideWorseCandidates = prefs[SettingsKeys.HIDE_WORSE_CANDIDATES] ?: defaults.hideWorseCandidates,
            hideCandidateEpThreshold = (prefs[SettingsKeys.HIDE_CANDIDATE_EP_THRESHOLD] ?: defaults.hideCandidateEpThreshold).coerceIn(0.01, 0.50),
            pieceScale = (prefs[SettingsKeys.PIECE_SCALE] ?: defaults.pieceScale).coerceIn(0.60f, 0.95f),
            showRedArrowForBadMoves = prefs[SettingsKeys.SHOW_RED_ARROW_BAD_MOVES] ?: defaults.showRedArrowForBadMoves
        )

        if (BuildConfig.DEBUG) {
            Log.d("PlyzerSettings", "Settings read from DataStore: $settings")
        }

        settings
    }

    val stateFlow: StateFlow<AppSettings?> = settingsFlow.stateIn(
        scope = applicationScope,
        started = SharingStarted.Eagerly,
        initialValue = null
    )

    suspend fun loadInitialSettings(): AppSettings {
        val loaded = settingsFlow.first()
        if (BuildConfig.DEBUG) {
            Log.d("PlyzerSettings", "Initial settings pre-main load completed: $loaded")
        }
        return loaded
    }

    fun updateSettings(newSettings: AppSettings) {
        applicationScope.launch {
            dataStore.edit { prefs ->
                prefs[SettingsKeys.PLAYER_RATING] = newSettings.playerRating
                prefs[SettingsKeys.APP_LANGUAGE] = newSettings.appLanguage.name
                prefs[SettingsKeys.ANIMATION_SPEED] = newSettings.animationSpeed.name
                prefs[SettingsKeys.MULTI_PV] = newSettings.multiPv
                prefs[SettingsKeys.MAX_ARROWS] = newSettings.maxArrows
                prefs[SettingsKeys.SHOW_SCORE_LABELS] = newSettings.showScoreLabels
                prefs[SettingsKeys.SHOW_MOVE_NAME_ON_ARROWS] = newSettings.showMoveNameOnArrows
                prefs[SettingsKeys.ARROW_COLOR_SCHEME] = newSettings.arrowColorScheme.name
                prefs[SettingsKeys.SHOW_RED_ARROW_BAD_MOVES] = newSettings.showRedArrowForBadMoves
                prefs[SettingsKeys.PIECE_SCALE] = newSettings.pieceScale
                prefs[SettingsKeys.ANALYSIS_DEPTH] = newSettings.analysisDepth
                prefs[SettingsKeys.USE_MOVETIME_LIMIT] = newSettings.useMovetimeLimit
                prefs[SettingsKeys.ANALYSIS_MOVETIME_MS] = newSettings.analysisMovetimeMs
                prefs[SettingsKeys.THREADS] = newSettings.threads
                prefs[SettingsKeys.HASH_MB] = newSettings.hashMb
                prefs[SettingsKeys.MIN_DEPTH_FOR_ARROWS] = newSettings.minDepthForArrows
                prefs[SettingsKeys.HIDE_WORSE_CANDIDATES] = newSettings.hideWorseCandidates
                prefs[SettingsKeys.HIDE_CANDIDATE_EP_THRESHOLD] = newSettings.hideCandidateEpThreshold

                if (BuildConfig.DEBUG) {
                    Log.d("PlyzerSettings", "Auto-saved updated settings to DataStore: $newSettings")
                }
            }
        }
    }

    fun saveUIState(isLogExpanded: Boolean, isFlipped: Boolean) {
        applicationScope.launch {
            dataStore.edit { prefs ->
                prefs[SettingsKeys.IS_LOG_PANEL_EXPANDED] = isLogExpanded
                prefs[SettingsKeys.IS_BOARD_FLIPPED] = isFlipped
            }
        }
    }

    suspend fun getUIState(): Pair<Boolean, Boolean> {
        val prefs = dataStore.data.first()
        val isExpanded = prefs[SettingsKeys.IS_LOG_PANEL_EXPANDED] ?: false
        val isFlipped = prefs[SettingsKeys.IS_BOARD_FLIPPED] ?: false
        return isExpanded to isFlipped
    }

    fun saveGameState(fen: String, pgn: String) {
        applicationScope.launch {
            dataStore.edit { prefs ->
                prefs[SettingsKeys.ACTIVE_FEN] = fen
                prefs[SettingsKeys.ACTIVE_PGN] = pgn
            }
        }
    }

    suspend fun getSavedGame(): Pair<String?, String?> {
        val prefs = dataStore.data.first()
        val fen = prefs[SettingsKeys.ACTIVE_FEN]
        val pgn = prefs[SettingsKeys.ACTIVE_PGN]
        return fen to pgn
    }

    fun resetToDefaults() {
        applicationScope.launch {
            dataStore.edit { prefs ->
                prefs.clear()
            }
            if (BuildConfig.DEBUG) {
                Log.d("PlyzerSettings", "Settings reset to defaults")
            }
        }
    }

    suspend fun flushWrites() {
        withTimeoutOrNull(500L) {
            dataStore.data.first()
        }
    }
}
