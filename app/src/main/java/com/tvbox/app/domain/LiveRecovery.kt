package com.tvbox.app.domain

import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive

internal enum class LiveFailure { UnrecognizedFormat, Playback }

// A new selection or a user-initiated restart owns a fresh recovery loop.
internal suspend fun runLiveRecovery(
    initialIndex: Int,
    lineCount: Int,
    autoSwitch: Boolean,
    isCurrent: () -> Boolean,
    nowMs: () -> Long,
    play: suspend (index: Int, forceHls: Boolean, startupStartedAtMs: Long, onStable: () -> Unit) -> LiveFailure,
) {
    var index = initialIndex
    var remainingAlternates = if (autoSwitch) lineCount - 1 else 0
    var reconnects = 0
    var forceHls = false
    var startupStartedAtMs = nowMs()
    while (isCurrent()) {
        currentCoroutineContext().ensureActive()
        val failure = play(index, forceHls, startupStartedAtMs) {
            remainingAlternates = if (autoSwitch) lineCount - 1 else 0
            reconnects = 0
        }
        if (!isCurrent()) return
        when {
            failure == LiveFailure.UnrecognizedFormat && !forceHls -> forceHls = true
            remainingAlternates > 0 -> {
                remainingAlternates--
                index = (index + 1) % lineCount
                forceHls = false
                startupStartedAtMs = nowMs()
            }
            reconnects < 2 -> {
                delay(if (reconnects == 0) 1_000L else 3_000L)
                reconnects++
                startupStartedAtMs = nowMs()
            }
            else -> return
        }
    }
}
