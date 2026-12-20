package com.danszzz.plyzer.utils

import android.content.Context
import java.io.File

/**
 * Global uncaught exception handler that logs crash stacktraces to filesDir/crash.log.
 */
object CrashHandler {
    private const val CRASH_LOG_FILE = "crash.log"

    fun init(context: Context) {
        val defaultHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            runCatching {
                val logFile = File(context.filesDir, CRASH_LOG_FILE)
                logFile.writeText(throwable.stackTraceToString())
            }
            defaultHandler?.uncaughtException(thread, throwable)
        }
    }

    fun getAndClearCrashLog(context: Context): String? {
        val logFile = File(context.filesDir, CRASH_LOG_FILE)
        if (!logFile.exists()) return null
        return try {
            val content = logFile.readText()
            logFile.delete()
            content
        } catch (_: Exception) {
            logFile.delete()
            null
        }
    }
}
