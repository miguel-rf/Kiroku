package com.kiroku.app.data.repository

import androidx.paging.ExperimentalPagingApi
import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.PagingData
import androidx.paging.map
import androidx.room.withTransaction
import com.kiroku.app.core.common.Clock
import com.kiroku.app.core.database.FollowedSeriesUpdate
import com.kiroku.app.core.database.KirokuDatabase
import com.kiroku.app.core.database.MAX_QUERY_VALUES
import com.kiroku.app.core.database.RecentSearchEntity
import com.kiroku.app.core.database.SeriesSummaryEntity
import com.kiroku.app.core.model.RecentSearch
import com.kiroku.app.core.model.SearchSpec
import com.kiroku.app.core.model.SeriesDetails
import com.kiroku.app.core.model.SeriesSummary
import com.kiroku.app.core.network.MangaUpdatesRemoteDataSource
import com.kiroku.app.core.network.invalidPayload
import com.kiroku.app.data.mapper.toDomain
import com.kiroku.app.data.mapper.toMappedDetail
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import java.util.Locale

class OfflineFirstCatalogueRepository(
    private val database: KirokuDatabase,
    private val remoteDataSource: MangaUpdatesRemoteDataSource,
    private val clock: Clock,
    // Emits again whenever somebody else is signed in, or nobody any more.
    private val memberChanges: Flow<*> = flowOf(Unit),
) : CatalogueRepository {
    private val searchDao = database.searchDao()
    private val seriesDao = database.seriesDao()

    @OptIn(ExperimentalCoroutinesApi::class)
    override fun search(spec: SearchSpec): Flow<PagingData<SeriesSummary>> {
        require(spec.isSearchable) { "A searchable specification is required" }
        // A search also says what is on the lists of the member who asks, so another one asks again.
        return memberChanges
            .flatMapLatest { searchPager(spec).flow }
            .map { pagingData -> pagingData.map { entity -> entity.toDomain() } }
    }

    @OptIn(ExperimentalPagingApi::class)
    private fun searchPager(spec: SearchSpec): Pager<Int, SeriesSummaryEntity> = Pager(
        config =
        PagingConfig(
            pageSize = SeriesSearchRemoteMediator.NETWORK_PAGE_SIZE,
            initialLoadSize = SeriesSearchRemoteMediator.NETWORK_PAGE_SIZE,
            prefetchDistance = 5,
            enablePlaceholders = false,
            maxSize = 200,
        ),
        remoteMediator =
        SeriesSearchRemoteMediator(
            spec = spec,
            database = database,
            remoteDataSource = remoteDataSource,
            clock = clock,
        ),
        pagingSourceFactory = { searchDao.pagingSource(spec.cacheKey) },
    )

    override fun observeTopResults(
        spec: SearchSpec,
        limit: Int,
    ): Flow<List<SeriesSummary>> = searchDao.observeFirstResults(spec.cacheKey, limit).map { series ->
        series.map { it.toDomain() }
    }

    override suspend fun refreshTopResults(
        spec: SearchSpec,
        force: Boolean,
    ) {
        require(spec.isSearchable) { "A searchable specification is required" }
        if (!force && hasRecentResults(spec)) return
        SearchPageLoader(spec, database, remoteDataSource, clock)
            .load(page = SearchPageLoader.FIRST_PAGE, isRefresh = true)
    }

    private suspend fun hasRecentResults(spec: SearchSpec): Boolean {
        val loadedAt = searchDao.getQuery(spec.cacheKey)?.updatedAtEpochMillis ?: return false
        return clock.nowEpochMillis() - loadedAt in 0..CHART_FRESHNESS_MILLIS
    }

    override suspend fun suggestTags(prefix: String): List<String> = remoteDataSource
        .findCategories(prefix.trim())
        .mapNotNull { it.category?.trim()?.takeIf(String::isNotEmpty) }
        .distinct()

    override fun observeRecentSearches(): Flow<List<RecentSearch>> = searchDao.observeRecentSearches(RECENT_SEARCH_LIMIT).map { searches ->
        searches.map { it.toDomain() }
    }

    override suspend fun recordRecentSearch(query: String) {
        val displayQuery = query.trim()
        if (displayQuery.length < SearchSpec.MIN_QUERY_LENGTH) return

        database.withTransaction {
            searchDao.insertRecentSearch(
                RecentSearchEntity(
                    normalizedQuery = displayQuery.toRecentSearchKey(),
                    displayQuery = displayQuery,
                    searchedAtEpochMillis = clock.nowEpochMillis(),
                ),
            )
            searchDao.trimRecentSearches(RECENT_SEARCH_LIMIT)
        }
    }

    override suspend fun removeRecentSearch(query: String) {
        searchDao.deleteRecentSearch(query.toRecentSearchKey())
    }

    override suspend fun clearRecentSearches() {
        searchDao.clearRecentSearches()
    }

    override suspend fun summary(seriesId: Long): SeriesSummary {
        val saved =
            seriesDao.getSummary(seriesId) ?: run {
                refreshSeries(seriesId)
                checkNotNull(seriesDao.getSummary(seriesId)) { "A series is missing right after it was saved" }
            }
        return saved.toDomain()
    }

    override suspend fun savedSummaries(seriesIds: Collection<Long>): List<SeriesSummary> = seriesIds
        .distinct()
        .chunked(MAX_QUERY_VALUES)
        .flatMap { seriesDao.getSummaries(it) }
        .map { it.toDomain() }

    override fun observeSeries(seriesId: Long): Flow<SeriesDetails?> {
        require(seriesId > 0L) { "A positive series ID is required" }
        return seriesDao.observeDetail(seriesId).map { record -> record?.toDomain() }
    }

    override suspend fun hasFreshSeries(seriesId: Long): Boolean {
        val cachedAt = seriesDao.getDetailCachedAt(seriesId) ?: return false
        val ageMillis = clock.nowEpochMillis() - cachedAt
        return ageMillis in 0..DETAIL_FRESHNESS_MILLIS
    }

    override suspend fun refreshSeries(seriesId: Long) {
        require(seriesId > 0L) { "A positive series ID is required" }
        val mapped =
            remoteDataSource
                .getSeries(seriesId)
                .toMappedDetail(cachedAtEpochMillis = clock.nowEpochMillis())
        if (mapped.summary.seriesId != seriesId) {
            invalidPayload(
                "Series detail ID " + mapped.summary.seriesId +
                    " did not match requested ID " + seriesId,
            )
        }

        database.withTransaction {
            seriesDao.upsertSummary(mapped.summary)
            seriesDao.insertDetail(mapped.detail)
            seriesDao.deleteAlternativeTitles(seriesId)
            seriesDao.deleteCategories(seriesId)
            seriesDao.deleteContributors(seriesId)
            seriesDao.deletePublishers(seriesId)
            seriesDao.deleteRelations(seriesId)
            seriesDao.deleteRecommendations(seriesId)
            if (mapped.alternativeTitles.isNotEmpty()) {
                seriesDao.insertAlternativeTitles(mapped.alternativeTitles)
            }
            if (mapped.categories.isNotEmpty()) {
                seriesDao.insertCategories(mapped.categories)
            }
            if (mapped.contributors.isNotEmpty()) {
                seriesDao.insertContributors(mapped.contributors)
            }
            if (mapped.publishers.isNotEmpty()) {
                seriesDao.insertPublishers(mapped.publishers)
            }
            if (mapped.relations.isNotEmpty()) {
                seriesDao.insertRelations(mapped.relations)
            }
            if (mapped.recommendations.isNotEmpty()) {
                seriesDao.insertRecommendations(mapped.recommendations)
            }
            database.followDao().updateFollowed(
                FollowedSeriesUpdate(
                    seriesId = seriesId,
                    title = mapped.summary.title,
                    coverUrl = mapped.summary.imageThumbnailUrl ?: mapped.summary.imageOriginalUrl,
                    genres = mapped.summary.genres,
                ),
            )
        }
    }

    private fun String.toRecentSearchKey(): String = trim().lowercase(Locale.ROOT)

    private companion object {
        const val RECENT_SEARCH_LIMIT = 8
        const val DETAIL_FRESHNESS_MILLIS = 60L * 60L * 1_000L

        // Rankings barely move within a day.
        const val CHART_FRESHNESS_MILLIS = 6L * 60L * 60L * 1_000L
    }
}
