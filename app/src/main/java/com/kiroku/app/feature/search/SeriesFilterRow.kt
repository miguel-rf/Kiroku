package com.kiroku.app.feature.search

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.kiroku.app.R
import com.kiroku.app.core.common.currentYear
import com.kiroku.app.core.designsystem.ChoiceMenu
import com.kiroku.app.core.designsystem.MenuChoice
import com.kiroku.app.core.designsystem.OpeningChip
import com.kiroku.app.core.designsystem.PAGE_PADDING
import com.kiroku.app.core.designsystem.ToggleChip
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
    val onTypeToggled: (SeriesTypeFilter) -> Unit = {},
    val onFilterToggled: (SearchFilter) -> Unit = {},
    val onSortSelected: (SearchSort) -> Unit = {},
    val onGenreToggled: (String) -> Unit = {},
    val onYearSelected: (Int?) -> Unit = {},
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
        contentPadding = PaddingValues(horizontal = PAGE_PADDING),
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
            ToggleChip(
                label = stringResource(type.labelRes),
                selected = type in filters.types,
                onClick = { actions.onTypeToggled(type) },
            )
        }
        items(SearchFilter.entries, key = SearchFilter::name) { filter ->
            ToggleChip(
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
    var isMenuOpen by remember { mutableStateOf(false) }
    val isSorted = selectedSort != SearchSort.DEFAULT
    // The box anchors the menu to the chip.
    Box {
        OpeningChip(
            label =
            if (isSorted) {
                stringResource(R.string.search_sort_selected, stringResource(selectedSort.labelRes))
            } else {
                stringResource(R.string.search_sort)
            },
            selected = isSorted,
            onClick = { isMenuOpen = true },
            iconRes = R.drawable.ic_sort,
        )
        ChoiceMenu(
            isOpen = isMenuOpen,
            choices =
            SearchSort.entries.map { sort ->
                MenuChoice(
                    text = stringResource(sort.labelRes),
                    isSelected = sort == selectedSort,
                    onSelected = { onSortSelected(sort) },
                )
            },
            onClose = { isMenuOpen = false },
        )
    }
}

@Composable
private fun GenreChip(
    selectedGenres: Set<String>,
    includesAdult: Boolean,
    onGenreToggled: (String) -> Unit,
) {
    var isSheetOpen by rememberSaveable { mutableStateOf(false) }
    OpeningChip(
        label =
        when (selectedGenres.size) {
            0 -> stringResource(R.string.filter_genre)
            1 -> selectedGenres.first()
            else -> pluralStringResource(R.plurals.filter_genres, selectedGenres.size, selectedGenres.size)
        },
        selected = selectedGenres.isNotEmpty(),
        onClick = { isSheetOpen = true },
    )
    if (isSheetOpen) {
        GenreSheet(
            selectedGenres = selectedGenres,
            includesAdult = includesAdult,
            onGenreToggled = onGenreToggled,
            onClosed = { isSheetOpen = false },
        )
    }
}

@Composable
private fun YearChip(
    selectedYear: Int?,
    onYearSelected: (Int?) -> Unit,
) {
    var isMenuOpen by remember { mutableStateOf(false) }
    val anyYear = stringResource(R.string.filter_year_any)
    val years = remember { listOf<Int?>(null) + (currentYear() downTo FIRST_YEAR) }
    Box {
        OpeningChip(
            label = selectedYear?.toString() ?: stringResource(R.string.filter_year),
            selected = selectedYear != null,
            onClick = { isMenuOpen = true },
        )
        ChoiceMenu(
            isOpen = isMenuOpen,
            choices =
            years.map { year ->
                MenuChoice(
                    text = year?.toString() ?: anyYear,
                    isSelected = year == selectedYear,
                    onSelected = { onYearSelected(year) },
                )
            },
            onClose = { isMenuOpen = false },
        )
    }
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
