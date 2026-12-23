package com.kiroku.app.feature.search

import androidx.paging.PagingData
import androidx.paging.cachedIn
import com.kiroku.app.core.model.Genres
import com.kiroku.app.core.model.SearchSpec
import com.kiroku.app.core.model.SeriesSummary
import com.kiroku.app.data.repository.CatalogueRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.transformLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * The pages of one search. Every search has its own stream, so a new one starts
 * empty instead of briefly showing the rows, error, or "nothing found" state of
 * the search it replaces.
 */
class SearchResultStream(
    val spec: SearchSpec,
    val pages: Flow<PagingData<SeriesSummary>> = flowOf(PagingData.empty()),
)

/**
 * Turns a search that is still being changed into pages of results. Typing and
 * tapping several filters in a row each count as one change, so a burst of
 * either sends a single request.
 */
class SearchSession(
    private val scope: CoroutineScope,
    private val repository: CatalogueRepository,
    initial: SearchSpec,
) {
    // What the user has typed and selected so far.
    private val mutableDraft = MutableStateFlow(initial)

    // What is searched: the draft, once the user pauses or commits to it.
    private val settled = MutableStateFlow(initial.normalized())
    private var settlementJob: Job? = null

    val draft: StateFlow<SearchSpec> = mutableDraft.asStateFlow()

    val current: SearchSpec
        get() = settled.value

    @OptIn(ExperimentalCoroutinesApi::class)
    val results: StateFlow<SearchResultStream> =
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
                scope = scope,
                started = SharingStarted.Lazily,
                initialValue = SearchResultStream(settled.value),
            )

    /** Applies [change] and searches again after a short pause. Returns the changed draft. */
    fun edit(change: (SearchSpec) -> SearchSpec): SearchSpec {
        val updated = change(mutableDraft.value)
        mutableDraft.value = updated
        settlementJob?.cancel()
        if (updated.isSearchable) {
            settlementJob =
                scope.launch {
                    delay(SETTLE_DELAY_MILLIS)
                    settled.value = mutableDraft.value.normalized()
                }
        } else {
            settled.value = updated.normalized()
        }
        return updated
    }

    /** Searches for the draft at once. */
    fun settleNow() {
        settlementJob?.cancel()
        settled.value = mutableDraft.value.normalized()
    }

    fun setIncludesAdult(includesAdult: Boolean) {
        mutableDraft.update { it.withAdult(includesAdult) }
        settled.update { it.withAdult(includesAdult) }
    }

    // A genre that is hidden now must not stay selected.
    private fun SearchSpec.withAdult(includesAdult: Boolean): SearchSpec = copy(
        includesAdult = includesAdult,
        genres = if (includesAdult) genres else genres - Genres.ADULT,
    )

    private companion object {
        // MangaUpdates allows about two searches per second. A shorter pause
        // sent one for nearly every letter of a slow typist.
        const val SETTLE_DELAY_MILLIS = 500L
    }
}

/** Whether [this] draft has changes that [results] do not show yet. */
internal fun SearchSpec.isAheadOf(results: SearchResultStream): Boolean = isSearchable && normalized() != results.spec

internal fun <T> Set<T>.toggle(value: T): Set<T> = if (value in this) this - value else this + value
