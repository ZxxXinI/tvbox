package com.tvbox.app.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.tvbox.app.data.AiApiEndpoints
import com.tvbox.app.data.isAiApiKey
import com.tvbox.app.domain.AiProvider
import com.tvbox.app.domain.AppSettings
import kotlinx.coroutines.launch

@Composable
internal fun MobileVideoApiForm(actions: TvBoxViewModel, onClose: () -> Unit) {
    var name by remember { mutableStateOf("") }
    var address by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    val keyboard = LocalSoftwareKeyboardController.current
    MobileSettingsDetail("添加影视源", onClose) {
        Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedTextField(
                name, { name = it.take(128); error = null }, Modifier.fillMaxWidth(), singleLine = true,
                label = { Text("影视源名称") },
            )
            OutlinedTextField(
                address, { address = it.take(2048); error = null }, Modifier.fillMaxWidth(), singleLine = true,
                label = { Text("MacCms 接口地址") },
                placeholder = { Text("https://example.com/api.php/provide/vod/") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
            )
            error?.let { FormError(it) }
            Button(onClick = {
                val problem = actions.addVideoApiFromDevice(name, address)
                error = problem
                if (problem == null) {
                    keyboard?.hide()
                    onClose()
                }
            }, modifier = Modifier.fillMaxWidth()) { Text("保存") }
        }
    }
}

@Composable
internal fun MobileAiConfigForm(
    provider: AiProvider, settings: AppSettings, actions: TvBoxViewModel, onClose: () -> Unit,
) {
    val custom = settings.customAiConfig.takeIf { provider.isCustom }
    val preset = settings.aiModelConfigs[provider.id]
    var address by remember { mutableStateOf(custom?.apiBaseUrl.orEmpty()) }
    // Do not put the API Key into the saved instance state or seed the field with the saved credential.
    var keyInput by remember { mutableStateOf("") }
    var keyVisible by remember { mutableStateOf(false) }
    var modelId by remember { mutableStateOf(if (provider.isCustom) custom?.modelId.orEmpty()
        else preset?.modelId.orEmpty().ifBlank { provider.defaultModel }) }
    var error by remember { mutableStateOf<String?>(null) }
    var options by remember { mutableStateOf<List<String>>(emptyList()) }
    var fetching by remember { mutableStateOf(false) }
    var choosing by remember { mutableStateOf(false) }
    val keyboard = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    val scope = rememberCoroutineScope()
    val savedKeyAvailable = if (provider.isCustom) {
        custom?.apiKey?.isAiApiKey() == true && AiApiEndpoints.parse(address)?.baseUrl == custom.apiBaseUrl
    } else preset?.apiKey?.isAiApiKey() == true
    val editCredentials = {
        options = emptyList()
        error = null
    }
    MobileSettingsDetail("配置大模型", onClose) {
        Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(provider.name, style = MaterialTheme.typography.titleMedium)
            if (provider.isCustom) {
                OutlinedTextField(
                    address, { address = it.take(1024); editCredentials() }, Modifier.fillMaxWidth(),
                    label = { Text("API 地址") }, placeholder = { Text("https://api.example.com/v1") },
                    singleLine = true, enabled = !fetching,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                )
            }
            OutlinedTextField(
                keyInput, { keyInput = it.take(1024); editCredentials() }, Modifier.fillMaxWidth(),
                label = { Text("API Key") },
                placeholder = { Text(if (savedKeyAvailable) "留空使用原 Key" else "请输入 API Key") },
                visualTransformation = if (keyVisible) VisualTransformation.None else PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                trailingIcon = {
                    if (keyInput.isNotEmpty()) TextButton(onClick = { keyVisible = !keyVisible }, enabled = !fetching) {
                        Text(if (keyVisible) "隐藏" else "显示")
                    }
                },
                singleLine = true, enabled = !fetching,
            )
            if (provider.isCustom) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedButton(onClick = {
                        if (fetching) return@OutlinedButton
                        keyboard?.hide()
                        focusManager.clearFocus()
                        keyVisible = false
                        error = null
                        options = emptyList()
                        fetching = true
                        val requestedAddress = address
                        val requestedKey = keyInput
                        scope.launch {
                            try {
                                val result = actions.loadCustomAiModelsFromDevice(requestedAddress, requestedKey)
                                if (address != requestedAddress || keyInput != requestedKey) return@launch
                                options = result.models
                                if (options.isEmpty()) {
                                    error = "${result.error ?: "服务未返回可选模型。"} 可手动填写模型 ID。"
                                } else choosing = true
                            } finally {
                                fetching = false
                            }
                        }
                    }, enabled = !fetching) { Text(if (fetching) "正在获取…" else "获取模型") }
                    if (options.isNotEmpty()) TextButton(onClick = {
                        keyboard?.hide()
                        focusManager.clearFocus()
                        choosing = true
                    }) { Text("选择模型") }
                }
            }
            OutlinedTextField(
                modelId, { modelId = it.take(256); error = null }, Modifier.fillMaxWidth(),
                singleLine = true, enabled = !fetching, label = { Text("模型 ID") },
                placeholder = { Text("填写服务商提供的模型 ID") },
            )
            error?.let { FormError(it) }
            Button(onClick = {
                val problem = actions.saveAiConfigurationFromDevice(provider.id, address, modelId, keyInput)
                error = problem
                if (problem == null) {
                    keyboard?.hide()
                    onClose()
                }
            }, modifier = Modifier.fillMaxWidth(), enabled = !fetching) { Text("保存") }
        }
    }
    if (choosing && options.isNotEmpty()) {
        MobileAiModelPicker(options, modelId, onDismiss = { choosing = false }) {
            modelId = it
            choosing = false
            error = null
        }
    }
}

@Composable
private fun FormError(message: String) {
    Text(message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
}

@Composable
private fun MobileAiModelPicker(
    options: List<String>, selected: String, onDismiss: () -> Unit, onSelect: (String) -> Unit,
) {
    var query by remember { mutableStateOf("") }
    val filtered = remember(options, query) { options.filter { it.contains(query.trim(), ignoreCase = true) } }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("选择模型") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                if (options.size > 6) OutlinedTextField(
                    query, { query = it }, Modifier.fillMaxWidth(), label = { Text("筛选模型") }, singleLine = true,
                )
                if (filtered.isEmpty()) Text("没有匹配的模型。")
                LazyColumn(Modifier.heightIn(max = 250.dp)) {
                    items(filtered, key = { it }) { model ->
                        Row(
                            Modifier.fillMaxWidth().heightIn(min = 48.dp)
                                .selectable(selected = model == selected, role = Role.RadioButton, onClick = { onSelect(model) })
                                .padding(vertical = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(selected = model == selected, onClick = null)
                            Text(model, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("返回") } },
    )
}
