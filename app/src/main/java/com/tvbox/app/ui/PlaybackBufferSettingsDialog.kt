package com.tvbox.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.tvbox.app.domain.PlaybackBufferSettings

@Composable
internal fun PlaybackBufferSettingsDialog(
    current: PlaybackBufferSettings,
    onDismiss: () -> Unit,
    onSave: (PlaybackBufferSettings) -> Unit,
) {
    var draft by remember { mutableStateOf(current.normalized()) }
    val defaults = remember { PlaybackBufferSettings() }
    val firstIncreaseFocus = remember { FocusRequester() }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("换线等待") },
        text = {
            LaunchedEffect(Unit) { firstIncreaseFocus.requestPlayerControlFocus() }
            Column(
                Modifier.heightIn(max = 320.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    "以下设置同时适用于影视点播和电视直播。开启「自动换线」后，应用会按设定时间尝试备用线路。播放器明确报错时，会直接尝试备用线路。",
                    style = MaterialTheme.typography.bodySmall,
                )
                BufferTimeRow(
                    title = "首次加载",
                    description = "开始播放、切换频道或切换线路时，等待当前线路加载。达到设定时间后仍未开始播放，就尝试备用线路。",
                    defaultSeconds = defaults.startupSeconds,
                    seconds = draft.startupSeconds,
                    range = PlaybackBufferSettings.STARTUP_RANGE,
                    increaseModifier = Modifier.focusRequester(firstIncreaseFocus),
                ) { draft = draft.copy(startupSeconds = it) }
                BufferTimeRow(
                    title = "单次缓冲",
                    description = "已经开始播放后，如果同一次缓冲持续达到设定时间，就尝试备用线路。画面恢复后，下次缓冲重新计时。",
                    defaultSeconds = defaults.continuousSeconds,
                    seconds = draft.continuousSeconds,
                    range = PlaybackBufferSettings.CONTINUOUS_RANGE,
                ) { draft = draft.copy(continuousSeconds = it) }
                SettingsActionButton("恢复默认", { draft = defaults })
            }
        },
        confirmButton = {
            SettingsActionButton("保存", {
                onSave(draft)
                onDismiss()
            }, selected = true)
        },
        dismissButton = { SettingsActionButton("取消", onDismiss) },
    )
}

@Composable
private fun BufferTimeRow(
    title: String,
    description: String,
    defaultSeconds: Int,
    seconds: Int,
    range: IntRange,
    increaseModifier: Modifier = Modifier,
    onChange: (Int) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.bodyMedium)
                Text("默认 $defaultSeconds 秒", style = MaterialTheme.typography.bodySmall)
            }
            SettingsActionButton(
                "−",
                { onChange((seconds - 1).coerceAtLeast(range.first)) },
                modifier = Modifier.semantics { contentDescription = "$title 减少 1 秒" },
            )
            Text("$seconds 秒", style = MaterialTheme.typography.bodyMedium)
            SettingsActionButton(
                "+",
                { onChange((seconds + 1).coerceAtMost(range.last)) },
                modifier = increaseModifier.semantics { contentDescription = "$title 增加 1 秒" },
            )
        }
        Text(
            description,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodySmall,
        )
    }
}
