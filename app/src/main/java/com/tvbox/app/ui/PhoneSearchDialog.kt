package com.tvbox.app.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.tvbox.app.data.PhoneSearchMode
import com.tvbox.app.ui.components.LocalShowShortcutKeyHints
import com.tvbox.app.ui.components.tvFocusScale
import com.tvbox.app.ui.theme.TvColors

@Composable
internal fun PhoneSearchInputRow(
    onPhoneInput: () -> Unit,
    fontScale: Float,
    phoneInputEnabled: Boolean = true,
    showMenuKey: Boolean = false,
    input: @Composable RowScope.() -> Unit,
    actions: @Composable RowScope.() -> Unit,
) {
    val showMenuKeyHint = showMenuKey && LocalShowShortcutKeyHints.current
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val compact = maxWidth < (620 * fontScale).dp
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(if (compact) 8.dp else 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                PhoneInputButton(onPhoneInput, phoneInputEnabled, showMenuKeyHint, compact)
                input()
                if (!compact) actions()
            }
            if (compact) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                    verticalAlignment = Alignment.CenterVertically,
                ) { actions() }
            }
        }
    }
}

@Composable
private fun PhoneInputButton(onClick: () -> Unit, enabled: Boolean, showMenuKey: Boolean, compact: Boolean) {
    val shape = RoundedCornerShape(50)
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.tvFocusScale(shape),
        shape = shape,
        contentPadding = PaddingValues(horizontal = if (compact) 10.dp else 14.dp, vertical = 8.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = TvColors.SurfaceRaised,
            contentColor = TvColors.TextPrimary,
        ),
    ) {
        val title: @Composable () -> Unit = {
            Text(
                "扫码输入",
                style = if (compact) MaterialTheme.typography.labelMedium else MaterialTheme.typography.labelLarge,
                maxLines = 1,
            )
        }
        val menuKey: @Composable () -> Unit = {
            Text("· 菜单键", color = TvColors.Accent, style = MaterialTheme.typography.labelSmall, maxLines = 1)
        }
        if (showMenuKey && compact) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                title()
                menuKey()
            }
        } else {
            title()
            if (showMenuKey) {
                Spacer(Modifier.width(6.dp))
                menuKey()
            }
        }
    }
}

@Composable
internal fun PhoneSearchDialog(state: TvBoxUiState, actions: TvBoxViewModel) {
    val mode = state.phoneSearchSessionMode ?: return
    val aiRecommend = mode == PhoneSearchMode.AiRecommend
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, actions, mode) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) actions.closePhoneSearchDialogFor(mode)
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            actions.closePhoneSearchDialogFor(mode)
        }
    }
    AlertDialog(
        onDismissRequest = actions::closePhoneSearchDialog,
        title = { Text("扫码输入") },
        text = {
            Column(Modifier.heightIn(max = 440.dp).verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    if (aiRecommend) "手机扫码后填写找片需求，提交后电视会开始生成 AI 推荐。"
                    else "手机扫码后，在输入窗口填写影片名称并提交，电视会直接开始搜索。",
                )
                val url = state.phoneSearchUrl
                if (url != null) {
                    val bitmap = remember(url) { createQrBitmap(url, 480) }
                    Image(bitmap.asImageBitmap(), if (aiRecommend) "AI 推荐输入二维码" else "手机搜索二维码",
                        Modifier.sizeIn(maxWidth = 240.dp, maxHeight = 240.dp))
                    Text("二维码 5 分钟有效，仅可成功提交一次。", style = MaterialTheme.typography.bodySmall)
                } else if (state.phoneSearchError == null) {
                    CircularProgressIndicator()
                    Text("正在生成二维码…")
                }
                state.phoneSearchError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                Text("手机请连接盒子所在网络的 WIFI。盒子接网线也可以。访客网络隔离可能导致连接失败。",
                    style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = {
            if (state.phoneSearchError != null) Button(onClick = actions::openPhoneSearchDialog) { Text("重新生成") }
            else TextButton(onClick = actions::closePhoneSearchDialog) { Text("取消") }
        },
        dismissButton = {
            if (state.phoneSearchError != null) TextButton(onClick = actions::closePhoneSearchDialog) { Text("取消") }
        },
    )
}
