package com.tvbox.app.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class FeedbackGuideCountdownTest {
    @Test
    fun waitingBeforeTheGuideIsVisibleDoesNotUnlockFeedback() {
        val countdown = FeedbackGuideCountdown()
        assertEquals(30_000L, countdown.remainingMs(20_000))
        countdown.resume(20_000)
        assertEquals(20_000L, countdown.remainingMs(30_000))
        assertEquals(1L, countdown.remainingMs(49_999))
        assertEquals(0L, countdown.remainingMs(50_000))
    }

    @Test
    fun backgroundTimeDoesNotCountAndForegroundTimeIsCumulative() {
        val countdown = FeedbackGuideCountdown()
        countdown.resume(1_000)
        countdown.pause(4_300)
        countdown.pause(12_000)
        assertEquals(26_700L, countdown.remainingMs(35_000))
        countdown.resume(35_000)
        countdown.resume(38_000)
        assertEquals(1L, countdown.remainingMs(61_699))
        assertEquals(0L, countdown.remainingMs(61_700))
    }

    @Test
    fun returningFromTheFormStaysUnlockedButNewVisitStartsLocked() {
        val countdown = FeedbackGuideCountdown()
        countdown.resume(0)
        countdown.pause(32_000)
        countdown.resume(35_000)
        assertEquals(0L, countdown.remainingMs(35_001))
        assertEquals(30_000L, FeedbackGuideCountdown().remainingMs(35_001))
    }
}
