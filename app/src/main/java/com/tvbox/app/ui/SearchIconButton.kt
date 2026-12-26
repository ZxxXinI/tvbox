package com.tvbox.app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tvbox.app.ui.theme.TvColors

internal enum class SearchToolbarIcon(val description: String, val path: String) {
    Qr("扫码输入", "M3 3h7v7H3ZM14 3h7v7h-7ZM3 14h7v7H3ZM14 14h3v3h4m-7 3v1m7-1v1m0-7v.1"),
    Left("光标左移", "M14 5l-7 7 7 7"),
    Right("光标右移", "M10 5l7 7-7 7"),
    Delete("删除光标左边的字符", "M8 5h13v14H8l-6-7ZM11 9l6 6m0-6-6 6"),
    Search("搜索", "M17 10.5a6.5 6.5 0 1 1-13 0 6.5 6.5 0 1 1 13 0ZM15.5 15.5l4.5 4.5"),
    Ai("AI 推荐", "M10 2l2.2 5.8L18 10l-5.8 2.2L10 18l-2.2-5.8L2 10l5.8-2.2ZM20 15v7m-3.5-3.5h7"),
    Brand("TVBox", "M21 12a9 9 0 1 1-18 0 9 9 0 1 1 18 0ZM10 8l6 4-6 4Z"),
}

@Composable
internal fun SearchIconButton(
    icon: SearchToolbarIcon,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    height: Dp,
    hintSlotHeight: Dp = 0.dp,
    enabled: Boolean = true,
    emphasized: Boolean = false,
) {
    val showHint = icon == SearchToolbarIcon.Qr && hintSlotHeight > 0.dp
    var focused by remember { mutableStateOf(false) }
    val active = focused && enabled
    val filled = enabled && (emphasized || (active && !showHint))
    val shape = RoundedCornerShape(8.dp)
    val hintSize = MaterialTheme.typography.labelSmall.fontSize.value.coerceAtMost(14f).sp
    Surface(
        modifier = modifier.height(height).clip(shape)
            .onFocusChanged { focused = it.isFocused }
            .semantics { contentDescription = icon.description }
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
        color = if (filled) TvColors.Accent else TvColors.SurfaceRaised,
        contentColor = when {
            !enabled -> TvColors.TextTertiary
            filled -> MaterialTheme.colorScheme.onPrimary
            else -> TvColors.TextPrimary
        },
        shape = shape,
        border = if (active) BorderStroke(2.dp, TvColors.AccentStrong) else null,
    ) {
        Column(
            Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            SearchToolbarGlyph(icon, LocalContentColor.current)
            if (hintSlotHeight > 0.dp) {
                Box(Modifier.height(hintSlotHeight), contentAlignment = Alignment.Center) {
                    if (showHint) Text(
                        "菜单键", style = MaterialTheme.typography.labelSmall, color = TvColors.Accent,
                        fontSize = hintSize, lineHeight = hintSize, maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
internal fun SearchToolbarGlyph(icon: SearchToolbarIcon, tint: androidx.compose.ui.graphics.Color, iconSize: Dp = 22.dp) {
    val path = remember(icon) { PathParser().parsePathString(icon.path).toPath() }
    Canvas(Modifier.size(iconSize)) {
        scale(size.width / 24f, size.height / 24f, pivot = Offset.Zero) {
            drawPath(path, tint, style = Stroke(2f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
    }
}
