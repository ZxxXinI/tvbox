package com.tvbox.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.tvbox.app.domain.Category
import com.tvbox.app.domain.WatchHistoryItem
import com.tvbox.app.ui.components.formatPlaybackPosition
import com.tvbox.app.ui.components.historyDeleteActions
import com.tvbox.app.ui.components.rememberDoubanPosterRequest
import com.tvbox.app.ui.theme.TvDimens

internal val ImmersiveBackground = Color(0xFF0B1114)
internal val ImmersiveSurface = Color(0xFF171F23)
internal val ImmersiveText = Color(0xFFF0F3F4)
internal val ImmersiveMuted = Color(0xFFAAB7BD)
private val ImmersiveBorder = Color(0xFF344148)
private val ImmersiveAccent = Color(0xFF39DD87)
private val ImmersiveSelection = Color(0xFF17382A)

internal class ImmersiveCatalogItem(
    val key: String,
    val title: String,
    val subtitle: String,
    val status: String,
    val imageUrl: String,
    val useDoubanHeaders: Boolean,
    val description: String = "",
)

@Composable
internal fun ImmersiveHero(
    entry: ImmersiveCatalogItem?,
    entries: List<ImmersiveCatalogItem>,
    selectedIndex: Int,
    height: Dp,
    focusModifier: (Int) -> Modifier,
    onSelected: (Int) -> Unit,
    onCardRowFocus: (Boolean) -> Unit,
    onDetailsFocus: (Boolean) -> Unit,
    onOpen: (Int) -> Unit,
    loading: Boolean,
    error: String?,
    onRetry: () -> Unit,
    onMenu: () -> Unit,
    onMoveToNavigation: () -> Unit,
) {
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .height(height),
    ) {
        val compact = maxWidth < 480.dp
        val showSummary = maxHeight > 330.dp
        val edgePadding = if (compact) 16.dp else 30.dp
        val availableWidth = maxWidth - edgePadding * 2
        val stripWidth = if (compact) availableWidth else minOf(availableWidth, maxWidth * 0.76f)
        val cardWidth = ((stripWidth - 40.dp) / 5).coerceIn(64.dp, 150.dp)
        val openMenu by rememberUpdatedState(onMenu)
        ImmersiveBackdrop(
            model = entry?.let { immersiveImageModel(it) },
            modifier = Modifier.matchParentSize().pointerInput(Unit) {
                detectTapGestures(onLongPress = { openMenu() })
            },
        )
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = edgePadding, vertical = 24.dp),
            verticalArrangement = Arrangement.Bottom,
        ) {
            if (entry != null) {
                Text(
                    text = entry.title,
                    color = Color.White,
                    style = if (compact) MaterialTheme.typography.headlineLarge else MaterialTheme.typography.displaySmall,
                    fontWeight = FontWeight.Black,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (entry.subtitle.isNotBlank()) Text(
                    entry.subtitle, Modifier.padding(top = 8.dp), color = ImmersiveMuted,
                    style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
                if (entry.description.isNotBlank() && showSummary) Text(
                    entry.description, Modifier.fillMaxWidth(if (compact) 1f else 0.55f).padding(top = 8.dp),
                    color = ImmersiveText, style = MaterialTheme.typography.bodyMedium,
                    maxLines = 2, overflow = TextOverflow.Ellipsis,
                )
                SettingsActionButton(
                    "查看详情",
                    { onOpen(selectedIndex) },
                    selected = true,
                    modifier = Modifier
                        .padding(top = 12.dp)
                        .onFocusChanged { onDetailsFocus(it.hasFocus) }
                        .onPreviewKeyEvent { event ->
                            if (
                                event.nativeKeyEvent.keyCode == android.view.KeyEvent.KEYCODE_DPAD_UP &&
                                event.type == KeyEventType.KeyDown &&
                                event.nativeKeyEvent.repeatCount == 0
                            ) {
                                onMoveToNavigation()
                                true
                            } else {
                                false
                            }
                        },
                )
                Row(
                    modifier = Modifier
                        .width(stripWidth)
                        .padding(top = 16.dp)
                        .horizontalScroll(rememberScrollState())
                        .onFocusChanged { onCardRowFocus(it.hasFocus) }
                        .focusGroup(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    entries.forEachIndexed { index, item ->
                        key(item.key) {
                            ImmersiveHeroCard(
                                item = item,
                                selected = index == selectedIndex,
                                modifier = Modifier.width(cardWidth).then(focusModifier(index)),
                                onFocus = { onSelected(index) },
                                onClick = { onOpen(index) },
                            )
                        }
                    }
                }
            } else {
                Text(
                    error ?: if (loading) "正在加载推荐电影…" else "当前来源暂无推荐电影",
                    color = Color.White, style = MaterialTheme.typography.titleLarge,
                )
                if (error != null) SettingsActionButton("重试", onRetry, modifier = Modifier.padding(top = 12.dp))
            }
        }
    }
}

@Composable
internal fun ImmersiveBackdrop(
    model: Any?,
    modifier: Modifier = Modifier,
    fadeToBackgroundBy: Float = 1f,
) {
    Box(modifier.background(ImmersiveBackground)) {
        if (model != null) {
            AsyncImage(
                model = model,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                alignment = BiasAlignment(horizontalBias = 0f, verticalBias = -0.35f),
                modifier = Modifier.matchParentSize(),
            )
        }
        Box(
            Modifier.matchParentSize().background(
                Brush.horizontalGradient(
                    0f to ImmersiveBackground,
                    0.29f to ImmersiveBackground.copy(alpha = 0.88f),
                    0.57f to ImmersiveBackground.copy(alpha = 0.44f),
                    0.89f to Color.Transparent,
                ),
            ),
        )
        Box(
            Modifier.matchParentSize().background(
                Brush.verticalGradient(
                    0.45f * fadeToBackgroundBy to Color.Transparent,
                    0.82f * fadeToBackgroundBy to ImmersiveBackground.copy(alpha = 0.68f),
                    fadeToBackgroundBy to ImmersiveBackground,
                ),
            ),
        )
    }
}

@Composable
private fun ImmersiveHeroCard(
    item: ImmersiveCatalogItem,
    selected: Boolean,
    modifier: Modifier,
    onFocus: () -> Unit,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(10.dp)
    var focused by remember { mutableStateOf(false) }
    Column(
        modifier = modifier
            .onFocusChanged {
                focused = it.isFocused || it.hasFocus
                if (focused) onFocus()
            }
            .border(
                width = if (focused || selected) 2.dp else 1.dp,
                color = when {
                    focused -> Color.White
                    selected -> ImmersiveAccent
                    else -> Color.White.copy(alpha = 0.18f)
                },
                shape = shape,
            )
            .clip(shape)
            .background(ImmersiveSurface)
            .clickable(role = Role.Button, onClick = onClick),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .background(ImmersiveSurface),
        ) {
            ImmersiveThumbnail(item.imageUrl, item.useDoubanHeaders, item.title, Modifier.matchParentSize())
        }
        Text(
            text = item.title,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 7.dp),
            color = Color.White,
            style = MaterialTheme.typography.labelSmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
internal fun ImmersiveContinueSection(
    items: List<WatchHistoryItem>,
    focusModifier: (Int) -> Modifier,
    onOpen: (WatchHistoryItem) -> Unit,
    onDelete: (WatchHistoryItem, Boolean) -> Unit,
) {
    Column(
        modifier = Modifier.padding(horizontal = TvDimens.PageHorizontalPadding, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        ImmersiveSectionTitle("继续观看")
        Row(
            Modifier.horizontalScroll(rememberScrollState()).focusGroup(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items.forEachIndexed { index, item ->
                key(item.apiLineId, item.movieId) {
                    ImmersiveContinueCard(
                        item = item,
                        onClick = { onOpen(item) },
                        onDelete = { heldOk -> onDelete(item, heldOk) },
                        modifier = focusModifier(index),
                    )
                }
            }
        }
    }
}

@Composable
private fun ImmersiveContinueCard(
    item: WatchHistoryItem,
    onClick: () -> Unit,
    onDelete: (Boolean) -> Unit,
    modifier: Modifier,
) {
    val shape = RoundedCornerShape(11.dp)
    var focused by remember { mutableStateOf(false) }
    Row(
        modifier = modifier
            .historyDeleteActions(onDelete)
            .width(218.dp)
            .border(
                width = if (focused) 3.dp else 1.dp,
                color = if (focused) ImmersiveAccent else ImmersiveBorder,
                shape = shape,
            )
            .clip(shape)
            .background(ImmersiveSurface)
            .onFocusChanged { focused = it.isFocused || it.hasFocus }
            .clickable(role = Role.Button, onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ImmersiveThumbnail(
            imageUrl = item.posterUrl,
            useDoubanHeaders = false,
            title = item.movieName,
            modifier = Modifier.width(102.dp).aspectRatio(1.45f),
        )
        Column(
            modifier = Modifier.weight(1f).padding(horizontal = 10.dp, vertical = 9.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            Text(
                text = item.movieName,
                color = ImmersiveText,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            val episode = item.episodeTitle.ifBlank { "第 ${item.episodeIndex + 1} 集" }
            val progress = if (item.durationMs > 0) "${item.progressPercent}%" else formatPlaybackPosition(item.positionMs)
            Text(
                text = "$episode · $progress",
                color = ImmersiveMuted,
                style = MaterialTheme.typography.labelSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
internal fun ImmersiveCatalogSection(
    title: String,
    tabs: List<Category>,
    selectedTab: Int?,
    items: List<ImmersiveCatalogItem>,
    columns: Int,
    focusModifier: (ImmersiveCatalogItem) -> Modifier,
    onOpen: (ImmersiveCatalogItem) -> Unit,
    onTab: (Int?) -> Unit,
    status: ShelfLoadStatus,
    onRetry: () -> Unit,
    resolvingId: String? = null,
    moreModifier: Modifier = Modifier,
    onMore: (() -> Unit)? = null,
) {
    Column(
        modifier = Modifier.padding(horizontal = TvDimens.PageHorizontalPadding, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = title,
                color = ImmersiveText,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Black,
            )
            if (tabs.isNotEmpty()) {
                Spacer(Modifier.width(16.dp))
                Row(
                    modifier = Modifier.weight(1f).horizontalScroll(rememberScrollState())
                        .clip(RoundedCornerShape(8.dp)).background(ImmersiveSurface).padding(3.dp).focusGroup(),
                    horizontalArrangement = Arrangement.End,
                ) {
                    ImmersiveTab("推荐", selectedTab == null) { onTab(null) }
                    tabs.forEach { category ->
                        key(category.id) {
                            ImmersiveTab(category.name, selectedTab == category.id) { onTab(category.id) }
                        }
                    }
                }
            }
        }
        if (items.isEmpty()) {
            Row(
                modifier = Modifier.heightIn(min = 80.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    when (status) {
                        ShelfLoadStatus.Loading -> "正在加载…"
                        ShelfLoadStatus.Failed -> "片单加载失败"
                        ShelfLoadStatus.Ready -> "暂无影片"
                    },
                    color = ImmersiveMuted, style = MaterialTheme.typography.bodyMedium,
                )
                if (status == ShelfLoadStatus.Failed) {
                    ImmersiveTab("重试", false, onRetry)
                }
            }
        }
        val preview = items.take(columns - if (onMore != null) 1 else 0)
        if (preview.isNotEmpty() || onMore != null) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                preview.forEach { item ->
                    key(item.key) {
                        ImmersivePosterCard(
                            item = item,
                            modifier = Modifier.weight(1f).then(focusModifier(item)),
                            resolving = resolvingId != null && item.key == "douban:$resolvingId",
                            onOpen = { onOpen(item) },
                        )
                    }
                }
                if (onMore != null) ImmersiveMoreCard(Modifier.weight(1f).then(moreModifier), onMore)
                repeat(columns - preview.size - if (onMore != null) 1 else 0) {
                    Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun ImmersiveMoreCard(modifier: Modifier, onClick: () -> Unit) {
    val shape = RoundedCornerShape(9.dp)
    var focused by remember { mutableStateOf(false) }
    Box(
        modifier = modifier.aspectRatio(3f / 4f)
            .onFocusChanged { focused = it.isFocused }
            .border(if (focused) 3.dp else 1.dp, if (focused) ImmersiveAccent else ImmersiveBorder, shape)
            .clip(shape)
            .background(if (focused) ImmersiveSelection else ImmersiveSurface)
            .clickable(role = Role.Button, onClick = onClick)
            .focusable(),
        contentAlignment = Alignment.Center,
    ) {
        Text("更多 →", color = ImmersiveAccent, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun ImmersiveTab(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(8.dp)
    var focused by remember { mutableStateOf(false) }
    Text(
        text = label,
        modifier = Modifier
            .padding(horizontal = 2.dp)
            .border(
                width = if (focused) 2.dp else 1.dp,
                color = if (focused) ImmersiveAccent else Color.Transparent,
                shape = shape,
            )
            .clip(shape)
            .background(if (selected) ImmersiveSelection else Color.Transparent)
            .onFocusChanged { focused = it.isFocused || it.hasFocus }
            .selectable(selected = selected, role = Role.Tab, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        color = if (selected || focused) ImmersiveAccent else ImmersiveMuted,
        style = MaterialTheme.typography.labelMedium,
        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
        maxLines = 1,
    )
}

@Composable
internal fun ImmersivePosterCard(
    item: ImmersiveCatalogItem,
    resolving: Boolean,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier,
    showSubtitle: Boolean = false,
) {
    val shape = RoundedCornerShape(9.dp)
    var focused by remember { mutableStateOf(false) }
    Column(
        modifier = modifier
            .onFocusChanged { focused = it.isFocused || it.hasFocus }
            .border(
                width = if (focused) 3.dp else 1.dp,
                color = if (focused) ImmersiveAccent else Color.Transparent,
                shape = shape,
            )
            .clickable(role = Role.Button, onClick = onOpen)
            .focusable(),
        verticalArrangement = Arrangement.spacedBy(5.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(3f / 4f)
                .clip(shape),
        ) {
            ImmersiveThumbnail(item.imageUrl, item.useDoubanHeaders, item.title, Modifier.matchParentSize())
            if (item.status.isNotBlank()) {
                Text(
                    text = item.status,
                    modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                        .background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xDB101416))))
                        .padding(horizontal = 6.dp, vertical = 8.dp),
                    color = Color.White,
                    style = MaterialTheme.typography.labelSmall,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (resolving) {
                Box(Modifier.matchParentSize().background(Color(0xBC101416)), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 2.dp)
                }
            }
        }
        Text(
            text = item.title,
            color = ImmersiveText,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (showSubtitle && item.subtitle.isNotBlank()) Text(
            text = item.subtitle,
            color = ImmersiveMuted,
            style = MaterialTheme.typography.labelSmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun ImmersiveSectionTitle(title: String) {
    Text(title, color = ImmersiveText, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Black)
}

@Composable
private fun ImmersiveThumbnail(
    imageUrl: String,
    useDoubanHeaders: Boolean,
    title: String,
    modifier: Modifier,
) {
    Box(
        modifier = modifier.background(ImmersiveSurface),
        contentAlignment = Alignment.Center,
    ) {
        val image = immersiveImageModel(imageUrl, useDoubanHeaders)
        var failed by remember(image) { mutableStateOf(image == null) }
        if (!failed) {
            AsyncImage(
                model = image,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
                onError = { failed = true },
            )
        } else {
            Text(
                text = title,
                modifier = Modifier.padding(8.dp),
                color = ImmersiveText,
                style = MaterialTheme.typography.labelMedium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun immersiveImageModel(item: ImmersiveCatalogItem): Any? =
    immersiveImageModel(item.imageUrl, item.useDoubanHeaders)

@Composable
private fun immersiveImageModel(imageUrl: String, useDoubanHeaders: Boolean): Any? {
    if (imageUrl.isBlank()) return null
    return if (useDoubanHeaders) rememberDoubanPosterRequest(imageUrl) else imageUrl
}

