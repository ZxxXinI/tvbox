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
    homeSourceId: String,
    onAdd: () -> Unit,
    onSetHome: (String) -> Unit,
    onDelete: (String) -> Unit,
    onClose: () -> Unit,
) {
    val listState = rememberLazyListState()
    val rowFocus = remember { FocusRequester() }
    val addFocus = remember { FocusRequester() }
    val cancelFocus = remember { FocusRequester() }
    val setHomeFocus = remember { FocusRequester() }
    var selectedId by remember { mutableStateOf<String?>(null) }
    var confirmingDelete by remember { mutableStateOf(false) }
    var targetIndex by remember { mutableStateOf<Int?>(null) }
    val selected = sources.firstOrNull { it.id == selectedId }
    val isHome = selected?.id == homeSourceId
    val restoreIndex = targetIndex?.takeIf { sources.isNotEmpty() }?.coerceAtMost(sources.lastIndex)
    val back = {
        when {
            selected == null -> onClose()
            confirmingDelete -> confirmingDelete = false
            else -> selectedId = null
        }
    }

    AlertDialog(
        onDismissRequest = back,
        title = { Text(when {
            selected == null -> "管理自定义影视源"
            confirmingDelete -> "删除影视源？"
            else -> selected.name
        }) },
        text = {
            if (selected != null) {
                if (confirmingDelete) Text("要删除「${selected.name}」吗？")
                else Column {
                    if (isHome) Text("当前首页数据源", style = MaterialTheme.typography.bodySmall)
                    SettingsRow("删除影视源", onClick = { confirmingDelete = true })
                }
            } else if (sources.isEmpty()) {
                Text("还没有自定义影视源。")
            } else {
                Column {
                    Text("选择影视源可设为首页源或删除。", style = MaterialTheme.typography.bodySmall)
                    LazyColumn(Modifier.heightIn(max = 230.dp), state = listState) {
                        itemsIndexed(sources, key = { _, source -> source.id }) { index, source ->
                            SettingsRow(
                                title = source.name,
                                value = if (source.id == homeSourceId) "首页源" else "",
                                modifier = if (index == restoreIndex) {
                                    Modifier.focusRequester(rowFocus)
                                } else Modifier,
                                onClick = {
                                    targetIndex = index
                                    selectedId = source.id
                                    confirmingDelete = false
                                },
                            )
                        }
                    }
                }
            }
            // Focus the dialog content after it is attached to its own window.
            LaunchedEffect(selected?.id, confirmingDelete, homeSourceId, sources, restoreIndex) {
                when {
                    selected != null && (confirmingDelete || isHome) -> cancelFocus.requestPlayerControlFocus()
                    selected != null -> setHomeFocus.requestPlayerControlFocus()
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
        dismissButton = {
            SettingsActionButton(
                if (confirmingDelete && selected != null) "取消" else "返回",
                back, modifier = Modifier.focusRequester(cancelFocus),
            )
        },
        confirmButton = {
            when {
                selected == null -> SettingsActionButton("添加影视源", onAdd, modifier = Modifier.focusRequester(addFocus))
                confirmingDelete -> SettingsActionButton("删除", {
                    onDelete(selected.id)
                    selectedId = null
                    confirmingDelete = false
                })
                !isHome -> SettingsActionButton("设为首页源", {
                    onSetHome(selected.id)
                    selectedId = null
                }, modifier = Modifier.focusRequester(setHomeFocus))
                else -> Unit
            }
        },
    )
}
