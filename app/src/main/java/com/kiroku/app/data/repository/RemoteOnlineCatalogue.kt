package com.kiroku.app.data.repository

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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext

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
        val answer = remoteDataSource.getPublisherSeries(publisherId)
        // Sorting out thousands of titles would hold up the screen.
        withContext(Dispatchers.Default) { answer.toCatalogue() }
    }

    override fun releaseHistory(seriesId: Long): Flow<PagingData<SeriesRelease>> = remotePages(key = SeriesRelease::id) { page ->
        val response =
            remoteDataSource.searchReleases(
                ReleaseSearchRequestDto(search = seriesId.toString(), page = page, perpage = REMOTE_PAGE_SIZE),
            )
        val results = response.results ?: invalidPayload("Release history did not include a results array")
        RemotePage(
            items = results.mapNotNull { it.toSeriesRelease(seriesId) },
            page = page,
            received = results.size,
            totalHits = response.totalHits,
        )
    }

    override fun reviews(seriesId: Long): Flow<PagingData<Review>> = remotePages(key = Review::id) { page ->
        val response =
            remoteDataSource.searchReviews(
                ReviewSearchRequestDto(seriesId = seriesId, page = page, perpage = REMOTE_PAGE_SIZE),
            )
        val results = response.results ?: invalidPayload("Review list did not include a results array")
        RemotePage(
            items = results.mapNotNull { it.record?.toReview() },
            page = page,
            received = results.size,
            totalHits = response.totalHits,
        )
    }

    override suspend fun reviewText(reviewId: Long): String = reviewTexts.get(reviewId) {
        remoteDataSource.getReview(reviewId).toPlainText()
    }

    override suspend fun scoreVotes(seriesId: Long): List<ScoreVotes> = votes.get(seriesId) {
        remoteDataSource.getScoreVotes(seriesId).toScoreVotes()
    }
}
