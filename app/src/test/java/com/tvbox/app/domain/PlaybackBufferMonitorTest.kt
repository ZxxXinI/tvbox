package com.tvbox.app.domain

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaybackBufferMonitorTest {
    private fun monitor(): PlaybackBufferMonitor {
        return PlaybackBufferMonitor(
            continuousBufferThresholdMs = 5_000L,
            seekGraceMs = 3_000L,
            frequentBufferWindowMs = 60_000L,
            frequentBufferCount = 3,
            cumulativeBufferThresholdMs = 8_000L,
        )
    }

    @Test
    fun startupBufferUnderThresholdRecordsSuccessWithoutPenalty() {
        val monitor = monitor()

        assertNull(monitor.onBuffering(playWhenReady = true, nowMs = 0L))
        val result = monitor.onReady(playWhenReady = true, nowMs = 3_000L)

        assertNull(result.decision)
        assertTrue(result.shouldRecordPlaybackSuccess)
    }

    @Test
    fun startupBufferOverThresholdReportsSlowBuffer() {
        val monitor = monitor()

        assertNull(monitor.onBuffering(playWhenReady = true, nowMs = 0L))
        val decision = monitor.onBuffering(playWhenReady = true, nowMs = 5_000L)

        assertEquals(SlowBufferReason.StartupTooLong, decision?.reason)
    }

    @Test
    fun longerStartupWaitAppliesToEachNewSource() {
        val monitor = PlaybackBufferMonitor(startupBufferThresholdMs = 10_000L)
        monitor.onBuffering(playWhenReady = true, nowMs = 1_000L)

        assertEquals(1_000L, monitor.remainingBufferTimeMs(nowMs = 10_000L))
        assertNull(monitor.onBuffering(playWhenReady = true, nowMs = 10_999L))
        assertEquals(SlowBufferReason.StartupTooLong, monitor.onBuffering(playWhenReady = true, nowMs = 11_000L)?.reason)
        assertNull(monitor.remainingBufferTimeMs(nowMs = 11_000L))

        monitor.onMediaChanged()
        monitor.onBuffering(playWhenReady = true, nowMs = 20_000L)
        assertNull(monitor.onBuffering(playWhenReady = true, nowMs = 29_999L))
        assertTrue(monitor.onReady(playWhenReady = true, nowMs = 29_999L).shouldRecordPlaybackSuccess)
        assertNull(monitor.remainingBufferTimeMs(nowMs = 30_000L))

        monitor.onBuffering(playWhenReady = true, nowMs = 40_000L)
        assertEquals(5_000L, monitor.remainingBufferTimeMs(nowMs = 40_000L))
        assertEquals(SlowBufferReason.ContinuousBufferTooLong, monitor.onBuffering(playWhenReady = true, nowMs = 45_000L)?.reason)
    }

    @Test
    fun pausingStartupClearsThePendingTimeout() {
        val monitor = PlaybackBufferMonitor(startupBufferThresholdMs = 10_000L)
        monitor.onBuffering(playWhenReady = true, nowMs = 0L)
        monitor.onPaused()
        assertNull(monitor.remainingBufferTimeMs(nowMs = 30_000L))

        assertNull(monitor.onBuffering(playWhenReady = true, nowMs = 30_000L))
        assertEquals(10_000L, monitor.remainingBufferTimeMs(nowMs = 30_000L))
    }

    @Test
    fun vodUsesTheConfiguredStartupAndContinuousTimeouts() {
        val monitor = PlaybackBufferMonitor.forPlayback(PlaybackBufferSettings(startupSeconds = 8, continuousSeconds = 18))
        monitor.onBuffering(true, 0L)
        assertEquals(8_000L, monitor.remainingBufferTimeMs(0L))
        assertNull(monitor.onBuffering(true, 7_999L))
        assertEquals(SlowBufferReason.StartupTooLong, monitor.onBuffering(true, 8_000L)?.reason)
        monitor.onReady(true, 9_000L)

        monitor.onBuffering(true, 10_000L)
        assertNull(monitor.onBuffering(true, 27_999L))
        assertEquals(SlowBufferReason.ContinuousBufferTooLong, monitor.onBuffering(true, 28_000L)?.reason)
    }

    @Test
    fun vodDoesNotSwitchBasedOnPreviousBuffers() {
        val monitor = PlaybackBufferMonitor.forPlayback(PlaybackBufferSettings())
        monitor.onReady(true, 0L)
        repeat(5) { index ->
            val start = 100L + index * 10_050L
            assertNull(monitor.onBuffering(true, start))
            assertTrue(monitor.onReady(true, start + 10_000L).shouldRecordPlaybackSuccess)
        }
        assertNull(monitor.onBuffering(true, 51_000L))
        assertEquals(15_000L, monitor.remainingBufferTimeMs(51_000L))
        assertNull(monitor.onBuffering(true, 55_000L))
        assertNull(monitor.onBuffering(true, 65_999L))
        assertEquals(SlowBufferReason.ContinuousBufferTooLong, monitor.onBuffering(true, 66_000L)?.reason)
    }

    @Test
    fun olderVodSettingsKeepTheTwoSupportedTimes() {
        val json = Json { ignoreUnknownKeys = true }
        val decoded = json.decodeFromString<PlaybackBufferSettings>(
            """{"startupSeconds":12,"continuousSeconds":20,"cumulativeSeconds":45}""",
        )
        assertEquals(PlaybackBufferSettings(startupSeconds = 12, continuousSeconds = 20), decoded)
    }

    @Test
    fun continuousBufferThatHasRecoveredDoesNotTriggerLateSwitch() {
        val monitor = monitor()
        monitor.onBuffering(playWhenReady = true, nowMs = 0L)
        monitor.onReady(playWhenReady = true, nowMs = 1_000L)

        monitor.onBuffering(playWhenReady = true, nowMs = 10_000L)
        val result = monitor.onReady(playWhenReady = true, nowMs = 15_100L)

        assertNull(result.decision)
        assertTrue(result.shouldRecordPlaybackSuccess)
    }

    @Test
    fun frequentShortBuffersSwitchOnlyWhenBufferingAgain() {
        val monitor = monitor()
        monitor.onBuffering(playWhenReady = true, nowMs = 0L)
        monitor.onReady(playWhenReady = true, nowMs = 500L)

        repeat(2) { index ->
            val startAt = 10_000L + index * 10_000L
            monitor.onBuffering(playWhenReady = true, nowMs = startAt)
            val result = monitor.onReady(playWhenReady = true, nowMs = startAt + 1_000L)
            assertNull(result.decision)
            assertTrue(result.shouldRecordPlaybackSuccess)
        }
        monitor.onBuffering(playWhenReady = true, nowMs = 30_000L)
        val result = monitor.onReady(playWhenReady = true, nowMs = 31_000L)

        assertNull(result.decision)
        assertTrue(result.shouldRecordPlaybackSuccess)
        assertEquals(SlowBufferReason.FrequentBuffering,
            monitor.onBuffering(playWhenReady = true, nowMs = 40_000L)?.reason)
    }

    @Test
    fun cumulativeShortBuffersSwitchOnlyWhenBufferingAgain() {
        val monitor = PlaybackBufferMonitor(
            continuousBufferThresholdMs = 5_000L,
            seekGraceMs = 3_000L,
            frequentBufferWindowMs = 60_000L,
            frequentBufferCount = 10,
            cumulativeBufferThresholdMs = 8_000L,
        )
        monitor.onBuffering(playWhenReady = true, nowMs = 0L)
        monitor.onReady(playWhenReady = true, nowMs = 500L)

        monitor.onBuffering(playWhenReady = true, nowMs = 10_000L)
        monitor.onReady(playWhenReady = true, nowMs = 14_000L)
        monitor.onBuffering(playWhenReady = true, nowMs = 20_000L)
        val result = monitor.onReady(playWhenReady = true, nowMs = 24_100L)

        assertNull(result.decision)
        assertEquals(SlowBufferReason.CumulativeBufferTooLong,
            monitor.onBuffering(playWhenReady = true, nowMs = 30_000L)?.reason)
    }

    @Test
    fun shortBufferAfterSeekDoesNotCountAsFrequentBuffering() {
        val monitor = monitor()
        monitor.onBuffering(playWhenReady = true, nowMs = 0L)
        monitor.onReady(playWhenReady = true, nowMs = 500L)

        repeat(5) { index ->
            val seekAt = 10_000L + index * 10_000L
            monitor.onSeekStarted(nowMs = seekAt)
            monitor.onBuffering(playWhenReady = true, nowMs = seekAt + 100L)
            val result = monitor.onReady(playWhenReady = true, nowMs = seekAt + 1_000L)
            assertNull(result.decision)
            assertTrue(result.shouldRecordPlaybackSuccess)
        }
    }

    @Test
    fun longBufferAfterSeekIsProtectedUntilReady() {
        val monitor = monitor()
        monitor.onBuffering(playWhenReady = true, nowMs = 0L)
        monitor.onReady(playWhenReady = true, nowMs = 500L)

        monitor.onSeekStarted(nowMs = 10_000L)
        monitor.onBuffering(playWhenReady = true, nowMs = 10_100L)
        val decision = monitor.onBuffering(playWhenReady = true, nowMs = 15_100L)
        val result = monitor.onReady(playWhenReady = true, nowMs = 18_000L)

        assertNull(decision)
        assertNull(result.decision)
        assertTrue(result.shouldRecordPlaybackSuccess)
    }

    @Test
    fun bufferStartedAfterSeekGraceIsStillProtectedUntilReady() {
        val monitor = monitor()
        monitor.onBuffering(playWhenReady = true, nowMs = 0L)
        monitor.onReady(playWhenReady = true, nowMs = 500L)

        monitor.onSeekStarted(nowMs = 10_000L)
        monitor.onBuffering(playWhenReady = true, nowMs = 14_000L)
        val decision = monitor.onBuffering(playWhenReady = true, nowMs = 20_000L)
        val result = monitor.onReady(playWhenReady = true, nowMs = 21_000L)

        assertNull(decision)
        assertNull(result.decision)
        assertTrue(result.shouldRecordPlaybackSuccess)
    }

    @Test
    fun readyAfterSeekEndsCoolingForFutureBuffers() {
        val monitor = monitor()
        monitor.onBuffering(playWhenReady = true, nowMs = 0L)
        monitor.onReady(playWhenReady = true, nowMs = 500L)

        monitor.onSeekStarted(nowMs = 10_000L)
        monitor.onBuffering(playWhenReady = true, nowMs = 10_100L)
        monitor.onReady(playWhenReady = true, nowMs = 11_000L)

        monitor.onBuffering(playWhenReady = true, nowMs = 20_000L)
        val decision = monitor.onBuffering(playWhenReady = true, nowMs = 25_000L)

        assertEquals(SlowBufferReason.ContinuousBufferTooLong, decision?.reason)
    }

    @Test
    fun pausedBufferingIsIgnored() {
        val monitor = monitor()

        assertNull(monitor.onBuffering(playWhenReady = false, nowMs = 0L))
        val result = monitor.onReady(playWhenReady = false, nowMs = 10_000L)

        assertNull(result.decision)
        assertFalse(result.shouldRecordPlaybackSuccess)
    }

    @Test
    fun startupRecoveredAfterThresholdDoesNotTriggerLateSwitch() {
        val monitor = monitor()
        monitor.onBuffering(true, 0)
        val result = monitor.onReady(true, 6_000)
        assertNull(result.decision)
        assertTrue(result.shouldRecordPlaybackSuccess)
    }

    @Test
    fun alreadyReportedTimeoutIsNotReportedAgainOnRecovery() {
        val monitor = monitor()
        monitor.onBuffering(true, 0)
        assertEquals(SlowBufferReason.StartupTooLong, monitor.onBuffering(true, 5_000)?.reason)
        assertNull(monitor.onBuffering(true, 5_100))
        assertNull(monitor.onReady(true, 6_000).decision)
    }

    @Test
    fun previousShortBuffersExpireBeforeTheNextBuffer() {
        val monitor = monitor()
        monitor.onReady(true, 0)
        repeat(3) { index ->
            val time = (index + 1) * 10_000L
            monitor.onBuffering(true, time)
            monitor.onReady(true, time + 1_000)
        }
        assertNull(monitor.onBuffering(true, 100_000))
    }

    @Test
    fun seekAndPauseDoNotTriggerDeferredFrequentBufferSwitch() {
        val monitor = monitor()
        monitor.onReady(true, 0)
        repeat(3) { index ->
            val time = (index + 1) * 10_000L
            monitor.onBuffering(true, time)
            monitor.onReady(true, time + 1_000)
        }
        assertNull(monitor.onBuffering(false, 32_000))
        monitor.onSeekStarted(33_000)
        assertNull(monitor.onBuffering(true, 34_000))
        assertNull(monitor.onReady(true, 40_000).decision)
    }
}
