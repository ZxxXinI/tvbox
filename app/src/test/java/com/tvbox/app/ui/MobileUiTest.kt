package com.tvbox.app.ui

import android.content.pm.ActivityInfo
import androidx.compose.ui.unit.dp
import com.tvbox.app.domain.AppSettings
import com.tvbox.app.domain.DeviceMode
import com.tvbox.app.domain.TvTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MobileUiTest {
    private val tv = TvBoxUiState(appSettingsLoaded = true,
        appSettings = AppSettings(theme = TvTheme.Cinema, deviceMode = DeviceMode.Television))
    private val phone = tv.copy(appSettings = tv.appSettings.copy(deviceMode = DeviceMode.Mobile))

    @Test fun savedDeviceModeInsteadOfThemeChoosesMobileLayout() {
        assertFalse(tv.useMobileLayout)
        assertTrue(tv.showCinemaNavigation)
        assertNull(tv.mobileDestination)
        assertFalse(phone.copy(appSettingsLoaded = false).useMobileLayout)
        TvTheme.entries.forEach { theme ->
            val state = phone.copy(appSettings = phone.appSettings.copy(theme = theme))
            assertTrue(state.useMobileLayout)
            assertEquals(MobileDestination.Home, state.mobileDestination)
        }
    }

    @Test fun bothSearchTabsShareOneBottomDestinationAndPlayersHideTheBar() {
        assertEquals(MobileDestination.Search, phone.copy(screen = TvScreen.Search).mobileDestination)
        assertEquals(MobileDestination.Search, phone.copy(screen = TvScreen.AiRecommend).mobileDestination)
        assertEquals(MobileDestination.Live, phone.copy(screen = TvScreen.PlatformLive).mobileDestination)
        assertEquals(MobileDestination.Settings, phone.copy(screen = TvScreen.Settings).mobileDestination)
        assertNull(phone.copy(screen = TvScreen.PlatformLive, platformLiveDestination = PlatformLiveDestination.Player).mobileDestination)
        assertNull(phone.copy(screen = TvScreen.Player).mobileDestination)
        assertNull(phone.copy(screen = TvScreen.Live).mobileDestination)
    }

    @Test fun portraitBrowseDoesNotTakeOverTheExistingPlayerOrientationPolicies() {
        assertEquals(ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE, tv.browseOrientation())
        assertEquals(ActivityInfo.SCREEN_ORIENTATION_PORTRAIT, phone.browseOrientation())
        assertEquals(ActivityInfo.SCREEN_ORIENTATION_PORTRAIT, phone.copy(screen = TvScreen.Detail).browseOrientation())
        assertNull(phone.copy(screen = TvScreen.Player).browseOrientation())
        assertNull(phone.copy(screen = TvScreen.Live).browseOrientation())
        assertNull(phone.copy(screen = TvScreen.PlatformLive, platformLiveDestination = PlatformLiveDestination.Player).browseOrientation())
        assertNull(tv.copy(screen = TvScreen.PlatformLive, platformLiveDestination = PlatformLiveDestination.Player).browseOrientation())
        assertEquals(ActivityInfo.SCREEN_ORIENTATION_PORTRAIT, phone.copy(screen = TvScreen.PlatformLive).browseOrientation())
        assertEquals(ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE, tv.copy(screen = TvScreen.PlatformLive).browseOrientation())
    }

    @Test fun typicalPhonesShowThreePostersAndNarrowWindowsShowTwo() {
        assertEquals(2, mobilePosterColumns(280.dp))
        assertEquals(3, mobilePosterColumns(328.dp))
        assertEquals(4, mobilePosterColumns(580.dp))
    }
}
