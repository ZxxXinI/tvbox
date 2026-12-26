package com.tvbox.app.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PlatformLiveOrientationTest {
    private val portrait = PlatformLiveOrientation.Portrait
    private val landscape = PlatformLiveOrientation.Landscape

    @Test fun phoneStartsPortraitAndFollowsValidVideoDimensions() {
        assertEquals(portrait, platformLiveOrientation(mobile = true, detected = null, manual = null))
        assertEquals(portrait, platformLiveOrientationForAspect(requireNotNull(platformLiveDisplayAspect(720, 1280, 1f))))
        assertEquals(landscape, platformLiveOrientationForAspect(requireNotNull(platformLiveDisplayAspect(1280, 720, 1f))))
        assertEquals(portrait, platformLiveOrientationForAspect(1f))
    }

    @Test fun displayAspectUsesPixelRatioAndRejectsInvalidSizes() {
        assertEquals(portrait, platformLiveOrientationForAspect(requireNotNull(platformLiveDisplayAspect(1920, 1080, 0.5f))))
        assertNull(platformLiveDisplayAspect(0, 720, 1f))
        assertNull(platformLiveDisplayAspect(1280, -1, 1f))
        assertNull(platformLiveDisplayAspect(1280, 720, Float.NaN))
        assertNull(platformLiveDisplayAspect(1280, 720, 0f))
    }

    @Test fun phoneCanOverrideAndReturnToAutomaticWithoutAffectingTelevision() {
        assertEquals(portrait, platformLiveOrientation(mobile = true, detected = landscape, manual = landscape.opposite()))
        assertEquals(landscape, platformLiveOrientation(mobile = true, detected = landscape, manual = null))
        assertEquals(landscape, platformLiveOrientation(mobile = false, detected = portrait, manual = portrait))
    }
}
