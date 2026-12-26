package com.tvbox.app.domain

internal enum class PlatformLiveFormat { Hls, Flv, Auto }

internal data class PlatformLivePlaybackPolicy(
    val minBufferMs: Int,
    val maxBufferMs: Int,
    val startupBufferMs: Int,
    val rebufferMs: Int,
    val hlsTargetOffsetMs: Long,
    val recoveryTimeoutMs: Long,
)

private val stablePlatformLivePolicy = PlatformLivePlaybackPolicy(
    minBufferMs = 8_000,
    maxBufferMs = 20_000,
    startupBufferMs = 2_500,
    rebufferMs = 4_500,
    hlsTargetOffsetMs = 10_000L,
    recoveryTimeoutMs = 12_000L,
)

internal fun platformLivePlaybackPolicy(site: String): PlatformLivePlaybackPolicy? = when (site.trim().lowercase()) {
    "huya", "douyin" -> stablePlatformLivePolicy
    else -> null
}

internal fun PlatformLiveStreamCandidate.supportsDirectFlv(site: String): Boolean =
    site.trim().lowercase() in setOf("huya", "douyin") && playbackFormat() == PlatformLiveFormat.Flv &&
        (url.startsWith("https://", ignoreCase = true) || url.startsWith("http://", ignoreCase = true))

internal fun PlatformLiveStreamCandidate.playbackFormat(): PlatformLiveFormat {
    // The service defaults to FLV for older or incomplete responses. An explicit URL suffix wins.
    val path = url.substringBefore('?').substringBefore('#').trimEnd('/').lowercase()
    if (path.endsWith(".m3u8") || path.endsWith(".m3u")) return PlatformLiveFormat.Hls
    if (path.endsWith(".flv")) return PlatformLiveFormat.Flv
    return when (protocol.trim().lowercase().substringBefore(';').trim()) {
        "hls", "m3u8", "application/vnd.apple.mpegurl", "application/x-mpegurl" -> PlatformLiveFormat.Hls
        "flv", "http-flv", "https-flv", "video/x-flv" -> PlatformLiveFormat.Flv
        else -> PlatformLiveFormat.Auto
    }
}
