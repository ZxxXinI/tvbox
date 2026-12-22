package com.tvbox.app.ui

import android.os.Process
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.lifecycle.compose.LifecycleResumeEffect
import kotlin.system.exitProcess

@Composable
internal fun HomeExitPrompt(modifier: Modifier = Modifier) {
    val activity = LocalActivity.current
    var dialogVisible by remember { mutableStateOf(false) }
    val confirmFocus = remember { FocusRequester() }
    LifecycleResumeEffect(Unit) {
        onPauseOrDispose { dialogVisible = false }
    }
    BackHandler(enabled = !dialogVisible) {
        dialogVisible = true
    }
    if (dialogVisible) {
        LaunchedEffect(Unit) {
            runCatching { confirmFocus.requestFocus() }
        }
        AlertDialog(
            onDismissRequest = { dialogVisible = false },
            title = { Text("退出应用") },
            text = { Text("确定要退出 TVBox 吗？") },
            confirmButton = {
                SettingsActionButton(
                    text = "确定",
                    onClick = {
                        dialogVisible = false
                        activity?.finishAndRemoveTask()
                        Process.killProcess(Process.myPid())
                        exitProcess(0)
                    },
                    selected = true,
                    modifier = Modifier.focusRequester(confirmFocus),
                )
            },
            dismissButton = {
                SettingsActionButton(
                    text = "取消",
                    onClick = { dialogVisible = false },
                )
            },
        )
    }
}
