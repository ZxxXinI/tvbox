package com.tvbox.app.ui

import android.content.Context
import android.os.Handler
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.Renderer
import androidx.media3.exoplayer.audio.AudioRendererEventListener
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.mediacodec.MediaCodecSelector
import io.github.anilbeesetti.nextlib.media3ext.ffdecoder.FfmpegAudioRenderer
import io.github.anilbeesetti.nextlib.media3ext.ffdecoder.FfmpegLibrary

// TS streams can identify Layer II explicitly or use the generic MPEG audio MIME type.
@androidx.annotation.OptIn(UnstableApi::class)
internal fun preferSoftwareAudio(mime: String, secure: Boolean, tunneling: Boolean): Boolean =
    !secure && !tunneling && when (mime) {
        MimeTypes.AUDIO_MPEG_L2, MimeTypes.AUDIO_MPEG_L1, MimeTypes.AUDIO_MPEG -> true
        else -> false
    }

@androidx.annotation.OptIn(UnstableApi::class)
internal open class AudioRenderersFactory(context: Context, private val enabled: Boolean) : DefaultRenderersFactory(context) {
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
        val available = enabled && FfmpegLibrary.isAvailable()
        // Some TV chipsets advertise MPEG audio support yet produce silence. Only
        // bypass those codecs when the bundled decoder can handle this audio type.
        val selector = if (!available) mediaCodecSelector else MediaCodecSelector { mime, secure, tunneling ->
            if (preferSoftwareAudio(mime, secure, tunneling) && FfmpegLibrary.supportsFormat(mime)) {
                emptyList()
            } else {
                mediaCodecSelector.getDecoderInfos(mime, secure, tunneling)
            }
        }
        super.buildAudioRenderers(
            context, extensionRendererMode, selector, enableDecoderFallback,
            audioSink, eventHandler, eventListener, out,
        )
        if (available) {
            // Keep the platform renderer first for AAC and all other native formats.
            out.add(FfmpegAudioRenderer(eventHandler, eventListener, audioSink))
        }
    }
}
