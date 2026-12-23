package com.kiroku.app.feature.browse

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kiroku.app.core.model.SearchFilter
import com.kiroku.app.core.model.SearchSort
import com.kiroku.app.core.model.SearchSpec
import com.kiroku.app.core.model.SeriesTypeFilter
import com.kiroku.app.core.network.NetworkMonitor
import com.kiroku.app.core.settings.SettingsStore
import com.kiroku.app.data.repository.CatalogueRepository
import com.kiroku.app.feature.search.SearchResultStream
import com.kiroku.app.feature.search.SearchSession
import com.kiroku.app.feature.search.SeriesFilters
import com.kiroku.app.feature.search.isAheadOf
import com.kiroku.app.feature.search.toggle
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class BrowseUiState(
    val filters: SeriesFilters = SeriesFilters(),
    val hasExtraFilters: Boolean = false,
    val isOffline: Boolean = false,
    val isAwaitingResults: Boolean = false,
)

/** A list opened from a ranking, genre, tag, or year. [start] says which one. */
class BrowseViewModel(
    private val start: SearchSpec,
    repository: CatalogueRepository,
    networkMonitor: NetworkMonitor,
    settings: SettingsStore,
) : ViewModel() {
    private val session =
        SearchSession(
            scope = viewModelScope,
            repository = repository,
            initial = start.copy(includesAdult = settings.current.value.showAdultTitles),
        )

    val results: StateFlow<SearchResultStream> = session.results

    val uiState: StateFlow<BrowseUiState> =
        combine(session.draft, results, networkMonitor.isOnline.catch { emit(true) }) { draft, results, online ->
            draft.toUiState().copy(
                isOffline = !online,
                isAwaitingResults = draft.isAheadOf(results),
            )
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(stopTimeoutMillis = 5_000),
            initialValue = session.draft.value.toUiState(),
        )

    init {
        viewModelScope.launch {
            settings.current.collect { current -> session.setIncludesAdult(current.showAdultTitles) }
        }
    }

    fun toggleType(type: SeriesTypeFilter) {
        session.edit { it.copy(types = it.types.toggle(type)) }
    }

    fun toggleFilter(filter: SearchFilter) {
        session.edit { it.copy(filters = it.filters.toggle(filter)) }
    }

    fun toggleGenre(genre: String) {
        session.edit { it.copy(genres = it.genres.toggle(genre)) }
    }

    fun selectYear(year: Int?) {
        session.edit { it.copy(year = year) }
    }

    fun selectSort(sort: SearchSort) {
        session.edit { it.copy(sort = sort) }
    }

    /** Goes back to what the list was opened with. */
    fun clearFilters() {
        session.edit { start.copy(includesAdult = it.includesAdult, sort = it.sort) }
        session.settleNow()
    }

    private fun SearchSpec.toUiState(): BrowseUiState = BrowseUiState(
        filters =
        SeriesFilters(
            types = types,
            filters = filters,
            sort = sort,
            genres = genres,
            year = year,
            includesAdult = includesAdult,
        ),
        hasExtraFilters = copy(includesAdult = start.includesAdult, sort = start.sort) != start,
    )
}
