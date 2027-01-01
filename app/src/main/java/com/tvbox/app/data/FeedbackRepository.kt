package com.tvbox.app.data

import com.tvbox.app.BuildConfig
import java.io.IOException
import java.net.URI
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import okhttp3.Call
import okhttp3.Callback
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response

internal enum class FeedbackType(val key: String, val label: String) {
    Vod("vod", "影视播放"), Television("tv", "电视直播"), Live("live", "平台直播"),
    App("app", "应用与操作"), Idea("idea", "功能建议"), Other("other", "其他"),
}

internal data class FeedbackMetadata(val version: String, val mode: String)
internal data class FeedbackCaptcha(val token: String, val image: String)

internal class FeedbackFailure(val error: String) : IOException()

internal class FeedbackRepository(
    val base: HttpUrl? = feedbackBaseUrl(BuildConfig.FEEDBACK_URL, BuildConfig.DEBUG),
    private val client: OkHttpClient = feedbackClient,
) {
    fun formUrl(metadata: FeedbackMetadata): String? = base?.newBuilder()
        ?.addQueryParameter("version", metadata.version)
        ?.addQueryParameter("mode", metadata.mode)
        ?.build()?.toString()

    suspend fun captcha(): FeedbackCaptcha {
        val data = request(Request.Builder().url(endpoint("captcha")).build(), 200)
        val token = data.string("token")?.takeIf { it.matches(Regex("[A-Za-z0-9_-]{24}")) }
        val image = data.string("image")?.takeIf { it.length in 1..16_384 }
        if (token == null || image == null) throw FeedbackFailure("unavailable")
        return FeedbackCaptcha(token, image)
    }

    suspend fun submit(
        type: FeedbackType, body: String, contact: String, captcha: FeedbackCaptcha,
        answer: String, metadata: FeedbackMetadata,
    ): String {
        val payload = buildJsonObject {
            put("type", type.key)
            put("body", body.trim())
            put("contact", contact.trim())
            put("token", captcha.token)
            put("answer", answer)
            put("version", metadata.version)
            put("mode", metadata.mode)
        }
        val data = request(Request.Builder().url(endpoint("submit"))
            .post(payload.toString().toRequestBody("application/json".toMediaType())).build(), 201)
        return data.string("ticket")?.takeIf { it.matches(Regex("FB-[A-F0-9]{16}")) }
            ?: throw FeedbackFailure("unavailable")
    }

    private fun endpoint(path: String) = base?.resolve("api/$path") ?: throw FeedbackFailure("unavailable")

    private suspend fun request(request: Request, expectedStatus: Int): JsonObject =
        suspendCancellableCoroutine { continuation ->
            val call = client.newCall(request)
            continuation.invokeOnCancellation { call.cancel() }
            call.enqueue(object : Callback {
                override fun onFailure(call: Call, e: IOException) {
                    continuation.resumeWithException(FeedbackFailure("unavailable"))
                }

                override fun onResponse(call: Call, response: Response) {
                    try {
                        val result = response.use {
                            if (it.code == 429) throw FeedbackFailure("rate")
                            val source = it.body.source()
                            if (source.request(32_769L)) throw FeedbackFailure("unavailable")
                            val json = Json.parseToJsonElement(source.readUtf8()) as? JsonObject
                                ?: throw FeedbackFailure("unavailable")
                            if (it.code != expectedStatus) throw FeedbackFailure(
                                json.string("error")?.takeIf { it in setOf("invalid", "captcha", "rate") }
                                    ?: "unavailable",
                            )
                            json
                        }
                        continuation.resume(result)
                    } catch (error: FeedbackFailure) {
                        continuation.resumeWithException(error)
                    } catch (_: IOException) {
                        continuation.resumeWithException(FeedbackFailure("unavailable"))
                    } catch (_: IllegalArgumentException) {
                        continuation.resumeWithException(FeedbackFailure("unavailable"))
                    }
                }
            })
        }
}

internal fun feedbackBaseUrl(value: String, debug: Boolean): HttpUrl? {
    val raw = value.trim()
    val uri = runCatching { URI(raw) }.getOrNull() ?: return null
    val url = raw.toHttpUrlOrNull() ?: return null
    if (url.scheme != "https" && !(debug && url.host in setOf("10.0.2.2", "127.0.0.1", "localhost"))) return null
    if (uri.rawUserInfo != null || uri.host == null || url.query != null || url.fragment != null ||
        url.encodedPath !in setOf("/feedback", "/feedback/")) return null
    return url.newBuilder().encodedPath("/feedback/").build()
}

private fun JsonObject.string(key: String) = (get(key) as? JsonPrimitive)?.takeIf { it.isString }?.content

private val feedbackClient = OkHttpClient.Builder().callTimeout(12, TimeUnit.SECONDS)
    .followRedirects(false).followSslRedirects(false).retryOnConnectionFailure(false).build()
