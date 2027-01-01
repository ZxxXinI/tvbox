package com.tvbox.app.ui

import android.graphics.BitmapFactory
import android.util.Base64
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.tvbox.app.BuildConfig
import com.tvbox.app.data.FeedbackCaptcha
import com.tvbox.app.data.FeedbackFailure
import com.tvbox.app.data.FeedbackMetadata
import com.tvbox.app.data.FeedbackRepository
import com.tvbox.app.data.FeedbackType
import com.tvbox.app.domain.DeviceMode
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun FeedbackSettings(
    mode: DeviceMode,
    contentEntry: Modifier,
    mobile: Boolean,
    categoryFocus: FocusRequester,
    onDone: () -> Unit,
) {
    val repository = remember { FeedbackRepository() }
    val metadata = remember(mode) { FeedbackMetadata(BuildConfig.VERSION_NAME, mode.storageKey) }
    var direct by remember { mutableStateOf(mobile) }
    var type by remember { mutableStateOf<FeedbackType?>(null) }
    var picking by remember { mutableStateOf(false) }
    var description by remember { mutableStateOf("") }
    var contact by remember { mutableStateOf("") }
    var answer by remember { mutableStateOf("") }
    var captcha by remember { mutableStateOf<FeedbackCaptcha?>(null) }
    var challengeRequest by remember { mutableIntStateOf(0) }
    var loading by remember { mutableStateOf(false) }
    var sending by remember { mutableStateOf(false) }
    var captchaError by remember { mutableStateOf<String?>(null) }
    var submissionError by remember { mutableStateOf<String?>(null) }
    var ticket by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val qrFocus = remember { FocusRequester() }
    val directFocus = remember { FocusRequester() }
    val typeFocus = remember { FocusRequester() }
    val typeView = remember { BringIntoViewRequester() }
    val doneFocus = remember { FocusRequester() }
    val url = remember(metadata) { repository.formUrl(metadata) }
    var shortcutsExpanded by remember { mutableStateOf(false) }

    LaunchedEffect(direct, challengeRequest, url) {
        if (!direct || url == null || captcha != null) return@LaunchedEffect
        loading = true
        captchaError = null
        try {
            captcha = repository.captcha()
        } catch (error: FeedbackFailure) {
            captchaError = feedbackError(error)
        } finally {
            loading = false
        }
    }
    LaunchedEffect(ticket) {
        if (ticket != null && !mobile) doneFocus.requestPlayerControlFocus()
    }
    if (ticket != null) {
        Text("反馈已发送", Modifier.padding(12.dp), style = MaterialTheme.typography.titleMedium)
        Text("反馈编号：$ticket", Modifier.padding(horizontal = 12.dp, vertical = 4.dp))
        SettingsActionButton(
            "完成", onDone, modifier = contentEntry.focusRequester(doneFocus).focusProperties { left = categoryFocus },
        )
        return
    }
    Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        FeedbackPlaybackNotice()
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            SettingsActionButton("手机扫码", { if (!sending) direct = false }, selected = !direct,
                modifier = contentEntry.focusRequester(qrFocus)
                    .focusProperties { left = categoryFocus; right = directFocus })
            SettingsActionButton("直接填写", { if (!sending) direct = true }, selected = direct,
                modifier = Modifier.focusRequester(directFocus)
                    .focusProperties { left = qrFocus })
        }
        if (!direct) {
            if (url == null) {
                Text("反馈服务暂不可用，无法生成二维码。")
            } else {
                val qr = remember(url) { createQrBitmap(url, 480).asImageBitmap() }
                Surface(shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surfaceVariant) {
                    FlowRow(
                        Modifier.fillMaxWidth().padding(14.dp),
                        horizontalArrangement = Arrangement.spacedBy(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Image(qr, "问题反馈二维码", Modifier.size(168.dp))
                        Text(
                            "用手机扫码填写",
                            Modifier.align(Alignment.CenterVertically),
                            style = MaterialTheme.typography.titleMedium,
                        )
                    }
                }
            }
            FeedbackShortcuts(shortcutsExpanded) { shortcutsExpanded = !shortcutsExpanded }
            return@Column
        }

        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("反馈类型（必选）", style = MaterialTheme.typography.labelLarge)
            var typeFocused by remember { mutableStateOf(false) }
            Box(Modifier.fillMaxWidth()) {
                val color = if (typeFocused || type == null) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.onSurface
                OutlinedButton(
                    onClick = { picking = true },
                    enabled = !sending,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)
                        .bringIntoViewRequester(typeView)
                        .focusRequester(typeFocus)
                        .onFocusChanged { typeFocused = it.isFocused },
                    shape = MaterialTheme.shapes.small,
                    border = BorderStroke(
                        if (typeFocused) 2.dp else 1.dp,
                        if (typeFocused) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                    ),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                ) {
                    Text(
                        type?.label ?: "请选择反馈类型",
                        Modifier.weight(1f),
                        color = if (sending) MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f) else color,
                    )
                    Text(if (picking) "▴" else "▾", Modifier.clearAndSetSemantics { }, color = color)
                }
                DropdownMenu(expanded = picking, onDismissRequest = { picking = false }) {
                    val initialOptionFocus = remember { FocusRequester() }
                    LaunchedEffect(Unit) { if (!mobile) initialOptionFocus.requestPlayerControlFocus() }
                    FeedbackType.entries.forEach { item ->
                        DropdownMenuItem(
                            text = { Text(item.label) },
                            onClick = { picking = false; type = item },
                            modifier = if (item == (type ?: FeedbackType.entries.first())) {
                                Modifier.focusRequester(initialOptionFocus)
                            } else Modifier,
                        )
                    }
                }
            }
        }
        OutlinedTextField(description, { if (it.length <= 1500) description = it },
            Modifier.fillMaxWidth(), enabled = !sending, minLines = 3, maxLines = 5,
            label = { Text("问题描述") }, placeholder = { Text("请描述遇到的问题") })
        OutlinedTextField(contact, { if (it.length <= 100) contact = it },
            Modifier.fillMaxWidth(), enabled = !sending, singleLine = true,
            label = { Text("联系方式（选填）") }, placeholder = { Text("QQ 或邮箱") })
        val image = remember(captcha) {
            captcha?.image?.let { encoded ->
                runCatching {
                    val bytes = Base64.decode(encoded, Base64.DEFAULT)
                    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
                    if (bounds.outWidth in 1..512 && bounds.outHeight in 1..192) {
                        BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
                    } else null
                }.getOrNull()
            }
        }
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            OutlinedTextField(answer, { answer = it.filter { c -> c in '0'..'9' }.take(5) },
                Modifier.widthIn(max = 154.dp), enabled = !sending, singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                label = { Text("验证码") })
            image?.let { Image(it, "图形验证码", Modifier.size(104.dp, 42.dp).align(Alignment.CenterVertically)) }
            SettingsActionButton(if (loading) "加载中" else "换一张", {
                captcha = null
                answer = ""
                challengeRequest++
            }, enabled = url != null && !loading && !sending, modifier = Modifier.align(Alignment.CenterVertically))
        }
        val error = submissionError ?: captchaError ?: when {
            url == null -> "反馈服务暂不可用。"
            captcha != null && image == null -> "验证码无法显示，请换一张。"
            else -> null
        }
        error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        Text("随反馈发送：${metadata.version}、${mode.displayName}", style = MaterialTheme.typography.bodySmall)
        SettingsActionButton(
            if (sending) "正在发送" else "发送反馈",
            enabled = sending || (description.isNotBlank() && image != null && answer.length == 5),
            onClick = click@{
                if (sending) return@click
                val selectedType = type ?: run {
                    scope.launch {
                        if (!mobile) typeFocus.requestFocus()
                        typeView.bringIntoView()
                        picking = true
                    }
                    return@click
                }
                val currentCaptcha = captcha ?: return@click
                sending = true
                submissionError = null
                scope.launch {
                    try {
                        ticket = repository.submit(selectedType, description, contact, currentCaptcha, answer, metadata)
                    } catch (error: FeedbackFailure) {
                        submissionError = feedbackError(error)
                        if (error.error == "captcha" || error.error == "unavailable") {
                            captcha = null
                            answer = ""
                            challengeRequest++
                        }
                    } finally {
                        sending = false
                    }
                }
            },
        )
        FeedbackShortcuts(shortcutsExpanded) { shortcutsExpanded = !shortcutsExpanded }
    }
}

@Composable
private fun FeedbackPlaybackNotice() {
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
            Text("影视播放：应用内的默认影视线路由项目从网络收集整理，线路的可用性可能会变化。遇到卡顿、一直转圈或无法播放时，请先换一条线路试试。如果多条线路都无法播放，建议检查设备的网络连接、DNS 和网关设置。",
                style = MaterialTheme.typography.bodyMedium)
            Text("电视直播：默认频道使用从网络收集的公开免费线路。单条线路失效或播放不稳定时，请先换线。",
                style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun FeedbackShortcuts(expanded: Boolean, onToggle: () -> Unit) {
    OutlinedButton(onClick = onToggle, modifier = Modifier.fillMaxWidth()) {
        Text("遥控器快捷键", Modifier.weight(1f))
        Text(if (expanded) "▴" else "▾", Modifier.clearAndSetSemantics { })
    }
    if (expanded) {
        Column(Modifier.padding(horizontal = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(
                "首页：1 历史、2 搜索、3 AI 推荐、4 电视、5 直播、6 设置。",
                "搜索：菜单键打开扫码输入。",
                "影视播放：确认键展开操作栏；画面或进度条上的左右键每次快退／快进 10 秒，长按连续移动；1／3 切集，菜单键切换倍速。",
                "电视直播：确认键打开频道栏；收起时左右键换台、上下键切线路；数字键输入频道号。",
                "平台直播：支持弹幕时，菜单键打开弹幕设置。",
            ).forEach { Text(it, style = MaterialTheme.typography.bodyMedium) }
        }
    }
}

private fun feedbackError(error: FeedbackFailure): String = when (error.error) {
    "invalid" -> "请检查填写内容。"
    "captcha" -> "验证码错误或已过期，请重新填写。"
    "rate" -> "操作太频繁，请稍后再试。"
    else -> "暂时无法连接反馈服务，请稍后重试。"
}
