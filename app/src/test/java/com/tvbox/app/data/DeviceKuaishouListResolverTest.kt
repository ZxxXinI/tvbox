package com.tvbox.app.data

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DeviceKuaishouListResolverTest {
    @Test
    fun recommendedMapsToGameId1AndCachesHighestBitratePlayUrl() = runBlocking {
        val requestedUrls = mutableListOf<String>()
        val payload = """
            {
              "data": {
                "hasMore": false,
                "list": [
                  {
                    "author": {"id": "3xabc123", "name": "主播K"},
                    "caption": "快手测试房",
                    "poster": "https://img.yximgs.com/p.jpg",
                    "watchingCount": "1.2万",
                    "playUrls": [
                      {
                        "adaptationSet": {
                          "representation": [
                            {"bitrate": 1000, "name": "高清", "hidden": false, "url": "https://tx.pull.yximgs.com/sd.flv?txSecret=1"},
                            {"bitrate": 8000, "name": "蓝光 质臻", "hidden": false, "url": "https://tx.pull.yximgs.com/fhd.flv?txSecret=2"},
                            {"bitrate": 12000, "name": "隐藏档", "hidden": true, "url": "https://tx.pull.yximgs.com/hidden.flv?txSecret=3"}
                          ]
                        }
                      }
                    ]
                  }
                ]
              }
            }
        """.trimIndent()
        val resolver = DeviceKuaishouListResolver { url, _ ->
            requestedUrls += url
            payload
        }
        val page = resolver.getRooms("recommended", 1)
        assertEquals(1, requestedUrls.size)
        assertTrue(requestedUrls.first().contains("/live_api/gameboard/list"))
        assertTrue(requestedUrls.first().contains("gameId=1"))
        assertEquals(1, page.rooms.size)
        assertEquals(12_000, page.rooms.first().online)

        val stream = resolver.resolve(page.rooms.first(), forceRefresh = false)
        assertNotNull(stream)
        assertEquals(1, requestedUrls.size) // hit cache
        assertEquals("蓝光 质臻", stream?.quality)
        assertEquals("https://tx.pull.yximgs.com/fhd.flv?txSecret=2", stream?.candidates?.first()?.url)
        assertEquals(2, stream?.candidates?.size)

        val refreshed = resolver.resolve(page.rooms.first(), forceRefresh = true)
        assertNotNull(refreshed)
        assertEquals(2, requestedUrls.size) // forceRefresh re-fetches list
    }
}
