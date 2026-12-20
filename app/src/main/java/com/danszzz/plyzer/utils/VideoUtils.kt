package com.danszzz.plyzer.utils

import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.util.Log
import androidx.compose.ui.graphics.Color
import com.danszzz.plyzer.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object VideoUtils {

    val DEFAULT_BG_COLOR = Color(0xFF1C1613)

    /**
     * Reads pixel color at (0,0) from first frame of video file on Dispatchers.IO.
     * Fallbacks to #1C1613 if extraction fails.
     */
    suspend fun getCornerPixelColor(context: Context, rawResId: Int): Color = withContext(Dispatchers.IO) {
        runCatching {
            val retriever = MediaMetadataRetriever()
            val uri = Uri.parse("android.resource://${context.packageName}/$rawResId")
            retriever.setDataSource(context, uri)
            val bitmap = retriever.getFrameAtTime(0, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
            retriever.release()

            if (bitmap != null && bitmap.width > 0 && bitmap.height > 0) {
                val pixel = bitmap.getPixel(0, 0)
                bitmap.recycle()
                Color(pixel)
            } else {
                DEFAULT_BG_COLOR
            }
        }.getOrDefault(DEFAULT_BG_COLOR)
    }

    /**
     * Reads video metadata and logs warning in debug mode if duration != ~6000 ms (+/-400 ms).
     */
    fun verifyVideoMetadata(context: Context, rawResId: Int) {
        if (!BuildConfig.DEBUG) return
        runCatching {
            val retriever = MediaMetadataRetriever()
            val uri = Uri.parse("android.resource://${context.packageName}/$rawResId")
            retriever.setDataSource(context, uri)

            val timeStr = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
            val durationMs = timeStr?.toLongOrNull() ?: 0L
            retriever.release()

            if (durationMs !in 5600L..6400L) {
                Log.w("VideoUtils", "Intro video duration $durationMs ms differs from target ~6000 ms (+/-400 ms)")
            }
        }
    }
}
