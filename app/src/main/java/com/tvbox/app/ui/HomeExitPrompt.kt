package com.tvbox.app.ui

import android.os.SystemClock
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import kotlinx.coroutines.delay

@Composable
internal fun HomeExitPrompt(modifier: Modifier = Modifier) {
    val activity = LocalActivity.current
    var deadline by remember { mutableLongStateOf(0L) }
    LifecycleResumeEffect(Unit) {
        onPauseOrDispose { deadline = 0L }
    }
    BackHandler {
        val now = SystemClock.elapsedRealtime()
        if (now < deadline) {
            deadline = 0L
            activity?.finish()
        } else {
            deadline = now + 2_000L
        }
    }
    if (deadline > 0L) {
        LaunchedEffect(deadline) {
            delay((deadline - SystemClock.elapsedRealtime()).coerceAtLeast(0L))
            deadline = 0L
        }
        Surface(
            modifier.navigationBarsPadding().padding(bottom = 32.dp),
            shape = RoundedCornerShape(24.dp),
            color = Color.Black.copy(alpha = 0.85f),
        ) {
            Text(
                "再按一次退出应用", Modifier.padding(horizontal = 22.dp, vertical = 12.dp),
                color = Color.White, style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}
