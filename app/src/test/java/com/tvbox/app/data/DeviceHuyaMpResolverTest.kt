package com.tvbox.app.data

import com.tvbox.app.domain.PlatformLiveRoom
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException
import java.util.Base64

class DeviceHuyaMpResolverTest {
    @Test
    fun buildHuyaMpAntiCodeComputesWsSecretAndRequiredParams() {
        val fm = Base64.getEncoder().encodeToString("DWq8BcJ3h6DJt6TY_\$0_\$1_\$2_\$3".toByteArray())
        val signed = buildHuyaMpAntiCode(
            streamName = "123456-stream",
            antiCode = "fm=$fm&ctype=tars_mp&fs=bgct&t=102",
            uid = 998877L,
            nowMs = 1_700_000_000_000L,
        )
        assertTrue(signed.contains("wsSecret="))
        assertTrue(signed.contains("ctype=tars_mp"))
        assertTrue(signed.contains("u=998877"))
        assertTrue(signed.contains("codec=264"))
    }

    @Test
    fun resolveParsesMultiCdnAndSkipsHdrQualityLabel() = runBlocking {
        val fm = Base64.getEncoder().encodeToString("DWq8BcJ3h6DJt6TY_\$0_\$1_\$2_\$3".toByteArray())
        val payload = """
            {
              "data": {
                "liveStatus": "ON",
                "liveData": {
                  "profileRoom": "660000",
                  "uid": 12345678,
                  "nick": "主播A",
                  "introduction": "测试房间",
                  "bitRate": 8000,
                  "bitRateInfo": "[{\"sDisplayName\":\"HDR蓝光\"},{\"sDisplayName\":\"蓝光8M\"}]"
                },
                "stream": {
                  "baseSteamInfoList": [
                    {"sCdnType": "TX", "sFlvUrl": "https://tx.flv.huya.com/src", "sStreamName": "123-s", "sFlvAntiCode": "fm=$fm&ctype=tars_mp&fs=bgct&t=102"},
                    {"sCdnType": "AL", "sFlvUrl": "https://al.flv.huya.com/src", "sStreamName": "123-s", "sFlvAntiCode": "fm=$fm&ctype=tars_mp&fs=bgct&t=102"}
                  ]
                }
              }
            }
        """.trimIndent()
        val resolver = DeviceHuyaMpResolver { _, _ -> payload }
        val room = PlatformLiveRoom("huya:660000", "huya", "660000", "old", "", "", 0, "1", "")
        val stream = resolver.resolve(room)
        assertEquals("测试房间", stream.title)
        assertEquals("主播A", stream.anchor)
        assertEquals("蓝光8M", stream.quality)
        assertEquals(listOf("TX", "AL"), stream.candidates.map { it.cdn })
        assertTrue(stream.candidates.all { it.protocol == "flv" && it.url.contains("wsSecret=") })
    }

    @Test
    fun resolveReportsOfflineWhenLiveStatusIsOff() = runBlocking {
        val resolver = DeviceHuyaMpResolver { _, _ ->
            """{"data":{"liveStatus":"OFF","liveData":{"introduction":"下播了"}}}"""
        }
        val room = PlatformLiveRoom("huya:660000", "huya", "660000", "old", "", "", 0, "1", "")
        val error = runCatching { resolver.resolve(room) }.exceptionOrNull()
        assertTrue(error is IOException)
        assertTrue(error?.message.orEmpty().contains("未开播"))
    }
}
