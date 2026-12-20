package com.danszzz.plyzer.ui

import android.app.Activity
import android.media.AudioManager
import android.media.MediaPlayer
import android.net.Uri
import android.widget.VideoView
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.danszzz.plyzer.R
import com.danszzz.plyzer.utils.VideoUtils
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun IntroScreen(
    onIntroFinished: () -> Unit,
    modifier: Modifier = Modifier
) {
    // Disable Back button during intro video
    BackHandler(enabled = true) {
        // Do nothing on Back button during intro
    }

    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()

    val videoAlpha = remember { Animatable(0f) }
    var isFinishedHandled by remember { mutableStateOf(false) }

    fun finishIntro() {
        if (!isFinishedHandled) {
            isFinishedHandled = true
            scope.launch {
                runCatching { videoAlpha.animateTo(0f, tween(150)) }
                onIntroFinished()
            }
        }
    }

    // Verify metadata in debug mode
    LaunchedEffect(Unit) {
        VideoUtils.verifyVideoMetadata(context, R.raw.open)
    }

    // Hard safety timeout of 7500 ms (non-interactive fallback)
    LaunchedEffect(Unit) {
        delay(7500L)
        if (!isFinishedHandled) {
            finishIntro()
        }
    }

    // Immersive Fullscreen System Bars Setup with dark status/nav icons for white background
    DisposableEffect(Unit) {
        val window = (context as? Activity)?.window
        if (window != null) {
            val insetsController = WindowCompat.getInsetsController(window, window.decorView)
            insetsController.hide(WindowInsetsCompat.Type.systemBars())
            insetsController.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            insetsController.isAppearanceLightStatusBars = true
            insetsController.isAppearanceLightNavigationBars = true
        }

        onDispose {
            window?.let { w ->
                val insetsController = WindowCompat.getInsetsController(w, w.decorView)
                insetsController.show(WindowInsetsCompat.Type.systemBars())
                insetsController.isAppearanceLightStatusBars = false
                insetsController.isAppearanceLightNavigationBars = false
            }
        }
    }

    // Pure White Background (#FFFFFF)
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.White),
        contentAlignment = Alignment.Center
    ) {
        var videoViewInstance by remember { mutableStateOf<VideoView?>(null) }

        // Lifecycle observer for pause/resume
        DisposableEffect(lifecycleOwner) {
            val observer = LifecycleEventObserver { _, event ->
                val vv = videoViewInstance
                if (vv != null) {
                    when (event) {
                        Lifecycle.Event.ON_PAUSE -> {
                            runCatching {
                                if (vv.isPlaying) {
                                    vv.pause()
                                }
                            }
                        }
                        Lifecycle.Event.ON_RESUME -> {
                            runCatching {
                                if (!vv.isPlaying && !isFinishedHandled) {
                                    vv.start()
                                }
                            }
                        }
                        else -> {}
                    }
                }
            }
            lifecycleOwner.lifecycle.addObserver(observer)

            onDispose {
                lifecycleOwner.lifecycle.removeObserver(observer)
                runCatching {
                    videoViewInstance?.stopPlayback()
                    videoViewInstance?.setOnPreparedListener(null)
                    videoViewInstance?.setOnCompletionListener(null)
                    videoViewInstance?.setOnErrorListener(null)
                }
            }
        }

        AndroidView(
            factory = { ctx ->
                VideoView(ctx).apply {
                    videoViewInstance = this

                    runCatching {
                        setAudioFocusRequest(AudioManager.AUDIOFOCUS_NONE)
                    }

                    val uri = Uri.parse("android.resource://${ctx.packageName}/${R.raw.open}")
                    setVideoURI(uri)

                    setOnPreparedListener { mp ->
                        runCatching {
                            mp.setVolume(0f, 0f) // Muted audio by default
                            mp.isLooping = false
                            start()
                        }
                    }

                    setOnInfoListener { _, what, _ ->
                        if (what == MediaPlayer.MEDIA_INFO_VIDEO_RENDERING_START) {
                            scope.launch {
                                runCatching { videoAlpha.animateTo(1f, tween(150)) }
                            }
                        }
                        false
                    }

                    setOnCompletionListener {
                        finishIntro()
                    }

                    setOnErrorListener { _, _, _ ->
                        finishIntro()
                        true
                    }
                }
            },
            modifier = Modifier
                .fillMaxSize()
                .alpha(videoAlpha.value)
        )
    }
}
