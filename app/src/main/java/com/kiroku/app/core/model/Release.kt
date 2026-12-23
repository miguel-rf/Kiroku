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

data class FollowedSeries(
    val id: Long,
    val title: String,
    val coverUrl: String?,
    val genres: List<String>,
    // Found since the user last opened the series, newest first.
    val newReleases: List<SeriesRelease>,
    val latestRelease: SeriesRelease?,
)
