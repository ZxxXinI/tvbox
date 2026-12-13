package com.tvbox.app.ui

import android.content.Context
import android.os.Handler
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.util.UnstableApi
import androidx.media3.decoder.CryptoConfig
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlaybackException
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.Renderer
import androidx.media3.exoplayer.audio.AudioRendererEventListener
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DecoderAudioRenderer
import androidx.media3.exoplayer.mediacodec.MediaCodecSelector

private const val RENDERER_NAME = "TVBoxMp2AudioRenderer"

@androidx.annotation.OptIn(UnstableApi::class)
internal class Mp2Audio(val enabled: Boolean) {
    @Volatile private var useSystem = false

    fun startStream() {
        useSystem = false
    }

    fun accepts(mime: String?, encrypted: Boolean, channels: Int, sampleRate: Int): Boolean =
        enabled && !useSystem && mime == MimeTypes.AUDIO_MPEG_L2 && !encrypted &&
            channels in 1..2 && sampleRate > 0

    fun retryWithSystem(player: ExoPlayer, error: PlaybackException): Boolean {
        if (!enabled || useSystem || error !is ExoPlaybackException ||
            error.type != ExoPlaybackException.TYPE_RENDERER || error.rendererName != RENDERER_NAME
        ) return false
        // Re-prepare the current item with the standard audio renderer still available.
        useSystem = true
        player.prepare()
        return true
    }
}

@androidx.annotation.OptIn(UnstableApi::class)
internal open class PlaybackRenderersFactory(context: Context, private val mp2: Mp2Audio) : DefaultRenderersFactory(context) {
    override fun buildAudioRenderers(
        context: Context,
        extensionRendererMode: Int,
        mediaCodecSelector: MediaCodecSelector,
        enableDecoderFallback: Boolean,
        audioSink: AudioSink,
        eventHandler: Handler,
        eventListener: AudioRendererEventListener,
        out: ArrayList<Renderer>,
    ) {
        // Media3 breaks ties by renderer order. Keep the platform renderer for all other tracks.
        if (mp2.enabled) out.add(Mp2AudioRenderer(mp2, eventHandler, eventListener, audioSink))
        super.buildAudioRenderers(
            context, extensionRendererMode, mediaCodecSelector, enableDecoderFallback,
            audioSink, eventHandler, eventListener, out,
        )
    }
}

@androidx.annotation.OptIn(UnstableApi::class)
private class Mp2AudioRenderer(
    private val mp2: Mp2Audio,
    handler: Handler,
    listener: AudioRendererEventListener,
    sink: AudioSink,
) : DecoderAudioRenderer<Mp2Decoder>(handler, listener, sink) {
    override fun getName() = RENDERER_NAME

    override fun supportsFormatInternal(format: Format): Int {
        val encrypted = format.cryptoType != C.CRYPTO_TYPE_NONE || format.drmInitData != null
        if (!mp2.accepts(format.sampleMimeType, encrypted, format.channelCount, format.sampleRate)) {
            return C.FORMAT_UNSUPPORTED_TYPE
        }
        return if (Mp2Native.stateBytes > 0 && sinkSupportsFormat(pcmFormat(format))) {
            C.FORMAT_HANDLED
        } else C.FORMAT_UNSUPPORTED_SUBTYPE
    }

    override fun createDecoder(format: Format, cryptoConfig: CryptoConfig?) = Mp2Decoder(pcmFormat(format))

    override fun getOutputFormat(decoder: Mp2Decoder) = decoder.pcmFormat

    private fun pcmFormat(input: Format) = Format.Builder()
        .setSampleMimeType(MimeTypes.AUDIO_RAW)
        .setPcmEncoding(C.ENCODING_PCM_16BIT)
        .setSampleRate(input.sampleRate)
        .setChannelCount(input.channelCount)
        .build()
}
