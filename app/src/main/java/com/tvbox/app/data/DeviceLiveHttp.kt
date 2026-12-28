package com.tvbox.app.data

import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.suspendCancellableCoroutine
import okhttp3.Call
import okhttp3.Callback
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/** Only these origins are contacted by the on-device resolvers. CDN URLs never get page cookies. */
private val deviceLivePageOrigins = setOf(
    "live.douyin.com", "live.kuaishou.com", "www.huya.com", "live.cdn.huya.com", "mp.huya.com",
    "api.live.bilibili.com", "www.douyu.com", "m.douyu.com",
)

internal fun String.toHttpUrlOrNull(): HttpUrl? = runCatching { toHttpUrl() }.getOrNull()

internal data class DeviceLiveResponse(val url: HttpUrl, val code: Int, val body: String)

internal class DeviceLiveHttp(private val client: OkHttpClient = defaultClient) {
    suspend fun get(
        url: String,
        headers: Map<String, String> = emptyMap(),
    ): DeviceLiveResponse {
        val parsed = url.toHttpUrlOrNull()?.takeIf {
            it.scheme == "https" && it.port == 443 && it.host in deviceLivePageOrigins &&
                it.encodedUsername.isEmpty() && it.encodedPassword.isEmpty()
        }
            ?: throw IOException("仅支持公开平台 HTTPS 地址")
        val request = Request.Builder().url(parsed).apply {
            headers.forEach { (name, value) ->
                if (name.lowercase() in setOf("user-agent", "referer", "accept")) header(name, value)
            }
        }.build()
        return execute(request)
    }

    private suspend fun execute(request: Request): DeviceLiveResponse =
        suspendCancellableCoroutine { cont ->
            val call = client.newCall(request)
            cont.invokeOnCancellation { call.cancel() }
            call.enqueue(object : Callback {
                override fun onFailure(call: Call, e: IOException) {
                    if (cont.isActive) cont.resumeWithException(IOException("请求平台超时或网络不可用", e))
                }
                override fun onResponse(call: Call, response: Response) {
                    val result = runCatching {
                        response.use {
                            val body = it.body.source()
                            if (body.request(MAX_PAGE_BYTES + 1)) throw IOException("平台响应过大")
                            DeviceLiveResponse(it.request.url, it.code, body.readUtf8())
                        }
                    }
                    if (cont.isActive) result.fold({ cont.resume(it) }, { cont.resumeWithException(it) })
                }
            })
        }

    private companion object {
        const val MAX_PAGE_BYTES = 4L * 1024 * 1024
        val defaultClient = OkHttpClient.Builder()
            .connectTimeout(7, TimeUnit.SECONDS).callTimeout(11, TimeUnit.SECONDS)
            .followSslRedirects(false).followRedirects(false).retryOnConnectionFailure(false).build()
    }
}
