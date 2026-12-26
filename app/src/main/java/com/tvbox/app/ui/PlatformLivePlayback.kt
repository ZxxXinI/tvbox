package com.tvbox.app.ui

import androidx.annotation.OptIn
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.hls.HlsMediaSource
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.source.MediaSource
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import com.tvbox.app.domain.PlatformLiveFormat
import com.tvbox.app.domain.PlatformLivePlaybackPolicy
import com.tvbox.app.domain.ResolvedPlatformLiveStream
import com.tvbox.app.domain.playbackFormat

@OptIn(UnstableApi::class)
internal fun PlatformLivePlaybackPolicy.loadControl(): DefaultLoadControl = DefaultLoadControl.Builder()
    .setBufferDurationsMsForStreaming(minBufferMs, maxBufferMs, startupBufferMs, rebufferMs)
    .setPrioritizeTimeOverSizeThresholdsForStreaming(true)
    .build()

@OptIn(UnstableApi::class)
internal fun ResolvedPlatformLiveStream.platformLiveDataSource(): DataSource.Factory =
    DefaultHttpDataSource.Factory()
        .setAllowCrossProtocolRedirects(true)
        .setConnectTimeoutMs(15_000)
        .setReadTimeoutMs(20_000)
        .setDefaultRequestProperties(headers)

@OptIn(UnstableApi::class)
internal fun ResolvedPlatformLiveStream.platformLiveMediaSource(
    mediaId: String,
    policy: PlatformLivePlaybackPolicy?,
): MediaSource {
    val item = MediaItem.Builder().setMediaId(mediaId).setUri(url)
    val dataSource = platformLiveDataSource()
    return when (activeCandidate.playbackFormat()) {
        PlatformLiveFormat.Hls -> {
            // Media3 constrains the target to the window actually available in the playlist.
            // Do not speed up to chase the live edge after a short network slowdown.
            item.setMimeType(MimeTypes.APPLICATION_M3U8)
            if (policy != null) {
                item.setLiveConfiguration(
                    MediaItem.LiveConfiguration.Builder()
                        .setTargetOffsetMs(policy.hlsTargetOffsetMs)
                        .setMinPlaybackSpeed(0.97f)
                        .setMaxPlaybackSpeed(1.0f)
                        .build(),
                )
            }
            HlsMediaSource.Factory(dataSource).createMediaSource(item.build())
        }
        PlatformLiveFormat.Flv -> ProgressiveMediaSource.Factory(dataSource).createMediaSource(item.build())
        PlatformLiveFormat.Auto -> DefaultMediaSourceFactory(dataSource).createMediaSource(item.build())
    }
}
