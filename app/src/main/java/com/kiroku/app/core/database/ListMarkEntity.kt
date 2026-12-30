package com.kiroku.app.core.database

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * A series that is on a list of the signed-in member. MangaUpdates says so along with every search,
 * so the table only knows series that came by. It is empty while nobody is signed in.
 */
@Entity(tableName = "list_marks")
data class ListMarkEntity(
    @PrimaryKey
    val seriesId: Long,
    val listId: Long,
    val chapter: Int?,
)
