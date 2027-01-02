package com.tvbox.app.ui

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.tvbox.app.BuildConfig
import com.tvbox.app.domain.AiProviders
import com.tvbox.app.domain.DeviceMode
import com.tvbox.app.domain.TvFontScale
import com.tvbox.app.domain.TvTheme
import com.tvbox.app.domain.VideoDecoderMode

private const val OPEN_SOURCE_PROJECT_URL = "https://github.com/ZxxXinI/tvbox"

private enum class SettingsEditor {
    Device, Theme, Font, Intro, Outro, PlaybackBuffer, Decoder, Statistics, ClearStatistics, Provider, VideoSources,
    MobileVideoApi, MobileAi,
}

@Composable
internal fun SettingsScreen(state: TvBoxUiState, actions: TvBoxViewModel) {
    val context = LocalContext.current
    val settings = state.appSettings
    val provider = AiProviders.find(settings.aiProviderId)
    val workspaceFocus = remember { SettingsWorkspaceFocus() }
    val advancedEntryFocus = remember { FocusRequester() }
    val fromAi = state.settingsReturnScreen == TvScreen.AiRecommend
    val mobile = state.useMobileLayout
    var mobilePage by remember(mobile, fromAi) {
        mutableStateOf<MobileSettingsPage?>(if (mobile && fromAi) MobileSettingsPage.Ai else null)
    }
    var category by remember { mutableStateOf(if (fromAi) SettingsCategory.Ai else SettingsCategory.Appearance) }
    var feedbackFormNonce by remember { mutableIntStateOf(0) }
    var advancedPlayback by remember { mutableStateOf(false) }
    fun showAdvancedPlayback(show: Boolean) {
        // The right panel is replaced. Move focus to the surviving Playback tab first,
        // so Compose doesn't auto-focus the first tab and change the category.
        if (!mobile) workspaceFocus.category(SettingsCategory.Playback).requestFocus()
        advancedPlayback = show
    }
    var editor by remember { mutableStateOf<SettingsEditor?>(null) }
    val dismiss = { editor = null }
    val openAiEditor = { if (mobile) editor = SettingsEditor.MobileAi else actions.openAiConfigDialog() }
    val homeSourceFocus = remember { FocusRequester() }
    val tvSourcesFocus = remember { FocusRequester() }
    val videoSourcesFocus = remember { FocusRequester() }
    var videoSourcesOpened by remember { mutableStateOf(false) }
    val managingVideoSources = editor == SettingsEditor.VideoSources || editor == SettingsEditor.MobileVideoApi
    LaunchedEffect(managingVideoSources) {
        if (managingVideoSources) {
            videoSourcesOpened = true
        } else if (videoSourcesOpened) {
            videoSourcesOpened = false
            videoSourcesFocus.requestPlayerControlFocus()
        }
    }
    LaunchedEffect(Unit) {
        if (mobile) return@LaunchedEffect
        if (fromAi) workspaceFocus.content.requestPlayerControlFocus()
        else workspaceFocus.category(category).requestPlayerControlFocus()
    }
    var advancedWasOpen by remember { mutableStateOf(false) }
    LaunchedEffect(category, advancedPlayback) {
        if (advancedPlayback) {
            advancedWasOpen = true
            workspaceFocus.content.requestPlayerControlFocus()
        } else if (advancedWasOpen) {
            advancedWasOpen = false
            if (category == SettingsCategory.Playback) advancedEntryFocus.requestPlayerControlFocus()
        }
    }
    var sourcePickerOpened by remember { mutableStateOf(false) }
    LaunchedEffect(state.homeSourcePicker != null) {
        if (state.homeSourcePicker != null) {
            sourcePickerOpened = true
        } else if (sourcePickerOpened) {
            sourcePickerOpened = false
            homeSourceFocus.requestPlayerControlFocus()
        }
    }
    var tvEditorOpened by remember { mutableStateOf(false) }
    LaunchedEffect(state.tvSourceEditor != null) {
        if (state.tvSourceEditor != null) {
            tvEditorOpened = true
        } else if (tvEditorOpened) {
            tvEditorOpened = false
            tvSourcesFocus.requestPlayerControlFocus()
        }
    }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, actions) {
        fun closePhoneForms() {
            actions.closeAiConfigDialog()
            actions.closeVideoApiConfigDialog()
            actions.closeTvSourceQr()
        }
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) closePhoneForms()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            closePhoneForms()
            actions.dismissTvSourceEditor()
        }
    }

    state.tvSourceEditor?.let { editorState ->
        TvSourceManager(editorState, settings.tvSources.customSources, actions)
        return
    }

    if (mobile && editor == SettingsEditor.MobileVideoApi) {
        val backToSources = { editor = SettingsEditor.VideoSources }
        BackHandler(onBack = backToSources)
        MobileVideoApiForm(actions, backToSources)
        return
    }
    if (mobile && editor == SettingsEditor.MobileAi) {
        BackHandler(onBack = dismiss)
        key(provider.id) { MobileAiConfigForm(provider, settings, actions, dismiss) }
        return
    }

    when (editor) {
        SettingsEditor.VideoSources -> {
            if (state.videoApiConfigDialogVisible) {
                VideoApiConfigDialog(state, actions)
            } else {
                VideoSourceManager(
                    sources = settings.customVideoApiLines,
                    homeSourceId = settings.homeApiLineId,
                    onAdd = { if (mobile) editor = SettingsEditor.MobileVideoApi else actions.openVideoApiConfigDialog() },
                    onSetHome = actions::setCustomVideoSourceAsHome,
                    onDelete = actions::removeCustomVideoSource,
                    onClose = dismiss,
                )
            }
        }
        SettingsEditor.Device -> {
            val detectedMode = remember(context) { context.detectDeviceMode() }
            SettingsChoices(
                "设备模式", DeviceMode.entries, settings.deviceMode, DeviceMode::displayName, dismiss,
                onSelect = actions::updateDeviceMode,
                description = "系统识别为${detectedMode.displayName}，界面和播放以你的选择为准。",
                optionDetail = DeviceMode::description,
            )
        }
        SettingsEditor.Theme -> SettingsChoices(
            "界面主题", TvTheme.entries, settings.theme, TvTheme::displayName, dismiss,
            onSelect = actions::updateTheme,
            optionDetail = { theme ->
                when (theme) {
                    TvTheme.Default -> "顶部快捷入口"
                    TvTheme.Cinema -> "左侧导航和影院布局"
                    TvTheme.Immersive -> "大屏轮播推荐和分区片单"
                }
            },
        )
        SettingsEditor.Font -> SettingsChoices(
            "字体大小", TvFontScale.entries, settings.fontScale, TvFontScale::displayName, dismiss,
            onSelect = actions::updateFontScale,
            description = "字体和内容卡片会一起调整。",
        )
        SettingsEditor.Intro, SettingsEditor.Outro -> {
            val isOutro = editor == SettingsEditor.Outro
            SkipDurationDialog(
                part = if (isOutro) PlaybackSkipPart.Outro else PlaybackSkipPart.Intro,
                seconds = if (isOutro) settings.defaultOutroSkipSeconds else settings.defaultIntroSkipSeconds,
                onDismiss = dismiss,
                onSave = if (isOutro) actions::updateDefaultOutroSkipSeconds else actions::updateDefaultIntroSkipSeconds,
            )
        }
        SettingsEditor.PlaybackBuffer -> PlaybackBufferSettingsDialog(
            current = settings.playbackBufferSettings,
            onDismiss = dismiss,
            onSave = actions::updatePlaybackBufferSettings,
        )
        SettingsEditor.Decoder -> SettingsChoices(
            "视频解码方式", VideoDecoderMode.entries, settings.videoDecoderMode, VideoDecoderMode::displayName, dismiss,
            onSelect = actions::updateVideoDecoderMode,
            optionDetail = VideoDecoderMode::description,
            description = "下次进入播放页时生效。",
        )
        SettingsEditor.Provider -> SettingsChoices(
            "服务商", AiProviders.all, provider, { it.name }, dismiss,
            onSelect = { actions.updateAiProvider(it.id) },
            optionDetail = { if (it.isCustom) "OpenAI 兼容接口" else it.defaultModel },
        )
        SettingsEditor.Statistics -> {
            val health = state.playbackHealth
            AlertDialog(
                onDismissRequest = dismiss,
                title = { Text("线路质量统计") },
                text = {
                    if (health.entryCount == 0) {
                        Text("暂无线路质量记录")
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("最近 30 天 · ${health.entryCount} 条线路记录")
                            Text("成功 ${health.successCount}   失败 ${health.failureCount}   卡顿 ${health.slowBufferCount}")
                        }
                    }
                },
                confirmButton = { SettingsActionButton("返回", dismiss) },
                dismissButton = {
                    if (health.entryCount > 0) {
                        SettingsActionButton("清空统计", { editor = SettingsEditor.ClearStatistics })
                    }
                },
            )
        }
        SettingsEditor.ClearStatistics -> {
            val backToStatistics = { editor = SettingsEditor.Statistics }
            AlertDialog(
                onDismissRequest = backToStatistics,
                title = { Text("清空线路统计") },
                text = { Text("清空后，播放管家会重新学习线路表现。") },
                confirmButton = {
                    SettingsActionButton("清空", {
                        actions.clearPlaybackStats()
                        backToStatistics()
                    })
                },
                dismissButton = { SettingsActionButton("取消", backToStatistics) },
            )
        }
        SettingsEditor.MobileVideoApi, SettingsEditor.MobileAi, null -> Unit
    }

    if (state.aiConfigDialogVisible) AiConfigDialog(state, actions)

    val backFromCategory = {
        when {
            advancedPlayback -> showAdvancedPlayback(false)
            mobilePage != null && !fromAi -> mobilePage = null
            else -> actions.goBack()
        }
        Unit
    }
    BackHandler(enabled = (advancedPlayback || mobilePage != null) && editor == null) { backFromCategory() }
    val activeMobilePage = mobilePage
    if (mobile && activeMobilePage == null) {
        MobileSettingsIndex(settings.deviceMode, onDevice = { editor = SettingsEditor.Device }) { page ->
            category = page.category
            mobilePage = page
            advancedPlayback = false
        }
        return
    }
    val contentEntry = Modifier.focusRequester(workspaceFocus.content)
    val settingsContent: @Composable ColumnScope.() -> Unit = {
        when (category) {
            SettingsCategory.Appearance -> {
                if (!mobile) {
                    SettingsRow("设备模式", settings.deviceMode.displayName, modifier = contentEntry) {
                        editor = SettingsEditor.Device
                    }
                    SettingsDivider()
                }
                SettingsRow("界面主题", settings.theme.displayName) { editor = SettingsEditor.Theme }
                SettingsDivider()
                SettingsRow("字体大小", settings.fontScale.displayName) { editor = SettingsEditor.Font }
                SettingsDivider()
                SettingsSwitchRow(
                    "快捷键提示", settings.showShortcutKeyHints, actions::updateShowShortcutKeyHints,
                    enabled = state.appSettingsLoaded,
                )
            }
            SettingsCategory.Playback -> {
                if (advancedPlayback) {
                    SettingsSwitchRow(
                        "去广告（实验）", settings.experimentalAdSkipEnabled, actions::updateExperimentalAdSkip,
                        modifier = contentEntry,
                    )
                    SettingsDivider()
                    SettingsRow("视频解码方式", settings.videoDecoderMode.displayName, enabled = state.appSettingsLoaded) {
                        editor = SettingsEditor.Decoder
                    }
                    SettingsDivider()
                    SettingsSwitchRow(
                        "MP2 音频软解", settings.mp2AudioEnabled, actions::updateMp2Audio,
                        enabled = state.appSettingsLoaded,
                    )
                    SettingsDivider()
                    SettingsRow("线路质量统计", "查看") { editor = SettingsEditor.Statistics }
                    Spacer(Modifier.height(12.dp))
                    SettingsRow("返回播放设置") { showAdvancedPlayback(false) }
                } else {
                    SettingsSectionLabel("画面显示")
                    SettingsSwitchRow(
                        "北京时间", settings.showPlaybackClock, actions::updateShowPlaybackClock,
                        enabled = state.appSettingsLoaded,
                        modifier = if (state.appSettingsLoaded) contentEntry else Modifier,
                    )
                    SettingsDivider()
                    SettingsSwitchRow(
                        "底部进度条", settings.showPlaybackProgressLine, actions::updateShowPlaybackProgressLine,
                        enabled = state.appSettingsLoaded,
                    )
                    Spacer(Modifier.height(12.dp))
                    SettingsSectionLabel("播放行为")
                    SettingsRow(
                        "默认跳过片头", skipDurationLabel(settings.defaultIntroSkipSeconds),
                        modifier = if (state.appSettingsLoaded) Modifier else contentEntry,
                    ) { editor = SettingsEditor.Intro }
                    SettingsDivider()
                    SettingsRow("默认跳过片尾", skipDurationLabel(settings.defaultOutroSkipSeconds)) {
                        editor = SettingsEditor.Outro
                    }
                    SettingsDivider()
                    SettingsSwitchRow("自动换线", settings.playbackAgentAutoSwitchEnabled, actions::updatePlaybackAgentAutoSwitch)
                    SettingsDivider()
                    val buffer = settings.playbackBufferSettings
                    SettingsRow("换线等待", "首次 ${buffer.startupSeconds} 秒 / 单次 ${buffer.continuousSeconds} 秒", valueMaxLines = 2) {
                        editor = SettingsEditor.PlaybackBuffer
                    }
                    Spacer(Modifier.height(12.dp))
                    SettingsDivider()
                    SettingsRow(
                        "高级播放设置", "解码、去广告、线路统计",
                        modifier = Modifier.focusRequester(advancedEntryFocus), valueMaxLines = 2,
                    ) { showAdvancedPlayback(true) }
                }
            }
            SettingsCategory.Video -> {
                SettingsSwitchRow(
                    "使用默认影视源", settings.useDefaultVideoSources, actions::setDefaultVideoSources,
                    enabled = state.appSettingsLoaded, modifier = contentEntry,
                )
                SettingsDivider()
                SettingsRow(
                    "首页数据源", state.preferredHomeApiLine?.name ?: "未选择",
                    enabled = state.appSettingsLoaded && state.apiLines.isNotEmpty(),
                    modifier = Modifier.focusRequester(homeSourceFocus),
                    onClick = actions::openHomeSourcePicker,
                )
                SettingsDivider()
                SettingsSwitchRow(
                    "豆瓣热播", state.canShowDoubanHot, actions::updateShowDoubanHot,
                    enabled = state.appSettingsLoaded && settings.useDefaultVideoSources,
                )
                SettingsDivider()
                SettingsRow(
                    "管理自定义影视源", "${settings.customVideoApiLines.size} 个来源",
                    enabled = state.appSettingsLoaded,
                    modifier = Modifier.focusRequester(videoSourcesFocus),
                ) { editor = SettingsEditor.VideoSources }
            }
            SettingsCategory.Television -> {
                SettingsSwitchRow(
                    "使用 TVBox 默认源", settings.tvSources.useDefaultSources, actions::setDefaultTvSources,
                    modifier = contentEntry,
                )
                SettingsDivider()
                SettingsRow(
                    "自定义电视源", "${settings.tvSources.customSources.size} 个来源",
                    enabled = state.appSettingsLoaded,
                    modifier = Modifier.focusRequester(tvSourcesFocus),
                    onClick = actions::openTvSourceManager,
                )
            }
            SettingsCategory.Ai -> {
                SettingsRow("服务商", provider.name, modifier = contentEntry) { editor = SettingsEditor.Provider }
                SettingsDivider()
                if (provider.isCustom) {
                    val config = settings.customAiConfig
                    if (mobile) SettingsRow("API 地址", config?.apiBaseUrl ?: "未配置", valueMaxLines = 2, onClick = openAiEditor)
                    else SettingsRowContent(
                        "API 地址", config?.apiBaseUrl ?: "未配置", enabled = true, input = Modifier, valueMaxLines = 2,
                    ) {}
                    SettingsDivider()
                    if (mobile) SettingsRow("模型", config?.modelId ?: "未选择", onClick = openAiEditor)
                    else SettingsRowContent("模型", config?.modelId ?: "未选择", enabled = true, input = Modifier) {}
                    SettingsDivider()
                    SettingsRow(
                        if (mobile) "API Key" else "手机扫码配置",
                        if (mobile) {
                            if (config?.apiKey.isNullOrBlank()) "未配置" else "已配置"
                        } else if (config?.apiKey.isNullOrBlank()) "API Key 未配置" else "API Key 已配置",
                        onClick = openAiEditor,
                    )
                } else {
                    val config = settings.aiModelConfigs[provider.id]
                    SettingsRow(
                        "模型", config?.modelId.orEmpty().ifBlank { provider.defaultModel },
                        onClick = openAiEditor,
                    )
                    SettingsDivider()
                    SettingsRow(
                        "API Key", if (config?.apiKey.isNullOrBlank()) "未配置" else "已配置",
                        onClick = openAiEditor,
                    )
                }
            }
            SettingsCategory.About -> {
                if (activeMobilePage != MobileSettingsPage.About) {
                    if (!mobile) SettingsSectionLabel("更新")
                    SettingsSwitchRow(
                        "启动时检查更新", settings.checkUpdatesOnStartup, actions::updateStartupUpdateCheck,
                        modifier = contentEntry,
                    )
                    SettingsDivider()
                    SettingsRow(
                        "立即检查更新", if (state.updateChecking) "检查中" else "v${BuildConfig.VERSION_NAME}",
                        enabled = !state.updateChecking,
                    ) { actions.checkForAppUpdate(showError = true) }
                    state.updateError?.let {
                        Text(
                            it,
                            Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }
                if (activeMobilePage != MobileSettingsPage.Update) {
                    if (!mobile) {
                        Spacer(Modifier.height(12.dp))
                        SettingsSectionLabel("关于")
                    }
                    Text(
                        "QQ群：734624519",
                        Modifier.padding(horizontal = 12.dp, vertical = 14.dp),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    SettingsDivider()
                    SettingsRow("开源项目", OPEN_SOURCE_PROJECT_URL, valueMaxLines = Int.MAX_VALUE) {
                        try {
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(OPEN_SOURCE_PROJECT_URL)))
                        } catch (_: ActivityNotFoundException) {
                            Toast.makeText(context, "当前设备无法打开网页，请在浏览器中访问上方地址", Toast.LENGTH_LONG).show()
                        }
                    }
                }
            }
            SettingsCategory.Feedback -> key(feedbackFormNonce) {
                val categoryFocus = workspaceFocus.category(SettingsCategory.Feedback)
                FeedbackSettings(settings.deviceMode, contentEntry, mobile, categoryFocus) {
                    if (mobile) backFromCategory()
                    else {
                        categoryFocus.requestFocus()
                        feedbackFormNonce++
                    }
                }
            }
        }
    }
    val title = when {
        advancedPlayback -> "高级播放设置"
        else -> activeMobilePage?.label ?: category.label
    }
    if (mobile) MobileSettingsDetail(
        title, backFromCategory,
        scrollContent = category != SettingsCategory.Feedback,
        content = settingsContent,
    )
    else SettingsWorkspace(
        category = category,
        title = title,
        advancedPlayback = advancedPlayback,
        focus = workspaceFocus,
        showKeyHints = state.appSettingsLoaded && settings.showShortcutKeyHints,
        onCategory = { next ->
            if (next != category) {
                category = next
                advancedPlayback = false
            }
        },
        onBack = backFromCategory,
        content = settingsContent,
    )
}

@Composable
private fun SettingsSectionLabel(title: String) {
    Text(
        title, Modifier.padding(start = 12.dp, top = 4.dp, bottom = 5.dp),
        style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary,
    )
}

@Composable
internal fun SettingsGroup(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(title, Modifier.padding(start = 2.dp), style = MaterialTheme.typography.titleSmall)
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(10.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)),
        ) {
            Column(Modifier.padding(1.dp), content = content)
        }
    }
}

@Composable
internal fun SettingsDivider() {
    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.18f))
}

@Composable
internal fun SettingsRow(
    title: String,
    value: String = "",
    enabled: Boolean = true,
    modifier: Modifier = Modifier,
    valueMaxLines: Int = 1,
    onClick: () -> Unit,
) {
    SettingsRowContent(
        title, value, enabled,
        input = Modifier.clickable(enabled = enabled, role = Role.Button, onClick = onClick),
        modifier = modifier,
        valueMaxLines = valueMaxLines,
    ) {
        Text("›", Modifier.clearAndSetSemantics { }, color = MaterialTheme.colorScheme.primary)
    }
}

@Composable
private fun SettingsSwitchRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    enabled: Boolean = true,
    modifier: Modifier = Modifier,
) {
    SettingsRowContent(
        title, "", enabled = enabled,
        input = Modifier.toggleable(value = checked, enabled = enabled, role = Role.Switch, onValueChange = onCheckedChange),
        modifier = modifier,
    ) {
        Switch(checked = checked, onCheckedChange = null, enabled = enabled)
    }
}

@Composable
internal fun SettingsRowContent(
    title: String,
    value: String,
    enabled: Boolean,
    input: Modifier,
    modifier: Modifier = Modifier,
    announceValue: Boolean = true,
    valueMaxLines: Int = 1,
    trailing: @Composable () -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    val colors = MaterialTheme.colorScheme
    val compact = LocalSettingsPanelCompact.current
    val titleStyle = if (compact == false) MaterialTheme.typography.bodyLarge else MaterialTheme.typography.bodyMedium
    val padding = if (compact == true) 8.dp else 12.dp
    val label: @Composable () -> Unit = {
        Text(
            title, color = colors.onSurface.copy(alpha = if (enabled) 1f else 0.45f),
            style = titleStyle, fontWeight = if (focused && compact != null) FontWeight.SemiBold else null,
            maxLines = if (compact == true) 3 else 2, overflow = TextOverflow.Ellipsis,
        )
    }
    val valueLabel: @Composable () -> Unit = {
        Text(
            value,
            if (announceValue) Modifier else Modifier.clearAndSetSemantics { },
            color = if (focused && compact != null) colors.primary else colors.onSurfaceVariant,
            style = MaterialTheme.typography.bodyMedium,
            maxLines = valueMaxLines,
            overflow = TextOverflow.Ellipsis,
        )
    }
    val shape = RoundedCornerShape(8.dp)
    Row(
        modifier.fillMaxWidth().clip(shape)
            .background(if (focused) colors.primary.copy(alpha = 0.13f) else Color.Transparent)
            .border(2.dp, if (focused) colors.primary else Color.Transparent, shape)
            .onFocusChanged { focused = it.isFocused }
            .then(input)
            .heightIn(min = 48.dp).padding(horizontal = padding, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (compact == true && value.isNotEmpty()) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                label()
                valueLabel()
            }
        } else {
            Box(Modifier.weight(1f)) { label() }
            if (value.isNotEmpty()) {
                Box(Modifier.weight(0.9f), contentAlignment = Alignment.CenterEnd) {
                    valueLabel()
                }
            }
        }
        trailing()
    }
}

@Composable
private fun <T> SettingsChoices(
    title: String,
    options: List<T>,
    selected: T?,
    optionTitle: (T) -> String,
    onDismiss: () -> Unit,
    onSelect: (T) -> Unit,
    description: String? = null,
    optionDetail: ((T) -> String)? = null,
) {
    val initialIndex = options.indexOfFirst { it == selected }.coerceAtLeast(0)
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = initialIndex)
    val initialFocus = remember { FocusRequester() }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                description?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
                LazyColumn(Modifier.heightIn(max = 280.dp), state = listState) {
                    itemsIndexed(options) { index, option ->
                        val checked = option == selected
                        val choice = Modifier
                            .then(if (index == initialIndex) Modifier.focusRequester(initialFocus) else Modifier)
                        SettingsChoiceRow(optionTitle(option), optionDetail?.invoke(option), checked, choice) {
                            onDismiss()
                            onSelect(option)
                        }
                    }
                }
            }
            if (options.isNotEmpty()) {
                LaunchedEffect(Unit) { initialFocus.requestPlayerControlFocus() }
            }
        },
        confirmButton = { SettingsActionButton("返回", onDismiss) },
    )
}

@Composable
private fun SettingsChoiceRow(
    title: String,
    description: String?,
    selected: Boolean,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(8.dp)
    var focused by remember { mutableStateOf(false) }
    Row(
        modifier.fillMaxWidth().clip(shape)
            .background(if (selected || focused) colors.primary.copy(alpha = 0.13f) else Color.Transparent)
            .border(2.dp, if (focused) colors.primary else Color.Transparent, shape)
            .onFocusChanged { focused = it.isFocused }
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = 48.dp).padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            description?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant) }
        }
        if (selected) Text("✓", color = colors.primary)
    }
}
