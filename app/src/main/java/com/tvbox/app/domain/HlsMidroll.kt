package com.tvbox.app.domain

import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.net.URI
import java.security.MessageDigest
import kotlin.math.abs
import kotlin.math.roundToLong

internal data class MidrollSegment(
    val uri: URI,
    val durationUs: Long,
    val encrypted: Boolean,
)

internal data class MidrollCandidate(
    val startUs: Long,
    val endUs: Long,
    val before: MidrollSegment,
    val segments: List<MidrollSegment>,
    val after: MidrollSegment,
    val confirmedByPlaylist: Boolean,
) {
    val startMs get() = (startUs + 999) / 1_000
    val endMs get() = (endUs + 999) / 1_000

    fun confirmsWith(header: (MidrollSegment) -> HlsVideoHeader?): Boolean {
        val beforeHeader = header(before) ?: return false
        val afterHeader = header(after) ?: return false
        if (!beforeHeader.sameEncoding(afterHeader)) return false
        if (!beforeHeader.follows(afterHeader, before.durationUs)) return false
        val first = header(segments.first()) ?: return false
        val firstPts = first.pts90k
        if (first.sameEncoding(beforeHeader) || firstPts > 900_000 || beforeHeader.pts90k - firstPts < 900_000) {
            return false
        }
        var previous = first
        for ((index, segment) in segments.withIndex()) {
            if (index == 0) continue
            val current = header(segment) ?: return false
            if (!current.sameEncoding(first) || !previous.follows(current, segments[index - 1].durationUs)) {
                return false
            }
            previous = current
        }
        return true
    }
}

internal object HlsMidroll {
    private const val MIN_AD_US = 8_000_000L
    private const val MAX_AD_US = 35_000_000L
    private val injectMarker = Regex("""#\s*ppvod-ad-injected\s+v1""", RegexOption.IGNORE_CASE)
    private val methodPattern = Regex("""(?:^|,)METHOD=([^,]+)""")
    // Ordered segment URLs and durations of ad-only clips confirmed from decoded frames.
    private val verifiedClips = setOf(
        "d1b443c9eb1ae9a9f88f10b5664c5bd2155c80ecaeb2a63d48cf8a6deafbe094", // Modu
        "9ad8713c71fb4b65efdbb2db1631aa06c1fe371feb286f71a77f813dd15f9391", // Aiqiyi source
    )

    private data class Group(
        val startUs: Long,
        val endUs: Long,
        val explicitlyMarked: Boolean,
        val segments: List<MidrollSegment>,
    )

    fun candidates(base: URI, playlist: String): List<MidrollCandidate> {
        val lines = playlist.lineSequence().map { it.trim() }.filter { it.isNotEmpty() }.toList()
        if (lines.firstOrNull()?.removePrefix("\uFEFF") != "#EXTM3U" || lines.lastOrNull() != "#EXT-X-ENDLIST") {
            return emptyList()
        }
        if (lines.any {
                it.startsWith("#EXT-X-STREAM-INF:") || it.startsWith("#EXT-X-MAP:") ||
                    it.startsWith("#EXT-X-BYTERANGE:") || it.startsWith("#EXT-X-GAP") ||
                    it.startsWith("#EXT-X-SKIP:") || it.startsWith("#EXT-X-PART:")
            }) return emptyList()

        val groups = mutableListOf<Group>()
        var segments = mutableListOf<MidrollSegment>()
        var startUs = 0L
        var endUs = 0L
        var segmentDurationUs: Long? = null
        var encrypted = false
        var marked = false
        var markerBeforeBoundary = false

        fun finishGroup() {
            if (segments.isEmpty()) return
            groups += Group(startUs, endUs, marked, segments)
            startUs = endUs
            marked = false
            segments = mutableListOf()
        }

        for (line in lines.drop(1)) {
            when {
                line == "#EXT-X-DISCONTINUITY" -> {
                    finishGroup()
                    if (markerBeforeBoundary) marked = true
                    markerBeforeBoundary = false
                }
                injectMarker.matches(line) -> {
                    if (segments.isEmpty() && segmentDurationUs == null) marked = true
                    else if (segmentDurationUs == null) markerBeforeBoundary = true
                }
                line.startsWith("#EXT-X-KEY:") -> {
                    val method = methodPattern.find(line.substringAfter(':'))?.groupValues?.get(1)
                    encrypted = method != "NONE"
                }
                line.startsWith("#EXTINF:") -> {
                    val seconds = line.substringAfter(':').substringBefore(',').toDoubleOrNull() ?: return emptyList()
                    if (!seconds.isFinite() || seconds <= 0 || seconds > 86_400) return emptyList()
                    segmentDurationUs = (seconds * 1_000_000).roundToLong()
                }
                !line.startsWith('#') -> {
                    val durationUs = segmentDurationUs ?: return emptyList()
                    val uri = runCatching { base.resolve(line) }.getOrNull() ?: return emptyList()
                    if (uri.scheme?.lowercase() !in setOf("http", "https") || uri.host == null) return emptyList()
                    segments += MidrollSegment(uri, durationUs, encrypted)
                    endUs += durationUs
                    segmentDurationUs = null
                    markerBeforeBoundary = false
                }
            }
        }
        finishGroup()
        if (segmentDurationUs != null || groups.size < 3) return emptyList()

        val repeated = groups.groupingBy { group -> group.segments.map { it.uri } }.eachCount()
        return groups.mapIndexedNotNull { index, group ->
            val after = groups.getOrNull(index + 1)?.segments?.first() ?: return@mapIndexedNotNull null
            val before = groups.getOrNull(index - 1)?.segments?.last() ?: return@mapIndexedNotNull null
            if (group.segments.size !in 2..12 || group.endUs - group.startUs !in MIN_AD_US..MAX_AD_US) {
                return@mapIndexedNotNull null
            }
            val mainDirectory = before.uri.directory()
            val separateDirectory = group.segments.first().uri.directory().let { directory ->
                directory != mainDirectory && after.uri.directory() == mainDirectory &&
                    group.segments.all { it.uri.directory() == directory }
            }
            val repeatedClearGroup = before.encrypted && after.encrypted && group.segments.none { it.encrypted } &&
                (repeated[group.segments.map { it.uri }] ?: 0) > 1
            val confirmedByPlaylist = separateDirectory && (
                group.explicitlyMarked || repeatedClearGroup ||
                    (group.segments.none { it.encrypted } && group.segments.clipFingerprint() in verifiedClips)
                )
            if (!confirmedByPlaylist && (before.encrypted || after.encrypted || group.segments.any { it.encrypted })) {
                return@mapIndexedNotNull null
            }
            MidrollCandidate(group.startUs, group.endUs, before, group.segments, after, confirmedByPlaylist)
        }
    }

    private fun URI.directory(): String = resolve(".").normalize().toString()

    private fun List<MidrollSegment>.clipFingerprint(): String {
        val bytes = joinToString(separator = "") { "${it.uri.normalize().toASCIIString()}|${it.durationUs}\n" }
            .toByteArray(Charsets.UTF_8)
        return MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
    }
}

internal data class HlsVideoHeader(val pts90k: Long, val sps: String, val pps: String) {
    fun sameEncoding(other: HlsVideoHeader): Boolean = sps == other.sps && pps == other.pps

    fun follows(next: HlsVideoHeader, durationUs: Long): Boolean =
        abs(next.pts90k - pts90k - durationUs * 90 / 1_000) <= 9_000
}

internal object TsVideoHeader {
    const val MAX_PREFIX_BYTES = 256 * 1_024
    private const val PACKET_SIZE = 188

    fun readFrom(stream: InputStream): HlsVideoHeader? {
        val buffer = ByteArray(8_192)
        val prefix = ByteArrayOutputStream()
        for (limit in intArrayOf(48 * 1_024, 128 * 1_024, MAX_PREFIX_BYTES)) {
            while (prefix.size() < limit) {
                val count = stream.read(buffer, 0, minOf(buffer.size, limit - prefix.size()))
                if (count <= 0) return read(prefix.toByteArray())
                prefix.write(buffer, 0, count)
            }
            read(prefix.toByteArray())?.let { return it }
        }
        return null
    }

    fun read(bytes: ByteArray): HlsVideoHeader? {
        val start = (0 until minOf(32 * 1_024, bytes.size - PACKET_SIZE * 2)).firstOrNull {
            bytes[it].u() == 0x47 && bytes[it + PACKET_SIZE].u() == 0x47 &&
                bytes[it + PACKET_SIZE * 2].u() == 0x47
        } ?: return null
        val video = ByteArrayOutputStream()
        var videoPid = -1
        var pts = 0L
        for (packet in start..bytes.size - PACKET_SIZE step PACKET_SIZE) {
            val limit = packet + PACKET_SIZE
            if (bytes[packet].u() != 0x47) return null
            val flags = bytes[packet + 3].u()
            if (flags and 0xc0 != 0) continue
            if (flags and 0x10 == 0) continue
            var payload = packet + 4
            if (flags and 0x20 != 0) payload += 1 + bytes[payload].u()
            if (payload >= limit) continue
            val pid = ((bytes[packet + 1].u() and 31) shl 8) or bytes[packet + 2].u()
            val beginsPes = bytes[packet + 1].u() and 0x40 != 0
            if (videoPid == -1) {
                if (!beginsPes || payload + 14 > limit || !startsNal(bytes, payload) ||
                    bytes[payload + 3].u() !in 0xe0..0xef || bytes[payload + 7].u() and 0x80 == 0
                ) continue
                pts = timestamp(bytes, payload + 9)
                videoPid = pid
                payload += 9 + bytes[payload + 8].u()
            } else {
                if (pid != videoPid) continue
                if (beginsPes) {
                    if (payload + 9 > limit || !startsNal(bytes, payload) || bytes[payload + 3].u() !in 0xe0..0xef) {
                        break
                    }
                    payload += 9 + bytes[payload + 8].u()
                }
            }
            if (payload < limit) video.write(bytes, payload, limit - payload)
        }
        val nals = video.toByteArray()
        var previous = -1
        var sps: String? = null
        var pps: String? = null
        for (pos in 0 until nals.size - 3) {
            if (!startsNal(nals, pos)) continue
            if (previous >= 0 && previous < pos) {
                var end = pos
                while (end > previous && nals[end - 1].u() == 0) end--
                when (nals[previous].u() and 31) {
                    7 -> if (end > previous) sps = String(nals, previous, end - previous, Charsets.ISO_8859_1)
                    8 -> if (end > previous) pps = String(nals, previous, end - previous, Charsets.ISO_8859_1)
                }
                if (sps != null && pps != null) return HlsVideoHeader(pts, sps, pps)
            }
            previous = pos + 3
        }
        return null
    }

    private fun Byte.u(): Int = toInt() and 0xff

    private fun startsNal(bytes: ByteArray, i: Int): Boolean =
        bytes[i].u() == 0 && bytes[i + 1].u() == 0 && bytes[i + 2].u() == 1

    private fun timestamp(bytes: ByteArray, i: Int): Long =
        ((bytes[i].u().toLong() and 0x0e) shl 29) or
            (bytes[i + 1].u().toLong() shl 22) or
            ((bytes[i + 2].u().toLong() and 0xfe) shl 14) or
            (bytes[i + 3].u().toLong() shl 7) or (bytes[i + 4].u().toLong() shr 1)
}
