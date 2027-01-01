package com.tvbox.app.ui

import android.view.KeyEvent as NativeKeyEvent
import androidx.compose.foundation.background
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.input.key.*
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.tvbox.app.domain.PlaySource
import com.tvbox.app.domain.VideoScaleMode
import com.tvbox.app.ui.components.ShortcutKeyLabel

private val PlayerAccent = Color(0xFF1ED760)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PlayerControls(
    sources: List<PlaySource>,
    sourceIndex: Int,
    episodeIndex: Int,
    positionMs: Long,
    durationMs: Long,
    playing: Boolean,
    speed: Float,
    panel: PlayerPanel,
    diagnostics: PlaybackDiagnostics,
    videoScaleMode: VideoScaleMode,
    introSkip: SkipDurationSetting,
    outroSkip: SkipDurationSetting,
    returnFocus: FocusRequester,
    onPanel: (PlayerPanel) -> Unit,
    onToggle: () -> Unit,
    onEpisode: (Int) -> Unit,
    onSource: (Int) -> Unit,
    onCycleSpeed: () -> Unit,
    onVideoScale: (VideoScaleMode) -> Unit,
    onSeek: (Long) -> Unit,
    onInteraction: () -> Unit,
    onScrubbing: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val source = sources[sourceIndex]
    val buttonScroll = rememberScrollState()
    var progressFocused by remember { mutableStateOf(false) }
    val progressFocus = remember { FocusRequester() }
    val playFocus = remember { FocusRequester() }
    val settingsButtonFocus = remember { FocusRequester() }
    var settingsOpened by remember { mutableStateOf(false) }
    var preview by remember { mutableStateOf<Float?>(null) }
    var lastSeekTime by remember { mutableStateOf(Long.MIN_VALUE) }
    LaunchedEffect(panel) {
        if (panel == PlayerPanel.None) {
            (if (settingsOpened) settingsButtonFocus else playFocus).requestPlayerControlFocus()
        }
    }
    BoxWithConstraints(modifier.fillMaxSize()) {
        val sidebarOpen = panel != PlayerPanel.None
        val sidebarWidth = if (sidebarOpen) playerSettingsWidthDp(maxWidth.value.toInt()).dp else 0.dp
        val compact = maxWidth < 480.dp
        val scrollButtons = maxWidth < 320.dp
        val buttonFocus = Modifier.focusProperties { up = if (durationMs > 0) progressFocus else returnFocus }
        if (!sidebarOpen) Surface(
            modifier = Modifier.align(Alignment.BottomStart).fillMaxWidth().testTag("player_controls"),
            color = Color.Transparent, contentColor = Color.White,
        ) {
            Column(
                Modifier.background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.88f))))
                    .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom))
                    .padding(horizontal = if (compact) 12.dp else 24.dp, vertical = 8.dp),
            ) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    val timeStyle = MaterialTheme.typography.labelMedium.copy(fontFamily = FontFamily.Monospace)
                    Text(formatPlayerTime(preview?.toLong() ?: positionMs), style = timeStyle)
                    Text(if (durationMs > 0) formatPlayerTime(durationMs) else "--:--", style = timeStyle)
                }
                    Slider(
                        value = preview ?: positionMs.toFloat().coerceIn(0f, durationMs.coerceAtLeast(1).toFloat()),
                        onValueChange = { preview = it; onScrubbing(true); onInteraction() },
                        onValueChangeFinished = {
                            preview?.let { onSeek(it.toLong()) }; preview = null; onScrubbing(false)
                        },
                        valueRange = 0f..durationMs.coerceAtLeast(1).toFloat(), enabled = durationMs > 0,
                        thumb = {
                            Box(Modifier.size(if (progressFocused) 20.dp else 16.dp)
                                .background(if (durationMs > 0) PlayerAccent else Color.Gray, CircleShape)
                                .border(2.dp, Color.White, CircleShape))
                        },
                        track = { slider ->
                            val fraction = ((slider.value - slider.valueRange.start) /
                                (slider.valueRange.endInclusive - slider.valueRange.start).coerceAtLeast(1f)).coerceIn(0f, 1f)
                            Canvas(Modifier.fillMaxWidth().height(if (progressFocused) 5.dp else 3.dp)) {
                                val center = size.height / 2
                                drawLine(Color.White.copy(alpha = 0.42f), Offset(0f, center), Offset(size.width, center), size.height, StrokeCap.Round)
                                if (fraction > 0f) drawLine(PlayerAccent, Offset(0f, center),
                                    Offset(size.width * fraction, center), size.height, StrokeCap.Round)
                            }
                        },
                        modifier = Modifier.fillMaxWidth().height(38.dp)
                            .focusRequester(progressFocus)
                            .focusProperties { up = returnFocus; down = playFocus }
                            .onFocusChanged {
                                progressFocused = it.isFocused
                                if (!it.isFocused && preview != null && lastSeekTime != Long.MIN_VALUE) {
                                    preview = null
                                    lastSeekTime = Long.MIN_VALUE
                                    onScrubbing(false)
                                }
                            }
                            .testTag("player_progress").onPreviewKeyEvent { event ->
                            val delta = when (event.nativeKeyEvent.keyCode) {
                                NativeKeyEvent.KEYCODE_DPAD_LEFT -> -10_000L
                                NativeKeyEvent.KEYCODE_DPAD_RIGHT -> 10_000L
                                else -> return@onPreviewKeyEvent false
                            }
                            if (durationMs <= 0) return@onPreviewKeyEvent false
                            onInteraction()
                            if (event.type == KeyEventType.KeyDown) {
                                if (event.nativeKeyEvent.repeatCount == 0 || lastSeekTime == Long.MIN_VALUE ||
                                    event.nativeKeyEvent.eventTime - lastSeekTime >= 150) {
                                    preview = ((preview?.toLong() ?: positionMs) + delta).coerceIn(0, durationMs.coerceAtLeast(0)).toFloat()
                                    lastSeekTime = event.nativeKeyEvent.eventTime
                                }
                                onScrubbing(true)
                            } else if (event.type == KeyEventType.KeyUp) {
                                preview?.let { onSeek(it.toLong()) }; preview = null; onScrubbing(false)
                                lastSeekTime = Long.MIN_VALUE
                            }
                            true
                        },
                    )
                Row(
                    modifier = Modifier.fillMaxWidth()
                        .then(if (scrollButtons) Modifier.horizontalScroll(buttonScroll) else Modifier),
                    horizontalArrangement = Arrangement.spacedBy(if (compact) 2.dp else 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    PlayerIconButton(
                        PlayerGlyph.Previous, "上一集", { onEpisode(episodeIndex - 1) }, buttonFocus,
                        enabled = episodeIndex > 0,
                    )
                    PlayerIconButton(
                        if (playing) PlayerGlyph.Pause else PlayerGlyph.Play, if (playing) "暂停" else "播放",
                        onToggle, Modifier.focusRequester(playFocus).then(buttonFocus), emphasized = true,
                    )
                    PlayerIconButton(
                        PlayerGlyph.Next, "下一集", { onEpisode(episodeIndex + 1) }, buttonFocus,
                        enabled = episodeIndex < source.episodes.lastIndex,
                    )
                    if (!scrollButtons) Spacer(Modifier.weight(1f))
                    PlayerIconButton(
                        glyph = null, label = "切换倍速", onClick = onCycleSpeed, modifier = buttonFocus,
                        value = formatPlaybackSpeed(speed).replace('x', '×'),
                    )
                    PlayerIconButton(PlayerGlyph.Settings, "设置", {
                        settingsOpened = true
                        onPanel(PlayerPanel.Settings)
                    }, Modifier.focusRequester(settingsButtonFocus).then(buttonFocus))
                }
            }
        }
        if (sidebarOpen) {
            PlayerSettingsSidebar(
                panel = panel,
                diagnostics = diagnostics,
                sources = sources,
                sourceIndex = sourceIndex,
                episodeIndex = episodeIndex,
                videoScaleMode = videoScaleMode,
                introSkip = introSkip,
                outroSkip = outroSkip,
                onPanel = onPanel,
                onVideoScale = onVideoScale,
                onEpisode = onEpisode,
                onSource = onSource,
                modifier = Modifier.align(Alignment.TopEnd).width(sidebarWidth).fillMaxHeight(),
            )
        }
    }
}

internal enum class PlayerGlyph(val path: String) {
    Back("M20 11H7.83l5.59-5.59L12 4l-8 8 8 8 1.42-1.41L7.83 13H20z"),
    Previous("M5 5h2.5v14H5z M19 5v14L8.5 12z"),
    Next("M16.5 5H19v14h-2.5z M5 5l10.5 7L5 19z"),
    Play("M7 4.5v15l12.5-7.5z"),
    Pause("M6 4.5h4v15H6z M14 4.5h4v15h-4z"),
    Settings("M19.43 12.98c.04-.32.07-.64.07-.98s-.03-.66-.08-.98l2.11-1.65"
        + "c.19-.15.24-.42.12-.64l-2-3.46c-.12-.22-.39-.31-.61-.22l-2.49 1c-.52-.4-1.07-.73-1.68-.98"
        + "l-.38-2.65A.49.49 0 0 0 14 2h-4c-.25 0-.45.18-.49.42L9.13 5.07c-.61.25-1.16.59-1.68.98"
        + "l-2.49-1a.49.49 0 0 0-.61.22l-2 3.46c-.13.22-.07.49.12.64l2.11 1.65c-.05.32-.09.65-.09.98"
        + "s.03.66.08.98l-2.11 1.65c-.19.15-.24.42-.12.64l2 3.46c.12.22.39.31.61.22l2.49-1"
        + "c.52.4 1.07.73 1.68.98l.38 2.65c.04.24.24.42.49.42h4c.25 0 .45-.18.49-.42l.38-2.65"
        + "c.61-.25 1.16-.58 1.68-.98l2.49 1c.23.09.49 0 .61-.22l2-3.46c.12-.22.07-.49-.12-.64z"
        + " M12 15.5a3.5 3.5 0 1 1 0-7 3.5 3.5 0 0 1 0 7z"),
}

@Composable
internal fun PlayerIconButton(
    glyph: PlayerGlyph?,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    emphasized: Boolean = false,
    value: String? = null,
) {
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(12.dp)
    val background = when {
        focused -> Color.White.copy(alpha = 0.15f)
        emphasized -> Color.Black.copy(alpha = 0.35f)
        else -> Color.Transparent
    }
    Button(
        onClick = onClick, enabled = enabled, shape = shape,
        modifier = modifier.height(50.dp).widthIn(min = if (value == null) 52.dp else 60.dp)
            .onFocusChanged { focused = it.isFocused }
            .border(2.dp, if (focused && enabled) PlayerAccent else Color.Transparent, shape)
            .semantics { contentDescription = label }
            .testTag(
                when (glyph) {
                    PlayerGlyph.Back -> "player_back"
                    PlayerGlyph.Settings -> "player_open_settings"
                    PlayerGlyph.Play, PlayerGlyph.Pause -> "player_play_pause"
                    else -> "player_${glyph?.name?.lowercase() ?: "speed"}"
                },
            ),
        colors = ButtonDefaults.buttonColors(
            containerColor = background, contentColor = Color.White,
            disabledContainerColor = Color.Transparent, disabledContentColor = Color.White.copy(alpha = 0.32f),
        ),
        contentPadding = PaddingValues(horizontal = 8.dp),
    ) {
        if (value != null) {
            Text(value, maxLines = 1, style = MaterialTheme.typography.labelLarge)
        } else if (glyph != null) {
            val fill = LocalContentColor.current
            val path = remember(glyph) { PathParser().parsePathString(glyph.path).toPath().apply {
                fillType = PathFillType.EvenOdd
            } }
            Canvas(Modifier.size(if (emphasized) 28.dp else 24.dp)) {
                scale(size.width / 24f, size.height / 24f, pivot = Offset.Zero) { drawPath(path, fill) }
            }
        }
    }
}

@Composable
internal fun PlayerHeader(
    title: String?,
    showBack: Boolean,
    showClock: Boolean,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    backModifier: Modifier = Modifier,
) {
    Row(
        modifier.fillMaxWidth()
            .then(if (title != null) Modifier.background(
                Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.76f), Color.Transparent)),
            ) else Modifier)
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (showBack) PlayerIconButton(PlayerGlyph.Back, "返回", onBack, backModifier)
        Box(Modifier.weight(1f)) {
            if (title != null) Text(
                title, maxLines = 1, overflow = TextOverflow.Ellipsis, color = Color.White,
                style = MaterialTheme.typography.titleLarge,
            )
        }
        if (showClock) PlaybackBeijingClock()
    }
}

@Composable
internal fun ControlButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    primary: Boolean = false,
    shortcutKey: Int? = null,
) {
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(if (primary) 24.dp else 10.dp)
    Button(
        onClick = onClick, enabled = enabled,
        modifier = modifier.heightIn(min = 48.dp).onFocusChanged { focused = it.isFocused }
            .border(2.dp, if (focused && enabled) Color(0xFF7AE2BA) else Color.Transparent, shape),
        shape = shape,
        colors = ButtonDefaults.buttonColors(
            containerColor = when { primary -> Color.White; focused -> Color.White.copy(alpha = 0.18f); else -> Color.Transparent },
            contentColor = if (primary) Color(0xFF101614) else Color.White.copy(alpha = 0.9f),
            disabledContainerColor = Color.Transparent, disabledContentColor = Color.White.copy(alpha = 0.3f),
        ),
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 8.dp),
    ) {
        Text(text, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.labelLarge)
        if (shortcutKey != null) {
            ShortcutKeyLabel(shortcutKey, enabled, Modifier.padding(start = 6.dp))
        }
    }
}

internal fun formatPlayerTime(ms: Long): String {
    val seconds = ms.coerceAtLeast(0) / 1000
    return if (seconds >= 3600) "%d:%02d:%02d".format(seconds / 3600, seconds / 60 % 60, seconds % 60)
    else "%d:%02d".format(seconds / 60, seconds % 60)
}
