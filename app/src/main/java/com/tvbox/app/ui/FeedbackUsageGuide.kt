package com.tvbox.app.ui

import android.os.SystemClock
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

internal const val FEEDBACK_REPORT_TIP =
    "播放问题请附片名或频道、线路和换线结果；操作问题请附设备型号、系统版本和复现步骤。"

@Composable
internal fun FeedbackUsageGuide(
    countdown: FeedbackGuideCountdown,
    contentEntry: Modifier,
    readerFocus: FocusRequester,
    categoryFocus: FocusRequester,
    mobile: Boolean,
    onContinue: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val focusedWindow = LocalWindowInfo.current.isWindowFocused
    var remainingMs by remember(countdown) { mutableLongStateOf(countdown.remainingMs(SystemClock.elapsedRealtime())) }
    LifecycleResumeEffect(focusedWindow, countdown) {
        val job = if (focusedWindow) {
            countdown.resume(SystemClock.elapsedRealtime())
            scope.launch {
                while (true) {
                    val remaining = countdown.remainingMs(SystemClock.elapsedRealtime())
                    remainingMs = remaining
                    if (remaining == 0L) break
                    delay((remaining - 1) % 1_000 + 1)
                }
            }
        } else null
        onPauseOrDispose {
            job?.cancel()
            val now = SystemClock.elapsedRealtime()
            countdown.pause(now)
            remainingMs = countdown.remainingMs(now)
        }
    }
    val seconds = (remainingMs + 999L) / 1_000L
    val ready = seconds == 0L
    val continueFocus = remember { FocusRequester() }
    val scroll = rememberScrollState()
    val stepPx = with(LocalDensity.current) { 82.dp.toPx() }
    val leftFocus = if (mobile) FocusRequester.Default else categoryFocus
    var guideFocused by remember { mutableStateOf(false) }
    Column(
        Modifier.fillMaxSize().padding(horizontal = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Column(
            Modifier.weight(1f).fillMaxWidth()
                .then(contentEntry)
                .focusRequester(readerFocus)
                .focusProperties {
                    left = leftFocus
                    down = if (ready) continueFocus else FocusRequester.Cancel
                }
                .onFocusChanged { guideFocused = it.isFocused }
                .onPreviewKeyEvent { event ->
                    if (!guideFocused) return@onPreviewKeyEvent false
                    when (event.key) {
                        Key.DirectionUp -> if (scroll.canScrollBackward && event.type == KeyEventType.KeyDown) {
                            scroll.dispatchRawDelta(-stepPx)
                            true
                        } else false
                        Key.DirectionDown -> if (scroll.canScrollForward && event.type == KeyEventType.KeyDown) {
                            scroll.dispatchRawDelta(stepPx)
                            true
                        } else false
                        Key.DirectionRight, Key.DirectionCenter, Key.Enter, Key.NumPadEnter -> {
                            if (event.type == KeyEventType.KeyUp && !event.nativeKeyEvent.isCanceled && ready) {
                                continueFocus.requestFocus()
                            }
                            true
                        }
                        else -> false
                    }
                }
                .border(
                    1.dp,
                    if (guideFocused) MaterialTheme.colorScheme.primary else Color.Transparent,
                    MaterialTheme.shapes.medium,
                )
                .focusable()
                .verticalScroll(scroll)
                .padding(8.dp)
                .testTag("feedback_usage_guide"),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("使用说明", Modifier.semantics { heading() }, style = MaterialTheme.typography.titleLarge)
            Text(
                if (mobile) "提交前请先查看以下说明。"
                else "上下键滚动阅读，倒计时结束后可按右键选中「继续反馈」。",
                style = MaterialTheme.typography.bodyMedium)
            FeedbackPlaybackAdvice()
            GuideSection("常用开关在哪里",
                "底部绿线：设置 → 播放 → 底部进度条。",
                "右上角时间：设置 → 播放 → 北京时间。同一分类也可设置自动换线、换线等待、默认跳过片头和片尾。",
                "小数字和快捷键文字：设置 → 设备与外观 → 快捷键提示。关闭只隐藏提示，不停用按键。",
                "豆瓣热播和默认影视源：设置 → 影视源。默认电视频道：设置 → 电视源 → 使用 TVBox 默认源。关闭默认源后，请确保已添加可用的自定义源。",
                "打开应用时检查更新：设置 → 更新与关于 → 启动时检查更新。",
            )
            GuideSection("支持哪些源格式",
                "影视源：支持返回 JSON 的 MacCMS 采集接口，如 /api.php/provide/vod。暂不支持常见 TVBox 的影视源配置，例如包含 sites（站点）或 spider（爬虫）的配置，以及多仓订阅。",
                "仅返回 XML 的接口、普通影视网页、单个播放地址和 IPTV 频道清单，也不能当作影视源导入。",
                "电视源：支持 HTTP(S) 在线订阅，也可导入 M3U／M3U8 频道列表、TXT 频道列表和兼容的 FongMi JSON 直播配置。",
                "订阅地址不要求特定后缀，关键是返回的内容要符合频道列表格式。普通网页和单条 HLS 播放清单不是频道列表。兼容的 FongMi JSON 只读取其中的电视直播部分，不会导入影视站点。",
                "如果系统提示没有可选择的应用，请在「导入本地文件」中手填或扫码填写电视上的文件路径；路径必须指向电视或盒子可读取的文件。",
            )
            GuideSection("遥控器快捷键",
                "首页：1 历史、2 搜索、3 AI 推荐、4 电视、5 直播、6 设置。",
                "搜索：菜单键打开扫码输入。",
                "影视点播：确认键展开操作栏；收起操作栏或聚焦进度条时，左右键每步快退／快进 10 秒，长按持续移动。1／3 切集，菜单键切换倍速。",
                "电视直播：确认键打开频道栏；收起频道栏时，左右键换台、上下键切线路；数字键输入频道号。",
                "平台直播：在支持弹幕的房间中，菜单键打开弹幕设置。",
            )
            GuideSection("需要反馈时", FEEDBACK_REPORT_TIP)
            GuideSection("Android版本要求",
                "本项目适用于Android9及以上。低于Android9,请确认设备实际的Android版本，再在GITHUB上查看独立旧版项目tvbox-android4;并非所有旧电视或盒子都能安装。",
            )
        }
        HorizontalDivider()
        SettingsActionButton(
            text = if (ready) "继续反馈" else "继续反馈（${seconds} 秒）",
            onClick = {
                if (countdown.remainingMs(SystemClock.elapsedRealtime()) == 0L) onContinue()
            },
            enabled = ready,
            selected = ready,
            modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp).focusRequester(continueFocus)
                .focusProperties { up = readerFocus; left = leftFocus }
                .testTag("feedback_continue"),
        )
    }
}

@Composable
private fun FeedbackPlaybackAdvice() {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = Color(0xFF28251B),
        contentColor = Color(0xFFF3E7D5),
        border = BorderStroke(1.dp, Color(0xFF78643B)),
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("播放异常？请先换条线路", Modifier.semantics { heading() },
                style = MaterialTheme.typography.titleMedium, color = Color(0xFFFFDA98))
            Text("影视播放：应用内的默认影视线路由项目从网络收集整理，线路的可用性可能会变化。遇到卡顿、一直转圈或无法播放时，请先换一条线路试试。如果多条线路都无法播放，建议检查设备的网络连接、DNS和网关设置。")
            Text("电视直播：默认频道使用从网络收集的公开免费线路。单条线路失效或播放不稳定时，请先换线。")
            Text("所有的播放问题跟软件使用无关的反馈，无法满足各位。")
        }
    }
}

@Composable
private fun GuideSection(title: String, vararg paragraphs: String) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceVariant,
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, Modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium)
            paragraphs.forEach { Text(it, style = MaterialTheme.typography.bodyMedium) }
        }
    }
}
