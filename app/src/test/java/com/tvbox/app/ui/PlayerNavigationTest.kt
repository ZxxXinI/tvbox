package com.tvbox.app.ui

import org.junit.Assert.*
import org.junit.Test

class PlayerNavigationTest {
    @Test fun allSettingChildrenReturnToSettingsBeforeControlBar() {
        playerSettingsPanels.forEach { child ->
            assertEquals(PlayerPanel.Settings, child.parentPanel())
            assertEquals(PlayerPanel.None, child.parentPanel().parentPanel())
        }
    }

    @Test fun speedPickerIsRemovedAndNoneIsStable() {
        assertFalse(PlayerPanel.entries.any { it.name == "Speeds" })
        assertEquals(PlayerPanel.None, PlayerPanel.Settings.parentPanel())
        assertEquals(PlayerPanel.None, PlayerPanel.None.parentPanel())
    }

    @Test fun settingsIncludeOutroNextToIntroAndPlaybackInfoAfterSources() {
        assertEquals(
            listOf(
                PlayerPanel.Picture, PlayerPanel.Intro, PlayerPanel.Outro,
                PlayerPanel.Episodes, PlayerPanel.Sources, PlayerPanel.Info,
            ),
            playerSettingsPanels,
        )
        assertEquals(playerSettingsPanels.size, playerSettingsPanels.distinct().size)
    }

    @Test fun settingsDrawerMatchesTelevisionChannelPanelWidth() {
        listOf(1920, 960, 640, 360).forEach { width ->
            assertEquals(260f, playerSettingsWidthDp(width), 0.001f)
        }
    }

    @Test fun settingsDrawerNeverExceedsAvailableWidth() {
        assertEquals(160f, playerSettingsWidthDp(160), 0.001f)
        assertEquals(0f, playerSettingsWidthDp(0), 0.001f)
        assertEquals(0f, playerSettingsWidthDp(-1), 0.001f)
    }
}
