package com.tvbox.app.data

import com.tvbox.app.domain.PlatformLiveRoom
import com.tvbox.app.domain.PlatformLiveStreamCandidate
import com.tvbox.app.domain.ResolvedPlatformLiveStream
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

/** Local, read-only lookup of playback URLs already issued to public viewers by the platform. */
internal class DevicePlatformLiveResolver(
    private val publicPlayer: (suspend (String, String) -> PublicMedia?)? = null,
    private val fetch: suspend (String, Map<String, String>) -> DeviceLiveResponse = DeviceLiveHttp()::get,
) {
    suspend fun resolve(room: PlatformLiveRoom): ResolvedPlatformLiveStream = withContext(Dispatchers.Default) {
        val site = DeviceLiveSite.entries.firstOrNull { it.id == room.site }
            ?: throw IOException("本机取流：不支持的平台")
        try {
            val id = room.roomId.trim()
            if (!site.validRoomId(id)) throw IOException("房间号无效")
            val referer = "${site.publicRoomBase}$id"
            val headers = mapOf("Referer" to referer, "User-Agent" to DEVICE_LIVE_AGENT)
            val body = request(site.metadataUrl(id), headers)
            val ticket = if (site == DeviceLiveSite.Bilibili) {
                val info = parseBilibiliRoom(body, id)
                val playInfo = request(
                    "https://api.live.bilibili.com/xlive/web-room/v2/index/getRoomPlayInfo" +
                        "?room_id=${info.canonicalId}&protocol=0,1&format=0,1,2&codec=0&platform=web&qn=150",
                    headers,
                )
                parseBilibiliStream(playInfo, info)
            } else when (site) {
                DeviceLiveSite.Huya -> parseHuya(body, id)
                DeviceLiveSite.Douyin -> parseDouyin(body, id)
                DeviceLiveSite.Douyu -> parseDouyu(body, id)
                DeviceLiveSite.Kuaishou -> parseKuaishou(body, id)
                DeviceLiveSite.Bilibili -> error("Handled above")
            }
            val staticLines = ticket.lines.mapNotNull(site::candidate).distinctBy { it.url }.take(16)
            // Huya's HTML preview can end after one short burst. Use the public mobile player's
            // active stream, never a mixture of its headers and the desktop preview URLs.
            val origin = roomPlayerOrigin(site.id)
            val media = if (origin != null && (site == DeviceLiveSite.Huya || staticLines.isEmpty())) {
                publicPlayer?.invoke(site.id, id)?.takeIf { validRoomMedia(site.id, id, it.url) }
            } else null
            val (playHeaders, candidates) = if (media != null && origin != null) {
                val url = checkNotNull(media.url.toHttpUrlOrNull())
                val format = if (url.encodedPath.endsWith(".flv", true)) "flv" else "hls"
                mapOf("User-Agent" to media.agent, "Origin" to origin, "Referer" to "$origin/") to
                    listOf(PlatformLiveStreamCandidate(url.host, format, url.toString()))
            } else headers to staticLines
            if (candidates.isEmpty()) unavailable()
            ResolvedPlatformLiveStream(
                room.id, ticket.title.ifBlank { room.title }, ticket.anchor.ifBlank { room.anchor },
                ticket.quality.ifBlank { "自动" }, playHeaders, candidates,
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: IOException) {
            throw IOException("本机取流 · ${site.label}：${e.message.orEmpty()}")
        } catch (_: Exception) {
            throw IOException("本机取流 · ${site.label}：平台响应格式异常")
        }
    }

    private suspend fun request(url: String, headers: Map<String, String>): String {
        val response = fetch(url, headers)
        when (response.code) {
            401, 403, 412 -> restricted()
            429 -> throw IOException("平台请求过于频繁，请稍后重试")
        }
        if (response.code !in 200..299) throw IOException("平台没有返回房间数据（HTTP ${response.code}）")
        return response.body
    }
}

private enum class DeviceLiveSite(
    val id: String, val label: String, val publicRoomBase: String, vararg val cdnDomains: String,
) {
    Huya("huya", "虎牙", "https://www.huya.com/", "huya.com", "huyacdn.com", "msstatic.com"),
    Douyin("douyin", "抖音", "https://live.douyin.com/", "douyincdn.com", "douyinliving.com", "douyin.com", "douyinvod.com"),
    Douyu("douyu", "斗鱼", "https://www.douyu.com/", "douyu.com", "douyucdn.cn", "douyucdn.com"),
    Bilibili("bilibili", "哔哩哔哩", "https://live.bilibili.com/", "bilibili.com", "bilivideo.com", "bilivideo.cn", "biliapi.net"),
    Kuaishou("kuaishou", "快手", "https://live.kuaishou.com/u/", "kuaishou.com", "kwaicdn.com", "yximgs.com", "kwimgs.com");

    fun validRoomId(value: String): Boolean = if (this == Kuaishou) {
        value.matches(Regex("[A-Za-z0-9_-]{1,80}"))
    } else value.matches(Regex("[0-9]{1,20}")) && value.any { it != '0' }

    fun metadataUrl(id: String): String = when (this) {
        Bilibili -> "https://api.live.bilibili.com/room/v1/Room/get_info?room_id=$id"
        Douyu -> "https://www.douyu.com/betard/$id"
        else -> "$publicRoomBase$id"
    }

    fun candidate(source: DeviceLiveLine): PlatformLiveStreamCandidate? {
        val address = source.url.takeIf { it.length in 1..8192 }?.toHttpUrlOrNull() ?: return null
        if (address.encodedUsername.isNotEmpty() || address.encodedPassword.isNotEmpty() ||
            address.port != address.defaultPort() || address.fragment != null ||
            !cdnDomains.any { address.host == it || address.host.endsWith(".$it") }
        ) return null
        val protocol = when {
            address.encodedPath.endsWith(".m3u8", true) || address.encodedPath.endsWith(".m3u", true) -> "hls"
            address.encodedPath.endsWith(".flv", true) -> "flv"
            else -> source.protocol ?: return null
        }
        return PlatformLiveStreamCandidate(source.label.ifBlank { address.host }, protocol, address.toString())
    }
}

private data class DeviceLiveLine(val url: String, val protocol: String? = null, val label: String = "")
internal fun bilibiliDeviceLiveCandidate(url: String, protocol: String): PlatformLiveStreamCandidate? =
    DeviceLiveSite.Bilibili.candidate(DeviceLiveLine(url, protocol))
internal fun huyaDeviceLiveCandidate(url: String, protocol: String): PlatformLiveStreamCandidate? =
    DeviceLiveSite.Huya.candidate(DeviceLiveLine(url, protocol))

private data class DeviceLiveTicket(
    val lines: List<DeviceLiveLine>, val title: String = "", val anchor: String = "", val quality: String = "",
)

private fun parseHuya(body: String, id: String): DeviceLiveTicket {
    val room = body.staticObjects("""\bvar\s+TT_ROOM_DATA\s*=\s*""").firstOrNull() ?: unavailable()
    checkAccess(room)
    if (room.text("profileRoom") != id) unavailable()
    if (!room.enabled("isOn") || room.enabled("isReplay")) offline()
    val configStart = Regex("""\bvar\s+hyPlayerConfig\s*=""").find(body)?.range?.last ?: unavailable()
    val config = body.substring(configStart + 1).staticObjects("""(?:^|[,{])\s*"?stream"?\s*:\s*""").firstOrNull() ?: unavailable()
    val entry = config.items("data").firstOrNull() ?: unavailable()
    val info = entry.obj("gameLiveInfo") ?: unavailable()
    checkAccess(config, entry, info)
    if (info.text("profileRoom") != id) unavailable()
    val available = entry.items("gameStreamInfoList")
    val lines = listOf(Triple("Flv", "flv", "flv"), Triple("Hls", "m3u8", "hls")).flatMap { (kind, suffix, protocol) ->
        available.mapNotNull { line ->
            checkAccess(line)
            val name = line.text("sStreamName")
            if (!name.matches(Regex("[A-Za-z0-9_-]{1,128}"))) return@mapNotNull null
            val base = line.text("s${kind}Url").toHttpUrlOrNull() ?: return@mapNotNull null
            val query = line.text("s${kind}AntiCode").replace("&amp;", "&").trimStart('?')
            // Use the exact authorization issued by the platform, not a locally generated signature.
            if (base.encodedQuery != null || base.fragment != null || query.isBlank() || line.text("s${kind}UrlSuffix") != suffix) {
                return@mapNotNull null
            }
            val url = base.newBuilder().addPathSegment("$name.$suffix").encodedQuery(query).build()
            if (url.queryParameter("wsSecret").isNullOrBlank() || url.queryParameter("wsTime").isNullOrBlank()) return@mapNotNull null
            DeviceLiveLine(url.toString(), protocol, line.text("sCdnType"))
        }
    }
    return DeviceLiveTicket(lines, info.text("introduction"))
}

private fun parseDouyin(body: String, id: String): DeviceLiveTicket {
    val chunks = body.paceChunks().toList()
    val stores = sequence {
        yieldAll(body.staticObjects("""["']roomStore["']\s*:\s*"""))
        chunks.forEach { yieldAll(it.staticObjects(""""roomStore"\s*:\s*""")) }
        if (chunks.size > 1) yieldAll(chunks.joinToString("").staticObjects(""""roomStore"\s*:\s*"""))
    }
    val info = stores.mapNotNull { store ->
        val info = store.obj("roomInfo") ?: return@mapNotNull null
        val room = info.obj("room")
        val ids = listOf(info.text("web_rid"), room?.obj("owner")?.text("web_rid").orEmpty())
            .filter { it.isNotBlank() && it != "0" }
        if (ids.isEmpty() || ids.any { it != id }) return@mapNotNull null
        checkAccess(store, info, room)
        info.takeIf { room != null || info["web_stream_url"] == JsonNull }
    }.firstOrNull()
        ?: unavailable()
    val room = info.obj("room") ?: offline()
    checkAccess(room)
    if (room.text("status") != "2") offline()
    val roots = listOfNotNull(room.obj("stream_url"), info.obj("web_stream_url"), info.obj("stream_url"))
    val lines = mutableListOf<DeviceLiveLine>()
    for (stream in roots) {
        val core = stream.obj("live_core_sdk_data")
        val pull = core?.obj("pull_data")
        checkAccess(stream, core, pull)
        val data = when (val field = pull?.get("stream_data")) {
            is JsonObject -> field
            is JsonPrimitive -> {
                val raw = field.contentOrNull.orEmpty()
                val text = if (raw.startsWith('$')) chunks.paceText(raw) else raw
                text?.let(::jsonObjOrNull)
            }
            else -> null
        }
        checkAccess(data)
        data?.obj("data")?.values.orEmpty().mapNotNull { it as? JsonObject }.forEach { variant ->
            val main = variant.obj("main")
            checkAccess(variant, main)
            lines += DeviceLiveLine(main?.text("flv").orEmpty(), "flv")
            lines += DeviceLiveLine(main?.text("hls").orEmpty(), "hls")
        }
        lines += mapLines(stream["flv_pull_url"], "flv")
        lines += mapLines(stream["hls_pull_url_map"], "hls")
    }
    lines += mapLines(room["flv_pull_url"], "flv")
    lines += mapLines(room["hls_pull_url_map"], "hls")
    return DeviceLiveTicket(lines, room.text("title"), room.obj("owner")?.text("nickname").orEmpty())
}

private fun parseDouyu(body: String, id: String): DeviceLiveTicket {
    val root = jsonObj(body)
    val room = root.obj("room") ?: unavailable()
    val args = root.obj("room_args")
    checkAccess(root, room, args, room.obj("room_biz_all"))
    if (room.text("room_id") != id) unavailable()
    if (!room.enabled("show_status") || room.enabled("videoLoop")) offline()
    val lines = listOfNotNull(room, args).plus(room.items("multirates")).take(34).flatMap { row ->
        if (isRestricted(row) || row.text("room_id").let { it.isNotEmpty() && it != id }) return@flatMap emptyList()
        val base = row.text("rtmp_url").toHttpUrlOrNull()
        val path = row.text("rtmp_live")
        val split = if (base != null && base.encodedQuery == null && base.fragment == null &&
            path.matches(Regex("""[A-Za-z0-9_.-]+\.flv(?:\?[^ #]+)?"""))
        ) "${base.toString().trimEnd('/')}/$path" else ""
        listOf(
            DeviceLiveLine(row.text("live_url").replace("&amp;", "&"), "flv"),
            DeviceLiveLine(split.replace("&amp;", "&"), "flv"),
            DeviceLiveLine(row.text("hls_url").replace("&amp;", "&"), "hls"),
            DeviceLiveLine(row.text("m3u8_url").replace("&amp;", "&"), "hls"),
        )
    }
    return DeviceLiveTicket(lines, room.text("room_name"), room.text("owner_name"))
}

private data class BilibiliRoom(val canonicalId: String, val title: String)

private fun parseBilibiliRoom(body: String, requested: String): BilibiliRoom {
    val data = jsonObj(body).apiData()
    checkAccess(data)
    if (!data.enabled("live_status")) offline()
    val id = data.text("room_id").takeIf(DeviceLiveSite.Bilibili::validRoomId) ?: unavailable()
    if (id != requested && data.text("short_id") != requested) unavailable()
    return BilibiliRoom(id, data.text("title"))
}

private fun parseBilibiliStream(body: String, room: BilibiliRoom): DeviceLiveTicket {
    val data = jsonObj(body).apiData()
    checkAccess(data)
    if (data.text("live_status").let { it.isNotEmpty() && it != "1" }) offline()
    if (data.text("room_id").let { it.isNotEmpty() && it != room.canonicalId }) unavailable()
    val info = data.obj("playurl_info")
    val play = info?.obj("playurl") ?: unavailable()
    checkAccess(info, play)
    val qualities = play.items("g_qn_desc").associate { it.text("qn") to it.text("desc") }
    val lines = mutableListOf<DeviceLiveLine>()
    var actualQuality = ""
    for (stream in play.items("stream")) {
        val protocol = when (stream.text("protocol_name")) {
            "http_stream" -> "flv"
            "http_hls" -> "hls"
            else -> continue
        }
        for (format in stream.items("format")) {
            if (format.text("format_name") !in setOf("flv", "ts", "fmp4")) continue
            for (codec in format.items("codec")) {
                if (isRestricted(stream) || isRestricted(format) || isRestricted(codec) || codec.text("codec_name") != "avc") continue
                val path = codec.text("base_url").takeIf { it.startsWith('/') && !it.startsWith("//") && !it.contains('#') } ?: continue
                for (line in codec.items("url_info")) {
                    if (isRestricted(line)) continue
                    val host = line.text("host").toHttpUrlOrNull() ?: continue
                    if (host.encodedPath != "/" || host.encodedQuery != null || host.fragment != null) continue
                    val extra = line.text("extra")
                    if (extra.contains('#') || extra.any(Char::isISOControl)) continue
                    val suffix = when {
                        extra.isEmpty() -> ""
                        extra.startsWith('?') && '?' !in path -> extra
                        extra.startsWith('&') && '?' in path -> extra
                        (path.endsWith('?') || path.endsWith('&')) && extra.substringBefore('=')
                            .matches(Regex("[A-Za-z0-9_%-]{1,64}")) && '=' in extra -> extra
                        else -> continue
                    }
                    lines += DeviceLiveLine("${host.toString().trimEnd('/')}$path$suffix", protocol)
                    val quality = qualities[codec.text("current_qn")].orEmpty()
                    if (lines.size == 1) actualQuality = quality
                    else if (actualQuality != quality) actualQuality = ""
                }
            }
        }
    }
    return DeviceLiveTicket(lines, room.title, quality = actualQuality)
}

private fun parseKuaishou(body: String, id: String): DeviceLiveTicket {
    val state = body.staticObjects("""window\.__INITIAL_STATE__\s*=\s*""", allowUndefined = true).firstOrNull() ?: unavailable()
    val liveRoom = state.obj("liveroom") ?: unavailable()
    checkAccess(state, liveRoom)
    val entries = liveRoom["playList"] as? JsonArray ?: offline()
    val active = liveRoom.text("activeIndex").ifBlank { "0" }.toIntOrNull() ?: unavailable()
    val selected = entries.getOrNull(active) as? JsonObject ?: offline()
    val author = selected.obj("author")
    val config = selected.obj("config")
    val stream = selected.obj("liveStream")
    checkAccess(selected, stream, author, config, selected.obj("status"))
    if (stream?.enabled("privateLive") == true || config?.enabled("needLoginToWatchHD") == true) restricted()
    if (selected["errorType"] is JsonObject) unavailable()
    val authorId = author?.text("id").orEmpty()
    if (authorId.isNotEmpty() && authorId != id) unavailable()
    if (selected.text("isLiving").lowercase() in setOf("false", "0")) offline()
    if (stream == null) unavailable()
    if (stream.text("living").lowercase() in setOf("false", "0") ||
        (!selected.enabled("isLiving") && !stream.enabled("living") && stream.text("id").isBlank())
    ) offline()
    val playUrls = stream["playUrls"] ?: selected["playUrls"]
    checkAccess(playUrls as? JsonObject)
    // liveStream.url is a share page. Only use the issued HLS and playback variants.
    val lines = buildList {
        val hls = stream.text("hlsPlayUrl")
        val variants = collectKuaishou(playUrls, 0)
        addAll(variants)
        if (hls.isNotBlank()) add(DeviceLiveLine(hls, "hls"))
    }
    return DeviceLiveTicket(lines, stream.text("caption").ifBlank { selected.text("title") }, author?.text("name").orEmpty())
}

private fun collectKuaishou(value: JsonElement?, depth: Int, protocol: String? = null): List<DeviceLiveLine> {
    if (depth > 6) return emptyList()
    return when (value) {
        is JsonPrimitive -> listOfNotNull(value.contentOrNull?.let { DeviceLiveLine(it, protocol) })
        is JsonArray -> value.take(24).flatMap { collectKuaishou(it, depth + 1, protocol) }
        is JsonObject -> if (isRestricted(value) || value.enabled("hidden")) emptyList() else buildList {
            val url = value.text("url")
            if (url.isNotBlank()) add(DeviceLiveLine(url, protocol, value.text("name")))
            // Media3's FLV extractor does not support the platform's legacy HEVC tag (12).
            val manifest = value.obj("h264")
            val set = manifest?.obj("adaptationSet")
            if (set != null && !isRestricted(manifest) && !isRestricted(set)) {
                val variants = set.items("representation").take(24).sortedByDescending { it.enabled("defaultSelect") }
                for (variant in variants) addAll(collectKuaishou(variant, depth + 3))
            }
            for (key in listOf("playUrls", "urls", "playUrl", "flv", "hls", "backupUrls")) {
                val hint = if (key == "flv" || key == "hls") key else protocol
                addAll(collectKuaishou(value[key], depth + 1, hint))
            }
        }
        else -> emptyList()
    }
}

/** Reuse only playback URLs explicitly issued to anonymous viewers in the public directory. */
internal fun kuaishouDirectoryStream(room: PlatformLiveRoom, entry: JsonObject): ResolvedPlatformLiveStream? {
    val stream = entry.obj("liveStream")
    // Directory items may have living=false even while they advertise public playback variants.
    if (entry.text("isLiving").lowercase() in setOf("0", "false") ||
        stream?.text("living")?.lowercase() in setOf("0", "false")
    ) return null
    if (entry["errorType"] is JsonObject || listOfNotNull(
            entry, entry.obj("author"), entry.obj("config"), entry.obj("status"), stream,
        ).any(::isKuaishouRestricted)
    ) throw DeviceLiveDirectoryAccessException("快手当前房间未提供公开播放权限")
    val play = entry["playUrls"] ?: stream?.get("playUrls")
    val manifests = when (play) {
        is JsonArray -> play.take(16).mapNotNull { it as? JsonObject }
        is JsonObject -> listOf(play)
        else -> emptyList()
    }
    val site = DeviceLiveSite.Kuaishou
    val variants = manifests.flatMap { manifest ->
        if (isKuaishouRestricted(manifest)) return@flatMap emptyList()
        val avc = manifest.obj("h264") ?: manifest
        val format = avc.text("codec").ifBlank { avc.text("videoCodec") }.lowercase()
        if (isKuaishouRestricted(avc) || format in setOf("hevc", "h265", "h.265")) return@flatMap emptyList()
        val set = avc.obj("adaptationSet") ?: return@flatMap emptyList()
        if (isKuaishouRestricted(set)) return@flatMap emptyList()
        set.items("representation").take(24).mapNotNull { variant ->
            if (isKuaishouRestricted(variant) || variant.enabled("hidden")) return@mapNotNull null
            val label = variant.text("name").ifBlank { variant.text("shortName") }
            val candidate = site.candidate(DeviceLiveLine(variant.text("url"), label = label)) ?: return@mapNotNull null
            Triple(variant.text("bitrate").toIntOrNull() ?: 0, label, candidate)
        }
    }.sortedByDescending { it.first }
    val hls = site.candidate(DeviceLiveLine(entry.text("hlsPlayUrl").ifBlank { stream?.text("hlsPlayUrl").orEmpty() }, "hls"))
    val candidates = (variants.map { it.third } + listOfNotNull(hls)).distinctBy { it.url }.take(16)
    if (candidates.isEmpty()) return null
    return ResolvedPlatformLiveStream(
        room.id, room.title, room.anchor, variants.firstOrNull()?.second.orEmpty().ifBlank { "自动" },
        mapOf("Referer" to site.publicRoomBase.substringBefore("/u/") + "/", "User-Agent" to DEVICE_LIVE_AGENT),
        candidates,
    )
}

private fun isKuaishouRestricted(value: JsonObject): Boolean =
    isRestricted(value) || value.enabled("privateLive") || value.enabled("needLoginToWatchHD")

private fun mapLines(element: JsonElement?, protocol: String): List<DeviceLiveLine> {
    val values = when (element) {
        is JsonObject -> element.values.take(24)
        is JsonArray -> element.take(24)
        is JsonPrimitive -> listOf(element)
        else -> emptyList()
    }
    return values.mapNotNull { (it as? JsonPrimitive)?.contentOrNull?.let { url -> DeviceLiveLine(url, protocol) } }
}

private fun checkAccess(vararg values: JsonObject?) {
    if (values.any { it != null && isRestricted(it) }) restricted()
}

private fun isRestricted(value: JsonObject): Boolean =
    listOf(
        "isPayRoom", "isSecret", "isRedirectHuya", "is_paid", "pay_status", "is_secret", "privateRoom",
        "password_required", "pwd", "is_password", "is_locked", "is_hidden", "encrypted", "is_encrypted",
        "login_required", "need_login", "needLogin", "need_sign", "mosaic_status", "drm", "is_drm",
        "drm_type", "verify_center_decision_conf", "verification_required", "isLocked", "isPrivate",
    ).any { flag ->
        val elem = value[flag]
        elem != null && elem != JsonNull && (elem as? JsonPrimitive)?.contentOrNull?.lowercase() !in setOf("", "0", "false")
    }

private fun JsonObject.apiData(): JsonObject {
    val code = text("code")
    if (code !in setOf("", "0")) {
        if (code.removePrefix("-") in setOf("101", "352", "401", "403", "412")) restricted()
        if (code.removePrefix("-") == "429") throw IOException("平台请求过于频繁，请稍后重试")
        unavailable()
    }
    return obj("data") ?: unavailable()
}

private fun JsonObject.obj(key: String): JsonObject? = this[key] as? JsonObject
private fun JsonObject.text(key: String): String = (this[key] as? JsonPrimitive)?.contentOrNull.orEmpty()
private fun JsonObject.enabled(key: String): Boolean = text(key).lowercase() in setOf("1", "true")
private fun JsonObject.items(key: String): List<JsonObject> = (this[key] as? JsonArray).orEmpty().mapNotNull { it as? JsonObject }
private fun okhttp3.HttpUrl.defaultPort() = if (scheme == "https") 443 else 80
private fun jsonObj(raw: String): JsonObject = jsonObjOrNull(raw) ?: unavailable()
private fun jsonObjOrNull(raw: String): JsonObject? = try { Json.parseToJsonElement(raw) as? JsonObject } catch (_: IllegalArgumentException) { null }
private fun unavailable(): Nothing = throw IOException("平台未提供可用的公开播放地址")
private fun restricted(): Nothing = throw IOException("平台要求登录、验证或额外权限，未尝试绕过")
private fun offline(): Nothing = throw IOException("该房间当前未开播")

internal const val DEVICE_LIVE_AGENT = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Safari/537.36"
