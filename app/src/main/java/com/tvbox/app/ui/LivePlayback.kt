package com.tvbox.app.ui

import android.content.Context
import android.os.SystemClock
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.ParserException
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.datasource.HttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.upstream.DefaultLoadErrorHandlingPolicy
import androidx.media3.exoplayer.upstream.LoadErrorHandlingPolicy.LoadErrorInfo
import com.tvbox.app.data.LiveStreamTypeProbe
import com.tvbox.app.data.ResolvedLiveStream
import com.tvbox.app.domain.LiveChannelLine
import com.tvbox.app.domain.LiveFailure
import com.tvbox.app.domain.LivePlaybackWatchdog
import com.tvbox.app.domain.PlaybackBufferMonitor
import com.tvbox.app.domain.PlaybackBufferSettings
import kotlinx.coroutines.delay

@OptIn(UnstableApi::class)
private object LiveLoadErrorPolicy : DefaultLoadErrorHandlingPolicy() {
    override fun getRetryDelayMsFor(loadErrorInfo: LoadErrorInfo): Long {
        val status = (loadErrorInfo.exception as? HttpDataSource.InvalidResponseCodeException)?.responseCode
        // Let channel recovery handle unavailable playlists. Transient segment errors stay with Media3.
        if (loadErrorInfo.mediaLoadData.dataType == C.DATA_TYPE_MANIFEST &&
            (status == 401 || status == 403 || status == 404 || status == 410)
        ) return C.TIME_UNSET
        if (loadErrorInfo.mediaLoadData.dataType == C.DATA_TYPE_MANIFEST &&
            (loadErrorInfo.exception is ParserException || status == 602)
        ) {
            return if (loadErrorInfo.errorCount <= 2) 500L else C.TIME_UNSET
        }
        return super.getRetryDelayMsFor(loadErrorInfo)
    }
}

@OptIn(UnstableApi::class)
internal fun createLivePlayer(context: Context, decoders: VideoDecoders): ExoPlayer {
    // Media3 limits these targets to half of the target live offset when available.
    val loadControl = DefaultLoadControl.Builder().setBufferDurationsMsForStreaming(
        DefaultLoadControl.DEFAULT_MIN_BUFFER_MS,
        DefaultLoadControl.DEFAULT_MAX_BUFFER_MS,
        1_500,
        3_000,
    ).build()
    return ExoPlayer.Builder(context, decoders.renderers(context)).setLoadControl(loadControl).build()
}

@OptIn(UnstableApi::class)
internal suspend fun ExoPlayer.playLiveAttempt(
    context: Context,
    line: LiveChannelLine,
    settings: PlaybackBufferSettings,
    forceHls: Boolean,
    startupStartedAtMs: Long,
    mediaId: String,
    mp2: Mp2Audio,
    onStable: () -> Unit,
): LiveFailure {
    val startupMs = settings.normalized().startupSeconds * 1_000L
    val startupDeadline = startupStartedAtMs + startupMs
    val remainingMs = startupDeadline - SystemClock.elapsedRealtime()
    if (remainingMs <= 0) return LiveFailure.Playback
    val resolved = if (forceHls || line.mimeType != null) {
        ResolvedLiveStream(line.url, if (forceHls) MimeTypes.APPLICATION_M3U8 else line.mimeType)
    } else {
        LiveStreamTypeProbe.resolve(line.url, line.headers, minOf(remainingMs, startupMs / 3, 2_000L))
    }
    if (SystemClock.elapsedRealtime() >= startupDeadline) return LiveFailure.Playback
    val mime = resolved.mimeType
    val item = MediaItem.Builder().setMediaId(mediaId).setUri(resolved.url).setMimeType(mime).build()
    val http = DefaultHttpDataSource.Factory().setDefaultRequestProperties(line.headers)
    val factory = DefaultMediaSourceFactory(DefaultDataSource.Factory(context, http))
        .setLoadErrorHandlingPolicy(LiveLoadErrorPolicy)
    val mediaSource = try {
        factory.createMediaSource(item)
    } catch (_: IllegalStateException) {
        // The playlist can declare a format for which this build has no module.
        return LiveFailure.Playback
    }
    val monitor = PlaybackBufferMonitor.forPlayback(settings)
    val watchdog = LivePlaybackWatchdog(settings.continuousSeconds * 1_000L)
    var stableSince: Long? = null
    var initialPosition = 0L
    var stableReported = false
    var hasReachedReady = false
    val listener = object : Player.Listener {
        override fun onPlaybackStateChanged(playbackState: Int) {
            if (playbackState == Player.STATE_READY) {
                val now = SystemClock.elapsedRealtime()
                if (!hasReachedReady && now >= startupDeadline) return
                hasReachedReady = true
                monitor.onReady(true, now)
            } else {
                stableSince = null
                watchdog.onPaused()
            }
        }
    }
    // Arm the timeout explicitly, even when consecutive sources both buffer.
    monitor.onBuffering(true, startupStartedAtMs)
    addListener(listener)
    try {
        mp2.startStream()
        setMediaSource(mediaSource)
        prepare()
        play()
        while (true) {
            val now = SystemClock.elapsedRealtime()
            if (!hasReachedReady && now >= startupDeadline) return LiveFailure.Playback
            val error = playerError
            if (error != null) {
                if (mp2.retryWithSystem(this, error)) {
                    monitor.onMediaChanged()
                    monitor.onBuffering(true, if (hasReachedReady) now else startupStartedAtMs)
                    watchdog.onPaused()
                    stableSince = null
                    continue
                }
                val unknown = error.errorCode == PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED ||
                    error.errorCode == PlaybackException.ERROR_CODE_PARSING_CONTAINER_MALFORMED
                val hls = mime == MimeTypes.APPLICATION_M3U8 ||
                    item.localConfiguration?.uri?.path.orEmpty().endsWith(".m3u8", ignoreCase = true)
                return if (unknown && !hls && !hasReachedReady) {
                    LiveFailure.UnrecognizedFormat
                } else LiveFailure.Playback
            }
            if (playbackState == Player.STATE_ENDED) return LiveFailure.Playback
            if ((playbackState == Player.STATE_BUFFERING || playbackState == Player.STATE_IDLE) &&
                monitor.onBuffering(true, now) != null
            ) return LiveFailure.Playback
            if (watchdog.onSample(isPlaying, currentPosition, now)) return LiveFailure.Playback
            if (isPlaying && !stableReported) {
                val since = stableSince ?: now.also {
                    stableSince = it
                    initialPosition = currentPosition
                }
                if (now - since >= 5_000L && currentPosition != initialPosition) {
                    onStable()
                    stableReported = true
                }
            }
            delay(if (hasReachedReady) 200L else (startupDeadline - now).coerceIn(1L, 200L))
        }
    } finally {
        removeListener(listener)
        stop()
    }
}
