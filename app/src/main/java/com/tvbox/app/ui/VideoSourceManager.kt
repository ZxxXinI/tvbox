package com.tvbox.app.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.unit.dp
import com.tvbox.app.domain.CustomVideoApiLine

@Composable
internal fun VideoSourceManager(
    sources: List<CustomVideoApiLine>,
    onAdd: () -> Unit,
    onDelete: (String) -> Unit,
    onClose: () -> Unit,
) {
    val listState = rememberLazyListState()
    val rowFocus = remember { FocusRequester() }
    val addFocus = remember { FocusRequester() }
    val cancelFocus = remember { FocusRequester() }
    var pendingId by remember { mutableStateOf<String?>(null) }
    var targetIndex by remember { mutableStateOf<Int?>(null) }
    val pending = sources.firstOrNull { it.id == pendingId }
    val restoreIndex = targetIndex?.takeIf { sources.isNotEmpty() }?.coerceAtMost(sources.lastIndex)

    AlertDialog(
        onDismissRequest = { if (pending == null) onClose() else pendingId = null },
        title = { Text(if (pending == null) "管理自定义影视源" else "删除影视源？") },
        text = {
            if (pending != null) {
                Text("要删除「${pending.name}」吗？")
            } else if (sources.isEmpty()) {
                Text("还没有自定义影视源。")
            } else {
                Column {
                    Text("选择一个影视源即可删除", style = MaterialTheme.typography.bodySmall)
                    LazyColumn(Modifier.heightIn(max = 230.dp), state = listState) {
                        itemsIndexed(sources, key = { _, source -> source.id }) { index, source ->
                            SettingsRow(
                                title = source.name,
                                value = "删除",
                                modifier = if (index == restoreIndex) {
                                    Modifier.focusRequester(rowFocus)
                                } else Modifier,
                                onClick = {
                                    targetIndex = index
                                    pendingId = source.id
                                },
                            )
                        }
                    }
                }
            }
            // Focus the dialog content after it is attached to its own window.
            LaunchedEffect(pending?.id, sources, restoreIndex) {
                when {
                    pending != null -> cancelFocus.requestPlayerControlFocus()
                    restoreIndex == null -> addFocus.requestPlayerControlFocus()
                    else -> {
                        if (listState.layoutInfo.visibleItemsInfo.none { it.index == restoreIndex }) {
                            listState.scrollToItem(restoreIndex)
                        }
                        rowFocus.requestPlayerControlFocus()
                    }
                }
            }
        },
        dismissButton = if (pending != null) {
            { SettingsActionButton("取消", { pendingId = null }, modifier = Modifier.focusRequester(cancelFocus)) }
        } else {
            { SettingsActionButton("返回", onClose) }
        },
        confirmButton = {
            if (pending == null) {
                SettingsActionButton("添加影视源", onAdd, modifier = Modifier.focusRequester(addFocus))
            } else {
                SettingsActionButton("删除", {
                    onDelete(pending.id)
                    pendingId = null
                })
            }
        },
    )
}
