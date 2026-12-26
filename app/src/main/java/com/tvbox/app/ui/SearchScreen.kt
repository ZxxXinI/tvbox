package com.tvbox.app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.HorizontalDivider
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Surface
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.tvbox.app.domain.DeviceMode
import com.tvbox.app.ui.components.ErrorState
import com.tvbox.app.ui.components.LoadingState
import com.tvbox.app.ui.components.LocalShowShortcutKeyHints
import com.tvbox.app.ui.components.MoviePosterCard
import com.tvbox.app.ui.components.tvFocusScale
import com.tvbox.app.ui.theme.TvColors
import com.tvbox.app.ui.theme.TvLayout

@Composable
internal fun TitleSearchContent(
    state: TvBoxUiState,
    actions: TvBoxViewModel,
    entryFocus: FocusRequester,
    tabsFocus: FocusRequester,
    autoFocus: Boolean,
    onEditingFocus: (Boolean) -> Unit,
) {
    val grid = rememberLazyGridState()
    val returnFocus = rememberReturnFocus()
    val searchButtonFocus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    var handledPhoneNonce by rememberSaveable { mutableIntStateOf(0) }
    LaunchedEffect(state.phoneSearchCompletedNonce, state.phoneSearchDialogVisible,
        state.searchResults.isNotEmpty(), state.searchLoading) {
        if (state.phoneSearchCompletedNonce == 0 || state.phoneSearchCompletedNonce == handledPhoneNonce ||
            state.phoneSearchDialogVisible) return@LaunchedEffect
        if (state.searchResults.isNotEmpty()) {
            grid.scrollToItem(0)
            if (state.useMobileLayout) {
                handledPhoneNonce = state.phoneSearchCompletedNonce
                return@LaunchedEffect
            }
            val first = state.searchResults.first()
            for (attempt in 0..12) {
                withFrameNanos { }
                if (returnFocus.request("${first.apiLineId}:${first.id}")) {
                    handledPhoneNonce = state.phoneSearchCompletedNonce
                    break
                }
            }
        } else if (!state.searchLoading) {
            if (!state.useMobileLayout) searchButtonFocus.requestPlayerControlFocus()
            handledPhoneNonce = state.phoneSearchCompletedNonce
        }
    }
    var savedQuery by rememberSaveable { mutableStateOf(state.searchQuery) }
    var fieldValue by remember { mutableStateOf(queryFieldValue(state.searchQuery)) }
    LaunchedEffect(state.searchQuery) {
        if (fieldValue.text != state.searchQuery) {
            fieldValue = queryFieldValue(state.searchQuery)
        }
        if (savedQuery != state.searchQuery) {
            returnFocus.reset()
            grid.scrollToItem(0)
            savedQuery = state.searchQuery
        }
    }
    if (autoFocus) {
        RestoreGridFocus(returnFocus, grid, state.searchResults.mapIndexed { index, item -> "${item.apiLineId}:${item.id}" to index })
    }
    val onEdit: (TextFieldValue) -> Unit = { value ->
        if (value.text != fieldValue.text) actions.editSearchQuery(value.text)
        fieldValue = value
    }
    val onSuggestion: (String) -> Boolean = { title ->
        actions.selectSearchTitleSuggestion(title).also { selected ->
            if (selected) {
                fieldValue = queryFieldValue(title)
                keyboard?.hide()
            }
        }
    }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        if (state.useMobileLayout) {
            MobileTitleSearch(state, actions, fieldValue, onEdit, onSuggestion, returnFocus, grid)
        } else if (state.appSettings.deviceMode == DeviceMode.Television && maxWidth >= 600.dp && maxHeight >= 190.dp) {
            TvSearchLayout(
                state, actions, fieldValue, { edit -> onEdit(edit(fieldValue)) }, onSuggestion,
                searchButtonFocus, returnFocus, grid, entryFocus, tabsFocus, autoFocus,
            )
        } else {
            TouchSearchLayout(
                state, actions, fieldValue, onEdit, onSuggestion, searchButtonFocus, returnFocus, grid,
                entryFocus, tabsFocus, onEditingFocus,
            )
        }
    }
}

@Composable
private fun MobileTitleSearch(
    state: TvBoxUiState, actions: TvBoxViewModel, fieldValue: TextFieldValue, onEdit: (TextFieldValue) -> Unit,
    onSuggestion: (String) -> Boolean, returnFocus: ReturnFocus, grid: LazyGridState,
) {
    val keyboard = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    val submit = {
        keyboard?.hide()
        focusManager.clearFocus()
        actions.submitSearch()
    }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val contentWidth = maxWidth
        val suggestionsHeight = (maxHeight * 0.39f).coerceIn(44.dp, 212.dp)
        Column(Modifier.fillMaxSize()) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically) {
                SearchIconButton(SearchToolbarIcon.Qr, actions::openPhoneSearchDialog, Modifier.width(48.dp), height = 54.dp)
                OutlinedTextField(
                    value = fieldValue, onValueChange = onEdit, modifier = Modifier.weight(1f).height(54.dp),
                    placeholder = { Text("影片名称、拼音或首字母", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    shape = RoundedCornerShape(10.dp), singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { submit() }),
                )
                SearchIconButton(SearchToolbarIcon.Search, submit, Modifier.width(48.dp), height = 54.dp,
                    enabled = fieldValue.text.isNotBlank() && !state.searchLoading, emphasized = true)
            }
            if (state.searchTitleSuggestions.isNotEmpty() && !state.phoneSearchDialogVisible) {
                Text("片名联想", Modifier.padding(top = 12.dp), style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold)
                LazyColumn(Modifier.fillMaxWidth().heightIn(max = suggestionsHeight)) {
                    items(state.searchTitleSuggestions, key = { it }) { title ->
                        Row(
                            Modifier.fillMaxWidth().heightIn(min = 44.dp).clickable {
                                if (onSuggestion(title)) focusManager.clearFocus()
                            }.padding(horizontal = 6.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(title, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium,
                                maxLines = 2, overflow = TextOverflow.Ellipsis)
                            Text("›", color = TvColors.TextSecondary)
                        }
                        HorizontalDivider(color = TvColors.Border)
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            if (state.searchResults.isNotEmpty()) Text(
                "搜索结果", Modifier.padding(bottom = 4.dp), style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
            SearchResultsPane(state, actions, returnFocus, grid, Modifier.weight(1f).fillMaxWidth(),
                mobileColumns = mobilePosterColumns(contentWidth))
        }
    }
}

@Composable
private fun TouchSearchLayout(
    state: TvBoxUiState,
    actions: TvBoxViewModel,
    fieldValue: TextFieldValue,
    onEdit: (TextFieldValue) -> Unit,
    onSuggestion: (String) -> Boolean,
    searchButtonFocus: FocusRequester,
    returnFocus: ReturnFocus,
    grid: LazyGridState,
    entryFocus: FocusRequester,
    tabsFocus: FocusRequester,
    onEditingFocus: (Boolean) -> Unit,
) {
    val inputFocus = remember { FocusRequester() }
    val firstSuggestionFocus = remember { FocusRequester() }
    var inputWidth by remember { mutableIntStateOf(0) }
    var inputLeft by remember { mutableIntStateOf(0) }
    val density = LocalDensity.current
    val suggestions = state.searchTitleSuggestions
    val showSuggestions = suggestions.isNotEmpty() && inputWidth > 0 && !state.phoneSearchDialogVisible
    val hintSlotHeight = if (LocalShowShortcutKeyHints.current) (16 * state.appSettings.fontScale.typographyScale).dp else 0.dp
    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SearchIconButton(
                SearchToolbarIcon.Qr, actions::openPhoneSearchDialog,
                Modifier.width(52.dp).focusRequester(entryFocus).focusProperties { up = tabsFocus },
                height = 56.dp, hintSlotHeight = hintSlotHeight,
            )
            OutlinedTextField(
                value = fieldValue,
                onValueChange = onEdit,
                modifier = Modifier.weight(1f)
                    .focusRequester(inputFocus)
                    .focusProperties { up = tabsFocus }
                    .onFocusChanged { onEditingFocus(it.hasFocus) }
                    .onGloballyPositioned {
                        inputLeft = it.positionInParent().x.toInt()
                        inputWidth = it.size.width
                    }
                    .onPreviewKeyEvent { event ->
                        event.key == Key.DirectionDown && event.type == KeyEventType.KeyDown &&
                            showSuggestions && firstSuggestionFocus.requestFocus()
                    },
                singleLine = true,
                label = { Text("影片名称", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { actions.submitSearch() }),
            )
            SearchIconButton(
                SearchToolbarIcon.Search, actions::submitSearch,
                Modifier.width(52.dp).focusRequester(searchButtonFocus).focusProperties { up = tabsFocus },
                height = 56.dp, hintSlotHeight = hintSlotHeight, enabled = !state.searchLoading,
            )
        }
        if (showSuggestions) {
            Spacer(modifier = Modifier.height(10.dp))
            SearchTitleSuggestionRow(
                titles = suggestions,
                modifier = Modifier
                    .absoluteOffset(x = with(density) { inputLeft.toDp() })
                    .width(with(density) { inputWidth.toDp() }),
                firstFocus = firstSuggestionFocus,
                inputFocus = inputFocus,
                onSelect = { title ->
                    if (onSuggestion(title)) {
                        if (!state.searchLoading) searchButtonFocus.requestFocus()
                        else inputFocus.requestFocus()
                    }
                },
            )
        }
        Spacer(modifier = Modifier.height(16.dp))
        SearchResultsPane(state, actions, returnFocus, grid, Modifier.weight(1f).fillMaxWidth())
    }
}

@Composable
internal fun SearchResultsPane(
    state: TvBoxUiState,
    actions: TvBoxViewModel,
    returnFocus: ReturnFocus,
    grid: LazyGridState,
    modifier: Modifier = Modifier,
    tvColumns: Int? = null,
    entryFocus: FocusRequester? = null,
    leftFocus: (() -> FocusRequester)? = null,
    upFocus: FocusRequester? = null,
    mobileColumns: Int? = null,
) {
    val progress = state.searchTotalSources.takeIf { it > 0 }?.let { total ->
        buildString {
            append("已完成 ${state.searchCompletedSources}/$total 条线路 · 找到 ${state.searchResults.size} 个结果")
            if (state.searchFailedSources > 0) append(" · ${state.searchFailedSources} 条请求失败")
        }
    }
    val lastFirstVisibleIndex = (state.searchResults.lastIndex.coerceAtLeast(0) / (tvColumns ?: 1)) * (tvColumns ?: 1)
    Column(modifier) {
        when {
            state.searchLoading && state.searchResults.isEmpty() -> LoadingState(text = progress ?: "正在搜索多个影视来源")
            state.searchError != null && state.searchResults.isEmpty() && entryFocus != null -> {
                Text(state.searchError, style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.height(10.dp))
                SearchActionButton(
                    text = "重试",
                    onClick = actions::retrySearch,
                    modifier = Modifier.focusRequester(entryFocus).focusProperties {
                        left = leftFocus?.invoke() ?: FocusRequester.Default
                        if (upFocus != null) up = upFocus
                    },
                )
            }
            state.searchError != null && state.searchResults.isEmpty() -> ErrorState(
                message = state.searchError,
                onRetry = actions::retrySearch,
            )
            state.searchResults.isEmpty() && tvColumns != null -> Text(
                "输入关键词后，选择「搜索」。",
                color = TvColors.TextSecondary,
            )
            else -> {
                progress?.let {
                    Text(it, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
                    Spacer(Modifier.height(10.dp))
                }
                LazyVerticalGrid(
                    columns = (mobileColumns ?: tvColumns)?.let { GridCells.Fixed(it) } ?: GridCells.Adaptive(minSize = TvLayout.PosterGridMinWidth),
                    state = grid,
                    contentPadding = PaddingValues(start = 3.dp, end = 3.dp, top = 3.dp, bottom = 24.dp),
                    horizontalArrangement = Arrangement.spacedBy(if (mobileColumns != null) 10.dp else if (tvColumns == null) 18.dp else 12.dp),
                    verticalArrangement = Arrangement.spacedBy(if (mobileColumns == null) 18.dp else 12.dp),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    itemsIndexed(state.searchResults, key = { _, movie -> "${movie.apiLineId}-${movie.id}" }) { index, movie ->
                        val key = "${movie.apiLineId}:${movie.id}"
                        var cardModifier = returnFocus.modifier(key, index)
                        if (entryFocus != null && index == grid.firstVisibleItemIndex.coerceAtMost(lastFirstVisibleIndex)) {
                            cardModifier = cardModifier.focusRequester(entryFocus)
                        }
                        if (tvColumns != null) {
                            cardModifier = cardModifier.focusProperties {
                                if (leftFocus != null && index % tvColumns == 0) left = leftFocus()
                                if (upFocus != null && index < tvColumns) up = upFocus
                            }
                        }
                        val openMovie = {
                            returnFocus.mark(key, index)
                            actions.openDetail(movie.id, movie.apiLineId)
                        }
                        if (mobileColumns != null) MobileMovieTile(movie, openMovie, cardModifier)
                        else MoviePosterCard(movie, openMovie, cardModifier)
                    }
                }
            }
        }
    }
}

// 搜索页重新进入时，String 版输入框会以 TextRange.Zero 重建内部光标，
// 遥控器只有退格键，光标之后的旧关键词将无法删除；统一用光标在末尾的 TextFieldValue，
// 每次进入组合都从 searchQuery 重建，光标位置不落盘恢复。
private fun queryFieldValue(query: String): TextFieldValue =
    TextFieldValue(query, TextRange(query.length))

@Composable
private fun SearchTitleSuggestionRow(
    titles: List<String>,
    modifier: Modifier,
    firstFocus: FocusRequester,
    inputFocus: FocusRequester,
    onSelect: (String) -> Unit,
) {
    Surface(
        modifier = modifier,
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
    ) {
        Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
            Text("片名联想", style = MaterialTheme.typography.labelMedium, color = TvColors.TextSecondary)
            Spacer(Modifier.height(2.dp))
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()).padding(4.dp).focusGroup(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                titles.forEachIndexed { index, title ->
                    SearchActionButton(
                        text = title,
                        onClick = { onSelect(title) },
                        modifier = (if (index == 0) Modifier.focusRequester(firstFocus) else Modifier)
                            .focusProperties { up = inputFocus }
                            .widthIn(max = 240.dp),
                        shape = RoundedCornerShape(8.dp),
                        singleLine = true,
                    )
                }
            }
        }
    }
}

@Composable
private fun SearchActionButton(
    text: String,
    onClick: () -> Unit,
    enabled: Boolean = true,
    modifier: Modifier = Modifier,
    shape: RoundedCornerShape = RoundedCornerShape(50),
    singleLine: Boolean = false,
) {
    var focused by remember { mutableStateOf(false) }
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier
            .tvFocusScale(
                shape = shape,
                focusedBorder = TvColors.FocusRing,
            )
            .onFocusChanged { focused = enabled && (it.isFocused || it.hasFocus) },
        colors = ButtonDefaults.buttonColors(
            containerColor = if (focused) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
            contentColor = if (focused) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
        ),
        shape = shape,
        elevation = ButtonDefaults.buttonElevation(
            defaultElevation = 0.dp,
            focusedElevation = 10.dp,
        ),
    ) {
        Text(
            text = text,
            fontWeight = if (focused) FontWeight.Bold else FontWeight.Medium,
            maxLines = if (singleLine) 1 else Int.MAX_VALUE,
            overflow = if (singleLine) TextOverflow.Ellipsis else TextOverflow.Clip,
        )
    }
}
