package com.tvbox.app.ui.components

import android.net.Uri
import android.view.KeyEvent as AndroidKeyEvent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.tvbox.app.R
import com.tvbox.app.data.DOUBAN_REFERER
import com.tvbox.app.data.DOUBAN_USER_AGENT
import com.tvbox.app.domain.DoubanHotItem
import com.tvbox.app.domain.Movie
import com.tvbox.app.domain.WatchHistoryItem
import com.tvbox.app.ui.TvScreen
import com.tvbox.app.ui.SettingsActionButton
import com.tvbox.app.ui.SearchToolbarGlyph
import com.tvbox.app.ui.SearchToolbarIcon
import com.tvbox.app.ui.requestPlayerControlFocus
import com.tvbox.app.ui.searchMode
import com.tvbox.app.ui.theme.LocalTvLayout
import com.tvbox.app.ui.theme.TvColors
import com.tvbox.app.ui.theme.TvDimens

internal val LocalShowShortcutKeyHints = compositionLocalOf { true }

@Composable
fun AppHeader(
    title: String,
    subtitle: String,
    onHistory: () -> Unit,
    onSearch: () -> Unit,
    onLive: () -> Unit = {},
    onPlatformLive: () -> Unit = {},
    onSettings: () -> Unit = {},
    showShortcutActions: Boolean = false,
    firstActionModifier: Modifier = Modifier,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(bottom = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            modifier = Modifier.weight(1f),
        ) {
            Text(
                text = title,
                style = if (showShortcutActions) {
                    MaterialTheme.typography.headlineLarge
                } else {
                    MaterialTheme.typography.titleLarge
                },
                fontWeight = if (showShortcutActions) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle,
                color = TvColors.TextSecondary,
                style = if (showShortcutActions) {
                    MaterialTheme.typography.bodyMedium
                } else {
                    MaterialTheme.typography.labelMedium
                },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (showShortcutActions) {
                HeaderActionButton(text = "历史", onClick = onHistory, legacyStyle = true, shortcutKey = 1, modifier = firstActionModifier)
                HeaderActionButton(text = "搜索", onClick = onSearch, legacyStyle = true, shortcutKey = 2)
                HeaderActionButton(text = "电视", onClick = onLive, legacyStyle = true, shortcutKey = 4)
                HeaderActionButton(text = "直播", onClick = onPlatformLive, legacyStyle = true, shortcutKey = 5)
                HeaderActionButton(text = "设置", onClick = onSettings, legacyStyle = true, shortcutKey = 6)
            } else {
                HeaderActionButton(text = "搜索", onClick = onSearch, modifier = firstActionModifier)
                HeaderActionButton(text = "历史", onClick = onHistory)
            }
        }
    }
}

@Composable
fun AppNavigationRail(
    screen: TvScreen,
    onHome: () -> Unit,
    onSearch: () -> Unit,
    onLive: () -> Unit,
    onPlatformLive: () -> Unit,
    onSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier
            .fillMaxHeight()
            .width(LocalTvLayout.current.navigationRailWidth),
        color = TvColors.Background,
        contentColor = TvColors.TextPrimary,
    ) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .heightIn(min = maxHeight)
                    .padding(horizontal = 10.dp, vertical = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Surface(
                    modifier = Modifier.size(42.dp),
                    shape = RoundedCornerShape(13.dp),
                    color = TvColors.Accent,
                    contentColor = TvColors.Background,
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text("TV", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                TvNavigationItem("首页", NavigationIcon.Home, screen.isHomeDestination(), onHome)
                TvNavigationItem("电视", NavigationIcon.Live, screen == TvScreen.Live, onLive)
                TvNavigationItem("直播", NavigationIcon.PlatformLive, screen == TvScreen.PlatformLive, onPlatformLive)
                TvNavigationItem("搜索", NavigationIcon.Search, screen.searchMode != null, onSearch)
                Spacer(modifier = Modifier.weight(1f))
                TvNavigationItem("设置", NavigationIcon.Settings, screen == TvScreen.Settings, onSettings)
            }
        }
    }
}

@Composable
private fun TvNavigationItem(
    label: String,
    icon: NavigationIcon,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(12.dp)
    var focused by remember { mutableStateOf(false) }
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .tvFocusScale(
                shape = shape,
                focusedBorder = TvColors.FocusRing,
                idleBorder = if (selected) TvColors.Accent.copy(alpha = 0.5f) else TvColors.Border,
            )
            .clip(shape)
            .onFocusChanged { focused = it.isFocused || it.hasFocus }
            .clickable(onClick = onClick)
            .focusable(),
        shape = shape,
        color = when {
            focused -> TvColors.SurfaceRaised
            selected -> TvColors.AccentSoft
            else -> Color.Transparent
        },
        contentColor = when {
            focused -> TvColors.TextPrimary
            selected -> TvColors.AccentStrong
            else -> TvColors.TextSecondary
        },
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(LocalTvLayout.current.navigationButtonHeight),
            contentAlignment = Alignment.Center,
        ) {
            NavigationGlyph(
                icon = icon,
                tint = when {
                    focused -> TvColors.TextPrimary
                    selected -> TvColors.AccentStrong
                    else -> TvColors.TextSecondary
                },
                label = label,
            )
        }
    }
}

private enum class NavigationIcon(val glyph: String) {
    Home("\uE608"),
    Live("\uEB34"),
    PlatformLive("\uE6E6"),
    Search(""),
    Settings("\uE6F0"),
}

private val TvBoxIconFont = FontFamily(Font(R.font.tvbox_iconfont))

@Composable
private fun NavigationGlyph(
    icon: NavigationIcon,
    tint: Color,
    label: String,
) {
    val iconSize = LocalTvLayout.current.navigationIconSize
    if (icon == NavigationIcon.Search) {
        Box(Modifier.semantics { contentDescription = label }) {
            SearchToolbarGlyph(SearchToolbarIcon.Search, tint, iconSize)
        }
        return
    }
    val originalFontSize = if (icon == NavigationIcon.Live) 22 else 26
    val glyphSize = (originalFontSize * (iconSize.value / 24f)).sp
    Text(
        text = icon.glyph,
        modifier = Modifier
            .size(iconSize)
            .semantics { contentDescription = label },
        color = tint,
        fontFamily = TvBoxIconFont,
        fontSize = glyphSize,
        lineHeight = glyphSize,
    )
}

private fun TvScreen.isHomeDestination(): Boolean {
    return this == TvScreen.Home || this == TvScreen.Detail
}

@Composable
private fun HeaderActionButton(
    text: String,
    onClick: () -> Unit,
    legacyStyle: Boolean = false,
    shortcutKey: Int? = null,
    modifier: Modifier = Modifier,
) {
    val shape = if (legacyStyle) RoundedCornerShape(50) else RoundedCornerShape(10.dp)
    var focused by remember { mutableStateOf(false) }
    Surface(
        modifier = modifier
            .tvFocusScale(
                shape = shape,
                focusedBorder = TvColors.FocusRing,
                idleBorder = TvColors.Border,
            )
            .clip(shape)
            .onFocusChanged { focused = it.isFocused || it.hasFocus }
            .clickable(onClick = onClick)
            .focusable(),
        shape = shape,
        color = when {
            focused && legacyStyle -> TvColors.Accent
            focused -> TvColors.SurfaceRaised
            else -> TvColors.Surface
        },
        contentColor = if (focused && legacyStyle) TvColors.Background else TvColors.TextPrimary,
        tonalElevation = if (focused) 5.dp else 0.dp,
        shadowElevation = if (focused) 8.dp else 0.dp,
    ) {
        Text(
            text = if (shortcutKey != null && LocalShowShortcutKeyHints.current) "$text($shortcutKey)" else text,
            modifier = Modifier.padding(
                horizontal = if (legacyStyle) 20.dp else 14.dp,
                vertical = if (legacyStyle) 10.dp else 8.dp,
            ),
            style = if (legacyStyle) MaterialTheme.typography.titleSmall else MaterialTheme.typography.labelLarge,
            fontWeight = if (focused || legacyStyle) FontWeight.Medium else FontWeight.Normal,
            maxLines = 1,
        )
    }
}

@Composable
internal fun ShortcutKeyLabel(number: Int, enabled: Boolean = true, modifier: Modifier = Modifier) {
    if (!LocalShowShortcutKeyHints.current) return
    Text(
        text = number.toString(),
        modifier = modifier,
        style = MaterialTheme.typography.labelSmall,
        color = TvColors.Accent.copy(alpha = if (enabled) 1f else 0.38f),
        maxLines = 1,
    )
}

@Composable
fun LoadingState(text: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        CircularProgressIndicator()
        Spacer(modifier = Modifier.height(14.dp))
        Text(text = text, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun ErrorState(
    message: String,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(text = message, style = MaterialTheme.typography.titleMedium)
        Spacer(modifier = Modifier.height(16.dp))
        Button(onClick = onRetry) {
            Text("重试")
        }
    }
}

@Composable
fun CategoryPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(50)
    var focused by remember { mutableStateOf(false) }
    Surface(
        modifier = modifier
            .tvFocusScale(
                shape = shape,
                focusedBorder = TvColors.FocusRing,
                idleBorder = if (selected) TvColors.Accent.copy(alpha = 0.7f) else TvColors.Border,
            )
            .clip(shape)
            .onFocusChanged { focused = it.isFocused || it.hasFocus }
            .clickable(onClick = onClick)
            .focusable(),
        shape = shape,
        color = when {
            focused -> TvColors.SurfaceRaised
            selected -> TvColors.AccentSoft
            else -> TvColors.Surface
        },
        contentColor = when {
            focused -> TvColors.TextPrimary
            selected -> TvColors.AccentStrong
            else -> TvColors.TextSecondary
        },
    ) {
        Text(
            text = label,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            style = MaterialTheme.typography.titleSmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun MoviePosterCard(
    movie: Movie,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    posterAspectRatio: Float = 2f / 3f,
) {
    val shape = RoundedCornerShape(8.dp)
    var focused by remember { mutableStateOf(false) }
    Column(
        modifier = modifier
            .tvFocusScale(
                shape = shape,
                focusedBorder = TvColors.FocusRing,
                idleBorder = TvColors.Border,
            )
            .clip(shape)
            .onFocusChanged { focused = it.isFocused || it.hasFocus }
            .background(if (focused) TvColors.SurfaceRaised else TvColors.Surface)
            .clickable(onClick = onClick)
            .focusable(),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(posterAspectRatio)
                .background(TvColors.SurfaceRaised),
        ) {
            if (movie.posterUrl.isNotBlank()) {
                AsyncImage(
                    model = movie.posterUrl,
                    contentDescription = movie.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Text(
                    text = "无海报",
                    modifier = Modifier.align(Alignment.Center),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (movie.remarks.isNotBlank()) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .background(
                            Brush.verticalGradient(
                            colors = listOf(Color.Transparent, Color(0xCC080B0B)),
                            ),
                        )
                        .padding(8.dp),
                ) {
                    Text(
                        text = movie.remarks,
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        Text(
            text = movie.name,
            modifier = Modifier.padding(start = 10.dp, top = 10.dp, end = 10.dp),
            style = MaterialTheme.typography.titleSmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = movie.subtitle.ifBlank { movie.typeName.ifBlank { "影视" } },
            modifier = Modifier.padding(start = 10.dp, top = 3.dp, end = 10.dp, bottom = 12.dp),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodySmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
internal fun rememberDoubanPosterRequest(posterUrl: String): ImageRequest {
    val context = LocalContext.current
    return remember(context, posterUrl) {
        ImageRequest.Builder(context)
            .data(posterUrl)
            .apply {
                val host = Uri.parse(posterUrl).host.orEmpty()
                if (host.endsWith(".doubanio.com", ignoreCase = true)) {
                    addHeader("Referer", DOUBAN_REFERER)
                    addHeader("User-Agent", DOUBAN_USER_AGENT)
                }
            }
            .build()
    }
}

@Composable
fun DoubanHotPosterCard(
    item: DoubanHotItem,
    resolving: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    posterAspectRatio: Float = 0.78f,
) {
    val shape = RoundedCornerShape(8.dp)
    var focused by remember { mutableStateOf(false) }
    var posterFailed by remember(item.doubanId, item.posterUrl) { mutableStateOf(item.posterUrl.isBlank()) }
    val imageRequest = rememberDoubanPosterRequest(item.posterUrl)

    Column(
        modifier = modifier
            .tvFocusScale(
                shape = shape,
                focusedBorder = TvColors.FocusRing,
                idleBorder = TvColors.Border,
            )
            .clip(shape)
            .onFocusChanged { focused = it.isFocused || it.hasFocus }
            .background(if (focused) TvColors.SurfaceRaised else TvColors.Surface)
            .clickable(onClick = onClick)
            .focusable(),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(posterAspectRatio)
                .background(TvColors.SurfaceRaised),
        ) {
            if (!posterFailed) {
                AsyncImage(
                    model = imageRequest,
                    contentDescription = item.title,
                    contentScale = ContentScale.Crop,
                    onError = { posterFailed = true },
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Text(
                    text = item.title,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(14.dp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (item.score > 0.0) {
                Text(
                    text = "豆瓣 ${"%.1f".format(item.score)}",
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(8.dp)
                        .background(Color(0xCC080B0B), RoundedCornerShape(4.dp))
                        .padding(horizontal = 6.dp, vertical = 3.dp),
                    color = Color.White,
                    style = MaterialTheme.typography.labelMedium,
                )
            }
            if (resolving) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0xB3080B0B)),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(26.dp), strokeWidth = 2.dp)
                        Text(
                            text = "正在查找资源...",
                            style = MaterialTheme.typography.labelMedium,
                        )
                    }
                }
            }
        }
        Text(
            text = item.title,
            modifier = Modifier.padding(start = 10.dp, top = 10.dp, end = 10.dp),
            style = MaterialTheme.typography.titleSmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = item.subtitle.ifBlank { "豆瓣热播" },
            modifier = Modifier.padding(start = 10.dp, top = 3.dp, end = 10.dp, bottom = 12.dp),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodySmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun HistoryItemCard(
    item: WatchHistoryItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onDelete: ((Boolean) -> Unit)? = null,
    touchActions: Boolean = false,
) {
    val shape = RoundedCornerShape(8.dp)
    var focused by remember { mutableStateOf(false) }
    val cardInput = if (touchActions && onDelete != null) {
        Modifier.combinedClickable(
            onClick = onClick,
            onLongClickLabel = "删除观看记录",
            onLongClick = { onDelete(false) },
        )
    } else Modifier.clickable(onClick = onClick)
    Column(
        modifier = modifier
            .then(onDelete?.let { Modifier.historyDeleteActions(it) } ?: Modifier)
            .tvFocusScale(shape = shape)
            .clip(shape)
            .onFocusChanged { focused = it.isFocused || it.hasFocus }
            .background(if (focused) Color(0xFF252525) else MaterialTheme.colorScheme.surface)
            .then(cardInput)
            .focusable(),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .background(MaterialTheme.colorScheme.surfaceVariant),
        ) {
            if (item.posterUrl.isNotBlank()) {
                AsyncImage(
                    model = item.posterUrl,
                    contentDescription = item.movieName,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Text(
                    text = "无封面",
                    modifier = Modifier.align(Alignment.Center),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Box(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .background(Color(0xB0000000))
                    .padding(8.dp),
            ) {
                Text(
                    text = item.episodeTitle,
                    style = MaterialTheme.typography.labelMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (touchActions && onDelete != null) {
                Box(modifier = Modifier.align(Alignment.TopEnd).padding(4.dp)) {
                    var menuOpen by remember { mutableStateOf(false) }
                    IconButton(
                        onClick = { menuOpen = true },
                        modifier = Modifier.background(Color(0xB0000000), CircleShape)
                            .semantics { contentDescription = "${item.movieName}的更多操作" },
                    ) {
                        Text("⋯", color = Color.White, style = MaterialTheme.typography.titleLarge)
                    }
                    DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                        DropdownMenuItem(text = { Text("删除观看记录") }, onClick = {
                            menuOpen = false
                            onDelete(false)
                        })
                    }
                }
            }
        }
        LinearProgressIndicator(
            progress = { item.progressPercent / 100f },
            modifier = Modifier.fillMaxWidth(),
            color = MaterialTheme.colorScheme.primary,
            trackColor = MaterialTheme.colorScheme.surfaceVariant,
        )
        Text(
            text = item.movieName,
            modifier = Modifier.padding(start = 10.dp, top = 10.dp, end = 10.dp),
            style = MaterialTheme.typography.titleSmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = if (item.durationMs > 0) "${item.sourceName} / ${formatPlaybackPosition(item.positionMs)} / ${item.progressPercent}%"
                else "${item.sourceName} / 已看到 ${formatPlaybackPosition(item.positionMs)}",
            modifier = Modifier.padding(start = 10.dp, top = 3.dp, end = 10.dp, bottom = 12.dp),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodySmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

internal fun Modifier.historyDeleteActions(onDelete: (Boolean) -> Unit): Modifier = composed {
    var longPressTriggered by remember { mutableStateOf(false) }
    onPreviewKeyEvent { event ->
        val native = event.nativeKeyEvent
        val keyCode = native.keyCode
        if (keyCode == AndroidKeyEvent.KEYCODE_MENU) {
            if (event.type == KeyEventType.KeyUp && !native.isCanceled) onDelete(false)
            return@onPreviewKeyEvent true
        }
        if (
            keyCode != AndroidKeyEvent.KEYCODE_DPAD_CENTER &&
            keyCode != AndroidKeyEvent.KEYCODE_ENTER &&
            keyCode != AndroidKeyEvent.KEYCODE_NUMPAD_ENTER
        ) {
            return@onPreviewKeyEvent false
        }
        when (event.type) {
            KeyEventType.KeyDown -> {
                if (native.repeatCount == 0) {
                    longPressTriggered = false
                    false
                } else {
                    if (!longPressTriggered) {
                        longPressTriggered = true
                        onDelete(true)
                    }
                    true
                }
            }
            KeyEventType.KeyUp -> {
                val consumed = longPressTriggered
                longPressTriggered = false
                consumed
            }
            else -> longPressTriggered
        }
    }
}

internal data class HistoryDeleteRequest(val item: WatchHistoryItem, val heldOk: Boolean)

internal data class HistoryDeleteFocus(
    val item: WatchHistoryItem,
    val index: Int,
    val waitForRemoval: Boolean = true,
)

internal fun WatchHistoryItem.historyKey(): String = "$apiLineId:$movieId"

@Composable
internal fun DeleteHistoryDialog(
    request: HistoryDeleteRequest?,
    onDismiss: () -> Unit,
    onDelete: (WatchHistoryItem) -> Unit,
) {
    if (request == null) return
    HistoryConfirmDialog(
        title = "删除观看记录",
        message = "确定删除《${request.item.movieName}》的观看记录吗？",
        confirmText = "删除",
        onConfirm = { onDelete(request.item) },
        onDismiss = onDismiss,
        swallowHeldOk = request.heldOk,
    )
}

@Composable
internal fun HistoryConfirmDialog(
    title: String,
    message: String,
    confirmText: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    swallowHeldOk: Boolean = false,
) {
    val cancelFocus = remember { FocusRequester() }
    var armed by remember { mutableStateOf(!swallowHeldOk) }
    val holdGuard = Modifier.onPreviewKeyEvent { event ->
        val code = event.nativeKeyEvent.keyCode
        val isOk = code == AndroidKeyEvent.KEYCODE_DPAD_CENTER ||
            code == AndroidKeyEvent.KEYCODE_ENTER ||
            code == AndroidKeyEvent.KEYCODE_NUMPAD_ENTER
        if (armed || !isOk) return@onPreviewKeyEvent false
        if (event.type == KeyEventType.KeyDown && event.nativeKeyEvent.repeatCount == 0) {
            armed = true
            return@onPreviewKeyEvent false
        }
        if (event.type == KeyEventType.KeyUp) armed = true
        true
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(message) },
        confirmButton = {
            SettingsActionButton(text = confirmText, onClick = onConfirm, modifier = holdGuard)
        },
        dismissButton = {
            SettingsActionButton(
                text = "取消",
                onClick = onDismiss,
                modifier = Modifier.focusRequester(cancelFocus).then(holdGuard),
            )
        },
    )
    LaunchedEffect(Unit) {
        cancelFocus.requestPlayerControlFocus()
    }
}

@Composable
fun PosterImage(movie: Movie, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(8.dp)
    Box(
        modifier = modifier
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceVariant),
        contentAlignment = Alignment.Center,
    ) {
        if (movie.posterUrl.isNotBlank()) {
            AsyncImage(
                model = movie.posterUrl,
                contentDescription = movie.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Text("无海报", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
fun PageSurface(content: @Composable (PaddingValues) -> Unit) {
    Surface(
        modifier = Modifier.fillMaxSize(),
        color = TvColors.Background,
        contentColor = TvColors.TextPrimary,
    ) {
        content(
            PaddingValues(
                horizontal = TvDimens.PageHorizontalPadding,
                vertical = TvDimens.PageVerticalPadding,
            ),
        )
    }
}

@Composable
fun InfoLine(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    onOverflow: (Boolean) -> Unit = {},
) {
    if (value.isBlank()) return
    Row(modifier = modifier.fillMaxWidth()) {
        Text(
            text = label,
            modifier = Modifier.width(64.dp),
            color = MaterialTheme.colorScheme.primary,
            style = MaterialTheme.typography.bodyMedium,
        )
        Text(
            text = value,
            modifier = Modifier.weight(1f),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyMedium,
            onTextLayout = { onOverflow(it.hasVisualOverflow) },
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun SmallMeta(text: String, modifier: Modifier = Modifier) {
    if (text.isBlank()) return
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(4.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(horizontal = 8.dp, vertical = 5.dp),
    ) {
        Text(text = text, style = MaterialTheme.typography.labelMedium)
    }
}

@Composable
fun TinySpacer() {
    Spacer(modifier = Modifier.size(8.dp))
}

internal fun formatPlaybackPosition(positionMs: Long): String {
    val totalSeconds = (positionMs / 1000).coerceAtLeast(0)
    val hours = totalSeconds / 3600
    val minutes = (totalSeconds % 3600) / 60
    val seconds = totalSeconds % 60
    return if (hours > 0) {
        "%d:%02d:%02d".format(hours, minutes, seconds)
    } else {
        "%02d:%02d".format(minutes, seconds)
    }
}
