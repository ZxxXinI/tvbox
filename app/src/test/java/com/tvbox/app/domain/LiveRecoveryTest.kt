package com.tvbox.app.domain

import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LiveRecoveryTest {
    @Test
    fun eachAttemptGetsIndependentStartupAndRebufferDeadlines() {
        val settings = PlaybackBufferSettings(startupSeconds = 7, continuousSeconds = 12)
        repeat(2) {
            val monitor = PlaybackBufferMonitor.forPlayback(settings)
            monitor.onBuffering(true, 0)
            assertNull(monitor.onBuffering(true, 6_999))
            assertEquals(SlowBufferReason.StartupTooLong, monitor.onBuffering(true, 7_000)?.reason)
        }
        val monitor = PlaybackBufferMonitor.forPlayback(settings)
        monitor.onReady(true, 0)
        repeat(5) { index ->
            val time = 1_000L * index
            assertNull(monitor.onBuffering(true, time))
            monitor.onReady(true, time + 100)
        }
        assertNull(monitor.onBuffering(true, 5_000))
        assertNull(monitor.onBuffering(true, 16_999))
        assertEquals(SlowBufferReason.ContinuousBufferTooLong, monitor.onBuffering(true, 17_000)?.reason)
        val stall = LivePlaybackWatchdog(settings.continuousSeconds * 1_000L)
        assertFalse(stall.onSample(true, 0, 0))
        assertFalse(stall.onSample(true, 0, 11_999))
        assertTrue(stall.onSample(true, 0, 12_000))
    }

    @Test
    fun triesEachLineOnceThenRetriesLastLineTwice() = runBlocking {
        val calls = mutableListOf<Int>()
        runLiveRecovery(1, 3, true, { true }) { index, _, _ ->
            calls.add(index)
            LiveFailure.Playback
        }
        assertEquals(listOf(1, 2, 0, 0, 0), calls)
    }

    @Test
    fun disabledSwitchStaysOnSameLineAndAllowsOnlyOneHlsFallback() = runBlocking {
        val calls = mutableListOf<Pair<Int, Boolean>>()
        runLiveRecovery(1, 3, false, { true }) { index, hls, _ ->
            calls.add(index to hls)
            LiveFailure.UnrecognizedFormat
        }
        assertEquals(listOf(1 to false, 1 to true, 1 to true, 1 to true), calls)
    }

    @Test
    fun selectionChangeDiscardsAnOldFailureAndCancellationStopsDelayedRetry() = runBlocking {
        var attempts = 0
        var current = true
        runLiveRecovery(0, 3, true, { current }) { _, _, _ ->
            current = false
            attempts++
            LiveFailure.Playback
        }
        assertEquals(1, attempts)
        val job = launch(start = CoroutineStart.UNDISPATCHED) {
            runLiveRecovery(0, 1, true, { true }) { _, _, _ ->
                attempts++
                LiveFailure.Playback
            }
        }
        job.cancelAndJoin()
        assertEquals(2, attempts)
    }
}
