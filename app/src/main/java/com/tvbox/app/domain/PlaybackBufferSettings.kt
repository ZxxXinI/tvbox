package com.tvbox.app.domain

import kotlinx.serialization.Serializable

@Serializable
data class PlaybackBufferSettings(
    val startupSeconds: Int = 10,
    val continuousSeconds: Int = 15,
) {
    internal fun normalized(): PlaybackBufferSettings = copy(
        startupSeconds = startupSeconds.coerceIn(STARTUP_RANGE),
        continuousSeconds = continuousSeconds.coerceIn(CONTINUOUS_RANGE),
    )

    internal companion object {
        val STARTUP_RANGE = 1..120
        val CONTINUOUS_RANGE = 4..120
    }
}
