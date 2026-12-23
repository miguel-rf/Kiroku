package com.kiroku.app.data.repository

import androidx.paging.PagingData
import com.kiroku.app.core.model.ListEntry
import com.kiroku.app.core.model.ReadingList
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

/** The lists a signed-in member keeps on MangaUpdates. They are read and changed online. */
interface ReadingListRepository {
    /** Grows each time a series was added, moved, or removed, so lists on screen know to load again. */
    val membershipChanges: StateFlow<Int>

    suspend fun lists(force: Boolean = false): List<ReadingList>

    /** The series on one list. [onLoaded] also gets every page as soon as the server has sent it. */
    fun entries(
        listId: Long,
        onLoaded: (List<ListEntry>) -> Unit = {},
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
