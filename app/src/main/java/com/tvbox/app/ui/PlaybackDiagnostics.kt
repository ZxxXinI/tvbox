package com.tvbox.app.ui

import android.os.SystemClock
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.Timeline
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DecoderCounters
import androidx.media3.exoplayer.DecoderReuseEvaluation
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.ExoPlaybackException
import androidx.media3.exoplayer.analytics.AnalyticsListener
import com.tvbox.app.domain.VideoDecoderMode
import kotlinx.coroutines.delay

internal data class PlaybackInfo(
    val mode: VideoDecoderMode,
    val format: Format?,
    val videoAbsent: Boolean,
    val decoderName: String?,
    val audioMime: String?,
    val audioDecoderName: String?,
    val audioUnsupported: Boolean,
    val decoderType: VideoDecoderType,
    val status: String,
    val bufferedMs: Long?,
    val firstFrameMs: Long?,
    val droppedFrames: DroppedFrames?,
    val rebufferCount: Int,
    val rebufferMs: Long,
    val failure: String?,
)

@androidx.annotation.OptIn(UnstableApi::class)
internal class PlaybackDiagnostics(
    private val player: ExoPlayer,
    private val decoders: VideoDecoders,
    private val isLive: Boolean,
) : AnalyticsListener, Player.Listener {
    private val timelineWindow = Timeline.Window()
    private val dropWindow = DroppedFrameWindow()
    private var rebuffer = RebufferMeasurements()
    private var mediaId: String? = null
    private var decoderName: String? = null
    private var audioDecoderName: String? = null
    private var audioCounters: DecoderCounters? = null
    private var decoderMime: String? = null
    private var format: Format? = null
    private var firstFrame = false
    private var initializedThisAttempt = false
    private var seenTracks = false
    private var closed = false
    private var counters: DecoderCounters? = null
    private var drops: DroppedFrames? = null
    private var failure: String? = null
    private var videoCodecWarning: String? = null
    private var attemptStartedAt = 0L
    private var firstFrameMs: Long? = null
    private var nextAttempt = 0L

    val mode: VideoDecoderMode get() = decoders.mode

    fun attach() {
        player.addListener(this)
        player.addAnalyticsListener(this)
    }

    fun detach() {
        closed = true
        player.removeListener(this)
        player.removeAnalyticsListener(this)
    }

    fun newLiveAttempt(): String = "live-attempt-${++nextAttempt}".also(::beginAttempt)

    fun beginAttempt(newMediaId: String?) {
        mediaId = newMediaId
        format = null
        seenTracks = false
        firstFrame = false
        initializedThisAttempt = false
        failure = null
        videoCodecWarning = null
        attemptStartedAt = SystemClock.elapsedRealtime()
        firstFrameMs = null
        rebuffer = RebufferMeasurements()
        resetDrops()
    }

    private fun resetDrops() {
        counters = null
        drops = null
        dropWindow.reset()
    }

    private fun AnalyticsListener.EventTime.matches(): Boolean =
        !closed && mediaId != null && windowIndex == player.currentMediaItemIndex &&
            windowIndex in 0 until timeline.windowCount &&
            (mediaPeriodId == null || currentMediaPeriodId == null || mediaPeriodId == currentMediaPeriodId) &&
            timeline.getWindow(windowIndex, timelineWindow).mediaItem.mediaId == mediaId &&
            player.currentMediaItem?.mediaId == mediaId

    override fun onAudioDecoderInitialized(
        eventTime: AnalyticsListener.EventTime,
        decoderName: String,
        initializedTimestampMs: Long,
        initializationDurationMs: Long,
    ) {
        if (!eventTime.matches()) return
        audioDecoderName = decoderName
        audioCounters = player.audioDecoderCounters
    }

    override fun onAudioDecoderReleased(eventTime: AnalyticsListener.EventTime, decoderName: String) {
        if (eventTime.matches() && audioDecoderName == decoderName) audioDecoderName = null
    }

    override fun onAudioDisabled(eventTime: AnalyticsListener.EventTime, decoderCounters: DecoderCounters) {
        if (audioCounters === decoderCounters) {
            audioDecoderName = null
            audioCounters = null
        }
    }

    override fun onVideoInputFormatChanged(
        eventTime: AnalyticsListener.EventTime,
        format: Format,
        decoderReuseEvaluation: DecoderReuseEvaluation?,
    ) {
        if (eventTime.matches()) {
            this.format = format
            if (decoderReuseEvaluation != null && decoderName == decoderReuseEvaluation.decoderName) {
                decoderMime = format.sampleMimeType
            }
        }
    }

    override fun onVideoDecoderInitialized(
        eventTime: AnalyticsListener.EventTime,
        decoderName: String,
        initializedTimestampMs: Long,
        initializationDurationMs: Long,
    ) {
        if (!eventTime.matches()) return
        this.decoderName = decoderName
        initializedThisAttempt = true
        decoderMime = player.videoFormat?.sampleMimeType ?: format?.sampleMimeType
        resetDrops()
    }

    override fun onVideoDecoderReleased(eventTime: AnalyticsListener.EventTime, decoderName: String) {
        if (eventTime.matches() && this.decoderName == decoderName) {
            this.decoderName = null
            initializedThisAttempt = false
            decoderMime = null
            resetDrops()
        }
    }

    override fun onVideoDisabled(eventTime: AnalyticsListener.EventTime, decoderCounters: DecoderCounters) {
        if (eventTime.matches()) {
            decoderName = null
            initializedThisAttempt = false
            decoderMime = null
            format = null
            resetDrops()
        }
    }

    override fun onRenderedFirstFrame(eventTime: AnalyticsListener.EventTime, output: Any, renderTimeMs: Long) {
        if (!eventTime.matches()) return
        if (!firstFrame) firstFrameMs = (renderTimeMs - attemptStartedAt).coerceAtLeast(0)
        firstFrame = true
        player.videoFormat?.let {
            format = it
            decoderMime = it.sampleMimeType
        }
        updateBuffering(SystemClock.elapsedRealtime())
    }

    override fun onVideoCodecError(eventTime: AnalyticsListener.EventTime, videoCodecError: Exception) {
        if (!eventTime.matches()) return
        val code = (videoCodecError as? android.media.MediaCodec.CodecException)?.errorCode
        videoCodecWarning = code?.let { "视频解码器异常（$it）" } ?: "视频解码器异常"
    }

    override fun onPlayerError(error: PlaybackException) {
        if (closed || player.playerError != error || player.currentMediaItem?.mediaId != mediaId) return
        val category = when {
            error.isVideoDecoderFailure() -> "视频解码失败"
            error.errorCode in 2000..2999 -> "媒体加载失败"
            error.errorCode in 3000..3999 -> "媒体解析失败"
            error.type == ExoPlaybackException.TYPE_RENDERER -> "渲染失败"
            else -> "播放失败"
        }
        failure = "$category（${error.errorCode}）"
    }

    override fun onEvents(player: Player, events: Player.Events) {
        if (closed) return
        val current = player.currentMediaItem?.mediaId
        if (events.contains(Player.EVENT_MEDIA_ITEM_TRANSITION) && mediaId != current) {
            beginAttempt(current)
        }
        if (current == null || current != mediaId) return
        if (events.contains(Player.EVENT_TRACKS_CHANGED)) {
            seenTracks = !player.currentTracks.isEmpty
        }
        if (player.isPlaying && seenTracks && !player.currentTracks.isTypeSelected(C.TRACK_TYPE_VIDEO)) {
            firstFrame = true
        }
        updateBuffering(SystemClock.elapsedRealtime())
    }

    override fun onPositionDiscontinuity(oldPosition: Player.PositionInfo, newPosition: Player.PositionInfo, reason: Int) {
        if (reason == Player.DISCONTINUITY_REASON_SEEK || reason == Player.DISCONTINUITY_REASON_SEEK_ADJUSTMENT) {
            rebuffer.suppress(SystemClock.elapsedRealtime())
            resetDrops()
        }
    }

    private fun updateBuffering(now: Long) {
        rebuffer.update(
            nowMs = now,
            ready = player.playbackState == Player.STATE_READY,
            buffering = player.playbackState == Player.STATE_BUFFERING,
            active = player.playWhenReady && player.playbackSuppressionReason == Player.PLAYBACK_SUPPRESSION_REASON_NONE,
            firstFrame = firstFrame,
        )
    }

    fun sample() {
        if (closed || !player.playWhenReady || !firstFrame ||
            player.playbackSuppressionReason != Player.PLAYBACK_SUPPRESSION_REASON_NONE
        ) {
            resetDrops()
            return
        }
        val next = player.videoDecoderCounters
        if (counters !== next) {
            resetDrops()
            counters = next
        }
        next?.let {
            it.ensureUpdated()
            drops = dropWindow.sample(SystemClock.elapsedRealtime(), it.droppedBufferCount)
        }
    }

    fun snapshot(): PlaybackInfo {
        val hasMedia = !closed && mediaId != null && player.currentMediaItem?.mediaId == mediaId
        val currentFormat = format.takeIf { hasMedia }
        val tracks = if (hasMedia) player.currentTracks else Tracks.EMPTY
        val audioSelected = tracks.isTypeSelected(C.TRACK_TYPE_AUDIO)
        val audioUnsupported = tracks.containsType(C.TRACK_TYPE_AUDIO) && !tracks.isTypeSupported(C.TRACK_TYPE_AUDIO)
        val audioMime = if (audioSelected) player.audioFormat?.sampleMimeType else {
            // A missing decoder leaves audioFormat null. Report the stream's encoding when unambiguous.
            tracks.groups.filter { it.type == C.TRACK_TYPE_AUDIO }
                .flatMap { group -> (0 until group.length).map { group.getTrackFormat(it).sampleMimeType } }
                .distinct().singleOrNull()
        }
        val name = decoderName.takeIf {
            currentFormat != null && (initializedThisAttempt || firstFrame && decoderMime == currentFormat.sampleMimeType)
        }
        val buffered = if (!hasMedia) null else if (isLive) {
            player.totalBufferedDuration
        } else {
            val bufferedPosition = player.bufferedPosition
            val position = player.currentPosition
            if (bufferedPosition == C.TIME_UNSET || position == C.TIME_UNSET) null
            else (bufferedPosition - position).coerceAtLeast(0)
        }
        return PlaybackInfo(
            mode = mode,
            format = currentFormat,
            videoAbsent = hasMedia && seenTracks && !player.currentTracks.isTypeSelected(C.TRACK_TYPE_VIDEO),
            decoderName = name,
            audioMime = audioMime,
            audioDecoderName = audioDecoderName.takeIf {
                audioSelected && audioCounters != null && audioCounters === player.audioDecoderCounters
            },
            audioUnsupported = audioUnsupported,
            decoderType = name?.let { decoders.typeOf(currentFormat?.sampleMimeType, it) } ?: VideoDecoderType.Unknown,
            status = when {
                !hasMedia -> "等待播放"
                player.playerError != null -> "播放失败"
                player.playbackState == Player.STATE_ENDED -> "播放结束"
                !player.playWhenReady || player.playbackSuppressionReason != Player.PLAYBACK_SUPPRESSION_REASON_NONE -> "已暂停"
                player.playbackState == Player.STATE_BUFFERING -> "缓冲中"
                player.isPlaying -> "播放中"
                else -> "等待播放"
            },
            bufferedMs = buffered?.takeIf { it >= 0 },
            firstFrameMs = firstFrameMs.takeIf { hasMedia },
            droppedFrames = drops.takeIf { hasMedia },
            rebufferCount = rebuffer.count,
            rebufferMs = rebuffer.elapsedMs(SystemClock.elapsedRealtime()),
            failure = failure ?: videoCodecWarning,
        )
    }
}

@Composable
@androidx.annotation.OptIn(UnstableApi::class)
internal fun rememberPlaybackDiagnostics(player: ExoPlayer?, decoders: VideoDecoders, isLive: Boolean = false): PlaybackDiagnostics? {
    val diagnostics = remember(player, decoders) { player?.let { PlaybackDiagnostics(it, decoders, isLive) } }
    DisposableEffect(diagnostics) {
        diagnostics?.attach()
        onDispose { diagnostics?.detach() }
    }
    LaunchedEffect(diagnostics) {
        if (diagnostics == null) return@LaunchedEffect
        while (true) {
            diagnostics.sample()
            delay(1_000L)
        }
    }
    return diagnostics
}
