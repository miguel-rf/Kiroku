package com.kiroku.app.core.database

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation

/**
 * A series the user follows on this device. This is the user's own data, not a
 * copy of something the server has, so it does not depend on the cached
 * summaries and keeps what it needs to be shown without them.
 */
@Entity(tableName = "followed_series")
data class FollowedSeriesEntity(
    @PrimaryKey
    val seriesId: Long,
    val title: String,
    val coverUrl: String?,
    val genres: List<String>,
    val followedAtEpochMillis: Long,
)

/** The part of [FollowedSeriesEntity] that changes when the series is loaded again. */
data class FollowedSeriesUpdate(
    val seriesId: Long,
    val title: String,
    val coverUrl: String?,
    val genres: List<String>,
)

/** A release of a followed series that a check for new chapters found. */
@Entity(
    tableName = "followed_releases",
    foreignKeys = [
        ForeignKey(
            entity = FollowedSeriesEntity::class,
            parentColumns = ["seriesId"],
            childColumns = ["seriesId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("seriesId")],
)
data class FollowedReleaseEntity(
    @PrimaryKey
    val releaseId: Long,
    val seriesId: Long,
    val volume: String?,
    val chapter: String?,
    val groupNames: List<String>,
    // A calendar day such as 2026-12-20, so its text sorts by date.
    val releaseDay: String,
    val isSeen: Boolean,
)

/** When releases were last checked. The table has one row. */
@Entity(tableName = "release_checks")
data class ReleaseCheckEntity(
    @PrimaryKey
    val id: Int = ONLY_ROW,
    val checkedAtEpochMillis: Long,
    val newestReleaseDay: String,
) {
    companion object {
        const val ONLY_ROW = 1
    }
}

data class FollowedSeriesRecord(
    @Embedded
    val series: FollowedSeriesEntity,
    @Relation(
        parentColumn = "seriesId",
        entityColumn = "seriesId",
    )
    val releases: List<FollowedReleaseEntity>,
)
