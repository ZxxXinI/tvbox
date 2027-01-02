package com.tvbox.app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.tvbox.app.ui.theme.TvColors

internal enum class SettingsCategory(val label: String, val iconPath: String) {
    Appearance("设备与外观", "M3 4h18v13H3ZM12 17v4m-4 0h8"),
    Playback("播放", "M21 12a9 9 0 1 1-18 0 9 9 0 1 1 18 0ZM10 8l6 4-6 4Z"),
    Video("影视源", "M3 4h18v16H3ZM7 4v16M17 4v16M3 12h4m10 0h4"),
    Television("电视源", "M3 8h18v12H3ZM7 3l5 5 5-5M17 12v1m0 3v1"),
    Ai("大模型", "M11 2l2.4 6.6L20 11l-6.6 2.4L11 20l-2.4-6.6L2 11l6.6-2.4ZM20 16v6m-3-3h6"),
    About("更新与关于", "M21 12a9 9 0 1 1-18 0 9 9 0 1 1 18 0ZM12 11v6m0-10v.1"),
    Feedback("问题反馈", "M4 4h16v12H9l-5 4V4Zm4 5h8m-8 3h5"),
}

internal class SettingsWorkspaceFocus {
    private val categories = SettingsCategory.entries.associateWith { FocusRequester() }
    val content = FocusRequester()
    val back = FocusRequester()

    fun category(category: SettingsCategory): FocusRequester = categories.getValue(category)
}

internal val LocalSettingsPanelCompact = compositionLocalOf<Boolean?> { null }

@Composable
internal fun SettingsWorkspace(
    category: SettingsCategory,
    title: String,
    advancedPlayback: Boolean,
    focus: SettingsWorkspaceFocus,
    showKeyHints: Boolean,
    onCategory: (SettingsCategory) -> Unit,
    onBack: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    BoxWithConstraints(
        Modifier.fillMaxSize().background(TvColors.Background),
    ) {
        val compact = maxWidth < 640.dp
        val horizontalInset = if (compact) 12.dp else 32.dp
        val gap = if (compact) 8.dp else 16.dp
        val railWidth = if (compact) {
            (maxWidth * 0.29f).coerceIn(84.dp, 144.dp)
        } else {
            (maxWidth * 0.225f).coerceIn(176.dp, 280.dp)
        }
        val showFooter = showKeyHints && !compact && maxHeight >= 400.dp
        Column(
            Modifier.fillMaxSize().padding(horizontal = horizontalInset, vertical = if (compact) 12.dp else 20.dp),
            verticalArrangement = Arrangement.spacedBy(gap),
        ) {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (!compact) {
                    Box(
                        Modifier.size(42.dp).clip(RoundedCornerShape(11.dp)).background(TvColors.AccentSoft),
                        contentAlignment = Alignment.Center,
                    ) {
                        SettingsCategoryIcon(SettingsCategory.Playback, TvColors.Accent)
                    }
                    Text("TVBox", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Box(Modifier.size(1.dp, 28.dp).background(TvColors.Border))
                }
                Text(
                    "设置", Modifier.weight(1f),
                    style = if (compact) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.headlineMedium,
                )
                SettingsActionButton(
                    text = "返回",
                    onClick = onBack,
                    modifier = Modifier.focusRequester(focus.back).focusProperties { down = focus.category(category) },
                )
            }
            HorizontalDivider(color = TvColors.Border)
            Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(gap)) {
                SettingsPanel(Modifier.width(railWidth).fillMaxHeight()) {
                    Column(
                        Modifier.fillMaxSize().verticalScroll(rememberScrollState())
                            .padding(if (compact) 5.dp else 12.dp)
                            .selectableGroup(),
                        verticalArrangement = Arrangement.spacedBy(if (compact) 4.dp else 8.dp),
                    ) {
                        Text(
                            "设置分类", Modifier.padding(start = if (compact) 4.dp else 9.dp, top = 5.dp, bottom = 4.dp),
                            color = TvColors.TextSecondary,
                            style = MaterialTheme.typography.labelMedium,
                        )
                        SettingsCategory.entries.forEachIndexed { index, item ->
                            SettingsCategoryRow(
                                category = item,
                                selected = item == category,
                                compact = compact,
                                modifier = Modifier.focusRequester(focus.category(item)).focusProperties {
                                    up = SettingsCategory.entries.getOrNull(index - 1)?.let(focus::category) ?: focus.back
                                    down = SettingsCategory.entries.getOrNull(index + 1)?.let(focus::category)
                                        ?: FocusRequester.Cancel
                                    right = focus.content
                                },
                                onSelect = { onCategory(item) },
                                onEnter = { focus.content.requestFocus() },
                            )
                        }
                    }
                }
                SettingsPanel(Modifier.weight(1f).fillMaxHeight()) {
                    key(category, advancedPlayback) {
                        val feedback = category == SettingsCategory.Feedback
                        val scrollModifier = if (feedback) Modifier else Modifier.verticalScroll(rememberScrollState())
                        Column(
                            Modifier.fillMaxSize()
                                .onPreviewKeyEvent { event ->
                                    if (feedback || event.key != Key.DirectionLeft) {
                                        return@onPreviewKeyEvent false
                                    }
                                    if (event.type == KeyEventType.KeyDown) focus.category(category).requestFocus()
                                    true
                                }
                                .then(scrollModifier)
                                .padding(if (compact) 6.dp else 16.dp),
                        ) {
                            Text(
                                title,
                                Modifier.padding(start = if (compact) 6.dp else 10.dp, top = 4.dp, bottom = 14.dp),
                                style = if (compact) MaterialTheme.typography.titleLarge else MaterialTheme.typography.headlineMedium,
                            )
                            CompositionLocalProvider(LocalSettingsPanelCompact provides compact) {
                                if (feedback) Column(Modifier.weight(1f).fillMaxWidth(), content = content)
                                else content()
                            }
                        }
                    }
                }
            }
            if (showFooter) {
                HorizontalDivider(color = TvColors.Border)
                Row(horizontalArrangement = Arrangement.spacedBy(22.dp)) {
                    SettingsKeyGuide("↑ ↓", "选择项目")
                    SettingsKeyGuide("← →", "切换区域")
                    SettingsKeyGuide("确认", "打开或调整")
                }
            }
        }
    }
}

@Composable
private fun SettingsPanel(modifier: Modifier, content: @Composable () -> Unit) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = TvColors.Surface,
        border = BorderStroke(1.dp, TvColors.Border),
        content = content,
    )
}

@Composable
private fun SettingsCategoryRow(
    category: SettingsCategory,
    selected: Boolean,
    compact: Boolean,
    modifier: Modifier,
    onSelect: () -> Unit,
    onEnter: () -> Unit,
) {
    val shape = RoundedCornerShape(10.dp)
    var focused by remember { mutableStateOf(false) }
    val foreground = if (focused || selected) TvColors.Accent else TvColors.TextSecondary
    Box(
        modifier.fillMaxWidth().clip(shape)
            .background(if (selected || focused) TvColors.AccentSoft else Color.Transparent)
            .border(2.dp, if (focused) TvColors.Accent else Color.Transparent, shape)
            .onFocusChanged {
                focused = it.isFocused
                if (it.isFocused) onSelect()
            }
            .selectable(selected = selected, role = Role.Tab) {
                onSelect()
                if (focused) onEnter()
            },
    ) {
        if (selected && !focused) {
            Box(
                Modifier.align(Alignment.CenterStart).size(3.dp, 22.dp)
                    .clip(RoundedCornerShape(2.dp)).background(TvColors.Accent),
            )
        }
        Row(
            Modifier.fillMaxWidth().heightIn(min = if (compact) 48.dp else 54.dp)
                .padding(horizontal = if (compact) 6.dp else 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (!compact) SettingsCategoryIcon(category, foreground)
            Text(
                category.label, color = foreground,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                style = if (compact) MaterialTheme.typography.bodyMedium else MaterialTheme.typography.titleMedium,
            )
        }
    }
}

@Composable
private fun SettingsCategoryIcon(category: SettingsCategory, color: Color) {
    val path = remember(category) { PathParser().parsePathString(category.iconPath).toPath() }
    Canvas(Modifier.size(21.dp)) {
        scale(size.width / 24f, size.height / 24f, pivot = Offset.Zero) {
            drawPath(path, color, style = Stroke(1.65f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
    }
}

@Composable
private fun SettingsKeyGuide(key: String, label: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(
            key, Modifier.clip(RoundedCornerShape(5.dp)).background(TvColors.SurfaceRaised)
                .padding(horizontal = 7.dp, vertical = 2.dp),
            style = MaterialTheme.typography.labelSmall,
        )
        Text(label, color = TvColors.TextSecondary, style = MaterialTheme.typography.labelSmall)
    }
}
