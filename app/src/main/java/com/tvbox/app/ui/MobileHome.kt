package com.tvbox.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.tvbox.app.domain.HomeCatalogKind
import com.tvbox.app.domain.Movie
import com.tvbox.app.domain.WatchHistoryItem
import com.tvbox.app.domain.continueWatching
import com.tvbox.app.domain.homeCatalogKind
import com.tvbox.app.ui.components.DeleteHistoryDialog
import com.tvbox.app.ui.components.HistoryDeleteFocus
import com.tvbox.app.ui.components.HistoryDeleteRequest
import com.tvbox.app.ui.components.formatPlaybackPosition
import com.tvbox.app.ui.components.historyDeleteActions
import com.tvbox.app.ui.components.historyKey
import com.tvbox.app.ui.components.rememberDoubanPosterRequest
import com.tvbox.app.ui.theme.TvColors

internal fun mobilePosterColumns(contentWidth: Dp): Int = when {
    contentWidth < 288.dp -> 2
    contentWidth < 510.dp -> 3
    contentWidth < 690.dp -> 4
    else -> 5
}

@Composable
internal fun MobileHome(state: TvBoxUiState, actions: TvBoxViewModel) {
    val grid = rememberLazyGridState()
    val focus = rememberReturnFocus()
    var deletion by remember { mutableStateOf<HistoryDeleteRequest?>(null) }
    var deleteFocus by remember { mutableStateOf<HistoryDeleteFocus?>(null) }
    val recent = state.historyItems.continueWatching()
    DeleteHistoryDialog(
        request = deletion,
        onDismiss = {
            deletion?.item?.let { movie ->
                deleteFocus = HistoryDeleteFocus(movie, recent.indexOfFirst { it.historyKey() == movie.historyKey() }
                    .coerceAtLeast(0), waitForRemoval = false)
            }
            deletion = null
        },
        onDelete = { movie ->
            deleteFocus = HistoryDeleteFocus(movie, recent.indexOfFirst { it.historyKey() == movie.historyKey() }.coerceAtLeast(0))
            deletion = null
            actions.deleteHistoryItem(movie)
        },
    )
    val category = state.categories.firstOrNull { it.id == state.selectedParentCategoryId }
    val shelf = when {
        state.isShowingDoubanHot || category?.homeCatalogKind() == HomeCatalogKind.Series -> ImmersiveShelf.Series
        category?.homeCatalogKind() == HomeCatalogKind.Movie -> ImmersiveShelf.Film
        category?.name in ImmersiveShelf.Anime.parentNames -> ImmersiveShelf.Anime
        category?.name in ImmersiveShelf.Variety.parentNames -> ImmersiveShelf.Variety
        category == null -> ImmersiveShelf.All
        else -> null
    }
    val more = if (shelf != null && state.selectedApiLine != null &&
        (shelf == ImmersiveShelf.All || state.categories.immersiveCategories(shelf).allIds.isNotEmpty()) &&
        !state.homeCatalogFilters.isActive && (state.selectedCategoryId == null || shelf != ImmersiveShelf.All)
    ) {
        { actions.openImmersiveCatalog(shelf, state.selectedCategoryId) }
    } else null

    BoxWithConstraints(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        val contentWidth = maxWidth
        Column(Modifier.fillMaxSize()) {
            MobilePageHeading("TVBox") {
                TextButton(onClick = actions::openHistory) {
                    MobileGlyph("M21 12a9 9 0 1 1-18 0 9 9 0 1 1 18 0ZM12 7v5l3 2", TvColors.TextPrimary, 19.dp)
                    Spacer(Modifier.width(5.dp))
                    Text("历史", color = TvColors.TextPrimary)
                }
            }
            MovieGrid(
                state, grid, onMovieClick = { id -> actions.openDetail(id) },
                onDoubanHotClick = actions::openDoubanHotDetail, onLoadMore = actions::loadNextPage,
                onRetryHome = { actions.refreshHome(forceRefresh = true) }, contentWidth = contentWidth, focus = focus,
                onContinue = { actions.resumeHistory(it, TvScreen.Home) },
                onDeleteHistory = { item, held -> deletion = HistoryDeleteRequest(item, held) },
                historyDeleteFocus = deleteFocus, onHistoryFocusRestored = { deleteFocus = null },
                onEmptyHistoryFocus = {}, onMoveToNavigation = {}, onContentFocused = {},
                modifier = Modifier.weight(1f),
                mobileHeader = {
                    Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                        HomeCategoryRows(state, contentWidth, actions::selectDoubanHot, actions::selectParentCategory,
                            actions::selectChildCategory, actions::selectHomeCatalogFilters, mobile = true)
                        if (category == null && !state.homeLoading && state.homeError == null) MobileHero(state, actions)
                    }
                },
                onMobileMore = more,
            )
        }
    }
}

private data class MobileHeroEntry(val key: String, val title: String, val image: String, val movie: Movie? = null)

@Composable
private fun MobileHero(state: TvBoxUiState, actions: TvBoxViewModel) {
    val entries = remember(state.isShowingDoubanHot, state.doubanHotMovies, state.movies) {
        if (state.isShowingDoubanHot) state.doubanHotMovies.asSequence().filter { it.posterUrl.isNotBlank() }
            .distinctBy { it.doubanId }.take(5).map { MobileHeroEntry(it.doubanId, it.title, it.posterUrl) }.toList()
        else state.movies.asSequence().filter { it.posterUrl.isNotBlank() }
            .distinctBy { it.apiLineId to it.id }.take(5)
            .map { MobileHeroEntry("${it.apiLineId}:${it.id}", it.name, it.posterUrl, it) }.toList()
    }
    if (entries.isEmpty()) return
    val pager = rememberPagerState { entries.size }
    Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(TvColors.SurfaceRaised)) {
        HorizontalPager(state = pager, key = { entries[it].key }) { index ->
            val entry = entries[index]
            val image = if (entry.movie == null) rememberDoubanPosterRequest(entry.image) else entry.image
            Box(
                Modifier.fillMaxWidth().heightIn(max = 225.dp).aspectRatio(1.92f)
                    .clickable(role = Role.Button, onClick = {
                        val movie = entry.movie
                        if (movie != null) actions.openDetail(movie.id, movie.apiLineId)
                        else state.doubanHotMovies.firstOrNull { it.doubanId == entry.key }?.let(actions::openDoubanHotDetail)
                    }),
            ) {
                AsyncImage(image, null, Modifier.matchParentSize(), contentScale = ContentScale.Crop, alignment = Alignment.TopCenter)
                Box(Modifier.matchParentSize().background(Brush.verticalGradient(
                    0.25f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.88f),
                )))
                Column(Modifier.align(Alignment.BottomStart).fillMaxWidth(0.8f).padding(14.dp)) {
                    Text(entry.title, color = Color.White, style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text("查看详情 ›", color = Color.White, style = MaterialTheme.typography.labelMedium)
                }
            }
        }
        if (entries.size > 1) Row(
            Modifier.align(Alignment.BottomEnd).padding(14.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            repeat(entries.size) { index ->
                Box(Modifier.size(5.dp).background(if (pager.currentPage == index) TvColors.Accent else Color.White.copy(alpha = 0.55f), CircleShape))
            }
        }
    }
}

@Composable
internal fun MobileMovieTile(movie: Movie, onClick: () -> Unit, modifier: Modifier = Modifier) {
    MobilePosterTile(movie.name, movie.posterUrl,
        listOf(movie.year, movie.remarks.ifBlank { movie.typeName }).filter(String::isNotBlank).joinToString(" · "),
        onClick, modifier)
}

@Composable
internal fun MobilePosterTile(
    title: String, image: Any?, subtitle: String, onClick: () -> Unit,
    modifier: Modifier = Modifier, loading: Boolean = false,
) {
    Column(
        modifier.fillMaxWidth().clip(RoundedCornerShape(9.dp)).clickable(role = Role.Button, onClick = onClick),
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Box(Modifier.fillMaxWidth().aspectRatio(2f / 3f).clip(RoundedCornerShape(9.dp))
            .background(TvColors.SurfaceRaised), contentAlignment = Alignment.Center) {
            if (image == null || image == "") {
                Text("无海报", style = MaterialTheme.typography.labelSmall, color = TvColors.TextSecondary)
            } else AsyncImage(image, null, Modifier.matchParentSize(), contentScale = ContentScale.Crop)
            if (loading) Box(Modifier.matchParentSize().background(Color.Black.copy(alpha = 0.6f)), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(Modifier.size(25.dp), strokeWidth = 2.dp)
            }
        }
        Text(title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (subtitle.isNotBlank()) Text(subtitle, style = MaterialTheme.typography.labelSmall,
            color = TvColors.TextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
internal fun MobileResumeTile(
    item: WatchHistoryItem, open: () -> Unit, delete: (Boolean) -> Unit, modifier: Modifier,
) {
    val progress = if (item.durationMs > 0) "已观看 ${item.progressPercent}%" else "已观看 ${formatPlaybackPosition(item.positionMs)}"
    Box(
        modifier.aspectRatio(1.75f).clip(RoundedCornerShape(10.dp)).background(TvColors.SurfaceRaised)
            .historyDeleteActions(delete)
            .combinedClickable(role = Role.Button, onLongClickLabel = "删除观看记录", onLongClick = { delete(false) }, onClick = open),
    ) {
        if (item.posterUrl.isNotBlank()) AsyncImage(item.posterUrl, null, Modifier.matchParentSize(), contentScale = ContentScale.Crop)
        Box(Modifier.matchParentSize().background(Brush.verticalGradient(0f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.92f))))
        Column(Modifier.align(Alignment.BottomStart).padding(8.dp)) {
            Text(item.movieName, color = Color.White, style = MaterialTheme.typography.titleSmall,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(listOf(item.episodeTitle, progress).filter(String::isNotBlank).joinToString(" · "), color = Color.White,
                style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}
