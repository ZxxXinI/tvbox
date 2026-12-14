package com.tvbox.app.ui

import android.content.Context
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlaybackException
import androidx.media3.exoplayer.mediacodec.MediaCodecSelector
import com.tvbox.app.domain.VideoDecoderMode
import java.util.concurrent.ConcurrentHashMap

internal enum class VideoDecoderType { Hardware, Software, Unknown }

internal fun <T> List<T>.prioritizeDecoders(mode: VideoDecoderMode, typeOf: (T) -> VideoDecoderType): List<T> {
    val preferred = when (mode) {
        VideoDecoderMode.Auto -> return this
        VideoDecoderMode.PreferHardware -> VideoDecoderType.Hardware
        VideoDecoderMode.PreferSoftware -> VideoDecoderType.Software
    }
    return sortedByDescending { typeOf(it) == preferred }
}

@androidx.annotation.OptIn(UnstableApi::class)
internal class VideoDecoders(val mode: VideoDecoderMode, mp2AudioEnabled: Boolean) {
    val mp2 = Mp2Audio(mp2AudioEnabled)
    private data class CodecKey(val mime: String, val name: String)
    private val knownTypes = ConcurrentHashMap<CodecKey, VideoDecoderType>()

    fun renderers(context: Context): DefaultRenderersFactory =
        PlaybackRenderersFactory(context, mp2).setEnableDecoderFallback(true).setMediaCodecSelector { mime, secure, tunneling ->
            val candidates = MediaCodecSelector.DEFAULT.getDecoderInfos(mime, secure, tunneling)
            if (!MimeTypes.isVideo(mime)) {
                candidates
            } else {
                candidates.forEach { codec ->
                    knownTypes[CodecKey(mime, codec.name)] = when {
                        codec.hardwareAccelerated && !codec.softwareOnly -> VideoDecoderType.Hardware
                        codec.softwareOnly && !codec.hardwareAccelerated -> VideoDecoderType.Software
                        else -> VideoDecoderType.Unknown
                    }
                }
                if (secure || tunneling) candidates
                else candidates.prioritizeDecoders(mode) { typeOf(mime, it.name) }
            }
        }

    fun typeOf(mime: String?, name: String): VideoDecoderType {
        val listed = mime?.let { knownTypes[CodecKey(it, name)] }
        return listed ?: when {
            name.startsWith("OMX.google.", ignoreCase = true) ||
                name.startsWith("c2.android.", ignoreCase = true) -> VideoDecoderType.Software
            else -> VideoDecoderType.Unknown
        }
    }
}

@androidx.annotation.OptIn(UnstableApi::class)
internal fun PlaybackException.isVideoDecoderFailure(): Boolean {
    val renderer = this as? ExoPlaybackException ?: return false
    if (renderer.type != ExoPlaybackException.TYPE_RENDERER) return false
    val video = MimeTypes.isVideo(renderer.rendererFormat?.sampleMimeType) ||
        renderer.rendererName?.contains("VideoRenderer") == true
    return video && errorCode in PlaybackException.ERROR_CODE_DECODER_INIT_FAILED..
        PlaybackException.ERROR_CODE_DECODING_RESOURCES_RECLAIMED
}
