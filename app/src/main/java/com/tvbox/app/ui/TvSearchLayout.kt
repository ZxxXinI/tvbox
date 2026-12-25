package com.tvbox.app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.tvbox.app.ui.components.LocalShowShortcutKeyHints
import com.tvbox.app.ui.theme.TvColors

private val searchKeyRows = listOf("ABCDEFGHI", "JKLMNOPQR", "STUVWXYZ", "0123456789")

@Composable
internal fun TvSearchLayout(
    state: TvBoxUiState,
    actions: TvBoxViewModel,
    fieldValue: TextFieldValue,
    onEdit: ((TextFieldValue) -> TextFieldValue) -> Unit,
    onSuggestion: (String) -> Boolean,
    searchFocus: FocusRequester,
    returnFocus: ReturnFocus,
    grid: LazyGridState,
) {
    val controls = remember(searchFocus) { List(4) { FocusRequester() } + searchFocus }
    val keyboard = remember { searchKeyRows.map { row -> List(row.length) { FocusRequester() } } }
    val focusRows = remember(controls, keyboard) { listOf(controls) + keyboard }
    val firstLetter = keyboard.first().first()
    val firstResult = remember { FocusRequester() }
    val firstSuggestion = remember { FocusRequester() }
    var previousLeft by remember { mutableStateOf(firstLetter) }
    val suggestions = state.searchTitleSuggestions.takeUnless { state.phoneSearchDialogVisible }.orEmpty()
    val hasResults = state.searchResults.isNotEmpty()
    val hasResultEntry = hasResults || !state.searchLoading && state.searchError != null
    val rightEntry = when {
        suggestions.isNotEmpty() -> firstSuggestion
        hasResultEntry -> firstResult
        else -> FocusRequester.Cancel
    }
    val menuHint = LocalShowShortcutKeyHints.current
    LaunchedEffect(Unit) {
        if (returnFocus.lastKey == null && !state.phoneSearchDialogVisible) firstLetter.requestPlayerControlFocus()
    }

    fun adjacentRow(row: Int, index: Int, adjacent: Int): FocusRequester {
        if (adjacent !in focusRows.indices) return FocusRequester.Cancel
        val candidates = focusRows[adjacent]
        return candidates[((index + 0.5f) * candidates.size / focusRows[row].size).toInt().coerceIn(candidates.indices)]
    }

    fun leftPaneKey(row: Int, index: Int): Modifier {
        val keys = focusRows[row]
        val focus = keys[index]
        return Modifier.focusRequester(focus)
            .onFocusChanged { if (it.isFocused) previousLeft = focus }
            .focusProperties {
                up = adjacentRow(row, index, row - 1)
                down = adjacentRow(row, index, row + 1)
                left = keys.getOrNull(index - 1) ?: FocusRequester.Cancel
                right = keys.getOrNull(index + 1) ?: rightEntry
            }
    }

    Column(Modifier.fillMaxSize()) {
        Text("搜索", style = MaterialTheme.typography.headlineLarge)
        Spacer(Modifier.height(12.dp))
        BoxWithConstraints(Modifier.fillMaxWidth().weight(1f)) {
            val compactHeight = maxHeight < 380.dp
            val compactWidth = maxWidth < 840.dp
            val gap = if (compactWidth) 16.dp else 24.dp
            val keyGap = if (compactWidth) 4.dp else 7.dp
            val keyHeight = if (compactHeight) 36.dp else 49.dp
            val suggestionHeight = maxHeight * 0.36f
            val resultWidth = (maxWidth - gap) * 0.57f
            val fontScale = state.appSettings.fontScale.typographyScale
            val actionHeight = if (compactHeight) 46.dp else 58.dp
            Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(gap)) {
                Column(
                    Modifier.weight(0.43f).fillMaxHeight().verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(if (compactHeight) 8.dp else 12.dp),
                ) {
                    TvQueryDisplay(fieldValue, compactHeight)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(keyGap)) {
                        TvSearchTile(
                            "扫码输入", actions::openPhoneSearchDialog, leftPaneKey(0, 0).width((64 * fontScale + 12).dp),
                            minHeight = actionHeight,
                            hint = if (menuHint) "菜单键" else null,
                        )
                        TvSearchTile("‹", { onEdit { it.moveSearchCaret(-1) } }, leftPaneKey(0, 1).weight(1f),
                            minHeight = actionHeight, description = "光标左移")
                        TvSearchTile("›", { onEdit { it.moveSearchCaret(1) } }, leftPaneKey(0, 2).weight(1f),
                            minHeight = actionHeight, description = "光标右移")
                        TvSearchTile("⌫", { onEdit { it.deleteSearchCharacter() } }, leftPaneKey(0, 3).weight(1f),
                            minHeight = actionHeight, description = "删除光标左边的字符")
                        TvSearchTile(
                            "搜索", { if (!state.searchLoading) actions.submitSearch() },
                            leftPaneKey(0, 4).width((32 * fontScale + 18).dp),
                            minHeight = actionHeight,
                        )
                    }
                    Spacer(Modifier.height(if (compactHeight) 0.dp else 6.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(keyGap)) {
                        searchKeyRows.forEachIndexed { rowIndex, row ->
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(keyGap)) {
                                row.forEachIndexed { index, character ->
                                    TvSearchTile(
                                        character.toString(), { onEdit { it.insertSearchCharacter(character) } },
                                        leftPaneKey(rowIndex + 1, index).weight(1f),
                                        minHeight = keyHeight,
                                        keyLabel = true,
                                    )
                                }
                            }
                        }
                    }
                }
                Column(Modifier.weight(0.57f).fillMaxHeight()) {
                    if (suggestions.isNotEmpty()) {
                        Text("片名联想", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(8.dp))
                        Column(
                            Modifier.heightIn(max = suggestionHeight).verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            suggestions.forEachIndexed { index, title ->
                                val last = index == suggestions.lastIndex
                                TvSearchTile(
                                    title,
                                    {
                                        if (onSuggestion(title)) searchFocus.requestFocus()
                                    },
                                    (if (index == 0) Modifier.focusRequester(firstSuggestion) else Modifier)
                                        .fillMaxWidth().focusProperties {
                                            left = previousLeft
                                            if (index == 0) up = FocusRequester.Cancel
                                            if (last) down = if (hasResultEntry) firstResult else FocusRequester.Cancel
                                        },
                                    minHeight = if (compactHeight) 34.dp else 44.dp,
                                    alignStart = true,
                                )
                            }
                        }
                        Spacer(Modifier.height(12.dp))
                        HorizontalDivider(color = TvColors.Border)
                        Spacer(Modifier.height(12.dp))
                    }
                    Text("搜索结果", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(8.dp))
                    val minPosterWidth = 105.dp * fontScale
                    val columns = ((resultWidth + 12.dp) / (minPosterWidth + 12.dp)).toInt().coerceIn(2, 4)
                    SearchResultsPane(
                        state, actions, returnFocus, grid, Modifier.weight(1f).fillMaxWidth(),
                        tvColumns = columns, entryFocus = firstResult, leftFocus = { previousLeft },
                    )
                }
            }
        }
    }
}

@Composable
private fun TvQueryDisplay(value: TextFieldValue, compact: Boolean) {
    val scroll = rememberScrollState()
    val style = if (compact) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleLarge
    var layout by remember(value.text) { mutableStateOf<TextLayoutResult?>(null) }
    val caret = layout?.getCursorRect(value.selection.end.coerceIn(0, value.text.length))
    val scrollbarMargin = 2
    LaunchedEffect(caret, scroll.maxValue, scroll.viewportSize) {
        val bounds = caret ?: return@LaunchedEffect
        val x = bounds.left.toInt()
        val viewport = scroll.viewportSize
        if (viewport <= 0) return@LaunchedEffect
        if (x < scroll.value) scroll.scrollTo((x - scrollbarMargin).coerceAtLeast(0))
        else if (x + scrollbarMargin >= scroll.value + viewport) {
            scroll.scrollTo((x + scrollbarMargin - viewport).coerceIn(0, scroll.maxValue))
        }
    }
    val shape = RoundedCornerShape(9.dp)
    val accent = TvColors.Accent
    Surface(
        Modifier.fillMaxWidth().heightIn(min = if (compact) 42.dp else 58.dp),
        shape = shape, color = TvColors.Surface, border = BorderStroke(1.dp, TvColors.Border),
    ) {
        Box(Modifier.padding(horizontal = 12.dp, vertical = 6.dp), contentAlignment = Alignment.CenterStart) {
            if (value.text.isEmpty()) {
                Text("影片名称、拼音或首字母", style = style, color = TvColors.TextSecondary, maxLines = 1,
                    overflow = TextOverflow.Ellipsis)
            } else {
                Box(Modifier.fillMaxWidth().horizontalScroll(scroll)) {
                    Text(
                        value.text,
                        modifier = Modifier.drawWithContent {
                            drawContent()
                            caret?.let {
                                drawLine(accent, Offset(it.left, it.top), Offset(it.left, it.bottom), 2.dp.toPx())
                            }
                        }.padding(end = 3.dp),
                        style = style,
                        maxLines = 1,
                        softWrap = false,
                        onTextLayout = { layout = it },
                    )
                }
            }
        }
    }
}

@Composable
private fun TvSearchTile(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier,
    minHeight: Dp,
    hint: String? = null,
    description: String? = null,
    alignStart: Boolean = false,
    keyLabel: Boolean = false,
) {
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(8.dp)
    val accent = TvColors.Accent
    val filled = focused && hint == null
    Surface(
        modifier = modifier.heightIn(min = minHeight)
            .clip(shape)
            .onFocusChanged { focused = it.isFocused }
            .then(if (description == null) Modifier else Modifier.semantics { contentDescription = description })
            .clickable(role = Role.Button, onClick = onClick),
        color = if (filled) accent else TvColors.SurfaceRaised,
        contentColor = if (filled) MaterialTheme.colorScheme.onPrimary else TvColors.TextPrimary,
        shape = shape,
        border = if (focused) BorderStroke(2.dp, TvColors.AccentStrong) else null,
    ) {
        Column(
            Modifier.padding(horizontal = if (alignStart) 12.dp else 2.dp, vertical = 3.dp),
            horizontalAlignment = if (alignStart) Alignment.Start else Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text(
                label,
                style = if (description != null || keyLabel) MaterialTheme.typography.titleMedium
                    else MaterialTheme.typography.labelLarge,
                fontWeight = if (focused) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (hint != null) Text(hint, style = MaterialTheme.typography.labelSmall, color = accent, maxLines = 1)
        }
    }
}
