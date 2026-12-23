package com.kiroku.app.feature.search

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Sort
import androidx.compose.material.icons.outlined.ArrowDropDown
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.kiroku.app.R
import com.kiroku.app.core.common.currentYear
import com.kiroku.app.core.model.Genres
import com.kiroku.app.core.model.SearchFilter
import com.kiroku.app.core.model.SearchSort
import com.kiroku.app.core.model.SeriesTypeFilter

/** The choices that narrow or order a list of series. */
data class SeriesFilters(
    val types: Set<SeriesTypeFilter> = emptySet(),
    val filters: Set<SearchFilter> = emptySet(),
    val sort: SearchSort = SearchSort.DEFAULT,
    val genres: Set<String> = emptySet(),
    val year: Int? = null,
    val includesAdult: Boolean = false,
) {
    val isNarrowing: Boolean
        get() = types.isNotEmpty() || filters.isNotEmpty() || genres.isNotEmpty() || year != null
}

class SeriesFilterActions(
    val onTypeToggled: (SeriesTypeFilter) -> Unit,
    val onFilterToggled: (SearchFilter) -> Unit,
    val onSortSelected: (SearchSort) -> Unit,
    val onGenreToggled: (String) -> Unit,
    val onYearSelected: (Int?) -> Unit,
)

@Composable
internal fun SeriesFilterRow(
    filters: SeriesFilters,
    actions: SeriesFilterActions,
    modifier: Modifier = Modifier,
) {
    // Horizontal padding lives inside the row so chips scroll edge to edge
    // instead of being clipped at an inset boundary.
    LazyRow(
        modifier = modifier,
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item(key = "sort") {
            SortChip(selectedSort = filters.sort, onSortSelected = actions.onSortSelected)
        }
        item(key = "genre") {
            GenreChip(
                selectedGenres = filters.genres,
                includesAdult = filters.includesAdult,
                onGenreToggled = actions.onGenreToggled,
            )
        }
        item(key = "year") {
            YearChip(selectedYear = filters.year, onYearSelected = actions.onYearSelected)
        }
        items(SeriesTypeFilter.entries, key = SeriesTypeFilter::name) { type ->
            SearchFilterChip(
                label = stringResource(type.labelRes),
                selected = type in filters.types,
                onClick = { actions.onTypeToggled(type) },
            )
        }
        items(SearchFilter.entries, key = SearchFilter::name) { filter ->
            SearchFilterChip(
                label = stringResource(filter.labelRes),
                selected = filter in filters.filters,
                onClick = { actions.onFilterToggled(filter) },
            )
        }
    }
}

@Composable
private fun SortChip(
    selectedSort: SearchSort,
    onSortSelected: (SearchSort) -> Unit,
) {
    val isSorted = selectedSort != SearchSort.DEFAULT
    MenuChip(
        label =
        if (isSorted) {
            stringResource(R.string.search_sort_selected, stringResource(selectedSort.labelRes))
        } else {
            stringResource(R.string.search_sort)
        },
        selected = isSorted,
        icon = Icons.AutoMirrored.Outlined.Sort,
    ) { closeMenu ->
        SearchSort.entries.forEach { sort ->
            MenuChoice(
                text = stringResource(sort.labelRes),
                isSelected = sort == selectedSort,
                onClick = {
                    closeMenu()
                    onSortSelected(sort)
                },
            )
        }
    }
}

@Composable
private fun GenreChip(
    selectedGenres: Set<String>,
    includesAdult: Boolean,
    onGenreToggled: (String) -> Unit,
) {
    MenuChip(
        label =
        when (selectedGenres.size) {
            0 -> stringResource(R.string.filter_genre)
            1 -> selectedGenres.first()
            else -> pluralStringResource(R.plurals.filter_genres, selectedGenres.size, selectedGenres.size)
        },
        selected = selectedGenres.isNotEmpty(),
    ) {
        // The menu stays open, because several genres can be combined.
        Genres.browsable(includesAdult).forEach { genre ->
            MenuChoice(
                text = genre,
                isSelected = genre in selectedGenres,
                onClick = { onGenreToggled(genre) },
            )
        }
    }
}

@Composable
private fun YearChip(
    selectedYear: Int?,
    onYearSelected: (Int?) -> Unit,
) {
    val years = remember { (currentYear() downTo FIRST_YEAR).toList() }
    MenuChip(
        label = selectedYear?.toString() ?: stringResource(R.string.filter_year),
        selected = selectedYear != null,
    ) { closeMenu ->
        MenuChoice(
            text = stringResource(R.string.filter_year_any),
            isSelected = selectedYear == null,
            onClick = {
                closeMenu()
                onYearSelected(null)
            },
        )
        years.forEach { year ->
            MenuChoice(
                text = year.toString(),
                isSelected = year == selectedYear,
                onClick = {
                    closeMenu()
                    onYearSelected(year)
                },
            )
        }
    }
}

/** A chip that opens a menu. The box anchors the menu to the chip. */
@Composable
private fun MenuChip(
    label: String,
    selected: Boolean,
    icon: ImageVector? = null,
    menu: @Composable (closeMenu: () -> Unit) -> Unit,
) {
    var isMenuOpen by remember { mutableStateOf(false) }
    Box {
        FilterChip(
            selected = selected,
            onClick = { isMenuOpen = true },
            label = { Text(label) },
            leadingIcon = icon?.let { { ChipIcon(it) } },
            trailingIcon = { ChipIcon(Icons.Outlined.ArrowDropDown) },
        )
        DropdownMenu(
            expanded = isMenuOpen,
            onDismissRequest = { isMenuOpen = false },
        ) {
            menu { isMenuOpen = false }
        }
    }
}

@Composable
private fun MenuChoice(
    text: String,
    isSelected: Boolean,
    onClick: () -> Unit,
) {
    DropdownMenuItem(
        text = { Text(text) },
        onClick = onClick,
        modifier = Modifier.semantics { selected = isSelected },
        trailingIcon = {
            if (isSelected) {
                Icon(imageVector = Icons.Outlined.Check, contentDescription = null)
            }
        },
    )
}

@Composable
private fun SearchFilterChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label) },
        leadingIcon =
        if (selected) {
            { ChipIcon(Icons.Outlined.Check) }
        } else {
            null
        },
    )
}

@Composable
private fun ChipIcon(icon: ImageVector) {
    Icon(
        imageVector = icon,
        contentDescription = null,
        modifier = Modifier.size(FilterChipDefaults.IconSize),
    )
}

private val SeriesTypeFilter.labelRes: Int
    get() =
        when (this) {
            SeriesTypeFilter.MANGA -> R.string.series_type_manga
            SeriesTypeFilter.MANHWA -> R.string.series_type_manhwa
            SeriesTypeFilter.MANHUA -> R.string.series_type_manhua
            SeriesTypeFilter.NOVEL -> R.string.series_type_novel
        }

private val SearchFilter.labelRes: Int
    get() =
        when (this) {
            SearchFilter.COMPLETED -> R.string.filter_completed
            SearchFilter.SOME_RELEASES -> R.string.filter_some_releases
            SearchFilter.SCANLATED -> R.string.filter_scanlated
        }

private val SearchSort.labelRes: Int
    get() =
        when (this) {
            SearchSort.DEFAULT -> R.string.search_sort_default
            SearchSort.RATING -> R.string.search_sort_rating
            SearchSort.TITLE -> R.string.search_sort_title
            SearchSort.YEAR -> R.string.search_sort_year
            SearchSort.DATE_ADDED -> R.string.search_sort_date_added
        }

private const val FIRST_YEAR = 1970
