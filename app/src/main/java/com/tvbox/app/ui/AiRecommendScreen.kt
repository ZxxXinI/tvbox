package com.tvbox.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items as rowItems
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.tvbox.app.ui.components.ErrorState
import com.tvbox.app.ui.components.LoadingState
import com.tvbox.app.ui.components.LocalShowShortcutKeyHints
import com.tvbox.app.ui.components.tvFocusScale
import com.tvbox.app.ui.theme.TvColors

@Composable
internal fun AiRecommendContent(
    state: TvBoxUiState,
    actions: TvBoxViewModel,
    entryFocus: FocusRequester,
    tabsFocus: FocusRequester,
    autoFocus: Boolean,
    onEditingFocus: (Boolean) -> Unit,
) {
    if (!state.appSettingsLoaded || !state.aiConfigured) {
        if (state.appSettingsLoaded) {
            AiSetupRequiredState(entryFocus, tabsFocus, autoFocus, actions::openAiSettings)
        } else LoadingState("正在读取大模型设置")
        return
    }

    val inputEnabled = state.aiInputEnabled
    val resultFocus = rememberReturnFocus()
    val grid = rememberLazyGridState()
    val results = state.aiResults
    val focusKeys = results.mapIndexed { index, item ->
        "$index:${item.recommendation.name}:${item.recommendation.searchKeyword}"
    }
    LaunchedEffect(state.aiLoading) {
        if (state.aiLoading) {
            resultFocus.reset()
            grid.scrollToItem(0)
        }
    }
    if (autoFocus) RestoreGridFocus(resultFocus, grid, focusKeys.mapIndexed { index, id -> id to index })
    LaunchedEffect(autoFocus) {
        if (autoFocus && resultFocus.lastKey == null && !state.phoneSearchDialogVisible) {
            if (inputEnabled) entryFocus.requestPlayerControlFocus() else tabsFocus.requestPlayerControlFocus()
        }
    }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val compact = maxWidth < 680.dp || maxHeight < 330.dp
        val columns = (maxWidth / (225.dp * state.appSettings.fontScale.typographyScale)).toInt().coerceIn(1, 4)
        val hintHeight = if (LocalShowShortcutKeyHints.current) (16 * state.appSettings.fontScale.typographyScale).dp else 0.dp
        val controlsUp = Modifier.focusProperties { up = tabsFocus }
        val submit = { actions.submitAiRecommendation() }
        val input: @Composable () -> Unit = {
            Row(
                Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SearchIconButton(
                    SearchToolbarIcon.Qr, actions::openPhoneSearchDialog, Modifier.width(54.dp).then(controlsUp),
                    height = 56.dp, hintSlotHeight = hintHeight, enabled = inputEnabled,
                )
                OutlinedTextField(
                    state.aiQuery, actions::updateAiQuery,
                    modifier = Modifier.weight(1f).then(controlsUp).onFocusChanged { onEditingFocus(it.hasFocus) },
                    enabled = inputEnabled, singleLine = true,
                    label = { Text("想看什么？", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    placeholder = { Text("例如：想看节奏快一点的悬疑剧", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { submit() }),
                )
                if (!compact) AiSearchActions(state, entryFocus, controlsUp, submit, actions::refreshAiRecommendationBatch)
            }
        }
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 11.dp)) {
            input()
            if (compact) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
                    AiSearchActions(state, entryFocus, Modifier, submit, actions::refreshAiRecommendationBatch)
                }
            }
            AiQuickPromptRow(inputEnabled) { prompt -> actions.submitAiRecommendation(prompt) }
            HorizontalDivider(color = TvColors.Border)
            Box(Modifier.weight(1f).fillMaxWidth()) {
                when {
                    state.aiVoiceListening -> LoadingState("正在听，请说出找片需求")
                    state.aiLoading -> LoadingState("AI 正在生成推荐")
                    state.aiError != null && results.isEmpty() -> ErrorState(state.aiError, submit)
                    results.isEmpty() -> EmptyAiRecommendState()
                    else -> Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text("推荐结果", Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
                            if (!compact) Text(
                                "选择影片后查找播放线路", style = MaterialTheme.typography.labelMedium, color = TvColors.TextSecondary,
                            )
                        }
                        val status = state.aiResolvingKeyword?.let { "正在查找资源：$it" } ?: state.aiError
                        if (status != null) {
                            Text(
                                status, style = MaterialTheme.typography.bodyMedium,
                                color = if (state.aiResolvingKeyword != null) TvColors.Accent else MaterialTheme.colorScheme.error,
                            )
                        } else if (state.aiTitle !in setOf("AI 推荐", "推荐结果")) {
                            Text(
                                state.aiTitle, style = MaterialTheme.typography.labelMedium, color = TvColors.TextSecondary,
                                maxLines = 1, overflow = TextOverflow.Ellipsis,
                            )
                        }
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(columns), state = grid,
                            contentPadding = PaddingValues(bottom = 12.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.fillMaxSize(),
                        ) {
                            itemsIndexed(results, key = { index, _ -> focusKeys[index] }) { index, item ->
                                AiRecommendationCard(
                                    item = item, paletteIndex = index,
                                    resolving = state.aiResolvingKeyword == item.recommendation.searchKeyword.ifBlank {
                                        item.recommendation.name
                                    },
                                    modifier = resultFocus.modifier(focusKeys[index], index),
                                    onClick = {
                                        resultFocus.mark(focusKeys[index], index)
                                        actions.openAiRecommendation(item.recommendation)
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AiSearchActions(
    state: TvBoxUiState,
    entryFocus: FocusRequester,
    direction: Modifier,
    onFind: () -> Unit,
    onRefresh: () -> Unit,
) {
    AiActionButton(
        if (state.aiLoading) "找片中" else "找片", onFind, enabled = state.aiInputEnabled,
        modifier = Modifier.focusRequester(entryFocus).then(direction), mainAction = true,
        icon = SearchToolbarIcon.Ai,
    )
    AiActionButton(
        "换一批", onRefresh, enabled = state.aiInputEnabled && state.aiResults.isNotEmpty(),
        modifier = direction, mainAction = true,
    )
}

@Composable
private fun AiSetupRequiredState(entryFocus: FocusRequester, tabsFocus: FocusRequester, autoFocus: Boolean, onConfigure: () -> Unit) {
    LaunchedEffect(autoFocus) { if (autoFocus) entryFocus.requestPlayerControlFocus() }
    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
    ) {
        SearchToolbarGlyph(SearchToolbarIcon.Ai, TvColors.Accent, 30.dp)
        Text("请先配置大模型", style = MaterialTheme.typography.titleLarge)
        Text(
            "在「设置 → 大模型」配置模型和 API Key 后，即可使用 AI 推荐。",
            color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium,
        )
        AiActionButton("前往配置", onConfigure, modifier = Modifier.focusRequester(entryFocus).focusProperties { up = tabsFocus })
    }
}

@Composable
private fun AiQuickPromptRow(
    enabled: Boolean,
    onPromptClick: (String) -> Unit,
) {
    LazyRow(
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(end = 8.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        rowItems(aiQuickPrompts) { prompt ->
            AiActionButton(
                text = prompt,
                onClick = { onPromptClick(prompt) },
                enabled = enabled,
            )
        }
    }
}

@Composable
private fun AiActionButton(
    text: String,
    onClick: () -> Unit,
    enabled: Boolean = true,
    modifier: Modifier = Modifier,
    mainAction: Boolean = false,
    icon: SearchToolbarIcon? = null,
) {
    val shape = RoundedCornerShape(9.dp)
    var focused by remember { mutableStateOf(false) }
    Surface(
        modifier = modifier
            .then(
                if (enabled) {
                    Modifier.tvFocusScale(
                        shape = shape,
                        idleBorder = MaterialTheme.colorScheme.outline.copy(alpha = 0.42f),
                    )
                } else {
                    Modifier
                },
            )
            .clip(shape)
            .onFocusChanged { focused = enabled && (it.isFocused || it.hasFocus) }
            .clickable(enabled = enabled, onClick = onClick),
        shape = shape,
        color = when {
            !enabled -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
            focused -> MaterialTheme.colorScheme.primary
            else -> TvColors.SurfaceRaised
        },
        contentColor = when {
            !enabled -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
            focused -> MaterialTheme.colorScheme.onPrimary
            else -> MaterialTheme.colorScheme.onSurface
        },
        tonalElevation = if (focused) 8.dp else 0.dp,
        shadowElevation = if (focused) 10.dp else 0.dp,
    ) {
        Row(
            Modifier.heightIn(min = if (mainAction) 50.dp else 38.dp).padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            icon?.let { SearchToolbarGlyph(it, LocalContentColor.current, 18.dp) }
            Text(
                text, style = if (mainAction) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleSmall,
                fontWeight = if (focused) FontWeight.Bold else FontWeight.Medium, maxLines = 1,
            )
        }
    }
}

@Composable
private fun EmptyAiRecommendState() {
    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text("输入你想看的内容", style = MaterialTheme.typography.titleMedium)
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = "例如：悬疑电视剧推荐 / 最近高分电影 / 适合小孩看的动画电影",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun AiRecommendationCard(
    item: AiRecommendationUiItem,
    paletteIndex: Int,
    resolving: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val recommendation = item.recommendation
    val shape = RoundedCornerShape(12.dp)
    val accent = AiCardColors[paletteIndex % AiCardColors.size]
    var focused by remember { mutableStateOf(false) }
    Column(
        modifier = modifier
            .tvFocusScale(shape = shape)
            .clip(shape)
            .onFocusChanged { focused = it.isFocused || it.hasFocus }
            .background(if (focused) TvColors.SurfaceRaised else TvColors.Surface)
            .clickable(onClick = onClick)
            .padding(8.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(92.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(Brush.linearGradient(listOf(accent.copy(alpha = 0.30f), TvColors.Background))),
            contentAlignment = Alignment.Center,
        ) {
            if (resolving) {
                Text(
                    "查找中", color = TvColors.TextPrimary,
                    style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold,
                )
            } else SearchToolbarGlyph(SearchToolbarIcon.Ai, accent, 36.dp)
        }
        Text(
            text = recommendation.name,
            modifier = Modifier.padding(start = 12.dp, top = 12.dp, end = 12.dp),
            style = MaterialTheme.typography.titleMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = recommendation.metaText(),
            modifier = Modifier.padding(start = 12.dp, top = 4.dp, end = 12.dp),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodySmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = recommendation.reason.ifBlank { "AI 推荐" },
            modifier = Modifier.padding(start = 12.dp, top = 8.dp, end = 12.dp, bottom = 14.dp),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodySmall,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

private val AiCardColors = listOf(Color(0xFF94BDD5), Color(0xFFED9D83), Color(0xFFDDC584), Color(0xFFA8D6B6))

private fun com.tvbox.app.domain.AiRecommendationItem.metaText(): String {
    return listOf(year, area, genre, score)
        .filter { it.isNotBlank() }
        .joinToString(" / ")
        .ifBlank { "AI 推荐" }
}

private val aiQuickPrompts = listOf(
    "悬疑电视剧推荐",
    "适合全家看的电影",
    "高分科幻电影",
    "轻松下饭的喜剧",
    "最近高分电影",
    "动画电影",
    "韩国犯罪剧",
    "搞笑综艺",
    "适合小孩看",
)
