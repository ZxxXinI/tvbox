package com.tvbox.app.data

import com.tvbox.app.domain.PlatformLiveRoom
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.CancellationException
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
                    {"sCdnType": "TX", "sFlvUrl": "http://tx.flv.huya.com/src", "sStreamName": "123-s", "sFlvAntiCode": "fm=$fm&ctype=tars_mp&fs=bgct&t=102"},
                    {"sCdnType": "TX", "sHlsUrl": "https://tx.hls.huya.com/src", "sHlsUrlSuffix": "m3u8", "sStreamName": "123-s", "sHlsAntiCode": "fm=$fm&ctype=tars_mp&fs=bgct&t=102"},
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
        assertEquals(listOf("TX", "AL"), stream.candidates.map { it.cdn }.distinct())
        assertEquals(listOf("flv", "hls", "flv"), stream.candidates.map { it.protocol })
        assertTrue(stream.candidates.all { it.url.contains("wsSecret=") })
        assertTrue(stream.candidates.first().url.startsWith("http://tx.flv.huya.com/"))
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

    @Test
    fun resolveKeepsOnlyOfficialHuyaCdnCandidates() = runBlocking {
        val fm = Base64.getEncoder().encodeToString("DWq8BcJ3h6DJt6TY_\$0_\$1_\$2_\$3".toByteArray())
        val anti = "fm=$fm&ctype=tars_mp&fs=bgct&t=102"
        val payload = """
            {"data":{"liveStatus":"ON","liveData":{"profileRoom":"660000","uid":12345678},
            "stream":{"baseSteamInfoList":[
              {"sCdnType":"TX","sFlvUrl":"https://tx.flv.huya.com/src","sStreamName":"123-s","sFlvAntiCode":"$anti"},
              {"sCdnType":"BAD","sFlvUrl":"https://example.net/src","sStreamName":"123-s","sFlvAntiCode":"$anti"},
              {"sCdnType":"PATH","sFlvUrl":"https://tx.flv.huya.com/src","sStreamName":"123?s=1","sFlvAntiCode":"$anti"}
            ]}}}
        """.trimIndent()
        val stream = DeviceHuyaMpResolver { _, _ -> payload }.resolve(room())
        assertEquals(listOf("TX"), stream.candidates.map { it.cdn })
    }

    @Test
    fun repositoryPrefersHuyaMpAndFallsBackOnMetadataFailure() = runBlocking {
        val metadata = """
            {"data":{"liveStatus":"ON","liveData":{"profileRoom":"660000","uid":12345678},
            "stream":{"baseSteamInfoList":[{"sCdnType":"TX","sFlvUrl":"https://tx.flv.huya.com/src",
            "sStreamName":"123-s","sFlvAntiCode":"fm=${fm()}&ctype=tars_mp&fs=bgct&t=102"}]}}}
        """.trimIndent()
        var oldCalls = 0
        val oldResolver = DevicePlatformLiveResolver { url, _ ->
            oldCalls++
            DeviceLiveResponse(checkNotNull(url.toHttpUrlOrNull()), 200, OLD_HUYA_PAGE)
        }
        val preferred = DefaultPlatformLiveRepository(
            oldResolver,
            huyaMpResolver = DeviceHuyaMpResolver { _, _ -> metadata },
        ).resolve(room())
        assertEquals(0, oldCalls)
        assertEquals("TX", preferred.activeCandidate.cdn)

        val fallback = DefaultPlatformLiveRepository(
            oldResolver,
            huyaMpResolver = DeviceHuyaMpResolver { _, _ -> throw IOException("元数据暂不可用") },
        ).resolve(room())
        assertEquals(1, oldCalls)
        assertTrue(fallback.url.contains("wsSecret=issued"))

        val refreshed = DefaultPlatformLiveRepository(
            oldResolver,
            huyaMpResolver = DeviceHuyaMpResolver { _, _ -> error("fast route must not be reused on refresh") },
        ).resolve(room(), forceRefresh = true)
        assertEquals(2, oldCalls)
        assertTrue(refreshed.url.contains("wsSecret=issued"))
    }

    @Test
    fun repositoryDoesNotSwallowOfflineOrCancellation() = runBlocking {
        var oldCalls = 0
        val oldResolver = DevicePlatformLiveResolver { _, _ ->
            oldCalls++
            error("old route must not be called")
        }
        val offline = DefaultPlatformLiveRepository(
            oldResolver,
            huyaMpResolver = DeviceHuyaMpResolver { _, _ -> """{"data":{"liveStatus":"OFF"}}""" },
        )
        assertTrue(runCatching { offline.resolve(room()) }.exceptionOrNull()?.message.orEmpty().contains("未开播"))
        val cancelled = DefaultPlatformLiveRepository(
            oldResolver,
            huyaMpResolver = DeviceHuyaMpResolver { _, _ -> throw CancellationException("stop") },
        )
        assertTrue(runCatching { cancelled.resolve(room()) }.exceptionOrNull() is CancellationException)
        assertEquals(0, oldCalls)
    }

    private fun room() = PlatformLiveRoom("huya:660000", "huya", "660000", "old", "", "", 0, "1", "")

    private fun fm() = Base64.getEncoder().encodeToString("DWq8BcJ3h6DJt6TY_\$0_\$1_\$2_\$3".toByteArray())

    private companion object {
        val OLD_HUYA_PAGE = """
            var TT_ROOM_DATA = {"profileRoom":660000,"isOn":true,"isPayRoom":0};
            var hyPlayerConfig = { stream: {"data":[{"gameLiveInfo":{"profileRoom":660000},
              "gameStreamInfoList":[{"sStreamName":"123test","sCdnType":"TX","sFlvUrl":"https://tx.flv.huya.com/src",
              "sFlvUrlSuffix":"flv","sFlvAntiCode":"wsSecret=issued&amp;wsTime=7fffffff"}]}]} };
        """.trimIndent()
    }
}
