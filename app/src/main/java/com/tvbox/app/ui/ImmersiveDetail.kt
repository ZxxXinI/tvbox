package com.tvbox.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.tvbox.app.domain.Movie
import com.tvbox.app.domain.continueWatching
import com.tvbox.app.ui.components.ErrorState
import com.tvbox.app.ui.components.LoadingState
import com.tvbox.app.ui.theme.TvDimens

@Composable
internal fun ImmersiveDetailScreen(
    state: TvBoxUiState,
    actions: TvBoxViewModel,
) {
    when {
        state.detailLoading -> LoadingState(
            text = "正在加载详情",
            modifier = Modifier.fillMaxSize().background(ImmersiveBackground),
        )
        state.detailError != null -> ErrorState(
            message = state.detailError,
            onRetry = actions::retryCurrent,
            modifier = Modifier.fillMaxSize().background(ImmersiveBackground),
        )
        state.detailMovie == null -> ErrorState(
            message = "影片详情为空",
            onRetry = actions::goBack,
            modifier = Modifier.fillMaxSize().background(ImmersiveBackground),
        )
        else -> key(state.detailMovie.apiLineId, state.detailMovie.id) {
            ImmersiveDetailContent(state, actions, state.detailMovie)
        }
    }
}

@Composable
private fun ImmersiveDetailContent(state: TvBoxUiState, actions: TvBoxViewModel, movie: Movie) {
    val source = movie.playSources.getOrNull(state.selectedSourceIndex)
    val resume = remember(state.historyItems, movie.apiLineId, movie.id) {
        state.historyItems.filter {
            (it.apiLineId == movie.apiLineId && it.movieId == movie.id) ||
                (it.playedApiLineId == movie.apiLineId && it.playedMovieId == movie.id)
        }.continueWatching(limit = 1).firstOrNull()
    }
    val resumeEpisode = resume?.episodeTitle?.trim()?.takeIf { it.startsWith("第") && it.length <= 12 }
    val detailsAvailable = listOf(movie.description, movie.actor, movie.director, movie.area, movie.language)
        .any(String::isNotBlank)
    var expanded by remember(movie.apiLineId, movie.id) { mutableStateOf(false) }
    var restoreExpandFocus by remember { mutableStateOf(false) }
    val expandFocus = remember { FocusRequester() }
    if (expanded) FullMovieDetails(movie) {
        expanded = false
        restoreExpandFocus = true
    }
    LaunchedEffect(restoreExpandFocus) {
        if (restoreExpandFocus) {
            expandFocus.requestPlayerControlFocus()
            restoreExpandFocus = false
        }
    }

    BoxWithConstraints(Modifier.fillMaxSize().background(ImmersiveBackground)) {
        val compact = maxHeight < 420.dp
        val headerHeight = maxHeight * if (compact) 0.56f else 0.64f
        val narrow = maxWidth < 480.dp
        val padding = if (narrow) 14.dp else TvDimens.PageHorizontalPadding
        EpisodeGrid(
            source = source,
            selectedEpisodeIndex = state.selectedEpisodeIndex,
            onEpisode = { actions.openPlayer(state.selectedSourceIndex, it) },
            spacing = 8.dp,
            pagePadding = padding,
            backdrop = { modifier ->
                ImmersiveBackdrop(
                    model = movie.posterUrl.takeIf(String::isNotBlank),
                    modifier = modifier,
                    fadeToBackgroundBy = 0.74f,
                )
            },
        ) {
            Column {
                Column(
                    modifier = Modifier.fillMaxWidth().heightIn(min = headerHeight)
                        .padding(top = if (narrow) 92.dp else 24.dp, bottom = 16.dp),
                    verticalArrangement = Arrangement.Bottom,
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(if (narrow) 1f else 0.54f),
                        verticalArrangement = Arrangement.spacedBy(7.dp),
                    ) {
                        Text(
                            movie.name,
                            color = ImmersiveText,
                            style = if (compact) MaterialTheme.typography.headlineMedium
                                else MaterialTheme.typography.displaySmall,
                            fontWeight = FontWeight.Black,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        val metadata = listOf(movie.typeName, movie.year, movie.area, movie.remarks)
                            .filter(String::isNotBlank).distinct().joinToString(" · ")
                        if (metadata.isNotBlank()) Text(
                            metadata, color = ImmersiveMuted, style = MaterialTheme.typography.labelMedium,
                            maxLines = 1, overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            movie.description.ifBlank { "暂无简介" },
                            color = ImmersiveText, style = MaterialTheme.typography.bodyMedium,
                            maxLines = if (compact) 2 else 3, overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
                            .horizontalScroll(rememberScrollState()).padding(3.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        SettingsActionButton(
                            text = if (resume == null) "立即播放" else resumeEpisode?.let { "继续$it" } ?: "继续观看",
                            enabled = resume != null || source?.episodes?.isNotEmpty() == true,
                            selected = true,
                            onClick = {
                                if (resume == null) actions.openPlayer(state.selectedSourceIndex, state.selectedEpisodeIndex)
                                else actions.resumeHistory(resume, state.detailReturnScreen)
                            },
                        )
                        if (detailsAvailable) SettingsActionButton(
                            "展开全文", { expanded = true }, modifier = Modifier.focusRequester(expandFocus),
                        )
                        SettingsActionButton("返回", { actions.goBack() })
                    }
                }
                Column(
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(7.dp),
                ) {
                    val loading = state.detailTotalSources > 1 && state.detailCompletedSources < state.detailTotalSources
                    Text(
                        if (loading) "播放线路 · ${state.detailCompletedSources}/${state.detailTotalSources}" else "播放线路",
                        color = ImmersiveText, style = MaterialTheme.typography.titleSmall,
                    )
                    PlaySourceTabs(movie, state.selectedSourceIndex, state.selectedEpisodeIndex, state.playbackHealth, actions::selectPlaySource)
                    Text("选集", color = ImmersiveMuted, style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}

