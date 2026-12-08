package com.tvbox.app.ui

internal data class DroppedFrames(val count: Int, val windowMs: Long)

internal class DroppedFrameWindow {
    private val samples = ArrayDeque<Pair<Long, Int>>()

    fun reset() = samples.clear()

    fun sample(nowMs: Long, total: Int): DroppedFrames? {
        if (samples.lastOrNull()?.second?.let { total < it } == true) reset()
        samples.addLast(nowMs to total)
        while (samples.size > 11 || nowMs - samples.first().first > 10_000L) samples.removeFirst()
        val (start, initial) = samples.first()
        return (nowMs - start).takeIf { it > 0 }?.let { DroppedFrames(total - initial, it) }
    }
}

internal class RebufferMeasurements {
    var count = 0
        private set
    private var totalMs = 0L
    private var startedAt: Long? = null
    private var armed = false

    fun suppress(nowMs: Long) {
        startedAt?.let { totalMs += (nowMs - it).coerceAtLeast(0) }
        startedAt = null
        armed = false
    }

    fun update(nowMs: Long, ready: Boolean, buffering: Boolean, active: Boolean, firstFrame: Boolean) {
        if (!active || !firstFrame) {
            suppress(nowMs)
        } else if (ready) {
            suppress(nowMs)
            armed = true
        } else if (buffering && armed && startedAt == null) {
            startedAt = nowMs
            count++
        } else if (!buffering) {
            suppress(nowMs)
        }
    }

    fun elapsedMs(nowMs: Long): Long = totalMs + (startedAt?.let { (nowMs - it).coerceAtLeast(0) } ?: 0)
}
