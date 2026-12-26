package com.tvbox.app.domain

const val MAX_OUTRO_SKIP_SECONDS = 600

fun outroSkipKey(apiLineId: String, movieId: Int): String = "$apiLineId:$movieId"

fun AppSettings.outroSkipSeconds(apiLineId: String, movieId: Int): Int =
    (outroSkipOverrides[outroSkipKey(apiLineId, movieId)] ?: defaultOutroSkipSeconds)
        .coerceIn(0, MAX_OUTRO_SKIP_SECONDS)

fun AppSettings.withOutroSkipOverride(key: String, seconds: Int?): AppSettings = copy(
    outroSkipOverrides = if (seconds == null) outroSkipOverrides - key
        else outroSkipOverrides + (key to seconds.coerceIn(0, MAX_OUTRO_SKIP_SECONDS)),
)

internal enum class OutroSkipAction { NextEpisode, Finish }

internal class OutroSkipPolicy {
    private var consumed = false

    fun beginMedia() { consumed = false }

    fun action(
        positionMs: Long,
        durationMs: Long,
        seconds: Int,
        seekable: Boolean,
        hasNextEpisode: Boolean,
        skippedIntroUntilMs: Long = 0L,
    ): OutroSkipAction? {
        if (consumed || !seekable || durationMs <= 0L || positionMs < 0L || positionMs >= durationMs) return null
        val skipMs = seconds.coerceIn(0, MAX_OUTRO_SKIP_SECONDS) * 1_000L
        val cutoff = durationMs - skipMs
        if (skipMs == 0L || cutoff <= skippedIntroUntilMs || positionMs < cutoff) return null
        consumed = true
        return if (hasNextEpisode) OutroSkipAction.NextEpisode else OutroSkipAction.Finish
    }
}
