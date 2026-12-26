package com.tvbox.app.ui

import android.graphics.ImageFormat
import android.media.ImageReader
import android.os.Handler
import android.os.HandlerThread
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.tvbox.app.domain.VideoDecoderMode
import java.net.InetAddress
import java.net.ServerSocket
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DirectFlvPlaybackTest {
    @Test fun avcAacFlvPresentsFramesAndStopsWhenClosed() = withSurface { output, handler ->
        val media = InstrumentationRegistry.getInstrumentation().context.assets
            .open("direct-flv-test.flv").use { it.readBytes() }
        LoopbackFlv(media).use { server ->
            val frames = CountDownLatch(24)
            val frameCount = AtomicInteger()
            val playbackInfo = AtomicReference<PlaybackInfo>()
            val failure = AtomicReference<String>()
            output.setOnImageAvailableListener({ reader ->
                reader.acquireLatestImage()?.use {
                    frameCount.incrementAndGet()
                    frames.countDown()
                }
            }, handler)
            val player = DirectFlvPlayback(
                server.url, mapOf("X-Test-Route" to "live"), output.surface, VideoDecoderMode.Auto,
                update = { playbackInfo.set(it) },
                fallback = { failure.set(it) },
            )
            try {
                player.start()
                assertTrue("MediaCodec did not present frames; fallback=${failure.get()}", frames.await(12, TimeUnit.SECONDS))
                assertNotNull(playbackInfo.get()?.audioDecoderName)
                assertTrue(server.headers.get().contains("X-Test-Route: live", ignoreCase = true))
                assertNull(failure.get())
                player.stop()
                Thread.sleep(400)
                val stoppedAt = frameCount.get()
                Thread.sleep(400)
                assertEquals(stoppedAt, frameCount.get())
                assertNull(failure.get())
            } finally {
                player.stop()
            }
        }
    }

    @Test fun invalidFlvRequestsFallbackOnlyOnce() = withSurface { output, _ ->
        LoopbackFlv("not a media stream, despite the URL".encodeToByteArray()).use { server ->
            val notified = CountDownLatch(1)
            val reasons = mutableListOf<String>()
            val player = DirectFlvPlayback(
                server.url, emptyMap(), output.surface, VideoDecoderMode.Auto,
                update = {},
                fallback = { synchronized(reasons) { reasons.add(it) }; notified.countDown() },
            )
            try {
                player.start()
                assertTrue(notified.await(5, TimeUnit.SECONDS))
                Thread.sleep(250)
                assertEquals(listOf("unsupported-format"), synchronized(reasons) { reasons.toList() })
            } finally {
                player.stop()
            }
        }
    }

    private fun withSurface(test: (ImageReader, Handler) -> Unit) {
        val thread = HandlerThread("FLV test surface").apply { start() }
        try {
            ImageReader.newInstance(256, 144, ImageFormat.PRIVATE, 4).use { test(it, Handler(thread.looper)) }
        } finally {
            thread.quitSafely()
        }
    }

    private class LoopbackFlv(media: ByteArray) : AutoCloseable {
        private val socket = ServerSocket(0, 1, InetAddress.getByName("127.0.0.1"))
        val url = "http://127.0.0.1:${socket.localPort}/controlled.flv"
        val headers = AtomicReference("")

        init {
            Thread({
                runCatching {
                    socket.accept().use { client ->
                        client.soTimeout = 3_000
                        val reader = client.getInputStream().bufferedReader(Charsets.US_ASCII)
                        headers.set(generateSequence { reader.readLine() }.takeWhile { it.isNotEmpty() }.joinToString("\n"))
                        val output = client.getOutputStream()
                        output.write(
                            ("HTTP/1.1 200 OK\r\nContent-Type: video/x-flv\r\n" +
                                "Content-Length: ${media.size}\r\nConnection: close\r\n\r\n").encodeToByteArray(),
                        )
                        output.write(media)
                        output.flush()
                    }
                }
            }, "FLV fixture server").apply { isDaemon = true; start() }
        }

        override fun close() = socket.close()
    }
}
