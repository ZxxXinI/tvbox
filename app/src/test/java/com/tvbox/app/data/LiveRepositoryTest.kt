package com.tvbox.app.data

import com.sun.net.httpserver.HttpServer
import com.tvbox.app.domain.CustomTvSource
import com.tvbox.app.domain.TvSourceSettings
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException
import java.net.InetSocketAddress
import java.util.concurrent.atomic.AtomicInteger

class LiveRepositoryTest {
    @Test
    fun disablingDefaultsSkipsTheirRequestAndKeepsOnlySelectedGroups() = runBlocking {
        val defaultRequests = AtomicInteger()
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/default") { exchange ->
            defaultRequests.incrementAndGet()
            val bytes = "本地,#genre#\n默认频道,https://example.test/default.m3u8".toByteArray()
            exchange.sendResponseHeaders(200, bytes.size.toLong())
            exchange.responseBody.use { it.write(bytes) }
        }
        server.createContext("/playlist") { exchange ->
            val bytes = MIXED_PLAYLIST.toByteArray()
            exchange.sendResponseHeaders(200, bytes.size.toLong())
            exchange.responseBody.use { it.write(bytes) }
        }
        server.createContext("/missing") { exchange -> exchange.sendResponseHeaders(404, -1); exchange.close() }
        server.start()
        try {
            val base = "http://127.0.0.1:${server.address.port}"
            val repository = DefaultLiveRepository(listOf("$base/default"))
            assertEquals(emptyList<String>(), repository.getChannels(TvSourceSettings(false)).map { it.name })
            val preferred = CustomTvSource("one", "订阅", "$base/playlist?token=sample", setOf("央视"), 1)
            val missing = preferred.copy(id = "two", subscriptionUrl = "$base/missing")
            val onlyCustom = TvSourceSettings(false, listOf(preferred, missing))
            assertEquals(listOf("CCTV-6 电影"), repository.getChannels(onlyCustom).map { it.name })
            assertEquals(0, defaultRequests.get())
            assertEquals(
                listOf("默认频道", "CCTV-6 电影"),
                repository.getChannels(onlyCustom.copy(useDefaultSources = true)).map { it.name },
            )
            assertEquals(1, defaultRequests.get())
        } finally {
            server.stop(0)
        }
    }

    @Test
    fun localImportHandlesBomAndCanBeRestoredWithoutTheOriginalFile() = runBlocking {
        val channels = readLocalTvPlaylist { ("\uFEFF" + MIXED_PLAYLIST).toByteArray().inputStream() }
        assertEquals(listOf("央视", "电影"), channels.map { it.groupName })
        val source = CustomTvSource("local", "本地", null, setOf("央视"), 1, listOf(channels.first()))
        val original = TvSourceSettings(false, listOf(source))
        val restored = Json.decodeFromString<TvSourceSettings>(Json.encodeToString(original))
        assertEquals(original, restored)
        assertEquals(listOf("CCTV-6 电影"), DefaultLiveRepository().getChannels(restored).map { it.name })
        assertEquals(TvSourceSettings(), Json.decodeFromString<TvSourceSettings>("{}"))
    }

    @Test
    fun rejectsSingleChannelHlsAndInvalidEncoding() = runBlocking {
        val hls = "#EXTM3U\n#EXT-X-TARGETDURATION:8\n#EXTINF:8.0,\nhttps://example.test/segment.ts"
        val failure = runCatching { readLocalTvPlaylist { hls.byteInputStream() } }.exceptionOrNull()
        assertTrue(failure is IOException && failure.message.orEmpty().contains("HLS"))
        val invalidUtf8 = byteArrayOf(0xc3.toByte(), 0x28)
        val encodingError = runCatching { readLocalTvPlaylist { invalidUtf8.inputStream() } }.exceptionOrNull()
        assertTrue(encodingError is IOException && encodingError.message.orEmpty().contains("UTF-8"))
    }

    private companion object {
        val MIXED_PLAYLIST = """
            #EXTM3U
            #EXTINF:-1 group-title="央视",CCTV-6 电影
            https://example.test/channel.m3u8
            #EXTINF:-1 group-title="电影",示例电影
            https://example.test/movie.mp4
        """.trimIndent()
    }
}
