package com.tvbox.app.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.tvbox.app.data.BilibiliLoginStatus

/** 直播账号管理（当前提供 B 站本机扫码登录，Cookie 仅保存在本机）。 */
@Composable
internal fun PlatformLiveAccountsDialog(
    state: TvBoxUiState,
    actions: TvBoxViewModel,
    onDismiss: () -> Unit,
) {
    LaunchedEffect(Unit) {
        if (state.bilibiliLogin == null && state.bilibiliLoginStatusError == null) {
            actions.refreshBilibiliLoginStatus()
        }
    }
    val login = state.bilibiliLogin
    val (statusText, statusColor) = bilibiliLoginStatusLine(login, state.bilibiliLoginStatusError)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("账号管理") },
        text = {
            Column(modifier = Modifier.width(560.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("哔哩哔哩", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(statusText, color = statusColor, style = MaterialTheme.typography.bodyMedium)
                Row(
                    modifier = Modifier.padding(top = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (login?.loggedIn == true) {
                        SettingsActionButton(text = "切换账号", onClick = actions::switchBilibiliAccount)
                        SettingsActionButton(text = "退出登录", onClick = actions::logoutBilibili)
                    } else {
                        SettingsActionButton(text = "扫码登录", onClick = actions::openBilibiliLoginDialog)
                    }
                    SettingsActionButton(text = "重新检测", onClick = actions::refreshBilibiliLoginStatus)
                }
                Text(
                    text = "登录后 B站直播可解锁原画 / 蓝光画质；登录信息仅保存在本机，不会上传到任何第三方服务器。",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        },
        confirmButton = { SettingsActionButton(text = "关闭", onClick = onDismiss) },
    )
}

@Composable
internal fun BilibiliLoginDialog(
    state: TvBoxUiState,
    actions: TvBoxViewModel,
) {
    val login = state.bilibiliLogin
    val qrUrl = state.bilibiliLoginQrUrl
    val showAccount = login?.loggedIn == true && !state.bilibiliLoginSwitching
    AlertDialog(
        onDismissRequest = actions::closeBilibiliLoginDialog,
        title = {
            Text(
                when {
                    showAccount -> "B站账号"
                    state.bilibiliLoginSwitching -> "切换 B站账号"
                    else -> "扫码登录 B站"
                },
            )
        },
        text = {
            Row(
                horizontalArrangement = Arrangement.spacedBy(22.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (!showAccount) {
                    Box(
                        modifier = Modifier
                            .size(220.dp)
                            .background(Color.White, RoundedCornerShape(8.dp))
                            .padding(10.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (qrUrl == null) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(44.dp),
                                    strokeWidth = 4.dp,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                                Text("加载中…", color = Color.DarkGray, style = MaterialTheme.typography.bodySmall)
                            }
                        } else {
                            val qrBitmap = remember(qrUrl) { createQrBitmap(qrUrl, 320) }
                            Image(
                                bitmap = qrBitmap.asImageBitmap(),
                                contentDescription = "B站登录二维码",
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                    }
                }
                Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    if (showAccount && login != null) {
                        Text(
                            text = "已登录：${login.name.ifBlank { "B站账号" }}",
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Text(
                            text = when {
                                !login.verified -> "暂时无法向 B站确认 Cookie 是否有效"
                                login.expiresAt.isNotBlank() -> "Cookie 有效，有效期至 ${login.expiresAt}"
                                else -> "Cookie 有效"
                            },
                            color = if (login.verified) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = "B站直播会按登录账号解析，可观看原画 / 蓝光。登录信息仅保存在本机。",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        if (state.bilibiliLoginSwitching) {
                            Text(
                                text = "当前账号：${login?.name?.ifBlank { null } ?: "B站账号"}。用新账号扫码确认后才会替换；直接关闭则保持当前账号。",
                                color = MaterialTheme.colorScheme.primary,
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                        Text(text = "打开 B站 App → 右上角扫一扫", style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = "未登录仅支持 720P 高清；登录后可观看原画 / 蓝光。登录信息仅保存在本机。",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (state.bilibiliLoginMessage.isNotBlank()) {
                        Text(
                            text = state.bilibiliLoginMessage,
                            color = MaterialTheme.colorScheme.primary,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }
            }
        },
        confirmButton = {
            if (showAccount) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    SettingsActionButton(text = "切换账号", onClick = actions::switchBilibiliAccount)
                    SettingsActionButton(text = "退出登录", onClick = actions::logoutBilibili)
                    SettingsActionButton(text = "关闭", onClick = actions::closeBilibiliLoginDialog)
                }
            } else {
                SettingsActionButton(text = "关闭", onClick = actions::closeBilibiliLoginDialog)
            }
        },
    )
}

@Composable
private fun bilibiliLoginStatusLine(login: BilibiliLoginStatus?, error: String?): Pair<String, Color> {
    val ok = MaterialTheme.colorScheme.primary
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val bad = MaterialTheme.colorScheme.error
    val expiry = login?.expiresAt?.takeIf { it.isNotBlank() }?.let { " · 有效期至 $it" }.orEmpty()
    return when {
        error != null -> "无法查询登录状态：$error" to bad
        login == null -> "正在检查 B站登录…" to muted
        login.loggedIn && login.verified -> "✓ 已登录：${login.name.ifBlank { "B站账号" }} · Cookie 有效$expiry" to ok
        login.loggedIn -> "已保存登录，暂时无法向 B站确认是否有效$expiry" to muted
        login.expired -> "✗ 登录已失效（Cookie 过期），当前仅看 720P" to bad
        else -> "未登录 · 当前仅支持 720P 高清" to muted
    }
}
