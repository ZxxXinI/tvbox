package com.tvbox.app.ui

import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.yield
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RemoteSeekRepeaterTest {
    private val backward = RemoteSeekDirection.Backward
    private val forward = RemoteSeekDirection.Forward
    private val left = 21
    private val right = 22

    @Test
    fun tapMovesOneStepAndLeftoverAndroidRepeatsDoNotStartAnotherHold() = runBlocking {
        val previews = mutableListOf<RemoteSeekPreview?>()
        val repeater = RemoteSeekRepeater(this, onPreview = { previews.add(it) })
        repeater.press(right, forward, false, 60_000, 120_000)
        assertEquals(RemoteSeekPreview(70_000, forward), repeater.release(right, canceled = false))
        repeater.press(right, forward, true, 70_000, 120_000)
        assertNull(repeater.release(right, canceled = false))
        assertEquals(listOf(RemoteSeekPreview(70_000, forward), null), previews)
    }

    @Test
    fun holdContinuesAtTenSecondStepsWithoutAndroidRepeatsAndStopsAtRelease() = runBlocking {
        val clock = Channel<Long>(Channel.UNLIMITED)
        val ticks = Channel<Unit>()
        val preview = Channel<RemoteSeekPreview?>(Channel.UNLIMITED)
        val repeater = RemoteSeekRepeater(this, wait = { clock.send(it); ticks.receive() }, onPreview = { preview.trySend(it) })
        try {
            withTimeout(2_000) {
                repeater.press(right, forward, false, 60_000, 120_000)
                assertEquals(70_000L, preview.receive()?.positionMs)
                assertEquals(350L, clock.receive())
                repeater.press(right, forward, true, 60_000, 120_000)
                repeat(3) { index ->
                    ticks.send(Unit)
                    assertEquals(80_000L + index * 10_000L, preview.receive()?.positionMs)
                    assertEquals(150L, clock.receive())
                }
                assertEquals(RemoteSeekPreview(100_000, forward), repeater.release(right, canceled = false))
                assertNull(preview.receive())
                yield()
                assertTrue(preview.tryReceive().isFailure)
            }
        } finally {
            repeater.cancel()
        }
    }

    @Test
    fun directionChangeIgnoresOldKeyUpAndBoundsClampInBothDirections() = runBlocking {
        val repeater = RemoteSeekRepeater(this) {}
        repeater.press(left, backward, false, 3_000, 12_000)
        assertEquals(RemoteSeekPreview(0, backward), repeater.release(left, canceled = false))
        repeater.press(right, forward, false, 3_000, 12_000)
        assertEquals(RemoteSeekPreview(12_000, forward), repeater.release(right, canceled = false))
        repeater.press(right, forward, false, 20_000, 120_000)
        repeater.press(left, backward, false, 20_000, 120_000)
        assertNull(repeater.release(right, canceled = false))
        assertEquals(RemoteSeekPreview(20_000, backward), repeater.release(left, canceled = false))
    }

    @Test
    fun cancelledPressOrFocusLossNeverCommits() = runBlocking {
        val previews = mutableListOf<RemoteSeekPreview?>()
        val repeater = RemoteSeekRepeater(this, onPreview = { previews.add(it) })
        repeater.press(left, backward, false, 80_000, 120_000)
        assertNull(repeater.release(left, canceled = true))
        repeater.press(right, forward, false, 80_000, 120_000)
        repeater.cancel()
        assertNull(repeater.release(right, canceled = false))
        assertEquals(listOf(RemoteSeekPreview(70_000, backward), null, RemoteSeekPreview(90_000, forward), null), previews)
    }
}
