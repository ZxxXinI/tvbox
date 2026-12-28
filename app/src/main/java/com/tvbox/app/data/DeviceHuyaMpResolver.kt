package com.tvbox.app.data

import com.tvbox.app.domain.PlatformLiveRoom
import com.tvbox.app.domain.PlatformLiveStreamCandidate
import com.tvbox.app.domain.ResolvedPlatformLiveStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import java.io.IOException
import java.net.URLDecoder
import java.net.URLEncoder
import java.security.MessageDigest
import java.util.Base64
import kotlin.random.Random

/**
 * 端侧虎牙快速取流：直接请求 `mp.huya.com` 公开 JSON 接口并本地计算 `wsSecret` 防盗链签名，
 * 无需启动 WebView 加载完整网页，可一次性获取多条原画/蓝光 CDN 线路。
 */
internal class DeviceHuyaMpResolver(
    private val fetch: suspend (String, Map<String, String>) -> String = defaultHuyaFetch(),
) {
    private val json = Json { ignoreUnknownKeys = true }

    suspend fun resolve(room: PlatformLiveRoom): ResolvedPlatformLiveStream = withContext(Dispatchers.IO) {
        val roomId = room.roomId.trim()
        if (!roomId.matches(Regex("[0-9]{1,20}")) || roomId.all { it == '0' }) {
            throw IOException("虎牙房间号无效")
        }
        val body = fetch(
            "https://mp.huya.com/cache.php?m=Live&do=profileRoom&roomid=$roomId",
            mapOf("User-Agent" to HUYA_MOBILE_UA, "Referer" to "https://m.huya.com/"),
        )
        val root = runCatching { json.parseToJsonElement(body) as? JsonObject }.getOrNull()
        val data = root?.get("data") as? JsonObject ?: throw IOException("虎牙未返回有效房间信息")

        val liveStatus = data.hStr("liveStatus").uppercase()
        val liveData = data["liveData"] as? JsonObject
        val title = liveData?.hStr("introduction").orEmpty()
            .ifBlank { liveData?.hStr("roomName").orEmpty() }
            .ifBlank { room.title }
        if (liveStatus.isNotBlank() && liveStatus != "ON") {
            throw IOException("该房间当前未开播")
        }

        val streamRoot = data["stream"] as? JsonObject
        val rawLines = streamRoot?.get("baseSteamInfoList") as? JsonArray
            ?: throw IOException("虎牙未返回可用播放线路")
        val uid = liveData?.hLong("uid")?.takeIf { it > 0L } ?: Random.nextLong(12_340_000L, 12_349_999L)
        val quality = resolveHuyaMpQuality(liveData, json)
        val nowMs = System.currentTimeMillis()

        val candidates = mutableListOf<PlatformLiveStreamCandidate>()
        for (item in rawLines) {
            val line = item as? JsonObject ?: continue
            val streamName = line.hStr("sStreamName")
            if (!streamName.matches(Regex("[A-Za-z0-9_-]{1,128}"))) continue
            val cdn = line.hStr("sCdnType").ifBlank { "默认" }
            for ((baseKey, suffixKey, antiKey, defaultSuffix, protocol) in HUYA_STREAM_URLS) {
                val baseUrl = line.hStr(baseKey).trimEnd('/')
                val antiCode = line.hStr(antiKey)
                val suffix = line.hStr(suffixKey).ifBlank { defaultSuffix }
                if ((!baseUrl.startsWith("http://") && !baseUrl.startsWith("https://")) ||
                    !suffix.matches(Regex("[A-Za-z0-9]{1,8}")) || antiCode.isBlank()
                ) continue
                val signed = runCatching { buildHuyaMpAntiCode(streamName, antiCode, uid, nowMs) }.getOrNull() ?: continue
                val candidate = huyaDeviceLiveCandidate("$baseUrl/$streamName.$suffix?$signed", protocol) ?: continue
                candidates += candidate.copy(cdn = cdn)
            }
        }
        val unique = candidates.distinctBy { it.url }
        if (unique.isEmpty()) throw IOException("虎牙未返回可播放地址")

        val resolvedRoomId = liveData?.hStr("profileRoom").orEmpty().ifBlank { roomId }
        ResolvedPlatformLiveStream(
            channelId = room.id,
            title = title,
            anchor = liveData?.hStr("nick").orEmpty().ifBlank { room.anchor },
            quality = quality,
            headers = mapOf(
                "Referer" to "https://www.huya.com/$resolvedRoomId",
                "User-Agent" to DEVICE_LIVE_AGENT,
            ),
            candidates = unique,
        )
    }

    private companion object {
        const val HUYA_MOBILE_UA =
            "Mozilla/5.0 (iPhone; CPU iPhone OS 17_0 like Mac OS X) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/17.0 Mobile/15E148 Safari/604.1"
        val HUYA_STREAM_URLS = listOf(
            arrayOf("sFlvUrl", "sFlvUrlSuffix", "sFlvAntiCode", "flv", "flv"),
            arrayOf("sHlsUrl", "sHlsUrlSuffix", "sHlsAntiCode", "m3u8", "hls"),
        )
    }
}

internal fun buildHuyaMpAntiCode(
    streamName: String,
    antiCode: String,
    uid: Long,
    nowMs: Long = System.currentTimeMillis(),
): String {
    val values = parseQueryMap(antiCode)
    val fmEncoded = values["fm"] ?: throw IOException("虎牙 mp anti-code 缺少 fm")
    val fm = String(Base64.getDecoder().decode(fmEncoded), Charsets.UTF_8)
    val wsTime = ((nowMs / 1000L) + 21600L).toString(16)
    val seqId = (uid + nowMs).toString()
    val ctype = values["ctype"].orEmpty().ifBlank { "tars_mp" }
    val fs = values["fs"].orEmpty().ifBlank { "bgct" }
    val t = values["t"].orEmpty().ifBlank { "102" }
    val h1 = huyaMd5Hex("$seqId|$ctype|$t")
    val raw = fm
        .replace("\$0", uid.toString())
        .replace("\$1", streamName)
        .replace("\$2", h1)
        .replace("\$3", wsTime)
    val wsSecret = huyaMd5Hex(raw)
    val params = linkedMapOf(
        "wsSecret" to wsSecret,
        "wsTime" to wsTime,
        "seqid" to seqId,
        "ctype" to ctype,
        "ver" to "1",
        "fs" to fs,
        "t" to t,
        "u" to uid.toString(),
        "sdk_sid" to nowMs.toString(),
        "codec" to "264",
    )
    return params.entries.joinToString("&") { (k, v) ->
        "$k=${URLEncoder.encode(v, "UTF-8")}"
    }
}

private fun resolveHuyaMpQuality(liveData: JsonObject?, json: Json): String {
    if (liveData == null) return "原画"
    val rawRatesElement = liveData["bitRateInfo"]
    val ratesArray = when (rawRatesElement) {
        is JsonArray -> rawRatesElement
        is JsonPrimitive -> runCatching {
            json.parseToJsonElement(rawRatesElement.contentOrNull.orEmpty()) as? JsonArray
        }.getOrNull()
        else -> null
    }
    ratesArray?.forEach { item ->
        val name = (item as? JsonObject)?.hStr("sDisplayName").orEmpty()
        if (name.isNotBlank() && !name.contains("HDR", ignoreCase = true)) return name
    }
    val bitRate = liveData.hInt("bitRate")
    return if (bitRate >= 4000) "蓝光${bitRate / 1000}M" else "原画"
}

private fun parseQueryMap(query: String): Map<String, String> {
    val result = linkedMapOf<String, String>()
    for (part in query.split('&')) {
        val eq = part.indexOf('=')
        if (eq <= 0) continue
        val key = URLDecoder.decode(part.substring(0, eq), "UTF-8")
        val value = URLDecoder.decode(part.substring(eq + 1), "UTF-8")
        result[key] = value
    }
    return result
}

private fun defaultHuyaFetch(): suspend (String, Map<String, String>) -> String {
    val http = DeviceLiveHttp()
    return { url, headers ->
        val response = http.get(url, headers)
        if (response.code !in 200..299) throw IOException("虎牙房间接口请求失败：HTTP ${response.code}")
        response.body
    }
}

private fun huyaMd5Hex(input: String): String =
    MessageDigest.getInstance("MD5").digest(input.toByteArray(Charsets.UTF_8))
        .joinToString("") { "%02x".format(it) }

private fun JsonObject.hStr(key: String): String = (this[key] as? JsonPrimitive)?.contentOrNull.orEmpty().trim()
private fun JsonObject.hInt(key: String): Int = hStr(key).toIntOrNull() ?: 0
private fun JsonObject.hLong(key: String): Long = hStr(key).toLongOrNull() ?: 0L
