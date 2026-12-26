package com.tvbox.app.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class DeviceLiveRecoveryTest {
    @Test fun switchCandidatesBeforeRefreshingAndStopAfterOneRefresh() {
        assertEquals(DeviceLiveRecovery.NextCandidate, nextDeviceLiveRecovery(0, 3, false))
        assertEquals(DeviceLiveRecovery.NextCandidate, nextDeviceLiveRecovery(1, 3, true))
        assertEquals(DeviceLiveRecovery.RefreshOnce, nextDeviceLiveRecovery(2, 3, false))
        assertEquals(DeviceLiveRecovery.Stop, nextDeviceLiveRecovery(2, 3, true))
        assertEquals(DeviceLiveRecovery.Stop, nextDeviceLiveRecovery(0, 1, true))
    }
}
