package com.tvbox.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tvbox.app.domain.ApiLine
import com.tvbox.app.domain.HomeCatalogFacets
import com.tvbox.app.domain.HomeCatalogFilters
import com.tvbox.app.domain.Movie
import com.tvbox.app.ui.theme.TvDimens
import kotlinx.coroutines.flow.first

internal data class ImmersiveCatalogState(
    val sessionId: Long,
    val source: ApiLine,
    val shelf: ImmersiveShelf,
    val categories: ImmersiveShelfCategories,
    val selectedId: Int?,
    val filters: HomeCatalogFilters = HomeCatalogFilters(),
    val facets: HomeCatalogFacets = HomeCatalogFacets(),
    val movies: List<Movie> = emptyList(),
    val nextPage: Int? = 1,
    val loading: Boolean = false,
    val error: String? = null,
)

@Composable
internal fun ImmersiveCatalogScreen(state: TvBoxUiState, actions: TvBoxViewModel) {
    val catalog by actions.immersiveCatalog.collectAsStateWithLifecycle()
    val current = catalog ?: return
    key(current.sessionId) {
        ImmersiveCatalogContent(current, state, actions)
    }
}

@Composable
private fun ImmersiveCatalogContent(catalog: ImmersiveCatalogState, state: TvBoxUiState, actions: TvBoxViewModel) {
    val grid = rememberLazyGridState()
    val focus = rememberReturnFocus()
    val backFocus = remember { FocusRequester() }
    val cards = remember(catalog.movies) { catalog.movies.map(Movie::immersiveCard) }
    val focusItems = remember(cards) { cards.mapIndexed { index, card -> card.key to index + 1 } }
    val restorePoster = remember { focus.lastKey != null }
    if (restorePoster) {
        RestoreGridFocus(focus, grid, focusItems)
    } else {
        LaunchedEffect(Unit) { backFocus.requestPlayerControlFocus() }
    }

    BoxWithConstraints(Modifier.fillMaxSize().background(ImmersiveBackground)) {
        val columns = immersiveColumns(maxWidth)
        LaunchedEffect(catalog.nextPage, catalog.loading, catalog.error, cards.size, columns) {
            if (catalog.nextPage == null || catalog.loading || catalog.error != null || cards.isEmpty()) {
                return@LaunchedEffect
            }
            val nearEnd = (cards.size - columns).coerceAtLeast(1)
            snapshotFlow { grid.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: -1 }
                .first { it >= nearEnd }
            actions.loadImmersiveCatalog()
        }

        LazyVerticalGrid(
            columns = GridCells.Fixed(columns),
            state = grid,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = TvDimens.PageHorizontalPadding, vertical = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item(key = "catalog-filters", span = { GridItemSpan(maxLineSpan) }) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = catalog.shelf.catalogTitle, color = ImmersiveText,
                            style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Black,
                        )
                        SettingsActionButton("返回首页", { actions.goBack() }, modifier = Modifier.focusRequester(backFocus))
                    }
                    HomeCatalogFilterRows(
                        kind = catalog.shelf.facetKind,
                        children = catalog.categories.tabs,
                        selectedId = catalog.selectedId,
                        facets = catalog.facets,
                        selected = catalog.filters,
                        labelWidth = (50 * state.appSettings.fontScale.typographyScale).dp,
                        onChild = { if (it != catalog.selectedId) actions.selectImmersiveCatalogType(it) },
                        onFilters = { if (it != catalog.filters) actions.selectImmersiveCatalogFilters(it) },
                    )
                }
            }
            itemsIndexed(cards, key = { _, item -> item.key }) { index, card ->
                ImmersivePosterCard(
                    item = card,
                    modifier = focus.modifier(card.key, index + 1),
                    resolving = false,
                    showSubtitle = true,
                    onOpen = {
                        val movie = catalog.movies[index]
                        focus.mark(card.key, index + 1)
                        actions.openDetail(movie.id, movie.apiLineId)
                    },
                )
            }
            if (catalog.loading || catalog.error != null || cards.isEmpty()) {
                item(key = "catalog-status", span = { GridItemSpan(maxLineSpan) }) {
                    Row(
                        Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = when {
                                catalog.error != null -> "片单加载失败"
                                catalog.loading && cards.isNotEmpty() -> "正在加载更多…"
                                catalog.loading -> "正在加载…"
                                else -> "暂无符合条件的影片"
                            },
                            color = ImmersiveMuted, style = MaterialTheme.typography.bodyMedium,
                        )
                        if (catalog.error != null) SettingsActionButton("重试", { actions.loadImmersiveCatalog() })
                    }
                }
            }
        }
    }
}
