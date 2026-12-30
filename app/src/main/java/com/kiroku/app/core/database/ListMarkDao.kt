package com.kiroku.app.core.database

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface ListMarkDao {
    @Query("SELECT * FROM list_marks")
    fun observeMarks(): Flow<List<ListMarkEntity>>

    @Upsert
    suspend fun save(marks: List<ListMarkEntity>)

    /** Does nothing for a series that has no mark. */
    @Query("UPDATE list_marks SET chapter = :chapter WHERE seriesId = :seriesId")
    suspend fun updateChapter(
        seriesId: Long,
        chapter: Int,
    )

    @Query("DELETE FROM list_marks WHERE seriesId IN (:seriesIds)")
    suspend fun delete(seriesIds: List<Long>)

    @Query("DELETE FROM list_marks WHERE listId = :listId")
    suspend fun deleteList(listId: Long)

    @Query("DELETE FROM list_marks")
    suspend fun clear()

    /** Takes over what one answer says about [seriesIds]. Those without a mark in it are on no list. */
    @Transaction
    suspend fun replace(
        seriesIds: List<Long>,
        marks: List<ListMarkEntity>,
    ) {
        seriesIds.chunked(MAX_QUERY_VALUES).forEach { delete(it) }
        save(marks)
    }
}

/** Android 10 and older refuse a query with more than 999 values. */
internal const val MAX_QUERY_VALUES = 500
