package com.tvbox.app.data

import androidx.media3.common.MimeTypes
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.Call
import okhttp3.Callback
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume

/** 实际交给播放器的地址和格式；mimeType 为 null 时让播放器自己按后缀判断。 */
data class ResolvedLiveStream(val url: String, val mimeType: String?)

/**
 * 有些直播地址不带后缀（如 http://host:1234/608807420），302 跳转后才是 m3u8。
 * Use a single bounded HEAD request for redirect and Content-Type hints. The player
 * still performs the first GET through the original URL, so the probe does not
 * consume a single-use playlist or replay credentials against a redirect target.
 * Servers without useful HEAD support fall back to the player's format recovery.
 */
object LiveStreamTypeProbe {
    private val client = OkHttpClient.Builder()
        .retryOnConnectionFailure(false)
        .followRedirects(false)
        .build()

    suspend fun resolve(
        url: String,
        headers: Map<String, String> = emptyMap(),
        budgetMs: Long = 2_000,
    ): ResolvedLiveStream {
        val fallback = ResolvedLiveStream(url, null)
        val timeoutMs = budgetMs.coerceAtMost(2_000)
        if (timeoutMs <= 0 || !needsProbe(url)) return fallback
        val request = runCatching {
            Request.Builder().url(url).head().apply {
                headers.forEach { (key, value) -> header(key, value) }
            }.build()
        }.getOrElse { return fallback }
        return withTimeoutOrNull(timeoutMs) {
            suspendCancellableCoroutine { continuation ->
                val call = client.newCall(request)
                call.timeout().timeout(timeoutMs, TimeUnit.MILLISECONDS)
                continuation.invokeOnCancellation { call.cancel() }
                call.enqueue(object : Callback {
                    override fun onFailure(call: Call, e: IOException) {
                        continuation.resume(fallback)
                    }

                    override fun onResponse(call: Call, response: Response) {
                        response.use {
                            val contentType = response.header("Content-Type").orEmpty().lowercase()
                            val redirect = response.header("Location")
                                ?.takeIf { response.isRedirect }
                                ?.let(response.request.url::resolve)
                            val isHls = redirect?.encodedPath?.endsWith(".m3u8", ignoreCase = true) == true ||
                                (response.isSuccessful && "mpegurl" in contentType)
                            continuation.resume(if (isHls) ResolvedLiveStream(url, MimeTypes.APPLICATION_M3U8) else fallback)
                        }
                    }
                })
            }
        } ?: fallback
    }

    /** 路径最后一段没有扩展名才探测，带 .m3u8/.flv/.ts 等后缀的播放器自己能判断。 */
    internal fun needsProbe(url: String): Boolean {
        val path = url.substringBefore('?').substringBefore('#')
        if (!path.startsWith("http://") && !path.startsWith("https://")) return false
        val lastSegment = path.substringAfter("://").substringAfter('/', "").substringAfterLast('/')
        // 播放器只看路径后缀，?id=xxx.m3u8 这种写在参数里的不算
        return !lastSegment.contains('.')
    }

}
