package com.tvbox.app.ui

/** One feedback visit, counting only time when the guide is in the foreground. */
internal class FeedbackGuideCountdown {
    private var elapsedMs = 0L
    private var startedAtMs: Long? = null

    fun resume(nowMs: Long) {
        if (startedAtMs == null && elapsedMs < REQUIRED_MS) startedAtMs = nowMs
    }

    fun pause(nowMs: Long) {
        elapsedMs = REQUIRED_MS - remainingMs(nowMs)
        startedAtMs = null
    }

    fun remainingMs(nowMs: Long): Long {
        val activeMs = startedAtMs?.let { (nowMs - it).coerceAtLeast(0L) } ?: 0L
        return (REQUIRED_MS - elapsedMs - activeMs).coerceAtLeast(0L)
    }

    companion object {
        const val REQUIRED_MS = 30_000L
    }
}
