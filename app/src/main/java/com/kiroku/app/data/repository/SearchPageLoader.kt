package com.kiroku.app.data.repository

import androidx.room.withTransaction
import com.kiroku.app.core.common.Clock
import com.kiroku.app.core.database.KirokuDatabase
import com.kiroku.app.core.database.SearchQueryEntity
import com.kiroku.app.core.database.SearchRemoteKeyEntity
import com.kiroku.app.core.database.SearchResultEntity
import com.kiroku.app.core.database.SeriesSummaryEntity
import com.kiroku.app.core.model.Genres
import com.kiroku.app.core.model.SearchFilter
import com.kiroku.app.core.model.SearchSpec
import com.kiroku.app.core.model.SeriesTypeFilter
import com.kiroku.app.core.model.contentRestriction
import com.kiroku.app.core.network.MangaUpdatesRemoteDataSource
import com.kiroku.app.core.network.SeriesSearchRequestDto
import com.kiroku.app.core.network.invalidPayload
import com.kiroku.app.data.mapper.genreNames
import com.kiroku.app.data.mapper.hasRequiredIdentity
import com.kiroku.app.data.mapper.toListMark
import com.kiroku.app.data.mapper.toSearchSummaryEntity

/**
 * Loads one page of [spec] and saves it. Result lists and the rows on the
 * Discover page share the saved pages, so opening a full ranking starts with
 * the results that were already on screen.
 */
class SearchPageLoader(
    private val spec: SearchSpec,
    private val database: KirokuDatabase,
    private val remoteDataSource: MangaUpdatesRemoteDataSource,
    private val clock: Clock,
) {
    private val searchDao = database.searchDao()
    private val seriesDao = database.seriesDao()

    /** Returns whether this was the last page. A refresh replaces every saved page. */
    suspend fun load(
        page: Int,
        isRefresh: Boolean,
    ): Boolean {
        val response =
            remoteDataSource.searchSeries(
                SeriesSearchRequestDto(
                    search = spec.normalizedQuery.takeIf(String::isNotEmpty),
                    type = spec.types.typeApiValuesOrNull(),
                    filters = spec.filters.filterApiValuesOrNull(),
                    year = spec.year?.toString(),
                    genre = spec.genres.sorted().takeIf(List<String>::isNotEmpty),
                    category = spec.tags.sorted().takeIf(List<String>::isNotEmpty),
                    pubname = spec.magazine,
                    excludeGenre = Genres.excluded(spec.includesAdult),
                    orderby = spec.orderBy,
                    page = page,
                    perpage = PAGE_SIZE,
                ),
            )
        val responsePage =
            response.page
                ?: invalidPayload("Search response did not include its page number")
        if (responsePage != page) {
            invalidPayload(
                "Search response page " + responsePage +
                    " did not match requested page " + page,
            )
        }
        val responsePageSize =
            response.perPage?.takeIf { it > 0 }
                ?: invalidPayload("Search response did not include a positive page size")
        val totalHits = response.totalHits
        if (totalHits != null && totalHits < 0) {
            invalidPayload("Search response total hit count cannot be negative")
        }
        val responseResults =
            response.results
                ?: invalidPayload("Search response did not include a results array")
        if (responseResults.size > responsePageSize) {
            invalidPayload("Search response contained more records than its page size")
        }

        // One unusable or repeated record must not hide the rest of the page.
        // A page with nothing usable still fails: the contract has changed.
        val usableRecords =
            responseResults
                .mapNotNull { result -> result.record }
                .filter { record -> record.hasRequiredIdentity() }
                .distinctBy { record -> record.seriesId }
        if (usableRecords.isEmpty() && responseResults.isNotEmpty()) {
            invalidPayload("Search response did not contain a usable series record")
        }
        // The request already leaves these genres out. Checking again keeps
        // them out even if the server ever ignores that part of it.
        val records =
            usableRecords.filter { record ->
                contentRestriction(record.genreNames(), spec.includesAdult) == null
            }
        val ids = records.mapNotNull { record -> record.seriesId }
        val marks =
            responseResults.mapNotNull { result ->
                val seriesId = result.record?.seriesId?.takeIf { it in ids }
                seriesId?.let { result.metadata?.userList.toListMark(it) }
            }

        // Paging progress counts what the server sent, not what was kept.
        val firstPosition = (responsePage - FIRST_PAGE) * responsePageSize
        val reachedKnownTotal =
            totalHits != null && firstPosition + responseResults.size >= totalHits
        val endReached =
            responseResults.isEmpty() ||
                reachedKnownTotal ||
                responseResults.size < responsePageSize
        val now = clock.nowEpochMillis()

        database.withTransaction {
            val existingById =
                seriesDao.getSummaries(ids).associateBy(SeriesSummaryEntity::seriesId)
            val summaries =
                records.map { record ->
                    record.toSearchSummaryEntity(
                        cachedAtEpochMillis = now,
                        existing = record.seriesId?.let(existingById::get),
                    )
                }

            // Freshness counts from the refresh. Loading further pages must
            // not make an old first page look new.
            val refreshedAt =
                if (isRefresh) {
                    now
                } else {
                    searchDao.getQuery(spec.cacheKey)?.updatedAtEpochMillis ?: now
                }
            searchDao.insertQuery(
                SearchQueryEntity(
                    cacheKey = spec.cacheKey,
                    query = spec.normalizedQuery,
                    types = spec.types.map(SeriesTypeFilter::apiValue).sorted(),
                    filters = spec.filters.map(SearchFilter::apiValue).sorted(),
                    totalHits = totalHits,
                    updatedAtEpochMillis = refreshedAt,
                ),
            )
            if (isRefresh) {
                searchDao.deleteResults(spec.cacheKey)
                // Only query-to-series mappings are pruned. Shared series
                // summaries stay because details may still reference them.
                searchDao.deleteQueriesOlderThan(
                    olderThanEpochMillis = now - QUERY_RETENTION_MILLIS,
                    excludedCacheKey = spec.cacheKey,
                )
            }
            seriesDao.upsertSummaries(summaries)
            searchDao.insertResults(
                summaries.mapIndexed { index, summary ->
                    SearchResultEntity(
                        cacheKey = spec.cacheKey,
                        seriesId = summary.seriesId,
                        position = firstPosition + index,
                    )
                },
            )
            searchDao.insertRemoteKey(
                SearchRemoteKeyEntity(
                    cacheKey = spec.cacheKey,
                    nextPage = if (endReached) null else responsePage + 1,
                    endOfPaginationReached = endReached,
                    updatedAtEpochMillis = now,
                ),
            )
            database.listMarkDao().replace(ids, marks)
        }
        return endReached
    }

    private fun Set<SeriesTypeFilter>.typeApiValuesOrNull(): List<String>? = map(SeriesTypeFilter::apiValue).sorted().takeIf(List<String>::isNotEmpty)

    private fun Set<SearchFilter>.filterApiValuesOrNull(): List<String>? = map(SearchFilter::apiValue).sorted().takeIf(List<String>::isNotEmpty)

    companion object {
        const val PAGE_SIZE = 25
        const val FIRST_PAGE = 1
        private const val QUERY_RETENTION_MILLIS = 30L * 24L * 60L * 60L * 1_000L
    }
}
