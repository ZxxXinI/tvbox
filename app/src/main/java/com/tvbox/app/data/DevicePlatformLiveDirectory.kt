package com.tvbox.app.data

import com.tvbox.app.domain.PlatformLiveCategory
import com.tvbox.app.domain.PlatformLiveParentCategory
import com.tvbox.app.domain.PlatformLiveRoom
import com.tvbox.app.domain.PlatformLiveSite
import com.tvbox.app.domain.ResolvedPlatformLiveStream
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

internal val builtinLiveSites = listOf(
    PlatformLiveSite("douyu", "斗鱼", ""),
    PlatformLiveSite("huya", "虎牙", ""),
    PlatformLiveSite("bilibili", "BILIBILI", ""),
    PlatformLiveSite("douyin", "抖音", ""),
    PlatformLiveSite("kuaishou", "快手", ""),
)

internal class DevicePlatformLiveDirectory(
    private val nowMs: () -> Long = { TimeUnit.NANOSECONDS.toMillis(System.nanoTime()) },
    private val fetch: suspend (String, Map<String, String>) -> DeviceLiveResponse = DeviceLiveHttp()::get,
) {
    private data class RoomKey(val category: String, val id: String)
    private data class DirectoryEntry(
        val page: Int, val timeMs: Long, val stream: ResolvedPlatformLiveStream?, val denied: Boolean,
    ) {
        fun publicStream(): ResolvedPlatformLiveStream? {
            if (denied) throw DeviceLiveDirectoryAccessException("快手当前房间未提供公开播放权限")
            return stream
        }
    }
    private val kuaishouEntries = object : LinkedHashMap<RoomKey, DirectoryEntry>(32, .75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<RoomKey, DirectoryEntry>?) = size > 256
    }

    suspend fun kuaishouPlayback(room: PlatformLiveRoom, forceRefresh: Boolean): ResolvedPlatformLiveStream? {
        if (room.site != "kuaishou" ||
            (room.categoryId != RECOMMENDED && !room.categoryId.matches(Regex("[0-9]{1,20}")))
        ) return null
        val key = RoomKey(room.categoryId, room.roomId)
        val old = synchronized(kuaishouEntries) {
            if (forceRefresh) kuaishouEntries.remove(key) else kuaishouEntries[key]
        }
        if (!forceRefresh && old != null && nowMs() - old.timeMs in 0 until 10 * 60_000L) {
            return old.publicStream()
        }
        // A refresh consumes entries from this response only; a cache hit cannot resurrect an old URL.
        return withTimeoutOrNull(11_500L) {
            val pages = old?.let { listOf(it.page) } ?: (1..3).toList()
            for (p in pages) {
                val (page, entries) = try {
                    kuaishouPage(room.categoryId, p)
                } catch (e: DeviceLiveDirectoryAccessException) {
                    throw e
                } catch (_: IOException) {
                    break
                }
                entries[key]?.let { return@withTimeoutOrNull it.publicStream() }
                if (p >= page.pageCount) break
            }
            null
        }
    }

    suspend fun categories(site: String): PlatformLiveCategoryTree = withContext(Dispatchers.Default) {
        val groups = when (site) {
            "douyu" -> douyuCategories()
            "huya" -> groupedCategories(
                listOf("1" to "网游", "2" to "单机", "3" to "手游", "8" to "娱乐"),
            ) { id ->
                json("https://live.cdn.huya.com/liveconfig/game/bussLive?bussType=$id").rows("data")
                    .mapNotNull {
                        val gid = it.obj("gid")?.str("value") ?: it.str("gid")
                        val rawId = gid.substringBefore(',').trim()
                        val gameId = if (rawId.matches(Regex("[0-9]{1,20}\\.0+"))) rawId.substringBefore('.') else rawId
                        child(gameId, it.str("gameFullName"))
                    }
            }
            "bilibili" -> json("https://api.live.bilibili.com/room/v1/Area/getList?need_entrance=1&parent_id=0")
                .rows("data").mapNotNull { p ->
                    group(p.str("id"), p.str("name"), p.rows("list").mapNotNull {
                        child("${p.str("id")}:${it.str("id")}", it.str("name"), it.str("pic"))
                    }, p.str("pic"))
                }
            "douyin" -> douyinCategories()
            "kuaishou" -> groupedCategories(listOf("1" to "热门", "2" to "网游", "4" to "手游", "6" to "娱乐")) { id ->
                json("https://live.kuaishou.com/live_api/category/data?type=$id&page=1&size=50", KUAISHOU)
                    .obj("data")?.rows("list").orEmpty().mapNotNull { child(it.str("id"), it.str("name"), it.str("poster")) }
            }
            else -> throw IOException("不支持的平台")
        }
        if (groups.isEmpty()) throw IOException("平台未返回可用分类，请稍后重试")
        val recommended = group(RECOMMENDED, "推荐", listOf(DirectoryChild(RECOMMENDED, "推荐直播", "")))
        val all = listOfNotNull(recommended) + groups.distinctBy { it.first.id }
        PlatformLiveCategoryTree(all.map { it.first }, all.flatMap { it.second }.distinctBy { it.id })
    }

    suspend fun rooms(site: String, category: String, page: Int): PlatformLiveRoomsPage = withContext(Dispatchers.Default) {
        val p = page.coerceIn(1, 10_000)
        val recommended = category == RECOMMENDED
        if (!recommended && !category.matches(Regex("[0-9]{1,20}(?:[,:][0-9]{1,20})?"))) {
            throw IOException("平台分类编号无效")
        }
        when (site) {
            "douyu" -> {
                val url = if (recommended) "https://www.douyu.com/japi/weblist/apinc/allpage/6/$p"
                    else "https://www.douyu.com/gapi/rkc/directory/mixList/2_$category/$p"
                val data = json(url, "https://www.douyu.com/directory").obj("data") ?: directoryUnavailable()
                pageOf(p, data.str("pgcnt").toIntOrNull() ?: p, data.rows("rl").mapNotNull {
                    if (!recommended && it.str("type") != "1") return@mapNotNull null
                    liveRoom(site, category, it.str("rid"), it.str("rn"), it.str("nn"), it.str("rs16"), it.str("ol"))
                })
            }
            "huya" -> {
                val game = if (recommended) "" else "&gameId=$category"
                val data = json("https://www.huya.com/cache.php?m=LiveList&do=getLiveListByPage&tagAll=0&page=$p$game", "https://www.huya.com/")
                    .obj("data") ?: directoryUnavailable()
                pageOf(p, data.str("totalPage").toIntOrNull() ?: p, data.rows("datas").mapNotNull {
                    liveRoom(site, category, it.str("profileRoom"), it.str("introduction", "roomName"), it.str("nick"),
                        it.str("screenshot"), it.str("totalCount"))
                })
            }
            "bilibili" -> {
                val parent = if (recommended) "2" else category.substringBefore(':')
                val area = if (recommended) "0" else category.substringAfter(':', "0")
                val payload = json("https://api.live.bilibili.com/room/v1/Area/getRoomList?platform=web&parent_area_id=$parent&area_id=$area&page=$p&page_size=30",
                    "https://live.bilibili.com/")
                if (payload["data"] !is JsonArray) directoryUnavailable()
                val rows = payload.rows("data")
                pageOf(p, if (rows.size >= 30) p + 1 else p, rows.mapNotNull {
                    liveRoom(site, category, it.str("roomid"), it.str("title"), it.str("uname"),
                        it.str("cover", "user_cover", "system_cover"), it.str("online"))
                })
            }
            "douyin" -> {
                if (p != 1) return@withContext pageOf(p, p, emptyList())
                val (id, type) = if (recommended) "720" to "1" else category.substringBefore(',') to category.substringAfter(',', "1")
                val bootstrap = bootstrap(text("${DOUYIN}categorynew/${type}_$id", DOUYIN))
                val data = bootstrap.staticObjects(""""roomsData"\s*:\s*""")
                    .firstOrNull { it["data"] is JsonArray } ?: directoryUnavailable()
                pageOf(p, p, data.rows("data").mapNotNull {
                    val room = it.obj("room") ?: return@mapNotNull null
                    val owner = room.obj("owner")
                    val rid = it.str("web_rid").ifBlank { owner?.str("web_rid").orEmpty() }
                    val image = ((room.obj("cover")?.get("url_list") as? JsonArray)?.firstOrNull() as? JsonPrimitive)?.contentOrNull.orEmpty()
                    liveRoom(site, category, rid, room.str("title"), owner?.str("nickname").orEmpty(), image,
                        room.obj("room_view_stats")?.str("display_value", "display_short").orEmpty())
                })
            }
            "kuaishou" -> kuaishouPage(category, p).first
            else -> throw IOException("不支持的平台")
        }
    }

    private suspend fun kuaishouPage(category: String, page: Int): Pair<PlatformLiveRoomsPage, Map<RoomKey, DirectoryEntry>> =
        withContext(Dispatchers.Default) {
            val id = if (category == RECOMMENDED) "1" else category
            if (!id.matches(Regex("[0-9]{1,20}"))) directoryUnavailable()
            val route = if (id.length < 7) "gameboard" else "non-gameboard"
            val root = json("${KUAISHOU}live_api/$route/list?filterType=0&pageSize=20&gameId=$id&page=$page", KUAISHOU)
            val data = root.obj("data") ?: directoryUnavailable()
            if (root["errorType"] is JsonObject || data["errorType"] is JsonObject) {
                throw DeviceLiveDirectoryAccessException("快手平台限制访问，未继续请求")
            }
            if (data["list"] !is JsonArray) directoryUnavailable()
            val rows = data.rows("list")
            val more = data.str("hasMore").let { if (it.isEmpty()) rows.size >= 20 else it in setOf("1", "true") }
            val entries = linkedMapOf<RoomKey, DirectoryEntry>()
            val timestamp = nowMs()
            val rooms = rows.mapNotNull { row ->
                val author = row.obj("author")
                val room = liveRoom("kuaishou", category, author?.str("id").orEmpty().ifBlank { row.str("authorId", "userId") },
                    row.str("caption", "title"), author?.str("name").orEmpty(), row.str("poster"), row.str("watchingCount"))
                    ?: return@mapNotNull null
                val entry = try {
                    DirectoryEntry(page, timestamp, kuaishouDirectoryStream(room, row), denied = false)
                } catch (_: DeviceLiveDirectoryAccessException) {
                    DirectoryEntry(page, timestamp, null, denied = true)
                }
                entries.putIfAbsent(RoomKey(category, room.roomId), entry)
                room
            }
            synchronized(kuaishouEntries) { kuaishouEntries.putAll(entries) }
            pageOf(page, if (more && rows.isNotEmpty()) page + 1 else page, rooms) to entries
        }

    private suspend fun douyuCategories(): List<DirectoryGroup> {
        val data = json("https://m.douyu.com/api/cate/list", "https://m.douyu.com/").obj("data") ?: directoryUnavailable()
        val children = data.rows("cate2Info").groupBy { it.str("cate1Id") }
        return data.rows("cate1Info").mapNotNull { parent ->
            val id = parent.str("cate1Id")
            group(id, parent.str("cate1Name"), children[id].orEmpty().mapNotNull {
                child(it.str("cate2Id"), it.str("cate2Name"), it.str("icon", "pic"))
            })
        }
    }

    private suspend fun douyinCategories(): List<DirectoryGroup> {
        val bootstrap = bootstrap(text(DOUYIN, DOUYIN))
        val entries = bootstrap.staticArrays(""""liveCategoryData"\s*:\s*""")
            .firstOrNull { it.isNotEmpty() }
            ?: bootstrap.staticArrays(""""[^"]{0,24}CategoryData"\s*:\s*""").firstOrNull { it.isNotEmpty() }
            ?: directoryUnavailable()
        return entries.mapNotNull { raw ->
            val row = raw as? JsonObject ?: return@mapNotNull null
            val p = row.obj("partition") ?: return@mapNotNull null
            val id = p.str("id_str", "id")
            val type = p.str("type").ifBlank { "1" }
            val name = p.str("title", "name")
            val key = "$id,$type"
            group(key, name, listOfNotNull(child(key, name)) + row.rows("sub_partition").mapNotNull childRow@{
                val c = it.obj("partition") ?: return@childRow null
                child("${c.str("id_str", "id")},${c.str("type").ifBlank { type }}", c.str("title", "name"))
            })
        }
    }

    private suspend fun groupedCategories(
        groups: List<Pair<String, String>>, load: suspend (String) -> List<DirectoryChild>,
    ): List<DirectoryGroup> = coroutineScope {
        groups.map { (id, name) -> async {
            try { group(id, name, load(id)) }
            catch (e: CancellationException) { throw e }
            catch (_: IOException) { null }
        } }.awaitAll().filterNotNull()
    }

    private suspend fun text(url: String, referer: String = url.substringBeforeLast('/') + "/"): String {
        val r = fetch(url, mapOf("User-Agent" to DEVICE_LIVE_AGENT, "Referer" to referer))
        if (r.code in setOf(401, 403, 412)) throw DeviceLiveDirectoryAccessException("平台限制访问，未继续请求")
        if (r.code == 429) throw DeviceLiveDirectoryAccessException("平台请求过于频繁，请稍后重试")
        if (r.code !in 200..299) throw IOException("平台目录请求失败（HTTP ${r.code}）")
        return r.body
    }

    private suspend fun json(url: String, referer: String = url.substringBeforeLast('/') + "/"): JsonObject {
        val body = text(url, referer)
        val root = try { Json.parseToJsonElement(body.trimStart('\uFEFF')) as? JsonObject }
        catch (_: IllegalArgumentException) { null } ?: directoryUnavailable()
        val code = root.str("code")
        if (code.isNotEmpty() && code != "0") {
            if (code.removePrefix("-") in setOf("101", "352", "401", "403", "412", "429")) {
                throw DeviceLiveDirectoryAccessException("平台限制访问，未继续请求")
            }
            directoryUnavailable()
        }
        return root
    }

    private fun bootstrap(body: String): String = body.paceChunks().joinToString("").ifBlank { body }
}

private typealias DirectoryGroup = Pair<PlatformLiveParentCategory, List<PlatformLiveCategory>>
private data class DirectoryChild(val id: String, val name: String, val cover: String)
private const val DOUYIN = "https://live.douyin.com/"
private const val KUAISHOU = "https://live.kuaishou.com/"
private const val RECOMMENDED = "recommended"

private fun child(id: String, name: String, cover: String = ""): DirectoryChild? =
    if (name.isNotBlank() && id.matches(Regex("[0-9]{1,20}(?:[,:][0-9]{1,20})?"))) DirectoryChild(id, name, cover) else null

private fun group(id: String, name: String, children: List<DirectoryChild>, cover: String = ""): DirectoryGroup? =
    if (id.isBlank() || name.isBlank() || children.isEmpty()) null else PlatformLiveParentCategory(id, name, cover) to
        children.map { PlatformLiveCategory(it.id, it.name, id, name, it.cover) }

private fun pageOf(page: Int, pages: Int, rooms: List<PlatformLiveRoom>) =
    PlatformLiveRoomsPage(page, if (rooms.isEmpty()) page else pages.coerceIn(page, 10_000), rooms.distinctBy { it.id })

private fun liveRoom(site: String, category: String, id: String, title: String, anchor: String, cover: String, online: String): PlatformLiveRoom? {
    val valid = if (site == "kuaishou") id.matches(Regex("[A-Za-z0-9_-]{1,80}")) else id.matches(Regex("[1-9][0-9]{0,19}"))
    if (!valid) return null
    val image = (if (cover.startsWith("//")) "https:$cover" else cover).toHttpUrlOrNull()?.toString().orEmpty()
    return PlatformLiveRoom("$site:$id", site, id, title.ifBlank { "直播间 $id" }, anchor, image,
        online.toIntOrNull()?.coerceAtLeast(0) ?: 0, category, "")
}

private fun JsonObject.obj(key: String): JsonObject? = this[key] as? JsonObject
private fun JsonObject.str(vararg keys: String): String = keys.firstNotNullOfOrNull {
    (this[it] as? JsonPrimitive)?.contentOrNull?.takeIf(String::isNotBlank)
}.orEmpty()
private fun JsonObject.rows(key: String): List<JsonObject> = (this[key] as? JsonArray).orEmpty().mapNotNull { it as? JsonObject }
private fun directoryUnavailable(): Nothing = throw IOException("平台未返回可用的公开目录")
internal class DeviceLiveDirectoryAccessException(message: String) : IOException(message)
