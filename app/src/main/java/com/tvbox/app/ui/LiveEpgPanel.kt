package com.tvbox.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import android.view.KeyEvent as AndroidKeyEvent
import com.tvbox.app.domain.LiveChannel
import com.tvbox.app.domain.LiveEpg
import com.tvbox.app.domain.LiveEpgProgram
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/**
 * 扁平化节目单面板：节目组 | 频道 | 日期 + 节目单（含回看）同层展示。
 * 手动索引导航，遥控器上下移动选项、左右换列/换日期、OK 选中，无多层焦点跳转。
 */
@Composable
internal fun LiveEpgPanel(
    channels: List<LiveChannel>,
    currentChannel: LiveChannel,
    epgUrlTemplate: String?,
    onChannelSelected: (LiveChannel) -> Unit,
    onCatchupSelected: (LiveEpgProgram) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val groups = remember(channels) { channels.map(LiveChannel::groupName).distinct() }
    var groupIndex by remember(channels) {
        mutableStateOf(groups.indexOf(currentChannel.groupName).coerceAtLeast(0))
    }
    val group = groups.getOrNull(groupIndex)
    val visible = remember(channels, group) {
        group?.let { name -> channels.filter { it.groupName == name } } ?: channels
    }
    var channelIndex by remember(visible, currentChannel) {
        mutableStateOf(visible.indexOfFirst { it.number == currentChannel.number }.coerceAtLeast(0))
    }
    var channel by remember(visible, channelIndex) { mutableStateOf(visible.getOrNull(channelIndex) ?: currentChannel) }

    // m3u 未声明 url-tvg 时回退到默认 EPG 服务（实测可用，diyp JSON 协议）。
    val template = (epgUrlTemplate?.takeIf { it.contains("{name}") } ?: channel.epgTemplate)
        ?.takeIf { it.contains("{name}") }
        ?: LiveEpg.DEFAULT_TEMPLATE.takeIf { channel.catchup != null }

    var col by remember { mutableStateOf(0) } // 0=节目组 1=频道 2=节目单
    var subRow by remember { mutableStateOf(1) } // 节目单列内：0=日期行 1=节目
    var dateIndex by remember { mutableStateOf(DATES.lastIndex) }
    var programIndex by remember { mutableStateOf(0) }
    var selectedDate by remember(channel.name) { mutableStateOf(LocalDate.now()) }
    val dates = DATES

    val epgCache = remember(channel.name) { mutableMapOf<LocalDate, List<LiveEpgProgram>>() }
    var programs by remember(channel.name) { mutableStateOf<List<LiveEpgProgram>?>(null) }

    suspend fun loadPrograms(date: LocalDate): List<LiveEpgProgram> =
        if (template == null) emptyList()
        else epgCache.getOrPut(date) {
            runCatching { LiveEpg.fetch(template, channel.name, date) }.getOrDefault(emptyList())
        }

    LaunchedEffect(channel.name, template, selectedDate) {
        programs = null
        programs = loadPrograms(selectedDate)
        subRow = 1
    }
    // 切日期/频道后把节目光标定位到正在直播的节目。
    LaunchedEffect(programs) {
        val list = programs.orEmpty()
        dateIndex = dates.indexOf(selectedDate).coerceAtLeast(0)
        programIndex = if (list.isEmpty()) 0
        else list.indexOfFirst { it.isLiveNow }.let { if (it >= 0) it else list.indexOfFirst { p -> p.isPast }.coerceAtLeast(0) }
    }

    val panelFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) { panelFocus.requestFocus() }

    val groupListState = rememberLazyListState()
    val channelListState = rememberLazyListState()
    val dateListState = rememberLazyListState()
    val programListState = rememberLazyListState()

    LaunchedEffect(groupIndex) { groupListState.animateScrollToItem(groupIndex) }
    LaunchedEffect(visible, channelIndex) { if (visible.isNotEmpty()) channelListState.animateScrollToItem(channelIndex) }
    LaunchedEffect(dateIndex) { dateListState.animateScrollToItem(dateIndex) }
    LaunchedEffect(programIndex, programs) { programListState.animateScrollToItem(programIndex) }

    fun moveGroup(delta: Int) {
        if (groups.isEmpty()) return
        groupIndex = (groupIndex + delta).mod(groups.size)
        channelIndex = 0
    }
    fun moveChannel(delta: Int) {
        if (visible.isEmpty()) return
        channelIndex = (channelIndex + delta).coerceIn(0, visible.lastIndex)
    }
    fun moveDate(delta: Int) {
        dateIndex = (dateIndex + delta).coerceIn(0, dates.lastIndex)
        selectedDate = dates[dateIndex]
    }
    fun moveProgram(delta: Int) {
        val size = programs?.size ?: 0
        if (size == 0) return
        programIndex = (programIndex + delta).coerceIn(0, size - 1)
    }
    fun activate() {
        when (col) {
            0 -> {}
            1 -> visible.getOrNull(channelIndex)?.let(onChannelSelected)
            2 -> {
                if (subRow == 0) selectedDate = dates[dateIndex]
                else {
                    val program = programs?.getOrNull(programIndex) ?: return
                    if (program.isPast && channel.catchup != null) onCatchupSelected(program)
                }
            }
        }
    }

    Surface(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xF0101514))
            .focusRequester(panelFocus)
            .focusable()
            .onKeyEvent { event ->
                if (event.type != KeyEventType.KeyUp) return@onKeyEvent false
                when (event.nativeKeyEvent.keyCode) {
                    AndroidKeyEvent.KEYCODE_DPAD_LEFT -> {
                        when (col) {
                            0 -> {}
                            1 -> col = 0
                            2 -> if (subRow == 0) moveDate(-1) else col = 1
                        }
                        true
                    }
                    AndroidKeyEvent.KEYCODE_DPAD_RIGHT -> {
                        when (col) {
                            0 -> col = 1
                            1 -> col = 2
                            2 -> if (subRow == 0) moveDate(1)
                        }
                        true
                    }
                    AndroidKeyEvent.KEYCODE_DPAD_UP -> {
                        when (col) {
                            0 -> moveGroup(-1)
                            1 -> moveChannel(-1)
                            2 -> if (subRow == 1) {
                                if (programIndex > 0) moveProgram(-1) else subRow = 0
                            }
                        }
                        true
                    }
                    AndroidKeyEvent.KEYCODE_DPAD_DOWN -> {
                        when (col) {
                            0 -> moveGroup(1)
                            1 -> moveChannel(1)
                            2 -> if (subRow == 0) subRow = 1 else moveProgram(1)
                        }
                        true
                    }
                    AndroidKeyEvent.KEYCODE_DPAD_CENTER,
                    AndroidKeyEvent.KEYCODE_ENTER,
                    -> { activate(); true }
                    AndroidKeyEvent.KEYCODE_ESCAPE -> { onClose(); true }
                    else -> false
                }
            },
        shape = RoundedCornerShape(0.dp),
        color = Color(0xF0101514),
        contentColor = Color.White,
    ) {
        Row(Modifier.fillMaxSize()) {
            EpgColumn("节目组", selected = col == 0, modifier = Modifier.width(110.dp)) {
                LazyColumn(state = groupListState, modifier = Modifier.fillMaxSize()) {
                    itemsIndexed(groups) { index, name ->
                        val selected = index == groupIndex
                        Text(
                            name,
                            Modifier
                                .fillMaxWidth()
                                .background(if (selected) columnColor(col == 0) else Color.Transparent, RoundedCornerShape(6.dp))
                                .padding(horizontal = 8.dp, vertical = 8.dp),
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (selected) Color(0xFF101514) else Color(0xFFB8BFC4),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
            EpgColumn("频道", selected = col == 1, modifier = Modifier.width(150.dp)) {
                LazyColumn(state = channelListState, modifier = Modifier.fillMaxSize()) {
                    itemsIndexed(visible, key = { _, ch -> ch.number }) { index, ch ->
                        val selected = index == channelIndex
                        val playing = ch.number == currentChannel.number
                        Text(
                            ch.name,
                            Modifier
                                .fillMaxWidth()
                                .background(if (selected) columnColor(col == 1) else Color.Transparent, RoundedCornerShape(6.dp))
                                .padding(horizontal = 8.dp, vertical = 8.dp),
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                            color = when {
                                selected -> Color(0xFF101514)
                                playing -> Color(0xFF7CE49B)
                                else -> Color(0xFFB8BFC4)
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
            Column(
                Modifier.weight(2f).fillMaxHeight().padding(start = 6.dp, end = 10.dp, top = 52.dp, bottom = 10.dp),
            ) {
                if (template != null) {
                    LazyRow(
                        state = dateListState,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        itemsIndexed(dates) { index, date ->
                            val selected = index == dateIndex
                            val label = when (date) {
                                LocalDate.now() -> "今天"
                                LocalDate.now().minusDays(1) -> "昨天"
                                else -> date.format(DateTimeFormatter.ofPattern("M/d EEE"))
                            }
                            Text(
                                label,
                                Modifier
                                    .background(
                                        when {
                                            selected && subRow == 0 -> Color(0xFF9ECFE8)
                                            selected -> Color(0xFF3A6E8C)
                                            else -> Color(0xFF1C2422)
                                        },
                                        RoundedCornerShape(10.dp),
                                    )
                                    .padding(horizontal = 10.dp, vertical = 5.dp),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                color = if (selected && subRow == 0) Color(0xFF101514) else Color(0xFFB8BFC4),
                                maxLines = 1,
                            )
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                }
                when {
                    template == null -> EpgHint("未配置 EPG 地址")
                    programs == null -> EpgHint("正在加载节目单…")
                    programs!!.isEmpty() -> EpgHint("暂无节目单数据")
                    else -> LazyColumn(state = programListState, modifier = Modifier.fillMaxSize()) {
                        itemsIndexed(programs!!) { index, program ->
                            val selected = col == 2 && subRow == 1 && index == programIndex
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .background(
                                        when {
                                            selected -> Color(0xFF2E4A5C)
                                            program.isLiveNow -> Color(0xFF2A5C3F)
                                            else -> Color.Transparent
                                        },
                                        RoundedCornerShape(6.dp),
                                    )
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    program.start.format(DateTimeFormatter.ofPattern("HH:mm")),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = when {
                                        program.isLiveNow -> Color(0xFF7CE49B)
                                        program.isPast -> Color(0xFFB8BFC4)
                                        else -> Color(0xFF6A7278)
                                    },
                                )
                                Spacer(Modifier.width(10.dp))
                                Text(
                                    program.title,
                                    Modifier.weight(1f),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = when {
                                        program.isLiveNow -> Color.White
                                        program.isPast -> Color(0xFFD4D9DD)
                                        else -> Color(0xFF6A7278)
                                    },
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                if (program.isLiveNow) {
                                    Text("直播中", style = MaterialTheme.typography.labelSmall, color = Color(0xFF7CE49B))
                                } else if (program.isPast && channel.catchup != null) {
                                    Text("回看", style = MaterialTheme.typography.labelSmall, color = Color(0xFF9ECFE8))
                                }
                            }
                        }
                    }
                }
            }
        }
        // 顶部标题悬浮在列之上。
        Column(Modifier.fillMaxWidth().background(Color(0xF0101514)).padding(horizontal = 14.dp, vertical = 10.dp)) {
            Text("节目单 · ${channel.name}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Text("上下移动 · 左右换列/换日期 · OK 选中 · 返回键关闭", style = MaterialTheme.typography.labelSmall, color = Color(0xFF8A9298))
        }
    }
}

private val DATES: List<LocalDate> = (13 downTo 0).map { LocalDate.now().minusDays(it.toLong()) }

private fun columnColor(active: Boolean): Color =
    if (active) Color(0xFF9ECFE8) else Color(0xFF1C2422)

@Composable
private fun EpgColumn(
    title: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Column(
        modifier.fillMaxHeight().padding(start = 10.dp, top = 52.dp, bottom = 10.dp),
    ) {
        Text(
            title,
            Modifier.padding(bottom = 6.dp),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = if (selected) Color(0xFF9ECFE8) else Color(0xFF8A9298),
        )
        Box(Modifier.fillMaxSize()) { content() }
    }
}

@Composable
private fun EpgHint(text: String) {
    Box(Modifier.fillMaxWidth().padding(top = 24.dp), contentAlignment = Alignment.TopStart) {
        Text(text, color = Color(0xFF8A9298), style = MaterialTheme.typography.bodyMedium)
    }
}
