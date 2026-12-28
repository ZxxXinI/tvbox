package com.tvbox.app.data

import com.tvbox.app.domain.PlatformLiveRoom
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class KuaishouDirectoryPlaybackTest {
    private val latest = "https://tx-origin.pull.yximgs.com/live/test.flv?k=2"
    private val previous = "https://tx-origin.pull.yximgs.com/live/test.flv?k=1"
    private val secondary = "https://cdn.kwaicdn.com/live/test.m3u8?k=3"

    @Test fun browsingCachesPublicCandidatesAndPrefersHigherBitrate() = runBlocking {
        var requests = 0
        val directory = DevicePlatformLiveDirectory { url, _ ->
            requests++
            response(url, page(row(variant(secondary, 100) + "," + variant(latest, 500))))
        }
        val repository = DefaultPlatformLiveRepository(noRoomPage(), directory)
        val room = repository.getRooms("kuaishou", "recommended", 4).rooms.single()
        val stream = repository.resolve(room)
        assertEquals(listOf(latest, secondary), stream.candidates.map { it.url })
        assertEquals("https://live.kuaishou.com/", stream.headers["Referer"])
        assertEquals(1, requests)
    }

    @Test fun refreshUsesKnownPageAndDoesNotReviveOldCandidate() = runBlocking {
        var current = page(row(variant(previous, 100)))
        val pages = mutableListOf<String?>()
        val directory = DevicePlatformLiveDirectory { url, _ ->
            pages += checkNotNull(url.toHttpUrlOrNull()).queryParameter("page")
            response(url, current)
        }
        val repository = DefaultPlatformLiveRepository(noRoomPage(), directory)
        val room = repository.getRooms("kuaishou", "recommended", 5).rooms.single()
        current = page(row(variant(latest, 100)))
        assertEquals(latest, repository.resolve(room, forceRefresh = true).url)
        current = page()
        val resolver = DevicePlatformLiveResolver { url, _ ->
            response(url, """window.__INITIAL_STATE__={"liveroom":{"playList":[{"isLiving":true,"author":{"id":"testroom"},"liveStream":{"id":"x","hlsPlayUrl":"$secondary"}}]}};""")
        }
        assertEquals(secondary, DefaultPlatformLiveRepository(resolver, directory).resolve(room, true).url)
        assertEquals(listOf("5", "5", "5"), pages)
    }

    @Test fun expiredEntriesAndColdFavoritesFetchCurrentPublicList() = runBlocking {
        var clock = 1L
        var calls = 0
        val directory = DevicePlatformLiveDirectory(nowMs = { clock }) { url, _ ->
            calls++
            response(url, if (calls == 1) page(row(variant(previous, 100))) else page(row(variant(latest, 100))))
        }
        val repository = DefaultPlatformLiveRepository(noRoomPage(), directory)
        val favorite = PlatformLiveRoom("kuaishou:testroom", "kuaishou", "testroom", "test", "", "", 0, "recommended", "")
        assertEquals(previous, repository.resolve(favorite).url)
        clock += 10 * 60_000
        assertEquals(latest, repository.resolve(favorite).url)
        assertEquals(2, calls)
    }

    @Test fun skipsHiddenRestrictedAndForeignVariants() = runBlocking {
        val directory = DevicePlatformLiveDirectory { url, _ ->
            response(url, page(row(listOf(
                variant("https://cdn.kwaicdn.com.invalid/live/test.flv", 5_000),
                variant("https://name@cdn.kwaicdn.com/live/test.flv", 4_000),
                variant(previous, 3_000, ""","hidden":1"""),
                variant(previous, 2_000, ""","needLogin":true"""),
                variant(latest, 100),
            ).joinToString(","))))
        }
        val repository = DefaultPlatformLiveRepository(noRoomPage(), directory)
        val room = repository.getRooms("kuaishou", "1", 1).rooms.single()
        assertEquals(listOf(latest), repository.resolve(room).candidates.map { it.url })
    }

    @Test fun accessDenialAndCancellationDoNotFallBack() = runBlocking {
        val room = PlatformLiveRoom("kuaishou:testroom", "kuaishou", "testroom", "test", "", "", 0, "1", "")
        for (error in listOf(CancellationException("stop"), DeviceLiveDirectoryAccessException("blocked"))) {
            val directory = DevicePlatformLiveDirectory { url, _ ->
                if (error is CancellationException) throw error
                DeviceLiveResponse(checkNotNull(url.toHttpUrlOrNull()), 403, "")
            }
            val thrown = runCatching { DefaultPlatformLiveRepository(noRoomPage(), directory).resolve(room) }.exceptionOrNull()
            assertTrue("expected ${error.javaClass.simpleName}", error.javaClass.isInstance(thrown))
        }
        val directory = DevicePlatformLiveDirectory { url, _ ->
            response(url, page(row(variant(previous, 100), ""","needLogin":true""")))
        }
        val repository = DefaultPlatformLiveRepository(noRoomPage(), directory)
        repository.getRooms("kuaishou", "1", 1)
        assertTrue(runCatching { repository.resolve(room) }.exceptionOrNull() is IOException)
    }

    private fun response(url: String, body: String) = DeviceLiveResponse(checkNotNull(url.toHttpUrlOrNull()), 200, body)
    private fun noRoomPage() = DevicePlatformLiveResolver { _, _ -> error("unexpected room page request") }
    private fun variant(url: String, bitrate: Int, flags: String = "") = """{"url":"$url","bitrate":$bitrate,"name":"test"$flags}"""
    private fun row(variants: String, flags: String = "") = """{"author":{"id":"testroom"},"caption":"test","living":false,"playUrls":[{"adaptationSet":{"representation":[$variants]}}]$flags}"""
    private fun page(row: String = "") = """{"data":{"list":[$row],"hasMore":false}}"""
}
