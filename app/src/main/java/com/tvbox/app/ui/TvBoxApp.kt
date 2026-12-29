package com.tvbox.app.ui

import android.view.KeyEvent as AndroidKeyEvent
import android.graphics.Bitmap
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Alignment
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.withFrameNanos
import kotlinx.coroutines.launch
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.saveable.SaveableStateHolder
import com.tvbox.app.domain.WatchHistoryItem
import com.tvbox.app.domain.continueWatching
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.window.DialogProperties
import com.tvbox.app.domain.Category
import com.tvbox.app.domain.HomeCatalogFilters
import com.tvbox.app.domain.homeCatalogKind
import com.tvbox.app.domain.AiProviders
import com.tvbox.app.domain.TvTheme
import com.tvbox.app.ui.components.AppHeader
import com.tvbox.app.ui.components.AppNavigationRail
import com.tvbox.app.ui.components.CategoryPill
import com.tvbox.app.ui.components.DoubanHotPosterCard
import com.tvbox.app.ui.components.DeleteHistoryDialog
import com.tvbox.app.ui.components.HistoryConfirmDialog
import com.tvbox.app.ui.components.HistoryDeleteFocus
import com.tvbox.app.ui.components.HistoryDeleteRequest
import com.tvbox.app.ui.components.historyKey
import com.tvbox.app.ui.components.ErrorState
import com.tvbox.app.ui.components.HistoryItemCard
import com.tvbox.app.ui.components.LoadingState
import com.tvbox.app.ui.components.LocalShowShortcutKeyHints
import com.tvbox.app.ui.components.MoviePosterCard
import com.tvbox.app.ui.components.PageSurface
import com.tvbox.app.ui.components.PosterImage
import com.tvbox.app.ui.components.rememberDoubanPosterRequest
import com.tvbox.app.ui.components.tvFocusScale
import com.tvbox.app.ui.theme.TvColors
import com.tvbox.app.ui.theme.TvDimens
import com.tvbox.app.ui.theme.TvLayout
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter

@Composable
fun TvBoxApp(
    state: TvBoxUiState,
    actions: TvBoxViewModel,
    onStartAiVoiceInput: () -> Unit = {},
    onStartUpdateDownload: () -> Unit = actions::startUpdateDownload,
    onInstallUpdate: (String) -> Unit = {},
    onOpenUpdateSettings: () -> Unit = {},
    onSaveUpdateApk: (String) -> Unit = {},
) {
    val screenStateHolder = rememberSaveableStateHolder()
    val mobileTab = state.mobileDestination
    val showMobileBar = mobileTab != null && WindowInsets.ime.getBottom(LocalDensity.current) == 0
    val isMobileBrowse = state.useMobileLayout && state.screen != TvScreen.Player && state.screen != TvScreen.Live &&
        !(state.screen == TvScreen.PlatformLive && state.platformLiveDestination == PlatformLiveDestination.Player)
    Box(modifier = Modifier.fillMaxSize()) {
        if (isMobileBrowse) {
            Surface(Modifier.fillMaxSize(), color = TvColors.Background, contentColor = TvColors.TextPrimary) {
                Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
                    Box(Modifier.weight(1f).fillMaxWidth()) {
                        TvBoxScreen(holder = screenStateHolder, state = state, actions = actions)
                    }
                    if (mobileTab != null && showMobileBar) MobileNavigationBar(mobileTab, actions)
                }
            }
        } else if (state.showCinemaNavigation && !state.useMobileLayout) {
            Row(modifier = Modifier.fillMaxSize()) {
                AppNavigationRail(
                    screen = state.screen,
                    onHome = actions::openHome,
                    onSearch = actions::openSearch,
                    onLive = actions::openLive,
                    onPlatformLive = actions::openPlatformLive,
                    onSettings = actions::openSettings,
                )
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .width(1.dp)
                        .background(TvColors.TextTertiary.copy(alpha = 0.55f)),
                )
                Box(modifier = Modifier.weight(1f)) {
                    TvBoxScreen(
                        holder = screenStateHolder,
                        state = state,
                        actions = actions,
                    )
                }
            }
        } else {
            TvBoxScreen(
                holder = screenStateHolder,
                state = state,
                actions = actions,
            )
        }
        val picker = state.homeSourcePicker
        if (state.screen == TvScreen.Home && picker == null && !state.updateDialogVisible &&
            !state.immersiveHomeNavigationVisible
        ) {
            HomeExitPrompt(Modifier.align(Alignment.BottomCenter).then(
                if (showMobileBar) Modifier.windowInsetsPadding(WindowInsets.safeDrawing).padding(bottom = 52.dp) else Modifier,
            ))
        }
        if (picker != null) {
            HomeSourcePicker(
                picker = picker,
                lines = state.apiLines,
                current = state.preferredHomeApiLine,
                onScan = actions::startHomeSourceProbe,
                onSelect = actions::selectHomeSource,
                onDismiss = actions::dismissHomeSourcePicker,
            )
        } else {
            AppUpdateDialog(
                state = state,
                actions = actions,
                onStartUpdateDownload = onStartUpdateDownload,
                onInstallUpdate = onInstallUpdate,
                onSaveUpdateApk = onSaveUpdateApk,
            )
        }
        UpdateDownloadCard(
            state = state,
            onRetry = onStartUpdateDownload,
            onInstall = onInstallUpdate,
            onOpenSettings = onOpenUpdateSettings,
            onSaveApk = onSaveUpdateApk,
            modifier = Modifier.align(Alignment.TopEnd)
                .windowInsetsPadding(WindowInsets.safeDrawing).padding(16.dp),
        )
    }
}

@Composable
private fun UpdateDownloadCard(
    state: TvBoxUiState,
    onRetry: () -> Unit,
    onInstall: (String) -> Unit,
    onOpenSettings: () -> Unit,
    onSaveApk: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val update = state.availableUpdate ?: return
    if (state.updateDialogVisible || (!state.updateDownloading && state.updateDownloadedApkPath == null && state.updateError == null)) return
    Surface(
        modifier = modifier.width(240.dp), shape = RoundedCornerShape(14.dp),
        color = Color(0xEE151C19), contentColor = Color.White,
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.12f)), shadowElevation = 6.dp,
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("更新 ${update.versionName}", modifier = Modifier.weight(1f), style = MaterialTheme.typography.labelLarge)
                if (state.updateDownloading) Text(state.updateDownloadProgress?.let { "$it%" } ?: "下载中",
                    style = MaterialTheme.typography.labelMedium, color = Color(0xFF7AE2BA))
            }
            if (state.updateDownloading) {
                val progress = state.updateDownloadProgress
                if (progress == null) LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                else LinearProgressIndicator(progress = { progress / 100f }, modifier = Modifier.fillMaxWidth(),
                    color = Color(0xFF7AE2BA), trackColor = Color.White.copy(alpha = 0.15f))
                Text("可继续使用，完成后打开安装界面", style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.65f))
            } else if (state.updateDownloadedApkPath != null) {
                Text(if (state.updateAwaitingInstallPermission) "下载完成，等待安装授权" else "下载完成",
                    style = MaterialTheme.typography.bodySmall)
                state.updateError?.let {
                    Text(it, style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.8f))
                }
                state.updateExportMessage?.let {
                    Text(it, style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.8f))
                }
                TextButton(onClick = { onInstall(state.updateDownloadedApkPath) }, enabled = !state.updateExporting) {
                    Text(when {
                        state.updateAwaitingInstallPermission -> "授权并安装"
                        state.updateError != null -> "重试安装"
                        else -> "安装更新"
                    }, color = Color.White)
                }
                TextButton(onClick = { onSaveApk(state.updateDownloadedApkPath) }, enabled = !state.updateExporting) {
                    Text(if (state.updateExporting) "正在保存…" else "保存安装包", color = Color.White)
                }
                if (state.updateAwaitingInstallPermission) {
                    TextButton(onClick = onOpenSettings) { Text("系统设置", color = Color.White) }
                }
            } else {
                Text(state.updateError.orEmpty(), style = MaterialTheme.typography.bodySmall, maxLines = 2)
                TextButton(onClick = onRetry) { Text("重新下载", color = Color.White) }
            }
        }
    }
}

@Composable
private fun TvBoxScreen(
    holder: SaveableStateHolder,
    state: TvBoxUiState,
    actions: TvBoxViewModel,
) {
    val mobile = state.useMobileLayout
    val showShortcutKeyHints = state.appSettingsLoaded && state.appSettings.showShortcutKeyHints &&
        (!mobile || state.screen == TvScreen.Player || state.screen == TvScreen.Live)
    val statePrefix = if (mobile) "phone:" else ""
    CompositionLocalProvider(LocalShowShortcutKeyHints provides showShortcutKeyHints) {
        val mode = state.screen.searchMode
        if (mode != null) {
            SearchWorkspace(mode, state, actions) { entry, tabs, autoFocus, editing ->
                holder.SaveableStateProvider(statePrefix + mode.destination.name) {
                    when (mode) {
                        SearchMode.Title -> TitleSearchContent(state, actions, entry, tabs, autoFocus, editing)
                        SearchMode.Ai -> AiRecommendContent(state, actions, entry, tabs, autoFocus, editing)
                    }
                }
            }
        } else holder.SaveableStateProvider(statePrefix + state.screen.name) {
            when (state.screen) {
                TvScreen.Home -> HomeScreen(state = state, actions = actions)
                TvScreen.ImmersiveCatalog -> ImmersiveCatalogScreen(state = state, actions = actions)
                TvScreen.History -> HistoryScreen(state = state, actions = actions)
                TvScreen.Detail -> DetailScreen(state = state, actions = actions)
                TvScreen.Player -> PlayerScreen(state = state, actions = actions)
                TvScreen.Live -> LiveScreen(state = state, actions = actions)
                TvScreen.PlatformLive -> PlatformLiveScreen(state = state, actions = actions)
                TvScreen.Settings -> SettingsScreen(state = state, actions = actions)
                TvScreen.Search, TvScreen.AiRecommend -> Unit // rendered by the shared search workspace
            }
        }
    }
}

@Composable
private fun AppUpdateDialog(
    state: TvBoxUiState,
    actions: TvBoxViewModel,
    onStartUpdateDownload: () -> Unit,
    onInstallUpdate: (String) -> Unit,
    onSaveUpdateApk: (String) -> Unit,
) {
    val update = state.availableUpdate ?: return
    if (!state.updateDialogVisible) return
    val downloadedApkPath = state.updateDownloadedApkPath
    val confirmEnabled = !state.updateDownloading && !state.updateExporting
    val confirmFocus = remember { FocusRequester() }
    var initialFocusRequested by remember { mutableStateOf(false) }
    val scroll = rememberScrollState()
    val config = LocalConfiguration.current
    val shortLandscape = config.screenHeightDp < 480 && config.screenWidthDp > config.screenHeightDp
    val scrollThumb = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f)
    AlertDialog(
        modifier = Modifier
            .then(if (shortLandscape) Modifier.widthIn(max = 580.dp).fillMaxWidth(0.92f) else Modifier)
            .onPreviewKeyEvent { event ->
                // Keep normal focus navigation when "Save APK" is available in the body.
                if (downloadedApkPath != null) return@onPreviewKeyEvent false
                val direction = when (event.key) {
                    Key.DirectionUp -> -1
                    Key.DirectionDown -> 1
                    else -> return@onPreviewKeyEvent false
                }
                if (scroll.viewportSize <= 0 || scroll.maxValue <= 0) return@onPreviewKeyEvent false
                if (event.type == KeyEventType.KeyDown) {
                    scroll.dispatchRawDelta(direction * scroll.viewportSize * 0.3f)
                }
                true
            },
        properties = DialogProperties(usePlatformDefaultWidth = !shortLandscape),
        onDismissRequest = actions::dismissUpdateDialog,
        title = {
            Text("发现新版本 ${update.versionName}")
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .drawWithContent {
                        drawContent()
                        val range = scroll.maxValue
                        if (range <= 0 || range == Int.MAX_VALUE || size.height <= 0f) return@drawWithContent
                        val thumbHeight = (size.height * size.height / (size.height + range))
                            .coerceIn(16.dp.toPx().coerceAtMost(size.height), size.height)
                        val width = 3.dp.toPx()
                        drawRoundRect(
                            color = scrollThumb,
                            topLeft = Offset(size.width - width, (size.height - thumbHeight) * scroll.value / range),
                            size = Size(width, thumbHeight),
                            cornerRadius = CornerRadius(width / 2),
                        )
                    }
                    .verticalScroll(scroll)
                    .padding(end = 10.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = "当前版本可更新到 ${update.versionName}，请选择是否现在更新。",
                    style = MaterialTheme.typography.bodyMedium,
                )
                if (update.changelog.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                        update.changelog.forEach { change ->
                            Text(
                                text = "• $change",
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                    }
                }
                if (state.updateDownloading) {
                    val progress = state.updateDownloadProgress
                    if (progress == null) {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    } else {
                        LinearProgressIndicator(
                            progress = { progress / 100f },
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Text("下载进度 $progress%")
                    }
                }
                if (downloadedApkPath != null) {
                    Text(
                        text = "安装包已下载完成，可直接安装或保存后手动安装。",
                        color = MaterialTheme.colorScheme.primary,
                    )
                    TextButton(onClick = { onSaveUpdateApk(downloadedApkPath) }, enabled = !state.updateExporting) {
                        Text(if (state.updateExporting) "正在保存…" else "保存安装包")
                    }
                    state.updateExportMessage?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                }
                if (state.updateError != null) {
                    Text(
                        text = state.updateError,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        },
        confirmButton = {
            SettingsActionButton(
                text = when {
                    state.updateDownloading -> "下载中"
                    downloadedApkPath != null && state.updateAwaitingInstallPermission -> "授权并安装"
                    downloadedApkPath != null && state.updateError != null -> "重试安装"
                    downloadedApkPath != null -> "安装更新"
                    state.updateError != null -> "重新下载"
                    else -> "立即更新"
                },
                enabled = confirmEnabled,
                onClick = {
                    if (downloadedApkPath != null) {
                        onInstallUpdate(downloadedApkPath)
                    } else {
                        onStartUpdateDownload()
                    }
                },
                modifier = Modifier.focusRequester(confirmFocus),
                focusedBorder = TvColors.FocusRing,
            )
            // Request focus inside the dialog, after its window and button are attached.
            LaunchedEffect(confirmEnabled) {
                if (confirmEnabled && !initialFocusRequested) {
                    confirmFocus.requestPlayerControlFocus()
                    initialFocusRequested = true
                }
            }
        },
        dismissButton = if (!update.force) {
            {
                SettingsActionButton(
                    text = "稍后再说",
                    enabled = !state.updateDownloading,
                    onClick = actions::dismissUpdateDialog,
                    focusedBorder = TvColors.FocusRing,
                )
            }
        } else {
            null
        },
    )
}

@Composable
private fun HomeScreen(
    state: TvBoxUiState,
    actions: TvBoxViewModel,
) {
    if (state.useMobileLayout) {
        MobileHome(state, actions)
        return
    }
    if (state.appSettings.theme == TvTheme.Immersive) {
        ImmersiveHomeScreen(state = state, actions = actions)
        return
    }
    PageSurface { padding ->
        val homePadding = if (state.appSettings.theme == TvTheme.Default) {
            PaddingValues(start = TvDimens.PageHorizontalPadding, top = 20.dp, end = TvDimens.PageHorizontalPadding)
        } else padding
        BoxWithConstraints(Modifier.fillMaxSize().padding(homePadding)) {
            HomeContent(state, actions, maxWidth)
        }
    }
}

@Composable
private fun HomeContent(state: TvBoxUiState, actions: TvBoxViewModel, contentWidth: Dp) {
    val apiLineName = state.selectedApiLine?.name ?: "资源"
    val cinemaTheme = state.appSettings.theme == TvTheme.Cinema
    val homeSubtitle = when {
        state.isShowingDoubanHot -> "豆瓣热播 / 共 ${state.total} 部"
        state.doubanHotFallbackActive -> "$apiLineName 最近更新 / 共 ${state.total} 部"
        else -> "$apiLineName 数据 / 共 ${state.total} 部影片"
    }
    val allCategoryFocusRequester = remember { FocusRequester() }
    val navigationFocusRequester = remember { FocusRequester() }
    val navigationScope = rememberCoroutineScope()
    var forceNavigationVisible by remember { mutableStateOf(false) }
    var movingToNavigation by remember { mutableStateOf(false) }
    var navigationUpHeld by remember { mutableStateOf(false) }
    var deleteHistoryItem by remember { mutableStateOf<HistoryDeleteRequest?>(null) }
    var historyDeleteFocus by remember { mutableStateOf<HistoryDeleteFocus?>(null) }
    val movieGridState = rememberLazyGridState()
    val homeFocus = rememberReturnFocus()
    val homeTopContentVisible by remember {
        derivedStateOf { movieGridState.isAtStart() }
    }
    val showHomeTopContent = forceNavigationVisible || homeTopContentVisible || state.homeLoading || state.homeError != null
    DeleteHistoryDialog(
        request = deleteHistoryItem,
        onDismiss = {
            deleteHistoryItem?.item?.let { item ->
                val index = state.historyItems.continueWatching().indexOfFirst { it.historyKey() == item.historyKey() }
                historyDeleteFocus = HistoryDeleteFocus(item, index.coerceAtLeast(0), waitForRemoval = false)
            }
            deleteHistoryItem = null
        },
        onDelete = {
            val index = state.historyItems.continueWatching().indexOfFirst { item -> item.historyKey() == it.historyKey() }
            historyDeleteFocus = HistoryDeleteFocus(it, index.coerceAtLeast(0))
            deleteHistoryItem = null
            actions.deleteHistoryItem(it)
        },
    )
    LaunchedEffect(Unit) {
        if (homeFocus.lastKey == null) runCatching { allCategoryFocusRequester.requestFocus() }
    }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .onPreviewKeyEvent { event ->
                if (event.nativeKeyEvent.keyCode == AndroidKeyEvent.KEYCODE_DPAD_UP && navigationUpHeld) {
                    if (event.type == KeyEventType.KeyUp) navigationUpHeld = false
                    return@onPreviewKeyEvent true
                }
                if (event.type != KeyEventType.KeyUp) return@onPreviewKeyEvent false
                when (event.nativeKeyEvent.keyCode) {
                    AndroidKeyEvent.KEYCODE_1,
                    AndroidKeyEvent.KEYCODE_NUMPAD_1,
                    -> {
                        actions.openHistory()
                        true
                    }
                    AndroidKeyEvent.KEYCODE_4,
                    AndroidKeyEvent.KEYCODE_NUMPAD_4,
                    -> {
                        actions.openLive()
                        true
                    }
                    AndroidKeyEvent.KEYCODE_5,
                    AndroidKeyEvent.KEYCODE_NUMPAD_5,
                    -> {
                        actions.openPlatformLive()
                        true
                    }
                    AndroidKeyEvent.KEYCODE_6,
                    AndroidKeyEvent.KEYCODE_NUMPAD_6,
                    -> {
                        actions.openSettings()
                        true
                    }
                    else -> false
                }
            },
    ) {
        AnimatedVisibility(visible = showHomeTopContent) {
            Column {
                val firstActionModifier = Modifier.focusRequester(navigationFocusRequester)
                if (cinemaTheme) {
                    AppHeader(
                        title = "首页",
                        subtitle = homeSubtitle,
                        onHistory = actions::openHistory,
                        onSearch = actions::openSearch,
                        firstActionModifier = firstActionModifier,
                    )
                } else {
                    DefaultHomeHeader(
                        sourceName = state.selectedApiLine?.name,
                        fontScale = state.appSettings.fontScale.typographyScale,
                        actions = actions,
                        firstActionModifier = firstActionModifier,
                    )
                }
                if (cinemaTheme && !state.isShowingDoubanHot) {
                    state.movies.firstOrNull()?.let { featuredMovie ->
                        FeaturedMovieHero(
                            movie = featuredMovie,
                            onOpen = { actions.openDetail(featuredMovie.id) },
                        )
                        Spacer(modifier = Modifier.height(TvDimens.SectionGap))
                    }
                }
                HomeCategoryRows(
                    state = state,
                    contentWidth = contentWidth,
                    onHot = actions::selectDoubanHot,
                    onParent = actions::selectParentCategory,
                    onChild = actions::selectChildCategory,
                    onFilters = actions::selectHomeCatalogFilters,
                    firstCategoryModifier = Modifier.focusRequester(allCategoryFocusRequester),
                )
                Spacer(modifier = Modifier.height(if (cinemaTheme) 20.dp else 14.dp))
            }
        }
        MovieGrid(
            state = state,
            gridState = movieGridState,
            onMovieClick = actions::openDetail,
            onDoubanHotClick = actions::openDoubanHotDetail,
            onLoadMore = actions::loadNextPage,
            onRetryHome = { actions.refreshHome(forceRefresh = true) },
            focus = homeFocus,
            onContinue = { actions.resumeHistory(it, TvScreen.Home) },
            onDeleteHistory = { history, heldOk -> deleteHistoryItem = HistoryDeleteRequest(history, heldOk) },
            historyDeleteFocus = historyDeleteFocus,
            onHistoryFocusRestored = { historyDeleteFocus = null },
            onEmptyHistoryFocus = { allCategoryFocusRequester.requestPlayerControlFocus() },
            onMoveToNavigation = {
                navigationUpHeld = true
                forceNavigationVisible = true
                if (!movingToNavigation) {
                    movingToNavigation = true
                    navigationScope.launch {
                        try {
                            movieGridState.scrollToItem(0, 0)
                            // The navigation can be outside composition until AnimatedVisibility expands it.
                            for (attempt in 0..20) {
                                withFrameNanos { }
                                if (runCatching { navigationFocusRequester.requestFocus() }.getOrDefault(false)) break
                            }
                        } finally {
                            movingToNavigation = false
                        }
                    }
                }
            },
            onContentFocused = { if (!movingToNavigation) forceNavigationVisible = false },
            contentWidth = contentWidth,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun FeaturedMovieHero(
    movie: com.tvbox.app.domain.Movie,
    onOpen: () -> Unit,
) {
    val heroShape = RoundedCornerShape(18.dp)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 165.dp, max = 190.dp)
            .clip(heroShape)
            .background(
                Brush.horizontalGradient(
                    colors = listOf(TvColors.Surface, TvColors.SurfaceOverlay, Color.Transparent),
                ),
            ),
    ) {
        PosterImage(
            movie = movie,
            modifier = Modifier
                .fillMaxSize()
                .alpha(0.38f),
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(
                            TvColors.Surface,
                            TvColors.SurfaceOverlay.copy(alpha = 0.82f),
                            Color.Transparent,
                        ),
                    ),
                ),
        )
        Column(
            modifier = Modifier
                .fillMaxWidth(0.68f)
                .padding(horizontal = 24.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = "今日热播",
                color = TvColors.AccentStrong,
                style = MaterialTheme.typography.labelLarge,
            )
            Text(
                text = movie.name,
                style = MaterialTheme.typography.headlineMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = listOf(movie.year, movie.typeName, movie.remarks)
                    .filter { it.isNotBlank() }
                    .distinct()
                    .joinToString("  ·  "),
                color = TvColors.TextSecondary,
                style = MaterialTheme.typography.bodySmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (movie.description.isNotBlank()) {
                Text(
                    text = movie.description,
                    color = TvColors.TextSecondary,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = onOpen) {
                    Text("播放")
                }
                TextButton(onClick = onOpen) {
                    Text("详情")
                }
            }
        }
    }
}

@Composable
private fun HistoryScreen(
    state: TvBoxUiState,
    actions: TvBoxViewModel,
) {
    PageSurface { padding ->
        val mobile = state.useMobileLayout
        var confirmClearHistory by remember { mutableStateOf(false) }
        var deleteHistoryItem by remember { mutableStateOf<HistoryDeleteRequest?>(null) }
        var focusAfterDelete by remember { mutableStateOf<HistoryDeleteFocus?>(null) }
        val historyGrid = rememberLazyGridState()
        val historyFocus = rememberReturnFocus()
        val backFocus = remember { FocusRequester() }
        RestoreGridFocus(historyFocus, historyGrid, state.historyItems.mapIndexed { index, item -> "${item.apiLineId}:${item.movieId}" to index })
        DeleteHistoryDialog(
            request = deleteHistoryItem,
            onDismiss = {
                deleteHistoryItem?.item?.let { item ->
                    val index = state.historyItems.indexOfFirst { it.historyKey() == item.historyKey() }
                    focusAfterDelete = HistoryDeleteFocus(item, index.coerceAtLeast(0), waitForRemoval = false)
                }
                deleteHistoryItem = null
            },
            onDelete = {
                val index = state.historyItems.indexOfFirst { item -> item.historyKey() == it.historyKey() }
                focusAfterDelete = HistoryDeleteFocus(it, index.coerceAtLeast(0))
                deleteHistoryItem = null
                actions.deleteHistoryItem(it)
            },
        )
        LaunchedEffect(state.historyItems, focusAfterDelete) {
            val pending = focusAfterDelete ?: return@LaunchedEffect
            if (pending.waitForRemoval && state.historyItems.any { it.historyKey() == pending.item.historyKey() }) return@LaunchedEffect
            if (state.historyItems.isEmpty()) {
                historyFocus.reset()
                backFocus.requestPlayerControlFocus()
            } else {
                val index = state.historyItems.indexOfFirst { it.historyKey() == pending.item.historyKey() }
                    .takeIf { it >= 0 } ?: pending.index.coerceAtMost(state.historyItems.lastIndex)
                val key = state.historyItems[index].historyKey()
                if (historyGrid.layoutInfo.visibleItemsInfo.none { it.index == index }) historyGrid.scrollToItem(index)
                historyFocus.requestAfterLayout(key)
            }
            focusAfterDelete = null
        }
        if (confirmClearHistory) {
            HistoryConfirmDialog(
                title = "清空历史",
                message = "确定要清空全部观看历史吗？清空后无法从历史页继续播放。",
                confirmText = "清空",
                onConfirm = {
                    confirmClearHistory = false
                    actions.clearHistory()
                },
                onDismiss = { confirmClearHistory = false },
            )
        }
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(if (mobile) PaddingValues(horizontal = 16.dp, vertical = 12.dp) else padding),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "历史",
                        style = MaterialTheme.typography.headlineLarge,
                    )
                    Text(
                        text = if (mobile) "长按卡片可删除单条记录"
                        else "观看记录：继续上次的线路、集数和播放进度；长按确认键或按菜单键可删除单条",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    SettingsActionButton(
                        text = "清空历史",
                        enabled = state.historyItems.isNotEmpty(),
                        onClick = { confirmClearHistory = true },
                    )
                    SettingsActionButton(
                        text = "返回",
                        onClick = actions::goBack,
                        modifier = Modifier.focusRequester(backFocus),
                    )
                }
            }
            Spacer(modifier = Modifier.height(22.dp))
            if (state.historyItems.isEmpty()) {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Text("暂无观看历史", style = MaterialTheme.typography.titleMedium)
                    Spacer(modifier = Modifier.height(14.dp))
                    Button(onClick = actions::goBack) {
                        Text("去看影片")
                    }
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = TvLayout.HistoryGridMinWidth),
                    state = historyGrid,
                    contentPadding = PaddingValues(bottom = 24.dp),
                    horizontalArrangement = Arrangement.spacedBy(18.dp),
                    verticalArrangement = Arrangement.spacedBy(22.dp),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    items(state.historyItems, key = { "${it.apiLineId}:${it.movieId}" }) { item ->
                        HistoryItemCard(item = item, onClick = {
                            historyFocus.mark("${item.apiLineId}:${item.movieId}", state.historyItems.indexOf(item))
                            actions.resumeHistory(item, TvScreen.History)
                        }, onDelete = { heldOk -> deleteHistoryItem = HistoryDeleteRequest(item, heldOk) },
                            modifier = historyFocus.modifier("${item.apiLineId}:${item.movieId}", state.historyItems.indexOf(item)),
                            touchActions = mobile)
                    }
                }
            }
        }
    }
}

@Composable
internal fun AiConfigDialog(state: TvBoxUiState, actions: TvBoxViewModel) {
    val isCustom = state.appSettings.aiProviderId == AiProviders.custom.id
    PhoneConfigDialog(
        title = if (isCustom) "手机扫码配置大模型" else "手机扫码配置 AI",
        instructions = if (isCustom) "在手机上填写 API 地址和 Key，然后获取或手动填写模型。"
            else "在手机上填写模型名称和 API Key，提交后同步到电视。",
        url = state.aiConfigServerUrl,
        savedMessage = state.aiConfigSavedMessage,
        error = state.aiConfigServerError,
        onRegenerate = actions::openAiConfigDialog,
        onClose = actions::closeAiConfigDialog,
    )
}

@Composable
internal fun VideoApiConfigDialog(state: TvBoxUiState, actions: TvBoxViewModel) {
    PhoneConfigDialog(
        title = "添加影视源",
        instructions = "在手机上填写接口名称和 MacCms 地址，提交后添加到电视的视频接口列表。",
        url = state.videoApiConfigServerUrl,
        savedMessage = state.videoApiConfigSavedMessage,
        error = state.videoApiConfigServerError,
        onRegenerate = actions::openVideoApiConfigDialog,
        onClose = actions::closeVideoApiConfigDialog,
    )
}

@Composable
internal fun PhoneConfigDialog(
    title: String,
    instructions: String,
    url: String?,
    savedMessage: String?,
    error: String?,
    onRegenerate: () -> Unit,
    onClose: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(title) },
        text = {
            when {
                savedMessage != null -> Text(savedMessage, color = MaterialTheme.colorScheme.primary)
                error != null -> Text(error, color = MaterialTheme.colorScheme.error)
                url == null -> Text("正在启动配置服务…")
                else -> Row(
                    horizontalArrangement = Arrangement.spacedBy(22.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val qrBitmap = remember(url) { createQrBitmap(url, 320) }
                    Image(
                        bitmap = qrBitmap.asImageBitmap(),
                        contentDescription = title,
                        modifier = Modifier.size(200.dp),
                    )
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(instructions, style = MaterialTheme.typography.bodyMedium)
                        Text("手机请连接设备所在网络的 WIFI。二维码 5 分钟有效。")
                        Text(
                            text = url,
                            color = MaterialTheme.colorScheme.primary,
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
            }
        },
        confirmButton = {
            if (error != null) SettingsActionButton(text = "重新生成", onClick = onRegenerate)
            else SettingsActionButton(text = if (savedMessage == null) "关闭" else "完成", onClick = onClose)
        },
        dismissButton = {
            if (error != null) TextButton(onClick = onClose) { Text("关闭") }
        },
    )
}

@Composable
internal fun SettingsActionButton(
    text: String,
    onClick: () -> Unit,
    enabled: Boolean = true,
    selected: Boolean = false,
    modifier: Modifier = Modifier,
    focusedBorder: Color? = null,
) {
    val shape = RoundedCornerShape(50)
    var focused by remember { mutableStateOf(false) }
    Surface(
        modifier = modifier
            .then(
                if (enabled) {
                    Modifier.tvFocusScale(
                        shape = shape,
                        focusedBorder = focusedBorder,
                        idleBorder = MaterialTheme.colorScheme.outline.copy(alpha = 0.42f),
                    )
                } else {
                    Modifier
                },
            )
            .clip(shape)
            .onFocusChanged { focused = enabled && (it.isFocused || it.hasFocus) }
            .clickable(enabled = enabled, onClick = onClick)
            .focusable(enabled = enabled),
        shape = shape,
        color = when {
            !enabled -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
            focused -> MaterialTheme.colorScheme.primary
            selected -> TvColors.AccentSoft
            else -> TvColors.Surface
        },
        contentColor = when {
            !enabled -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
            focused -> MaterialTheme.colorScheme.onPrimary
            selected -> TvColors.AccentStrong
            else -> MaterialTheme.colorScheme.onSurface
        },
        tonalElevation = if (focused) 8.dp else 0.dp,
        shadowElevation = if (focused) 10.dp else 0.dp,
    ) {
        Text(
            text = text,
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = if (focused) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
internal fun HomeCategoryRows(
    state: TvBoxUiState,
    contentWidth: Dp,
    onHot: () -> Unit,
    onParent: (Int?) -> Unit,
    onChild: (Int?) -> Unit,
    onFilters: (HomeCatalogFilters) -> Unit,
    firstCategoryModifier: Modifier = Modifier,
    mobile: Boolean = false,
) {
    val defaultHome = state.appSettings.theme == TvTheme.Default
    val showDoubanHot = state.canShowDoubanHot
    val showCount = !mobile && defaultHome && state.total > 0 && !state.homeLoading && state.homeError == null
    val inlineCount = showCount && contentWidth >= (640 * state.appSettings.fontScale.typographyScale).dp
    val parentCategories = state.categories.filter { it.parentId == 0 }
    val selectedParent = state.selectedParentCategoryId
        ?.let { parentId -> state.categories.firstOrNull { it.id == parentId } }
    val childCategories = selectedParent
        ?.let { parent -> state.categories.filter { it.parentId == parent.id } }
        .orEmpty()

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            LazyRow(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(vertical = if (defaultHome) 3.dp else 0.dp),
            ) {
                item {
                    val selected = if (showDoubanHot) state.homeFeedMode == HomeFeedMode.DoubanHot
                    else state.selectedParentCategoryId == null
                    val select = { if (showDoubanHot) onHot() else onParent(null) }
                    if (mobile) MobileUnderlineTab("推荐", selected, select, firstCategoryModifier)
                    else HomeCategory(if (showDoubanHot) "热播" else "全部", selected, defaultHome, select, firstCategoryModifier)
                }
                items(parentCategories, key = { it.id }) { category ->
                    val label = if (defaultHome || mobile) when (category.name) {
                        "电影片", "综艺片", "动漫片" -> category.name.removeSuffix("片")
                        "连续剧" -> if (mobile) "电视剧" else category.name
                        else -> category.name
                    } else category.name
                    val selected = state.selectedParentCategoryId == category.id
                    if (mobile) MobileUnderlineTab(label, selected, { onParent(category.id) })
                    else HomeCategory(label, selected, defaultHome, { onParent(category.id) })
                }
            }
            if (inlineCount) DefaultHomeFeedCount(state.total, state.page)
        }
        val catalogKind = selectedParent?.homeCatalogKind()
        if (state.homeFeedMode == HomeFeedMode.Catalog && catalogKind != null) {
            HomeCatalogFilterRows(state, catalogKind, childCategories, onChild, onFilters)
        } else if (selectedParent != null && childCategories.isNotEmpty()) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                item {
                    HomeCategory(
                        label = selectedParent.allChildrenLabel(),
                        selected = state.selectedCategoryId == null,
                        defaultHome = defaultHome,
                        onClick = { onChild(null) },
                    )
                }
                items(childCategories, key = { it.id }) { category ->
                    HomeCategory(
                        label = category.name,
                        selected = state.selectedCategoryId == category.id,
                        defaultHome = defaultHome,
                        onClick = { onChild(category.id) },
                    )
                }
            }
        }
        if (showCount && !inlineCount) {
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
                DefaultHomeFeedCount(state.total, state.page)
            }
        }
    }
}

@Composable
private fun HomeCategory(
    label: String,
    selected: Boolean,
    defaultHome: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (defaultHome) DefaultHomeCategory(label, selected, onClick, modifier)
    else CategoryPill(label, selected, onClick, modifier)
}

private fun LazyGridState.isAtStart(): Boolean =
    firstVisibleItemIndex == 0 && firstVisibleItemScrollOffset == 0

private fun Modifier.homeNavigationUp(
    enabled: () -> Boolean,
    onMoveToNavigation: () -> Unit,
): Modifier = onPreviewKeyEvent { event ->
    val keyEvent = event.nativeKeyEvent
    if (keyEvent.keyCode != AndroidKeyEvent.KEYCODE_DPAD_UP || !enabled()) {
        false
    } else {
        if (event.type == KeyEventType.KeyDown && keyEvent.repeatCount == 0) onMoveToNavigation()
        true
    }
}

@Composable
internal fun MovieGrid(
    state: TvBoxUiState,
    gridState: LazyGridState,
    onMovieClick: (Int) -> Unit,
    onDoubanHotClick: (com.tvbox.app.domain.DoubanHotItem) -> Unit,
    onLoadMore: () -> Unit,
    onRetryHome: () -> Unit,
    contentWidth: Dp,
    focus: ReturnFocus,
    onContinue: (com.tvbox.app.domain.WatchHistoryItem) -> Unit,
    onDeleteHistory: (WatchHistoryItem, Boolean) -> Unit,
    historyDeleteFocus: HistoryDeleteFocus?,
    onHistoryFocusRestored: () -> Unit,
    onEmptyHistoryFocus: suspend () -> Unit,
    onMoveToNavigation: () -> Unit,
    onContentFocused: () -> Unit,
    modifier: Modifier = Modifier,
    mobileHeader: (@Composable () -> Unit)? = null,
    onMobileMore: (() -> Unit)? = null,
) {
    var loadMoreFocused by remember { mutableStateOf(false) }
    val contextKey = "${state.selectedApiLineId}:${state.homeFeedMode}:${state.selectedParentCategoryId}:${state.selectedCategoryId}:${state.homeCatalogFilters}"
    var savedContext by rememberSaveable { mutableStateOf(contextKey) }
    LaunchedEffect(contextKey) {
        if (savedContext != contextKey) {
            if (focus.lastKey?.startsWith("continue:") != true) focus.reset()
            gridState.scrollToItem(0)
            savedContext = contextKey
        }
        loadMoreFocused = false
    }
    val recent = state.historyItems.continueWatching()
    val resumeRowState = rememberLazyListState()
    val feedUnavailable = state.homeLoading || state.homeError != null
    val mobile = mobileHeader != null
    val defaultHome = state.appSettings.theme == TvTheme.Default && !mobile
    val showFeedTitle = (defaultHome || mobile) && !feedUnavailable && state.homeItemCount > 0
    val historyIndex = if (mobile) 1 else 0
    val itemOffset = historyIndex + listOf(recent.isNotEmpty(), state.homeNotice != null, showFeedTitle).count { it }
    val gridGap = if (mobile) 10.dp else if (defaultHome) 16.dp else 18.dp
    val minPosterWidth = TvLayout.PosterGridMinWidth
    val posterSlots = if (mobile) mobilePosterColumns(contentWidth)
    else ((contentWidth + gridGap) / (minPosterWidth * 0.9f + gridGap)).toInt().coerceIn(1, 6)
    val columns = if (defaultHome || mobile) GridCells.Fixed(posterSlots) else GridCells.Adaptive(minPosterWidth)
    val resumeGap = if (mobile) 10.dp else if (defaultHome) 16.dp else 12.dp
    val resumeSlots = if (mobile) if (contentWidth < 520.dp) 2 else 3
    else ((contentWidth + resumeGap) / (144.dp + resumeGap)).toInt().coerceIn(1, 4)
    val resumeWidth = if (defaultHome || mobile) (contentWidth - resumeGap * (resumeSlots - 1)) / resumeSlots else 220.dp
    val focusItems = recent.map { "continue:${it.apiLineId}:${it.movieId}" to historyIndex } +
        if (state.isShowingDoubanHot) state.doubanHotMovies.mapIndexed { index, item -> "douban:${item.doubanId}" to index + itemOffset }
        else state.movies.mapIndexed { index, movie -> "${movie.apiLineId}:${movie.id}" to index + itemOffset }
    RestoreGridFocus(focus, gridState, focusItems)
    LaunchedEffect(historyDeleteFocus, state.historyItems, focusItems) {
        val pending = historyDeleteFocus ?: return@LaunchedEffect
        if (pending.waitForRemoval && state.historyItems.any { it.historyKey() == pending.item.historyKey() }) return@LaunchedEffect
        if (recent.isNotEmpty()) {
            val index = recent.indexOfFirst { it.historyKey() == pending.item.historyKey() }
                .takeIf { it >= 0 } ?: pending.index.coerceAtMost(recent.lastIndex)
            if (gridState.layoutInfo.visibleItemsInfo.none { it.index == historyIndex }) gridState.scrollToItem(historyIndex)
            withFrameNanos { }
            if (resumeRowState.layoutInfo.visibleItemsInfo.none { it.index == index }) resumeRowState.scrollToItem(index)
            focus.requestAfterLayout("continue:${recent[index].historyKey()}")
        } else {
            val target = focusItems.firstOrNull()
            if (target != null && !feedUnavailable) {
                if (gridState.layoutInfo.visibleItemsInfo.none { it.index == target.second }) gridState.scrollToItem(target.second)
                focus.requestAfterLayout(target.first)
            } else {
                focus.reset()
                gridState.scrollToItem(0)
                onEmptyHistoryFocus()
            }
        }
        onHistoryFocusRestored()
    }
    fun posterFocusModifier(key: String, index: Int): Modifier {
        val modifier = focus.modifier(key, index + itemOffset)
            .onFocusChanged { if (it.hasFocus) onContentFocused() }
        // A scrolled-away heading can also hide the navigation when the history strip is absent.
        return if (defaultHome && recent.isEmpty() && index < posterSlots) {
            modifier.homeNavigationUp(enabled = { !gridState.isAtStart() }, onMoveToNavigation)
        } else modifier
    }
    Column(modifier = modifier.fillMaxSize()) {
        if (!defaultHome && !mobile && !feedUnavailable) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = if (state.isShowingDoubanHot) "豆瓣热播" else "正在热播",
                    style = MaterialTheme.typography.titleMedium,
                )
                Spacer(modifier = Modifier.weight(1f))
                Text(
                    text = "${state.homeItemCount} / ${state.total} 部",
                    color = TvColors.TextSecondary,
                    style = MaterialTheme.typography.labelMedium,
                )
            }
        }
        LazyVerticalGrid(
            columns = columns,
            state = gridState,
            contentPadding = PaddingValues(bottom = 24.dp),
            horizontalArrangement = Arrangement.spacedBy(gridGap),
            verticalArrangement = Arrangement.spacedBy(if (mobile) 12.dp else if (defaultHome) 14.dp else 22.dp),
            modifier = Modifier.weight(1f),
        ) {
            if (mobileHeader != null) item(key = "mobile-home-header", span = { GridItemSpan(maxLineSpan) }) { mobileHeader() }
            if (recent.isNotEmpty()) {
                item(key = "continue-watching", span = { GridItemSpan(maxLineSpan) }) {
                    Column(Modifier.padding(bottom = if (defaultHome) 0.dp else 16.dp)) {
                        if (defaultHome) DefaultHomeSectionTitle("继续观看")
                        else Text("继续观看", style = MaterialTheme.typography.titleLarge)
                        Spacer(Modifier.height(if (defaultHome) 10.dp else 8.dp))
                        LazyRow(
                            state = resumeRowState,
                            horizontalArrangement = Arrangement.spacedBy(resumeGap),
                            modifier = (if (mobile) Modifier else Modifier.homeNavigationUp(enabled = { true }, onMoveToNavigation)).focusGroup(),
                        ) {
                            items(recent, key = { "${it.apiLineId}:${it.movieId}" }) { history ->
                                val key = "continue:${history.apiLineId}:${history.movieId}"
                                val open = {
                                    focus.mark(key, historyIndex)
                                    onContinue(history)
                                }
                                val cardModifier = Modifier.width(resumeWidth).then(focus.modifier(key, historyIndex))
                                    .onFocusChanged { if (it.hasFocus) onContentFocused() }
                                if (mobile) {
                                    MobileResumeTile(history, open, { heldOk -> onDeleteHistory(history, heldOk) }, cardModifier)
                                } else if (defaultHome) {
                                    DefaultHomeResumeCard(
                                        item = history,
                                        onClick = open,
                                        onDelete = { heldOk -> onDeleteHistory(history, heldOk) },
                                        modifier = cardModifier,
                                    )
                                } else {
                                    HistoryItemCard(
                                        item = history,
                                        onClick = open,
                                        onDelete = { heldOk -> onDeleteHistory(history, heldOk) },
                                        modifier = cardModifier,
                                    )
                                }
                            }
                        }
                    }
                }
            }
            if (feedUnavailable) {
                item(key = "home-feed-status", span = { GridItemSpan(maxLineSpan) }) {
                    val statusModifier = Modifier.fillMaxWidth().heightIn(min = 180.dp)
                    if (state.homeLoading) {
                        LoadingState("正在加载影片", statusModifier)
                    } else {
                        ErrorState(checkNotNull(state.homeError), onRetryHome, statusModifier)
                    }
                }
                return@LazyVerticalGrid
            }
            state.homeNotice?.let { notice ->
                item(key = "home-feed-notice", span = { GridItemSpan(maxLineSpan) }) {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 2.dp),
                        color = TvColors.SurfaceRaised,
                        shape = RoundedCornerShape(6.dp),
                    ) {
                        Text(
                            text = notice,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            color = TvColors.TextSecondary,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }
            }
            if (showFeedTitle) {
                item(key = "home-feed-title", span = { GridItemSpan(maxLineSpan) }) {
                    val title = if (state.isShowingDoubanHot) "热门剧集" else if (state.selectedParentCategoryId == null) "影视推荐"
                    else state.categories.firstOrNull { it.id == state.selectedParentCategoryId }?.name ?: "影视列表"
                    if (mobile) Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(title, Modifier.weight(1f), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        if (onMobileMore != null) TextButton(onClick = onMobileMore) { Text("更多 ›") }
                    } else DefaultHomeSectionTitle(if (state.isShowingDoubanHot) "豆瓣热播剧集" else "影视列表")
                }
            }
            if (state.isShowingDoubanHot) {
                itemsIndexed(state.doubanHotMovies, key = { _, item -> item.doubanId.ifBlank { item.title } }) { index, item ->
                    val key = "douban:${item.doubanId}"
                    val open = {
                        focus.mark(key, index + itemOffset)
                        onDoubanHotClick(item)
                    }
                    val cardModifier = posterFocusModifier(key, index)
                    val resolving = state.resolvingDoubanHotId == item.doubanId
                    if (mobile) MobilePosterTile(item.title, if (item.posterUrl.isNotBlank()) rememberDoubanPosterRequest(item.posterUrl) else null,
                        item.subtitle.split(" / ").take(2).joinToString(" · "), open, cardModifier, resolving)
                    else if (defaultHome) DefaultHomeDoubanCard(item, resolving, open, cardModifier)
                    else DoubanHotPosterCard(item, resolving, open, cardModifier, posterAspectRatio = 0.78f)
                }
            } else {
                itemsIndexed(state.movies, key = { _, movie -> "${movie.apiLineId}-${movie.id}" }) { index, movie ->
                    val key = "${movie.apiLineId}:${movie.id}"
                    val open = {
                        focus.mark(key, index + itemOffset)
                        onMovieClick(movie.id)
                    }
                    val cardModifier = posterFocusModifier(key, index)
                    if (mobile) MobileMovieTile(movie, open, cardModifier)
                    else if (defaultHome) DefaultHomeMovieCard(movie, open, cardModifier)
                    else MoviePosterCard(movie, open, cardModifier, posterAspectRatio = 0.78f)
                }
            }
            if (state.canLoadMore || state.loadingMore) {
                item(key = "home-load-more", span = { GridItemSpan(maxLineSpan) }) {
                    Row(
                        modifier = Modifier.padding(vertical = 10.dp),
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        Button(
                            onClick = {
                                if (!state.loadingMore) {
                                    onLoadMore()
                                }
                            },
                            modifier = Modifier.onFocusChanged { focusState ->
                                if (focusState.isFocused) {
                                    if (!loadMoreFocused && state.canLoadMore && !state.homeLoadMoreFailed) {
                                        onLoadMore()
                                    }
                                    loadMoreFocused = true
                                } else {
                                    loadMoreFocused = false
                                }
                            },
                        ) {
                            Text(when {
                                state.loadingMore -> "加载中..."
                                state.homeLoadMoreFailed -> "加载失败，重试本页"
                                else -> "加载更多"
                            })
                        }
                    }
                }
            } else if (state.homeItemCount > 0) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Text(
                        text = "已经到底了",
                        modifier = Modifier.padding(vertical = 16.dp),
                        color = TvColors.TextSecondary,
                    )
                }
            }
        }
    }
}

private fun Category.allChildrenLabel(): String {
    val baseName = name.removeSuffix("片")
    return "全部$baseName"
}

internal fun createQrBitmap(content: String, size: Int): Bitmap {
    val matrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, size, size)
    val pixels = IntArray(size * size)
    for (y in 0 until size) {
        for (x in 0 until size) {
            pixels[y * size + x] = if (matrix[x, y]) {
                android.graphics.Color.BLACK
            } else {
                android.graphics.Color.WHITE
            }
        }
    }
    return Bitmap.createBitmap(pixels, size, size, Bitmap.Config.ARGB_8888)
}
