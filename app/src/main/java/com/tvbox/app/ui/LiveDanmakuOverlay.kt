package com.tvbox.app.ui

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tvbox.app.data.DefaultLiveDanmakuClient
import com.tvbox.app.data.DeviceBilibiliSession
import com.tvbox.app.data.SharedBilibiliCookieStore
import com.tvbox.app.domain.AppSettings
import com.tvbox.app.domain.LiveDanmakuClient
import com.tvbox.app.domain.LiveDanmakuMessage
import com.tvbox.app.ui.components.tvFocusScale
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.isActive

private data class ActiveDanmaku(
    val id: Long,
    val text: String,
    val colorRgb: Int,
    val track: Int,
    val textWidthPx: Float,
    val speedPxPerSec: Float,
    var xPx: Float,
)

/**
 * 轻量级 TV 滚动弹幕层：单 Canvas + 复用 Android Paint（白/彩字 + 黑描边），
 * 支持自定义字号、透明度与显示区域，高峰自动丢弃溢出弹幕，低内存/低 CPU 占用。
 */
@Composable
internal fun LiveDanmakuOverlay(
    site: String,
    roomId: String,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    fontSizeSp: Int = 21,
    alphaPercent: Int = 100,
    areaPercent: Int = 50,
    client: LiveDanmakuClient? = null,
) {
    val context = LocalContext.current
    val activeClient = client ?: remember(context) {
        DefaultLiveDanmakuClient(
            bilibiliSession = DeviceBilibiliSession(SharedBilibiliCookieStore(context.applicationContext)),
        )
    }
    if (!enabled || !activeClient.supports(site) || roomId.isBlank()) return
    val flow = remember(site, roomId, activeClient) { activeClient.observeRoom(site, roomId) }
    DanmakuFlowOverlay(
        messages = flow,
        key = site to roomId,
        enabled = enabled,
        modifier = modifier,
        fontSizeSp = fontSizeSp,
        alphaPercent = alphaPercent,
        areaPercent = areaPercent,
    )
}

/** 通用滚动弹幕层：接收任意 LiveDanmakuMessage 流（直播实时弹幕或点播/短视频时间轴弹幕）。 */
@Composable
internal fun DanmakuFlowOverlay(
    messages: Flow<LiveDanmakuMessage>,
    key: Any,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    paused: Boolean = false,
    fontSizeSp: Int = 21,
    alphaPercent: Int = 100,
    areaPercent: Int = 50,
) {
    if (!enabled) return

    val safeFontSize = fontSizeSp.coerceIn(14, 40)
    val safeAlpha = alphaPercent.coerceIn(20, 100)
    val safeAreaFraction = (areaPercent.coerceIn(20, 100) / 100f)

    val density = LocalDensity.current
    val textSizePx = with(density) { safeFontSize.sp.toPx() }
    val topPaddingPx = with(density) { 18.dp.toPx() }
    val trackHeightPx = textSizePx * 1.55f
    val minGapPx = with(density) { 48.dp.toPx() }
    val alphaByte = (safeAlpha * 255 / 100).coerceIn(25, 255)

    val fillPaint = remember(textSizePx) {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = textSizePx
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            style = Paint.Style.FILL
        }
    }
    val strokePaint = remember(textSizePx, alphaByte) {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = textSizePx
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            style = Paint.Style.STROKE
            strokeWidth = textSizePx * 0.14f
            strokeJoin = Paint.Join.ROUND
            color = (((alphaByte * 0.85f).toInt().coerceIn(20, 220)) shl 24)
        }
    }

    val activeItems = remember(key) { mutableStateListOf<ActiveDanmaku>() }
    var viewportWidthPx by remember { mutableLongStateOf(0L) }
    var viewportHeightPx by remember { mutableLongStateOf(0L) }
    var frameTick by remember { mutableLongStateOf(0L) }

    LaunchedEffect(key, enabled, messages, textSizePx, trackHeightPx, safeAreaFraction) {
        activeItems.clear()
        messages.collect { msg ->
            val widthPx = viewportWidthPx.toFloat()
            if (widthPx <= 0f) return@collect
            if (activeItems.size >= MAX_ACTIVE_DANMAKU) return@collect
            val heightPx = viewportHeightPx.toFloat().takeIf { it > 0f } ?: 720f
            val usableHeight = (heightPx * safeAreaFraction - topPaddingPx).coerceAtLeast(trackHeightPx)
            val maxTracks = (usableHeight / trackHeightPx).toInt().coerceIn(2, MAX_DANMAKU_TRACKS)
            val text = msg.text.take(MAX_DANMAKU_CHARS)
            val textWidth = fillPaint.measureText(text)
            val speed = (widthPx + textWidth) / DANMAKU_DURATION_SECONDS
            val track = pickAvailableTrack(activeItems, maxTracks, widthPx, textWidth, speed, minGapPx)
            if (track >= 0) {
                activeItems += ActiveDanmaku(
                    id = msg.id,
                    text = text,
                    colorRgb = msg.colorRgb and 0x00FFFFFF,
                    track = track,
                    textWidthPx = textWidth,
                    speedPxPerSec = speed,
                    xPx = widthPx,
                )
            }
        }
    }

    LaunchedEffect(key, enabled, paused) {
        if (paused) return@LaunchedEffect
        snapshotFlow { activeItems.isNotEmpty() }.collectLatest { hasItems ->
            if (!hasItems) return@collectLatest
            var lastNanos = 0L
            while (isActive && activeItems.isNotEmpty()) withFrameNanos { now ->
                if (lastNanos != 0L) {
                    val dtSec = ((now - lastNanos) / 1_000_000_000f).coerceIn(0f, 0.1f)
                    val iterator = activeItems.listIterator()
                    while (iterator.hasNext()) {
                        val item = iterator.next()
                        item.xPx -= item.speedPxPerSec * dtSec
                        if (item.xPx + item.textWidthPx < 0f) {
                            iterator.remove()
                        }
                    }
                    frameTick = now
                }
                lastNanos = now
            }
        }
    }

    Canvas(modifier = modifier.fillMaxSize()) {
        // 读取 frameTick 触发按帧重绘
        frameTick
        val width = size.width
        val height = size.height
        if (width > 0f && viewportWidthPx != width.toLong()) {
            viewportWidthPx = width.toLong()
        }
        if (height > 0f && viewportHeightPx != height.toLong()) {
            viewportHeightPx = height.toLong()
        }
        val nativeCanvas = drawContext.canvas.nativeCanvas
        val fontMetrics = fillPaint.fontMetrics
        val baselineOffset = -fontMetrics.ascent
        val maxY = height * safeAreaFraction
        for (index in 0 until activeItems.size) {
            val item = activeItems[index]
            val y = topPaddingPx + item.track * trackHeightPx + baselineOffset
            if (y > maxY) continue
            nativeCanvas.drawText(item.text, item.xPx, y, strokePaint)
            fillPaint.color = (alphaByte shl 24) or item.colorRgb
            nativeCanvas.drawText(item.text, item.xPx, y, fillPaint)
        }
    }
}

/** 菜单键弹出的弹幕设置弹窗：实时调整开关、字号、透明度与显示区域（直播与 B站短视频共用）。 */
@Composable
internal fun DanmakuSettingsDialog(
    settings: AppSettings,
    onUpdate: (enabled: Boolean?, fontSizeSp: Int?, alphaPercent: Int?, areaPercent: Int?) -> Unit,
    onDismiss: () -> Unit,
) {
    val firstFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { firstFocus.requestFocus() } }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("弹幕设置") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp), modifier = Modifier.width(560.dp)) {
                DanmakuOptionRow(
                    label = "弹幕开关",
                    options = listOf(true to "开", false to "关"),
                    selected = settings.platformLiveDanmakuEnabled,
                    onSelect = { onUpdate(it, null, null, null) },
                    firstFocus = firstFocus,
                )
                DanmakuOptionRow(
                    label = "字号大小",
                    options = listOf(16 to "小", 21 to "标准", 26 to "大", 32 to "特大"),
                    selected = settings.danmakuFontSizeSp,
                    onSelect = { onUpdate(null, it, null, null) },
                )
                DanmakuOptionRow(
                    label = "透明度",
                    options = listOf(30 to "30%", 50 to "50%", 70 to "70%", 100 to "不透明"),
                    selected = settings.danmakuAlphaPercent,
                    onSelect = { onUpdate(null, null, it, null) },
                )
                DanmakuOptionRow(
                    label = "显示区域",
                    options = listOf(20 to "顶部 20%", 50 to "半屏", 100 to "全屏"),
                    selected = settings.danmakuAreaPercent,
                    onSelect = { onUpdate(null, null, null, it) },
                )
            }
        },
        confirmButton = { SettingsActionButton(text = "完成", onClick = onDismiss) },
    )
}

@Composable
private fun <T> DanmakuOptionRow(
    label: String,
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
    firstFocus: FocusRequester? = null,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = label,
            modifier = Modifier.width(88.dp),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            options.forEachIndexed { index, (value, title) ->
                val active = value == selected
                var focused by remember { mutableStateOf(false) }
                val shape = RoundedCornerShape(8.dp)
                val bg = when {
                    focused -> MaterialTheme.colorScheme.primary
                    active -> MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)
                    else -> Color(0xFF2B2B2B)
                }
                val fg = when {
                    focused -> MaterialTheme.colorScheme.onPrimary
                    active -> MaterialTheme.colorScheme.primary
                    else -> MaterialTheme.colorScheme.onSurface
                }
                Text(
                    text = title,
                    modifier = Modifier
                        .then(if (index == 0 && firstFocus != null) Modifier.focusRequester(firstFocus) else Modifier)
                        .tvFocusScale(shape = shape)
                        .clip(shape)
                        .onFocusChanged { focused = it.isFocused }
                        .background(bg)
                        .clickable { onSelect(value) }
                        .focusable()
                        .padding(horizontal = 16.dp, vertical = 9.dp),
                    color = fg,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = if (active || focused) FontWeight.Bold else FontWeight.Normal,
                )
            }
        }
    }
}

private fun pickAvailableTrack(
    active: List<ActiveDanmaku>,
    maxTracks: Int,
    viewportWidth: Float,
    newWidth: Float,
    newSpeed: Float,
    minGap: Float,
): Int {
    for (track in 0 until maxTracks) {
        var rightmost: ActiveDanmaku? = null
        for (item in active) {
            if (item.track == track && (rightmost == null || item.xPx > rightmost.xPx)) {
                rightmost = item
            }
        }
        if (rightmost == null) return track
        val tailX = rightmost.xPx + rightmost.textWidthPx
        if (tailX + minGap > viewportWidth) continue
        // 避免更长（更快）的新弹幕在中途追尾前一条
        if (newSpeed > rightmost.speedPxPerSec) {
            val remainingTime = (rightmost.xPx + rightmost.textWidthPx) / rightmost.speedPxPerSec
            val catchUpDistance = (newSpeed - rightmost.speedPxPerSec) * remainingTime
            if (viewportWidth - tailX - minGap < catchUpDistance) continue
        }
        return track
    }
    return -1
}

private const val MAX_DANMAKU_TRACKS = 16
private const val DANMAKU_DURATION_SECONDS = 9.5f
private const val MAX_ACTIVE_DANMAKU = 45
private const val MAX_DANMAKU_CHARS = 48
