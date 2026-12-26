package com.tvbox.app.data

import com.tvbox.app.domain.PlatformLiveRoom
import java.io.IOException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class KuaishouLiveResolverTest {
    private val room = PlatformLiveRoom("kuaishou:demo", "kuaishou", "demo", "直播", "", "", 0, "", "")
    private val hls = "https://ali-origin.hlspull.yximgs.com/live/demo.m3u8?key=a%2Bb&ts=123"
    private val flv = "https://tx-origin.pull.yximgs.com/live/demo.flv?key=c%2Fd&ts=123"

    private fun page(stream: String, config: String = "{}") = """
        <script>window.__INITIAL_STATE__={"liveroom":{"activeIndex":1,"playList":[null,{
          "author":{"id":"demo","name":"主播","living":false},"isLiving":true,"config":$config,
          "liveStream":{"id":"live1","privateLive":false,"url":"https://m.gifshow.com/fw/live/demo",$stream}
        }]}};</script>
    """.trimIndent()

    private suspend fun resolve(body: String) = DevicePlatformLiveResolver { url, headers ->
        assertEquals("https://live.kuaishou.com/u/demo", url)
        assertEquals(url, headers["Referer"])
        assertTrue(headers.keys.none { it.equals("cookie", true) })
        DeviceLiveResponse(checkNotNull(url.toHttpUrlOrNull()), 200, body)
    }.resolve(room)

    @Test fun publicH264BeforeHlsPreservesQueriesAndSkipsUnsupportedHevc() = runBlocking {
        val body = page("""
            "hlsPlayUrl":"$hls","playUrls":{
              "hevc":{"adaptationSet":{"representation":[{"url":"$flv&codec=hevc"}]}},
              "h264":{"adaptationSet":{"representation":[
                {"url":"$flv&level=low","name":"高清"},
                {"url":"$flv","name":"超清","defaultSelect":true},
                {"url":"$flv&level=hidden","hidden":true},
                {"url":"$flv&level=locked","needLogin":true},
                {"url":"$flv"}
              ]}}
            }
        """)
        val result = resolve(body)
        assertEquals("主播", result.anchor)
        assertEquals(listOf(flv, "$flv&level=low", hls), result.candidates.map { it.url })
        assertEquals(listOf("flv", "flv", "hls"), result.candidates.map { it.protocol })
        assertEquals("超清", result.candidates[0].cdn)
    }

    @Test fun eitherPlaybackFieldCanStandAlone() = runBlocking {
        assertEquals(hls, resolve(page("\"hlsPlayUrl\":\"$hls\"")).url)
        val variants = """ "playUrls":{"h264":{"adaptationSet":{"representation":[{"url":"$flv"}]}}}"""
        assertEquals(flv, resolve(page(variants)).url)
    }

    @Test fun privateLoginOfflineAndOtherRoomsDoNotYieldPlayback() = runBlocking {
        val field = "\"hlsPlayUrl\":\"$hls\""
        val body = page(field)
        for ((input, message) in listOf(
            body.replace("\"privateLive\":false", "\"privateLive\":true") to "未尝试绕过",
            page(field, """{"needLoginToWatchHD":true}""") to "未尝试绕过",
            body.replace("\"isLiving\":true", "\"isLiving\":false") to "未开播",
            body.replace("\"id\":\"demo\"", "\"id\":\"123\"") to "未提供可用",
            body.replace("\"activeIndex\":1", "\"activeIndex\":0") to "未开播",
        )) {
            val error = runCatching { resolve(input) }.exceptionOrNull()
            assertTrue(error is IOException && error.message.orEmpty().contains(message))
        }
    }

    @Test fun untrustedCdnAndUnrelatedUrlsAreIgnored() = runBlocking {
        val body = page("""
            "hlsPlayUrl":"https://yximgs.com.example.org/live/demo.m3u8",
            "playUrls":{"h264":{"adaptationSet":{"representation":[
              {"url":"https://example.org/live/demo.flv"}
            ]}},"poster":{"url":"$flv"}}
        """)
        val error = runCatching { resolve(body) }.exceptionOrNull()
        assertTrue(error is IOException && error.message.orEmpty().contains("未提供可用"))
    }
}
