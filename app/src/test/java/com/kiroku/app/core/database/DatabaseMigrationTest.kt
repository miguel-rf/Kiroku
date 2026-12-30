package com.kiroku.app.core.database

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

/** Opens a database that an older version of the app created, as an app update does. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class DatabaseMigrationTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private var database: KirokuDatabase? = null

    @After
    fun tearDown() {
        database?.close()
        context.deleteDatabase(DATABASE_NAME)
    }

    @Test
    fun versionOne_keepsItsContentAndGainsTheNewTables() = runTest {
        createDatabase(version = 1) { sqlite ->
            sqlite.execSQL(
                """
                INSERT INTO series_summaries (seriesId, title, genres, cachedAtEpochMillis)
                VALUES (42, 'Saved before the update', '["Action"]', 1)
                """.trimIndent(),
            )
            sqlite.execSQL("INSERT INTO series_details (seriesId, status, cachedAtEpochMillis) VALUES (42, 'Ongoing', 1)")
            sqlite.execSQL("INSERT INTO recent_searches VALUES ('one piece', 'One Piece', 1)")
        }

        val updated = KirokuDatabase.create(context, DATABASE_NAME).also { database = it }
        val detail = updated.seriesDao().observeDetail(42L).first()

        assertEquals("Saved before the update", detail?.summary?.title)
        assertEquals("Ongoing", detail?.detail?.status)
        assertNull(detail?.detail?.rankMonth)
        assertTrue(detail?.relations.orEmpty().isEmpty())
        assertEquals(listOf("One Piece"), updated.searchDao().observeRecentSearches(limit = 8).first().map { it.displayQuery })
        assertEquals(0, updated.followDao().countFollowed())
        assertNull(updated.followDao().getLastCheck())
        assertTrue(updated.listMarkDao().observeMarks().first().isEmpty())
    }

    @Test
    fun versionTwo_keepsItsSearchesButAsksForThemAgain() = runTest {
        createDatabase(version = 2) { sqlite ->
            sqlite.execSQL(
                """
                INSERT INTO search_queries (cacheKey, query, types, filters, totalHits, updatedAtEpochMillis)
                VALUES ('key', 'one piece', '[]', '[]', 1, $SEARCHED_AT_MILLIS)
                """.trimIndent(),
            )
            sqlite.execSQL(
                """
                INSERT INTO followed_series (seriesId, title, genres, followedAtEpochMillis)
                VALUES (42, 'Followed before the update', '["Action"]', 1)
                """.trimIndent(),
            )
        }

        val updated = KirokuDatabase.create(context, DATABASE_NAME).also { database = it }

        // Results that are a day old are never shown without asking for newer ones.
        val search = updated.searchDao().getQuery("key")
        assertEquals("one piece", search?.query)
        assertEquals(SEARCHED_AT_MILLIS - 24L * 60L * 60L * 1_000L, search?.updatedAtEpochMillis)
        assertEquals(1, updated.followDao().countFollowed())
        assertTrue(updated.listMarkDao().observeMarks().first().isEmpty())
    }

    private fun createDatabase(
        version: Int,
        fill: (SQLiteDatabase) -> Unit,
    ) {
        val schema = Json.parseToJsonElement(File("$SCHEMAS/$version.json").readText()).jsonObject.getValue("database").jsonObject
        context.openOrCreateDatabase(DATABASE_NAME, Context.MODE_PRIVATE, null).use { sqlite ->
            schema.getValue("entities").jsonArray.map { it.jsonObject }.forEach { entity ->
                val table = entity.text("tableName")
                val indices = entity["indices"]?.jsonArray.orEmpty().map { it.jsonObject }
                (listOf(entity) + indices).forEach { part ->
                    sqlite.execSQL(part.text("createSql").replace("\${TABLE_NAME}", table))
                }
            }
            schema.getValue("setupQueries").jsonArray.forEach { query -> sqlite.execSQL(query.jsonPrimitive.content) }
            fill(sqlite)
            sqlite.version = version
        }
    }

    private fun JsonObject.text(name: String): String = getValue(name).jsonPrimitive.content

    private companion object {
        const val DATABASE_NAME = "migration-test.db"
        const val SCHEMAS = "schemas/com.kiroku.app.core.database.KirokuDatabase"
        const val SEARCHED_AT_MILLIS = 1_798_600_000_000L
    }
}
