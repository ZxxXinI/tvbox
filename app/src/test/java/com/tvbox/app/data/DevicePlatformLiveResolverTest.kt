package com.tvbox.app.data

import com.tvbox.app.domain.PlatformLiveRoom
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

class DevicePlatformLiveResolverTest {
    @Test fun allFiveResolveOnlyThroughTheirPublicPlatformLocations() = runBlocking {
        val fixtures = listOf(
            Fixture("huya", "123", "www.huya.com", "flv", listOf(huya)),
            Fixture("douyin", "123", "live.douyin.com", "flv", listOf(douyin)),
            Fixture("douyu", "123", "www.douyu.com", "flv", listOf(douyu)),
            Fixture("bilibili", "123", "api.live.bilibili.com", "hls", listOf(bilibiliRoom, bilibiliLines)),
            Fixture("kuaishou", "public123", "live.kuaishou.com", "hls", listOf(kuaishou)),
        )
        for (f in fixtures) {
            val requested = mutableListOf<String>()
            val resolver = DevicePlatformLiveResolver { url, headers ->
                assertFalse(headers.keys.any { it.equals("cookie", true) })
                val u = checkNotNull(url.toHttpUrlOrNull())
                assertEquals(f.origin, u.host)
                DeviceLiveResponse(u, 200, f.responses[requested.size].also { requested += url })
            }
            val stream = DefaultPlatformLiveRepository(resolver)
                .resolve(room(f.site, f.id), forceRefresh = true)
            assertEquals(f.responses.size, requested.size)
            assertEquals(f.protocol, stream.protocol)
            assertEquals(1, stream.candidates.size)
            assertTrue(stream.url.contains("t=1") || stream.url.contains("wsSecret=issued"))
            if (f.site == "bilibili") assertEquals("高清", stream.quality)
        }
    }

    @Test fun platformRestrictionsOrMissingUrlsNeverFallBackToTheService() = runBlocking {
        suspend fun blocked(site: String, body: String, code: Int, expected: String) {
            var calls = 0
            val resolver = DevicePlatformLiveResolver { url, _ ->
                calls++
                DeviceLiveResponse(checkNotNull(url.toHttpUrlOrNull()), code, body)
            }
            val failure = runCatching {
                DefaultPlatformLiveRepository(resolver).resolve(room(site))
            }.exceptionOrNull()
            assertTrue(failure is IOException)
            assertTrue(failure?.message.orEmpty().contains(expected))
            assertEquals(1, calls)
        }
        blocked("huya", huya.replace("\"isPayRoom\":0", "\"isPayRoom\":1"), 200, "未尝试绕过")
        blocked("douyin", "", 403, "未尝试绕过")
        blocked("douyu", douyu.replace("cdn.douyucdn.cn", "cdn.douyucdn.cn.example.net"), 200, "未提供可用")
        blocked("douyu", douyu.replace("\"show_status\":1", "\"show_status\":2"), 200, "未开播")
        blocked("douyu", douyu.replace("live_url", "other_url"), 200, "未提供可用")
    }

    @Test fun bootstrapReadsStaticTextButNeverExecutesScript() {
        val content = "甲\n乙"
        val length = content.encodeToByteArray().size.toString(16)
        val first = frame("1:{\"ok\":true}\na:T$length,甲")
        val second = frame("\n乙")
        assertEquals(content, "$first$second".paceChunks().toList().paceText("\$a"))
        val nonStatic = "self.__pace_f.push([1,window.evil()])"
        assertNull("$first$nonStatic$second".paceChunks().toList().paceText("\$a"))
    }

    @Test fun publicFormatHintsAndOwnerRoomIdWorkWithoutFallingBack() = runBlocking {
        val payloads = listOf(
            Triple("douyin", "123", frame("2:" + """
                {"roomStore":{"roomInfo":{"room":{"status":2,"owner":{"web_rid":"123"},
                "flv_pull_url":{"HD":"https://pull.douyincdn.com/live/opaque?t=1"}}}}}
            """.trimIndent() + "\n")),
            Triple("kuaishou", "public123", """
                window.__INITIAL_STATE__ = {"liveroom":{"playList":[{"isLiving":true,
                "author":{"id":"public123"},"liveStream":{"playUrls":{"hls":{"url":"https://pull.kwaicdn.com/live/opaque?t=1"}}}}]}};
            """.trimIndent()),
        )
        payloads.forEach { (site, id, data) ->
            val resolver = DevicePlatformLiveResolver { url, _ ->
                DeviceLiveResponse(checkNotNull(url.toHttpUrlOrNull()), 200, data)
            }
            val stream = resolver.resolve(room(site, id))
            assertEquals(if (site == "douyin") "flv" else "hls", stream.protocol)
        }
    }

    @Test fun publicPlayerUsesOnlyCurrentRoomAndDoesNotMixProfileHeaders() = runBlocking {
        val lookups = mutableListOf<String>()
        val resolver = DevicePlatformLiveResolver(publicPlayer = { site, id ->
            lookups += "$site:$id"
            val url = if (site == "huya") "https://hs.flv.huya.com/src/demo.flv?t=1"
                else "https://stream-test.edgesrv.com/live/123abc.flv?t=2"
            PublicMedia(url, "guest")
        }) { url, _ ->
            val body = if ("huya" in url) huya else douyu.replace("live_url", "missing")
            DeviceLiveResponse(checkNotNull(url.toHttpUrlOrNull()), 200, body)
        }
        val mobile = resolver.resolve(room("huya"))
        assertEquals("https://m.huya.com/", mobile.headers["Referer"])
        assertEquals("guest", mobile.headers["User-Agent"])
        assertEquals("hs.flv.huya.com", mobile.candidates.single().cdn)
        val alias = resolver.resolve(room("douyu"))
        assertEquals("https://www.douyu.com", alias.headers["Origin"])
        assertEquals("https://stream-test.edgesrv.com/live/123abc.flv?t=2", alias.url)
        assertEquals(listOf("huya:123", "douyu:123"), lookups)
    }

    @Test fun playerNeverRunsForRestrictedOfflineOrAlreadyPlayableDouyu() = runBlocking {
        var calls = 0
        for (body in listOf(douyu, douyu.replace("show_status", "offline"), huya.replace("isPayRoom\":0", "isPayRoom\":1"))) {
            val resolver = DevicePlatformLiveResolver(publicPlayer = { _, _ -> calls++; null }) { url, _ ->
                DeviceLiveResponse(checkNotNull(url.toHttpUrlOrNull()), 200, body)
            }
            val result = runCatching { resolver.resolve(room(if ("TT_ROOM" in body) "huya" else "douyu")) }
            assertEquals(body == douyu, result.isSuccess)
        }
        assertEquals(0, calls)
    }

    @Test fun mediaAndAliasChecksRejectForeignOriginsAndMismatchedRooms() {
        assertTrue(isDouyuRoomRedirect("https://www.douyu.com/171717"))
        assertFalse(isDouyuRoomRedirect("https://www.douyu.com.evil.test/123"))
        assertFalse(isDouyuRoomRedirect("https://www.douyu.com/room/login"))
        assertFalse(validRoomMedia("douyu", "123", "https://edge.edgesrv.com/live/1234abc.flv"))
        assertFalse(validRoomMedia("douyu", "123", "https://edge.edgesrv.com.evil.test/live/123abc.flv"))
        assertFalse(validRoomMedia("huya", "123", "https://user@tx.flv.huya.com/src/demo.flv"))
        assertFalse(validRoomMedia("huya", "123", "https://tx.flv.huya.com:444/src/demo.flv"))
        assertFalse(validRoomMedia("huya", "123", "https://tx.flv.huya.com/src/ad.mp4"))
    }

    private fun room(site: String, id: String = "123") =
        PlatformLiveRoom("$site:$id", site, id, "room", "anchor", "", 0, "", "")

    private data class Fixture(
        val site: String, val id: String, val origin: String, val protocol: String, val responses: List<String>,
    )

    companion object {
        private fun frame(value: String) = "<script>self.__pace_f.push([1,${JsonPrimitive(value)}])</script>"

        private val huya = """
            var TT_ROOM_DATA = {"profileRoom":123,"isOn":true,"isPayRoom":0};
            var hyPlayerConfig = { stream: {"data":[{"gameLiveInfo":{"profileRoom":123},
              "gameStreamInfoList":[{"sStreamName":"123test","sCdnType":"TX","sFlvUrl":"https://tx.flv.huya.com/src",
              "sFlvUrlSuffix":"flv","sFlvAntiCode":"wsSecret=issued&amp;wsTime=7fffffff"}]}]} };
        """.trimIndent()
        private val douyin = frame("""2:{"roomStore":{"roomInfo":{}}}""" + "\n") + frame(
            """3:{"roomStore":{"roomInfo":{"web_rid":"123","room":{"status":2,"stream_url":{"live_core_sdk_data":{"pull_data":{"stream_data":"${'$'}a"}}}}}}}""" + "\n",
        ) + """{"data":{"hd":{"main":{"flv":"https://pull.douyincdn.com/live/demo.flv?t=1"}}}}""".let {
            frame("a:T${it.encodeToByteArray().size.toString(16)},$it")
        }
        private val douyu = """{"room":{"room_id":123,"show_status":1,"live_url":"https://cdn.douyucdn.cn/live/demo.flv?t=1"}}"""
        private val bilibiliRoom = """{"code":0,"data":{"room_id":123,"live_status":1,"title":"room"}}"""
        private val bilibiliLines = """
            {"code":0,"data":{"room_id":123,"live_status":1,"playurl_info":{"playurl":{
            "g_qn_desc":[{"qn":150,"desc":"高清"}],"stream":[{"protocol_name":"http_hls","format":[{"format_name":"fmp4",
            "codec":[{"codec_name":"avc","base_url":"/live/demo.m3u8?","current_qn":150,
            "url_info":[{"host":"https://cn.bilivideo.com","extra":"t=1"}]}]}]}]}}}}
        """.trimIndent()
        private val kuaishou = """
            window.__INITIAL_STATE__ = {"liveroom":{"activeIndex":0,"playList":[
            {"isLiving":true,"author":{"id":"public123"},"note":"contains undefined","optional":undefined,
            "liveStream":{"id":"abc","playUrls":[{"url":"https://pull.kwaicdn.com/live/demo.m3u8?t=1"}]}}]}};
        """.trimIndent()
    }
}
