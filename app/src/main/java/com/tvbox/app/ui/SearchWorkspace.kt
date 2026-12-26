package com.tvbox.app.ui

import android.view.KeyEvent as AndroidKeyEvent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleStartEffect
import com.tvbox.app.ui.components.LocalShowShortcutKeyHints
import com.tvbox.app.ui.components.PageSurface
import com.tvbox.app.ui.components.ShortcutKeyLabel
import com.tvbox.app.ui.theme.TvColors

internal enum class SearchMode(val destination: TvScreen, val label: String, val shortcut: Int) {
    Title(TvScreen.Search, "片名搜索", 2),
    Ai(TvScreen.AiRecommend, "AI 推荐", 3),
}

internal val TvScreen.searchMode: SearchMode?
    get() = SearchMode.entries.firstOrNull { it.destination == this }

internal fun searchModeForKey(keyCode: Int): SearchMode? = when (keyCode) {
    AndroidKeyEvent.KEYCODE_2, AndroidKeyEvent.KEYCODE_NUMPAD_2 -> SearchMode.Title
    AndroidKeyEvent.KEYCODE_3, AndroidKeyEvent.KEYCODE_NUMPAD_3 -> SearchMode.Ai
    else -> null
}

@Composable
internal fun SearchWorkspace(
    mode: SearchMode,
    state: TvBoxUiState,
    actions: TvBoxViewModel,
    content: @Composable (entry: FocusRequester, tabs: FocusRequester, autoFocus: Boolean, editing: (Boolean) -> Unit) -> Unit,
) {
    val tabs = remember { SearchMode.entries.associateWith { FocusRequester() } }
    val entry = remember(mode) { FocusRequester() }
    val back = remember { FocusRequester() }
    var keepFocusOnTab by remember { mutableStateOf<SearchMode?>(null) }
    var editingMode by remember { mutableStateOf<SearchMode?>(null) }
    val activeTab = tabs.getValue(mode)
    LifecycleStartEffect(actions) { onStopOrDispose { actions.clearSearchTitleSuggestions() } }
    LaunchedEffect(mode) {
        if (keepFocusOnTab == mode) activeTab.requestPlayerControlFocus()
    }
    if (state.phoneSearchDialogVisible) PhoneSearchDialog(state, actions)

    if (state.useMobileLayout) {
        Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
            MobilePageHeading("搜索")
            Row(Modifier.fillMaxWidth().selectableGroup()) {
                SearchMode.entries.forEach { tab ->
                    MobileUnderlineTab(tab.label, tab == mode, {
                        if (tab != mode) actions.openSearchMode(tab)
                    }, Modifier.weight(1f))
                }
            }
            HorizontalDivider(color = TvColors.Border)
            Box(Modifier.weight(1f).fillMaxWidth().padding(top = 12.dp)) {
                content(entry, activeTab, false) {}
            }
        }
        return
    }
    PageSurface { padding ->
        BoxWithConstraints(
            Modifier.fillMaxSize().padding(padding).onPreviewKeyEvent { event ->
                if (editingMode == mode || state.phoneSearchDialogVisible || state.updateDialogVisible) {
                    return@onPreviewKeyEvent false
                }
                val target = searchModeForKey(event.nativeKeyEvent.keyCode) ?: return@onPreviewKeyEvent false
                if (event.type == KeyEventType.KeyUp && !event.nativeKeyEvent.isCanceled && target != mode) {
                    keepFocusOnTab = null
                    actions.openSearchMode(target)
                }
                true
            },
        ) {
            val compact = maxWidth < 540.dp || maxHeight < 340.dp
            val showHelp = maxWidth >= 680.dp && maxHeight >= 500.dp && LocalShowShortcutKeyHints.current
            val gap = if (compact) 8.dp else 12.dp
            Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(gap)) {
                Row(
                    Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (!compact) {
                        Box(
                            Modifier.size(36.dp).clip(RoundedCornerShape(9.dp)).background(TvColors.AccentSoft),
                            contentAlignment = Alignment.Center,
                        ) {
                            SearchToolbarGlyph(SearchToolbarIcon.Brand, TvColors.Accent)
                        }
                        Text("TVBox", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Box(Modifier.size(1.dp, 26.dp).background(TvColors.Border))
                    }
                    Text(
                        "搜索", Modifier.weight(1f),
                        style = if (compact) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.headlineMedium,
                    )
                    SettingsActionButton(
                        "返回", actions::goBack, modifier = Modifier.focusRequester(back).focusProperties { down = activeTab },
                    )
                }
                HorizontalDivider(color = TvColors.Border)
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).selectableGroup(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    SearchMode.entries.forEach { tab ->
                        SearchModeTab(
                            tab, selected = mode == tab, compact = compact,
                            modifier = Modifier.focusRequester(tabs.getValue(tab)).focusProperties {
                                val other = tabs.getValue(if (tab == SearchMode.Title) SearchMode.Ai else SearchMode.Title)
                                left = if (tab == SearchMode.Ai) other else FocusRequester.Cancel
                                right = if (tab == SearchMode.Title) other else FocusRequester.Cancel
                                up = back
                                down = entry
                            },
                            onSelect = {
                                if (tab != mode) {
                                    keepFocusOnTab = tab
                                    actions.openSearchMode(tab)
                                } else runCatching { entry.requestFocus() }
                            },
                        )
                    }
                }
                HorizontalDivider(color = TvColors.Border)
                Box(Modifier.weight(1f).fillMaxWidth()) {
                    content(entry, activeTab, keepFocusOnTab != mode) { focused ->
                        if (focused) editingMode = mode else if (editingMode == mode) editingMode = null
                    }
                }
                if (showHelp) {
                    HorizontalDivider(color = TvColors.Border)
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text("方向键移动焦点 · 确认选择", style = MaterialTheme.typography.labelSmall, color = TvColors.TextSecondary)
                        Text(
                            if (mode == SearchMode.Title) "片名、拼音、首字母均可输入"
                            else "仅在主动提交找片需求时调用大模型",
                            style = MaterialTheme.typography.labelSmall, color = TvColors.TextSecondary,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchModeTab(mode: SearchMode, selected: Boolean, compact: Boolean, modifier: Modifier, onSelect: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(9.dp)
    Surface(
        modifier = modifier.onFocusChanged { focused = it.isFocused }.clip(shape)
            .selectable(selected = selected, onClick = onSelect, role = Role.Tab),
        shape = shape,
        color = if (selected) TvColors.AccentSoft else TvColors.Surface,
        border = BorderStroke(
            if (focused) 2.dp else 1.dp,
            if (focused) TvColors.Accent else if (selected) TvColors.Accent.copy(alpha = 0.5f) else TvColors.Border,
        ),
    ) {
        Column {
            Row(
                Modifier.heightIn(min = if (compact) 40.dp else 47.dp)
                    .padding(horizontal = if (compact) 10.dp else 14.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(if (compact) 5.dp else 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val tint = if (selected || focused) TvColors.AccentStrong else TvColors.TextSecondary
                SearchToolbarGlyph(if (mode == SearchMode.Title) SearchToolbarIcon.Search else SearchToolbarIcon.Ai, tint, 19.dp)
                Text(
                    mode.label, style = MaterialTheme.typography.titleSmall, color = tint,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium, maxLines = 1,
                )
                ShortcutKeyLabel(mode.shortcut)
            }
            Box(
                Modifier.padding(start = 14.dp).size(width = 25.dp, height = 2.dp)
                    .background(if (selected) TvColors.Accent else androidx.compose.ui.graphics.Color.Transparent),
            )
        }
    }
}
