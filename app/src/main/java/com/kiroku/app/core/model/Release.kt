package com.kiroku.app.core.model

/** One chapter or volume that a group released. The volume and chapter are free text such as "19c". */
data class SeriesRelease(
    val id: Long,
    val volume: String?,
    val chapter: String?,
    val groups: List<String>,
    // A calendar day such as 2026-12-20.
    val day: String,
)

/** A release in the list of everything that came out lately. MangaUpdates sends no cover and no genres with it. */
data class NewRelease(
    val seriesId: Long,
    val seriesTitle: String,
    val release: SeriesRelease,
)

data class FollowedSeries(
    val id: Long,
    val title: String,
    val coverUrl: String?,
    val genres: List<String>,
    // Found since the user last opened the series, newest first.
    val newReleases: List<SeriesRelease>,
    val latestRelease: SeriesRelease?,
)
