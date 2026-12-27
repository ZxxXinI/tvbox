package com.tvbox.app.data

import com.tvbox.app.domain.PlatformLiveRoom
import com.tvbox.app.domain.PlatformLiveStreamCandidate
import com.tvbox.app.domain.ResolvedPlatformLiveStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.net.URLEncoder
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

/**
 * 端侧快手直播解析：快手房间页 `/u/{id}` 对匿名访问容易触发风控（errorType 请求过快），
 * 而公开分类房间接口 `live_api/gameboard/list` 与 `non-gameboard/list` 直接返回带签名的多档 `playUrls`，
 * 拉取列表时缓存即可免登录秒开播放。
 */
internal class DeviceKuaishouListResolver(
    private val fetch: suspend (String, Map<String, String>) -> String = defaultKuaishouFetch(),
) {
    private val json = Json { ignoreUnknownKeys = true }
    private val cache = ConcurrentHashMap<String, CachedKuaishouStream>()

    suspend fun getRooms(categoryId: String, page: Int): PlatformLiveRoomsPage = withContext(Dispatchers.IO) {
        val normalizedPage = page.coerceAtLeast(1)
        val cleanCat = categoryId.trim()
        val queryGameId = if (cleanCat == "recommended") "1" else cleanCat
        val api = if (queryGameId.length < 7) {
            "https://live.kuaishou.com/live_api/gameboard/list"
        } else {
            "https://live.kuaishou.com/live_api/non-gameboard/list"
        }
        val url = "$api?filterType=0&pageSize=20&gameId=${URLEncoder.encode(queryGameId, "UTF-8")}&page=$normalizedPage"
        val body = fetch(url, mapOf("User-Agent" to DEVICE_LIVE_AGENT, "Referer" to "https://live.kuaishou.com/"))
        val root = runCatching { json.parseToJsonElement(body) as? JsonObject }.getOrNull()
            ?: throw IOException("快手房间列表格式异常")
        val data = root["data"] as? JsonObject
        val list = data?.get("list") as? JsonArray ?: JsonArray(emptyList())
        val nowMs = System.currentTimeMillis()
        val rooms = mutableListOf<PlatformLiveRoom>()

        for (element in list) {
            val item = element as? JsonObject ?: continue
            val author = item["author"] as? JsonObject
            val roomId = author?.kStr("id").orEmpty()
                .ifBlank { item.kStr("authorId") }
                .ifBlank { item.kStr("userId") }
            if (roomId.isBlank()) continue
            val title = item.kStr("caption").ifBlank { item.kStr("title") }.ifBlank { "快手直播 $roomId" }
            val anchor = author?.kStr("name").orEmpty()
            var cover = item.kStr("poster")
            if (cover.isNotBlank() && !cover.contains(".jpg", true) && !cover.contains(".png", true) && !cover.contains(".webp", true)) {
                cover += ".jpg"
            }
            val online = parseWatchingCount(item.kStr("watchingCount"))

            val (quality, candidates) = extractKuaishouPlayUrls(item["playUrls"])
            if (candidates.isNotEmpty()) {
                cache[roomId] = CachedKuaishouStream(
                    title = title,
                    anchor = anchor,
                    quality = quality,
                    candidates = candidates,
                    cachedAtMs = nowMs,
                )
            }
            rooms += PlatformLiveRoom(
                id = "kuaishou:$roomId",
                site = "kuaishou",
                roomId = roomId,
                title = title,
                anchor = anchor,
                cover = cover,
                online = online,
                categoryId = cleanCat,
                categoryName = "",
            )
        }
        val hasMore = data?.kStr("hasMore").equals("true", ignoreCase = true) || list.size >= 20
        PlatformLiveRoomsPage(
            page = normalizedPage,
            pageCount = if (hasMore && rooms.isNotEmpty()) normalizedPage + 1 else normalizedPage,
            rooms = rooms.distinctBy { it.id },
        )
    }

    suspend fun resolve(room: PlatformLiveRoom, forceRefresh: Boolean = false): ResolvedPlatformLiveStream? =
        withContext(Dispatchers.IO) {
            val roomId = room.roomId.trim()
            if (roomId.isBlank()) return@withContext null
            val nowMs = System.currentTimeMillis()
            var cached = if (forceRefresh) null else cache[roomId]?.takeIf { nowMs - it.cachedAtMs < CACHE_TTL_MS }
            if (cached == null && room.categoryId.isNotBlank()) {
                for (p in 1..3) {
                    runCatching { getRooms(room.categoryId, p) }
                    cached = cache[roomId]?.takeIf { System.currentTimeMillis() - it.cachedAtMs < CACHE_TTL_MS }
                    if (cached != null) break
                }
            }
            val hit = cached ?: return@withContext null
            ResolvedPlatformLiveStream(
                channelId = room.id,
                title = hit.title.ifBlank { room.title },
                anchor = hit.anchor.ifBlank { room.anchor },
                quality = hit.quality.ifBlank { "原画" },
                headers = mapOf(
                    "Referer" to "https://live.kuaishou.com/",
                    "User-Agent" to DEVICE_LIVE_AGENT,
                ),
                candidates = hit.candidates,
            )
        }

    private companion object {
        const val CACHE_TTL_MS = 10 * 60_000L
    }
}

private data class CachedKuaishouStream(
    val title: String,
    val anchor: String,
    val quality: String,
    val candidates: List<PlatformLiveStreamCandidate>,
    val cachedAtMs: Long,
)

internal fun extractKuaishouPlayUrls(element: JsonElement?): Pair<String, List<PlatformLiveStreamCandidate>> {
    val reps = mutableListOf<Triple<Int, String, PlatformLiveStreamCandidate>>()
    val arrays = when (element) {
        is JsonArray -> element
        is JsonObject -> {
            val h264 = element["h264"] as? JsonObject
            if (h264 != null) JsonArray(listOf(h264)) else JsonArray(listOf(element))
        }
        else -> return "" to emptyList()
    }
    for (entry in arrays) {
        val obj = entry as? JsonObject ?: continue
        val set = obj["adaptationSet"] as? JsonObject ?: continue
        val list = set["representation"] as? JsonArray ?: continue
        for (repElem in list) {
            val rep = repElem as? JsonObject ?: continue
            if (rep.kStr("hidden").equals("true", ignoreCase = true)) continue
            val url = rep.kStr("url")
            val parsed = url.toHttpUrlOrNull() ?: continue
            val proto = if (parsed.encodedPath.endsWith(".m3u8", true)) "hls" else "flv"
            val bitrate = rep.kStr("bitrate").toIntOrNull() ?: 0
            val name = rep.kStr("name").ifBlank { rep.kStr("shortName") }.ifBlank { "高清" }
            reps += Triple(bitrate, name, PlatformLiveStreamCandidate(parsed.host, proto, url))
        }
    }
    if (reps.isEmpty()) return "" to emptyList()
    val sorted = reps.sortedByDescending { it.first }
    val bestQuality = sorted.first().second
    val candidates = sorted.map { it.third }.distinctBy { it.url }
    return bestQuality to candidates
}

private fun parseWatchingCount(raw: String): Int {
    val trimmed = raw.trim()
    if (trimmed.isEmpty()) return 0
    if (trimmed.endsWith("万")) {
        val num = trimmed.removeSuffix("万").toDoubleOrNull() ?: return 0
        return (num * 10_000).toInt()
    }
    return trimmed.replace(",", "").toIntOrNull() ?: 0
}

private fun defaultKuaishouFetch(): suspend (String, Map<String, String>) -> String {
    val client = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .build()
    return { url, headers ->
        val builder = Request.Builder().url(url).get()
        headers.forEach { (k, v) -> builder.header(k, v) }
        client.newCall(builder.build()).execute().use { response ->
            if (!response.isSuccessful) throw IOException("快手房间列表请求失败：HTTP ${response.code}")
            response.body.string()
        }
    }
}

private fun JsonObject.kStr(key: String): String = (this[key] as? JsonPrimitive)?.contentOrNull.orEmpty().trim()
