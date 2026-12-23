package com.kiroku.app.core.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface FollowDao {
    @Transaction
    @Query("SELECT * FROM followed_series ORDER BY title COLLATE NOCASE")
    fun observeFollowed(): Flow<List<FollowedSeriesRecord>>

    @Query("SELECT EXISTS(SELECT 1 FROM followed_series WHERE seriesId = :seriesId)")
    fun observeIsFollowed(seriesId: Long): Flow<Boolean>

    @Query("SELECT * FROM followed_series")
    suspend fun getFollowed(): List<FollowedSeriesEntity>

    /** Following a series twice keeps the first date. */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertFollowed(series: FollowedSeriesEntity)

    /** Does nothing when the series is not followed. */
    @Update(entity = FollowedSeriesEntity::class)
    suspend fun updateFollowed(series: FollowedSeriesUpdate)

    @Query("DELETE FROM followed_series WHERE seriesId = :seriesId")
    suspend fun deleteFollowed(seriesId: Long)

    @Query("SELECT COUNT(*) FROM followed_series")
    suspend fun countFollowed(): Int

    @Query("SELECT releaseId FROM followed_releases")
    suspend fun getReleaseIds(): List<Long>

    /** Releases that are already known keep whether they were seen. */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertReleases(releases: List<FollowedReleaseEntity>)

    @Query("UPDATE followed_releases SET isSeen = 1 WHERE seriesId = :seriesId AND isSeen = 0")
    suspend fun markSeen(seriesId: Long)

    @Query("UPDATE followed_releases SET isSeen = 1 WHERE isSeen = 0")
    suspend fun markAllSeen()

    @Query("DELETE FROM followed_releases WHERE isSeen = 1 AND releaseDay < :day")
    suspend fun deleteSeenReleasesBefore(day: String)

    @Query("SELECT * FROM release_checks LIMIT 1")
    suspend fun getLastCheck(): ReleaseCheckEntity?

    @Query("SELECT * FROM release_checks LIMIT 1")
    fun observeLastCheck(): Flow<ReleaseCheckEntity?>

    @Upsert
    suspend fun saveCheck(check: ReleaseCheckEntity)
}
