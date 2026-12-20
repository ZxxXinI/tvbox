package com.tvbox.app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.tvbox.app.domain.Category
import com.tvbox.app.domain.HomeCatalogFilters
import com.tvbox.app.domain.HomeCatalogFacets
import com.tvbox.app.domain.HomeCatalogKind
import com.tvbox.app.domain.HomeCatalogOption
import com.tvbox.app.ui.components.tvFocusScale
import com.tvbox.app.ui.theme.TvColors

@Composable
internal fun HomeCatalogFilterRows(
    state: TvBoxUiState,
    kind: HomeCatalogKind,
    children: List<Category>,
    onChild: (Int?) -> Unit,
    onFilters: (HomeCatalogFilters) -> Unit,
) {
    HomeCatalogFilterRows(
        kind = kind, children = children, selectedId = state.selectedCategoryId,
        facets = state.homeCatalogFacets, selected = state.homeCatalogFilters,
        labelWidth = (50 * state.appSettings.fontScale.typographyScale).dp,
        onChild = onChild, onFilters = onFilters,
    )
}

@Composable
internal fun HomeCatalogFilterRows(
    kind: HomeCatalogKind,
    children: List<Category>,
    selectedId: Int?,
    facets: HomeCatalogFacets,
    selected: HomeCatalogFilters,
    labelWidth: Dp,
    onChild: (Int?) -> Unit,
    onFilters: (HomeCatalogFilters) -> Unit,
) {
    if (children.isEmpty() && facets.areas.isEmpty() && facets.genres.isEmpty() && facets.years.isEmpty()) return

    val selectedChild = children.firstOrNull { it.id == selectedId }
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = TvColors.Surface,
        border = BorderStroke(1.dp, TvColors.Border),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            if (kind == HomeCatalogKind.Movie && children.isNotEmpty()) {
                HomeFacetRow("类型", labelWidth, children, selectedChild, Category::id, Category::name) {
                    onChild(it?.id)
                }
            } else if (facets.genres.isNotEmpty()) {
                HomeFacetRow("类型", labelWidth, facets.genres, selected.genre, { it }, { it }) {
                    onFilters(selected.copy(genre = it))
                }
            }
            if (kind == HomeCatalogKind.Series && children.isNotEmpty()) {
                HomeFacetRow("板块", labelWidth, children, selectedChild, Category::id, Category::name) {
                    onChild(it?.id)
                }
            } else if (facets.areas.isNotEmpty()) {
                HomeFacetRow(
                    "板块", labelWidth, facets.areas, facets.areas.firstOrNull { it.value == selected.area },
                    HomeCatalogOption::value, HomeCatalogOption::label,
                ) {
                    onFilters(selected.copy(area = it?.value))
                }
            }
            if (facets.years.isNotEmpty()) {
                HomeFacetRow("年份", labelWidth, facets.years, selected.year, { it }, Int::toString) {
                    onFilters(selected.copy(year = it))
                }
            }
        }
    }
}

@Composable
private fun <T : Any> HomeFacetRow(
    title: String,
    labelWidth: Dp,
    options: List<T>,
    selected: T?,
    key: (T) -> Any,
    label: (T) -> String,
    onSelect: (T?) -> Unit,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = title,
            modifier = Modifier.width(labelWidth),
            style = MaterialTheme.typography.labelLarge,
            color = TvColors.TextSecondary,
        )
        LazyRow(
            modifier = Modifier.weight(1f).focusGroup(),
            contentPadding = PaddingValues(horizontal = 4.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            item(key = "all") {
                HomeFacetChip("全部", selected == null) { onSelect(null) }
            }
            items(options, key = key) { option ->
                HomeFacetChip(label(option), selected == option) { onSelect(option) }
            }
        }
    }
}

@Composable
private fun HomeFacetChip(label: String, selected: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(7.dp)
    Row(
        modifier = Modifier.tvFocusScale(shape, idleBorder = if (selected) TvColors.AccentStrong else TvColors.Border)
            .clip(shape)
            .background(if (selected) TvColors.AccentSoft else TvColors.SurfaceRaised)
            .selectable(selected, role = Role.RadioButton, onClick = onClick)
            .heightIn(min = 34.dp)
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = if (selected) TvColors.Accent else TvColors.TextPrimary,
            maxLines = 1,
        )
    }
}
