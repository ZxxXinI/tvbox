package com.tvbox.app.domain

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.charset.StandardCharsets
import java.util.zip.Inflater

private val danmakuJson = Json { ignoreUnknownKeys = true }

// ============================ Bilibili ============================

internal const val BILIBILI_OP_HEARTBEAT = 2
internal const val BILIBILI_OP_MESSAGE = 5
internal const val BILIBILI_OP_AUTH = 7

internal fun encodeBilibiliPacket(operation: Int, body: ByteArray): ByteArray {
    val totalLength = 16 + body.size
    return ByteBuffer.allocate(totalLength).order(ByteOrder.BIG_ENDIAN).apply {
        putInt(totalLength)
        putShort(16)
        putShort(1)
        putInt(operation)
        putInt(1)
        put(body)
    }.array()
}

internal fun encodeBilibiliAuthBody(
    roomId: Long,
    uid: Long,
    buvid: String,
    token: String,
): ByteArray {
    val obj = buildJsonObject {
        put("uid", uid)
        put("roomid", roomId)
        put("protover", 2) // 2 = zlib，Android 内置 Inflater 直接解压，无需第三方库
        if (buvid.isNotBlank()) put("buvid", buvid)
        put("platform", "web")
        put("type", 2)
        if (token.isNotBlank()) put("key", token)
    }
    return obj.toString().toByteArray(StandardCharsets.UTF_8)
}

internal fun decodeBilibiliPackets(bytes: ByteArray): List<String> {
    if (bytes.size !in 16..MAX_INFLATED_BYTES) return emptyList()
    val result = mutableListOf<String>()
    decodeBilibiliPacketsInto(bytes, result, depth = 0)
    return result
}

private fun decodeBilibiliPacketsInto(bytes: ByteArray, out: MutableList<String>, depth: Int) {
    if (depth > 3 || bytes.size < 16) return
    val buffer = ByteBuffer.wrap(bytes).order(ByteOrder.BIG_ENDIAN)
    var offset = 0
    while (offset + 16 <= bytes.size && out.size < 256) {
        val packetLen = buffer.getInt(offset)
        val headerLen = buffer.getShort(offset + 4).toInt() and 0xFFFF
        val version = buffer.getShort(offset + 6).toInt() and 0xFFFF
        val operation = buffer.getInt(offset + 8)
        if (packetLen < headerLen || headerLen < 16 || packetLen > bytes.size - offset) break
        val bodyStart = offset + headerLen
        val bodyLen = packetLen - headerLen
        offset += packetLen
        if (bodyLen <= 0) continue
        when {
            version == 2 -> {
                val inflated = inflateZlib(bytes, bodyStart, bodyLen) ?: continue
                decodeBilibiliPacketsInto(inflated, out, depth + 1)
            }
            operation == BILIBILI_OP_MESSAGE && version == 0 -> {
                out += String(bytes, bodyStart, bodyLen, StandardCharsets.UTF_8)
            }
        }
    }
}

private fun inflateZlib(input: ByteArray, offset: Int, length: Int): ByteArray? {
    val inflater = Inflater()
    return try {
        inflater.setInput(input, offset, length)
        val output = ByteArrayOutputStream(minOf(length, 16_384))
        val buf = ByteArray(4096)
        var total = 0
        while (!inflater.finished() && total < MAX_INFLATED_BYTES) {
            val count = inflater.inflate(buf)
            if (count == 0) {
                break
            } else {
                output.write(buf, 0, count)
                total += count
            }
        }
        if (inflater.finished() && total <= MAX_INFLATED_BYTES) output.toByteArray() else null
    } catch (_: Exception) {
        null
    } finally {
        inflater.end()
    }
}

internal fun parseBilibiliDanmuMessage(jsonText: String, id: Long): LiveDanmakuMessage? {
    if (!jsonText.contains("DANMU_MSG")) return null
    val root = runCatching { danmakuJson.parseToJsonElement(jsonText).jsonObject }.getOrNull() ?: return null
    val cmd = root["cmd"]?.jsonPrimitive?.contentOrNull.orEmpty()
    if (!cmd.startsWith("DANMU_MSG")) return null
    val info = root["info"] as? JsonArray ?: return null
    val text = info.getOrNull(1)?.jsonPrimitive?.contentOrNull
        ?.replace('\r', ' ')
        ?.replace('\n', ' ')
        ?.trim()
        .orEmpty()
    if (text.isBlank()) return null
    val sender = (info.getOrNull(2) as? JsonArray)?.getOrNull(1)?.jsonPrimitive?.contentOrNull.orEmpty().trim()
    val rawColor = (info.getOrNull(0) as? JsonArray)?.getOrNull(3)?.jsonPrimitive?.intOrNull
    val colorRgb = rawColor?.takeIf { it > 0 }?.and(0xFFFFFF) ?: DEFAULT_DANMAKU_COLOR_RGB
    return LiveDanmakuMessage(id = id, text = text, sender = sender, colorRgb = colorRgb)
}

private const val MAX_INFLATED_BYTES = 2 * 1024 * 1024

// ============================ Huya (Tars) ============================

private const val HUYA_CMD_PUSH_MSG = 7
private const val HUYA_CMD_REGISTER_GROUP = 16
private const val HUYA_CMD_HEARTBEAT = 18
private const val HUYA_URI_MESSAGE_NOTICE = 1400L

internal fun encodeHuyaRegisterGroup(presenterUid: Long): ByteArray {
    val reg = ByteArrayOutputStream().apply {
        writeTarsStringList(0, listOf("live:$presenterUid", "chat:$presenterUid"))
    }.toByteArray()
    return ByteArrayOutputStream().apply {
        writeTarsInt(0, HUYA_CMD_REGISTER_GROUP.toLong())
        writeTarsBytes(1, reg)
    }.toByteArray()
}

internal fun encodeHuyaHeartbeat(): ByteArray = ByteArrayOutputStream().apply {
    writeTarsInt(0, HUYA_CMD_HEARTBEAT.toLong())
    writeTarsBytes(1, ByteArray(0))
}.toByteArray()

internal fun parseHuyaDanmakuFrame(bytes: ByteArray, id: Long): LiveDanmakuMessage? {
    if (bytes.isEmpty()) return null
    val top = runCatching { parseTarsStruct(bytes) }.getOrNull() ?: return null
    val cmdType = (top[0] as? Number)?.toInt() ?: return null
    if (cmdType != HUYA_CMD_PUSH_MSG) return null
    val pushBytes = top[1] as? ByteArray ?: return null
    val push = runCatching { parseTarsStruct(pushBytes) }.getOrNull() ?: return null
    val uri = (push[1] as? Number)?.toLong() ?: return null
    if (uri != HUYA_URI_MESSAGE_NOTICE) return null
    val noticeBytes = push[2] as? ByteArray ?: return null
    val notice = runCatching { parseTarsStruct(noticeBytes) }.getOrNull() ?: return null
    val text = (notice[3] as? String)
        ?.replace('\r', ' ')
        ?.replace('\n', ' ')
        ?.trim()
        .orEmpty()
    if (text.isBlank()) return null
    @Suppress("UNCHECKED_CAST")
    val userInfo = notice[0] as? Map<Int, Any?>
    val sender = (userInfo?.get(2) as? String).orEmpty().trim()
    @Suppress("UNCHECKED_CAST")
    val formatInfo = notice[6] as? Map<Int, Any?>
    val rawColor = (formatInfo?.get(0) as? Number)?.toInt() ?: -1
    val colorRgb = if (rawColor > 0) rawColor and 0xFFFFFF else DEFAULT_DANMAKU_COLOR_RGB
    return LiveDanmakuMessage(id = id, text = text, sender = sender, colorRgb = colorRgb)
}

private fun ByteArrayOutputStream.writeTarsHead(tag: Int, type: Int) {
    if (tag < 15) {
        write((tag shl 4) or (type and 0x0F))
    } else {
        write(0xF0 or (type and 0x0F))
        write(tag and 0xFF)
    }
}

private fun ByteArrayOutputStream.writeTarsInt(tag: Int, value: Long) {
    when {
        value == 0L -> writeTarsHead(tag, 12)
        value in Byte.MIN_VALUE..Byte.MAX_VALUE -> {
            writeTarsHead(tag, 0)
            write(value.toInt() and 0xFF)
        }
        value in Short.MIN_VALUE..Short.MAX_VALUE -> {
            writeTarsHead(tag, 1)
            write(((value.toInt() shr 8) and 0xFF))
            write(value.toInt() and 0xFF)
        }
        value in Int.MIN_VALUE..Int.MAX_VALUE -> {
            writeTarsHead(tag, 2)
            val v = value.toInt()
            write((v ushr 24) and 0xFF)
            write((v ushr 16) and 0xFF)
            write((v ushr 8) and 0xFF)
            write(v and 0xFF)
        }
        else -> {
            writeTarsHead(tag, 3)
            for (shift in 56 downTo 0 step 8) {
                write(((value ushr shift) and 0xFF).toInt())
            }
        }
    }
}

private fun ByteArrayOutputStream.writeTarsString(tag: Int, value: String) {
    val bytes = value.toByteArray(StandardCharsets.UTF_8)
    if (bytes.size < 256) {
        writeTarsHead(tag, 6)
        write(bytes.size)
    } else {
        writeTarsHead(tag, 7)
        val n = bytes.size
        write((n ushr 24) and 0xFF)
        write((n ushr 16) and 0xFF)
        write((n ushr 8) and 0xFF)
        write(n and 0xFF)
    }
    write(bytes)
}

private fun ByteArrayOutputStream.writeTarsBytes(tag: Int, bytes: ByteArray) {
    writeTarsHead(tag, 13)
    write(0) // SimpleList element type = byte(0)
    writeTarsInt(0, bytes.size.toLong())
    write(bytes)
}

private fun ByteArrayOutputStream.writeTarsStringList(tag: Int, items: List<String>) {
    writeTarsHead(tag, 9)
    writeTarsInt(0, items.size.toLong())
    items.forEach { writeTarsString(0, it) }
}

private class TarsReader(private val data: ByteArray) {
    var pos: Int = 0

    fun hasRemaining(): Boolean = pos < data.size

    fun readHead(): Pair<Int, Int> {
        val b = data[pos++].toInt() and 0xFF
        val type = b and 0x0F
        var tag = (b ushr 4) and 0x0F
        if (tag == 15) {
            tag = data[pos++].toInt() and 0xFF
        }
        return tag to type
    }

    fun readInt(type: Int): Long = when (type) {
        12 -> 0L
        0 -> data[pos++].toLong()
        1 -> {
            val v = ((data[pos].toInt() and 0xFF) shl 8) or (data[pos + 1].toInt() and 0xFF)
            pos += 2
            v.toShort().toLong()
        }
        2 -> {
            val v = ByteBuffer.wrap(data, pos, 4).order(ByteOrder.BIG_ENDIAN).int
            pos += 4
            v.toLong()
        }
        3 -> {
            val v = ByteBuffer.wrap(data, pos, 8).order(ByteOrder.BIG_ENDIAN).long
            pos += 8
            v
        }
        else -> throw IllegalArgumentException("Unexpected Tars int type=$type")
    }

    fun readStruct(depth: Int = 0): Map<Int, Any?> {
        require(depth <= 16)
        val fields = LinkedHashMap<Int, Any?>()
        while (hasRemaining()) {
            val (tag, type) = readHead()
            if (type == 11) break
            when (type) {
                0, 1, 2, 3, 12 -> fields[tag] = readInt(type)
                6 -> {
                    val n = data[pos++].toInt() and 0xFF
                    fields[tag] = String(data, pos, n, StandardCharsets.UTF_8)
                    pos += n
                }
                7 -> {
                    val n = ByteBuffer.wrap(data, pos, 4).order(ByteOrder.BIG_ENDIAN).int
                    pos += 4
                    fields[tag] = String(data, pos, n, StandardCharsets.UTF_8)
                    pos += n
                }
                13 -> {
                    pos++ // element type
                    val (_, lenType) = readHead()
                    val n = readLength(lenType)
                    fields[tag] = data.copyOfRange(pos, pos + n)
                    pos += n
                }
                10 -> fields[tag] = readStruct(depth + 1)
                else -> skipField(type, depth + 1)
            }
        }
        return fields
    }

    private fun readLength(type: Int): Int =
        readInt(type).also { require(it in 0L..(data.size - pos).toLong()) }.toInt()

    private fun skipField(type: Int, depth: Int) {
        require(depth <= 16)
        when (type) {
            0 -> pos += 1
            1 -> pos += 2
            2, 4 -> pos += 4
            3, 5 -> pos += 8
            6 -> pos += 1 + (data[pos].toInt() and 0xFF)
            7 -> {
                val n = ByteBuffer.wrap(data, pos, 4).order(ByteOrder.BIG_ENDIAN).int
                pos += 4
                require(n in 0..(data.size - pos))
                pos += n
            }
            8 -> {
                val (_, lenType) = readHead()
                val n = readLength(lenType)
                repeat(n * 2) {
                    val (_, et) = readHead()
                    skipField(et, depth + 1)
                }
            }
            9 -> {
                val (_, lenType) = readHead()
                val n = readLength(lenType)
                repeat(n) {
                    val (_, et) = readHead()
                    skipField(et, depth + 1)
                }
            }
            10 -> {
                while (hasRemaining()) {
                    val (_, t) = readHead()
                    if (t == 11) break
                    skipField(t, depth + 1)
                }
            }
            11, 12 -> Unit
            13 -> {
                pos++
                val (_, lenType) = readHead()
                val n = readLength(lenType)
                pos += n
            }
            else -> pos = data.size
        }
    }
}

private fun parseTarsStruct(bytes: ByteArray): Map<Int, Any?> = TarsReader(bytes).readStruct()
