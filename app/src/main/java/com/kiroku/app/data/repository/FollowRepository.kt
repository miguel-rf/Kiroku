package com.kiroku.app.data.repository

import com.kiroku.app.core.model.FollowedSeries
import kotlinx.coroutines.flow.Flow

/** The series followed on this device. No MangaUpdates account is involved. */
interface FollowRepository {
    /** Series with new releases come first. */
    val followed: Flow<List<FollowedSeries>>

    /** When releases were last checked, or null before the first check. */
    val lastCheckedAtEpochMillis: Flow<Long?>

    fun isFollowed(seriesId: Long): Flow<Boolean>

    /** Follows a series whose details were loaded before. */
    suspend fun follow(seriesId: Long)

    suspend fun unfollow(seriesId: Long)

    /** Stops counting the releases of [seriesId] as new. */
    suspend fun markSeen(seriesId: Long)

    suspend fun markAllSeen()

    /**
     * Looks for new releases unless the last check is younger than [maxAgeMillis].
     * Returns the identifiers of the series that gained one.
     */
    suspend fun checkForReleases(maxAgeMillis: Long = 0L): Set<Long>
}
