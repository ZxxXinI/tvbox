package com.tvbox.app.data

import java.io.IOException
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import okhttp3.Call
import okhttp3.Callback
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response

fun interface TitleSuggestionRepository {
    suspend fun suggest(query: String): List<String>
}

internal class OnlineTitleSuggestionRepository(
    private val client: OkHttpClient = titleSuggestionClient,
) : TitleSuggestionRepository {
    override suspend fun suggest(query: String): List<String> {
        val keyword = query.trim().takeIf { it.length in 1..80 && it.none(Char::isISOControl) } ?: return emptyList()
        val url = suggestionEndpoint.newBuilder()
            .addQueryParameter("if", "mobile")
            .addQueryParameter("key", keyword)
            .build()
        val request = Request.Builder().url(url).header("Accept", "application/json").build()
        return suspendCancellableCoroutine { continuation ->
            val call = client.newCall(request)
            continuation.invokeOnCancellation { call.cancel() }
            call.enqueue(object : Callback {
                override fun onFailure(call: Call, e: IOException) {
                    continuation.resume(emptyList())
                }

                override fun onResponse(call: Call, response: Response) {
                    val titles = try {
                        response.use { it.readTitles() }
                    } catch (_: IOException) {
                        emptyList()
                    } catch (_: SerializationException) {
                        emptyList()
                    }
                    continuation.resume(titles)
                }
            })
        }
    }
}

private val suggestionEndpoint = "https://suggest.video.iqiyi.com/".toHttpUrl()
private val titleSuggestionClient = OkHttpClient.Builder()
    .callTimeout(2, TimeUnit.SECONDS)
    .followRedirects(false)
    .retryOnConnectionFailure(false)
    .build()

private fun Response.readTitles(): List<String> {
    if (!isSuccessful) return emptyList()
    val source = body.source()
    if (source.request(128 * 1024L + 1)) return emptyList()
    val root = Json.parseToJsonElement(source.readUtf8().trimStart('\uFEFF')) as? JsonObject ?: return emptyList()
    if ((root["code"] as? JsonPrimitive)?.content != "A00000") return emptyList()
    val data = root["data"] as? JsonArray ?: return emptyList()
    return data.asSequence()
        .mapNotNull { item ->
            ((item as? JsonObject)?.get("name") as? JsonPrimitive)
                ?.takeIf { it.isString }?.content?.trim()
                ?.takeIf { it.length in 1..100 && it.none(Char::isISOControl) }
        }
        .distinctBy { it.lowercase(Locale.ROOT) }
        .take(5)
        .toList()
}
