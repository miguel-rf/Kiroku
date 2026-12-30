package com.kiroku.app.data.repository

import androidx.paging.PagingData
import com.kiroku.app.core.model.RecentSearch
import com.kiroku.app.core.model.SearchSpec
import com.kiroku.app.core.model.SeriesDetails
import com.kiroku.app.core.model.SeriesSummary
import kotlinx.coroutines.flow.Flow

interface CatalogueRepository {
    fun search(spec: SearchSpec): Flow<PagingData<SeriesSummary>>

    /** The first saved results of [spec], in order. Empty until they were loaded once. */
    fun observeTopResults(
        spec: SearchSpec,
        limit: Int,
    ): Flow<List<SeriesSummary>>

    /** Loads the first results of [spec] again, unless the saved ones are recent or [force] is set. */
    suspend fun refreshTopResults(
        spec: SearchSpec,
        force: Boolean,
    )

    /** Tag names that start with [prefix]. */
    suspend fun suggestTags(prefix: String): List<String>

    fun observeRecentSearches(): Flow<List<RecentSearch>>

    suspend fun recordRecentSearch(query: String)

    suspend fun removeRecentSearch(query: String)

    suspend fun clearRecentSearches()

    /**
     * The basic facts about a series, such as its cover and its genres. Saved ones will do
     * however old they are, so only a series that was never seen here costs a request.
     */
    suspend fun summary(seriesId: Long): SeriesSummary

    /** What is saved about [seriesIds]. Series that were never seen here are left out, so this costs no request. */
    suspend fun savedSummaries(seriesIds: Collection<Long>): List<SeriesSummary>

    fun observeSeries(seriesId: Long): Flow<SeriesDetails?>

    /** Whether full details were cached recently enough to show without asking the API again. */
    suspend fun hasFreshSeries(seriesId: Long): Boolean

    suspend fun refreshSeries(seriesId: Long)
}
