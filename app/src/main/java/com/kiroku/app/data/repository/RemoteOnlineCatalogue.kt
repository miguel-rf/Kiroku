package com.kiroku.app.data.repository

import com.kiroku.app.core.common.Clock
import com.kiroku.app.core.model.CreditedSeries
import com.kiroku.app.core.model.OfficialSource
import com.kiroku.app.core.model.PublisherCatalogue
import com.kiroku.app.core.model.PublisherProfile
import com.kiroku.app.core.network.MangaUpdatesRemoteDataSource
import com.kiroku.app.data.mapper.toCatalogue
import com.kiroku.app.data.mapper.toCreditedSeries
import com.kiroku.app.data.mapper.toOfficialSources
import com.kiroku.app.data.mapper.toProfile

class RemoteOnlineCatalogue(
    private val remoteDataSource: MangaUpdatesRemoteDataSource,
    clock: Clock,
) : OnlineCatalogue {
    private val sources = RecentResults<Long, List<OfficialSource>>(clock)
    private val authors = RecentResults<Long, List<CreditedSeries>>(clock)
    private val publishers = RecentResults<Long, PublisherProfile>(clock)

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
}
