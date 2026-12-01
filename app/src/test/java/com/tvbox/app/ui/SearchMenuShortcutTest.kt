package com.tvbox.app.ui

import com.tvbox.app.data.PhoneSearchMode
import org.junit.Assert.*
import org.junit.Test

class SearchMenuShortcutTest {
    @Test fun opensInAiButDoesNotCarryAKeyPressBetweenInputPages() {
        val shortcut = SearchMenuShortcut()
        assertTrue(shortcut.keyDown(PhoneSearchMode.AiRecommend, 0))
        assertEquals(SearchShortcutResult(true, true), shortcut.keyUp(PhoneSearchMode.AiRecommend, false, false))
        shortcut.keyDown(PhoneSearchMode.Search, 0)
        assertEquals(SearchShortcutResult(true, false), shortcut.keyUp(PhoneSearchMode.AiRecommend, false, false))
    }

    @Test fun opensOnReleaseOnlyOnce() {
        val shortcut = SearchMenuShortcut()
        assertTrue(shortcut.keyDown(PhoneSearchMode.Search, 0))
        assertEquals(SearchShortcutResult(true, true), shortcut.keyUp(PhoneSearchMode.Search, false, false))
        assertEquals(SearchShortcutResult(true, false), shortcut.keyUp(PhoneSearchMode.Search, false, false))
    }

    @Test fun holdingMenuDoesNotRepeatOrRegenerateDialog() {
        val shortcut = SearchMenuShortcut()
        assertTrue(shortcut.keyDown(PhoneSearchMode.Search, 0))
        repeat(12) { assertTrue(shortcut.keyDown(PhoneSearchMode.Search, it + 1)) }
        assertTrue(shortcut.keyUp(PhoneSearchMode.Search, false, false).openScanner)
        shortcut.keyDown(PhoneSearchMode.Search, 0)
        assertFalse(shortcut.keyUp(PhoneSearchMode.Search, true, false).openScanner)
    }

    @Test fun playbackAndHomeMenuPassThrough() {
        val shortcut = SearchMenuShortcut()
        assertFalse(shortcut.keyDown(null, 0))
        assertEquals(SearchShortcutResult(false, false), shortcut.keyUp(null, false, false))
    }

    @Test fun releasingAfterPageChangeDoesNotTriggerPlaybackSpeed() {
        val shortcut = SearchMenuShortcut()
        shortcut.keyDown(PhoneSearchMode.Search, 0)
        assertTrue(shortcut.keyDown(null, 1))
        assertEquals(SearchShortcutResult(true, false), shortcut.keyUp(null, false, false))
        assertFalse(shortcut.keyDown(null, 0))
    }

    @Test fun cancelledOrBackgroundKeySequenceCannotOpenScanner() {
        val shortcut = SearchMenuShortcut()
        shortcut.keyDown(PhoneSearchMode.Search, 0)
        assertFalse(shortcut.keyUp(PhoneSearchMode.Search, false, true).openScanner)
        shortcut.keyDown(PhoneSearchMode.Search, 0)
        shortcut.reset()
        assertFalse(shortcut.keyUp(PhoneSearchMode.Search, false, false).openScanner)
    }

    @Test fun repeatedKeyFromAnotherPageDoesNotArmNewShortcut() {
        val shortcut = SearchMenuShortcut()
        shortcut.keyDown(null, 0)
        shortcut.keyDown(PhoneSearchMode.Search, 3)
        assertFalse(shortcut.keyUp(PhoneSearchMode.Search, false, false).openScanner)
    }

    @Test fun freshPlaybackPressRecoversFromLostSearchKeyUp() {
        val shortcut = SearchMenuShortcut()
        shortcut.keyDown(PhoneSearchMode.Search, 0)
        assertFalse(shortcut.keyDown(null, 0))
        assertEquals(SearchShortcutResult(false, false), shortcut.keyUp(null, false, false))
    }
}
