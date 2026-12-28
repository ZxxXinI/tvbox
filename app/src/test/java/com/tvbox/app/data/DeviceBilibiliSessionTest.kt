package com.tvbox.app.data

import com.tvbox.app.domain.PlatformLiveStreamCandidate
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DeviceBilibiliSessionTest {
    @Test
    fun anonymousBootstrapGetsVisitorIdWithoutDeadlockAndFiltersWebSocketHosts() = runBlocking {
        val client = clientReturning { path ->
            when (path) {
                "/room/v1/Room/get_info" -> """{"code":0,"data":{"room_id":1337}}"""
                "/x/frontend/finger/spi" -> """{"code":0,"data":{"b_3":"visitor-id"}}"""
                "/x/web-interface/nav" -> """{"code":-101,"data":{"wbi_img":{"img_url":"https://i0.hdslb.com/7cd084941338484aae1ad9425b84077c.png","sub_url":"https://i0.hdslb.com/4932caff0ff746eab6f01bf08b70ac45.png"}}}"""
                "/xlive/web-room/v1/index/getDanmuInfo" -> """{"code":0,"data":{"token":"fixture","host_list":[{"host":"broadcastlv.chat.bilibili.com","wss_port":443},{"host":"chat.bilibili.com.example.net","wss_port":443}]}}"""
                else -> error("Unexpected request: $path")
            }
        }
        val info = withTimeout(3_000) { DeviceBilibiliSession(client = client).danmakuInfo("42") }
        assertEquals("1337", info?.roomId)
        assertEquals("visitor-id", info?.buvid)
        assertEquals(listOf("wss://broadcastlv.chat.bilibili.com:443/sub"), info?.urls)
    }

    @Test
    fun qrLoginOnlyStoresCookieAfterConfirmationAndLogoutClearsIt() = runBlocking {
        val store = InMemoryBilibiliCookieStore()
        var confirmed = false
        val client = clientReturning(cookie = { if (confirmed) "SESSDATA=fixture-session; HttpOnly" else null }) { path ->
            when {
                path.endsWith("/generate") -> """{"code":0,"data":{"url":"https://account.bilibili.com/h5/account-h5/auth/scan","qrcode_key":"fixture-key"}}"""
                confirmed -> """{"code":0,"data":{"code":0}}"""
                else -> """{"code":0,"data":{"code":86101}}"""
            }
        }
        val session = DeviceBilibiliSession(store, client)
        val qr = session.generateQrcode()
        assertEquals("waiting", session.pollQrcode(qr.qrcodeKey).state)
        assertFalse(session.hasLoginCookie())
        confirmed = true
        assertEquals("success", session.pollQrcode(qr.qrcodeKey).state)
        assertTrue(session.hasLoginCookie())
        session.logout()
        assertFalse(session.hasLoginCookie())
    }

    private fun clientReturning(
        cookie: () -> String? = { null },
        respond: (path: String) -> String,
    ): OkHttpClient = OkHttpClient.Builder().addInterceptor { chain ->
        val request = chain.request()
        Response.Builder()
            .request(request)
            .protocol(Protocol.HTTP_1_1)
            .code(200)
            .message("OK")
            .body(respond(request.url.encodedPath).toResponseBody())
            .apply { cookie()?.let { addHeader("Set-Cookie", it) } }
            .build()
    }.build()

    @Test
    fun extractBilibiliCookiesKeepsKnownAuthFieldsInOrder() {
        val headers = listOf(
            "DedeUserID=123456; Path=/; Domain=.bilibili.com",
            "SESSDATA=abc%2C1795000000%2Cxyz; Path=/; HttpOnly",
            "bili_jct=csrf_token; Path=/",
            "other=ignored; Path=/",
        )
        assertEquals(
            "SESSDATA=abc%2C1795000000%2Cxyz; bili_jct=csrf_token; DedeUserID=123456",
            extractBilibiliCookies(headers),
        )
    }

    @Test
    fun parseSessdataExpiresAtFormatsUnixTimestamp() {
        val date = parseSessdataExpiresAt("SESSDATA=abc%2C1795000000%2Cxyz; bili_jct=1")
        assertTrue(date.matches(Regex("\\d{4}-\\d{2}-\\d{2}")))
        assertEquals("", parseSessdataExpiresAt("bili_jct=1"))
    }

    @Test
    fun signBilibiliWbiParamsAddsWtsAndDeterministicWRid() {
        val signed = signBilibiliWbiParams(
            params = mapOf("room_id" to "1001", "qn" to "10000"),
            imgKey = "7cd084941338484aae1ad9425b84077c",
            subKey = "4932caff0ff746eab6f01bf08b70ac45",
            wtsSeconds = 1700000000L,
        )
        assertEquals("1700000000", signed["wts"])
        assertEquals(32, signed["w_rid"]?.length)
        assertTrue(signed["w_rid"].orEmpty().all { it in '0'..'9' || it in 'a'..'f' })
    }

    @Test
    fun deprioritizePcdnCandidatesPlacesStandardCdnFirst() {
        val candidates = listOf(
            PlatformLiveStreamCandidate("pcdn", "flv", "https://xy123.mcdn.bilivideo.cn/live.flv"),
            PlatformLiveStreamCandidate("cdn1", "flv", "https://d1--cn-gotcha04.bilivideo.com/live.flv"),
            PlatformLiveStreamCandidate("p2p", "hls", "https://edge.szbdyd.com/live.m3u8"),
            PlatformLiveStreamCandidate("cdn2", "hls", "https://cn-sh-ct.bilivideo.com/live.m3u8"),
        )
        val ordered = deprioritizePcdnCandidates(candidates)
        assertEquals(listOf("cdn1", "cdn2", "pcdn", "p2p"), ordered.map { it.cdn })
    }

    @Test
    fun emptyCookieStoreReportsLoggedOut() = runBlocking {
        val session = DeviceBilibiliSession(InMemoryBilibiliCookieStore())
        val status = session.loginStatus()
        assertFalse(status.loggedIn)
        assertTrue(status.verified)
    }
}
