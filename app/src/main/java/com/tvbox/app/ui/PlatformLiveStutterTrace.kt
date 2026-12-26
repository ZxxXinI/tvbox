package com.tvbox.app.ui

import android.os.SystemClock
import android.util.Log
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DecoderCounters
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.analytics.AnalyticsListener
import com.tvbox.app.domain.LiveFrameCounters
import com.tvbox.app.domain.PlatformLiveFormat
import com.tvbox.app.domain.PlatformLiveFrameWindow
import java.util.concurrent.atomic.AtomicInteger

/**
 * Temporary, local-only trace for the two affected sites. Never log media URLs,
 * request headers, room titles, account details or exception text.
 */
@OptIn(UnstableApi::class)
internal class PlatformLiveStutterTrace(
    private val player: ExoPlayer,
    site: String,
    format: PlatformLiveFormat,
    candidateIndex: Int,
) : Player.Listener, AnalyticsListener {
    private val label = "attempt=${nextAttempt.incrementAndGet()} site=${site.lowercase()} format=$format line=${candidateIndex + 1}"
    private val startMs = SystemClock.elapsedRealtime()
    private val frameWindow = PlatformLiveFrameWindow()
    private var decoderCounters: DecoderCounters? = null
    private var bufferStarted: Long? = null
    private var firstFrame = false
    private var audioUnderruns = 0
    private var lastSampleMs = startMs
    private var lastSummaryMs = startMs
    private var lastPlaying = false
    private var lines = 0

    fun attach() {
        report("start")
        player.addListener(this)
        player.addAnalyticsListener(this)
    }

    fun detach() {
        report("end")
        player.removeListener(this)
        player.removeAnalyticsListener(this)
    }

    override fun onEvents(player: Player, events: Player.Events) {
        val now = SystemClock.elapsedRealtime()
        val active = player.playWhenReady && player.playbackSuppressionReason == Player.PLAYBACK_SUPPRESSION_REASON_NONE
        val buffering = active && player.playbackState == Player.STATE_BUFFERING
        if (buffering && bufferStarted == null) {
            bufferStarted = now
            report(if (firstFrame) "rebuffer_start" else "startup_buffer_start")
        } else if (!buffering && bufferStarted != null) {
            val duration = now - checkNotNull(bufferStarted)
            bufferStarted = null
            report("buffer_end durationMs=$duration ready=${player.isPlaying}")
        }
        if (player.isPlaying != lastPlaying) {
            lastPlaying = player.isPlaying
            frameWindow.sample(null)
            lastSampleMs = now
        }
    }

    override fun onRenderedFirstFrame(eventTime: AnalyticsListener.EventTime, output: Any, renderTimeMs: Long) {
        if (!firstFrame) report("first_frame")
        firstFrame = true
    }

    override fun onVideoDecoderInitialized(
        eventTime: AnalyticsListener.EventTime,
        decoderName: String,
        initializedTimestampMs: Long,
        initializationDurationMs: Long,
    ) {
        val safeName = decoderName.take(100).filter { it in 'a'..'z' || it in 'A'..'Z' || it in '0'..'9' || it in "._-" }
        report("decoder name=$safeName initMs=$initializationDurationMs")
    }

    override fun onAudioUnderrun(
        eventTime: AnalyticsListener.EventTime,
        bufferSize: Int,
        bufferSizeMs: Long,
        elapsedSinceLastFeedMs: Long,
    ) {
        if (firstFrame && player.isPlaying) audioUnderruns++
    }

    override fun onPlayerError(error: PlaybackException) = report("error code=${error.errorCode}")

    fun sample() {
        if (lines >= MAX_LINES) return
        val now = SystemClock.elapsedRealtime()
        val counters = player.videoDecoderCounters.takeIf { firstFrame && player.isPlaying }
        if (decoderCounters !== counters) {
            frameWindow.sample(null)
            decoderCounters = counters
        }
        val frames = frameWindow.sample(counters?.let {
            it.ensureUpdated()
            LiveFrameCounters(it.renderedOutputBufferCount, it.droppedBufferCount, it.skippedOutputBufferCount)
        })
        val sampleMs = now - lastSampleMs
        lastSampleMs = now
        val underruns = audioUnderruns
        audioUnderruns = 0
        val frameIssue = sampleMs >= 400 && frames != null && (frames.rendered == 0 || frames.dropped > 0 || frames.skipped > 0)
        if (frameIssue || underruns > 0 || now - lastSummaryMs >= 5_000) {
            lastSummaryMs = now
            val video = player.videoFormat
            report(
                "sample windowMs=$sampleMs rendered=${frames?.rendered ?: -1} dropped=${frames?.dropped ?: -1} " +
                    "skipped=${frames?.skipped ?: -1} audioUnderruns=$underruns " +
                    "size=${video?.width ?: -1}x${video?.height ?: -1} fps=${video?.frameRate ?: -1f}",
            )
        }
    }

    private fun report(event: String) {
        if (lines++ >= MAX_LINES) return
        val offset = player.currentLiveOffset.takeUnless { it == C.TIME_UNSET } ?: -1
        Log.i(
            TAG, "$label atMs=${SystemClock.elapsedRealtime() - startMs} $event " +
                "state=${player.playbackState} playing=${player.isPlaying} posMs=${player.currentPosition} " +
                "bufferMs=${player.totalBufferedDuration} offsetMs=$offset",
        )
    }

    private companion object {
        const val TAG = "TVBoxLiveTrace"
        const val MAX_LINES = 160
        val nextAttempt = AtomicInteger()
    }
}
