package com.tvbox.app.ui

import androidx.media3.common.MimeTypes
import com.tvbox.app.domain.AppSettings
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class Mp2AudioTest {
    @Test
    fun enabledByDefaultOnlyForClearLayerTwoTracks() {
        val audio = Mp2Audio(AppSettings().mp2AudioEnabled)
        assertTrue(audio.accepts(MimeTypes.AUDIO_MPEG_L2, false, 2, 48_000))
        assertTrue(audio.accepts(MimeTypes.AUDIO_MPEG_L2, false, 1, 44_100))
        assertFalse(audio.accepts(MimeTypes.AUDIO_MPEG_L2, true, 2, 48_000))
        assertFalse(audio.accepts(MimeTypes.AUDIO_MPEG_L2, false, 6, 48_000))
        assertFalse(audio.accepts(MimeTypes.AUDIO_MPEG_L2, false, 2, -1))
        for (mime in listOf(MimeTypes.AUDIO_AAC, MimeTypes.AUDIO_MPEG, MimeTypes.AUDIO_MPEG_L1, MimeTypes.AUDIO_AC3, null)) {
            assertFalse(audio.accepts(mime, false, 2, 48_000))
        }
    }

    @Test
    fun disabledStaysOnPlatformAcrossChannelChanges() {
        val audio = Mp2Audio(false)
        assertFalse(audio.accepts(MimeTypes.AUDIO_MPEG_L2, false, 2, 48_000))
        audio.startStream()
        assertFalse(audio.accepts(MimeTypes.AUDIO_MPEG_L2, false, 2, 48_000))
    }
}
