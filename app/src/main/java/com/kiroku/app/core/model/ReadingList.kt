package com.kiroku.app.core.model

/** One of the lists a member keeps on MangaUpdates. */
data class ReadingList(
    // The standard lists are numbered from zero.
    val id: Long,
    val title: String,
    // Null when MangaUpdates does not say in which order it keeps the list.
    val sort: ListSort? = null,
    // True for a list that the member made. Only those can be renamed and deleted.
    val isOwn: Boolean = false,
)

/** The orders MangaUpdates offers. It keeps one for every list, so the website uses it as well. */
enum class ListSort(
    val apiValue: String,
) {
    TITLE("title"),
    UNREAD("unread"),
    LATEST_RELEASE("release"),
    DATE_CHANGED("date"),
    OWN_SCORE("userrating"),
    RATING("rating"),
    PRIORITY("priority"),
}

/** What MangaUpdates takes the series on a list for, for example when it counts readers. */
enum class ListKind(
    val apiValue: String,
) {
    READING("read"),
    WISH("wish"),
    COMPLETE("complete"),
    UNFINISHED("unfinished"),
    ON_HOLD("hold"),
}

/** A series on a list, with how far the member has read. MangaUpdates sends no cover and no genres with it. */
data class ListEntry(
    val seriesId: Long,
    val title: String,
    val listId: Long,
    val chapter: Int?,
    val volume: Int?,
    val rating: Double? = null,
    val latestChapter: Int? = null,
)

/** Says about a series somewhere else, such as in a search, that it is on one of the member's lists. */
data class ListMark(
    // Null while the names of the lists are not known.
    val listTitle: String?,
    val chapter: Int?,
)
