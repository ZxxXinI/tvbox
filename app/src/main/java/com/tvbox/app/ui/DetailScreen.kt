package com.tvbox.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.tvbox.app.domain.Movie
import com.tvbox.app.domain.PlayEpisode
import com.tvbox.app.domain.PlaybackAgent
import com.tvbox.app.domain.PlaybackHealthSnapshot
import com.tvbox.app.domain.PlaybackIssueType
import com.tvbox.app.domain.PlaySource
import com.tvbox.app.domain.TvTheme
import com.tvbox.app.domain.playbackHealthKey
import com.tvbox.app.ui.components.CategoryPill
import com.tvbox.app.ui.components.ErrorState
import com.tvbox.app.ui.components.InfoLine
import com.tvbox.app.ui.components.LoadingState
import com.tvbox.app.ui.components.PageSurface
import com.tvbox.app.ui.components.PosterImage
import com.tvbox.app.ui.components.SmallMeta
import com.tvbox.app.ui.theme.TvColors
import com.tvbox.app.ui.theme.TvLayout

private val EpisodeButtonHorizontalPadding = 12.dp
private val EpisodeButtonVerticalPadding = 10.dp
private const val DetailGridHeaderKey = "detail-header"

@Composable
fun DetailScreen(
    state: TvBoxUiState,
    actions: TvBoxViewModel,
) {
    if (state.appSettings.theme == TvTheme.Immersive) {
        ImmersiveDetailScreen(state = state, actions = actions)
        return
    }
    ClassicDetailScreen(state = state, actions = actions)
}

@Composable
private fun ClassicDetailScreen(
    state: TvBoxUiState,
    actions: TvBoxViewModel,
) {
    PageSurface { padding ->
        when {
            state.detailLoading -> LoadingState(text = "正在加载详情", modifier = Modifier.padding(padding))
            state.detailError != null -> ErrorState(
                message = state.detailError,
                onRetry = actions::retryCurrent,
                modifier = Modifier.padding(padding),
            )
            state.detailMovie == null -> ErrorState(
                message = "影片详情为空",
                onRetry = actions::goBack,
                modifier = Modifier.padding(padding),
            )
            else -> key(state.detailMovie.apiLineId, state.detailMovie.id) {
                ClassicDetailContent(state, actions, state.detailMovie, Modifier.padding(padding))
            }
        }
    }
}

@Composable
private fun ClassicDetailContent(
    state: TvBoxUiState,
    actions: TvBoxViewModel,
    movie: Movie,
    modifier: Modifier,
) {
    val source = movie.playSources.getOrNull(state.selectedSourceIndex)
    val playFocus = remember { FocusRequester() }
    val backFocus = remember { FocusRequester() }
    val expandFocus = remember { FocusRequester() }
    var returningFromPlayback by rememberSaveable { mutableStateOf(false) }
    val restoreEpisode = remember { returningFromPlayback || state.selectedEpisodeIndex > 0 }
    val canPlay = source?.episodes?.isNotEmpty() == true
    var expanded by remember { mutableStateOf(false) }
    var restoreExpandFocus by remember { mutableStateOf(false) }
    if (expanded) FullMovieDetails(movie) {
        expanded = false
        restoreExpandFocus = true
    }
    LaunchedEffect(Unit) {
        returningFromPlayback = false
        if (!restoreEpisode || !canPlay) {
            (if (canPlay) playFocus else backFocus).requestPlayerControlFocus()
        }
    }
    LaunchedEffect(restoreExpandFocus) {
        if (restoreExpandFocus) {
            expandFocus.requestPlayerControlFocus()
            restoreExpandFocus = false
        }
    }
    val playEpisode: (Int) -> Unit = { episodeIndex ->
        returningFromPlayback = true
        actions.openPlayer(state.selectedSourceIndex, episodeIndex)
    }
    BoxWithConstraints(modifier.fillMaxSize()) {
        val compact = maxHeight < 560.dp
        val narrow = maxWidth < 540.dp
        EpisodeGrid(
            source = source,
            selectedEpisodeIndex = state.selectedEpisodeIndex,
            onEpisode = playEpisode,
            restoreEpisodeOnEntry = restoreEpisode,
        ) {
            Column {
                ClassicDetailHeader(
                    movie = movie, compact = compact, narrow = narrow, canPlay = canPlay,
                    playFocus = playFocus, expandFocus = expandFocus, backFocus = backFocus,
                    onPlay = { playEpisode(state.selectedEpisodeIndex) },
                    onExpand = { expanded = true },
                    onBack = { actions.goBack() },
                )
                Spacer(Modifier.height(if (compact) 12.dp else 24.dp))
                Text("播放线路", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                if (state.detailTotalSources > 1 && state.detailCompletedSources < state.detailTotalSources) {
                    Text(
                        "正在补充播放线路（${state.detailCompletedSources}/${state.detailTotalSources}）",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
                Spacer(Modifier.height(10.dp))
                PlaySourceTabs(
                    movie, state.selectedSourceIndex, state.selectedEpisodeIndex,
                    state.playbackHealth, actions::selectPlaySource,
                )
                Spacer(Modifier.height(if (compact) 4.dp else 8.dp))
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ClassicDetailHeader(
    movie: Movie,
    compact: Boolean,
    narrow: Boolean,
    canPlay: Boolean,
    playFocus: FocusRequester,
    expandFocus: FocusRequester,
    backFocus: FocusRequester,
    onPlay: () -> Unit,
    onExpand: () -> Unit,
    onBack: () -> Unit,
) {
    val metadata = listOf("主演" to movie.actor, "导演" to movie.director, "地区" to movie.area, "语言" to movie.language)
    val clipped = remember(movie.name, movie.description, metadata) { mutableStateMapOf<String, Boolean>() }
    val buttons: @Composable () -> Unit = {
        Button(onClick = onPlay, modifier = Modifier.focusRequester(playFocus), enabled = canPlay) { Text("立即播放") }
        if (clipped.values.any { it }) {
            SettingsActionButton("展开全文", onExpand, selected = true, modifier = Modifier.focusRequester(expandFocus))
        }
        Button(onClick = onBack, modifier = Modifier.focusRequester(backFocus)) { Text("返回") }
    }
    Column {
        Row(Modifier.fillMaxWidth()) {
            PosterImage(
                movie = movie,
                modifier = Modifier.width(if (narrow) 86.dp else if (compact) 118.dp else 210.dp).aspectRatio(2f / 3f),
            )
            Spacer(Modifier.width(if (compact || narrow) 16.dp else 28.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = movie.name,
                    style = if (narrow) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.headlineLarge,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    onTextLayout = { clipped["title"] = it.hasVisualOverflow },
                )
                Spacer(Modifier.height(8.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    SmallMeta(movie.typeName)
                    SmallMeta(movie.year)
                    SmallMeta(movie.remarks)
                }
                Spacer(Modifier.height(if (compact) 10.dp else 18.dp))
                metadata.forEach { (label, value) ->
                    InfoLine(label, value, onOverflow = { clipped[label] = it })
                }
                Spacer(Modifier.height(if (compact) 8.dp else 12.dp))
                Text(
                    text = movie.description.ifBlank { "暂无简介" },
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = if (compact) 2 else 3,
                    overflow = TextOverflow.Ellipsis,
                    onTextLayout = { clipped["plot"] = it.hasVisualOverflow },
                )
            }
            if (!narrow) {
                Spacer(Modifier.width(12.dp))
                Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    buttons()
                }
            }
        }
        if (narrow) {
            FlowRow(
                Modifier.padding(top = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) { buttons() }
        }
    }
}

@Composable
internal fun FullMovieDetails(movie: Movie, onDismiss: () -> Unit) {
    val scroll = rememberScrollState()
    val closeFocus = remember { FocusRequester() }
    Dialog(onDismissRequest = onDismiss) {
        LaunchedEffect(Unit) { closeFocus.requestPlayerControlFocus() }
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier.fillMaxWidth().onPreviewKeyEvent { event ->
                val direction = when (event.key) {
                    Key.DirectionUp -> -1
                    Key.DirectionDown -> 1
                    else -> return@onPreviewKeyEvent false
                }
                if (event.type == KeyEventType.KeyDown) {
                    scroll.dispatchRawDelta(direction * scroll.viewportSize * 0.65f)
                }
                true
            },
        ) {
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(
                    Modifier.weight(1f, fill = false).verticalScroll(scroll),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(movie.name, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    Text(movie.description.ifBlank { "暂无简介" }, style = MaterialTheme.typography.bodyLarge)
                    for ((label, value) in listOf(
                        "主演" to movie.actor, "导演" to movie.director,
                        "地区" to movie.area, "语言" to movie.language,
                    )) {
                        if (value.isNotBlank()) {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(label, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.titleSmall)
                                Text(value, style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                }
                SettingsActionButton("关闭", onDismiss, modifier = Modifier.align(Alignment.End).focusRequester(closeFocus))
            }
        }
    }
}

@Composable
internal fun PlaySourceTabs(
    movie: Movie,
    selectedIndex: Int,
    selectedEpisodeIndex: Int,
    playbackHealth: PlaybackHealthSnapshot,
    onSelect: (Int) -> Unit,
) {
    val sources = movie.playSources
    if (sources.isEmpty()) {
        Text("暂无可播放源", color = MaterialTheme.colorScheme.onSurfaceVariant)
        return
    }
    val playbackAgent = remember { PlaybackAgent() }
    val nowMs = System.currentTimeMillis()
    val recommendedIndex = playbackAgent.selectBestSource(
        movie = movie,
        requestedSourceIndex = selectedIndex,
        episodeIndex = selectedEpisodeIndex,
        healthSnapshot = playbackHealth,
        nowMs = nowMs,
    )?.sourceIndex
    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        itemsIndexed(sources) { index, source ->
            val statusLabel = playSourceStatusLabel(
                movieId = movie.id,
                source = source,
                sourceIndex = index,
                episodeIndex = selectedEpisodeIndex,
                playbackHealth = playbackHealth,
                recommendedIndex = recommendedIndex,
                nowMs = nowMs,
            )
            CategoryPill(
                label = listOfNotNull(source.name, statusLabel).joinToString(" · "),
                selected = index == selectedIndex,
                onClick = { onSelect(index) },
            )
        }
    }
}

@Composable
internal fun EpisodeGrid(
    source: PlaySource?,
    selectedEpisodeIndex: Int,
    onEpisode: (Int) -> Unit,
    modifier: Modifier = Modifier,
    spacing: Dp = 12.dp,
    pagePadding: Dp = 0.dp,
    backdrop: (@Composable (Modifier) -> Unit)? = null,
    restoreEpisodeOnEntry: Boolean? = null,
    header: (@Composable () -> Unit)? = null,
) {
    val episodes = source?.episodes.orEmpty()
    if (episodes.isEmpty() && header == null) {
        Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("当前播放源暂无剧集", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        return
    }
    val safeSelectedEpisodeIndex = selectedEpisodeIndex.coerceIn(0, episodes.lastIndex.coerceAtLeast(0))
    val gridState = rememberLazyGridState()
    val focusRequesters = remember(episodes.map { it.title }) {
        List(episodes.size) { FocusRequester() }
    }

    val headerCount = if (header == null) 0 else 1
    val focusIndexKey = if (restoreEpisodeOnEntry == null) safeSelectedEpisodeIndex else null
    var restoredOnEntry by remember { mutableStateOf(false) }
    LaunchedEffect(focusIndexKey, episodes.isNotEmpty()) {
        if (episodes.isEmpty() || restoreEpisodeOnEntry == false ||
            restoreEpisodeOnEntry == true && restoredOnEntry
        ) return@LaunchedEffect
        withFrameNanos { }
        if (restoreEpisodeOnEntry == null && header != null && safeSelectedEpisodeIndex == 0 &&
            gridState.firstVisibleItemIndex == 0 && gridState.firstVisibleItemScrollOffset == 0
        ) return@LaunchedEffect
        val gridIndex = safeSelectedEpisodeIndex + headerCount
        if (gridState.layoutInfo.visibleItemsInfo.none { it.index == gridIndex }) {
            gridState.scrollToItem(gridIndex)
        }
        if (restoreEpisodeOnEntry == true) {
            focusRequesters[safeSelectedEpisodeIndex].requestPlayerControlFocus()
            restoredOnEntry = true
        } else {
            withFrameNanos { }
            runCatching { focusRequesters[safeSelectedEpisodeIndex].requestFocus() }
        }
    }

    val textStyle = MaterialTheme.typography.bodyLarge.copy(lineBreak = LineBreak.Heading)
    val textMeasurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val gapWidth = with(density) { spacing.roundToPx() }
    val horizontalPadding = with(density) { EpisodeButtonHorizontalPadding.roundToPx() } * 2
    val verticalPadding = with(density) { EpisodeButtonVerticalPadding.roundToPx() } * 2
    val baseWidth = TvLayout.EpisodeGridMinWidth
    val baseWidthPx = with(density) { baseWidth.roundToPx() }
    val pagePaddingPx = with(density) { pagePadding.roundToPx() }
    val titles = remember(episodes) { episodes.map { it.title }.distinct() }
    BoxWithConstraints(modifier.fillMaxSize()) {
        val gridWidth = (constraints.maxWidth - 2 * pagePaddingPx).coerceAtLeast(1)
        val (columnCount, textHeight) = remember(
            titles, textMeasurer, textStyle, gridWidth, baseWidthPx, gapWidth, horizontalPadding,
        ) {
            val unwrappedSizes = titles.map { title ->
                textMeasurer.measure(title, style = textStyle, softWrap = false).size
            }
            val widest = (unwrappedSizes.maxOfOrNull { it.width } ?: 0) + horizontalPadding
            // Cap the requested width near two standard cells; longer titles can wrap.
            val desiredWidth = widest.coerceIn(baseWidthPx, baseWidthPx * 2 + gapWidth)
            val columns = ((gridWidth + gapWidth) / (desiredWidth + gapWidth)).coerceAtLeast(1)
            val cellWidth = (gridWidth - gapWidth * (columns - 1)) / columns
            val textWidth = (cellWidth - horizontalPadding).coerceAtLeast(1)
            val tallest = unwrappedSizes.indices.maxOfOrNull { index ->
                val unwrapped = unwrappedSizes[index]
                if (unwrapped.width <= textWidth) unwrapped.height else {
                    textMeasurer.measure(titles[index], style = textStyle, constraints = Constraints(maxWidth = textWidth))
                        .size.height
                }
            }
            columns to (tallest ?: 0)
        }
        val buttonHeight = with(density) { (textHeight + verticalPadding).toDp() }.coerceAtLeast(48.dp)
        if (backdrop != null) {
            backdrop(Modifier.matchParentSize().graphicsLayer {
                val headerOffset = gridState.layoutInfo.visibleItemsInfo
                    .firstOrNull { it.key == DetailGridHeaderKey }?.offset?.y
                translationY = headerOffset?.toFloat() ?: 0f
                alpha = if (headerOffset != null) 1f else 0f
            })
        }
        LazyVerticalGrid(
            columns = GridCells.Fixed(columnCount),
            state = gridState,
            contentPadding = PaddingValues(start = pagePadding, end = pagePadding, bottom = 24.dp),
            horizontalArrangement = Arrangement.spacedBy(spacing),
            verticalArrangement = Arrangement.spacedBy(spacing),
            modifier = Modifier.fillMaxSize(),
        ) {
            if (header != null) {
                item(key = DetailGridHeaderKey, span = { GridItemSpan(maxLineSpan) }) { header() }
            }
            if (episodes.isEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Text(
                        "当前播放源暂无剧集",
                        modifier = Modifier.padding(vertical = 12.dp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            itemsIndexed(
                items = episodes,
                key = { index, episode -> "$index-${episode.url}" },
            ) { index, episode ->
                EpisodeButton(
                    episode = episode,
                    height = buttonHeight,
                    textStyle = textStyle,
                    selected = index == safeSelectedEpisodeIndex,
                    focusRequester = focusRequesters[index],
                    onClick = { onEpisode(index) },
                )
            }
        }
    }
}

@Composable
private fun EpisodeButton(
    episode: PlayEpisode,
    height: Dp,
    textStyle: TextStyle,
    selected: Boolean,
    focusRequester: FocusRequester,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(6.dp)
    var focused by remember { mutableStateOf(false) }
    val containerColor = if (selected || focused) {
        MaterialTheme.colorScheme.primaryContainer
    } else {
        MaterialTheme.colorScheme.surfaceVariant
    }
    val contentColor = if (selected || focused) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        MaterialTheme.colorScheme.onSurface
    }
    Surface(
        modifier = Modifier
            .focusRequester(focusRequester)
            .onFocusChanged { focused = it.isFocused || it.hasFocus }
            .border(if (focused) 3.dp else 1.dp, if (focused) TvColors.Accent else TvColors.Border, shape)
            .clip(shape)
            .background(containerColor)
            .clickable(onClick = onClick)
            .focusable(),
        shape = shape,
        color = containerColor,
        contentColor = contentColor,
    ) {
        Box(
            modifier = Modifier.fillMaxWidth().heightIn(min = height)
                .padding(horizontal = EpisodeButtonHorizontalPadding, vertical = EpisodeButtonVerticalPadding),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = episode.title,
                modifier = Modifier.fillMaxWidth(),
                style = textStyle,
                textAlign = TextAlign.Center,
            )
        }
    }
}

private fun playSourceStatusLabel(
    movieId: Int,
    source: PlaySource,
    sourceIndex: Int,
    episodeIndex: Int,
    playbackHealth: PlaybackHealthSnapshot,
    recommendedIndex: Int?,
    nowMs: Long,
): String? {
    val key = playbackHealthKey(movieId, episodeIndex, source)
    return when (playbackHealth.entryFor(key)?.recentIssueType(nowMs)) {
        PlaybackIssueType.Error -> "近期失败"
        PlaybackIssueType.SlowBuffer -> "较慢"
        null -> if (sourceIndex == recommendedIndex) "推荐" else null
    }
}
