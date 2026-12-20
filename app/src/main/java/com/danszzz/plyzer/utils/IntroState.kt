package com.danszzz.plyzer.utils

import java.util.concurrent.atomic.AtomicBoolean

/**
 * Process-level singleton tracking whether the intro video has played during current process lifetime.
 */
object IntroState {
    private val playedInProcess = AtomicBoolean(false)

    var hasPlayedInProcess: Boolean
        get() = playedInProcess.get()
        set(value) {
            playedInProcess.set(value)
        }

    fun reset() {
        playedInProcess.set(false)
    }
}
