package com.tvbox.app.data

import com.tvbox.app.domain.BILIBILI_OP_AUTH
import com.tvbox.app.domain.BILIBILI_OP_HEARTBEAT
import com.tvbox.app.domain.LiveDanmakuClient
import com.tvbox.app.domain.LiveDanmakuMessage
import com.tvbox.app.domain.decodeBilibiliPackets
import com.tvbox.app.domain.encodeBilibiliAuthBody
import com.tvbox.app.domain.encodeBilibiliPacket
import com.tvbox.app.domain.encodeHuyaHeartbeat
import com.tvbox.app.domain.encodeHuyaRegisterGroup
import com.tvbox.app.domain.parseBilibiliDanmuMessage
import com.tvbox.app.domain.parseHuyaDanmakuFrame
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.buffer
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import okio.ByteString
import okio.ByteString.Companion.toByteString
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicLong

/** 平台直播实时弹幕入口：斗鱼、虎牙与 B 站均由设备端直接连接公开弹幕通道，不依赖外部服务。 */
internal class DefaultLiveDanmakuClient(
    private val bilibiliSession: DeviceBilibiliSession = DeviceBilibiliSession(),
) : LiveDanmakuClient {
    private val clients: List<LiveDanmakuClient> = listOf(
        DouyuDanmakuClient(),
        BilibiliDanmakuClient(bilibiliSession),
        HuyaDanmakuClient(),
    )

    override fun supports(site: String): Boolean = clients.any { it.supports(site) }

    override fun observeRoom(site: String, roomId: String): Flow<LiveDanmakuMessage> =
        clients.firstOrNull { it.supports(site) }?.observeRoom(site, roomId) ?: emptyFlow()
}

/** B 站弹幕客户端：端侧通过 DeviceBilibiliSession 做 WBI 签名拿 token/host_list，再直连 WSS。 */
internal class BilibiliDanmakuClient(
    private val bilibiliSession: DeviceBilibiliSession = DeviceBilibiliSession(),
    private val client: OkHttpClient = defaultDanmakuWsHttpClient(),
) : LiveDanmakuClient {
    private val nextId = AtomicLong(1L)

    override fun supports(site: String): Boolean = site.equals("bilibili", ignoreCase = true)

    override fun observeRoom(site: String, roomId: String): Flow<LiveDanmakuMessage> {
        val cleanRoomId = roomId.trim()
        if (!supports(site) || cleanRoomId.isEmpty()) return emptyFlow()
        return channelFlow {
            var attempt = 0
            while (currentCoroutineContext().isActive) {
                val info = bilibiliSession.danmakuInfo(cleanRoomId)
                val realRoomId = info?.roomId?.toLongOrNull() ?: cleanRoomId.toLongOrNull()
                val urls = info?.urls.orEmpty().ifEmpty { listOf("wss://broadcastlv.chat.bilibili.com:443/sub") }
                if (info == null || realRoomId == null || realRoomId <= 0L) {
                    attempt++
                    delay((1_500L * attempt.coerceAtMost(4)).coerceAtMost(6_000L))
                    continue
                }
                val wsUrl = urls[attempt % urls.size]
                val disconnected = CompletableDeferred<Unit>()
                var heartbeatJob: Job? = null
                val request = Request.Builder()
                    .url(wsUrl)
                    .header("User-Agent", DEVICE_LIVE_AGENT)
                    .header("Origin", "https://live.bilibili.com")
                    .build()
                val socket = client.newWebSocket(
                    request,
                    object : WebSocketListener() {
                        override fun onOpen(webSocket: WebSocket, response: Response) {
                            attempt = 0
                            val auth = encodeBilibiliAuthBody(realRoomId, info.uid, info.buvid, info.token)
                            webSocket.send(encodeBilibiliPacket(BILIBILI_OP_AUTH, auth).toByteString())
                            heartbeatJob?.cancel()
                            heartbeatJob = launch(Dispatchers.IO) {
                                while (isActive) {
                                    delay(30_000L)
                                    val hb = encodeBilibiliPacket(BILIBILI_OP_HEARTBEAT, "[object Object]".toByteArray())
                                    if (!webSocket.send(hb.toByteString())) break
                                }
                            }
                        }

                        override fun onMessage(webSocket: WebSocket, bytes: ByteString) {
                            decodeBilibiliPackets(bytes.toByteArray()).forEach { jsonText ->
                                val msg = parseBilibiliDanmuMessage(jsonText, nextId.getAndIncrement())
                                if (msg != null) trySend(msg)
                            }
                        }

                        override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                            webSocket.close(1000, null)
                            disconnected.complete(Unit)
                        }

                        override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                            disconnected.complete(Unit)
                        }

                        override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                            disconnected.complete(Unit)
                        }
                    },
                )
                try {
                    disconnected.await()
                } finally {
                    heartbeatJob?.cancel()
                    socket.cancel()
                }
                if (!currentCoroutineContext().isActive) break
                attempt++
                delay((1_500L * attempt.coerceAtMost(4)).coerceAtMost(6_000L))
            }
        }.buffer(capacity = 64, onBufferOverflow = BufferOverflow.DROP_OLDEST)
    }
}

private val huyaDanmakuJson = Json { ignoreUnknownKeys = true }

private fun defaultDanmakuWsHttpClient(): OkHttpClient = OkHttpClient.Builder()
    .connectTimeout(10, TimeUnit.SECONDS)
    .readTimeout(0, TimeUnit.MILLISECONDS)
    .pingInterval(30, TimeUnit.SECONDS)
    .followRedirects(false)
    .build()

private suspend fun fetchHuyaDanmakuUid(
    client: OkHttpClient,
    roomId: String,
): Long = withContext(Dispatchers.IO) {
    val clean = roomId.trim()
    if (!clean.matches(Regex("[0-9]{1,20}"))) return@withContext 0L
    val request = Request.Builder()
        .url("https://mp.huya.com/cache.php?m=Live&do=profileRoom&roomid=$clean")
        .header("User-Agent", DEVICE_LIVE_AGENT)
        .header("Referer", "https://www.huya.com/$clean")
        .get()
        .build()
    try {
        client.newBuilder().callTimeout(10, TimeUnit.SECONDS).build().readLiveResponse(request) { response ->
            if (!response.isSuccessful) return@readLiveResponse 0L
            val root = huyaDanmakuJson.parseToJsonElement(response.readLiveMetadata()) as? JsonObject
            val data = root?.get("data") as? JsonObject
            val liveData = data?.get("liveData") as? JsonObject
            (liveData?.get("uid") as? JsonPrimitive)?.contentOrNull?.trim()?.toLongOrNull() ?: 0L
        }
    } catch (_: java.io.IOException) {
        0L
    } catch (_: IllegalArgumentException) {
        0L
    }
}

/** 虎牙弹幕客户端：直连 `mp.huya.com` 获取主播 UID，再直连 `wss://cdnws.api.huya.com/` 接收 Tars 弹幕。 */
class HuyaDanmakuClient(
    private val client: OkHttpClient = defaultDanmakuWsHttpClient(),
) : LiveDanmakuClient {
    private val nextId = AtomicLong(1L)

    override fun supports(site: String): Boolean = site.equals("huya", ignoreCase = true)

    override fun observeRoom(site: String, roomId: String): Flow<LiveDanmakuMessage> {
        val cleanRoomId = roomId.trim()
        if (!supports(site) || cleanRoomId.isEmpty()) return emptyFlow()
        return channelFlow {
            var cachedUid = 0L
            var attempt = 0
            while (currentCoroutineContext().isActive) {
                if (cachedUid <= 0L) {
                    cachedUid = fetchHuyaDanmakuUid(client, cleanRoomId)
                }
                if (cachedUid <= 0L) {
                    attempt++
                    delay((1_500L * attempt.coerceAtMost(4)).coerceAtMost(6_000L))
                    continue
                }
                val uid = cachedUid
                val disconnected = CompletableDeferred<Unit>()
                var heartbeatJob: Job? = null
                val request = Request.Builder()
                    .url("wss://cdnws.api.huya.com/")
                    .header("User-Agent", DEVICE_LIVE_AGENT)
                    .build()
                val socket = client.newWebSocket(
                    request,
                    object : WebSocketListener() {
                        override fun onOpen(webSocket: WebSocket, response: Response) {
                            attempt = 0
                            webSocket.send(encodeHuyaRegisterGroup(uid).toByteString())
                            heartbeatJob?.cancel()
                            heartbeatJob = launch(Dispatchers.IO) {
                                while (isActive) {
                                    delay(HUYA_HEARTBEAT_INTERVAL_MS)
                                    if (!webSocket.send(encodeHuyaHeartbeat().toByteString())) break
                                }
                            }
                        }

                        override fun onMessage(webSocket: WebSocket, bytes: ByteString) {
                            val msg = parseHuyaDanmakuFrame(bytes.toByteArray(), nextId.getAndIncrement())
                            if (msg != null) trySend(msg)
                        }

                        override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                            disconnected.complete(Unit)
                        }

                        override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                            disconnected.complete(Unit)
                        }

                        override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                            disconnected.complete(Unit)
                        }
                    },
                )
                try {
                    disconnected.await()
                } finally {
                    heartbeatJob?.cancel()
                    socket.cancel()
                }
                if (!currentCoroutineContext().isActive) break
                attempt++
                delay((1_500L * attempt.coerceAtMost(4)).coerceAtMost(6_000L))
            }
        }.buffer(capacity = 64, onBufferOverflow = BufferOverflow.DROP_OLDEST)
    }

    private companion object {
        const val HUYA_HEARTBEAT_INTERVAL_MS = 60_000L
    }
}
