package com.tvbox.app.data

import java.io.IOException
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DevicePlatformLiveDirectoryTest {
    @Test fun fiveEntrancesDoNotNeedNetworkOrServiceConfiguration() = runBlocking {
        val never = DevicePlatformLiveDirectory { _, _ -> error("Unexpected request") }
        val repo = DefaultPlatformLiveRepository(DevicePlatformLiveResolver { _, _ -> error("Unexpected request") }, never)
        assertEquals(listOf("douyu", "huya", "bilibili", "douyin", "kuaishou"), repo.getSites().map { it.id })
    }

    @Test fun fiveDirectoriesUseTheirOwnPublicPlatformAndPreserveRoomIdentity() = runBlocking {
        val cases = listOf(
            Case("douyu", "88", "www.douyu.com", """{"data":{"rl":[{"rid":101,"type":1,"rn":"test"}],"pgcnt":3}}""", 3),
            Case("huya", "88", "www.huya.com", """{"data":{"datas":[{"profileRoom":"101","introduction":"test"}],"totalPage":2}}""", 2),
            Case("bilibili", "2:88", "api.live.bilibili.com", """{"code":0,"data":[{"roomid":101,"title":"test"}]}""", 1),
            Case("douyin", "88,1", "live.douyin.com", frame("""3:{"roomsData":{"data":[{"web_rid":"101","room":{"title":"test"}}]}}"""), 1),
            Case("kuaishou", "88", "live.kuaishou.com", """{"data":{"list":[{"author":{"id":"101"},"caption":"test"}],"hasMore":true}}""", 2),
        )
        cases.forEach { c ->
            val directory = DevicePlatformLiveDirectory { url, _ ->
                val address = checkNotNull(url.toHttpUrlOrNull())
                assertEquals(c.host, address.host)
                DeviceLiveResponse(address, 200, c.body)
            }
            val page = directory.rooms(c.site, c.category, 1)
            assertEquals(c.pages, page.pageCount)
            assertEquals("${c.site}:101", page.rooms.single().id)
            assertEquals(c.category, page.rooms.single().categoryId)
        }
    }

    @Test fun restrictedCategoryDoesNotHideOtherSitesAndDouyinGroupsFollowPublicPage() = runBlocking {
        val directory = DevicePlatformLiveDirectory { url, _ ->
            val address = checkNotNull(url.toHttpUrlOrNull())
            if (address.host == "m.douyu.com") DeviceLiveResponse(address, 403, "")
            else DeviceLiveResponse(address, 200, frame(
                """3:{"liveCategoryData":[{"partition":{"id_str":"88","type":1,"title":"parent"},"sub_partition":[{"partition":{"id_str":"89","title":"child"}}]}]}""",
            ))
        }
        assertTrue(runCatching { directory.categories("douyu") }.exceptionOrNull() is IOException)
        val tree = directory.categories("douyin")
        assertEquals(listOf("recommended", "88,1"), tree.parentCategories.map { it.id })
        assertEquals(listOf("recommended", "88,1", "89,1"), tree.categories.map { it.id })
    }

    @Test fun huyaCategoryAcceptsWrappedGameIdentifiers() = runBlocking {
        val directory = DevicePlatformLiveDirectory { url, _ ->
            DeviceLiveResponse(checkNotNull(url.toHttpUrlOrNull()), 200,
                """{"data":[{"gid":{"value":"88,0"},"gameFullName":"test"},{"gid":862.0,"gameFullName":"CS2"}]}""")
        }
        val ids = directory.categories("huya").categories.map { it.id }
        assertTrue("88" in ids && "862" in ids)
    }

    private fun frame(text: String) = "<script>self.__pace_f.push([1,${JsonPrimitive(text)}])</script>"
    private data class Case(val site: String, val category: String, val host: String, val body: String, val pages: Int)
}
