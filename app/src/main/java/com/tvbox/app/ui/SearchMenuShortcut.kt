package com.tvbox.app.ui

import com.tvbox.app.data.PhoneSearchMode

internal data class SearchShortcutResult(val consumed: Boolean, val openScanner: Boolean)

// 只处理菜单键的一次完整按下／松开，避免长按、取消及跨页面松开产生误操作。
internal class SearchMenuShortcut {
    private var pressedMode: PhoneSearchMode? = null

    fun keyDown(mode: PhoneSearchMode?, repeatCount: Int): Boolean {
        if (repeatCount == 0) pressedMode = mode
        return mode != null || pressedMode != null
    }

    fun keyUp(mode: PhoneSearchMode?, dialogOpen: Boolean, cancelled: Boolean): SearchShortcutResult {
        val result = SearchShortcutResult(
            consumed = pressedMode != null || mode != null,
            openScanner = pressedMode != null && pressedMode == mode && !dialogOpen && !cancelled,
        )
        reset()
        return result
    }

    fun reset() { pressedMode = null }
}
