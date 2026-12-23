package com.kiroku.app.feature.search

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.CreationExtras
import androidx.paging.PagingData
import androidx.paging.cachedIn
import com.kiroku.app.core.common.UiError
import com.kiroku.app.core.common.toUiError
import com.kiroku.app.core.model.RecentSearch
import com.kiroku.app.core.model.SearchFilter
import com.kiroku.app.core.model.SearchSort
import com.kiroku.app.core.model.SearchSpec
import com.kiroku.app.core.model.SeriesSummary
import com.kiroku.app.core.model.SeriesTypeFilter
import com.kiroku.app.core.network.NetworkMonitor
import com.kiroku.app.core.settings.SettingsStore
import com.kiroku.app.data.repository.CatalogueRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.transformLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SearchUiState(
    val query: String = "",
    val selectedTypes: Set<SeriesTypeFilter> = emptySet(),
    val selectedFilters: Set<SearchFilter> = emptySet(),
    val sort: SearchSort = SearchSort.DEFAULT,
    val recentSearches: List<RecentSearch> = emptyList(),
    val isOffline: Boolean = false,
    val isAwaitingResults: Boolean = false,
    val error: UiError? = null,
) {
    val canSearch: Boolean
        get() = query.trim().length >= SearchSpec.MIN_QUERY_LENGTH

    val hasActiveFilters: Boolean
        get() = selectedTypes.isNotEmpty() || selectedFilters.isNotEmpty()
}

/**
 * The pages of one search. Every search has its own stream, so a new one starts
 * empty instead of briefly showing the rows, error, or "nothing found" state of
 * the search it replaces.
 */
class SearchResultStream(
    val spec: SearchSpec,
    val pages: Flow<PagingData<SeriesSummary>> = flowOf(PagingData.empty()),
)

class SearchViewModel(
    private val repository: CatalogueRepository,
    networkMonitor: NetworkMonitor,
    settings: SettingsStore,
    private val savedStateHandle: SavedStateHandle,
) : ViewModel() {
    // What the user has typed and selected so far.
    private val draft =
        MutableStateFlow(
            savedStateHandle.restoreSearch().copy(includesAdult = settings.current.value.showAdultTitles),
        )

    // What is searched: the draft, once the user pauses or commits to it.
    private val settled = MutableStateFlow(draft.value.normalized())
    private val error = MutableStateFlow<UiError?>(null)
    private var settlementJob: Job? = null

    /**
     * The text field reads this directly. Typed text has to come back
     * synchronously: returning it through [uiState] would hand it to the field
     * late, and keyboards then drop or reorder characters.
     */
    var queryText by mutableStateOf(draft.value.query)
        private set

    @OptIn(ExperimentalCoroutinesApi::class)
    val searchResults: StateFlow<SearchResultStream> =
        settled
            .transformLatest { spec ->
                if (spec.isSearchable) {
                    // The next search cancels this scope, and with it the pager
                    // and any request the replaced search still has in flight.
                    coroutineScope {
                        emit(SearchResultStream(spec, repository.search(spec).cachedIn(this)))
                    }
                } else {
                    emit(SearchResultStream(spec))
                }
            }.stateIn(
                scope = viewModelScope,
                started = SharingStarted.Lazily,
                initialValue = SearchResultStream(settled.value),
            )

    private val recentSearches =
        repository
            .observeRecentSearches()
            .catch { failure ->
                error.value = failure.toUiError()
                emit(emptyList())
            }

    private val isOnline = networkMonitor.isOnline.catch { emit(true) }

    val uiState: StateFlow<SearchUiState> =
        combine(draft, searchResults, recentSearches, isOnline, error) { draft, results, recent, online, error ->
            draft.toUiState().copy(
                recentSearches = recent,
                isOffline = !online,
                isAwaitingResults = draft.isSearchable && draft.normalized() != results.spec,
                error = error,
            )
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(stopTimeoutMillis = 5_000),
            initialValue = draft.value.toUiState(),
        )

    init {
        viewModelScope.launch {
            settings.current.collect { current ->
                draft.update { it.copy(includesAdult = current.showAdultTitles) }
                settled.update { it.copy(includesAdult = current.showAdultTitles) }
            }
        }
    }

    fun updateQuery(value: String) {
        queryText = value
        updateDraft { it.copy(query = value) }
    }

    fun submitQuery() {
        settleNow()
        rememberSearch(settled.value)
    }

    fun selectRecentSearch(value: String) {
        updateQuery(value)
        submitQuery()
    }

    fun toggleType(type: SeriesTypeFilter) {
        updateDraft { it.copy(types = it.types.toggle(type)) }
    }

    fun toggleFilter(filter: SearchFilter) {
        updateDraft { it.copy(filters = it.filters.toggle(filter)) }
    }

    fun selectSort(sort: SearchSort) {
        updateDraft { it.copy(sort = sort) }
    }

    fun clearFilters() {
        updateDraft { it.copy(types = emptySet(), filters = emptySet()) }
        settleNow()
    }

    /** Opening a result shows that its search is worth remembering. */
    fun onResultOpened() {
        rememberSearch(settled.value)
    }

    fun removeRecentSearch(query: String) {
        launchReportingFailure { repository.removeRecentSearch(query) }
    }

    fun clearRecentSearches() {
        launchReportingFailure { repository.clearRecentSearches() }
    }

    fun dismissError() {
        error.value = null
    }

    // Typing and tapping several filters in a row each count as one change, so
    // a burst of either sends a single request.
    private fun updateDraft(change: (SearchSpec) -> SearchSpec) {
        val updated = change(draft.value)
        draft.value = updated
        savedStateHandle.saveSearch(updated)
        settlementJob?.cancel()
        if (updated.isSearchable) {
            settlementJob =
                viewModelScope.launch {
                    delay(SETTLE_DELAY_MILLIS)
                    settled.value = draft.value.normalized()
                }
        } else {
            settled.value = updated.normalized()
        }
    }

    private fun settleNow() {
        settlementJob?.cancel()
        settled.value = draft.value.normalized()
    }

    // Only searches the user commits to are remembered. Recording every pause
    // in typing filled the short history with fragments such as "on" and "one p".
    private fun rememberSearch(spec: SearchSpec) {
        if (!spec.isSearchable) return
        launchReportingFailure { repository.recordRecentSearch(spec.normalizedQuery) }
    }

    private fun launchReportingFailure(block: suspend () -> Unit) {
        viewModelScope.launch {
            try {
                block()
            } catch (failure: CancellationException) {
                throw failure
            } catch (failure: Throwable) {
                error.value = failure.toUiError()
            }
        }
    }

    private fun <T> Set<T>.toggle(value: T): Set<T> = if (value in this) this - value else this + value

    class Factory(
        private val repository: CatalogueRepository,
        private val networkMonitor: NetworkMonitor,
        private val settings: SettingsStore,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(
            modelClass: Class<T>,
            extras: CreationExtras,
        ): T {
            require(modelClass.isAssignableFrom(SearchViewModel::class.java)) {
                "Unsupported ViewModel type: " + modelClass.name
            }
            return SearchViewModel(
                repository = repository,
                networkMonitor = networkMonitor,
                settings = settings,
                savedStateHandle = extras.createSavedStateHandle(),
            ) as T
        }
    }

    private companion object {
        // MangaUpdates allows about two searches per second. A shorter pause
        // sent one for nearly every letter of a slow typist.
        const val SETTLE_DELAY_MILLIS = 500L
    }
}

private fun SearchSpec.toUiState(): SearchUiState = SearchUiState(
    query = query,
    selectedTypes = types,
    selectedFilters = filters,
    sort = sort,
)

// The search survives the system ending the process in the background. Names
// that a later version no longer knows are ignored.
private fun SavedStateHandle.restoreSearch(): SearchSpec {
    val typeNames = get<ArrayList<String>>(SAVED_TYPES).orEmpty()
    val filterNames = get<ArrayList<String>>(SAVED_FILTERS).orEmpty()
    val sortName = get<String>(SAVED_SORT)
    return SearchSpec(
        query = get<String>(SAVED_QUERY).orEmpty(),
        types = SeriesTypeFilter.entries.filter { it.name in typeNames }.toSet(),
        filters = SearchFilter.entries.filter { it.name in filterNames }.toSet(),
        sort = SearchSort.entries.firstOrNull { it.name == sortName } ?: SearchSort.DEFAULT,
    )
}

private fun SavedStateHandle.saveSearch(spec: SearchSpec) {
    set(SAVED_QUERY, spec.query)
    set(SAVED_TYPES, ArrayList(spec.types.map { it.name }))
    set(SAVED_FILTERS, ArrayList(spec.filters.map { it.name }))
    set(SAVED_SORT, spec.sort.name)
}

private const val SAVED_QUERY = "search.query"
private const val SAVED_TYPES = "search.types"
private const val SAVED_FILTERS = "search.filters"
private const val SAVED_SORT = "search.sort"
