package com.tvbox.app.ui

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.DataReader
import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.ParsableByteArray
import androidx.media3.common.util.UnstableApi
import androidx.media3.extractor.DefaultExtractorInput
import androidx.media3.extractor.Extractor
import androidx.media3.extractor.ExtractorOutput
import androidx.media3.extractor.PositionHolder
import androidx.media3.extractor.SeekMap
import androidx.media3.extractor.TrackOutput
import java.io.ByteArrayOutputStream
import java.io.EOFException
import java.io.IOException
import java.util.concurrent.ArrayBlockingQueue
import java.util.concurrent.Semaphore
import java.util.concurrent.TimeUnit
import okhttp3.OkHttpClient
import okhttp3.Request

private val flvHttpClient = OkHttpClient.Builder()
    .connectTimeout(8, TimeUnit.SECONDS)
    .readTimeout(10, TimeUnit.SECONDS)
    .retryOnConnectionFailure(false)
    .followSslRedirects(false)
    .addNetworkInterceptor { chain ->
        val request = chain.request()
        val original = chain.call().request()
        // Redirects to a different server must not forward source-specific tokens/cookies.
        val redirected = request.url.host != original.url.host ||
            request.url.port != original.url.port || request.url.scheme != original.url.scheme
        if (!redirected) chain.proceed(request)
        else {
            val builder = request.newBuilder()
            original.headers.names().filterNot {
                it.lowercase() in setOf("accept", "user-agent", "referer", "origin")
            }.forEach(builder::removeHeader)
            chain.proceed(builder.build())
        }
    }
    .build()

/** Media3 is used only for FLV demuxing here, not for buffering, rendering or audio output. */
@OptIn(UnstableApi::class)
internal class DirectFlvInput(url: String, headers: Map<String, String>, private val active: () -> Boolean) :
    ExtractorOutput {
    private val call = flvHttpClient.newCall(Request.Builder().url(url).apply {
        headers.forEach { (name, value) -> header(name, value) }
        // A live connection always starts at a fresh FLV header.
        removeHeader("Range")
    }.build())

    val audio = Track(MimeTypes.AUDIO_AAC, capacity = 192, kib = 1_024)
    val video = Track(MimeTypes.VIDEO_H264, capacity = 128, kib = 8_192)
    @Volatile var ended = false
        private set
    @Volatile var failure: String? = null
        private set
    private var hasAudio = false
    private var hasVideo = false

    fun read() {
        val extractor = androidx.media3.extractor.flv.FlvExtractor()
        try {
            call.execute().use { response ->
                val body = response.body
                if (!response.isSuccessful) throw IOException()
                val bytes = body.byteStream()
                val input = DefaultExtractorInput(
                    DataReader { target, offset, length -> bytes.read(target, offset, length) },
                    0L,
                    body.contentLength(),
                )
                if (!extractor.sniff(input)) throw UnsupportedOperationException()
                input.resetPeekPosition()
                extractor.init(this)
                val position = PositionHolder()
                while (active()) {
                    when (extractor.read(input, position)) {
                        Extractor.RESULT_END_OF_INPUT -> break
                        Extractor.RESULT_SEEK -> throw UnsupportedOperationException()
                    }
                }
            }
        } catch (_: UnsupportedOperationException) {
            if (active()) failure = "unsupported-format"
        } catch (_: Exception) {
            // Exception messages can contain a complete playback URL or request headers.
            if (active()) failure = "flv-read"
        } finally {
            ended = true
            extractor.release()
        }
    }

    fun cancel() = call.cancel()

    override fun track(id: Int, type: Int): TrackOutput = when (type) {
        C.TRACK_TYPE_AUDIO -> audio.also { hasAudio = true }
        C.TRACK_TYPE_VIDEO -> video.also { hasVideo = true }
        else -> throw UnsupportedOperationException()
    }

    override fun endTracks() {
        // Audio is the clock for this backend. Leave silent/audio-only streams to Media3.
        if (!hasAudio || !hasVideo) throw UnsupportedOperationException()
    }

    override fun seekMap(seekMap: SeekMap) = Unit

    internal data class Packet(val timeUs: Long, val bytes: ByteArray) {
        val kib: Int get() = (bytes.size + 1_023) / 1_024
    }

    inner class Track(private val mime: String, capacity: Int, private val kib: Int) : TrackOutput {
        private val packets = ArrayBlockingQueue<Packet>(capacity)
        private val space = Semaphore(kib)
        private val building = ByteArrayOutputStream()
        private val scratch = ByteArray(16_384)
        @Volatile var mediaFormat: Format? = null
            private set

        override fun format(format: Format) {
            if (format.sampleMimeType != mime || mediaFormat?.let { it != format } == true) {
                throw UnsupportedOperationException()
            }
            mediaFormat = format
        }

        override fun sampleData(input: DataReader, length: Int, allowEndOfInput: Boolean, sampleDataPart: Int): Int {
            bounds(length)
            val count = input.read(scratch, 0, minOf(length, scratch.size))
            if (count < 0 && !allowEndOfInput) throw EOFException()
            if (count > 0) building.write(scratch, 0, count)
            return count
        }

        override fun sampleData(data: ParsableByteArray, length: Int, sampleDataPart: Int) {
            bounds(length)
            var remaining = length
            while (remaining > 0) {
                val chunk = minOf(remaining, scratch.size)
                data.readBytes(scratch, 0, chunk)
                building.write(scratch, 0, chunk)
                remaining -= chunk
            }
        }

        private fun bounds(length: Int) {
            if (length < 0 || length > minOf(kib * 1_024, 4 * 1_024 * 1_024) - building.size()) {
                throw UnsupportedOperationException()
            }
        }

        override fun sampleMetadata(timeUs: Long, flags: Int, size: Int, offset: Int, cryptoData: TrackOutput.CryptoData?) {
            if (offset != 0 || size != building.size() || cryptoData != null) throw UnsupportedOperationException()
            if (size == 0) return
            val packet = Packet(timeUs, building.toByteArray())
            building.reset()
            while (active()) {
                if (!space.tryAcquire(packet.kib, 100, TimeUnit.MILLISECONDS)) continue
                while (active()) {
                    if (packets.offer(packet, 100, TimeUnit.MILLISECONDS)) return
                }
                space.release(packet.kib)
                return
            }
        }

        fun peek(): Packet? = packets.peek()
        fun poll(): Packet? = packets.poll()?.also { space.release(it.kib) }
    }
}
