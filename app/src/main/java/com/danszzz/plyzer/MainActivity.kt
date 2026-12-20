package com.danszzz.plyzer

import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.os.Bundle
import android.os.Process
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import com.danszzz.plyzer.ui.IntroScreen
import com.danszzz.plyzer.ui.MainScreen
import com.danszzz.plyzer.ui.theme.PlyzerTheme
import com.danszzz.plyzer.utils.CrashHandler
import com.danszzz.plyzer.utils.IntroState
import com.danszzz.plyzer.viewmodel.AnalysisViewModel
import java.util.Locale

class MainActivity : AppCompatActivity() {
    private val viewModel: AnalysisViewModel by viewModels()

    override fun attachBaseContext(newBase: Context) {
        val prefs = newBase.getSharedPreferences("locale_prefs", Context.MODE_PRIVATE)
        val langTag = prefs.getString("app_language", "en") ?: "en"
        val locale = Locale(langTag)
        Locale.setDefault(locale)

        val config = Configuration(newBase.resources.configuration)
        config.setLocale(locale)
        val localizedContext = newBase.createConfigurationContext(config)
        super.attachBaseContext(localizedContext)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)

        val skipIntroOnce = intent.getBooleanExtra("skip_intro_once", false)
        if (skipIntroOnce) {
            IntroState.hasPlayedInProcess = true
        }

        enableEdgeToEdge()

        val previousCrashLog = CrashHandler.getAndClearCrashLog(this)

        setContent {
            val uiState by viewModel.uiState.collectAsState()
            var crashLogToShow by remember { mutableStateOf(previousCrashLog) }
            var isIntroCompleted by remember { mutableStateOf(IntroState.hasPlayedInProcess) }

            PlyzerTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    Crossfade(
                        targetState = isIntroCompleted || IntroState.hasPlayedInProcess,
                        animationSpec = tween(durationMillis = 300),
                        label = "IntroToMainCrossfade"
                    ) { completed ->
                        if (!completed) {
                            IntroScreen(
                                onIntroFinished = {
                                    IntroState.hasPlayedInProcess = true
                                    isIntroCompleted = true
                                }
                            )
                        } else {
                            MainScreen(
                                viewModel = viewModel,
                                onRequestRestart = { restartApp() }
                            )
                        }
                    }

                    crashLogToShow?.let { crashLog ->
                        AlertDialog(
                            onDismissRequest = { crashLogToShow = null },
                            title = { Text("Aplikasi Sebelumnya Berhenti") },
                            text = { Text("Aplikasi sebelumnya mengalami kesalahan. Salin laporan error?\n\n${crashLog.take(300)}...") },
                            confirmButton = {
                                Button(
                                    onClick = {
                                        runCatching {
                                            val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                                            clipboard.setPrimaryClip(android.content.ClipData.newPlainText("Crash Log", crashLog))
                                            android.widget.Toast.makeText(applicationContext, "Laporan error disalin!", android.widget.Toast.LENGTH_SHORT).show()
                                        }
                                        crashLogToShow = null
                                    }
                                ) {
                                    Text("Salin")
                                }
                            },
                            dismissButton = {
                                TextButton(onClick = { crashLogToShow = null }) {
                                    Text("Tutup")
                                }
                            }
                        )
                    }
                }
            }
        }
    }

    override fun onStop() {
        super.onStop()
        viewModel.flushWritesOnStop()
    }

    private fun restartApp() {
        val launchIntent = packageManager.getLaunchIntentForPackage(packageName)
        if (launchIntent != null) {
            launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
            launchIntent.putExtra("skip_intro_once", true)
            startActivity(launchIntent)
            Process.killProcess(Process.myPid())
        }
    }
}
