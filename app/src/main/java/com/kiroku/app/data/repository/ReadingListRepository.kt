package com.kiroku.app.data.repository

import androidx.paging.PagingData
import com.kiroku.app.core.model.ListEntry
import com.kiroku.app.core.model.ListKind
import com.kiroku.app.core.model.ListMark
import com.kiroku.app.core.model.ListSort
import com.kiroku.app.core.model.ReadingList
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

/** The lists a signed-in member keeps on MangaUpdates. They are read and changed online. */
interface ReadingListRepository {
    /** Grows each time a series was added, moved, or removed, so lists on screen know to load again. */
    val membershipChanges: StateFlow<Int>

    /**
     * Which series are on one of the lists, by series. MangaUpdates says so along with searches, new
     * releases, and lists, so this only covers what was seen there. Empty at first, and while nobody
     * is signed in.
     */
    val marks: Flow<Map<Long, ListMark>>

    suspend fun lists(force: Boolean = false): List<ReadingList>

    /** Makes a list that only the member can see, at the end of the others. */
    suspend fun createList(
        title: String,
        kind: ListKind,
    )

    suspend fun renameList(
        list: ReadingList,
        title: String,
    )

    /** Deletes a list that the member made, with everything on it. */
    suspend fun deleteList(list: ReadingList)

    /** Changes the order in which MangaUpdates keeps [list], there as well as here. */
    suspend fun sortList(
        list: ReadingList,
        sort: ListSort,
    )

    /**
     * The series on one list, or only those that match [search]. [onLoaded] gets every page before it
     * is shown.
     */
    fun entries(
        listId: Long,
        search: String = "",
        onLoaded: suspend (List<ListEntry>) -> Unit = {},
    ): Flow<PagingData<ListEntry>>

    /** Null while the series is on no list. */
    suspend fun entry(seriesId: Long): ListEntry?

    suspend fun add(
        seriesId: Long,
        listId: Long,
    )

    /** Keeps the chapter and volume. */
    suspend fun move(
        entry: ListEntry,
        listId: Long,
    )

    suspend fun remove(seriesId: Long)

    /** Sends the number itself and not a difference, so repeating a request cannot count twice. */
    suspend fun setChapter(
        entry: ListEntry,
        chapter: Int,
    )

    suspend fun rating(seriesId: Long): Double?

    /** Null takes the rating back. */
    suspend fun setRating(
        seriesId: Long,
        rating: Double?,
    )

    /** MangaUpdates looks for a series with each title and adds the ones it recognises. */
    suspend fun importTitles(
        listId: Long,
        titles: List<String>,
    )

    companion object {
        /** Larger imports could be taken for an automated mass action, which the API policy forbids. */
        const val MAX_IMPORT_SIZE = 100
    }
}
