package com.tvbox.app.ui

import android.view.KeyEvent as AndroidKeyEvent
import android.view.ViewGroup
import androidx.activity.compose.BackHandler
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.activity.compose.LocalActivity
import androidx.annotation.OptIn
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.Player
import androidx.media3.common.PlaybackException
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import com.tvbox.app.BuildConfig
import com.tvbox.app.domain.PlatformLiveRoom
import com.tvbox.app.domain.ResolvedPlatformLiveStream
import com.tvbox.app.domain.TvTheme
import com.tvbox.app.domain.playbackFormat
import com.tvbox.app.domain.platformLivePlaybackPolicy
import com.tvbox.app.domain.supportsDirectFlv
import com.tvbox.app.ui.components.ErrorState
import com.tvbox.app.ui.components.LoadingState
import com.tvbox.app.ui.components.PageSurface
import com.tvbox.app.ui.components.tvFocusScale
import kotlinx.coroutines.delay

@Composable
fun PlatformLiveScreen(state: TvBoxUiState, actions: TvBoxViewModel) {
    BackHandler { actions.goBack() }
    if (state.bilibiliLoginDialogVisible) {
        LifecycleStartEffect(Unit) {
            onStopOrDispose { actions.closeBilibiliLoginDialog() }
        }
        BilibiliLoginDialog(state = state, actions = actions)
    }
    val phoneBrowserState = rememberSaveableStateHolder()
    if (state.platformLiveDestination == PlatformLiveDestination.Player) {
        PlatformLivePlayerScreen(state, actions)
    } else if (state.useMobileLayout) {
        phoneBrowserState.SaveableStateProvider("platform-phone-browser") {
            PlatformLiveBrowserScreen(state, actions)
        }
    } else {
        PlatformLiveBrowserScreen(state, actions)
    }
}

@Composable
internal fun PlatformLiveRoomsPanel(
    state: TvBoxUiState,
    actions: TvBoxViewModel,
    favoritesMode: Boolean,
    modifier: Modifier = Modifier,
    restoreRoomFocus: Boolean,
    phone: Boolean = false,
    header: @Composable () -> Unit,
) {
    val gridState = rememberLazyGridState()
    val selectedRoomFocusRequester = remember { FocusRequester() }
    val loadMoreTargetFocusRequester = remember { FocusRequester() }
    val loadMoreCardFocusRequester = remember { FocusRequester() }
    val query = state.platformLiveRoomQuery
    val scope = Triple(favoritesMode, state.platformLiveSelectedSite?.id, state.platformLiveSelectedCategory?.id)
    var pendingLoadMoreFocusIndex by remember(scope, query) {
        mutableStateOf<Int?>(null)
    }
    val searching = !favoritesMode && query.isNotBlank()
    val rooms = remember(state.platformLiveRooms, query) { state.visiblePlatformLiveRooms }
    val hasMore = !favoritesMode && state.platformLiveRoomPage < state.platformLiveRoomPageCount
    val loadMoreRoomFocusIndex = pendingLoadMoreFocusIndex?.let { index ->
        when {
            index < rooms.size -> index
            !hasMore && rooms.isNotEmpty() -> rooms.lastIndex
            else -> null
        }
    }
    val selectedRoomId = state.platformLiveRooms.getOrNull(state.platformLiveRoomIndex)?.id
    val selectedRoomIndex = rooms.indexOfFirst { it.id == selectedRoomId }.coerceAtLeast(0)
    val loading = !favoritesMode && state.platformLiveLoading
    val error = if (favoritesMode) null else state.platformLiveError
    val showRooms = favoritesMode || state.platformLiveDestination == PlatformLiveDestination.Rooms
    val roomGridReady = showRooms && rooms.isNotEmpty() && !loading && error == null
    val cinema = state.appSettings.theme == TvTheme.Cinema
    var restoredFocus by remember { mutableStateOf(false) }
    val location = scope to query
    var displayedLocation by remember { mutableStateOf(location) }
    LaunchedEffect(location) {
        if (displayedLocation != location) {
            restoredFocus = true
            displayedLocation = location
            gridState.scrollToItem(0)
        }
    }
    LaunchedEffect(loadMoreRoomFocusIndex, hasMore, state.platformLiveLoadingMore, pendingLoadMoreFocusIndex) {
        if (pendingLoadMoreFocusIndex == null || state.platformLiveLoadingMore) return@LaunchedEffect
        val target = loadMoreRoomFocusIndex
        if (target != null) {
            val gridIndex = target + 1
            if (gridState.layoutInfo.visibleItemsInfo.none { it.index == gridIndex }) {
                gridState.scrollToItem(gridIndex)
            }
            loadMoreTargetFocusRequester.requestPlayerControlFocus()
        } else if (hasMore) {
            loadMoreCardFocusRequester.requestPlayerControlFocus()
        }
        pendingLoadMoreFocusIndex = null
    }
    LaunchedEffect(roomGridReady) {
        if (!roomGridReady || restoredFocus || !restoreRoomFocus) return@LaunchedEffect
        restoredFocus = true
        val gridIndex = selectedRoomIndex + 1
        if (gridState.layoutInfo.visibleItemsInfo.none { it.index == gridIndex }) {
            gridState.scrollToItem(gridIndex)
        }
        selectedRoomFocusRequester.requestPlayerControlFocus()
    }

    BoxWithConstraints(modifier) {
        val columns = when {
            phone && maxWidth < 540.dp -> 2
            !cinema && maxWidth >= 780.dp -> 4
            maxWidth >= if (cinema) 620.dp else 540.dp -> 3
            else -> 2
        }
        val statusModifier = Modifier.fillMaxWidth().height((maxHeight * 0.45f).coerceAtLeast(120.dp))
        LazyVerticalGrid(
            columns = GridCells.Fixed(columns),
            state = gridState,
            contentPadding = PaddingValues(bottom = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(if (phone) 10.dp else 14.dp),
            verticalArrangement = Arrangement.spacedBy(if (phone) 12.dp else 14.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            item(key = "live-header", span = { GridItemSpan(maxLineSpan) }) {
                Column {
                    header()
                    state.platformLiveFavoriteError?.let {
                        Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(top = 8.dp))
                    }
                }
            }
            when {
                loading || error != null || !showRooms || (state.platformLiveRooms.isEmpty() && !hasMore) -> {
                    item(key = "live-status", span = { GridItemSpan(maxLineSpan) }) {
                        when {
                            loading -> {
                                val text = when {
                                    state.platformLiveSelectedSite == null -> "正在加载直播平台"
                                    showRooms -> "正在加载直播间"
                                    else -> "正在加载直播分类"
                                }
                                LoadingState(text, statusModifier)
                            }
                            error != null -> ErrorState(error, actions::refreshPlatformLive, statusModifier)
                            else -> Box(statusModifier, contentAlignment = Alignment.Center) {
                                val text = when {
                                    !showRooms -> "选择直播分类"
                                    favoritesMode -> "还没有收藏的直播房间"
                                    else -> "这个分类暂时没有正在直播的房间"
                                }
                                Text(text, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
                else -> {
                    itemsIndexed(rooms, key = { _, room -> room.id }) { index, room ->
                        PlatformLiveRoomCard(
                            room = room,
                            onClick = { actions.openPlatformLiveRoom(room) },
                            isFavorite = state.platformLiveFavorites.any { it.id == room.id },
                            onToggleFavorite = { actions.togglePlatformLiveFavorite(room) },
                            favoritesMode = favoritesMode,
                            phone = phone,
                            modifier = Modifier
                                .then(
                                    if (index == selectedRoomIndex) Modifier.focusRequester(selectedRoomFocusRequester)
                                    else Modifier
                                )
                                .then(
                                    if (index == loadMoreRoomFocusIndex) Modifier.focusRequester(loadMoreTargetFocusRequester)
                                    else Modifier
                                ),
                        )
                    }
                    if (searching && rooms.isEmpty() && !state.platformLiveLoadingMore) {
                        item(key = "room-search-empty", span = { GridItemSpan(maxLineSpan) }) {
                            Text(
                                text = if (hasMore) "已查页面暂无匹配，可继续搜索。" else "当前分类没有匹配的直播间。",
                                modifier = Modifier.padding(vertical = 14.dp),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    if (hasMore) {
                        item(key = "load-more") {
                            PlatformLiveLoadMoreCard(
                                loading = state.platformLiveLoadingMore,
                                text = when {
                                    state.platformLiveLoadMoreFailed -> "加载失败，重试本页"
                                    searching -> "继续搜索"
                                    else -> "加载更多（${state.platformLiveRoomPage}/${state.platformLiveRoomPageCount}）"
                                },
                                onClick = {
                                    pendingLoadMoreFocusIndex = rooms.size
                                    actions.loadMorePlatformLiveRooms()
                                },
                                modifier = Modifier.focusRequester(loadMoreCardFocusRequester),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun PlatformLiveRoomSearch(state: TvBoxUiState, actions: TvBoxViewModel, modifier: Modifier = Modifier, phone: Boolean = false) {
    var draft by rememberSaveable(state.platformLiveSelectedSite?.id, state.platformLiveSelectedCategory?.id) {
        mutableStateOf(state.platformLiveRoomQuery)
    }
    val keyboard = LocalSoftwareKeyboardController.current
    val inputFocus = remember { FocusRequester() }
    val submit = {
        keyboard?.hide()
        actions.searchPlatformLiveRooms(draft)
    }
    val canClear = draft.isNotEmpty() || state.platformLiveRoomQuery.isNotEmpty()
    Column(modifier) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutlinedTextField(
                value = draft,
                onValueChange = { draft = it },
                modifier = Modifier.weight(1f).then(if (phone) Modifier.height(52.dp) else Modifier).focusRequester(inputFocus)
                    .semantics { contentDescription = "用户名或直播标题" },
                placeholder = { Text(if (phone) "搜索主播或标题" else "用户名或直播标题", maxLines = 1) },
                leadingIcon = if (phone) {
                    { SearchToolbarGlyph(SearchToolbarIcon.Search, MaterialTheme.colorScheme.onSurfaceVariant, 19.dp) }
                } else null,
                trailingIcon = if (canClear) {
                    {
                        IconButton(
                            onClick = {
                                draft = ""
                                keyboard?.hide()
                                actions.searchPlatformLiveRooms("")
                                inputFocus.requestFocus()
                            },
                            modifier = Modifier.semantics { contentDescription = "清除搜索" },
                        ) { Text("×", style = MaterialTheme.typography.titleLarge) }
                    }
                } else null,
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { submit() }),
            )
            if (phone) {
                SearchIconButton(SearchToolbarIcon.Search, submit, Modifier.size(width = 46.dp, height = 50.dp),
                    height = 50.dp, enabled = !state.platformLiveLoading)
            } else {
                val shape = RoundedCornerShape(8.dp)
                Button(
                    onClick = submit,
                    enabled = !state.platformLiveLoading,
                    shape = shape,
                    modifier = Modifier.tvFocusScale(shape, focusedBorder = Color.White, idleBorder = Color.Transparent),
                ) { Text("搜索") }
            }
        }
        if (state.platformLiveRoomQuery.isNotEmpty()) {
            Text(
                text = if (state.platformLiveLoadingMore) "已查前 ${state.platformLiveRoomPage} 页 · 正在搜索后续页面"
                    else "已查前 ${state.platformLiveRoomPage} 页",
                modifier = Modifier.padding(bottom = 6.dp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}

@Composable
private fun PlatformLiveRoomCard(
    room: PlatformLiveRoom,
    onClick: () -> Unit,
    isFavorite: Boolean,
    onToggleFavorite: () -> Unit,
    favoritesMode: Boolean,
    modifier: Modifier = Modifier,
    phone: Boolean = false,
) {
    val subtitle = listOf(room.anchor, if (favoritesMode) room.site.uppercase() else formatOnline(room.online))
        .filter { it.isNotBlank() }
        .joinToString(" / ")
    val shape = MaterialTheme.shapes.medium
    var focused by remember { mutableStateOf(false) }
    Box(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = modifier.fillMaxWidth().tvFocusScale(shape).clip(shape)
                .onFocusChanged { focused = it.isFocused }
                .background(if (focused) Color(0xFF252525) else MaterialTheme.colorScheme.surface)
                .clickable(onClick = onClick),
        ) {
            Box(
                modifier = Modifier.fillMaxWidth().aspectRatio(16f / 9f)
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center,
            ) {
                if (room.cover.isBlank()) {
                    Text("直播", color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    AsyncImage(
                        model = room.cover,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
                if (phone && !favoritesMode) {
                    Text("● 直播中", Modifier.align(Alignment.TopStart).padding(6.dp)
                        .background(Color.Black.copy(alpha = 0.74f), RoundedCornerShape(50))
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                        color = Color.White, style = MaterialTheme.typography.labelSmall, maxLines = 1)
                }
            }
            Text(
                text = room.title,
                modifier = Modifier.padding(start = if (phone) 5.dp else 12.dp, top = if (phone) 6.dp else 10.dp, end = if (phone) 5.dp else 12.dp),
                style = MaterialTheme.typography.titleSmall,
                maxLines = 2,
                minLines = if (phone) 1 else 2,
                overflow = TextOverflow.Ellipsis,
            )
            Box(
                modifier = Modifier.fillMaxWidth().heightIn(min = if (phone) 34.dp else 50.dp)
                    .padding(start = if (phone) 5.dp else 12.dp, end = if (phone) 45.dp else 62.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                Text(
                    text = subtitle.ifBlank { "正在直播" },
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        var starFocused by remember { mutableStateOf(false) }
        val starShape = MaterialTheme.shapes.small
        Box(
            modifier = Modifier.align(Alignment.BottomEnd)
                .padding(end = if (phone) 2.dp else 8.dp, bottom = if (phone) 0.dp else 4.dp).size(44.dp)
                .tvFocusScale(starShape, focusedBorder = Color.White).clip(starShape)
                .onFocusChanged { starFocused = it.isFocused }
                .background(if (starFocused) MaterialTheme.colorScheme.primary else Color(0xCC101010))
                .semantics { contentDescription = if (isFavorite) "取消收藏 ${room.title}" else "收藏 ${room.title}" }
                .clickable(onClick = onToggleFavorite),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = if (isFavorite) "★" else "☆",
                color = when {
                    starFocused -> MaterialTheme.colorScheme.onPrimary
                    isFavorite -> MaterialTheme.colorScheme.primary
                    else -> Color.White
                },
                style = MaterialTheme.typography.headlineSmall,
            )
        }
    }
}

@Composable
private fun PlatformLiveLoadMoreCard(
    loading: Boolean,
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var focused by remember { mutableStateOf(false) }
    val shape = MaterialTheme.shapes.medium
    Column(
        modifier = modifier
            .fillMaxWidth()
            .tvFocusScale(shape = shape)
            .clip(shape)
            .onFocusChanged { focused = it.isFocused || it.hasFocus }
            .background(if (focused) Color(0xFF252525) else MaterialTheme.colorScheme.surface)
            .clickable { if (!loading) onClick() }
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (loading) CircularProgressIndicator(modifier = Modifier.size(28.dp))
        Text(text = if (loading) "正在加载" else text, style = MaterialTheme.typography.titleSmall)
    }
}

@OptIn(UnstableApi::class)
@Composable
private fun PlatformLivePlayerScreen(
    state: TvBoxUiState,
    actions: TvBoxViewModel,
) {
    val room = state.platformLiveRooms.getOrNull(state.platformLiveRoomIndex)
    val activity = LocalActivity.current
    val mobile = state.useMobileLayout
    // Keep the last good size through a reconnect or backend fallback, but not across rooms.
    var detectedOrientation by remember(room?.site, room?.id) { mutableStateOf<PlatformLiveOrientation?>(null) }
    var manualOrientation by remember(room?.site, room?.id) { mutableStateOf<PlatformLiveOrientation?>(null) }
    val orientation = platformLiveOrientation(mobile, detectedOrientation, manualOrientation)
    LaunchedEffect(activity, orientation, state.appSettingsLoaded) {
        if (state.appSettingsLoaded && activity != null && activity.requestedOrientation != orientation.requested) {
            activity.requestedOrientation = orientation.requested
        }
    }
    if (room == null) {
        PageSurface { padding ->
            ErrorState(
                message = "未选择直播间",
                onRetry = { actions.goBack() },
                modifier = Modifier.padding(padding),
            )
        }
        return
    }
    if (!state.appSettingsLoaded) {
        LoadingState("正在读取播放设置")
        return
    }
    KeepScreenOnWhileVisible()
    FullscreenWhilePlayingPageVisible(activity)
    val stream = state.platformLiveStream?.takeIf { it.channelId == room.id }
    val context = androidx.compose.ui.platform.LocalContext.current
    val decoders = remember {
        VideoDecoders(state.appSettings.videoDecoderMode, state.appSettings.mp2AudioEnabled)
    }
    val playbackPolicy = platformLivePlaybackPolicy(room.site)
    val directControl = remember { DirectFlvControl() }
    var directFailed by remember(room.site, room.id, stream) { mutableStateOf(false) }
    var danmakuMenuOpen by remember(room.site, room.id) { mutableStateOf(false) }
    val danmakuSupported = room.site.lowercase() in setOf("douyu", "huya", "bilibili")
    var directInfo by remember(room.site, room.id, stream) { mutableStateOf<PlaybackInfo?>(null) }
    val directAspect = directInfo?.format?.let {
        platformLiveDisplayAspect(it.width, it.height, it.pixelWidthHeightRatio)
    }
    val directFlv = !directFailed && stream?.activeCandidate?.supportsDirectFlv(room.site) == true
    LaunchedEffect(directAspect) {
        if (directAspect != null) detectedOrientation = platformLiveOrientationForAspect(directAspect)
    }
    val player = remember(room.site, room.id, stream?.activeCandidateIndex, stream?.url, stream?.protocol, stream?.headers, directFlv) {
        stream?.takeUnless { directFlv }?.let { resolved ->
            ExoPlayer.Builder(context, decoders.renderers(context))
                .setMediaSourceFactory(DefaultMediaSourceFactory(resolved.platformLiveDataSource()))
                .apply { if (playbackPolicy != null) setLoadControl(playbackPolicy.loadControl()) }
                .build()
                .apply { playWhenReady = true }
        }
    }
    val diagnostics = rememberPlaybackDiagnostics(player, decoders, isLive = true)
    val stutterTrace = remember(player) {
        if (player != null && stream != null && (playbackPolicy != null || BuildConfig.DEBUG)) {
            PlatformLiveStutterTrace(player, room.site, stream.activeCandidate.playbackFormat(), stream.activeCandidateIndex)
        } else null
    }
    val playerFocusRequester = remember { FocusRequester() }
    val session = rememberPlaybackSession()
    BindPlaybackSession(session, player, onInterrupted = directControl::stop)
    var playbackError by remember(player) { mutableStateOf<String?>(null) }
    var playerState by remember(player) { mutableIntStateOf(Player.STATE_IDLE) }
    var badgeVisible by remember(room.id) { mutableStateOf(true) }
    var badgeInteraction by remember(room.site, room.id) { mutableIntStateOf(0) }
    var infoOpen by remember(room.id) { mutableStateOf(false) }
    var badgeFocused by remember(room.id) { mutableStateOf(false) }
    var requestInfoFocus by remember(room.id) { mutableStateOf(false) }
    val infoFocus = remember { FocusRequester() }

    BackHandler(enabled = badgeVisible && badgeFocused && !infoOpen) {
        badgeVisible = false
        playerFocusRequester.requestFocus()
    }

    LaunchedEffect(badgeVisible, requestInfoFocus) {
        if (badgeVisible && requestInfoFocus) {
            infoFocus.requestPlayerControlFocus()
            requestInfoFocus = false
        }
    }

    DisposableEffect(player) {
        if (player == null) {
            onDispose { }
        } else {
            val listener = object : androidx.media3.common.Player.Listener {
                override fun onPlayerError(error: PlaybackException) {
                    if (!session.canPlay || player.playerError != error) return
                    if (decoders.mp2.retryWithSystem(player, error)) return
                    playbackError = if (error.isVideoDecoderFailure()) "当前视频解码失败"
                        else error.localizedMessage ?: "平台直播播放失败"
                    badgeVisible = true
                    actions.recoverPlatformLiveChannel()
                }

                override fun onPlaybackStateChanged(playbackState: Int) {
                    playerState = playbackState
                }

                override fun onVideoSizeChanged(videoSize: VideoSize) {
                    val aspect = platformLiveDisplayAspect(videoSize.width, videoSize.height, videoSize.pixelWidthHeightRatio)
                    if (aspect != null) detectedOrientation = platformLiveOrientationForAspect(aspect)
                }
            }
            stutterTrace?.attach()
            player.addListener(listener)
            onDispose {
                stutterTrace?.detach()
                player.removeListener(listener)
                player.release()
            }
        }
    }

    LaunchedEffect(stutterTrace, session.canPlay) {
        if (stutterTrace == null || !session.canPlay) return@LaunchedEffect
        while (true) {
            delay(500L)
            stutterTrace.sample()
        }
    }

    LaunchedEffect(player, stream?.url) {
        if (player == null || stream == null) return@LaunchedEffect
        playbackError = null
        badgeVisible = true
        decoders.mp2.startStream()
        val mediaId = diagnostics?.newLiveAttempt().orEmpty()
        player.setMediaSource(stream.platformLiveMediaSource(mediaId, playbackPolicy))
        player.prepare()
        session.preparePlayback(player)
    }

    LaunchedEffect(player, directFlv, badgeVisible, badgeFocused, infoOpen, requestInfoFocus, badgeInteraction) {
        if ((player == null && !directFlv) || !badgeVisible || badgeFocused || infoOpen || requestInfoFocus) return@LaunchedEffect
        delay(PLATFORM_LIVE_BADGE_HIDE_DELAY_MS)
        badgeVisible = false
    }

    LaunchedEffect(playerState, player, stream?.url, session.canPlay) {
        if (player == null || stream == null || !session.canPlay) return@LaunchedEffect
        when (playerState) {
            Player.STATE_ENDED -> actions.recoverPlatformLiveChannel()
            Player.STATE_BUFFERING -> {
                delay(playbackPolicy?.recoveryTimeoutMs ?: 8_000L)
                if (session.canPlay && player.playWhenReady && player.playbackState == Player.STATE_BUFFERING) {
                    playbackError = "直播连接中断，正在重新获取播放地址"
                    badgeVisible = true
                    actions.recoverPlatformLiveChannel()
                }
            }
        }
    }

    // Some Kuaishou responses keep downloading but stall after a single decoded frame.
    // A READY/BUFFERING oscillation must not reset the watchdog on every state transition.
    LaunchedEffect(player, session.canPlay) {
        if (player == null || stream == null || room.site != "kuaishou" || !session.canPlay) return@LaunchedEffect
        var rendered = 0
        var stagnant = 0
        while (session.canPlay) {
            delay(1_000)
            val counters = player.videoDecoderCounters ?: continue
            counters.ensureUpdated()
            val count = counters.renderedOutputBufferCount
            stagnant = if (count == rendered && count > 0 && player.playWhenReady) stagnant + 1 else 0
            rendered = count
            if (stagnant >= 8) {
                actions.stopStalledKuaishou(stream)
                break
            }
        }
    }

    LaunchedEffect(room.id) { playerFocusRequester.requestFocus() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .focusRequester(playerFocusRequester)
            .pointerInput(room.site, room.id) {
                detectTapGestures { badgeVisible = true; badgeInteraction++ }
            }
            .onPreviewKeyEvent { event ->
                if (event.type != KeyEventType.KeyUp) return@onPreviewKeyEvent false
                when (event.nativeKeyEvent.keyCode) {
                    AndroidKeyEvent.KEYCODE_DPAD_LEFT -> {
                        if (badgeFocused) return@onPreviewKeyEvent false
                        actions.playPreviousPlatformLiveRoom()
                        true
                    }
                    AndroidKeyEvent.KEYCODE_DPAD_RIGHT -> {
                        if (badgeFocused) return@onPreviewKeyEvent false
                        actions.playNextPlatformLiveRoom()
                        true
                    }
                    AndroidKeyEvent.KEYCODE_MENU -> {
                        if (danmakuSupported) {
                            danmakuMenuOpen = true
                            true
                        } else false
                    }
                    AndroidKeyEvent.KEYCODE_DPAD_CENTER,
                    AndroidKeyEvent.KEYCODE_ENTER,
                    AndroidKeyEvent.KEYCODE_MEDIA_PLAY_PAUSE,
                    -> {
                        val confirm = event.nativeKeyEvent.keyCode != AndroidKeyEvent.KEYCODE_MEDIA_PLAY_PAUSE
                        if (confirm && badgeFocused && !session.interrupted && state.platformLiveError == null) {
                            return@onPreviewKeyEvent false
                        }
                        if (session.interrupted && (player != null || directFlv)) {
                            session.play(player)
                            actions.reconnectPlatformLiveChannel()
                        } else if (state.platformLiveError != null) actions.reconnectPlatformLiveChannel()
                        else if (confirm) requestInfoFocus = true
                        badgeVisible = true
                        true
                    }
                    else -> false
                }
            }
            .focusable(),
    ) {
        if (directFlv) {
            DirectFlvVideo(
                stream, decoders.mode, directControl, session.canPlay, directAspect ?: 0f,
                modifier = Modifier.fillMaxSize(),
                onInterrupted = session::interrupt,
                onReport = { directInfo = it },
                onFallback = { directFailed = true; directInfo = null; badgeVisible = true },
            )
            if (session.canPlay && directInfo?.firstFrameMs == null) {
                CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
            }
        } else if (player != null) {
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
        }
        if (danmakuSupported) {
            LiveDanmakuOverlay(
                site = room.site,
                roomId = room.roomId,
                enabled = state.appSettings.platformLiveDanmakuEnabled && stream != null && session.canPlay,
                fontSizeSp = state.appSettings.danmakuFontSizeSp,
                alphaPercent = state.appSettings.danmakuAlphaPercent,
                areaPercent = state.appSettings.danmakuAreaPercent,
                modifier = Modifier.fillMaxSize(),
            )
        }
        if (danmakuMenuOpen) {
            DanmakuSettingsDialog(
                settings = state.appSettings,
                onUpdate = { enabled, fontSize, alpha, area ->
                    actions.updateDanmakuSettings(enabled, fontSize, alpha, area)
                },
                onDismiss = {
                    danmakuMenuOpen = false
                    if (!mobile) runCatching { playerFocusRequester.requestFocus() }
                },
            )
        }
        if (session.interrupted && (player != null || directFlv)) {
            ControlButton("继续播放", {
                session.play(player)
                actions.reconnectPlatformLiveChannel()
            }, Modifier.align(Alignment.Center))
        } else if (state.platformLiveError != null && stream == null && !state.platformLiveResolving) {
            ControlButton("重新播放", actions::reconnectPlatformLiveChannel, Modifier.align(Alignment.Center))
        }
        if (badgeVisible || state.platformLiveResolving || state.platformLiveError != null) {
            PlatformLivePlayerBadge(
                room = room,
                stream = stream,
                error = state.platformLiveError ?: playbackError,
                onPlaybackInfo = { infoOpen = true },
                onDanmakuSettings = if (danmakuSupported) ({ danmakuMenuOpen = true }) else null,
                infoModifier = Modifier.focusRequester(infoFocus),
                mobileOrientationLabel = if (!mobile) null
                    else if (orientation == PlatformLiveOrientation.Portrait) "切换横屏" else "切换竖屏",
                onToggleOrientation = {
                    manualOrientation = orientation.opposite()
                    badgeInteraction++
                },
                onAutoOrientation = if (mobile && manualOrientation != null) ({
                    manualOrientation = null
                    badgeInteraction++
                }) else null,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(if (mobile) 16.dp else 28.dp)
                    .onFocusChanged { badgeFocused = it.hasFocus }
                    .focusGroup(),
            )
        }
        if (infoOpen) {
            PlaybackInfoDialog(diagnostics, decoders.mode, directInfo = directInfo.takeIf { directFlv }) {
                infoOpen = false
                badgeVisible = true
                requestInfoFocus = true
            }
        }
        if (state.platformLiveResolving) {
            Column(
                modifier = Modifier.align(Alignment.Center),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                CircularProgressIndicator()
                Text("正在解析 ${room.title}", color = Color.White)
            }
        }
    }
}

@Composable
private fun PlatformLivePlayerBadge(
    room: PlatformLiveRoom,
    stream: ResolvedPlatformLiveStream?,
    error: String?,
    onPlaybackInfo: () -> Unit,
    onDanmakuSettings: (() -> Unit)?,
    infoModifier: Modifier,
    mobileOrientationLabel: String?,
    onToggleOrientation: () -> Unit,
    onAutoOrientation: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .clip(MaterialTheme.shapes.small)
            .background(Color(0x99000000))
            .padding(horizontal = 18.dp, vertical = 12.dp),
    ) {
        Text(
            text = stream?.title ?: room.title,
            color = Color.White,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = stream?.let {
                "${it.quality} / ${it.protocol.uppercase()} / ${it.activeCandidate.cdn} ${it.activeCandidateIndex + 1}/${it.candidates.size}"
            } ?: room.anchor,
            color = Color.LightGray,
            style = MaterialTheme.typography.bodySmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (error != null) {
            Text(
                text = error,
                color = MaterialTheme.colorScheme.tertiary,
                style = MaterialTheme.typography.bodySmall,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        FlowRow(
            modifier = Modifier.padding(top = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            ControlButton("播放信息", onPlaybackInfo, infoModifier)
            if (onDanmakuSettings != null) ControlButton("弹幕设置", onDanmakuSettings)
            if (mobileOrientationLabel != null) {
                ControlButton(mobileOrientationLabel, onToggleOrientation)
                if (onAutoOrientation != null) ControlButton("恢复自动", onAutoOrientation)
            }
        }
    }
}

private fun formatOnline(value: Int): String {
    return when {
        value <= 0 -> "正在直播"
        value < 10_000 -> "$value 人气"
        else -> "${value / 10_000}.${(value % 10_000) / 1_000} 万人气"
    }
}

private const val PLATFORM_LIVE_BADGE_HIDE_DELAY_MS = 2_000L

