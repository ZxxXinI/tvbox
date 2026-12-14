package com.tvbox.app.ui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.view.KeyEvent as AndroidKeyEvent
import android.view.ViewGroup
import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.PlayerView
import com.tvbox.app.domain.LiveChannel
import com.tvbox.app.domain.LiveChannelLine
import com.tvbox.app.domain.LiveEpg
import com.tvbox.app.domain.runLiveRecovery
import com.tvbox.app.domain.DeviceMode
import com.tvbox.app.ui.components.LoadingState
import com.tvbox.app.ui.components.PageSurface
import kotlinx.coroutines.delay

@Composable
fun LiveScreen(
    state: TvBoxUiState,
    actions: TvBoxViewModel,
) {
    val session = rememberPlaybackSession()
    BindPlaybackSession(session, null)
    PageSurface { padding ->
        val sources = state.appSettings.tvSources
        when {
            state.liveLoading -> LoadingState(
                text = "正在加载直播源",
                modifier = Modifier.padding(padding),
            )
            state.liveError != null || state.liveChannels.isEmpty() -> LiveSourcesUnavailable(
                error = state.liveError,
                noSources = !sources.useDefaultSources && sources.customSources.isEmpty(),
                actions = actions,
                modifier = Modifier.padding(padding),
            )
            else -> LivePlayerScreen(state = state, actions = actions, session = session)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LiveSourcesUnavailable(
    error: String?,
    noSources: Boolean,
    actions: TvBoxViewModel,
    modifier: Modifier = Modifier,
) {
    val sourceFocus = remember { FocusRequester() }
    LaunchedEffect(noSources) { sourceFocus.requestPlayerControlFocus() }
    Column(modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("电视", style = MaterialTheme.typography.headlineMedium)
            SettingsActionButton("返回", { actions.goBack() })
        }
        Column(
            Modifier.fillMaxWidth().weight(1f),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
        ) {
            Text(
                if (noSources) "还没有电视源" else "没有可用直播频道",
                style = MaterialTheme.typography.titleLarge,
                textAlign = TextAlign.Center,
            )
            Text(
                if (noSources) "默认电视源已关闭。请导入本地频道列表，或添加订阅地址。"
                else error ?: "请检查电视源设置后重试。",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                SettingsActionButton(
                    if (noSources) "添加电视源" else "电视源设置",
                    actions::openTvSourceManager,
                    modifier = Modifier.focusRequester(sourceFocus),
                )
                if (noSources) {
                    SettingsActionButton("开启默认源", { actions.setDefaultTvSources(true) })
                } else {
                    SettingsActionButton("重试", actions::refreshLive)
                }
            }
        }
    }
}

@OptIn(UnstableApi::class)
@Composable
private fun LivePlayerScreen(
    state: TvBoxUiState,
    actions: TvBoxViewModel,
    session: PlaybackSession,
) {
    KeepScreenOnWhileVisible()
    val channels = state.liveChannels
    val currentChannel = channels[state.liveChannelIndex.coerceIn(0, channels.lastIndex)]
    val selectionId = state.liveSelectionId
    var retryId by remember { mutableIntStateOf(0) }
    var failed by remember(selectionId, retryId) { mutableStateOf(false) }
    val retryFocus = remember { FocusRequester() }
    val latestSourceId = rememberUpdatedState(state.liveSourceId)

    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val activity = remember(context) { context.findActivityForLive() }
    val isTelevision = state.appSettings.deviceMode == DeviceMode.Television
    val isPortrait = configuration.orientation == Configuration.ORIENTATION_PORTRAIT
    val initialRequestedOrientation = remember(activity) {
        activity?.requestedOrientation ?: ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
    }
    val decoders = remember { VideoDecoders(state.appSettings.videoDecoderMode) }
    val player = remember(context) { createLivePlayer(context, decoders) }
    val diagnostics = requireNotNull(rememberPlaybackDiagnostics(player, decoders, isLive = true))
    val playerFocusRequester = remember { FocusRequester() }
    BindPlaybackSession(session, player)
    var channelListVisible by remember { mutableStateOf(false) }
    var infoOpen by remember { mutableStateOf(false) }
    var epgOpen by remember { mutableStateOf(false) }
    var catchupOverride by remember(selectionId) { mutableStateOf<LiveChannelLine?>(null) }
    var restoreInfoFocus by remember { mutableStateOf(false) }
    val infoFocus = remember { FocusRequester() }
    var sourcePickerVisible by remember { mutableStateOf(false) }
    var selectedBrowseSourceId by remember { mutableStateOf<String?>(null) }
    val browseSourceId = selectedBrowseSourceId?.takeIf { id -> state.liveCatalog.sources.any { it.id == id } }
    val latestBrowseSourceId = rememberUpdatedState(browseSourceId)
    var mobileControlsVisible by remember(isTelevision) { mutableStateOf(!isTelevision) }
    var mobileControlsInteraction by remember { mutableIntStateOf(0) }
    var channelNumberInput by remember { mutableStateOf("") }
    var channelNumberNonce by remember { mutableIntStateOf(0) }
    var promptMessage by remember { mutableStateOf("") }
    var promptNonce by remember { mutableIntStateOf(0) }
    var promptVisible by remember { mutableStateOf(false) }
    var channelBadgeVisible by remember { mutableStateOf(true) }

    fun showPrompt(message: String) {
        promptMessage = message
        promptVisible = true
        promptNonce++
    }

    fun showChannelList() {
        if (channelListVisible) return
        selectedBrowseSourceId = latestSourceId.value
        channelListVisible = true
    }

    fun showMobileControls() {
        if (!isTelevision) {
            mobileControlsVisible = true
            mobileControlsInteraction++
        }
    }

    fun closeChannelList() {
        channelListVisible = false
        sourcePickerVisible = false
        showMobileControls()
    }

    fun handleNumberKey(number: Int): Boolean {
        channelNumberInput = (channelNumberInput + number.toString()).takeLast(MAX_CHANNEL_NUMBER_DIGITS)
        showPrompt("频道 $channelNumberInput")
        channelNumberNonce++
        return true
    }

    LaunchedEffect(infoOpen, restoreInfoFocus) {
        if (!infoOpen && restoreInfoFocus) {
            infoFocus.requestPlayerControlFocus()
            restoreInfoFocus = false
        }
    }

    fun openPlaybackInfo() {
        channelNumberInput = ""
        promptVisible = false
        infoOpen = true
    }

    BackHandler {
        actions.goBack()
    }

    BackHandler(enabled = channelListVisible) {
        if (sourcePickerVisible) sourcePickerVisible = false
        else closeChannelList()
    }

    DisposableEffect(activity, initialRequestedOrientation, isTelevision) {
        activity?.requestedOrientation = if (isTelevision) ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
            else ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        onDispose {
            activity?.requestedOrientation = initialRequestedOrientation
        }
    }

    DisposableEffect(player) {
        onDispose { player.release() }
    }

    LaunchedEffect(player, selectionId, currentChannel, session.canPlay, retryId, catchupOverride) {
        if (!session.canPlay) {
            player.stop()
            return@LaunchedEffect
        }
        failed = false
        val settings = state.appSettings
        fun isCurrent(): Boolean {
            val latest = actions.state.value
            return latest.screen == TvScreen.Live && latest.liveSelectionId == selectionId &&
                !latest.liveLoading && session.canPlay
        }
        val overrideLine = catchupOverride
        if (overrideLine != null) {
            player.playLiveAttempt(
                context, overrideLine, settings.playbackBufferSettings, false,
                diagnostics.newLiveAttempt(), {},
            )
        } else runLiveRecovery(
            initialIndex = state.liveLineIndex.coerceIn(currentChannel.lines.indices),
            lineCount = currentChannel.lines.size,
            autoSwitch = settings.playbackAgentAutoSwitchEnabled,
            isCurrent = ::isCurrent,
        ) { index, forceHls, onStable ->
            actions.updateRecoveredLiveLine(selectionId, index)
            player.playLiveAttempt(
                context, currentChannel.lines[index], settings.playbackBufferSettings, forceHls,
                diagnostics.newLiveAttempt(), onStable,
            )
        }
        if (isCurrent() && catchupOverride == null) failed = true
    }

    LaunchedEffect(selectionId, state.liveLineIndex, retryId) {
        channelBadgeVisible = true
        delay(CHANNEL_BADGE_HIDE_DELAY_MS)
        channelBadgeVisible = false
    }

    LaunchedEffect(channelListVisible, failed, session.interrupted) {
        if (!channelListVisible) {
            if (failed && !session.interrupted) retryFocus.requestPlayerControlFocus()
            else playerFocusRequester.requestPlayerControlFocus()
        }
    }

    LaunchedEffect(isTelevision, mobileControlsVisible, mobileControlsInteraction, channelListVisible, infoOpen) {
        if (isTelevision || !mobileControlsVisible || channelListVisible || infoOpen) return@LaunchedEffect
        delay(MOBILE_CONTROLS_HIDE_DELAY_MS)
        mobileControlsVisible = false
    }

    LaunchedEffect(channelNumberNonce) {
        if (channelNumberNonce == 0) return@LaunchedEffect
        delay(CHANNEL_NUMBER_COMMIT_DELAY_MS)
        val requestedChannel = channelNumberInput.toIntOrNull() ?: return@LaunchedEffect
        channelNumberInput = ""
        val switched = if (channelListVisible) actions.selectLiveChannelNumber(requestedChannel, latestBrowseSourceId.value)
            else actions.selectLiveChannelNumber(requestedChannel)
        if (!switched) {
            showPrompt("无频道内容")
        } else {
            promptVisible = false
            if (channelListVisible) closeChannelList()
        }
    }

    LaunchedEffect(promptNonce) {
        if (promptNonce == 0) return@LaunchedEffect
        delay(PROMPT_HIDE_DELAY_MS)
        promptVisible = false
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .focusRequester(playerFocusRequester)
            .pointerInput(channels.size, isTelevision) {
                detectTapGestures(
                    onTap = {
                        if (isTelevision) {
                            showChannelList()
                        } else {
                            mobileControlsVisible = !mobileControlsVisible
                            if (mobileControlsVisible) mobileControlsInteraction++
                        }
                    },
                    onDoubleTap = { offset ->
                        if (offset.x < size.width / 2f) {
                            actions.playPreviousLiveChannel()
                            showPrompt("上一个频道")
                        } else {
                            actions.playNextLiveChannel()
                            showPrompt("下一个频道")
                        }
                        showMobileControls()
                    },
                )
            }
            .onPreviewKeyEvent { event ->
                if (event.type != KeyEventType.KeyUp) return@onPreviewKeyEvent false
                val keyCode = event.nativeKeyEvent.keyCode
                if ((channelListVisible || (failed && !session.interrupted)) && when (keyCode) {
                        AndroidKeyEvent.KEYCODE_DPAD_LEFT, AndroidKeyEvent.KEYCODE_DPAD_RIGHT,
                        AndroidKeyEvent.KEYCODE_DPAD_UP, AndroidKeyEvent.KEYCODE_DPAD_DOWN,
                        AndroidKeyEvent.KEYCODE_DPAD_CENTER, AndroidKeyEvent.KEYCODE_ENTER,
                        -> true
                        else -> false
                    }
                ) return@onPreviewKeyEvent false
                when (keyCode) {
                    AndroidKeyEvent.KEYCODE_DPAD_LEFT -> {
                        actions.playPreviousLiveChannel()
                        true
                    }
                    AndroidKeyEvent.KEYCODE_DPAD_RIGHT -> {
                        actions.playNextLiveChannel()
                        true
                    }
                    AndroidKeyEvent.KEYCODE_DPAD_CENTER,
                    AndroidKeyEvent.KEYCODE_ENTER,
                    AndroidKeyEvent.KEYCODE_MEDIA_PLAY_PAUSE,
                    AndroidKeyEvent.KEYCODE_MEDIA_PLAY,
                    AndroidKeyEvent.KEYCODE_MEDIA_PAUSE,
                    -> {
                        if (session.interrupted) {
                            session.play(player)
                        } else showChannelList()
                        true
                    }
                    AndroidKeyEvent.KEYCODE_DPAD_UP -> {
                        actions.playPreviousLiveLine()
                        true
                    }
                    AndroidKeyEvent.KEYCODE_DPAD_DOWN -> {
                        actions.playNextLiveLine()
                        true
                    }
                    AndroidKeyEvent.KEYCODE_0,
                    AndroidKeyEvent.KEYCODE_NUMPAD_0,
                    -> handleNumberKey(0)
                    AndroidKeyEvent.KEYCODE_1,
                    AndroidKeyEvent.KEYCODE_NUMPAD_1,
                    -> handleNumberKey(1)
                    AndroidKeyEvent.KEYCODE_2,
                    AndroidKeyEvent.KEYCODE_NUMPAD_2,
                    -> handleNumberKey(2)
                    AndroidKeyEvent.KEYCODE_3,
                    AndroidKeyEvent.KEYCODE_NUMPAD_3,
                    -> handleNumberKey(3)
                    AndroidKeyEvent.KEYCODE_4,
                    AndroidKeyEvent.KEYCODE_NUMPAD_4,
                    -> handleNumberKey(4)
                    AndroidKeyEvent.KEYCODE_5,
                    AndroidKeyEvent.KEYCODE_NUMPAD_5,
                    -> handleNumberKey(5)
                    AndroidKeyEvent.KEYCODE_6,
                    AndroidKeyEvent.KEYCODE_NUMPAD_6,
                    -> handleNumberKey(6)
                    AndroidKeyEvent.KEYCODE_7,
                    AndroidKeyEvent.KEYCODE_NUMPAD_7,
                    -> handleNumberKey(7)
                    AndroidKeyEvent.KEYCODE_8,
                    AndroidKeyEvent.KEYCODE_NUMPAD_8,
                    -> handleNumberKey(8)
                    AndroidKeyEvent.KEYCODE_9,
                    AndroidKeyEvent.KEYCODE_NUMPAD_9,
                    -> handleNumberKey(9)
                    else -> false
                }
            }
            .focusable(),
    ) {
        AndroidView(
            factory = { viewContext ->
                PlayerView(viewContext).apply {
                    this.player = player
                    descendantFocusability = ViewGroup.FOCUS_BLOCK_DESCENDANTS
                    isFocusable = false
                    isFocusableInTouchMode = false
                    useController = false
                    setShowBuffering(PlayerView.SHOW_BUFFERING_ALWAYS)
                }
            },
            update = { it.player = player },
            modifier = Modifier.fillMaxSize(),
        )
        if (session.interrupted) {
            ControlButton("继续播放", {
                session.play(player)
            }, Modifier.align(Alignment.Center), primary = true)
        }
        if (failed && !session.interrupted && !channelListVisible) {
            Column(
                Modifier.align(Alignment.Center).padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text("当前频道播放失败", color = Color.White, style = MaterialTheme.typography.titleMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    ControlButton("重新播放", { retryId++ }, Modifier.focusRequester(retryFocus), primary = true)
                    ControlButton("选择频道", ::showChannelList)
                }
            }
        }
        if (channelBadgeVisible && !channelListVisible && (isTelevision || !mobileControlsVisible)) {
            LiveChannelBadge(
                channel = currentChannel,
                lineIndex = state.liveLineIndex,
                lineCount = currentChannel.lines.size,
                channelCount = channels.size,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(20.dp),
            )
        }
        if (channelListVisible) {
            val channelPanelModifier = when {
                !isTelevision && isPortrait -> Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .fillMaxHeight(MOBILE_PORTRAIT_CHANNEL_PANEL_HEIGHT_FRACTION)
                isTelevision -> Modifier
                    .align(Alignment.CenterStart)
                    .fillMaxHeight()
                    .width((maxWidth * TV_CHANNEL_PANEL_WIDTH_FRACTION).coerceIn(330.dp, 480.dp).coerceAtMost(maxWidth))
                else -> Modifier
                    .align(Alignment.CenterStart)
                    .fillMaxHeight()
                    .width((maxWidth * MOBILE_LANDSCAPE_CHANNEL_PANEL_WIDTH_FRACTION)
                        .coerceIn(300.dp, 380.dp).coerceAtMost(maxWidth))
            }
            LiveChannelMenu(
                state = state,
                sourceId = browseSourceId,
                sourcePickerVisible = sourcePickerVisible,
                isTelevision = isTelevision,
                isPortraitPhone = !isTelevision && isPortrait,
                onSourcePickerChange = { sourcePickerVisible = it },
                onSourceSelected = { sourceId ->
                    selectedBrowseSourceId = sourceId
                    sourcePickerVisible = false
                },
                onChannelSelected = { channel ->
                    if (actions.selectLiveChannelNumber(channel.number, browseSourceId)) {
                        closeChannelList()
                        showPrompt(channel.name)
                    }
                },
                onClose = if (isTelevision) null else ::closeChannelList,
                onPlaybackInfo = ::openPlaybackInfo,
                onOpenEpg = { epgOpen = true },
                infoFocus = infoFocus,
                modifier = channelPanelModifier,
            )
            if (epgOpen) {
                LiveEpgPanel(
                    channels = channels,
                    currentChannel = currentChannel,
                    epgUrlTemplate = state.appSettings.liveEpgUrl,
                    onChannelSelected = { channel ->
                        if (actions.selectLiveChannelNumber(channel.number, browseSourceId)) {
                            showPrompt(channel.name)
                        }
                    },
                    onCatchupSelected = { program ->
                        val template = currentChannel.catchup
                        val base = currentChannel.lines.getOrNull(state.liveLineIndex.coerceIn(currentChannel.lines.indices)) ?: currentChannel.lines.firstOrNull()
                        val url = template?.let { LiveEpg.buildCatchupUrl(it, base?.url ?: "", program) }
                        if (url != null) {
                            catchupOverride = LiveChannelLine(
                                name = "回看",
                                url = url,
                                headers = base?.headers ?: emptyMap(),
                            )
                            closeChannelList()
                            epgOpen = false
                            showPrompt("回看 ${program.start.format(java.time.format.DateTimeFormatter.ofPattern("HH:mm"))} ${program.title}")
                        } else {
                            showPrompt("该频道不支持回看")
                        }
                    },
                    onClose = { epgOpen = false },
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
        if (!isTelevision && mobileControlsVisible && !channelListVisible && !failed) {
            MobileLiveControls(
                isPortrait = isPortrait,
                channelName = currentChannel.name,
                lineLabel = "${currentChannel.groupName} · 线路 ${state.liveLineIndex + 1}/${currentChannel.lines.size}",
                orientationActionLabel = if (isPortrait) "横屏" else "自动",
                onPrevious = {
                    actions.playPreviousLiveChannel()
                    showPrompt("上一个频道")
                    showMobileControls()
                },
                onChannels = {
                    showChannelList()
                    mobileControlsVisible = false
                },
                onNext = {
                    actions.playNextLiveChannel()
                    showPrompt("下一个频道")
                    showMobileControls()
                },
                onNextLine = {
                    showPrompt(if (actions.playNextLiveLine()) "正在切换线路" else "当前频道只有一条线路")
                    showMobileControls()
                },
                onRefresh = actions::refreshLive,
                onPlaybackInfo = ::openPlaybackInfo,
                infoFocus = infoFocus,
                onOrientation = {
                    activity?.requestedOrientation = if (isPortrait) {
                        ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                    } else {
                        ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                    }
                    showMobileControls()
                },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .windowInsetsPadding(WindowInsets.safeDrawing),
            )
        }
        if (infoOpen) {
            PlaybackInfoDialog(diagnostics, decoders.mode) {
                infoOpen = false
                restoreInfoFocus = true
            }
        }
        if (promptVisible && promptMessage.isNotBlank()) {
            LivePrompt(
                message = promptMessage,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(bottom = if (!isTelevision && mobileControlsVisible) 132.dp else 80.dp),
            )
        }
    }
}

@Composable
private fun LiveChannelBadge(
    channel: LiveChannel,
    lineIndex: Int,
    lineCount: Int,
    channelCount: Int,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(Color.Black.copy(alpha = 0.5f))
            .padding(horizontal = 16.dp, vertical = 10.dp),
    ) {
        Text(
            text = channel.name,
            color = Color.White,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = "${channel.groupName} · ${channel.number}/$channelCount · 线路 ${lineIndex + 1}/$lineCount",
            color = Color.White.copy(alpha = 0.6f),
            style = MaterialTheme.typography.bodySmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun MobileLiveControls(
    isPortrait: Boolean,
    channelName: String,
    lineLabel: String,
    orientationActionLabel: String,
    onPrevious: () -> Unit,
    onChannels: () -> Unit,
    onNext: () -> Unit,
    onNextLine: () -> Unit,
    onRefresh: () -> Unit,
    onOrientation: () -> Unit,
    onPlaybackInfo: () -> Unit,
    infoFocus: FocusRequester,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth()
            .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.88f))))
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(Modifier.size(6.dp).background(Color(0xFF7AE2BA), CircleShape))
            Text(channelName, Modifier.weight(1f), color = Color.White,
                style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (!isPortrait) Text(lineLabel, Modifier.weight(1f), color = Color.White.copy(alpha = 0.6f),
                style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            ControlButton("播放信息", onPlaybackInfo, Modifier.focusRequester(infoFocus))
        }
        if (isPortrait) {
            Text(lineLabel, color = Color.White.copy(alpha = 0.6f), style = MaterialTheme.typography.labelSmall)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MobileLiveControlButton("上一台", onPrevious, expand = true)
                MobileLiveControlButton("频道", onChannels, expand = true, primary = true)
                MobileLiveControlButton("下一台", onNext, expand = true)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MobileLiveControlButton("换线", onNextLine, expand = true)
                MobileLiveControlButton("刷新", onRefresh, expand = true)
                MobileLiveControlButton(orientationActionLabel, onOrientation, expand = true)
            }
        } else {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically) {
                MobileLiveControlButton("上一台", onPrevious)
                MobileLiveControlButton("频道", onChannels, primary = true)
                MobileLiveControlButton("下一台", onNext)
                Spacer(Modifier.weight(1f))
                MobileLiveControlButton("换线", onNextLine)
                MobileLiveControlButton("刷新", onRefresh)
                MobileLiveControlButton(orientationActionLabel, onOrientation)
            }
        }
    }
}

@Composable
private fun RowScope.MobileLiveControlButton(
    label: String,
    onClick: () -> Unit,
    expand: Boolean = false,
    primary: Boolean = false,
) {
    ControlButton(label, onClick, if (expand) Modifier.weight(1f) else Modifier, primary = primary)
}

@Composable
private fun LivePrompt(
    message: String,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(Color(0xB8000000))
            .padding(horizontal = 18.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = message,
            color = Color.White,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
        )
    }
}

private fun Context.findActivityForLive(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivityForLive()
    else -> null
}

private const val MOBILE_CONTROLS_HIDE_DELAY_MS = 4_000L
private const val CHANNEL_BADGE_HIDE_DELAY_MS = 2_000L
private const val CHANNEL_NUMBER_COMMIT_DELAY_MS = 1_000L
private const val PROMPT_HIDE_DELAY_MS = 1_500L
private const val MAX_CHANNEL_NUMBER_DIGITS = 4
private const val MOBILE_PORTRAIT_CHANNEL_PANEL_HEIGHT_FRACTION = 0.62f
private const val TV_CHANNEL_PANEL_WIDTH_FRACTION = 0.367f
private const val MOBILE_LANDSCAPE_CHANNEL_PANEL_WIDTH_FRACTION = 0.44f
