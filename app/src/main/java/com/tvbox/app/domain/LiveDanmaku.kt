package com.tvbox.app.domain

import kotlinx.coroutines.flow.Flow
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.charset.StandardCharsets

data class LiveDanmakuMessage(
    val id: Long,
    val text: String,
    val sender: String = "",
    val colorRgb: Int = DEFAULT_DANMAKU_COLOR_RGB,
)

interface LiveDanmakuClient {
    fun supports(site: String): Boolean
    fun observeRoom(site: String, roomId: String): Flow<LiveDanmakuMessage>
}

const val DEFAULT_DANMAKU_COLOR_RGB = 0xFFFFFF
private const val DOUYU_CLIENT_TO_SERVER_TYPE: Short = 689
private const val DOUYU_HEADER_SIZE = 12
private const val DOUYU_MAX_PACKET_LENGTH = 256 * 1024

/** 编码斗鱼弹幕协议帧：[4B 长度][4B 长度][2B 消息类型 689][2B 保留 0][UTF-8 STT + 0x00]。 */
internal fun encodeDouyuPacket(body: String): ByteArray {
    val payload = body.toByteArray(StandardCharsets.UTF_8)
    val packetLength = payload.size + 1 + 8
    val buffer = ByteBuffer.allocate(4 + packetLength).order(ByteOrder.LITTLE_ENDIAN)
    buffer.putInt(packetLength)
    buffer.putInt(packetLength)
    buffer.putShort(DOUYU_CLIENT_TO_SERVER_TYPE)
    buffer.putShort(0)
    buffer.put(payload)
    buffer.put(0)
    return buffer.array()
}

/** 解码单个 WebSocket 二进制帧中可能粘在一起的多条斗鱼弹幕协议包。 */
internal fun decodeDouyuPackets(bytes: ByteArray): List<String> {
    if (bytes.size < DOUYU_HEADER_SIZE) return emptyList()
    val buffer = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
    val result = mutableListOf<String>()
    var offset = 0
    while (offset + DOUYU_HEADER_SIZE <= bytes.size) {
        val packetLength = buffer.getInt(offset)
        if (packetLength < 9 || packetLength > DOUYU_MAX_PACKET_LENGTH) break
        val frameEnd = offset + 4 + packetLength
        if (frameEnd > bytes.size) break
        val bodyStart = offset + DOUYU_HEADER_SIZE
        var bodyEnd = frameEnd
        while (bodyEnd > bodyStart && bytes[bodyEnd - 1] == 0.toByte()) {
            bodyEnd--
        }
        if (bodyEnd > bodyStart) {
            result += String(bytes, bodyStart, bodyEnd - bodyStart, StandardCharsets.UTF_8)
        }
        offset = frameEnd
    }
    return result
}

/** 解析斗鱼 STT 键值串，并按协议反转义 @S → /、@A → @。 */
internal fun parseDouyuStt(body: String): Map<String, String> {
    if (body.isBlank()) return emptyMap()
    val map = LinkedHashMap<String, String>()
    body.split('/').forEach { entry ->
        val sep = entry.indexOf("@=")
        if (sep > 0) {
            val key = entry.substring(0, sep).unescapeDouyuStt()
            val value = entry.substring(sep + 2).unescapeDouyuStt()
            map[key] = value
        }
    }
    return map
}

private fun String.unescapeDouyuStt(): String =
    replace("@S", "/").replace("@A", "@")

/** 将斗鱼 `type@=chatmsg` 文本转为弹幕模型；非聊天消息或空内容返回 null。 */
internal fun parseDouyuChatMessage(body: String, id: Long): LiveDanmakuMessage? {
    if (!body.contains("type@=chatmsg/")) return null
    val fields = parseDouyuStt(body)
    if (fields["type"] != "chatmsg") return null
    val text = fields["txt"]
        ?.replace('\r', ' ')
        ?.replace('\n', ' ')
        ?.trim()
        .orEmpty()
    if (text.isBlank()) return null
    return LiveDanmakuMessage(
        id = id,
        text = text,
        sender = fields["nn"].orEmpty().trim(),
        colorRgb = douyuDanmakuColorRgb(fields["col"]),
    )
}

internal fun douyuDanmakuColorRgb(code: String?): Int = when (code?.trim()) {
    "1" -> 0xFF5555 // 红
    "2" -> 0x4DA6FF // 蓝
    "3" -> 0x7AE2BA // 绿
    "4" -> 0xFF9F43 // 橙
    "5" -> 0xC084FC // 紫
    "6" -> 0xFF79C6 // 粉
    else -> DEFAULT_DANMAKU_COLOR_RGB
}
