package com.tvbox.app.domain

const val MAX_INTRO_SKIP_SECONDS = 600

internal fun AppSettings.introSkipSeconds(title: PlaybackSkipTitle): Int =
    (title.overrideIn(introSkipOverrides) ?: defaultIntroSkipSeconds)
        .coerceIn(0, MAX_INTRO_SKIP_SECONDS)

internal fun AppSettings.withIntroSkipOverride(title: PlaybackSkipTitle, seconds: Int?): AppSettings = copy(
    introSkipOverrides = title.update(introSkipOverrides, seconds?.coerceIn(0, MAX_INTRO_SKIP_SECONDS)),
)

// 每次开播拍下设置快照；中途修改不会改变当前集的位置。
class IntroSkipPolicy {
    private var pendingSeconds = 0

    fun begin(fromStart: Boolean, seconds: Int) {
        pendingSeconds = if (fromStart) seconds.coerceIn(0, MAX_INTRO_SKIP_SECONDS) else 0
    }

    fun onPlaylistLoaded(sameEpisode: Boolean, fromStart: Boolean, seconds: Int) {
        if (!sameEpisode || fromStart) begin(fromStart, seconds)
    }

    fun cancel() { pendingSeconds = 0 }

    fun target(positionMs: Long, durationMs: Long, seekable: Boolean): Long? {
        val target = pendingSeconds * 1_000L
        if (target <= 0) return null
        if (positionMs >= target) { cancel(); return null }
        if (durationMs <= 0) return null
        if (target >= durationMs || !seekable) { cancel(); return null }
        cancel()
        return target
    }
}
