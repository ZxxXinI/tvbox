package com.tvbox.app.data

import android.content.Context
import android.util.Log
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.media3.common.util.Util
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.exoplayer.hls.HlsMediaSource
import androidx.media3.exoplayer.hls.playlist.DefaultHlsPlaylistParserFactory
import androidx.media3.exoplayer.hls.playlist.HlsMediaPlaylist
import androidx.media3.exoplayer.hls.playlist.HlsMultivariantPlaylist
import androidx.media3.exoplayer.hls.playlist.HlsPlaylist
import androidx.media3.exoplayer.hls.playlist.HlsPlaylistParserFactory
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.source.MediaSource
import androidx.media3.exoplayer.upstream.ParsingLoadable
import com.tvbox.app.domain.HlsMidroll
import com.tvbox.app.domain.HlsVideoHeader
import com.tvbox.app.domain.MidrollCandidate
import com.tvbox.app.domain.TsVideoHeader
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.io.SequenceInputStream
import java.net.URI
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request

@UnstableApi
internal class MidrollMediaSourceFactory(context: Context, private val enabled: Boolean) {
    private val fallback = DefaultMediaSourceFactory(context)
    private val dataSource by lazy { DefaultDataSource.Factory(context) }
    private val probeClient by lazy {
        OkHttpClient.Builder()
            .callTimeout(2, TimeUnit.SECONDS)
            .retryOnConnectionFailure(false)
            .build()
    }

    fun create(item: MediaItem): MidrollMediaSource {
        if (!enabled) return MidrollMediaSource(fallback.createMediaSource(item), null)
        val config = checkNotNull(item.localConfiguration)
        val supportsProbe = config.uri.scheme in listOf("http", "https") &&
            Util.inferContentTypeForUriAndMimeType(config.uri, config.mimeType) == C.CONTENT_TYPE_HLS
        if (!supportsProbe) return MidrollMediaSource(fallback.createMediaSource(item), null)
        val detector = HlsMidrollSession(probeClient)
        val source = HlsMediaSource.Factory(dataSource)
            .setPlaylistParserFactory(MidrollPlaylistParserFactory(detector))
            .createMediaSource(item)
        return MidrollMediaSource(source, detector)
    }
}

@UnstableApi
internal data class MidrollMediaSource(val source: MediaSource, val detector: HlsMidrollSession?)

@UnstableApi
private class MidrollPlaylistParserFactory(
    private val session: HlsMidrollSession,
) : HlsPlaylistParserFactory {
    private val delegate = DefaultHlsPlaylistParserFactory()

    override fun createPlaylistParser(): ParsingLoadable.Parser<HlsPlaylist> =
        observeMediaPlaylist(delegate.createPlaylistParser())

    override fun createPlaylistParser(
        multivariantPlaylist: HlsMultivariantPlaylist,
        previousMediaPlaylist: HlsMediaPlaylist?,
    ): ParsingLoadable.Parser<HlsPlaylist> {
        val parser = delegate.createPlaylistParser(multivariantPlaylist, previousMediaPlaylist)
        // A single media rendition drives the original timeline. Separate audio or alternate variants may differ.
        val singleMediaRendition = multivariantPlaylist.variants.size == 1 &&
            multivariantPlaylist.videos.isEmpty() && multivariantPlaylist.audios.isEmpty()
        return if (singleMediaRendition) observeMediaPlaylist(parser) else parser
    }

    private fun observeMediaPlaylist(parser: ParsingLoadable.Parser<HlsPlaylist>): ParsingLoadable.Parser<HlsPlaylist> =
        ParsingLoadable.Parser { uri, stream ->
            val prefix = stream.readPrefix(MAX_PLAYLIST_BYTES + 1)
            val replay = SequenceInputStream(ByteArrayInputStream(prefix), stream)
            val playlist = parser.parse(uri, replay)
            if (playlist is HlsMediaPlaylist && playlist.hasEndTag && prefix.size <= MAX_PLAYLIST_BYTES) {
                val base = runCatching { URI(uri.toString()) }.getOrNull()
                if (base != null) {
                    val confirmed = session.observe(base, prefix, playlist.durationUs)
                    Log.i("TVBoxMidroll", "manifest durationMs=${playlist.durationUs / 1_000} marked=$confirmed")
                }
            }
            playlist
        }

    private companion object {
        const val MAX_PLAYLIST_BYTES = 2 * 1024 * 1024
    }
}

internal class HlsMidrollSession(private val client: OkHttpClient) {
    @Volatile private var schedule: Schedule? = null
    private val results = mutableMapOf<MidrollCandidate, Boolean>()

    private data class Schedule(val durationMs: Long, val candidates: List<MidrollCandidate>)
    private data class Attempt(val candidate: MidrollCandidate, val deadlineMs: Long)
    private var attempt: Attempt? = null

    fun observe(base: URI, bytes: ByteArray, durationUs: Long): Int {
        val candidates = HlsMidroll.candidates(base, bytes.toString(Charsets.UTF_8))
        schedule = Schedule(durationUs / 1_000, candidates)
        return candidates.count { it.confirmedByPlaylist }
    }

    fun candidateToProbe(positionMs: Long, durationMs: Long): MidrollCandidate? =
        activeCandidates(durationMs).firstOrNull {
            !it.confirmedByPlaylist && it !in results && positionMs < it.endMs &&
                it.startMs - positionMs <= LOOKAHEAD_MS
        }

    suspend fun verify(candidate: MidrollCandidate) {
        val confirmed = withContext(Dispatchers.IO) {
            val scope = currentCoroutineContext()
            candidate.confirmsWith { segment ->
                scope.ensureActive()
                readVideoHeader(segment.uri)
            }
        }
        results[candidate] = confirmed
    }

    fun skipTarget(positionMs: Long, durationMs: Long, nowMs: Long): Long? {
        val previous = attempt
        if (previous != null) {
            if (positionMs !in previous.candidate.startMs until previous.candidate.endMs &&
                nowMs >= previous.deadlineMs
            ) {
                attempt = null
            }
        }
        val candidate = activeCandidates(durationMs).firstOrNull {
            positionMs in it.startMs until it.endMs && it != attempt?.candidate &&
                (it.confirmedByPlaylist || results[it] == true)
        } ?: return null
        attempt = Attempt(candidate, nowMs + 1_000)
        return candidate.endMs
    }

    private fun activeCandidates(durationMs: Long): List<MidrollCandidate> {
        val current = schedule ?: return emptyList()
        return current.candidates.takeIf { durationMs > 0 && current.durationMs == durationMs }.orEmpty()
    }

    private fun readVideoHeader(uri: URI): HlsVideoHeader? = runCatching {
        val request = Request.Builder().url(uri.toString())
            .header("Accept-Encoding", "identity")
            .build()
        val rangeRequest = request.newBuilder().header("Range", "bytes=0-${TsVideoHeader.MAX_PREFIX_BYTES - 1}").build()
        client.newCall(rangeRequest).execute().use { response ->
            if (response.code !in RANGE_FALLBACK_CODES) {
                if (!response.isSuccessful) return@runCatching null
                if (response.code == 206 && !response.header("Content-Range").orEmpty().startsWith("bytes 0-")) {
                    return@runCatching null
                }
                return@runCatching TsVideoHeader.readFrom(response.body.byteStream())
            }
        }
        client.newCall(request).execute().use { response ->
            if (response.code != 200) null else TsVideoHeader.readFrom(response.body.byteStream())
        }
    }.getOrNull()

    private companion object {
        const val LOOKAHEAD_MS = 12_000L
        val RANGE_FALLBACK_CODES = setOf(400, 403, 416, 502, 503, 504)
    }
}

private fun InputStream.readPrefix(limit: Int): ByteArray {
    val result = ByteArrayOutputStream()
    val bytes = ByteArray(minOf(8_192, limit))
    while (result.size() < limit) {
        val size = read(bytes, 0, minOf(bytes.size, limit - result.size()))
        if (size <= 0) break
        result.write(bytes, 0, size)
    }
    return result.toByteArray()
}
