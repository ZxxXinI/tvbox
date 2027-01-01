package com.tvbox.app.ui

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

internal enum class RemoteSeekDirection { Backward, Forward }

internal data class RemoteSeekPreview(val positionMs: Long, val direction: RemoteSeekDirection)

/** Advances a seek preview from one physical press, independently of Android key repeats. */
internal class RemoteSeekRepeater(
    private val scope: CoroutineScope,
    private val wait: suspend (Long) -> Unit = { delay(it) },
    private val onPreview: (RemoteSeekPreview?) -> Unit,
) {
    private var active: Press? = null
    private var job: Job? = null

    fun press(keyCode: Int, direction: RemoteSeekDirection, isRepeat: Boolean, positionMs: Long, durationMs: Long) {
        if (isRepeat || active?.keyCode == keyCode || durationMs <= 0) return
        val start = active?.targetMs ?: positionMs
        job?.cancel()
        val press = Press(keyCode, direction, start.coerceIn(0L, durationMs), durationMs)
        active = press
        job = if (!advance(press)) null else {
            scope.launch {
                wait(HOLD_DELAY_MS)
                while (active === press && advance(press)) {
                    wait(REPEAT_INTERVAL_MS)
                }
            }
        }
    }

    fun release(keyCode: Int, canceled: Boolean): RemoteSeekPreview? {
        val press = active?.takeIf { it.keyCode == keyCode } ?: return null
        cancel()
        return if (canceled) null else RemoteSeekPreview(press.targetMs, press.direction)
    }

    fun cancel() {
        job?.cancel()
        job = null
        if (active != null) {
            active = null
            onPreview(null)
        }
    }

    private fun advance(press: Press): Boolean {
        val remaining = press.durationMs - press.targetMs
        press.targetMs = when (press.direction) {
            RemoteSeekDirection.Backward -> (press.targetMs - STEP_MS).coerceAtLeast(0L)
            RemoteSeekDirection.Forward -> press.targetMs + minOf(STEP_MS, remaining)
        }
        onPreview(RemoteSeekPreview(press.targetMs, press.direction))
        return when (press.direction) {
            RemoteSeekDirection.Backward -> press.targetMs > 0L
            RemoteSeekDirection.Forward -> press.targetMs < press.durationMs
        }
    }

    private class Press(
        val keyCode: Int,
        val direction: RemoteSeekDirection,
        var targetMs: Long,
        val durationMs: Long,
    )

    private companion object {
        const val STEP_MS = 10_000L
        const val HOLD_DELAY_MS = 350L
        const val REPEAT_INTERVAL_MS = 150L
    }
}
