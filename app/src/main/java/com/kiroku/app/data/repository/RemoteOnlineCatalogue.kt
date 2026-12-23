package com.kiroku.app.data.repository

import com.kiroku.app.core.common.Clock
import com.kiroku.app.core.model.OfficialSource
import com.kiroku.app.core.network.MangaUpdatesRemoteDataSource
import com.kiroku.app.data.mapper.toOfficialSources

class RemoteOnlineCatalogue(
    private val remoteDataSource: MangaUpdatesRemoteDataSource,
    clock: Clock,
) : OnlineCatalogue {
    private val sources = RecentResults<Long, List<OfficialSource>>(clock)

    override suspend fun officialSources(seriesId: Long): List<OfficialSource> = sources.get(seriesId) {
        remoteDataSource.getSeriesGroups(seriesId).toOfficialSources()
    }
}
