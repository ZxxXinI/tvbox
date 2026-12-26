package com.tvbox.app.ui

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.MediaCodec
import android.media.MediaFormat
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import android.view.Surface
import androidx.annotation.OptIn
import androidx.media3.common.Format
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.mediacodec.MediaCodecSelector
import com.tvbox.app.domain.VideoDecoderMode
import java.nio.ByteBuffer
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

private const val DIRECT_FLV_TAG = "TVBoxLiveDirect"
private const val INPUT_TIMEOUT_MS = 10_000L
private const val START_AUDIO_US = 420_000L
private const val RESUME_AUDIO_US = 650_000L
private const val VIDEO_LEAD_US = 24_000L
private const val VIDEO_LATE_US = 120_000L
private val decoderThread = Executors.newSingleThreadExecutor { task ->
    Thread(task, "TVBox FLV output").apply { isDaemon = true }
}

/** Maps the AudioTrack frame counter to source PTS, including gaps in the source timestamps. */
internal class FlvAudioClock(private val rate: Int) {
    private data class Anchor(val frame: Long, val timeUs: Long)
    private val anchors = ArrayDeque<Anchor>()
    var written: Long = 0
        private set

    fun write(frames: Int, timeUs: Long) {
        if (frames <= 0) return
        val last = anchors.lastOrNull()
        if (last == null || kotlin.math.abs(timeUs - (last.timeUs + micros(written - last.frame))) >= 30_000L) {
            anchors.addLast(Anchor(written, timeUs))
        }
        written += frames
    }

    fun positionUs(consumedFrames: Long): Long? {
        val played = consumedFrames.coerceIn(0, written)
        while (anchors.size > 1 && anchors[1].frame <= played) anchors.removeFirst()
        return anchors.firstOrNull()?.let { it.timeUs + micros(played - it.frame) }
    }

    fun bufferedUs(consumedFrames: Long): Long = micros((written - consumedFrames).coerceAtLeast(0L))

    private fun micros(frames: Long): Long = frames * 1_000_000L / rate
}

@OptIn(UnstableApi::class)
internal class DirectFlvPlayback(
    url: String,
    headers: Map<String, String>,
    val surface: Surface,
    private val mode: VideoDecoderMode,
    private val update: (PlaybackInfo) -> Unit,
    private val fallback: (String) -> Unit,
) {
    private val stopped = AtomicBoolean()
    private val main = Handler(Looper.getMainLooper())
    private val input = DirectFlvInput(url, headers, active = { !stopped.get() })
    private val audioLock = Any()
    private var activeAudio: AudioTrack? = null

    fun start() = decoderThread.execute { decode() }

    fun stop() {
        stopped.set(true)
        input.cancel()
        synchronized(audioLock) {
            activeAudio?.let { runCatching { it.pause() } }
        }
    }

    private fun decode() {
        if (stopped.get()) return
        val started = SystemClock.elapsedRealtime()
        var videoCodec: MediaCodec? = null
        var audioCodec: MediaCodec? = null
        var pcm: Pcm? = null
        var failure = "codec"
        try {
            Thread(input::read, "TVBox FLV network").apply { isDaemon = true; start() }
            while (!stopped.get() && (input.audio.mediaFormat == null || input.video.mediaFormat == null)) {
                if (input.ended || SystemClock.elapsedRealtime() - started >= INPUT_TIMEOUT_MS) {
                    failure = input.failure ?: "track-timeout"
                    return
                }
                Thread.sleep(10)
            }
            if (stopped.get()) return
            val video = checkNotNull(input.video.mediaFormat)
            val audio = checkNotNull(input.audio.mediaFormat)
            videoCodec = makeVideo(video)
            audioCodec = makeAudio(audio)
            val videoName = videoCodec.name
            val audioName = audioCodec.name
            val videoType = decoderType(videoName, checkNotNull(video.sampleMimeType))
            val rebuffer = RebufferMeasurements()
            val dropWindow = DroppedFrameWindow()
            var dropped = 0
            var lastReport = 0L
            var firstFrameMs: Long? = null
            var lastFrame = started
            var running = false
            var lastAudioHead = 0L
            var lastAudioMove = started
            // Hold at most one output buffer per decoder while waiting for the other track.
            val frame = MediaCodec.BufferInfo()
            val decodedAudio = MediaCodec.BufferInfo()
            var videoOutput = -1
            var audioOutput = -1
            var pcmBytes: ByteBuffer? = null
            var pcmTimeUs = 0L
            while (!stopped.get()) {
                if (!surface.isValid) { failure = "surface"; break }
                var progress = feed(audioCodec, input.audio)
                progress = feed(videoCodec, input.video) || progress
                val now = SystemClock.elapsedRealtime()
                if (audioOutput < 0) {
                    audioOutput = audioCodec.dequeueOutputBuffer(decodedAudio, 0)
                    if (audioOutput == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                        if (pcm != null) { failure = "audio-format-change"; break }
                        pcm = newPcm(audioCodec.outputFormat)
                    }
                    if (audioOutput >= 0) {
                        if (decodedAudio.size == 0 || decodedAudio.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG != 0) {
                            audioCodec.releaseOutputBuffer(audioOutput, false)
                            audioOutput = -1
                        } else {
                            val bytes = checkNotNull(audioCodec.getOutputBuffer(audioOutput))
                            bytes.limit(decodedAudio.offset + decodedAudio.size).position(decodedAudio.offset)
                            pcmBytes = bytes
                            pcmTimeUs = decodedAudio.presentationTimeUs
                        }
                    }
                }
                val sink = pcm
                if (sink != null) {
                    val bytes = pcmBytes
                    if (bytes != null && audioOutput >= 0) {
                        val frames = sink.write(bytes, pcmTimeUs)
                        progress = frames > 0 || progress
                        pcmTimeUs += frames * 1_000_000L / sink.sampleRate
                        if (!bytes.hasRemaining()) {
                            audioCodec.releaseOutputBuffer(audioOutput, false)
                            pcmBytes = null
                            audioOutput = -1
                        }
                    }
                    val head = sink.played()
                    if (head != lastAudioHead) {
                        lastAudioMove = now
                        lastAudioHead = head
                    }
                    if (running && sink.clock.bufferedUs(head) < 12_000L && now - lastAudioMove >= 75L) {
                        sink.pause()
                        running = false
                    }
                    val targetUs = if (firstFrameMs == null) START_AUDIO_US else RESUME_AUDIO_US
                    if (!running && sink.clock.bufferedUs(head) >= sink.prefillUs(targetUs) && sink.play()) {
                        running = true
                        lastAudioMove = now
                    }
                }
                if (videoOutput < 0) videoOutput = videoCodec.dequeueOutputBuffer(frame, 0)
                val head = sink?.played()
                val audioPosition = if (running && head != null) sink.clock.positionUs(head) else null
                if (videoOutput >= 0 && audioPosition != null) {
                    val delta = frame.presentationTimeUs - audioPosition
                    if (delta <= VIDEO_LEAD_US) {
                        if (delta < -VIDEO_LATE_US) {
                            videoCodec.releaseOutputBuffer(videoOutput, false)
                            dropped++
                        } else {
                            videoCodec.releaseOutputBuffer(videoOutput, System.nanoTime() + delta.coerceAtLeast(0L) * 1_000L)
                            if (firstFrameMs == null) {
                                firstFrameMs = now - started
                                Log.i(DIRECT_FLV_TAG, "first frame ${firstFrameMs}ms decoder=$videoName")
                            }
                            lastFrame = now
                        }
                        videoOutput = -1
                        progress = true
                    }
                }
                rebuffer.update(now, ready = running, buffering = !running, active = true, firstFrame = firstFrameMs != null)
                if (lastReport == 0L || now - lastReport >= 500L) {
                    lastReport = now
                    val report = PlaybackInfo(
                        mode, video, false, videoName, audio.sampleMimeType, audioName, false,
                        videoType,
                        if (running && firstFrameMs != null) "MediaCodec · 正在播放" else "MediaCodec · 正在缓冲",
                        head?.let { sink.clock.bufferedUs(it) / 1_000L },
                        firstFrameMs, dropWindow.sample(now, dropped), rebuffer.count, rebuffer.elapsedMs(now), null,
                    )
                    main.post { if (!stopped.get()) update(report) }
                }
                if (now - lastFrame >= INPUT_TIMEOUT_MS || input.failure == "unsupported-format" ||
                    (input.ended && !running && input.audio.peek() == null && now - lastAudioMove >= 500L)) {
                    failure = input.failure ?: if (input.ended) "connection-ended" else "frame-timeout"
                    break
                }
                if (!progress) Thread.sleep(4)
            }
        } catch (_: Exception) {
            // No exception detail here: some devices include the source URI in errors.
        } finally {
            input.cancel()
            pcm?.release()
            runCatching { audioCodec?.release() }
            runCatching { videoCodec?.release() }
            if (!stopped.get()) {
                Log.i(DIRECT_FLV_TAG, "Media3 fallback: $failure")
                main.post { if (!stopped.get()) fallback(failure) }
            }
        }
    }

    private fun makeVideo(format: Format): MediaCodec {
        val mime = checkNotNull(format.sampleMimeType)
        require(format.width > 0 && format.height > 0)
        val videoFormat = MediaFormat.createVideoFormat(mime, format.width, format.height).withCodecData(format)
        val choices = MediaCodecSelector.DEFAULT.getDecoderInfos(mime, false, false)
        require(choices.isNotEmpty())
        for (choice in choices.prioritizeDecoders(mode) { decoderType(it.name, mime) }) {
            if (stopped.get()) break
            val codec = runCatching { MediaCodec.createByCodecName(choice.name) }.getOrNull() ?: continue
            try {
                codec.configure(videoFormat, surface, null, 0)
                codec.start()
                return codec
            } catch (_: Exception) {
                runCatching { codec.release() }
            }
        }
        error("No usable AVC decoder")
    }

    private fun decoderType(name: String, mime: String): VideoDecoderType =
        MediaCodecSelector.DEFAULT.getDecoderInfos(mime, false, false).find { it.name == name }?.let {
            when {
                it.softwareOnly -> VideoDecoderType.Software
                it.hardwareAccelerated -> VideoDecoderType.Hardware
                else -> VideoDecoderType.Unknown
            }
        } ?: VideoDecoderType.Unknown

    private fun makeAudio(format: Format): MediaCodec {
        val mime = checkNotNull(format.sampleMimeType)
        val audioFormat = MediaFormat.createAudioFormat(mime, format.sampleRate, format.channelCount).withCodecData(format)
        val codec = MediaCodec.createDecoderByType(mime)
        try {
            codec.configure(audioFormat, null, null, 0)
            codec.start()
            return codec
        } catch (error: Exception) {
            runCatching { codec.release() }
            throw error
        }
    }

    private fun MediaFormat.withCodecData(format: Format) = apply {
        format.initializationData.forEachIndexed { index, data -> setByteBuffer("csd-$index", ByteBuffer.wrap(data)) }
    }

    private fun feed(codec: MediaCodec, track: DirectFlvInput.Track): Boolean {
        if (track.peek() == null) return false
        val index = codec.dequeueInputBuffer(0)
        if (index < 0) return false
        val packet = checkNotNull(track.poll())
        val bytes = checkNotNull(codec.getInputBuffer(index))
        bytes.clear()
        bytes.put(packet.bytes)
        codec.queueInputBuffer(index, 0, packet.bytes.size, packet.timeUs, 0)
        return true
    }

    private fun newPcm(output: MediaFormat): Pcm {
        val sampleRate = output.getInteger(MediaFormat.KEY_SAMPLE_RATE)
        val channels = output.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
        val mask = when (channels) {
            1 -> AudioFormat.CHANNEL_OUT_MONO
            2 -> AudioFormat.CHANNEL_OUT_STEREO
            else -> error("Unsupported decoded channel layout")
        }
        val encoding = AudioFormat.ENCODING_PCM_16BIT
        check(!output.containsKey(MediaFormat.KEY_PCM_ENCODING) || output.getInteger(MediaFormat.KEY_PCM_ENCODING) == encoding)
        val minSize = AudioTrack.getMinBufferSize(sampleRate, mask, encoding)
        check(minSize > 0)
        val track = AudioTrack.Builder().setAudioAttributes(directFlvAudioAttributes)
            .setAudioFormat(AudioFormat.Builder().setEncoding(encoding).setSampleRate(sampleRate).setChannelMask(mask).build())
            .setTransferMode(AudioTrack.MODE_STREAM)
            .setBufferSizeInBytes(maxOf(minSize * 2, sampleRate * channels * 2 * 4 / 5))
            .build()
        if (track.state != AudioTrack.STATE_INITIALIZED) {
            track.release()
            error("Audio output unavailable")
        }
        return Pcm(track, sampleRate, channels).also { synchronized(audioLock) { activeAudio = track } }
    }

    private inner class Pcm(private val track: AudioTrack, val sampleRate: Int, channels: Int) {
        private val bytesPerFrame = channels * 2
        val clock = FlvAudioClock(sampleRate)
        private var lastHeadLow = 0L
        private var headWrap = 0L

        fun prefillUs(target: Long): Long = minOf(target, track.bufferSizeInFrames * 900_000L / sampleRate)

        fun write(bytes: ByteBuffer, timeUs: Long): Int {
            if (stopped.get()) return 0
            val consumed = track.write(bytes, bytes.remaining(), AudioTrack.WRITE_NON_BLOCKING)
            check(consumed >= 0 && consumed % bytesPerFrame == 0)
            val frames = consumed / bytesPerFrame
            clock.write(frames, timeUs)
            return frames
        }

        fun played(): Long {
            val low = track.playbackHeadPosition.toLong() and 0xffff_ffffL
            if (lastHeadLow - low > 0x7fff_ffffL) headWrap += 0x1_0000_0000L
            lastHeadLow = low
            return headWrap + low
        }

        fun play(): Boolean = synchronized(audioLock) {
            if (stopped.get()) false else { track.play(); true }
        }

        fun pause() = synchronized(audioLock) { track.pause() }

        fun release() {
            synchronized(audioLock) {
                if (activeAudio === track) activeAudio = null
                runCatching { track.pause() }
                runCatching { track.flush() }
                runCatching { track.release() }
            }
        }
    }
}

internal val directFlvAudioAttributes: AudioAttributes
    get() = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA)
        .setContentType(AudioAttributes.CONTENT_TYPE_MOVIE).build()
