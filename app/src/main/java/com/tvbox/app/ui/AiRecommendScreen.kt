package com.tvbox.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items as rowItems
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.tvbox.app.ui.components.ErrorState
import com.tvbox.app.ui.components.LoadingState
import com.tvbox.app.ui.components.PageSurface
import com.tvbox.app.ui.components.tvFocusScale
import com.tvbox.app.ui.theme.TvLayout

@Composable
fun AiRecommendScreen(
    state: TvBoxUiState,
    actions: TvBoxViewModel,
    onStartVoiceInput: () -> Unit,
) {
    if (!state.appSettingsLoaded || !state.aiConfigured) {
        PageSurface { padding ->
            if (state.appSettingsLoaded) {
                AiSetupRequiredState(
                    modifier = Modifier.padding(padding),
                    onConfigure = actions::openAiSettings,
                    onBack = actions::goBack,
                )
            } else {
                LoadingState("正在读取大模型设置", Modifier.padding(padding))
            }
        }
        return
    }

    val findFocusRequester = remember { FocusRequester() }
    val inputEnabled = state.aiInputEnabled
    if (state.phoneSearchDialogVisible) PhoneSearchDialog(state, actions)

    LaunchedEffect(Unit) {
        runCatching { findFocusRequester.requestFocus() }
    }

    PageSurface { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            Text(
                text = state.aiTitle,
                style = MaterialTheme.typography.headlineLarge,
            )
            Spacer(modifier = Modifier.height(18.dp))
            PhoneSearchInputRow(
                onPhoneInput = actions::openPhoneSearchDialog,
                fontScale = state.appSettings.fontScale.typographyScale,
                phoneInputEnabled = inputEnabled,
                showMenuKey = true,
                input = {
                    OutlinedTextField(
                        value = state.aiQuery,
                        onValueChange = actions::updateAiQuery,
                        modifier = Modifier.weight(1f),
                        enabled = inputEnabled,
                        singleLine = true,
                        label = { Text("例如：悬疑电视剧推荐", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = { actions.submitAiRecommendation() }),
                    )
                },
                actions = {
                    AiActionButton(
                        text = if (state.aiLoading) "找片中" else "找片",
                        onClick = { actions.submitAiRecommendation() },
                        modifier = Modifier.focusRequester(findFocusRequester),
                        enabled = inputEnabled,
                    )
                    AiActionButton(
                        text = "换一批",
                        onClick = { actions.refreshAiRecommendationBatch() },
                        enabled = inputEnabled && state.aiResults.isNotEmpty(),
                    )
                    AiActionButton(text = "返回", onClick = actions::goBack)
                },
            )
            Spacer(modifier = Modifier.height(12.dp))
            AiQuickPromptRow(
                enabled = inputEnabled,
                onPromptClick = { prompt -> actions.submitAiRecommendation(prompt) },
            )
            Spacer(modifier = Modifier.height(22.dp))
            when {
                state.aiVoiceListening -> LoadingState(text = "正在听，请说出找片需求")
                state.aiLoading -> LoadingState(text = "AI 正在生成推荐")
                state.aiError != null && state.aiResults.isEmpty() -> ErrorState(
                    message = state.aiError,
                    onRetry = { actions.submitAiRecommendation() },
                )
                state.aiResults.isEmpty() -> EmptyAiRecommendState()
                else -> Column(modifier = Modifier.fillMaxSize()) {
                    if (state.aiResolvingKeyword != null) {
                        Text(
                            text = "正在查找资源：${state.aiResolvingKeyword}",
                            color = MaterialTheme.colorScheme.primary,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                    } else if (state.aiError != null) {
                        Text(
                            text = state.aiError,
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                    }
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(minSize = TvLayout.PosterGridMinWidth),
                        contentPadding = PaddingValues(bottom = 24.dp),
                        horizontalArrangement = Arrangement.spacedBy(18.dp),
                        verticalArrangement = Arrangement.spacedBy(22.dp),
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        items(state.aiResults) { item ->
                            AiRecommendationCard(
                                item = item,
                                resolving = state.aiResolvingKeyword == item.recommendation.searchKeyword.ifBlank {
                                    item.recommendation.name
                                },
                                onClick = { actions.openAiRecommendation(item.recommendation) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AiSetupRequiredState(
    modifier: Modifier,
    onConfigure: () -> Unit,
    onBack: () -> Unit,
) {
    val configureFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) { configureFocus.requestPlayerControlFocus() }
    Column(modifier.fillMaxSize()) {
        Text("AI 推荐", style = MaterialTheme.typography.headlineLarge)
        Column(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
        ) {
            Text("请先配置大模型", style = MaterialTheme.typography.titleLarge)
            Text(
                "在「设置 → 大模型」配置模型和 API Key 后，即可使用 AI 推荐。",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                AiActionButton("去配置", onConfigure, modifier = Modifier.focusRequester(configureFocus))
                AiActionButton("返回", onBack)
            }
        }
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
) {
    val shape = RoundedCornerShape(50)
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
            .clickable(enabled = enabled, onClick = onClick)
            .focusable(enabled = enabled),
        shape = shape,
        color = when {
            !enabled -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
            focused -> MaterialTheme.colorScheme.primary
            else -> Color(0xFF1F1F1F)
        },
        contentColor = when {
            !enabled -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
            focused -> MaterialTheme.colorScheme.onPrimary
            else -> MaterialTheme.colorScheme.onSurface
        },
        tonalElevation = if (focused) 8.dp else 0.dp,
        shadowElevation = if (focused) 10.dp else 0.dp,
    ) {
        Text(
            text = text,
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = if (focused) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1,
        )
    }
}

@Composable
private fun EmptyAiRecommendState() {
    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text("说出或输入你的找片需求", style = MaterialTheme.typography.titleMedium)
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
    resolving: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val recommendation = item.recommendation
    val shape = RoundedCornerShape(8.dp)
    var focused by remember { mutableStateOf(false) }
    Column(
        modifier = modifier
            .tvFocusScale(shape = shape)
            .clip(shape)
            .onFocusChanged { focused = it.isFocused || it.hasFocus }
            .background(if (focused) Color(0xFF252525) else MaterialTheme.colorScheme.surface)
            .clickable(onClick = onClick)
            .focusable(),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(2f / 3f)
                .background(MaterialTheme.colorScheme.surfaceVariant),
        ) {
            Text(
                text = recommendation.name,
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(16.dp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
            Surface(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(8.dp),
                shape = RoundedCornerShape(4.dp),
                color = if (resolving) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondaryContainer,
                contentColor = if (resolving) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSecondaryContainer,
            ) {
                Text(
                    text = if (resolving) "查找中" else "AI推荐",
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                )
            }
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

private fun com.tvbox.app.domain.AiRecommendationItem.metaText(): String {
    return listOf(year, area, genre, score)
        .filter { it.isNotBlank() }
        .joinToString(" / ")
        .ifBlank { "AI 推荐" }
}

private val aiQuickPrompts = listOf(
    "悬疑电视剧",
    "最近高分电影",
    "动画电影",
    "韩国犯罪剧",
    "搞笑综艺",
    "适合小孩看",
)
