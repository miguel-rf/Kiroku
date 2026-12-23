package com.kiroku.app.data.repository

import androidx.room.withTransaction
import com.kiroku.app.core.common.Clock
import com.kiroku.app.core.database.FollowedReleaseEntity
import com.kiroku.app.core.database.FollowedSeriesEntity
import com.kiroku.app.core.database.FollowedSeriesRecord
import com.kiroku.app.core.database.KirokuDatabase
import com.kiroku.app.core.model.FollowedSeries
import com.kiroku.app.core.model.SeriesRelease
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class LocalFollowRepository(
    private val database: KirokuDatabase,
    private val releaseChecker: ReleaseChecker,
    private val clock: Clock,
) : FollowRepository {
    private val followDao = database.followDao()

    override val followed: Flow<List<FollowedSeries>> =
        followDao.observeFollowed().map { records ->
            // The sort is stable, so series without anything new stay in title order.
            records
                .map { it.toDomain() }
                .sortedByDescending { it.newReleases.firstOrNull()?.day.orEmpty() }
        }

    override val lastCheckedAtEpochMillis: Flow<Long?> =
        followDao.observeLastCheck().map { check -> check?.checkedAtEpochMillis }

    override fun isFollowed(seriesId: Long): Flow<Boolean> = followDao.observeIsFollowed(seriesId)

    override suspend fun follow(seriesId: Long) {
        database.withTransaction {
            val summary =
                checkNotNull(database.seriesDao().getSummary(seriesId)) {
                    "Only a series that was loaded can be followed"
                }
            followDao.insertFollowed(
                FollowedSeriesEntity(
                    seriesId = summary.seriesId,
                    title = summary.title,
                    coverUrl = summary.imageThumbnailUrl ?: summary.imageOriginalUrl,
                    genres = summary.genres,
                    followedAtEpochMillis = clock.nowEpochMillis(),
                ),
            )
        }
    }

    override suspend fun unfollow(seriesId: Long) {
        followDao.deleteFollowed(seriesId)
    }

    override suspend fun markSeen(seriesId: Long) {
        followDao.markSeen(seriesId)
    }

    override suspend fun markAllSeen() {
        followDao.markAllSeen()
    }

    override suspend fun checkForReleases(maxAgeMillis: Long): Set<Long> = releaseChecker.check(maxAgeMillis)

    private fun FollowedSeriesRecord.toDomain(): FollowedSeries {
        val newestFirst = releases.sortedWith(compareByDescending(FollowedReleaseEntity::releaseDay).thenByDescending { it.releaseId })
        return FollowedSeries(
            id = series.seriesId,
            title = series.title,
            coverUrl = series.coverUrl,
            genres = series.genres,
            newReleases = newestFirst.filterNot { it.isSeen }.map { it.toDomain() },
            latestRelease = newestFirst.firstOrNull()?.toDomain(),
        )
    }

    private fun FollowedReleaseEntity.toDomain(): SeriesRelease = SeriesRelease(
        id = releaseId,
        volume = volume,
        chapter = chapter,
        groups = groupNames,
        day = releaseDay,
    )
}
