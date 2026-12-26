package com.tvbox.app.ui

import android.view.KeyEvent
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.media3.common.MimeTypes
import com.tvbox.app.domain.VideoDecoderMode
import java.util.Locale
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
internal fun PlaybackInfoDialog(
    diagnostics: PlaybackDiagnostics?,
    mode: VideoDecoderMode,
    directInfo: PlaybackInfo? = null,
    onDismiss: () -> Unit,
) {
    val focus = remember { FocusRequester() }
    Dialog(onDismissRequest = onDismiss) {
        Surface(shape = MaterialTheme.shapes.large) {
            Column(Modifier.padding(16.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("播放信息", style = MaterialTheme.typography.titleLarge)
                    ControlButton("返回", onDismiss)
                }
                PlaybackInfoContent(diagnostics, mode, Modifier.weight(1f, fill = false).heightIn(max = 460.dp), focus, directInfo)
            }
        }
        LaunchedEffect(Unit) { focus.requestPlayerControlFocus() }
    }
}

@Composable
internal fun PlaybackInfoContent(
    diagnostics: PlaybackDiagnostics?,
    mode: VideoDecoderMode,
    modifier: Modifier,
    focus: FocusRequester,
    directInfo: PlaybackInfo? = null,
) {
    val info by produceState(diagnostics?.snapshot(), diagnostics) {
        if (diagnostics == null) return@produceState
        while (true) {
            value = diagnostics.snapshot()
            delay(1_000L)
        }
    }
    val scroll = rememberScrollState()
    val scope = rememberCoroutineScope()
    Column(
        modifier.fillMaxWidth().focusRequester(focus)
            .onPreviewKeyEvent { event ->
                val delta = when (event.nativeKeyEvent.keyCode) {
                    KeyEvent.KEYCODE_DPAD_UP -> -140
                    KeyEvent.KEYCODE_DPAD_DOWN -> 140
                    else -> return@onPreviewKeyEvent false
                }
                if (event.type == KeyEventType.KeyDown) {
                    scope.launch { scroll.scrollTo((scroll.value + delta).coerceIn(0, scroll.maxValue)) }
                }
                true
            }
            .focusable()
            .verticalScroll(scroll)
            .padding(vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        val snapshot = directInfo ?: info
        val format = snapshot?.format
        val resolution = format?.takeIf { it.width > 0 && it.height > 0 }?.let { "${it.width} × ${it.height}" }
        val codec = when (val mime = format?.sampleMimeType) {
            MimeTypes.VIDEO_H264 -> "H.264"
            MimeTypes.VIDEO_H265 -> "H.265"
            MimeTypes.VIDEO_VP9 -> "VP9"
            MimeTypes.VIDEO_AV1 -> "AV1"
            else -> mime
        }
        if (snapshot?.videoAbsent == true) Text("暂无视频轨", style = MaterialTheme.typography.bodyMedium)
        PlaybackInfoRow("视频分辨率", resolution)
        PlaybackInfoRow("视频编码", codec)
        PlaybackInfoRow("片源帧率", format?.frameRate?.takeIf { it.isFinite() && it > 0f }?.let {
            if (it == it.roundToInt().toFloat()) "${it.roundToInt()} fps" else "${decimal(it.toDouble(), 2)} fps"
        })
        PlaybackInfoRow("解码偏好", (snapshot?.mode ?: mode).displayName)
        val decoderType = snapshot?.decoderType
        PlaybackInfoRow("实际解码", when (decoderType) {
            VideoDecoderType.Hardware -> "硬件解码"
            VideoDecoderType.Software -> "软件解码"
            else -> if (snapshot?.decoderName != null) "未知" else null
        })
        if (snapshot?.decoderName != null) {
            Text("视频解码器", style = MaterialTheme.typography.labelMedium)
            Text(snapshot.decoderName, style = MaterialTheme.typography.bodyMedium)
            val anotherType = (snapshot.mode == VideoDecoderMode.PreferHardware && decoderType == VideoDecoderType.Software) ||
                (snapshot.mode == VideoDecoderMode.PreferSoftware && decoderType == VideoDecoderType.Hardware)
            if (anotherType) Text("当前使用其他可用解码器", style = MaterialTheme.typography.bodySmall)
        }
        val audioCodec = when (val mime = snapshot?.audioMime) {
            MimeTypes.AUDIO_MPEG_L2 -> "MP2"
            MimeTypes.AUDIO_MPEG_L1 -> "MP1"
            MimeTypes.AUDIO_MPEG -> "MPEG Audio"
            MimeTypes.AUDIO_AAC -> "AAC"
            MimeTypes.AUDIO_AC3 -> "AC-3"
            MimeTypes.AUDIO_E_AC3 -> "E-AC-3"
            MimeTypes.AUDIO_OPUS -> "Opus"
            else -> mime
        }
        PlaybackInfoRow("音频编码", audioCodec)
        if (snapshot?.audioUnsupported == true) {
            PlaybackInfoRow("音频解码器", "无可用解码器")
        } else if (audioCodec != null) {
            Text("音频解码器", style = MaterialTheme.typography.labelMedium)
            Text(snapshot?.audioDecoderName ?: "—", style = MaterialTheme.typography.bodyMedium)
        }
        PlaybackInfoRow("播放状态", snapshot?.status ?: "等待播放")
        PlaybackInfoRow("已缓冲", snapshot?.bufferedMs?.let(::seconds))
        PlaybackInfoRow("首帧耗时", snapshot?.firstFrameMs?.let(::seconds))
        PlaybackInfoRow("近期丢帧", snapshot?.droppedFrames?.let { "${it.count} 帧 · ${seconds(it.windowMs)}" })
        PlaybackInfoRow("本次再缓冲", snapshot?.let { "${it.rebufferCount} 次 · ${seconds(it.rebufferMs)}" })
        snapshot?.failure?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
    }
}

@Composable
private fun PlaybackInfoRow(label: String, value: String?) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
        Text(value ?: "—", Modifier.weight(1.2f), textAlign = TextAlign.End, style = MaterialTheme.typography.bodyMedium)
    }
}

private fun seconds(milliseconds: Long): String = "${decimal(milliseconds / 1_000.0, 1)} 秒"

private fun decimal(value: Double, digits: Int): String = String.format(Locale.ROOT, "%.${digits}f", value)
