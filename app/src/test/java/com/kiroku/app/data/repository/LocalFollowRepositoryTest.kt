package com.kiroku.app.data.repository

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.kiroku.app.core.database.FollowedSeriesUpdate
import com.kiroku.app.core.database.KirokuDatabase
import com.kiroku.app.core.database.SeriesSummaryEntity
import com.kiroku.app.core.network.MangaUpdatesRemoteDataSource
import com.kiroku.app.core.network.RequestPacer
import com.kiroku.app.core.network.createMangaUpdatesApi
import com.kiroku.app.core.network.createNetworkJson
import com.kiroku.app.core.network.createOkHttpClient
import com.kiroku.app.test.MutableTestClock
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class LocalFollowRepositoryTest {
    private lateinit var database: KirokuDatabase
    private lateinit var server: MockWebServer
    private lateinit var repository: LocalFollowRepository
    private val clock = MutableTestClock(now = FOLLOWED_AT_SECONDS * 1_000L)

    @Before
    fun setUp() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database =
            Room
                .inMemoryDatabaseBuilder(context, KirokuDatabase::class.java)
                .allowMainThreadQueries()
                .build()
        server = MockWebServer()
        server.start()
        val json = createNetworkJson()
        val api =
            createMangaUpdatesApi(
                client = createOkHttpClient(isDebug = false),
                json = json,
                baseUrl = server.url("/").toString(),
            )
        // A clock that jumps ahead keeps the pages from waiting for each other.
        var elapsed = 0L
        val pacer = RequestPacer { elapsed.also { elapsed += 1_000L } }
        repository =
            LocalFollowRepository(
                database = database,
                releaseChecker = ReleaseChecker(database, MangaUpdatesRemoteDataSource(api, json, pacer), clock),
                clock = clock,
            )
        database.seriesDao().upsertSummaries(listOf(summary(1L, "Beta"), summary(2L, "Alpha")))
    }

    @After
    fun tearDown() {
        database.close()
        server.close()
    }

    @Test
    fun nothingFollowed_sendsNoRequest() = runTest {
        assertTrue(repository.checkForReleases().isEmpty())
        assertEquals(0, server.requestCount)
        assertNull(repository.lastCheckedAtEpochMillis.first())
    }

    @Test
    fun newReleases_areFoundOnceAndMoveTheirSeriesToTheTop() = runTest {
        repository.follow(1L)
        repository.follow(2L)
        assertEquals(listOf("Alpha", "Beta"), repository.followed.first().map { it.title })
        val page = releases(release(id = 11L, seriesId = 1L, chapter = "5"), release(id = 12L, seriesId = 99L))
        server.enqueue(page)
        server.enqueue(page)
        server.enqueue(releases(release(id = 9L, seriesId = 99L, day = "2026-12-18")))

        assertEquals(setOf(1L), repository.checkForReleases())
        assertTrue(repository.checkForReleases().isEmpty())

        val followed = repository.followed.first()
        assertEquals(listOf("Beta", "Alpha"), followed.map { it.title })
        assertEquals(listOf("5"), followed.first().newReleases.map { it.chapter })
        assertEquals(clock.now, repository.lastCheckedAtEpochMillis.first())

        repository.markSeen(1L)
        val seen = repository.followed.first().single { it.id == 1L }
        assertTrue(seen.newReleases.isEmpty())
        assertEquals("5", seen.latestRelease?.chapter)
    }

    @Test
    fun releasesFromBeforeFollowing_areNotNew() = runTest {
        repository.follow(1L)
        server.enqueue(
            releases(
                release(id = 11L, seriesId = 1L, addedAt = FOLLOWED_AT_SECONDS - 1L),
                release(id = 12L, seriesId = null),
            ),
        )

        assertTrue(repository.checkForReleases().isEmpty())
    }

    @Test
    fun laterCheck_readsBackToTheDayOfTheLastOne() = runTest {
        repository.follow(1L)
        server.enqueue(releases(release(id = 1L, seriesId = 99L, day = "2026-12-20")))
        repository.checkForReleases()

        server.enqueue(releases(release(id = 30L, seriesId = 99L, day = "2026-12-23"), release(id = 29L, seriesId = 99L, day = "2026-12-22")))
        server.enqueue(releases(release(id = 28L, seriesId = 1L, day = "2026-12-21"), release(id = 27L, seriesId = 1L, day = "2026-12-20")))
        server.enqueue(releases(release(id = 26L, seriesId = 99L, day = "2026-12-19")))

        assertEquals(setOf(1L), repository.checkForReleases())
        assertEquals(4, server.requestCount)
        assertEquals(listOf(28L, 27L), repository.followed.first().single().newReleases.map { it.id })
    }

    @Test
    fun recentCheck_isNotRepeated() = runTest {
        repository.follow(1L)
        server.enqueue(releases(release(id = 1L, seriesId = 99L)))
        repository.checkForReleases()

        clock.now += 999L
        repository.checkForReleases(maxAgeMillis = 1_000L)

        assertEquals(1, server.requestCount)
    }

    @Test
    fun unfollowing_forgetsTheReleases() = runTest {
        repository.follow(1L)
        assertTrue(repository.isFollowed(1L).first())
        server.enqueue(releases(release(id = 11L, seriesId = 1L)))
        repository.checkForReleases()

        repository.unfollow(1L)

        assertFalse(repository.isFollowed(1L).first())
        assertTrue(database.followDao().getReleaseIds().isEmpty())
    }

    @Test
    fun changedTitle_isUpdatedWithoutLosingTheFollowDate() = runTest {
        repository.follow(1L)

        database.followDao().updateFollowed(FollowedSeriesUpdate(1L, "Renamed", coverUrl = null, genres = listOf("Drama")))
        database.followDao().updateFollowed(FollowedSeriesUpdate(5L, "Not followed", coverUrl = null, genres = emptyList()))

        val followed = database.followDao().getFollowed().single()
        assertEquals("Renamed", followed.title)
        assertEquals(clock.now, followed.followedAtEpochMillis)
    }

    private fun releases(vararg results: String): MockResponse = MockResponse
        .Builder()
        .code(200)
        .addHeader("Content-Type", "application/json")
        .body("""{"total_hits":${results.size},"page":1,"per_page":2,"results":[${results.joinToString()}]}""")
        .build()

    private fun release(
        id: Long,
        seriesId: Long?,
        chapter: String = "1",
        day: String = "2026-12-20",
        addedAt: Long = FOLLOWED_AT_SECONDS + 1L,
    ): String = """
        {
          "record": {
            "id": $id, "title": "Any", "volume": null, "chapter": "$chapter",
            "groups": [{"name": "Group", "group_id": 7}],
            "release_date": "$day", "time_added": {"timestamp": $addedAt}
          },
          "metadata": {"series": {"series_id": $seriesId, "title": "Any"}}
        }
    """.trimIndent()

    private fun summary(
        seriesId: Long,
        title: String,
    ): SeriesSummaryEntity = SeriesSummaryEntity(
        seriesId = seriesId,
        title = title,
        url = null,
        description = null,
        imageOriginalUrl = null,
        imageThumbnailUrl = null,
        imageWidth = null,
        imageHeight = null,
        type = "Manga",
        year = null,
        rating = null,
        ratingVotes = null,
        genres = listOf("Action"),
        latestChapter = null,
        apiLastUpdatedEpochSeconds = null,
        cachedAtEpochMillis = 1L,
    )

    private companion object {
        const val FOLLOWED_AT_SECONDS = 1_797_700_000L
    }
}
