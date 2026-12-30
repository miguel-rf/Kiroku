package com.kiroku.app.data.repository

import com.kiroku.app.core.common.errorOf
import com.kiroku.app.core.model.SeriesSummary
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit

/**
 * Finds the covers and the genres for lists that MangaUpdates sends without them. Every series
 * that is new to this device costs a request, so only rows on the screen ask for theirs, and only
 * a few are looked up at the same time. To be used on the main thread.
 */
class SummaryLookup(
    private val scope: CoroutineScope,
    private val repository: CatalogueRepository,
) {
    private val found = MutableStateFlow<Map<Long, SeriesSummary>>(emptyMap())
    private val requests = Semaphore(REQUESTS_AT_ONCE)

    // Those that were found, those on their way, and those that wait for their turn.
    private val known = mutableSetOf<Long>()
    private val waiting = ArrayDeque<Long>()

    /** What was found so far, by series. */
    val summaries: StateFlow<Map<Long, SeriesSummary>> = found.asStateFlow()

    /** Takes over what is saved on the device already, which costs no request. */
    suspend fun addSaved(seriesIds: Collection<Long>) {
        val saved = repository.savedSummaries(seriesIds.filterNot { it in found.value }).associateBy(SeriesSummary::id)
        known += saved.keys
        found.update { it + saved }
    }

    /** Looks one series up, unless that was done or is about to be. */
    fun request(seriesId: Long) {
        if (!known.add(seriesId)) return
        waiting.addLast(seriesId)
        // Rows that only flew past are left out. They ask again when they come back.
        if (waiting.size > MAX_WAITING) known -= waiting.removeFirst()
        scope.launch {
            requests.withPermit {
                // Whoever scrolls through a long list looks at the rows that came last.
                waiting.removeLastOrNull()?.let { load(it) }
            }
        }
    }

    private suspend fun load(seriesId: Long) {
        val error =
            errorOf {
                val summary = repository.summary(seriesId)
                found.update { it + (seriesId to summary) }
            }
        // The row still has its title, and may ask again.
        if (error != null) known -= seriesId
    }

    private companion object {
        const val REQUESTS_AT_ONCE = 3

        // More than the rows of one screen, also on a large one.
        const val MAX_WAITING = 20
    }
}
