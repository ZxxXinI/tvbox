package com.tvbox.app.ui

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.progressSemantics
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleStartEffect
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val BeijingClockFormat = DateTimeFormatter.ofPattern("HH:mm", Locale.ROOT)
    .withZone(ZoneId.of("Asia/Shanghai"))
private val ProgressTrackColor = Color(0xFF8B9195).copy(alpha = 0.72f)
private val ProgressPlayedColor = Color(0xFF1ED760)

@Composable
internal fun PlaybackBeijingClock(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var time by remember { mutableStateOf(BeijingClockFormat.format(Instant.now())) }
    LifecycleStartEffect(context) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                time = BeijingClockFormat.format(Instant.now())
            }
        }
        val filter = IntentFilter(Intent.ACTION_TIME_TICK).apply { addAction(Intent.ACTION_TIME_CHANGED) }
        ContextCompat.registerReceiver(context, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        time = BeijingClockFormat.format(Instant.now())
        onStopOrDispose { context.unregisterReceiver(receiver) }
    }
    Text(
        text = time,
        modifier = modifier,
        color = Color.White,
        style = MaterialTheme.typography.titleMedium.copy(
            fontSize = 35.sp,
            shadow = Shadow(Color.Black, Offset(0f, 1f), blurRadius = 5f),
        ),
    )
}

@Composable
internal fun PlaybackProgressLine(
    positionMs: () -> Long,
    durationMs: Long,
    modifier: Modifier = Modifier,
) {
    val fraction = (positionMs().coerceIn(0L, durationMs).toDouble() / durationMs).toFloat()
    Canvas(modifier.fillMaxWidth().height(3.dp).progressSemantics(fraction)) {
        drawRect(ProgressTrackColor)
        if (fraction > 0f) {
            drawRect(
                ProgressPlayedColor,
                size = Size(size.width * fraction, size.height),
            )
        }
    }
}
