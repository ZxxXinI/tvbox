package com.tvbox.app.ui

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DecoderReuseEvaluation
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.analytics.AnalyticsListener
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.exoplayer.audio.TeeAudioProcessor
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.math.abs
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
@androidx.annotation.OptIn(UnstableApi::class)
class AudioPlaybackTest {
    @Test fun mp2IsAudibleThroughFfmpeg() {
        play("mp2", enabled = true, ffmpeg = true)
    }

    @Test fun aacKeepsSystemDecoder() = play("aac", enabled = true, ffmpeg = false)
    @Test fun disabledExtensionKeepsAacPlayback() = play("aac", enabled = false, ffmpeg = false)

    private fun play(codec: String, enabled: Boolean, ffmpeg: Boolean) {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        val segment = File(context.cacheDir, "$codec.ts")
        instrumentation.context.assets.open(segment.name).use { input ->
            segment.outputStream().use { input.copyTo(it) }
        }
        val manifest = File(context.cacheDir, "$codec.m3u8")
        manifest.writeText("#EXTM3U\n#EXT-X-TARGETDURATION:2\n#EXTINF:2.0,\n$codec.ts\n#EXT-X-ENDLIST\n")
        val completed = CountDownLatch(1)
        var decoder = ""
        var error: PlaybackException? = null
        var peak = 0
        var samples = 0
        var audioMime: String? = null
        val meter = object : TeeAudioProcessor.AudioBufferSink {
            override fun flush(sampleRateHz: Int, channelCount: Int, encoding: Int) {
                check(encoding == C.ENCODING_PCM_16BIT)
            }
            override fun handleBuffer(buffer: ByteBuffer) {
                val pcm = buffer.duplicate().order(ByteOrder.nativeOrder()).asShortBuffer()
                samples += pcm.remaining()
                while (pcm.hasRemaining()) peak = maxOf(peak, abs(pcm.get().toInt()))
            }
        }
        lateinit var player: ExoPlayer
        instrumentation.runOnMainSync {
            val factory = object : AudioRenderersFactory(context, enabled) {
                override fun buildAudioSink(
                    context: Context, enableFloatOutput: Boolean, enableAudioOutputPlaybackParameters: Boolean,
                ): AudioSink = DefaultAudioSink.Builder(context)
                    .setAudioProcessors(arrayOf(TeeAudioProcessor(meter))).build()
            }
            player = ExoPlayer.Builder(context, factory).build()
            player.addAnalyticsListener(object : AnalyticsListener {
                override fun onAudioInputFormatChanged(
                    eventTime: AnalyticsListener.EventTime,
                    format: Format,
                    decoderReuseEvaluation: DecoderReuseEvaluation?,
                ) {
                    audioMime = format.sampleMimeType
                }

                override fun onAudioDecoderInitialized(
                    eventTime: AnalyticsListener.EventTime, decoderName: String,
                    initializedTimestampMs: Long, initializationDurationMs: Long,
                ) {
                    decoder = decoderName
                }
            })
            player.addListener(object : Player.Listener {
                override fun onPlaybackStateChanged(playbackState: Int) {
                    if (playbackState == Player.STATE_ENDED) completed.countDown()
                }
                override fun onPlayerError(e: PlaybackException) {
                    error = e
                    completed.countDown()
                }
            })
            player.setMediaItem(MediaItem.fromUri(Uri.fromFile(manifest)))
            player.prepare()
            player.play()
        }
        try {
            assertTrue("Playback timed out", completed.await(35, TimeUnit.SECONDS))
        } finally {
            instrumentation.runOnMainSync {
                player.release()
            }
        }
        error?.let { throw it }
        val result = "$codec mime=$audioMime enabled=$enabled decoder=$decoder samples=$samples peak=$peak"
        Log.i("AudioTest", result)
        assertTrue(result, audioMime == (if (codec == "mp2") MimeTypes.AUDIO_MPEG_L2 else MimeTypes.AUDIO_AAC))
        assertTrue(result, decoder.isNotBlank() && decoder.contains("ffmpeg", true) == ffmpeg)
        assertTrue(result, samples > 48000 && peak > 100)
    }
}
