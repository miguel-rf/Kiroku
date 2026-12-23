package com.kiroku.app.core.model

/** One of the lists a member keeps on MangaUpdates. */
data class ReadingList(
    // The standard lists are numbered from zero.
    val id: Long,
    val title: String,
)

/** A series on a list, with how far the member has read. */
data class ListEntry(
    val seriesId: Long,
    val title: String,
    val listId: Long,
    val chapter: Int?,
    val volume: Int?,
    val rating: Double? = null,
    val coverUrl: String? = null,
    val latestChapter: Int? = null,
    val genres: List<String> = emptyList(),
)
