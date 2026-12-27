package com.tvbox.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DouyuDanmakuProtocolTest {
    @Test
    fun encodeAndDecodeMultipleConcatenatedPackets() {
        val first = "type@=loginreq/roomid@=9999/"
        val second = "type@=chatmsg/nn@=小明/txt@=666/col@=3/"
        val combined = encodeDouyuPacket(first) + encodeDouyuPacket(second)

        val decoded = decodeDouyuPackets(combined)
        assertEquals(listOf(first, second), decoded)
    }

    @Test
    fun parseSttUnescapesSlashAndAtSign() {
        val raw = "type@=chatmsg/nn@=user@A1/txt@=a@Sb@Ac/col@=5/"
        val message = parseDouyuChatMessage(raw, id = 42L)

        assertEquals(
            LiveDanmakuMessage(
                id = 42L,
                text = "a/b@c",
                sender = "user@1",
                colorRgb = 0xC084FC,
            ),
            message,
        )
    }

    @Test
    fun ignoresNonChatMessagesAndBlankTexts() {
        assertNull(parseDouyuChatMessage("type@=uenter/nn@=路人/", id = 1L))
        assertNull(parseDouyuChatMessage("type@=chatmsg/nn@=路人/txt@=   /", id = 2L))
    }

    @Test
    fun fallsBackToWhiteForUnknownColorCode() {
        val message = parseDouyuChatMessage("type@=chatmsg/nn@=测试/txt@=来了/", id = 3L)
        assertEquals(DEFAULT_DANMAKU_COLOR_RGB, message?.colorRgb)
    }
}
