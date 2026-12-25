package com.tvbox.app.ui

import android.view.KeyEvent as AndroidKeyEvent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import com.tvbox.app.domain.Category
import com.tvbox.app.domain.DoubanHotItem
import com.tvbox.app.domain.HomeCatalogKind
import com.tvbox.app.domain.Movie
import com.tvbox.app.domain.continueWatching
import com.tvbox.app.domain.homeCatalogKind
import com.tvbox.app.ui.components.DeleteHistoryDialog
import com.tvbox.app.ui.components.HistoryDeleteFocus
import com.tvbox.app.ui.components.HistoryDeleteRequest
import com.tvbox.app.ui.components.historyKey
import com.tvbox.app.ui.theme.TvDimens
import com.tvbox.app.ui.theme.TvLayout
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collect

private val movieTypes = setOf("动作片", "喜剧片", "科幻片", "恐怖片", "爱情片", "剧情片", "战争片", "奇幻片", "悬疑片")
private val seriesTypes = setOf("国产剧", "大陆剧", "欧美剧", "香港剧", "港剧", "台湾剧", "台剧", "日本剧", "日剧", "韩国剧", "韩剧", "泰剧", "海外剧")
private const val HeroRotationIntervalMillis = 10_000L

internal enum class ImmersiveShelf(
    val title: String,
    val catalogTitle: String,
    val parentNames: Set<String> = emptySet(),
    val flatNames: Set<String> = emptySet(),
) {
    Series("热门剧集", "剧集片单", flatNames = seriesTypes),
    Film("高清电影", "电影片单", flatNames = movieTypes),
    Anime("动漫", "动漫片单", setOf("动漫", "动画", "动漫片", "动画片"), setOf("国产动漫", "日韩动漫", "日本动漫", "欧美动漫", "港台动漫", "海外动漫")),
    Variety("综艺", "综艺片单", setOf("综艺", "综艺片", "综艺节目"), setOf("大陆综艺", "国产综艺", "港台综艺", "日韩综艺", "欧美综艺", "海外综艺")),
    All("全部影片", "全部片单"),
    ;

    val facetKind get() = if (this == Series) HomeCatalogKind.Series else HomeCatalogKind.Movie
}

internal data class ImmersiveShelfCategories(
    val parentIds: List<Int>,
    val tabs: List<Category>,
) {
    val allIds get() = tabs.map(Category::id).ifEmpty { parentIds }
    val previewIds get() = allIds.take(3)
}

internal fun List<Category>.immersiveCategories(shelf: ImmersiveShelf): ImmersiveShelfCategories {
    val parents = filter { category ->
        category.parentId == 0 && when (shelf) {
            ImmersiveShelf.Series, ImmersiveShelf.Film -> category.homeCatalogKind() == shelf.facetKind
            else -> category.name in shelf.parentNames
        }
    }
    if (parents.isEmpty()) return ImmersiveShelfCategories(emptyList(), filter { it.name in shelf.flatNames })
    val parentIds = parents.map(Category::id)
    val children = filter { it.parentId in parentIds }
    if (children.isEmpty() && parents.size == 1) return ImmersiveShelfCategories(parentIds, emptyList())
    val leafRoots = parents.filter { parent -> children.none { it.parentId == parent.id } }
    return ImmersiveShelfCategories(emptyList(), (children + leafRoots).distinctBy(Category::id))
}

internal enum class ShelfLoadStatus { Loading, Failed, Ready }

private data class ShelfPreview(
    val status: ShelfLoadStatus = ShelfLoadStatus.Loading,
    val movies: List<Movie> = emptyList(),
)

@Composable
private fun loadShelf(
    actions: TvBoxViewModel,
    sourceId: String,
    ids: List<Int>,
    retry: Int,
    enabled: Boolean,
): ShelfPreview {
    var result by remember(sourceId, ids, retry, enabled) { mutableStateOf(ShelfPreview()) }
    LaunchedEffect(sourceId, ids, retry, enabled) {
        if (!enabled) return@LaunchedEffect
        if (ids.isEmpty()) {
            result = ShelfPreview(ShelfLoadStatus.Ready)
            return@LaunchedEffect
        }
        val cached = actions.cachedImmersiveHomePreview(sourceId, ids)?.movies.orEmpty()
        if (cached.isNotEmpty()) result = ShelfPreview(ShelfLoadStatus.Ready, cached)
        result = try {
            val movies = actions.loadImmersiveHomePreview(sourceId, ids, forceRefresh = retry > 0).movies
            ShelfPreview(ShelfLoadStatus.Ready, movies.ifEmpty { cached })
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            if (cached.isEmpty()) ShelfPreview(ShelfLoadStatus.Failed) else ShelfPreview(ShelfLoadStatus.Ready, cached)
        }
    }
    return result
}

internal fun Movie.immersiveCard() = ImmersiveCatalogItem(
    key = "$apiLineId:$id",
    title = name,
    subtitle = listOf(typeName, year, area).filter(String::isNotBlank).distinct().joinToString(" · "),
    status = remarks,
    imageUrl = posterUrl,
    useDoubanHeaders = false,
    description = description,
)

private fun DoubanHotItem.immersiveCard() = ImmersiveCatalogItem(
    key = "douban:${doubanId.ifBlank { title }}",
    title = title,
    subtitle = subtitle,
    status = if (score > 0) "豆瓣 ${"%.1f".format(score)}" else "",
    imageUrl = posterUrl,
    useDoubanHeaders = true,
)

private data class ShelfCard(val item: ImmersiveCatalogItem, val open: () -> Unit)

private fun Movie.shelfCard(actions: TvBoxViewModel) = ShelfCard(immersiveCard()) { actions.openDetail(id, apiLineId) }

private data class HomeShelf(
    val shelf: ImmersiveShelf,
    val categories: ImmersiveShelfCategories,
    val selectedTab: Int?,
    val cards: List<ShelfCard>,
    val status: ShelfLoadStatus,
    val selectTab: (Int?) -> Unit,
    val retry: () -> Unit,
) {
    val hasCatalog get() = categories.allIds.isNotEmpty() || shelf == ImmersiveShelf.All
    val visible get() = hasCatalog || cards.isNotEmpty()
    val moreKey get() = "more:${shelf.name}"
    fun cardKey(item: ImmersiveCatalogItem) = "${shelf.name}:${item.key}"
}

@Composable
internal fun ImmersiveHomeScreen(state: TvBoxUiState, actions: TvBoxViewModel) {
    val sourceId = state.selectedApiLineId
    val ready = state.appSettingsLoaded && !state.homeLoading && state.homeError == null &&
        state.homeSourcePicker == null && sourceId.isNotBlank()
    val categories = remember(state.categories) {
        ImmersiveShelf.entries.associateWith(state.categories::immersiveCategories)
    }
    val filmCategories = categories.getValue(ImmersiveShelf.Film)
    var filmRetry by remember { mutableIntStateOf(0) }
    val recommendedFilms = loadShelf(actions, sourceId, filmCategories.previewIds, filmRetry, ready)
    val shelves = ImmersiveShelf.entries.filter { it != ImmersiveShelf.All }.map { shelf ->
        key(shelf) {
            val group = categories.getValue(shelf)
            var tab by rememberSaveable(sourceId) { mutableStateOf<Int?>(null) }
            var retry by remember { mutableIntStateOf(0) }
            val selected = tab?.takeIf { id -> group.tabs.any { it.id == id } }
            val douban = shelf == ImmersiveShelf.Series && selected == null &&
                state.isShowingDoubanHot && state.doubanHotMovies.isNotEmpty()
            val result = when {
                douban -> ShelfPreview(ShelfLoadStatus.Ready)
                shelf == ImmersiveShelf.Film && selected == null -> recommendedFilms
                else -> loadShelf(actions, sourceId, selected?.let(::listOf) ?: group.previewIds, retry, ready)
            }
            val cards = if (douban) state.doubanHotMovies.take(5).map { movie ->
                ShelfCard(movie.immersiveCard()) { actions.openDoubanHotDetail(movie) }
            } else result.movies.take(5).map { it.shelfCard(actions) }
            HomeShelf(shelf, group, selected, cards, result.status, { tab = it }, {
                if (shelf == ImmersiveShelf.Film && selected == null) filmRetry++ else retry++
            })
        }
    }.toMutableList()
    if (ready && shelves.none(HomeShelf::visible) && state.movies.isNotEmpty()) {
        shelves += HomeShelf(
            ImmersiveShelf.All, categories.getValue(ImmersiveShelf.All), null,
            state.movies.take(5).map { it.shelfCard(actions) }, ShelfLoadStatus.Ready, {}, {},
        )
    }
    val recommendations = recommendedFilms.movies.ifEmpty {
        state.movies.filter { it.typeName in movieTypes || it.typeId in filmCategories.allIds }
    }.take(5).map { it.shelfCard(actions) }
    val recent = state.historyItems.continueWatching()
    var deleteHistoryItem by remember { mutableStateOf<HistoryDeleteRequest?>(null) }
    var historyDeleteFocus by remember { mutableStateOf<HistoryDeleteFocus?>(null) }
    val listState = rememberLazyListState()
    val focus = rememberReturnFocus()
    val initialKey = remember { focus.lastKey }
    var restored by remember { mutableStateOf(false) }
    var heroIndex by rememberSaveable(sourceId) { mutableIntStateOf(0) }
    var heroCardsFocused by remember { mutableStateOf(false) }
    var heroDetailsFocused by remember { mutableStateOf(false) }
    var browsingHeroCards by remember(sourceId) { mutableStateOf(false) }
    val navigationVisible = state.immersiveHomeNavigationVisible
    val navigationFocus = remember { FocusRequester() }
    var navigationWasVisible by remember { mutableStateOf(false) }
    val lifecycle by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    val overlay = navigationVisible || state.homeSourcePicker != null || state.updateDialogVisible || deleteHistoryItem != null
    val currentHeroIndex = heroIndex.coerceIn(0, recommendations.lastIndex.coerceAtLeast(0))
    val heroVisible = listState.firstVisibleItemIndex == 0
    val heroKeys = recommendations.map { "hero:${it.item.key}" }
    val recentKeys = recent.map { "continue:${it.apiLineId}:${it.movieId}" }
    DeleteHistoryDialog(
        request = deleteHistoryItem,
        onDismiss = {
            deleteHistoryItem?.item?.let { item ->
                val index = recent.indexOfFirst { it.historyKey() == item.historyKey() }
                historyDeleteFocus = HistoryDeleteFocus(item, index.coerceAtLeast(0), waitForRemoval = false)
            }
            deleteHistoryItem = null
        },
        onDelete = {
            val index = recent.indexOfFirst { item -> item.historyKey() == it.historyKey() }
            historyDeleteFocus = HistoryDeleteFocus(it, index.coerceAtLeast(0))
            deleteHistoryItem = null
            actions.deleteHistoryItem(it)
        },
    )
    LaunchedEffect(historyDeleteFocus, state.historyItems, heroKeys) {
        val pending = historyDeleteFocus ?: return@LaunchedEffect
        if (pending.waitForRemoval && state.historyItems.any { it.historyKey() == pending.item.historyKey() }) return@LaunchedEffect
        if (recent.isNotEmpty()) {
            val index = recent.indexOfFirst { it.historyKey() == pending.item.historyKey() }
                .takeIf { it >= 0 } ?: pending.index.coerceAtMost(recent.lastIndex)
            if (listState.layoutInfo.visibleItemsInfo.none { it.index == 1 }) listState.scrollToItem(1)
            focus.requestAfterLayout(recentKeys[index])
        } else {
            listState.scrollToItem(0)
            val target = heroKeys.getOrNull(currentHeroIndex)
            if (target != null) focus.requestAfterLayout(target)
            else actions.setImmersiveHomeNavigationVisible(true)
        }
        historyDeleteFocus = null
    }
    BackHandler(enabled = navigationVisible) {
        actions.setImmersiveHomeNavigationVisible(false)
    }
    LaunchedEffect(navigationVisible) {
        if (navigationVisible) {
            withFrameNanos { }
            navigationFocus.requestFocus()
        } else if (navigationWasVisible) {
            val target = focus.lastKey ?: heroKeys.getOrNull(currentHeroIndex)
            if (target != null) {
                repeat(8) {
                    withFrameNanos { }
                    if (focus.request(target)) return@LaunchedEffect
                }
            }
        }
        navigationWasVisible = navigationVisible
    }
    LaunchedEffect(navigationVisible) {
        if (!navigationVisible) return@LaunchedEffect
        var previousPosition = listState.firstVisibleItemIndex * 100_000 + listState.firstVisibleItemScrollOffset
        snapshotFlow { listState.firstVisibleItemIndex to listState.firstVisibleItemScrollOffset }
            .collect { (index, offset) ->
                val position = index * 100_000 + offset
                if (position > previousPosition) {
                    actions.setImmersiveHomeNavigationVisible(false)
                    return@collect
                }
                previousPosition = position
            }
    }
    LaunchedEffect(currentHeroIndex, heroKeys, heroVisible, overlay, lifecycle, browsingHeroCards, heroDetailsFocused) {
        if (heroKeys.size <= 1 || !heroVisible || overlay || browsingHeroCards || heroDetailsFocused ||
            !lifecycle.isAtLeast(Lifecycle.State.RESUMED)
        ) return@LaunchedEffect
        val nextIndex = (currentHeroIndex + 1) % heroKeys.size
        while (true) {
            delay(HeroRotationIntervalMillis)
            // Keep the remote's Confirm target aligned with the artwork during idle rotation.
            if (!heroCardsFocused || focus.request(heroKeys[nextIndex])) {
                heroIndex = nextIndex
                break
            }
        }
    }

    val shelfIndex = shelves.indexOfFirst { shelf ->
        (shelf.hasCatalog && initialKey == shelf.moreKey) || shelf.cards.any { shelf.cardKey(it.item) == initialKey }
    }
    val restoreIndex = when {
        initialKey in heroKeys -> 0
        initialKey in recentKeys -> 1
        shelfIndex >= 0 -> 2 + shelfIndex
        else -> null
    }
    val shelvesReady = ready && shelves.filter(HomeShelf::visible).none { it.status == ShelfLoadStatus.Loading }
    LaunchedEffect(restoreIndex, heroKeys, overlay, shelvesReady) {
        if (restored || overlay) return@LaunchedEffect
        val target = when {
            restoreIndex != null -> initialKey
            initialKey == null || shelvesReady -> heroKeys.getOrNull(currentHeroIndex)
            else -> null
        } ?: return@LaunchedEffect
        val section = restoreIndex ?: 0
        if (listState.layoutInfo.visibleItemsInfo.none { it.index == section }) listState.scrollToItem(section)
        repeat(12) {
            withFrameNanos { }
            if (focus.request(target)) {
                restored = true
                return@LaunchedEffect
            }
        }
    }

    BoxWithConstraints(
        Modifier.fillMaxSize().background(ImmersiveBackground)
            .onPreviewKeyEvent { event ->
                if (heroVisible && !overlay && event.type == KeyEventType.KeyDown) {
                    val code = event.nativeKeyEvent.keyCode
                    val direction = when (code) {
                        AndroidKeyEvent.KEYCODE_DPAD_LEFT -> -1
                        AndroidKeyEvent.KEYCODE_DPAD_RIGHT -> 1
                        else -> 0
                    }
                    if (heroCardsFocused && direction != 0 && heroKeys.isNotEmpty()) {
                        browsingHeroCards = true
                        val target = (currentHeroIndex + direction).coerceIn(heroKeys.indices)
                        if (target != currentHeroIndex && focus.request(heroKeys[target])) heroIndex = target
                        return@onPreviewKeyEvent true
                    }
                    if (heroDetailsFocused && code == AndroidKeyEvent.KEYCODE_DPAD_DOWN) browsingHeroCards = true
                }
                false
            }
            .onKeyEvent { event ->
                if (event.nativeKeyEvent.keyCode != AndroidKeyEvent.KEYCODE_MENU) {
                    false
                } else {
                    if (event.type == KeyEventType.KeyUp && !event.nativeKeyEvent.isCanceled) {
                        actions.setImmersiveHomeNavigationVisible(!navigationVisible)
                    }
                    true
                }
            },
    ) {
        val columns = immersiveColumns(maxWidth)
        val heroHeight = maxHeight
        LazyColumn(
            state = listState, modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 16.dp),
        ) {
            item("hero") {
                ImmersiveHero(
                    entry = recommendations.getOrNull(currentHeroIndex)?.item,
                    entries = recommendations.map(ShelfCard::item),
                    selectedIndex = currentHeroIndex,
                    height = heroHeight,
                    focusModifier = { focus.modifier(heroKeys[it], 0) },
                    onSelected = { heroIndex = it },
                    onCardRowFocus = { focused ->
                        if (heroCardsFocused && !focused) browsingHeroCards = false
                        heroCardsFocused = focused
                    },
                    onDetailsFocus = { heroDetailsFocused = it },
                    onOpen = {
                        focus.mark(heroKeys[it], 0)
                        heroIndex = it
                        recommendations[it].open()
                    },
                    loading = state.homeLoading || (ready && recommendedFilms.status == ShelfLoadStatus.Loading),
                    error = state.homeError ?: if (recommendedFilms.status == ShelfLoadStatus.Failed) "电影推荐加载失败" else null,
                    onRetry = {
                        if (state.homeError != null) actions.refreshHome(forceRefresh = true)
                        else filmRetry++
                    },
                    onMenu = { actions.setImmersiveHomeNavigationVisible(true) },
                    onMoveToNavigation = { actions.setImmersiveHomeNavigationVisible(true) },
                )
            }
            item("continue") {
                if (recent.isNotEmpty()) ImmersiveContinueSection(
                    items = recent,
                    focusModifier = { focus.modifier(recentKeys[it], 1) },
                    onOpen = {
                        focus.mark("continue:${it.apiLineId}:${it.movieId}", 1)
                        actions.resumeHistory(it, TvScreen.Home)
                    },
                    onDelete = { history, heldOk -> deleteHistoryItem = HistoryDeleteRequest(history, heldOk) },
                )
            }
            itemsIndexed(shelves, key = { _, shelf -> shelf.shelf.name }) { index, shelf ->
                if (!shelf.visible) return@itemsIndexed
                val section = index + 2
                ImmersiveCatalogSection(
                    title = shelf.shelf.title,
                    tabs = shelf.categories.tabs,
                    selectedTab = shelf.selectedTab,
                    items = shelf.cards.map(ShelfCard::item),
                    columns = columns,
                    focusModifier = { focus.modifier(shelf.cardKey(it), section) },
                    onOpen = { item ->
                        focus.mark(shelf.cardKey(item), section)
                        shelf.cards.firstOrNull { it.item.key == item.key }?.open?.invoke()
                    },
                    onTab = shelf.selectTab,
                    status = shelf.status,
                    onRetry = shelf.retry,
                    resolvingId = state.resolvingDoubanHotId,
                    moreModifier = focus.modifier(shelf.moreKey, section),
                    onMore = if (shelf.hasCatalog) ({
                        focus.mark(shelf.moreKey, section)
                        actions.openImmersiveCatalog(shelf.shelf, shelf.selectedTab)
                    }) else null,
                )
            }
        }
        if (!navigationVisible) {
            ImmersiveNavigationTrigger(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 18.dp, end = 28.dp)
                    .zIndex(2f),
                onClick = { actions.setImmersiveHomeNavigationVisible(true) },
            )
        } else {
            ImmersiveTopNavigation(
                firstFocusRequester = navigationFocus,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(horizontal = 28.dp, vertical = 18.dp)
                    .zIndex(3f),
                onClose = { actions.setImmersiveHomeNavigationVisible(false) },
                actions = actions,
            )
        }
    }
}

@Composable
internal fun immersiveColumns(width: Dp): Int =
    ((width - TvDimens.PageHorizontalPadding * 2 + 14.dp) /
        (TvLayout.PosterGridMinWidth * 0.85f + 14.dp)).toInt().coerceIn(2, 6)

@Composable
private fun ImmersiveNavigationTrigger(
    modifier: Modifier,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(24.dp)
    Text(
        text = "☰  菜单",
        modifier = modifier
            .clip(shape)
            .background(Color.Black.copy(alpha = 0.72f))
            .border(1.dp, Color.White.copy(alpha = 0.18f), shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 10.dp),
        color = Color.White,
        style = MaterialTheme.typography.titleSmall,
    )
}

@Composable
private fun ImmersiveTopNavigation(
    firstFocusRequester: FocusRequester,
    modifier: Modifier,
    onClose: () -> Unit,
    actions: TvBoxViewModel,
) {
    val entries = listOf(
        "首页" to actions::openHome,
        "历史" to actions::openHistory,
        "搜索" to actions::openSearch,
        "AI 推荐" to actions::openAiRecommend,
        "电视" to actions::openLive,
        "直播" to actions::openPlatformLive,
        "设置" to actions::openSettings,
    )
    val shape = RoundedCornerShape(28.dp)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .shadow(12.dp, shape)
            .clip(shape)
            .background(Color.Black.copy(alpha = 0.84f))
            .border(1.dp, Color.White.copy(alpha = 0.14f), shape)
            .padding(horizontal = 10.dp, vertical = 8.dp)
            .focusGroup(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        entries.forEachIndexed { index, (label, open) ->
            key(label) {
                var focused by remember { mutableStateOf(false) }
                val itemModifier = Modifier
                    .then(if (index == 0) Modifier.focusRequester(firstFocusRequester) else Modifier)
                    .onFocusChanged { focused = it.isFocused || it.hasFocus }
                    .clip(RoundedCornerShape(20.dp))
                    .background(if (focused || index == 0) Color(0xFF17382A) else Color.Transparent)
                    .border(
                        width = if (focused) 2.dp else 1.dp,
                        color = if (focused) Color(0xFF39DD87) else Color.Transparent,
                        shape = RoundedCornerShape(20.dp),
                    )
                    .clickable {
                        onClose()
                        open()
                    }
                    .focusable()
                    .padding(horizontal = 18.dp, vertical = 10.dp)
                Text(
                    text = label,
                    modifier = itemModifier,
                    color = if (focused || index == 0) Color(0xFF39DD87) else Color.White.copy(alpha = 0.88f),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = if (focused || index == 0) {
                        androidx.compose.ui.text.font.FontWeight.Bold
                    } else {
                        androidx.compose.ui.text.font.FontWeight.Normal
                    },
                )
            }
            if (index != entries.lastIndex) Spacer(Modifier.width(2.dp))
        }
    }
}
