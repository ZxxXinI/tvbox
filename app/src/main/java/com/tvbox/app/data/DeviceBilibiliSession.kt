package com.tvbox.app.data

import android.content.Context
import com.tvbox.app.domain.PlatformLiveRoom
import com.tvbox.app.domain.PlatformLiveStreamCandidate
import com.tvbox.app.domain.ResolvedPlatformLiveStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Call
import okhttp3.Callback
import okhttp3.Response
import okhttp3.Request
import java.io.IOException
import java.net.URLDecoder
import java.net.URLEncoder
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.coroutines.coroutineContext

@Serializable
data class BilibiliLoginStatus(
    val loggedIn: Boolean = false,
    val name: String = "",
    val expired: Boolean = false,
    val verified: Boolean = true,
    val expiresAt: String = "",
)

@Serializable
data class BilibiliLoginQrcode(val url: String = "", val qrcodeKey: String = "")

/** state：waiting / scanned / expired / success / error */
@Serializable
data class BilibiliLoginPoll(val state: String = "", val message: String = "")

internal data class BilibiliDanmakuBootstrap(
    val roomId: String,
    val uid: Long,
    val buvid: String,
    val token: String,
    val urls: List<String>,
)

interface BilibiliCookieStore {
    fun getCookie(): String
    fun saveCookie(cookie: String)
    fun clear()
}

class SharedBilibiliCookieStore(context: Context) : BilibiliCookieStore {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    override fun getCookie(): String = prefs.getString(KEY_COOKIE, "").orEmpty().trim()

    override fun saveCookie(cookie: String) {
        prefs.edit().putString(KEY_COOKIE, cookie.trim()).apply()
    }

    override fun clear() {
        prefs.edit().remove(KEY_COOKIE).apply()
    }

    private companion object {
        const val PREFS_NAME = "bilibili_live_auth"
        const val KEY_COOKIE = "cookie"
    }
}

class InMemoryBilibiliCookieStore(private var cookie: String = "") : BilibiliCookieStore {
    override fun getCookie(): String = cookie.trim()
    override fun saveCookie(cookie: String) { this.cookie = cookie.trim() }
    override fun clear() { cookie = "" }
}

/**
 * 端侧 B 站扫码登录、WBI 签名与原画/蓝光直播取流。
 * Cookie 仅保存在设备本地 SharedPreferences，不经过任何第三方服务器。
 */
internal class DeviceBilibiliSession(
    private val cookieStore: BilibiliCookieStore = InMemoryBilibiliCookieStore(),
    private val client: OkHttpClient = defaultBilibiliHttpClient(),
) {
    private val json = Json { ignoreUnknownKeys = true }
    private val wbiMutex = Mutex()
    private val visitorMutex = Mutex()
    @Volatile
    private var wbiKeys: Pair<String, String>? = null
    @Volatile
    private var buvidCache: Pair<String, String>? = null

    fun hasLoginCookie(): Boolean = cookieStore.getCookie().contains("SESSDATA=")

    suspend fun generateQrcode(): BilibiliLoginQrcode = withContext(Dispatchers.IO) {
        val data = getData(GENERATE_URL)
        val url = data.str("url")
        val key = data.str("qrcode_key")
        val qr = url.toHttpUrlOrNull()
        if (qr?.isHttps != true || qr.host !in BILI_QR_HOSTS || qr.port != 443 || key.isBlank()) {
            throw IOException("B站未返回有效的登录二维码")
        }
        BilibiliLoginQrcode(url = url, qrcodeKey = key)
    }

    suspend fun pollQrcode(qrcodeKey: String): BilibiliLoginPoll = withContext(Dispatchers.IO) {
        val url = POLL_URL.toHttpUrl().newBuilder()
            .addQueryParameter("qrcode_key", qrcodeKey.trim())
            .build()
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", BILI_USER_AGENT)
            .header("Referer", BILI_MAIN_REFERER)
            .get()
            .build()
        val (payload, setCookies) = client.readLiveResponse(request) { response ->
            if (!response.isSuccessful) throw IOException("B站扫码状态请求失败：HTTP ${response.code}")
            val obj = parseJsonObject(response.readLiveMetadata()) ?: throw IOException("B站扫码状态响应异常")
            obj to response.headers("Set-Cookie")
        }
        val data = payload["data"] as? JsonObject ?: throw IOException("B站扫码状态响应异常")
        when (val code = data.intOrNull("code") ?: -1) {
            POLL_WAITING -> BilibiliLoginPoll("waiting", "请用 B站 App 扫码")
            POLL_SCANNED -> BilibiliLoginPoll("scanned", "已扫码，请在手机上确认登录")
            POLL_EXPIRED -> BilibiliLoginPoll("expired", "二维码已过期，请重新获取")
            POLL_SUCCESS -> {
                val cookie = extractBilibiliCookies(setCookies)
                if (!cookie.contains("SESSDATA=")) {
                    throw IOException("B站登录成功但没有返回 Cookie")
                }
                coroutineContext.ensureActive()
                cookieStore.saveCookie(cookie)
                wbiKeys = null
                BilibiliLoginPoll("success", "已登录 B站")
            }
            else -> BilibiliLoginPoll("error", "扫码失败（$code）")
        }
    }

    suspend fun loginStatus(): BilibiliLoginStatus = withContext(Dispatchers.IO) {
        val cookie = cookieStore.getCookie()
        if (cookie.isBlank()) {
            return@withContext BilibiliLoginStatus(loggedIn = false, verified = true)
        }
        val expiresAt = parseSessdataExpiresAt(cookie)
        val data = try {
            getData(NAV_URL, extraCookie = cookie)
        } catch (error: CancellationException) {
            throw error
        } catch (_: IOException) {
            return@withContext BilibiliLoginStatus(
                loggedIn = true,
                verified = false,
                expiresAt = expiresAt,
            )
        }
        if (!data.bool("isLogin")) {
            return@withContext BilibiliLoginStatus(
                loggedIn = false,
                expired = true,
                verified = true,
                expiresAt = expiresAt,
            )
        }
        BilibiliLoginStatus(
            loggedIn = true,
            name = data.str("uname"),
            verified = true,
            expiresAt = expiresAt,
        )
    }

    suspend fun logout() {
        cookieStore.clear()
        wbiKeys = null
    }

    suspend fun resolveRoom(room: PlatformLiveRoom): ResolvedPlatformLiveStream = withContext(Dispatchers.IO) {
        val requestedId = room.roomId.trim()
        if (!requestedId.matches(Regex("[0-9]{1,20}")) || requestedId.all { it == '0' }) {
            throw IOException("本机取流 · 哔哩哔哩：房间号无效")
        }
        val infoData = getApiData(
            "https://api.live.bilibili.com/room/v1/Room/get_info",
            mapOf("room_id" to requestedId),
        )
        if (infoData.intOrNull("live_status") != 1) {
            throw IOException("该房间当前未开播")
        }
        val realRoomId = infoData.str("room_id").ifBlank { requestedId }
        val title = infoData.str("title").ifBlank { room.title }

        val initialQn = if (hasLoginCookie()) 10000 else null
        var playUrl = fetchPlayUrl(realRoomId, initialQn)
        val accepted = extractAcceptedQns(playUrl)
        val targetQn = accepted.firstOrNull()
        val returnedQn = extractReturnedQn(playUrl)
        if (targetQn != null && targetQn > returnedQn) {
            try { fetchPlayUrl(realRoomId, targetQn) } catch (_: IOException) { null }
                ?.takeIf { extractCandidates(it).first.isNotEmpty() }
                ?.let { playUrl = it }
        }

        val (candidates, actualQn) = extractCandidates(playUrl)
        if (candidates.isEmpty()) {
            throw IOException("本机取流 · 哔哩哔哩：平台未提供可用的公开播放地址")
        }
        val qnLabels = (playUrl["g_qn_desc"] as? JsonArray).orEmpty()
            .mapNotNull { it as? JsonObject }
            .associate { (it.intOrNull("qn") ?: 0) to it.str("desc") }
        val quality = qnLabels[actualQn].orEmpty().ifBlank { defaultBilibiliQnLabel(actualQn) }

        ResolvedPlatformLiveStream(
            channelId = room.id,
            title = title,
            anchor = room.anchor,
            quality = quality,
            headers = mapOf(
                "User-Agent" to BILI_USER_AGENT,
                "Referer" to BILI_LIVE_REFERER,
            ),
            candidates = candidates,
        )
    }

    internal suspend fun danmakuInfo(roomId: String): BilibiliDanmakuBootstrap? = withContext(Dispatchers.IO) {
        val clean = roomId.trim()
        if (!clean.matches(Regex("[0-9]{1,20}"))) return@withContext null
        try {
            val roomData = getApiData(
                "https://api.live.bilibili.com/room/v1/Room/get_info",
                mapOf("room_id" to clean),
            )
            val realRoomId = roomData.str("room_id").ifBlank { clean }
            val data = signedGetApiData(
                "https://api.live.bilibili.com/xlive/web-room/v1/index/getDanmuInfo",
                mapOf("id" to realRoomId, "type" to "0"),
            )
            val token = data.str("token")
            if (token.isBlank()) return@withContext null
            val urls = (data["host_list"] as? JsonArray).orEmpty()
                .mapNotNull { it as? JsonObject }
                .mapNotNull { item ->
                    val host = item.str("host").takeIf(::isBilibiliDanmakuHost) ?: return@mapNotNull null
                    val port = item.intOrNull("wss_port")?.takeIf { it in 1..65535 } ?: 443
                    "wss://$host:$port/sub"
                }
                .ifEmpty { listOf("wss://broadcastlv.chat.bilibili.com:443/sub") }
            val cookie = effectiveCookie()
            BilibiliDanmakuBootstrap(
                roomId = realRoomId,
                uid = cookieValue(cookie, "DedeUserID").toLongOrNull() ?: 0L,
                buvid = cookieValue(cookie, "buvid3"),
                token = token,
                urls = urls,
            )
        } catch (_: IOException) {
            null
        }
    }

    private suspend fun fetchPlayUrl(roomId: String, qn: Int?): JsonObject {
        val params = buildMap {
            put("room_id", roomId)
            put("protocol", "0,1")
            put("format", if (qn == null) "0,1,2" else "0,2")
            put("codec", "0")
            put("platform", "web")
            if (qn != null) put("qn", qn.toString())
        }
        val data = signedGetApiData(
            "https://api.live.bilibili.com/xlive/web-room/v2/index/getRoomPlayInfo",
            params,
        )
        return (data["playurl_info"] as? JsonObject)?.get("playurl") as? JsonObject
            ?: throw IOException("B站播放信息响应异常")
    }

    private suspend fun signedGetApiData(url: String, params: Map<String, String>): JsonObject {
        return try {
            val signed = wbiSignParams(params)
            getApiData(url, signed)
        } catch (_: IOException) {
            getApiData(url, params)
        }
    }

    private suspend fun wbiSignParams(params: Map<String, String>): Map<String, String> {
        val (imgKey, subKey) = getWbiKeys()
        return signBilibiliWbiParams(params, imgKey, subKey, System.currentTimeMillis() / 1000L)
    }

    private suspend fun getWbiKeys(): Pair<String, String> {
        wbiKeys?.let { return it }
        return wbiMutex.withLock {
            wbiKeys?.let { return@withLock it }
            val data = getData(NAV_URL, extraCookie = effectiveCookie())
            val wbi = data["wbi_img"] as? JsonObject ?: throw IOException("B站 WBI 密钥获取失败")
            val imgKey = wbi.str("img_url").substringAfterLast('/').substringBefore('.')
            val subKey = wbi.str("sub_url").substringAfterLast('/').substringBefore('.')
            if (imgKey.isBlank() || subKey.isBlank()) throw IOException("B站 WBI 密钥为空")
            (imgKey to subKey).also { wbiKeys = it }
        }
    }

    private suspend fun effectiveCookie(): String {
        val saved = cookieStore.getCookie()
        if (saved.contains("buvid3=")) return saved
        val (b3, b4) = getBuvid()
        val extra = listOfNotNull(
            b3.takeIf { it.isNotBlank() }?.let { "buvid3=$it" },
            b4.takeIf { it.isNotBlank() }?.let { "buvid4=$it" },
        ).joinToString("; ")
        return when {
            saved.isBlank() -> extra
            extra.isBlank() -> saved
            else -> "$saved; $extra"
        }
    }

    private suspend fun getBuvid(): Pair<String, String> {
        buvidCache?.let { return it }
        return visitorMutex.withLock {
            buvidCache?.let { return@withLock it }
            val pair = try {
                val data = getData("https://api.bilibili.com/x/frontend/finger/spi")
                data.str("b_3") to data.str("b_4")
            } catch (_: IOException) {
                "" to ""
            }
            pair.also { if (it.first.isNotBlank()) buvidCache = it }
        }
    }

    private suspend fun getApiData(url: String, params: Map<String, String>): JsonObject {
        val builder = url.toHttpUrl().newBuilder()
        params.forEach { (k, v) -> builder.addQueryParameter(k, v) }
        val cookie = effectiveCookie()
        val request = Request.Builder()
            .url(builder.build())
            .header("User-Agent", BILI_USER_AGENT)
            .header("Referer", BILI_LIVE_REFERER)
            .apply { if (cookie.isNotBlank()) header("Cookie", cookie) }
            .get()
            .build()
        val payload = client.readLiveResponse(request) { response ->
            if (!response.isSuccessful) throw IOException("B站接口请求失败：HTTP ${response.code}")
            parseJsonObject(response.readLiveMetadata()) ?: throw IOException("B站接口返回格式异常")
        }
        val code = payload.intOrNull("code") ?: 0
        if (code != 0) {
            throw IOException("B站接口失败（$code）")
        }
        return payload["data"] as? JsonObject ?: throw IOException("B站接口未返回 data")
    }

    private suspend fun getData(url: String, extraCookie: String = ""): JsonObject {
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", BILI_USER_AGENT)
            .header("Referer", BILI_MAIN_REFERER)
            .apply { if (extraCookie.isNotBlank()) header("Cookie", extraCookie) }
            .get()
            .build()
        val payload = client.readLiveResponse(request) { response ->
            if (!response.isSuccessful) throw IOException("B站请求失败：HTTP ${response.code}")
            parseJsonObject(response.readLiveMetadata()) ?: throw IOException("B站响应格式异常")
        }
        return payload["data"] as? JsonObject ?: throw IOException("B站响应缺少 data")
    }

    private fun parseJsonObject(raw: String): JsonObject? =
        runCatching { json.parseToJsonElement(raw) as? JsonObject }.getOrNull()

    private companion object {
        const val BILI_USER_AGENT =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36"
        const val BILI_MAIN_REFERER = "https://www.bilibili.com/"
        const val BILI_LIVE_REFERER = "https://live.bilibili.com/"
        const val GENERATE_URL = "https://passport.bilibili.com/x/passport-login/web/qrcode/generate"
        const val POLL_URL = "https://passport.bilibili.com/x/passport-login/web/qrcode/poll"
        const val NAV_URL = "https://api.bilibili.com/x/web-interface/nav"
        val BILI_QR_HOSTS = setOf("account.bilibili.com", "passport.bilibili.com")
        const val POLL_SUCCESS = 0
        const val POLL_EXPIRED = 86038
        const val POLL_SCANNED = 86090
        const val POLL_WAITING = 86101
    }
}

private val BILI_COOKIE_NAMES = listOf("SESSDATA", "bili_jct", "DedeUserID", "DedeUserID__ckMd5", "sid")

private val MIXIN_KEY_TABLE = intArrayOf(
    46, 47, 18, 2, 53, 8, 23, 32, 15, 50, 10, 31, 58, 3, 45, 35,
    27, 43, 5, 49, 33, 9, 42, 19, 29, 28, 14, 39, 12, 38, 41, 13,
    37, 48, 7, 16, 24, 55, 40, 61, 26, 17, 0, 1, 60, 51, 30, 4,
    22, 25, 54, 21, 56, 59, 6, 63, 57, 62, 11, 36, 20, 34, 44, 52,
)

private fun defaultBilibiliHttpClient(): OkHttpClient = OkHttpClient.Builder()
    .followRedirects(false)
    .followSslRedirects(false)
    .callTimeout(18, TimeUnit.SECONDS)
    .connectTimeout(10, TimeUnit.SECONDS)
    .readTimeout(15, TimeUnit.SECONDS)
    .build()

private val bilibiliDanmakuHostPattern = Regex("(?i)([a-z0-9-]+\\.)+bilibili\\.com")

internal fun isBilibiliDanmakuHost(host: String): Boolean =
    host.length <= 253 && bilibiliDanmakuHostPattern.matches(host)

internal fun Response.readLiveMetadata(): String {
    val maxBytes = 1024L * 1024L
    val source = body.source()
    if (source.request(maxBytes + 1L)) throw IOException("直播接口响应过大")
    return source.readUtf8()
}

internal suspend fun <T> OkHttpClient.readLiveResponse(request: Request, read: (Response) -> T): T =
    suspendCancellableCoroutine { continuation ->
        val call = newCall(request)
        continuation.invokeOnCancellation { call.cancel() }
        call.enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) = continuation.resumeWith(Result.failure(e))
            override fun onResponse(call: Call, response: Response) {
                continuation.resumeWith(runCatching { response.use(read) })
            }
        })
    }

internal fun extractBilibiliCookies(setCookieHeaders: List<String>): String {
    val parsed = linkedMapOf<String, String>()
    for (header in setCookieHeaders) {
        val pair = header.substringBefore(';').trim()
        val eq = pair.indexOf('=')
        if (eq <= 0) continue
        val name = pair.substring(0, eq).trim()
        val value = pair.substring(eq + 1).trim()
        if (name in BILI_COOKIE_NAMES && value.isNotEmpty()) {
            parsed[name] = value
        }
    }
    return BILI_COOKIE_NAMES.mapNotNull { name -> parsed[name]?.let { "$name=$it" } }.joinToString("; ")
}

internal fun parseSessdataExpiresAt(cookie: String): String {
    val raw = cookieValue(cookie, "SESSDATA")
    if (raw.isBlank()) return ""
    val decoded = runCatching { URLDecoder.decode(raw, "UTF-8") }.getOrDefault(raw)
    val epochSeconds = decoded.split(',').getOrNull(1)?.toLongOrNull() ?: return ""
    return SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(epochSeconds * 1000L))
}

internal fun signBilibiliWbiParams(
    params: Map<String, String>,
    imgKey: String,
    subKey: String,
    wtsSeconds: Long,
): Map<String, String> {
    val combined = imgKey + subKey
    val mixin = buildString(32) {
        for (i in 0 until 32) {
            val idx = MIXIN_KEY_TABLE[i]
            if (idx < combined.length) append(combined[idx])
        }
    }
    val all = LinkedHashMap<String, String>(params.size + 2)
    params.forEach { (k, v) -> all[k] = v }
    all["wts"] = wtsSeconds.toString()
    val query = all.entries.sortedBy { it.key }.joinToString("&") { (k, v) ->
        val cleaned = v.replace(Regex("[!'()*]"), "")
        val encoded = URLEncoder.encode(cleaned, "UTF-8").replace("+", "%20").replace("%7E", "~")
        "$k=$encoded"
    }
    val digest = MessageDigest.getInstance("MD5").digest((query + mixin).toByteArray(Charsets.UTF_8))
    all["w_rid"] = digest.joinToString("") { "%02x".format(it) }
    return all
}

internal fun isPcdnLiveUrl(url: String): Boolean {
    val lower = url.lowercase(Locale.US)
    val host = url.toHttpUrlOrNull()?.host?.lowercase(Locale.US).orEmpty()
    return "mcdn" in host || "pcdn" in host || "szbdyd.com" in host || "p2p" in lower
}

internal fun deprioritizePcdnCandidates(
    candidates: List<PlatformLiveStreamCandidate>,
): List<PlatformLiveStreamCandidate> {
    if (candidates.size <= 1) return candidates
    val normal = candidates.filterNot { isPcdnLiveUrl(it.url) }
    val pcdn = candidates.filter { isPcdnLiveUrl(it.url) }
    return (normal + pcdn).distinctBy { it.url }
}

private fun extractReturnedQn(playUrl: JsonObject): Int {
    for (stream in (playUrl["stream"] as? JsonArray).orEmpty().mapNotNull { it as? JsonObject }) {
        for (fmt in (stream["format"] as? JsonArray).orEmpty().mapNotNull { it as? JsonObject }) {
            for (codec in (fmt["codec"] as? JsonArray).orEmpty().mapNotNull { it as? JsonObject }) {
                val qn = codec.intOrNull("current_qn") ?: 0
                if (qn > 0) return qn
            }
        }
    }
    return 0
}

private fun extractAcceptedQns(playUrl: JsonObject): List<Int> {
    val firstStream = (playUrl["stream"] as? JsonArray)?.firstOrNull() as? JsonObject ?: return emptyList()
    val firstFormat = (firstStream["format"] as? JsonArray)?.firstOrNull() as? JsonObject ?: return emptyList()
    val firstCodec = (firstFormat["codec"] as? JsonArray)?.firstOrNull() as? JsonObject ?: return emptyList()
    return (firstCodec["accept_qn"] as? JsonArray).orEmpty()
        .mapNotNull { (it as? JsonPrimitive)?.contentOrNull?.toIntOrNull() }
        .filter { it > 0 }
        .distinct()
        .sortedDescending()
}

private fun extractCandidates(playUrl: JsonObject): Pair<List<PlatformLiveStreamCandidate>, Int> {
    val groups = linkedMapOf<Int, MutableList<PlatformLiveStreamCandidate>>()
    for (stream in (playUrl["stream"] as? JsonArray).orEmpty().mapNotNull { it as? JsonObject }) {
        val protocolHint = when (stream.str("protocol_name")) {
            "http_stream" -> "flv"
            "http_hls" -> "hls"
            else -> continue
        }
        for (fmt in (stream["format"] as? JsonArray).orEmpty().mapNotNull { it as? JsonObject }) {
            if (fmt.str("format_name") !in setOf("flv", "ts", "fmp4")) continue
            for (codec in (fmt["codec"] as? JsonArray).orEmpty().mapNotNull { it as? JsonObject }) {
                if (codec.str("codec_name") != "avc") continue
                val baseUrl = codec.str("base_url")
                if (!baseUrl.startsWith('/')) continue
                val qn = codec.intOrNull("current_qn") ?: 0
                for (info in (codec["url_info"] as? JsonArray).orEmpty().mapNotNull { it as? JsonObject }) {
                    val host = info.str("host").trimEnd('/')
                    if (!host.startsWith("http://") && !host.startsWith("https://")) continue
                    val fullUrl = "$host$baseUrl${info.str("extra")}"
                    val candidate = bilibiliDeviceLiveCandidate(fullUrl, protocolHint) ?: continue
                    groups.getOrPut(qn) { mutableListOf() }.add(candidate)
                }
            }
        }
    }
    val bestQn = groups.keys.maxOrNull() ?: 0
    return deprioritizePcdnCandidates(groups[bestQn].orEmpty()) to bestQn
}

private fun defaultBilibiliQnLabel(qn: Int): String = when (qn) {
    10000 -> "原画"
    400 -> "蓝光"
    250 -> "超清"
    150 -> "高清"
    80 -> "流畅"
    else -> "自动"
}

private fun cookieValue(cookie: String, name: String): String {
    val prefix = "$name="
    return cookie.split(';')
        .map { it.trim() }
        .firstOrNull { it.startsWith(prefix) }
        ?.removePrefix(prefix)
        ?.trim()
        .orEmpty()
}

private fun JsonObject.str(key: String): String = (this[key] as? JsonPrimitive)?.contentOrNull.orEmpty().trim()
private fun JsonObject.intOrNull(key: String): Int? = (this[key] as? JsonPrimitive)?.contentOrNull?.toIntOrNull()
private fun JsonObject.bool(key: String): Boolean = str(key).equals("true", ignoreCase = true) || str(key) == "1"
