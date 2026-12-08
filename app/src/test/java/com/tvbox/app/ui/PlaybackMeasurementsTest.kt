package com.tvbox.app.ui

import com.tvbox.app.domain.VideoDecoderMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PlaybackMeasurementsTest {
    @Test fun decoderPreferenceKeepsBackupOrderAndUnknownCandidates() {
        val software = VideoDecoderType.Software to "software"
        val hardware = VideoDecoderType.Hardware to "hardware"
        val anotherHardware = VideoDecoderType.Hardware to "second hardware"
        val unknown = VideoDecoderType.Unknown to "unknown"
        val input = listOf(unknown, software, hardware, anotherHardware)
        assertEquals(input, input.prioritizeDecoders(VideoDecoderMode.Auto) { it.first })
        assertEquals(listOf(hardware, anotherHardware, unknown, software),
            input.prioritizeDecoders(VideoDecoderMode.PreferHardware) { it.first })
        assertEquals(listOf(software, unknown, hardware, anotherHardware),
            input.prioritizeDecoders(VideoDecoderMode.PreferSoftware) { it.first })
        assertEquals(listOf(software), listOf(software).prioritizeDecoders(VideoDecoderMode.PreferHardware) { it.first })
        assertEquals(emptyList<VideoDecoderType>(),
            emptyList<VideoDecoderType>().prioritizeDecoders(VideoDecoderMode.PreferSoftware) { it })
    }

    @Test fun oldAndUnknownDecoderSettingsDefaultToAuto() {
        assertEquals(VideoDecoderMode.Auto, VideoDecoderMode.fromStorageKey(null))
        assertEquals(VideoDecoderMode.Auto, VideoDecoderMode.fromStorageKey("future"))
        VideoDecoderMode.entries.forEach { assertEquals(it, VideoDecoderMode.fromStorageKey(it.storageKey)) }
    }

    @Test fun dropWindowIgnoresHistoryAndHandlesCounterReplacement() {
        val window = DroppedFrameWindow()
        assertNull(window.sample(0, 8))
        assertEquals(DroppedFrames(1, 1_000), window.sample(1_000, 9))
        (2L..10L).forEach { window.sample(it * 1_000, 9) }
        assertEquals(DroppedFrames(2, 10_000), window.sample(11_000, 11))
        assertNull(window.sample(12_000, 1))
        window.reset()
        assertNull(window.sample(13_000, 8))
    }

    @Test fun rebufferExcludesStartupSeekAndPause() {
        val measure = RebufferMeasurements()
        measure.update(0, ready = false, buffering = true, active = true, firstFrame = false)
        measure.update(1_000, ready = true, buffering = false, active = true, firstFrame = true)
        measure.suppress(2_000)
        measure.update(2_100, ready = false, buffering = true, active = true, firstFrame = true)
        measure.update(3_000, ready = true, buffering = false, active = true, firstFrame = true)
        assertEquals(0, measure.count)
        measure.update(4_000, ready = false, buffering = true, active = true, firstFrame = true)
        assertEquals(300L, measure.elapsedMs(4_300))
        measure.update(4_800, ready = false, buffering = true, active = false, firstFrame = true)
        measure.update(6_000, ready = false, buffering = true, active = true, firstFrame = true)
        measure.update(7_000, ready = true, buffering = false, active = true, firstFrame = true)
        assertEquals(1, measure.count)
        assertEquals(800L, measure.elapsedMs(7_000))
    }
}
