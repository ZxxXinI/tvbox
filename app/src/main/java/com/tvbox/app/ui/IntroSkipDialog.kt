package com.tvbox.app.ui

import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.tvbox.app.domain.MAX_INTRO_SKIP_SECONDS
import com.tvbox.app.domain.MAX_OUTRO_SKIP_SECONDS
import com.tvbox.app.ui.components.tvFocusScale

internal enum class PlaybackSkipPart(val label: String, val maxSeconds: Int, val description: String) {
    Intro("片头", MAX_INTRO_SKIP_SECONDS, "从头播放时自动跳过开头。\n续播保留原进度。"),
    Outro("片尾", MAX_OUTRO_SKIP_SECONDS, "播到最后这段时自动跳过。\n有下一集则续播，否则结束播放。"),
}

internal data class SkipDurationSetting(
    val defaultSeconds: Int,
    val overrideSeconds: Int?,
    val onSave: (Int?) -> Unit,
)

internal val skipDurationPresets = listOf(0, 30, 60, 90, 120)

internal fun skipDurationLabel(seconds: Int): String = if (seconds == 0) "不跳过" else "${seconds} 秒"

@Composable
internal fun SkipDurationSummary(
    part: PlaybackSkipPart,
    seconds: Int,
    secondaryColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text("跳过时长", style = MaterialTheme.typography.titleSmall)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(seconds.toString(), Modifier.alignByBaseline(), style = MaterialTheme.typography.displaySmall)
            Text("秒", Modifier.alignByBaseline(), color = secondaryColor, style = MaterialTheme.typography.bodyMedium)
        }
        Text(
            part.description,
            color = secondaryColor,
            style = MaterialTheme.typography.bodySmall,
        )
    }
}

@Composable
internal fun SkipDurationDialog(
    part: PlaybackSkipPart,
    seconds: Int,
    onDismiss: () -> Unit,
    onSave: (Int) -> Unit,
) {
    var number by remember(part) { mutableIntStateOf(seconds.coerceIn(0, part.maxSeconds)) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("默认跳过${part.label}") },
        text = {
            Column(Modifier.heightIn(max = 380.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)) {
                SkipDurationSummary(part, number)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SkipDurationOption("−5 秒", { number = (number - 5).coerceAtLeast(0) }, Modifier.weight(1f))
                    SkipDurationOption("+5 秒", { number = (number + 5).coerceAtMost(part.maxSeconds) }, Modifier.weight(1f))
                }
                Text("常用时长", style = MaterialTheme.typography.bodySmall)
                skipDurationPresets.chunked(3).forEach { presets ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        presets.forEach { value ->
                            SkipDurationOption(
                                text = skipDurationLabel(value),
                                onClick = { number = value },
                                modifier = Modifier.weight(1f),
                                selected = number == value,
                            )
                        }
                        repeat(3 - presets.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = { onSave(number); onDismiss() },
                modifier = Modifier.tvFocusScale(RoundedCornerShape(12.dp))) { Text("保存") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } },
    )
}

@Composable
private fun SkipDurationOption(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
) {
    val shape = RoundedCornerShape(8.dp)
    OutlinedButton(
        onClick = onClick,
        modifier = modifier.tvFocusScale(shape),
        shape = shape,
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
        ),
        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 8.dp),
    ) {
        Text(text, maxLines = 1)
    }
}
