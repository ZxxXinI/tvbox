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
        runLiveRecovery(1, 3, true, { true }, { 0 }) { index, _, _, _ ->
            calls.add(index)
            LiveFailure.Playback
        }
        assertEquals(listOf(1, 2, 0, 0, 0), calls)
    }

    @Test
    fun disabledSwitchStaysOnSameLineAndAllowsOnlyOneHlsFallback() = runBlocking {
        val calls = mutableListOf<Pair<Int, Boolean>>()
        runLiveRecovery(1, 3, false, { true }, { 0 }) { index, hls, _, _ ->
            calls.add(index to hls)
            LiveFailure.UnrecognizedFormat
        }
        assertEquals(listOf(1 to false, 1 to true, 1 to true, 1 to true), calls)
    }

    @Test
    fun hlsFallbackSharesStartupClockAndNextLineStartsFresh() = runBlocking {
        var now = 100L
        var current = true
        val starts = mutableListOf<Long>()
        runLiveRecovery(0, 2, true, { current }, { now }) { index, forceHls, started, _ ->
            starts.add(started)
            now += 3_000
            if (index == 1) current = false
            if (index == 0 && !forceHls) LiveFailure.UnrecognizedFormat else LiveFailure.Playback
        }
        assertEquals(listOf(100L, 100L, 6_100L), starts)
    }

    @Test
    fun selectionChangeDiscardsAnOldFailureAndCancellationStopsDelayedRetry() = runBlocking {
        var attempts = 0
        var current = true
        runLiveRecovery(0, 3, true, { current }, { 0 }) { _, _, _, _ ->
            current = false
            attempts++
            LiveFailure.Playback
        }
        assertEquals(1, attempts)
        val job = launch(start = CoroutineStart.UNDISPATCHED) {
            runLiveRecovery(0, 1, true, { true }, { 0 }) { _, _, _, _ ->
                attempts++
                LiveFailure.Playback
            }
        }
        job.cancelAndJoin()
        assertEquals(2, attempts)
    }
}
