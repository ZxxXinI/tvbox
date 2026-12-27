package com.tvbox.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.charset.StandardCharsets
import java.util.zip.Deflater

class BilibiliHuyaDanmakuProtocolTest {
    @Test
    fun decodesZlibCompressedBilibiliDanmuMsg() {
        val rawJson = """{"cmd":"DANMU_MSG","info":[[0,1,25,16711680],"666真秀",[123,"小明"]]}"""
        val innerPacket = ByteBuffer.allocate(16 + rawJson.toByteArray().size).order(ByteOrder.BIG_ENDIAN).apply {
            val payload = rawJson.toByteArray(StandardCharsets.UTF_8)
            putInt(16 + payload.size)
            putShort(16)
            putShort(0) // ver=0 raw json
            putInt(BILIBILI_OP_MESSAGE)
            putInt(1)
            put(payload)
        }.array()

        val compressed = deflateZlib(innerPacket)
        val outerPacket = ByteBuffer.allocate(16 + compressed.size).order(ByteOrder.BIG_ENDIAN).apply {
            putInt(16 + compressed.size)
            putShort(16)
            putShort(2) // ver=2 zlib
            putInt(BILIBILI_OP_MESSAGE)
            putInt(1)
            put(compressed)
        }.array()

        val decoded = decodeBilibiliPackets(outerPacket)
        assertEquals(listOf(rawJson), decoded)
        assertEquals(
            LiveDanmakuMessage(id = 7L, text = "666真秀", sender = "小明", colorRgb = 0xFF0000),
            parseBilibiliDanmuMessage(decoded.first(), id = 7L),
        )
    }

    @Test
    fun ignoresNonDanmuBilibiliCommands() {
        assertNull(parseBilibiliDanmuMessage("""{"cmd":"INTERACT_WORD","data":{}}""", id = 1L))
    }

    @Test
    fun encodesHuyaRegisterGroupAndDecodesMessageNotice() {
        val register = encodeHuyaRegisterGroup(1346609715L)
        assertTrue(register.isNotEmpty())

        // 构造一个 Tars WebSocketCommand(7, WSPushMessage(uri=1400, MessageNotice(user=nick, text="加油", color=0x00FF00)))
        val userStruct = tarsStruct(
            tarsString(2, "小虎牙"),
        )
        val formatStruct = tarsStruct(
            tarsInt32(0, 0x00FF00),
        )
        val noticeBody = concat(
            tarsHead(0, 10), userStruct,
            tarsString(3, "加油"),
            tarsHead(6, 10), formatStruct,
        )
        val pushBody = concat(
            tarsInt32(1, 1400),
            tarsBytes(2, noticeBody),
        )
        val wsFrame = concat(
            tarsInt32(0, 7),
            tarsBytes(1, pushBody),
        )

        val msg = parseHuyaDanmakuFrame(wsFrame, id = 9L)
        assertEquals(
            LiveDanmakuMessage(id = 9L, text = "加油", sender = "小虎牙", colorRgb = 0x00FF00),
            msg,
        )
    }

    private fun deflateZlib(input: ByteArray): ByteArray {
        val deflater = Deflater()
        deflater.setInput(input)
        deflater.finish()
        val out = ByteArrayOutputStream()
        val buf = ByteArray(1024)
        while (!deflater.finished()) {
            val count = deflater.deflate(buf)
            out.write(buf, 0, count)
        }
        deflater.end()
        return out.toByteArray()
    }

    private fun concat(vararg parts: ByteArray): ByteArray {
        val out = ByteArrayOutputStream()
        parts.forEach(out::write)
        return out.toByteArray()
    }

    private fun tarsHead(tag: Int, type: Int): ByteArray = byteArrayOf(((tag shl 4) or type).toByte())

    private fun tarsStruct(vararg parts: ByteArray): ByteArray = concat(*parts, byteArrayOf(0x0B))

    private fun tarsInt32(tag: Int, value: Int): ByteArray =
        ByteBuffer.allocate(5).order(ByteOrder.BIG_ENDIAN).put(((tag shl 4) or 2).toByte()).putInt(value).array()

    private fun tarsString(tag: Int, value: String): ByteArray {
        val bytes = value.toByteArray(StandardCharsets.UTF_8)
        return concat(tarsHead(tag, 6), byteArrayOf(bytes.size.toByte()), bytes)
    }

    private fun tarsBytes(tag: Int, value: ByteArray): ByteArray =
        concat(tarsHead(tag, 13), byteArrayOf(0), tarsInt32(0, value.size), value)
}
