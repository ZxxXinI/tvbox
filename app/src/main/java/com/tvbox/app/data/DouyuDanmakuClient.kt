package com.tvbox.app.data

import com.tvbox.app.domain.LiveDanmakuClient
import com.tvbox.app.domain.LiveDanmakuMessage
import com.tvbox.app.domain.decodeDouyuPackets
import com.tvbox.app.domain.encodeDouyuPacket
import com.tvbox.app.domain.parseDouyuChatMessage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.buffer
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import okhttp3.ConnectionSpec
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import okio.ByteString
import okio.ByteString.Companion.toByteString
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicLong

/**
 * 斗鱼直播弹幕客户端：直连 `wss://danmuproxy.douyu.com:8501..8506`，免登录接收实时 `chatmsg`。
 * 斗鱼弹幕服务器协商 TLSv1.2 (AES256-GCM-SHA384)，需启用 COMPATIBLE_TLS。
 */
class DouyuDanmakuClient(
    private val client: OkHttpClient = defaultDouyuDanmakuHttpClient(),
) : LiveDanmakuClient {
    private val nextId = AtomicLong(1L)

    override fun supports(site: String): Boolean = site.equals(DOUYU_SITE_ID, ignoreCase = true)

    override fun observeRoom(site: String, roomId: String): Flow<LiveDanmakuMessage> {
        val cleanRoomId = roomId.trim()
        if (!supports(site) || cleanRoomId.isEmpty()) return emptyFlow()
        return channelFlow {
            var attempt = 0
            while (currentCoroutineContext().isActive) {
                val port = DOUYU_WSS_PORTS[attempt % DOUYU_WSS_PORTS.size]
                val disconnected = CompletableDeferred<Unit>()
                var heartbeatJob: kotlinx.coroutines.Job? = null
                val request = Request.Builder()
                    .url("wss://danmuproxy.douyu.com:$port/")
                    .build()
                val socket = client.newWebSocket(
                    request,
                    object : WebSocketListener() {
                        override fun onOpen(webSocket: WebSocket, response: Response) {
                            attempt = 0
                            webSocket.send(encodeDouyuPacket("type@=loginreq/roomid@=$cleanRoomId/").toByteString())
                            webSocket.send(encodeDouyuPacket("type@=joingroup/rid@=$cleanRoomId/gid@=-9999/").toByteString())
                            heartbeatJob?.cancel()
                            heartbeatJob = launch(Dispatchers.IO) {
                                while (isActive) {
                                    delay(HEARTBEAT_INTERVAL_MS)
                                    if (!webSocket.send(encodeDouyuPacket("type@=mrkl/").toByteString())) {
                                        break
                                    }
                                }
                            }
                        }

                        override fun onMessage(webSocket: WebSocket, bytes: ByteString) {
                            decodeDouyuPackets(bytes.toByteArray()).forEach { body ->
                                val msg = parseDouyuChatMessage(body, nextId.getAndIncrement())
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
                } catch (cancelled: CancellationException) {
                    heartbeatJob?.cancel()
                    socket.close(1000, "closed")
                    throw cancelled
                } finally {
                    heartbeatJob?.cancel()
                    socket.cancel()
                }
                if (!currentCoroutineContext().isActive) break
                attempt++
                val backoffMs = (RECONNECT_BASE_DELAY_MS * attempt.coerceAtMost(4)).coerceAtMost(RECONNECT_MAX_DELAY_MS)
                delay(backoffMs)
            }
        }.buffer(capacity = 64, onBufferOverflow = BufferOverflow.DROP_OLDEST)
    }

    private companion object {
        const val DOUYU_SITE_ID = "douyu"
        val DOUYU_WSS_PORTS = intArrayOf(8506, 8505, 8504, 8503, 8502, 8501)
        const val HEARTBEAT_INTERVAL_MS = 45_000L
        const val RECONNECT_BASE_DELAY_MS = 1_500L
        const val RECONNECT_MAX_DELAY_MS = 6_000L
    }
}

private fun defaultDouyuDanmakuHttpClient(): OkHttpClient = OkHttpClient.Builder()
    .connectionSpecs(listOf(ConnectionSpec.COMPATIBLE_TLS, ConnectionSpec.MODERN_TLS))
    .connectTimeout(10, TimeUnit.SECONDS)
    .readTimeout(0, TimeUnit.MILLISECONDS) // WebSocket 长连接不设读超时
    .build()
