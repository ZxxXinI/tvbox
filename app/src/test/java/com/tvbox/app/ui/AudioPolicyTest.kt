package com.tvbox.app.ui

import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import com.tvbox.app.domain.AppSettings
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

@androidx.annotation.OptIn(UnstableApi::class)
class AudioPolicyTest {
    @Test fun layerTwoAndGenericMpegPreferSoftwareByDefault() {
        assertTrue(AppSettings().ffmpegAudioEnabled)
        for (mime in listOf(MimeTypes.AUDIO_MPEG_L2, MimeTypes.AUDIO_MPEG_L1, MimeTypes.AUDIO_MPEG)) {
            assertTrue(preferSoftwareAudio(mime, secure = false, tunneling = false))
        }
    }

    @Test fun keepSecureAndTunneledDecoders() {
        assertFalse(preferSoftwareAudio(MimeTypes.AUDIO_MPEG_L2, secure = true, tunneling = false))
        assertFalse(preferSoftwareAudio(MimeTypes.AUDIO_MPEG_L2, secure = false, tunneling = true))
    }

    @Test fun nativeFormatsKeepTheirOriginalPriority() {
        for (mime in listOf(MimeTypes.AUDIO_AAC, MimeTypes.AUDIO_AC3, MimeTypes.AUDIO_E_AC3, MimeTypes.VIDEO_H264)) {
            assertFalse(preferSoftwareAudio(mime, secure = false, tunneling = false))
        }
    }
}
