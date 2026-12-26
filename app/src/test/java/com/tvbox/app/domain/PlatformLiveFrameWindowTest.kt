package com.tvbox.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PlatformLiveFrameWindowTest {
    @Test fun reportsOnlyFramesSinceThePreviousSample() {
        val trace = PlatformLiveFrameWindow()
        assertNull(trace.sample(LiveFrameCounters(120, 25, 7)))
        assertEquals(LiveFrameCounters(15, 3, 1), trace.sample(LiveFrameCounters(135, 28, 8)))
        assertEquals(LiveFrameCounters(0, 0, 0), trace.sample(LiveFrameCounters(135, 28, 8)))
    }

    @Test fun aPauseOrCounterResetDoesNotCountAsAStall() {
        val trace = PlatformLiveFrameWindow()
        trace.sample(LiveFrameCounters(120, 25, 7))
        assertNull(trace.sample(null))
        assertNull(trace.sample(LiveFrameCounters(120, 25, 7)))
        assertNull(trace.sample(LiveFrameCounters(3, 0, 0)))
        assertEquals(LiveFrameCounters(12, 1, 0), trace.sample(LiveFrameCounters(15, 1, 0)))
    }
}
