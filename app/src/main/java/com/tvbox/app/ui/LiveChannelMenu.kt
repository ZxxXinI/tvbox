package com.tvbox.app.ui

import android.view.KeyEvent as AndroidKeyEvent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.tvbox.app.domain.LiveChannel
import com.tvbox.app.domain.LiveChannelCatalog
import com.tvbox.app.domain.LiveChannelSource
import kotlinx.coroutines.launch

private val channelMenuAccent = Color(0xFF7AE2BA)
private val channelMenuLine = Color.White.copy(alpha = 0.10f)
private val channelMenuMuted = Color.White.copy(alpha = 0.62f)

@Composable
internal fun LiveChannelMenu(
    state: TvBoxUiState,
    sourceId: String?,
    sourcePickerVisible: Boolean,
    isTelevision: Boolean,
    isPortraitPhone: Boolean,
    onSourcePickerChange: (Boolean) -> Unit,
    onSourceSelected: (String?) -> Unit,
    onChannelSelected: (LiveChannel) -> Unit,
    onClose: (() -> Unit)?,
    onPlaybackInfo: () -> Unit,
    infoFocus: FocusRequester,
    modifier: Modifier = Modifier,
) {
    val catalog = state.liveCatalog
    val channels = catalog.channelsFor(sourceId)
    val playing = state.livePlayingChannel
    val playingInScope = playing?.takeIf {
        state.liveSourceId == sourceId || sourceId == null || catalog.sources.size == 1
    }?.let { current ->
        channels.firstOrNull { it.menuKey() == current.menuKey() }
    }
    val canSwitchSource = catalog.sources.size > 1
    val pickerOpen = sourcePickerVisible && canSwitchSource
    val sourceFocus = remember { FocusRequester() }
    var openedFromSourceId by remember { mutableStateOf<String?>(null) }
    var restoreSourceFocus by remember { mutableStateOf(false) }
    LaunchedEffect(pickerOpen, sourceId) {
        if (pickerOpen) {
            openedFromSourceId = sourceId
            restoreSourceFocus = true
        } else if (restoreSourceFocus) {
            restoreSourceFocus = false
            if (canSwitchSource && sourceId == openedFromSourceId) {
                sourceFocus.requestPlayerControlFocus()
            }
        }
    }
    LaunchedEffect(sourcePickerVisible, canSwitchSource) {
        if (sourcePickerVisible && !canSwitchSource) onSourcePickerChange(false)
    }

    Surface(
        modifier = modifier.windowInsetsPadding(WindowInsets.safeDrawing),
        shape = if (isPortraitPhone) RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp) else RoundedCornerShape(0.dp),
        color = Color(0xF0101514),
        contentColor = Color.White,
    ) {
        Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
            if (isPortraitPhone) {
                Box(
                    Modifier.align(Alignment.CenterHorizontally).padding(top = 10.dp)
                        .size(width = 36.dp, height = 3.dp).background(Color.White.copy(alpha = 0.25f), CircleShape),
                )
            }
            Row(
                Modifier.fillMaxWidth().heightIn(min = 58.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("频道", Modifier.weight(1f), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                if (canSwitchSource) {
                    val sourceName = catalog.sources.firstOrNull { it.id == sourceId }?.name ?: "全部频道"
                    ControlButton(
                        text = "⌄  $sourceName",
                        onClick = { onSourcePickerChange(!pickerOpen) },
                        modifier = Modifier.widthIn(max = 180.dp).focusRequester(sourceFocus)
                            .focusProperties { up = FocusRequester.Cancel },
                    )
                }
                onClose?.let { ControlButton("关闭", it) }
            }
            if (!pickerOpen) {
                Row(
                    Modifier.fillMaxWidth().padding(bottom = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.End),
                ) {
                    ControlButton(
                        "播放信息", onPlaybackInfo,
                        Modifier.focusRequester(infoFocus)
                            .focusProperties { up = if (canSwitchSource) sourceFocus else FocusRequester.Cancel },
                    )
                }
            }
            HorizontalDivider(color = channelMenuLine)
            Box(Modifier.fillMaxWidth().weight(1f)) {
                key(sourceId) {
                    LiveGroupedChannels(
                        channels = channels,
                        playing = playingInScope,
                        pickerOpen = pickerOpen,
                        sourceFocus = infoFocus,
                        onChannelSelected = onChannelSelected,
                    )
                }
                if (pickerOpen) {
                    Box(Modifier.matchParentSize().pointerInput(Unit) {
                        detectTapGestures { onSourcePickerChange(false) }
                    })
                    LiveChannelSourcePicker(
                        catalog = catalog,
                        sourceId = sourceId,
                        sourceFocus = sourceFocus,
                        onSourceSelected = onSourceSelected,
                        modifier = Modifier.align(Alignment.TopEnd).padding(top = 6.dp),
                    )
                }
            }
            if (isTelevision) {
                HorizontalDivider(color = channelMenuLine)
                Text(
                    "↑↓ 浏览    ←→ 切换栏位    确认 播放",
                    Modifier.padding(vertical = 10.dp),
                    color = channelMenuMuted,
                    style = MaterialTheme.typography.labelSmall,
                )
            }
        }
    }
}

@Composable
private fun LiveGroupedChannels(
    channels: List<LiveChannel>,
    playing: LiveChannel?,
    pickerOpen: Boolean,
    sourceFocus: FocusRequester,
    onChannelSelected: (LiveChannel) -> Unit,
) {
    val groups: List<String?> = remember(channels) {
        val names = channels.map(LiveChannel::groupName).distinct()
        if (names.size > 1) listOf(null) + names else names
    }
    var selectedGroup by remember { mutableStateOf(playing?.groupName ?: groups.firstOrNull()) }
    val groupIndex = groups.indexOf(selectedGroup).coerceAtLeast(0)
    val group = groups.getOrNull(groupIndex)
    val visible = remember(channels, group) { group?.let { name -> channels.filter { it.groupName == name } } ?: channels }
    val playingIndex = visible.indexOfFirst { it.number == playing?.number }.coerceAtLeast(0)
    var lastFocusedChannel by remember(group) { mutableStateOf<String?>(null) }
    val channelIndex = visible.indexOfFirst { it.menuKey() == lastFocusedChannel }.takeIf { it >= 0 } ?: playingIndex
    val groupFocus = remember { FocusRequester() }
    val channelFocus = remember { FocusRequester() }
    val groupList = rememberLazyListState(initialFirstVisibleItemIndex = groupIndex)
    val channelList = remember(group) { LazyListState(firstVisibleItemIndex = playingIndex) }
    val scope = rememberCoroutineScope()
    var moveToChannel by remember { mutableStateOf(true) }

    LaunchedEffect(channelList, channelIndex, pickerOpen, moveToChannel) {
        if (!moveToChannel || pickerOpen || visible.isEmpty()) return@LaunchedEffect
        if (channelList.layoutInfo.visibleItemsInfo.none { it.index == channelIndex }) {
            channelList.scrollToItem(channelIndex)
        }
        channelFocus.requestPlayerControlFocus()
        moveToChannel = false
    }

    BoxWithConstraints(Modifier.fillMaxSize().padding(top = 10.dp, bottom = 6.dp)) {
        val groupWidth = (maxWidth * 0.38f).coerceAtMost(132.dp)
        Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Column(Modifier.width(groupWidth).fillMaxHeight()) {
                LiveChannelColumnLabel("分组")
                LazyColumn(
                    state = groupList,
                    modifier = Modifier.weight(1f).liveChannelColumnKeys(
                        onRight = { moveToChannel = true },
                    ).focusGroup(),
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    itemsIndexed(groups, key = { _, name -> name?.let { "group:$it" } ?: "all-groups" }) { index, name ->
                        LiveMenuRow(
                            name = name ?: "全部频道",
                            selected = index == groupIndex,
                            enabled = !pickerOpen,
                            trailing = if (index == groupIndex) "›" else null,
                            onClick = { selectedGroup = name },
                            onFocused = { selectedGroup = name },
                            modifier = (if (index == groupIndex) Modifier.focusRequester(groupFocus) else Modifier)
                                .liveMenuBoundary(index, groups.lastIndex, sourceFocus),
                        )
                    }
                }
            }
            Box(Modifier.width(1.dp).fillMaxHeight().background(channelMenuLine))
            Column(Modifier.weight(1f).fillMaxHeight()) {
                LiveChannelColumnLabel(group ?: "频道列表")
                LazyColumn(
                    state = channelList,
                    modifier = Modifier.weight(1f).liveChannelColumnKeys(
                        onLeft = {
                            scope.launch {
                                if (groupList.layoutInfo.visibleItemsInfo.none { it.index == groupIndex }) {
                                    groupList.scrollToItem(groupIndex)
                                }
                                groupFocus.requestPlayerControlFocus()
                            }
                        },
                    ).focusGroup(),
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    itemsIndexed(visible, key = { _, channel -> channel.menuKey() }) { index, channel ->
                        LiveMenuRow(
                            name = channel.name,
                            selected = channel.number == playing?.number,
                            enabled = !pickerOpen,
                            number = channel.number,
                            onClick = { onChannelSelected(channel) },
                            onFocused = { lastFocusedChannel = channel.menuKey() },
                            modifier = (if (index == channelIndex) Modifier.focusRequester(channelFocus) else Modifier)
                                .liveMenuBoundary(index, visible.lastIndex, sourceFocus),
                        )
                    }
                }
            }
        }
    }
}

private fun LiveChannel.menuKey(): String = "${groupName.length}:$groupName$name"

@Composable
private fun LiveChannelColumnLabel(text: String) {
    Text(
        text,
        Modifier.fillMaxWidth().padding(start = 4.dp, bottom = 6.dp),
        color = channelMenuMuted,
        style = MaterialTheme.typography.labelSmall,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

@Composable
private fun LiveChannelSourcePicker(
    catalog: LiveChannelCatalog,
    sourceId: String?,
    sourceFocus: FocusRequester,
    onSourceSelected: (String?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val entries: List<LiveChannelSource?> = remember(catalog.sources) { listOf(null) + catalog.sources }
    val selectedIndex = entries.indexOfFirst { it?.id == sourceId }.coerceAtLeast(0)
    val selectedFocus = remember { FocusRequester() }
    val list = rememberLazyListState(initialFirstVisibleItemIndex = selectedIndex)
    LaunchedEffect(selectedIndex, entries.size) {
        list.scrollToItem(selectedIndex)
        selectedFocus.requestPlayerControlFocus()
    }

    val shape = RoundedCornerShape(12.dp)
    Surface(
        modifier = modifier.width(200.dp).heightIn(max = 360.dp)
            .border(1.dp, channelMenuAccent.copy(alpha = 0.35f), shape),
        shape = shape,
        color = Color(0xFF1C2923),
        contentColor = Color.White,
        shadowElevation = 12.dp,
    ) {
        Column(Modifier.padding(8.dp)) {
            Text("节目源", Modifier.padding(horizontal = 8.dp, vertical = 5.dp), style = MaterialTheme.typography.titleSmall)
            LazyColumn(
                state = list,
                modifier = Modifier.liveChannelColumnKeys().focusGroup(),
                contentPadding = PaddingValues(top = 3.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                itemsIndexed(entries, key = { _, source -> source?.id ?: "all-channels" }) { index, source ->
                    LiveMenuRow(
                        name = source?.name ?: "全部频道",
                        selected = index == selectedIndex,
                        onClick = { onSourceSelected(source?.id) },
                        modifier = (if (index == selectedIndex) Modifier.focusRequester(selectedFocus) else Modifier)
                            .liveMenuBoundary(index, entries.lastIndex, sourceFocus),
                    )
                }
            }
        }
    }
}

private fun Modifier.liveChannelColumnKeys(onLeft: (() -> Unit)? = null, onRight: (() -> Unit)? = null): Modifier =
    onPreviewKeyEvent { event ->
        val move = when (event.nativeKeyEvent.keyCode) {
            AndroidKeyEvent.KEYCODE_DPAD_LEFT -> onLeft
            AndroidKeyEvent.KEYCODE_DPAD_RIGHT -> onRight
            else -> return@onPreviewKeyEvent false
        }
        if (event.type == KeyEventType.KeyDown && event.nativeKeyEvent.repeatCount == 0) move?.invoke()
        true
    }

private fun Modifier.liveMenuBoundary(index: Int, lastIndex: Int, sourceFocus: FocusRequester): Modifier =
    focusProperties {
        if (index == 0) up = sourceFocus
        if (index == lastIndex) down = FocusRequester.Cancel
    }

@Composable
private fun LiveMenuRow(
    name: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    number: Int? = null,
    trailing: String? = null,
    onFocused: () -> Unit = {},
) {
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(8.dp)
    Row(
        modifier.fillMaxWidth().clip(shape)
            .background(channelMenuAccent.copy(alpha = when {
                focused -> 0.22f
                selected -> 0.13f
                else -> 0f
            }))
            .border(
                width = if (focused) 2.dp else 1.dp,
                color = when {
                    focused -> channelMenuAccent
                    selected && trailing != null -> channelMenuAccent.copy(alpha = 0.32f)
                    else -> Color.Transparent
                },
                shape = shape,
            )
            .semantics { this.selected = selected }
            .onFocusChanged {
                if (it.isFocused && !focused) onFocused()
                focused = it.isFocused
            }
            .clickable(enabled = enabled, onClick = onClick)
            .heightIn(min = 42.dp).padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        number?.let {
            Text(
                it.toString(), Modifier.width(32.dp),
                color = if (selected) channelMenuAccent else channelMenuMuted,
                style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold,
            )
        }
        Text(
            name, Modifier.weight(1f),
            color = if (selected) Color(0xFFE4FFF1) else Color.White,
            style = MaterialTheme.typography.bodyMedium,
            maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
        trailing?.let { Text(it, color = channelMenuAccent, style = MaterialTheme.typography.bodyMedium) }
    }
}
