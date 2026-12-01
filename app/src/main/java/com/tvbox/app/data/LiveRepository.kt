package com.tvbox.app.data

import com.tvbox.app.domain.LiveChannel
import com.tvbox.app.domain.LiveChannelCatalog
import com.tvbox.app.domain.LiveChannelSource
import com.tvbox.app.domain.TvSourceSettings
import com.tvbox.app.domain.parseCustomM3uChannels
import com.tvbox.app.domain.parseLiveChannels
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.Callback
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okio.buffer
import okio.source
import java.io.IOException
import java.io.InputStream
import java.nio.ByteBuffer
import java.nio.charset.CharacterCodingException
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resumeWithException

interface LiveRepository {
    suspend fun getCatalog(settings: TvSourceSettings): LiveChannelCatalog
    suspend fun getChannels(settings: TvSourceSettings = TvSourceSettings()): List<LiveChannel> =
        getCatalog(settings).allChannels
    suspend fun getSubscription(url: String): List<LiveChannel>
}

class DefaultLiveRepository(
    private val sourceUrls: List<String> = LIVE_SOURCE_URLS,
) : LiveRepository {
    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()
    private val subscriptionClient = client.newBuilder()
        .callTimeout(12, TimeUnit.SECONDS)
        .build()

    override suspend fun getCatalog(settings: TvSourceSettings): LiveChannelCatalog = coroutineScope {
        if (!settings.useDefaultSources && settings.customSources.isEmpty()) return@coroutineScope LiveChannelCatalog()

        val defaults = if (settings.useDefaultSources) async { available { loadDefaultChannels() } } else null
        val permits = Semaphore(4)
        val custom = settings.customSources.map { source ->
            async {
                permits.withPermit {
                    val channels = available {
                        val channels = source.subscriptionUrl?.let { getSubscription(it) } ?: source.localChannels
                        channels.filter { it.groupName in source.selectedGroups }
                    }
                    channels.takeIf { it.isNotEmpty() }?.let {
                        LiveChannelSource(
                            source.id,
                            source.name,
                            it.mapIndexed { index, channel -> channel.copy(number = index + 1) },
                        )
                    }
                }
            }
        }.awaitAll()
        val defaultSource = defaults?.await()?.takeIf { it.isNotEmpty() }
            ?.let { LiveChannelSource("tvbox-default", "TVBox 默认源", it) }
        val catalog = LiveChannelCatalog(listOfNotNull(defaultSource) + custom.filterNotNull())
        if (catalog.allChannels.isEmpty()) {
            throw IOException(
                if (settings.customSources.isEmpty()) "所有直播源均加载失败"
                else "没有加载到可用条目，请检查电视源设置后重试。",
            )
        }
        catalog
    }

    override suspend fun getSubscription(url: String): List<LiveChannel> {
        val normalized = normalizeTvSubscriptionUrl(url) ?: throw IOException("请输入有效的 HTTP(S) 订阅地址。")
        return fetch(normalized, subscriptionClient) { response ->
            readCustomTvPlaylist(response.body.byteStream())
        }
    }

    private suspend fun loadDefaultChannels(): List<LiveChannel> {
        var lastError: Throwable? = null
        sourceUrls.forEach { sourceUrl ->
            try {
                val channels = fetch(sourceUrl) { parseLiveChannels(it.body.string()) }
                if (channels.isNotEmpty()) return channels
                lastError = IOException("直播源未返回可用频道")
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                lastError = error
            }
        }
        throw IOException("所有直播源均加载失败", lastError)
    }

    private suspend fun fetch(
        url: String,
        networkClient: OkHttpClient = client,
        parse: (Response) -> List<LiveChannel>,
    ): List<LiveChannel> =
        suspendCancellableCoroutine { continuation ->
            val request = Request.Builder().url(url).build()
            val call = networkClient.newCall(request)
            continuation.invokeOnCancellation { call.cancel() }
            call.enqueue(object : Callback {
                override fun onFailure(call: Call, e: IOException) {
                    continuation.resumeWithException(IOException("无法连接电视源，请检查地址和网络后重试。", e))
                }

                override fun onResponse(call: Call, response: Response) {
                    continuation.resumeWith(runCatching {
                        response.use {
                            if (!it.isSuccessful) throw IOException("电视源请求失败（HTTP ${it.code}）。")
                            parse(it)
                        }
                    })
                }
            })
        }

    private suspend fun available(load: suspend () -> List<LiveChannel>): List<LiveChannel> = try {
        load()
    } catch (error: CancellationException) {
        throw error
    } catch (_: IOException) {
        emptyList()
    }
}

internal fun normalizeTvSubscriptionUrl(address: String): String? {
    val raw = address.trim()
    if (raw.length > 2_048 || raw.any(Char::isWhitespace)) return null
    return raw.toHttpUrlOrNull()?.newBuilder()?.fragment(null)?.build()?.toString()
}

internal suspend fun readLocalTvPlaylist(openFile: () -> InputStream): List<LiveChannel> =
    withContext(Dispatchers.IO) { readCustomTvPlaylist(openFile()) }

private fun readCustomTvPlaylist(input: InputStream): List<LiveChannel> {
    val bytes = input.source().buffer().use { source ->
        if (source.request(MAX_CUSTOM_PLAYLIST_BYTES + 1)) {
            throw IOException("频道列表超过 2 MB，请精简后重试。")
        }
        source.readByteArray()
    }
    val text = try {
        Charsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(bytes)).toString()
    } catch (_: CharacterCodingException) {
        throw IOException("频道列表编码无效，请保存为 UTF-8 后重试。")
    }
    return parseCustomM3uChannels(text)
}

private const val MAX_CUSTOM_PLAYLIST_BYTES = 2 * 1024 * 1024L

private val LIVE_SOURCE_URLS = listOf(
    "http://20.205.10.127:8787/tvbox/result.txt",
    "https://tv.iill.top/m3u/Gather",
)
