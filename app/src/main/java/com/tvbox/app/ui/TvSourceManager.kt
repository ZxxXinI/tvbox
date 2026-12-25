package com.tvbox.app.ui

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.tvbox.app.data.LOCAL_TV_SOURCE_PATH_EXAMPLE
import com.tvbox.app.data.hasDirectTvFileAccess
import com.tvbox.app.data.readLocalTvPlaylist
import com.tvbox.app.domain.CustomTvSource
import com.tvbox.app.domain.LiveChannel
import com.tvbox.app.ui.components.PageSurface
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException

enum class TvSourceInputMode { Subscription, LocalFile }

data class TvSourceEditorState(
    val inputMode: TvSourceInputMode? = null,
    val address: String = "",
    val filePath: String = "",
    val pickerRequested: Boolean = false,
    val pathPermissionRequired: Boolean = false,
    val loading: Boolean = false,
    val error: String? = null,
    val preview: TvSourceImportPreview? = null,
    val qrVisible: Boolean = false,
    val qrUrl: String? = null,
    val qrError: String? = null,
)

data class TvSourceImportPreview(
    val name: String,
    val subscriptionUrl: String?,
    val channels: List<LiveChannel>,
    val selectedGroups: Set<String> = channels.mapTo(linkedSetOf()) { it.groupName },
)

@Composable
internal fun TvSourceManager(
    editor: TvSourceEditorState,
    sources: List<CustomTvSource>,
    actions: TvBoxViewModel,
) {
    val context = LocalContext.current
    val resolver = context.contentResolver
    val onFileSelected: (Uri?) -> Unit = { uri ->
        if (uri != null) {
            actions.previewLocalTvSource {
                val name = withContext(Dispatchers.IO) {
                    runCatching {
                        resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                            ?.use { if (it.moveToFirst()) it.getString(0) else null }
                    }.getOrNull()?.trim()?.take(80)?.takeIf(String::isNotEmpty) ?: "本地频道列表"
                }
                name to readLocalTvPlaylist {
                    resolver.openInputStream(uri) ?: throw IOException("无法打开所选文件，请重新选择。")
                }
            }
        }
    }
    val openFile = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument(), onFileSelected)
    val getFile = rememberLauncherForActivityResult(ActivityResultContracts.GetContent(), onFileSelected)
    val chooseFile: () -> Unit = {
        // Some Android TV file providers report M3U as plain text or as a binary file.
        val opened = launchTvSystemActivity { openFile.launch(arrayOf("*/*")) } ||
            launchTvSystemActivity { getFile.launch("*/*") }
        if (!opened) {
            actions.reportTvSourceError("无法打开系统文件选择器，可以手填文件路径或扫码填写。")
        }
    }
    LaunchedEffect(editor.pickerRequested) {
        if (editor.pickerRequested) {
            actions.onTvLocalPickerOpened()
            chooseFile()
        }
    }
    val storagePermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) actions.previewTvLocalFilePath()
    }
    val fileAccessSettings = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        if (hasDirectTvFileAccess(context)) actions.previewTvLocalFilePath()
    }
    val requestFileAccess: () -> Unit = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val appAccess = Intent(
                Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                Uri.fromParts("package", context.packageName, null),
            )
            val opened = launchTvSystemActivity { fileAccessSettings.launch(appAccess) } ||
                launchTvSystemActivity {
                    fileAccessSettings.launch(Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION))
                }
            if (!opened) {
                actions.reportTvSourceError("无法打开授权页面，请在电视系统设置中为 TVBox 开启文件访问权限。")
            }
        } else if (!launchTvSystemActivity { storagePermission.launch(Manifest.permission.READ_EXTERNAL_STORAGE) }) {
            actions.reportTvSourceError("请在电视系统设置中为 TVBox 开启存储读取权限。")
        }
    }
    val addFocus = remember { FocusRequester() }
    val scanFocus = remember { FocusRequester() }
    LaunchedEffect(editor.inputMode, editor.preview != null, editor.qrVisible, editor.loading, editor.pickerRequested) {
        if (editor.preview == null && !editor.qrVisible && !editor.loading && !editor.pickerRequested) {
            (if (editor.inputMode == null) addFocus else scanFocus).requestPlayerControlFocus()
        }
    }
    var deleteSource by remember { mutableStateOf<CustomTvSource?>(null) }
    deleteSource?.let { source ->
        AlertDialog(
            onDismissRequest = { deleteSource = null },
            title = { Text("移除电视源？") },
            text = { Text("「${source.name}」中的条目将从电视列表移除。") },
            confirmButton = {
                SettingsActionButton("移除", {
                    actions.removeTvSource(source.id)
                    deleteSource = null
                })
            },
            dismissButton = { SettingsActionButton("取消", { deleteSource = null }) },
        )
    }
    if (editor.qrVisible) {
        val localFile = editor.inputMode == TvSourceInputMode.LocalFile
        PhoneConfigDialog(
            title = if (localFile) "手机扫码填写文件路径" else "手机扫码添加电视源",
            instructions = if (localFile) "在手机上填写电视上的文件路径，再回到电视查看读取结果。"
                else "在手机上填写频道列表地址，再回到电视选择分组。",
            url = editor.qrUrl,
            savedMessage = null,
            error = editor.qrError,
            onRegenerate = actions::openTvSourceQr,
            onClose = actions::closeTvSourceQr,
        )
    }
    editor.preview?.let { TvSourcePreviewDialog(it, actions) }

    PageSurface { padding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(padding),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("自定义电视源", style = MaterialTheme.typography.headlineMedium)
                SettingsActionButton("返回", actions::backTvSourceEditor)
            }
            BoxWithConstraints(Modifier.fillMaxWidth().weight(1f)) {
                val sideBySide = maxWidth >= 680.dp && editor.inputMode != null
                val scroll = Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
                val form: @Composable (Modifier) -> Unit = { modifier ->
                    when (editor.inputMode) {
                        TvSourceInputMode.Subscription -> TvSubscriptionForm(editor, scanFocus, actions, modifier)
                        TvSourceInputMode.LocalFile ->
                            TvLocalFileForm(editor, scanFocus, actions, chooseFile, requestFileAccess, modifier)
                        null -> Unit
                    }
                }
                val list: @Composable (Modifier) -> Unit = { modifier ->
                    Column(modifier, verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        SettingsGroup("添加电视源") {
                            SettingsRow(
                                "导入本地文件", ".m3u / .m3u8 / .txt / .json", enabled = !editor.loading,
                                modifier = Modifier.focusRequester(addFocus),
                                onClick = actions::openTvLocalImport,
                            )
                            SettingsDivider()
                            SettingsRow(
                                "添加订阅地址", "HTTP / HTTPS", enabled = !editor.loading,
                                onClick = actions::openTvSubscription,
                            )
                        }
                        SettingsGroup("已添加") {
                            if (sources.isEmpty()) {
                                Text(
                                    "还没有自定义电视源",
                                    Modifier.padding(12.dp),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            sources.forEachIndexed { index, source ->
                                if (index > 0) SettingsDivider()
                                val kind = if (source.subscriptionUrl == null) "本地" else "订阅"
                                SettingsRow(source.name, "${source.channelCount} 条 · $kind") {
                                    deleteSource = source
                                }
                            }
                        }
                    }
                }
                if (sideBySide) {
                    Row(scroll, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        list(Modifier.weight(1f))
                        form(Modifier.weight(1.2f))
                    }
                } else {
                    Column(scroll, verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        form(Modifier.fillMaxWidth())
                        list(Modifier.fillMaxWidth())
                    }
                }
            }
        }
    }
}

private fun launchTvSystemActivity(launch: () -> Unit): Boolean = try {
    launch()
    true
} catch (_: ActivityNotFoundException) {
    false
} catch (_: SecurityException) {
    false
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TvLocalFileForm(
    editor: TvSourceEditorState,
    scanFocus: FocusRequester,
    actions: TvBoxViewModel,
    chooseFile: () -> Unit,
    requestFileAccess: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SettingsGroup("导入本地文件") {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("从电视存储或 U 盘选择 M3U、TXT 或 FongMi JSON 频道列表。", color = MaterialTheme.colorScheme.onSurfaceVariant)
                SettingsActionButton("选择文件", chooseFile, enabled = !editor.loading, selected = true)
            }
        }
        SettingsGroup("输入文件路径") {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("选不到文件时，可手填路径或用手机扫码填写。", color = MaterialTheme.colorScheme.onSurfaceVariant)
                OutlinedTextField(
                    value = editor.filePath,
                    onValueChange = actions::updateTvLocalFilePath,
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !editor.loading,
                    singleLine = true,
                    label = { Text("电视上的文件路径") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { actions.previewTvLocalFilePath() }),
                )
                Text("路径示例", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(LOCAL_TV_SOURCE_PATH_EXAMPLE, style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace)
                if (editor.loading) {
                    LinearProgressIndicator(Modifier.fillMaxWidth())
                    Text("正在读取频道列表…")
                }
                editor.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SettingsActionButton(
                        "手机扫码填写", actions::openTvSourceQr,
                        enabled = !editor.loading, modifier = Modifier.focusRequester(scanFocus),
                    )
                    SettingsActionButton(
                        "读取文件", actions::previewTvLocalFilePath,
                        enabled = !editor.loading && editor.filePath.isNotBlank(),
                    )
                    if (editor.pathPermissionRequired) {
                        SettingsActionButton("授权读取文件", requestFileAccess)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TvSubscriptionForm(
    editor: TvSourceEditorState,
    scanFocus: FocusRequester,
    actions: TvBoxViewModel,
    modifier: Modifier = Modifier,
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("添加订阅地址", style = MaterialTheme.typography.titleLarge)
        Text(
            "请输入 M3U、TXT 或 FongMi JSON 电视频道列表地址。在线订阅每 6 小时自动刷新。",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        OutlinedTextField(
            value = editor.address,
            onValueChange = actions::updateTvSubscriptionAddress,
            modifier = Modifier.fillMaxWidth(),
            enabled = !editor.loading,
            singleLine = true,
            label = { Text("订阅地址") },
            placeholder = { Text("https://example.com/iptv") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { actions.previewTvSubscription() }),
        )
        if (editor.loading) {
            LinearProgressIndicator(Modifier.fillMaxWidth())
            Text("正在验证订阅…")
        }
        editor.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SettingsActionButton("手机扫码填写", actions::openTvSourceQr, enabled = !editor.loading,
                modifier = Modifier.focusRequester(scanFocus))
            SettingsActionButton("验证格式", actions::previewTvSubscription, enabled = !editor.loading && editor.address.isNotBlank())
        }
    }
}

@Composable
private fun TvSourcePreviewDialog(preview: TvSourceImportPreview, actions: TvBoxViewModel) {
    val groups = remember(preview.channels) {
        preview.channels.groupingBy(LiveChannel::groupName).eachCount().entries.toList()
    }
    val firstGroup = remember { FocusRequester() }
    AlertDialog(
        onDismissRequest = actions::backTvSourceEditor,
        title = { Text("分组预览") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("识别到 ${preview.channels.size} 条播放条目。请选择要显示在「电视」里的分组。")
                if (groups.size == 1 && groups.first().key == "其他") {
                    Text(
                        "条目示例  ${preview.channels.take(3).joinToString("、") { it.name }}",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                    )
                }
                LazyColumn(Modifier.heightIn(max = 240.dp)) {
                    itemsIndexed(groups, key = { _, group -> group.key }) { index, group ->
                        val selected = group.key in preview.selectedGroups
                        SettingsRowContent(
                            title = group.key,
                            value = "${group.value} 条",
                            enabled = true,
                            input = Modifier.toggleable(selected, role = Role.Checkbox) {
                                actions.toggleTvSourceGroup(group.key)
                            },
                            modifier = if (index == 0) Modifier.focusRequester(firstGroup) else Modifier,
                            trailing = { Checkbox(selected, onCheckedChange = null) },
                        )
                    }
                }
                Text("已选 ${preview.selectedGroups.size} 个分组 · ${groups.sumOf { if (it.key in preview.selectedGroups) it.value else 0 }} 条")
                LaunchedEffect(Unit) { firstGroup.requestPlayerControlFocus() }
            }
        },
        dismissButton = { SettingsActionButton("上一步", actions::backTvSourceEditor) },
        confirmButton = { SettingsActionButton("保存所选", actions::saveTvSource, enabled = preview.selectedGroups.isNotEmpty()) },
    )
}
