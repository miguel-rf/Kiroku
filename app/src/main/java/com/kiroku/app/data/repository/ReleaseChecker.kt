package com.kiroku.app.data.repository

import androidx.room.withTransaction
import com.kiroku.app.core.common.Clock
import com.kiroku.app.core.common.isReleaseDay
import com.kiroku.app.core.common.releaseDayAt
import com.kiroku.app.core.database.FollowedReleaseEntity
import com.kiroku.app.core.database.FollowedSeriesEntity
import com.kiroku.app.core.database.KirokuDatabase
import com.kiroku.app.core.database.ReleaseCheckEntity
import com.kiroku.app.core.network.MangaUpdatesRemoteDataSource
import com.kiroku.app.core.network.ReleaseResultDto
import com.kiroku.app.core.network.invalidPayload
import com.kiroku.app.data.mapper.groupNames
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Finds new releases of followed series in the list of everything that was
 * released lately. That takes one or two requests, however many series are
 * followed. Asking for each series would take one request per series.
 */
class ReleaseChecker(
    private val database: KirokuDatabase,
    private val remoteDataSource: MangaUpdatesRemoteDataSource,
    private val clock: Clock,
) {
    private val followDao = database.followDao()

    // The background check and the one on screen must not run side by side.
    private val lock = Mutex()

    /** Returns the identifiers of the series that gained a release. */
    suspend fun check(maxAgeMillis: Long): Set<Long> = lock.withLock {
        val lastCheck = followDao.getLastCheck()
        val now = clock.nowEpochMillis()
        val isRecent = lastCheck != null && now - lastCheck.checkedAtEpochMillis in 0 until maxAgeMillis
        val followed = followDao.getFollowed().associateBy(FollowedSeriesEntity::seriesId)
        if (isRecent || followed.isEmpty()) return@withLock emptySet()

        val results = loadReleasesSince(lastCheck?.newestReleaseDay)
        val releases = results.mapNotNull { result -> result.toFollowedRelease(followed) }
        val newestDay = results.mapNotNull { it.releaseDay() }.maxOrNull()
        save(
            releases = releases,
            check =
            ReleaseCheckEntity(
                checkedAtEpochMillis = now,
                newestReleaseDay =
                listOfNotNull(newestDay, lastCheck?.newestReleaseDay).maxOrNull() ?: releaseDayAt(now),
            ),
        )
    }

    /**
     * Reads pages until one reaches back past [newestKnownDay]. The day itself is
     * read again, because more releases can have been added to it since.
     */
    private suspend fun loadReleasesSince(newestKnownDay: String?): List<ReleaseResultDto> {
        val loaded = mutableListOf<ReleaseResultDto>()
        for (page in FIRST_PAGE..LAST_PAGE) {
            val results =
                remoteDataSource.getReleaseDays(page).results
                    ?: invalidPayload("Release list did not include a results array")
            loaded += results
            val oldestDay = results.mapNotNull { it.releaseDay() }.minOrNull()
            if (newestKnownDay == null || oldestDay == null || oldestDay < newestKnownDay) break
        }
        return loaded
    }

    private suspend fun save(
        releases: List<FollowedReleaseEntity>,
        check: ReleaseCheckEntity,
    ): Set<Long> = database.withTransaction {
        // A series can have been unfollowed while the list was loading.
        val followedIds = followDao.getFollowed().map { it.seriesId }.toSet()
        val knownIds = followDao.getReleaseIds().toSet()
        val added =
            releases
                .filter { it.seriesId in followedIds && it.releaseId !in knownIds }
                .distinctBy { it.releaseId }
        followDao.insertReleases(added)
        followDao.deleteSeenReleasesBefore(releaseDayAt(check.checkedAtEpochMillis - SEEN_RETENTION_MILLIS))
        followDao.saveCheck(check)
        added.map { it.seriesId }.toSet()
    }

    /** Null unless this is a release of a followed series that was added after the user followed it. */
    private fun ReleaseResultDto.toFollowedRelease(followed: Map<Long, FollowedSeriesEntity>): FollowedReleaseEntity? {
        val release = record ?: return null
        val series = metadata?.series?.seriesId?.let(followed::get) ?: return null
        val addedAtMillis = release.timeAdded?.timestamp?.let { it * MILLIS_PER_SECOND }
        if (addedAtMillis != null && addedAtMillis < series.followedAtEpochMillis) return null
        return FollowedReleaseEntity(
            releaseId = release.id?.takeIf { it > 0L } ?: return null,
            seriesId = series.seriesId,
            volume = release.volume?.trim()?.takeIf(String::isNotEmpty),
            chapter = release.chapter?.trim()?.takeIf(String::isNotEmpty),
            groupNames = release.groupNames(),
            releaseDay = releaseDay() ?: return null,
            isSeen = false,
        )
    }

    private fun ReleaseResultDto.releaseDay(): String? = record?.releaseDate?.takeIf(::isReleaseDay)

    private companion object {
        const val FIRST_PAGE = 1

        // Each page covers two days. Looking back further would download a lot
        // for a list of chapters the user has likely found elsewhere by then.
        const val LAST_PAGE = 5
        const val MILLIS_PER_SECOND = 1_000L
        const val SEEN_RETENTION_MILLIS = 90L * 24L * 60L * 60L * MILLIS_PER_SECOND
    }
}
