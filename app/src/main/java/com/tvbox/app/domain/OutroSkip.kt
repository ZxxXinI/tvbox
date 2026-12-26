package com.tvbox.app.domain

const val MAX_OUTRO_SKIP_SECONDS = 600

internal fun AppSettings.outroSkipSeconds(title: PlaybackSkipTitle): Int =
    (title.overrideIn(outroSkipOverrides) ?: defaultOutroSkipSeconds)
        .coerceIn(0, MAX_OUTRO_SKIP_SECONDS)

internal fun AppSettings.withOutroSkipOverride(title: PlaybackSkipTitle, seconds: Int?): AppSettings = copy(
    outroSkipOverrides = title.update(outroSkipOverrides, seconds?.coerceIn(0, MAX_OUTRO_SKIP_SECONDS)),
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
