package com.tvbox.app.domain

import com.tvbox.app.data.HlsMidrollSession
import java.io.ByteArrayInputStream
import java.net.URI
import okhttp3.OkHttpClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HlsMidrollTest {
    private val base = URI("https://example.test/movie/index.m3u8")

    @Test fun explicitMarkedGroupUsesOriginalTimelineAndDoesNotRetryInsideSameGroup() {
        val playlist = vod(
            parts("episode", 2),
            "# ppvod-ad-injected v1\n" + parts("/ad/clip", 3),
            parts("resume", 2),
        )
        val candidate = HlsMidroll.candidates(base, playlist).single()
        assertEquals(8_000L, candidate.startMs)
        assertEquals(20_000L, candidate.endMs)
        assertTrue(candidate.confirmedByPlaylist)

        val playback = HlsMidrollSession(OkHttpClient())
        playback.observe(base, playlist.toByteArray(), 28_000_000L)
        assertNull(playback.skipTarget(7_999L, 28_000L, 800L))
        assertNull(playback.skipTarget(8_001L, 25_000L, 900L))
        assertEquals(20_000L, playback.skipTarget(8_001L, 28_000L, 1_000L))
        assertNull(playback.skipTarget(8_020L, 28_000L, 1_500L))
        assertNull(playback.skipTarget(22_000L, 28_000L, 2_100L))
        assertEquals(20_000L, playback.skipTarget(16_000L, 28_000L, 3_000L))
    }

    @Test fun recurringForeignClearGroupWorksWithEncryptedProgramme() {
        val same = parts("/advert/clip", 3)
        val playlist = vod(
            "#EXT-X-KEY:METHOD=AES-128,URI=\"keys/a\"\n" + parts("main", 2),
            "#EXT-X-KEY:METHOD=NONE\n$same",
            "#EXT-X-KEY:METHOD=AES-128,URI=\"keys/a\"\n" + parts("other", 2),
            "#EXT-X-KEY:METHOD=NONE\n$same",
            "#EXT-X-KEY:METHOD=AES-128,URI=\"keys/a\"\n" + parts("finish", 2),
        )
        assertEquals(listOf(8_000L, 28_000L), HlsMidroll.candidates(base, playlist)
            .filter { it.confirmedByPlaylist }.map { it.startMs })
    }

    @Test fun liangziMarkerImmediatelyBeforeBoundaryBelongsToFollowingGroup() {
        val playlist = vod(
            parts("episode", 2) + "\n# ppvod-ad-injected v1",
            parts("/ad/clip", 3),
            parts("resume", 2),
        )
        val candidate = HlsMidroll.candidates(base, playlist).single()
        assertTrue(candidate.confirmedByPlaylist)
        assertEquals(8_000L, candidate.startMs)
        assertEquals(20_000L, candidate.endMs)

        val misplaced = vod(
            parts("episode", 1) + "\n# ppvod-ad-injected v1\n" + parts("more", 1),
            parts("/ad/clip", 3),
            parts("resume", 2),
        )
        assertFalse(HlsMidroll.candidates(base, misplaced).single().confirmedByPlaylist)
    }

    @Test fun sameDirectoryNeedsStableEncodingAndReturningPts() {
        val candidate = HlsMidroll.candidates(base, vod(parts("before", 2), parts("break", 2), parts("after", 2))).single()
        assertFalse(candidate.confirmedByPlaylist)
        val headers = mapOf(
            "before1.ts" to HlsVideoHeader(9_000_000L, "main", "p"),
            "break0.ts" to HlsVideoHeader(133_200L, "insert", "p"),
            "break1.ts" to HlsVideoHeader(493_200L, "insert", "p"),
            "after0.ts" to HlsVideoHeader(9_360_000L, "main", "p"),
        )
        assertTrue(candidate.confirmsWith { headers[it.uri.path.substringAfterLast('/')] })
        val legitimateChange = headers + ("after0.ts" to HlsVideoHeader(10_080_000L, "main", "p"))
        assertFalse(candidate.confirmsWith { legitimateChange[it.uri.path.substringAfterLast('/')] })
        val noReverseJump = headers + ("break0.ts" to HlsVideoHeader(9_360_000L, "insert", "p"))
        assertFalse(candidate.confirmsWith { noReverseJump[it.uri.path.substringAfterLast('/')] })
    }

    @Test fun repeatingSeparateDirectoryAloneDoesNotConfirmAnUnmarkedGroup() {
        val clip = parts("/extras/clip", 3)
        val playlist = vod(parts("main", 2), clip, parts("other", 2), clip, parts("finish", 2))
        val candidates = HlsMidroll.candidates(base, playlist)
        assertEquals(3, candidates.size)
        assertTrue(candidates.none { it.confirmedByPlaylist })
    }

    @Test fun verifiedAiqiyiClipNeedsExactOrderedSegmentsAndAnIsolatedGroup() {
        val source = URI("https://play.ly166.com:65/episode/index.m3u8")
        val path = "/stream/20261119/6afe980906206cf1f5be2124/2916b8"
        val segments = listOf(
            "indexcaf6203710cb7D15.jpeg", "indexgfG883Ec6416D2Ea.jpeg", "index83a6fD1DD2G3d3Gf.jpeg",
            "index1EGbED6DD9CG96eE.jpeg", "indexBD73CEba5E152gEf.jpeg",
        ).mapIndexed { index, name -> "#EXTINF:${if (index == 4) "1.566667" else "4"},\n$path/$name" }
        val before = parts("main", 2)
        val after = parts("after", 2)
        val whole = vod(before, segments.joinToString("\n"), after)
        val candidate = HlsMidroll.candidates(source, whole).single()
        assertTrue(candidate.confirmedByPlaylist)
        assertEquals(25_567L, candidate.endMs)

        val changed = whole.replace("#EXTINF:1.566667,", "#EXTINF:1.600000,")
        assertFalse(HlsMidroll.candidates(source, changed).single().confirmedByPlaylist)
        val split = vod(before, segments.take(2).joinToString("\n"), segments.drop(2).joinToString("\n"), after)
        assertTrue(HlsMidroll.candidates(source, split).none { it.confirmedByPlaylist })
    }

    @Test fun groupSplitAcrossDiscontinuitiesCannotConfirmEitherHalf() {
        val candidates = HlsMidroll.candidates(base, vod(
            parts("before", 2), parts("breakA", 2), parts("breakB", 2), parts("after", 2),
        ))
        val headers = mapOf(
            "before1.ts" to HlsVideoHeader(9_000_000L, "main", "p"),
            "breakA0.ts" to HlsVideoHeader(133_200L, "insert", "p"),
            "breakA1.ts" to HlsVideoHeader(493_200L, "insert", "p"),
            "breakB0.ts" to HlsVideoHeader(853_200L, "insert", "p"),
            "breakB1.ts" to HlsVideoHeader(1_213_200L, "insert", "p"),
            "after0.ts" to HlsVideoHeader(9_360_000L, "main", "p"),
        )
        assertEquals(2, candidates.size)
        assertTrue(candidates.none { it.confirmedByPlaylist || it.confirmsWith { segment ->
            headers[segment.uri.path.substringAfterLast('/')]
        } })
    }

    @Test fun slidingPlaylistAndTerminalGroupKeepOriginalPlayback() {
        val playlist = vod(parts("before", 2), "# ppvod-ad-injected v1\n" + parts("/ad/clip", 2))
        assertTrue(HlsMidroll.candidates(base, playlist).isEmpty())
        assertTrue(HlsMidroll.candidates(base, playlist.replace("#EXT-X-ENDLIST", "")).isEmpty())
    }

    @Test fun parsesH264ConfigAndPtsFromTransportStreamWithPrefix() {
        val offset = 75
        val bytes = ByteArray(offset + 188 * 3) { 0xff.toByte() }
        for (packet in 0..2) {
            val i = offset + packet * 188
            bytes[i] = 0x47
            bytes[i + 1] = if (packet == 0) 0x41 else 0x01
            bytes[i + 2] = if (packet == 0) 0 else 1
            bytes[i + 3] = 0x10
        }
        val video = byteArrayOf(
            0, 0, 1, 0xe0.toByte(), 0, 0, 0x80.toByte(), 0x80.toByte(), 5,
            0x21, 0x00, 0x09, 0x10, 0xa1.toByte(),
            0, 0, 0, 1, 0x67, 0x12, 0x34,
            0, 0, 0, 1, 0x68, 0x23, 0x45,
            0, 0, 1, 0x65, 0x11,
        )
        video.copyInto(bytes, offset + 4)
        val header = TsVideoHeader.read(bytes)
        assertNotNull(header)
        assertEquals(133_200L, header?.pts90k)
        assertEquals("g\u00124", header?.sps)
        assertEquals("h#E", header?.pps)
        assertNull(TsVideoHeader.read(bytes.copyOf(50)))
    }

    @Test fun readsLaterVideoConfigWithinBoundedPrefixAndKeepsFirstPts() {
        val bytes = ByteArray(188 * 300) { 0xff.toByte() }
        for (index in 0 until 300) {
            val packet = index * 188
            bytes[packet] = 0x47
            bytes[packet + 1] = if (index == 0 || index == 290) 0x41 else 0x1f
            bytes[packet + 2] = if (index == 0 || index == 290) 0 else 0xff.toByte()
            bytes[packet + 3] = 0x10
        }
        byteArrayOf(
            0, 0, 1, 0xe0.toByte(), 0, 0, 0x80.toByte(), 0x80.toByte(), 5,
            0x21, 0, 9, 0x10, 0xa1.toByte(), 0, 0, 1, 0x61, 1,
        ).copyInto(bytes, 4)
        byteArrayOf(
            0, 0, 1, 0xe0.toByte(), 0, 0, 0x80.toByte(), 0, 0,
            0, 0, 1, 0x67, 0x12, 0x34, 0, 0, 1, 0x68, 0x23, 0x45, 0, 0, 1, 0x65, 0x11,
        ).copyInto(bytes, 290 * 188 + 4)
        assertNull(TsVideoHeader.read(bytes.copyOf(48 * 1_024)))
        assertEquals(HlsVideoHeader(133_200L, "g\u00124", "h#E"), TsVideoHeader.readFrom(ByteArrayInputStream(bytes)))
    }

    private fun parts(stem: String, count: Int): String =
        (0 until count).joinToString("\n") { "#EXTINF:4,\n$stem$it.ts" }

    private fun vod(vararg groups: String): String =
        "#EXTM3U\n" + groups.joinToString("\n#EXT-X-DISCONTINUITY\n") + "\n#EXT-X-ENDLIST\n"
}
