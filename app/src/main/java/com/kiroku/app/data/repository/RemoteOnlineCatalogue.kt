package com.kiroku.app.data.repository

import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.PagingData
import com.kiroku.app.core.common.Clock
import com.kiroku.app.core.model.CreditedSeries
import com.kiroku.app.core.model.OfficialSource
import com.kiroku.app.core.model.PublisherCatalogue
import com.kiroku.app.core.model.PublisherProfile
import com.kiroku.app.core.model.Review
import com.kiroku.app.core.model.ScoreVotes
import com.kiroku.app.core.model.SeriesRelease
import com.kiroku.app.core.network.MangaUpdatesRemoteDataSource
import com.kiroku.app.core.network.ReleaseSearchRequestDto
import com.kiroku.app.core.network.ReviewSearchRequestDto
import com.kiroku.app.core.network.invalidPayload
import com.kiroku.app.data.mapper.toCatalogue
import com.kiroku.app.data.mapper.toCreditedSeries
import com.kiroku.app.data.mapper.toOfficialSources
import com.kiroku.app.data.mapper.toPlainText
import com.kiroku.app.data.mapper.toProfile
import com.kiroku.app.data.mapper.toReview
import com.kiroku.app.data.mapper.toScoreVotes
import com.kiroku.app.data.mapper.toSeriesRelease
import kotlinx.coroutines.flow.Flow

class RemoteOnlineCatalogue(
    private val remoteDataSource: MangaUpdatesRemoteDataSource,
    clock: Clock,
) : OnlineCatalogue {
    private val sources = RecentResults<Long, List<OfficialSource>>(clock)
    private val authors = RecentResults<Long, List<CreditedSeries>>(clock)
    private val publishers = RecentResults<Long, PublisherProfile>(clock)
    private val reviewTexts = RecentResults<Long, String>(clock)
    private val votes = RecentResults<Long, List<ScoreVotes>>(clock)

    // These can hold thousands of titles each.
    private val publisherCatalogues = RecentResults<Long, PublisherCatalogue>(clock, maxEntries = 2)

    override suspend fun officialSources(seriesId: Long): List<OfficialSource> = sources.get(seriesId) {
        remoteDataSource.getSeriesGroups(seriesId).toOfficialSources()
    }

    override suspend fun seriesByAuthor(authorId: Long): List<CreditedSeries> = authors.get(authorId) {
        remoteDataSource.getAuthorSeries(authorId).series.toCreditedSeries()
    }

    override suspend fun publisher(publisherId: Long): PublisherProfile = publishers.get(publisherId) {
        remoteDataSource.getPublisher(publisherId).toProfile()
    }

    override suspend fun publisherCatalogue(publisherId: Long): PublisherCatalogue = publisherCatalogues.get(publisherId) {
        remoteDataSource.getPublisherSeries(publisherId).toCatalogue()
    }

    override fun releaseHistory(seriesId: Long): Flow<PagingData<SeriesRelease>> = pages { page ->
        val response =
            remoteDataSource.searchReleases(
                ReleaseSearchRequestDto(search = seriesId.toString(), page = page, perpage = PAGE_SIZE),
            )
        val results = response.results ?: invalidPayload("Release history did not include a results array")
        RemotePage(
            items = results.mapNotNull { it.toSeriesRelease(seriesId) },
            isLast = isLastPage(page, results.size, response.totalHits),
        )
    }

    override fun reviews(seriesId: Long): Flow<PagingData<Review>> = pages { page ->
        val response =
            remoteDataSource.searchReviews(
                ReviewSearchRequestDto(seriesId = seriesId, page = page, perpage = PAGE_SIZE),
            )
        val results = response.results ?: invalidPayload("Review list did not include a results array")
        RemotePage(
            items = results.mapNotNull { it.record?.toReview() },
            isLast = isLastPage(page, results.size, response.totalHits),
        )
    }

    override suspend fun reviewText(reviewId: Long): String = reviewTexts.get(reviewId) {
        remoteDataSource.getReview(reviewId).toPlainText()
    }

    override suspend fun scoreVotes(seriesId: Long): List<ScoreVotes> = votes.get(seriesId) {
        remoteDataSource.getScoreVotes(seriesId).toScoreVotes()
    }

    private fun <T : Any> pages(loadPage: suspend (page: Int) -> RemotePage<T>): Flow<PagingData<T>> = Pager(
        config =
        PagingConfig(
            pageSize = PAGE_SIZE,
            initialLoadSize = PAGE_SIZE,
            prefetchDistance = 5,
            enablePlaceholders = false,
        ),
        pagingSourceFactory = { RemotePagingSource(loadPage) },
    ).flow

    private fun isLastPage(
        page: Int,
        size: Int,
        totalHits: Int?,
    ): Boolean = size < PAGE_SIZE || (totalHits != null && page * PAGE_SIZE >= totalHits)

    private companion object {
        const val PAGE_SIZE = 25
    }
}
