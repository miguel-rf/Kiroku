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

    fun observeSeries(seriesId: Long): Flow<SeriesDetails?>

    /** Whether full details were cached recently enough to show without asking the API again. */
    suspend fun hasFreshSeries(seriesId: Long): Boolean

    suspend fun refreshSeries(seriesId: Long)
}
