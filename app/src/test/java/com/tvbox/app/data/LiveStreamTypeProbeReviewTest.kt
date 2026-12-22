package com.tvbox.app.data

import androidx.media3.common.MimeTypes
import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.InetSocketAddress
import java.net.URL
import java.util.concurrent.atomic.AtomicInteger
import kotlin.system.measureTimeMillis

class LiveStreamTypeProbeReviewTest {
    @Test
    fun headReadsRedirectWithoutUsingTheOnlyPlaylistGet() = runBlocking {
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        val manifestGets = AtomicInteger()
        server.createContext("/entry") { exchange ->
            check(exchange.requestHeaders.getFirst("X-Line") == "fixture")
            exchange.responseHeaders.add("Location", "/once.m3u8")
            exchange.sendResponseHeaders(302, -1)
            exchange.close()
        }
        server.createContext("/once.m3u8") { exchange ->
            if (exchange.requestMethod == "HEAD") {
                exchange.sendResponseHeaders(200, -1)
            } else {
                val first = manifestGets.incrementAndGet() == 1
                val body = "#EXTM3U\n#EXT-X-VERSION:3\n".toByteArray()
                exchange.sendResponseHeaders(if (first) 200 else 410, body.size.toLong())
                exchange.responseBody.use { it.write(body) }
            }
            exchange.close()
        }
        server.start()
        try {
            val original = "http://127.0.0.1:${server.address.port}/entry"
            val resolved = LiveStreamTypeProbe.resolve(original, mapOf("X-Line" to "fixture"))
            assertEquals(original, resolved.url)
            assertEquals(MimeTypes.APPLICATION_M3U8, resolved.mimeType)
            assertEquals(0, manifestGets.get())
            val http = URL(resolved.url).openConnection() as java.net.HttpURLConnection
            http.setRequestProperty("X-Line", "fixture")
            try { assertEquals(200, http.responseCode) } finally { http.disconnect() }
            assertEquals(1, manifestGets.get())
        } finally { server.stop(0) }
    }

    @Test
    fun usesRemainingBudgetAndCanCancelAnInFlightRequest() = runBlocking {
        val accepted = CompletableDeferred<Unit>()
        val attempts = AtomicInteger()
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        val pool = java.util.concurrent.Executors.newCachedThreadPool()
        server.executor = pool
        server.createContext("/stall") { exchange ->
            attempts.incrementAndGet()
            accepted.complete(Unit)
            try { Thread.sleep(4_000) } finally { exchange.close() }
        }
        server.start()
        try {
            val url = "http://127.0.0.1:${server.address.port}/stall"
            val elapsed = measureTimeMillis {
                assertEquals(ResolvedLiveStream(url, null), LiveStreamTypeProbe.resolve(url, budgetMs = 350))
            }
            assertTrue("Short probe used $elapsed ms", elapsed < 1_500)
            val cancellation = measureTimeMillis {
                val job = launch { LiveStreamTypeProbe.resolve(url) }
                withTimeout(1_000) {
                    accepted.await()
                    while (attempts.get() < 2) kotlinx.coroutines.delay(10)
                }
                job.cancelAndJoin()
            }
            assertTrue("Cancellation took $cancellation ms", cancellation < 1_500)
            assertEquals(2, attempts.get())
        } finally { server.stop(0); pool.shutdownNow() }
    }

    @Test
    fun unsupportedHeadFallsBackAndKnownExtensionsSkipProbe() = runBlocking {
        val attempts = AtomicInteger()
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/") { exchange ->
            attempts.incrementAndGet()
            exchange.sendResponseHeaders(405, -1)
            exchange.close()
        }
        server.start()
        try {
            val base = "http://127.0.0.1:${server.address.port}"
            assertNull(LiveStreamTypeProbe.resolve("$base/path.m3u8").mimeType)
            assertEquals(0, attempts.get())
            assertNull(LiveStreamTypeProbe.resolve("$base/channel").mimeType)
            assertEquals(1, attempts.get())
        } finally { server.stop(0) }
    }
}
