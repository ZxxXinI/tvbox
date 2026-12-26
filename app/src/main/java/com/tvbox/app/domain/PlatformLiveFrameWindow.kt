package com.tvbox.app.domain

internal data class LiveFrameCounters(
    val rendered: Int,
    val dropped: Int,
    val skipped: Int,
)

internal class PlatformLiveFrameWindow {
    private var previous: LiveFrameCounters? = null

    fun sample(current: LiveFrameCounters?): LiveFrameCounters? {
        val last = previous
        previous = current
        if (current == null || last == null) return null
        if (current.rendered < last.rendered || current.dropped < last.dropped || current.skipped < last.skipped) return null
        return LiveFrameCounters(
            rendered = current.rendered - last.rendered,
            dropped = current.dropped - last.dropped,
            skipped = current.skipped - last.skipped,
        )
    }
}
