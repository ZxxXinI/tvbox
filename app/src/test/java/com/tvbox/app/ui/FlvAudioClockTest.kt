package com.tvbox.app.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FlvAudioClockTest {
    @Test fun bufferingUsesActuallyPlayedFramesInsteadOfWallTime() {
        val clock = FlvAudioClock(48_000)
        assertNull(clock.positionUs(0))
        clock.write(4_800, 660_000)
        clock.write(4_800, 760_000)
        assertEquals(710_000L, clock.positionUs(2_400))
        assertEquals(150_000L, clock.bufferedUs(2_400))
        assertEquals(860_000L, clock.positionUs(50_000))
        assertEquals(0L, clock.bufferedUs(50_000))
    }

    @Test fun timestampGapOnlyAffectsVideoWhenPlaybackReachesThatPortionOfAudio() {
        val clock = FlvAudioClock(48_000)
        clock.write(4_800, 0)
        clock.write(4_800, 550_000)
        assertEquals(75_000L, clock.positionUs(3_600))
        assertEquals(550_000L, clock.positionUs(4_800))
        assertEquals(600_000L, clock.positionUs(7_200))
        assertEquals(50_000L, clock.bufferedUs(7_200))
    }
}
