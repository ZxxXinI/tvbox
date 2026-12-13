package com.tvbox.app.ui

import androidx.media3.common.Format
import androidx.media3.common.util.UnstableApi
import androidx.media3.decoder.DecoderException
import androidx.media3.decoder.DecoderInputBuffer
import androidx.media3.decoder.SimpleDecoder
import androidx.media3.decoder.SimpleDecoderOutputBuffer
import java.nio.ByteBuffer

internal object Mp2Native {
    val stateBytes: Int by lazy {
        try {
            System.loadLibrary("tvbox_mp2")
            stateSize()
        } catch (_: LinkageError) {
            0
        } catch (_: SecurityException) {
            0
        }
    }

    private external fun stateSize(): Int
    external fun decode(
        state: ByteBuffer,
        input: ByteBuffer,
        offset: Int,
        length: Int,
        output: ByteBuffer,
        sampleRate: Int,
        channels: Int,
        reset: Boolean,
    ): Int
}

@androidx.annotation.OptIn(UnstableApi::class)
internal class Mp2Decoder(val pcmFormat: Format) :
    SimpleDecoder<DecoderInputBuffer, SimpleDecoderOutputBuffer, DecoderException>(
        arrayOfNulls(8), arrayOfNulls(8),
    ) {
    // One synthesis history per audio track. Direct buffers start zeroed and outlive the decode thread.
    private val state = ByteBuffer.allocateDirect(Mp2Native.stateBytes)

    override fun getName() = "minimp3 (MP2)"

    override fun createInputBuffer() = DecoderInputBuffer(DecoderInputBuffer.BUFFER_REPLACEMENT_MODE_DIRECT)

    override fun createOutputBuffer() = SimpleDecoderOutputBuffer(::releaseOutputBuffer)

    override fun createUnexpectedDecodeException(error: Throwable) = DecoderException(error)

    override fun decode(
        inputBuffer: DecoderInputBuffer,
        outputBuffer: SimpleDecoderOutputBuffer,
        reset: Boolean,
    ): DecoderException? {
        val input = inputBuffer.data ?: return DecoderException("Missing MP2 frame")
        val output = outputBuffer.init(inputBuffer.timeUs, MAX_PCM_BYTES)
        val bytes = try {
            Mp2Native.decode(
                state, input, input.position(), input.remaining(), output,
                pcmFormat.sampleRate, pcmFormat.channelCount, reset,
            )
        } catch (error: LinkageError) {
            return DecoderException(error)
        }
        if (bytes <= 0) return DecoderException("Invalid MP2 frame or audio format change")
        output.limit(bytes)
        return null
    }

    private companion object {
        const val MAX_PCM_BYTES = 1152 * 2 * 2 // samples per channel, stereo, PCM16
    }
}
