package com.kiroku.app.data.repository

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import app.cash.turbine.test
import com.kiroku.app.core.database.KirokuDatabase
import com.kiroku.app.core.model.SearchSpec
import com.kiroku.app.core.model.SeriesChart
import com.kiroku.app.core.network.AppFailure
import com.kiroku.app.core.network.FailureKind
import com.kiroku.app.core.network.MangaUpdatesRemoteDataSource
import com.kiroku.app.core.network.createMangaUpdatesApi
import com.kiroku.app.core.network.createNetworkJson
import com.kiroku.app.core.network.createOkHttpClient
import com.kiroku.app.core.network.fixture
import com.kiroku.app.test.MutableTestClock
import kotlinx.coroutines.flow.MutableStateFlow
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
class OfflineFirstCatalogueRepositoryTest {
    private lateinit var database: KirokuDatabase
    private lateinit var server: MockWebServer
    private lateinit var repository: OfflineFirstCatalogueRepository
    private val json = createNetworkJson()
    private val clock = MutableTestClock(now = 1_000L)
    private val member = MutableStateFlow("nobody")

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database =
            Room
                .inMemoryDatabaseBuilder(context, KirokuDatabase::class.java)
                .allowMainThreadQueries()
                .build()
        server = MockWebServer()
        server.start()
        val api =
            createMangaUpdatesApi(
                client = createOkHttpClient(isDebug = false),
                json = json,
                baseUrl = server.url("/").toString(),
            )
        repository =
            OfflineFirstCatalogueRepository(
                database = database,
                remoteDataSource = MangaUpdatesRemoteDataSource(api, json),
                clock = clock,
                memberChanges = member,
            )
    }

    @After
    fun tearDown() {
        database.close()
        server.close()
    }

    @Test
    fun refreshSeries_commitsBeforeDatabaseFlowEmits() = runTest {
        server.enqueue(jsonResponse(fixture("fixtures/series_detail.json")))

        repository.observeSeries(SERIES_ID).test {
            assertNull(awaitItem())

            repository.refreshSeries(SERIES_ID)
            val cached = awaitItem()

            assertEquals(SERIES_ID, cached?.summary?.id)
            assertEquals(listOf("ONE PIECE", "ワンピース"), cached?.alternativeTitles)
            assertEquals(listOf("Pirates", "Found Family"), cached?.categories)
            assertEquals("**Ongoing** in Japan", cached?.status)
            assertFalse(checkNotNull(cached).completed ?: true)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun connectedSeries_gainTheirGenresOnceTheyAreLoaded() = runTest {
        server.enqueue(jsonResponse(fixture("fixtures/series_detail.json")))
        repository.refreshSeries(SERIES_ID)
        assertNull(repository.observeSeries(SERIES_ID).first()?.recommendations?.single()?.genres)

        server.enqueue(jsonResponse("""{"series_id":61251107617,"title":"Fairy Tail","genres":[{"genre":"Fantasy"}]}"""))
        repository.refreshSeries(61_251_107_617L)

        assertEquals(listOf("Fantasy"), repository.observeSeries(SERIES_ID).first()?.recommendations?.single()?.genres)
    }

    @Test
    fun summary_isLoadedOnceAndThenKept() = runTest {
        server.enqueue(jsonResponse(fixture("fixtures/series_detail.json")))

        val loaded = repository.summary(SERIES_ID)
        clock.now += 1_000L * ONE_HOUR_MILLIS

        assertEquals("One Piece", loaded.title)
        assertEquals(loaded, repository.summary(SERIES_ID))
        assertEquals(1, server.requestCount)
    }

    @Test
    fun savedSummaries_leaveOutWhatWouldCostARequest() = runTest {
        server.enqueue(jsonResponse(fixture("fixtures/series_detail.json")))
        repository.refreshSeries(SERIES_ID)

        // Android 10 and older refuse a query with that many values.
        val saved = repository.savedSummaries((1L..1_500L) + SERIES_ID)

        assertEquals(listOf("One Piece"), saved.map { it.title })
        assertEquals(1, server.requestCount)
    }

    @Test
    fun failedRefresh_preservesPreviouslyCachedDetail() = runTest {
        server.enqueue(jsonResponse(fixture("fixtures/series_detail.json")))
        repository.refreshSeries(SERIES_ID)
        server.enqueue(
            MockResponse
                .Builder()
                .code(500)
                .addHeader("Content-Type", "application/json")
                .body("""{"status":"error","reason":"Unavailable"}""")
                .build(),
        )

        val failure =
            captureAppFailure { repository.refreshSeries(SERIES_ID) }

        assertEquals(FailureKind.SERVER, failure.kind)
        repository.observeSeries(SERIES_ID).test {
            assertEquals("One Piece", awaitItem()?.summary?.title)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun details_areFreshForAnHourAfterARefresh() = runTest {
        server.enqueue(jsonResponse(fixture("fixtures/series_detail.json")))
        assertFalse(repository.hasFreshSeries(SERIES_ID))

        repository.refreshSeries(SERIES_ID)
        assertTrue(repository.hasFreshSeries(SERIES_ID))

        clock.now += ONE_HOUR_MILLIS
        assertTrue(repository.hasFreshSeries(SERIES_ID))
        clock.now += 1L
        assertFalse(repository.hasFreshSeries(SERIES_ID))
    }

    @Test
    fun topResults_areLoadedAgainOnlyWhenOldOrAskedFor() = runTest {
        val spec = SearchSpec(chart = SeriesChart.TRENDING)
        repeat(3) { server.enqueue(jsonResponse(fixture("fixtures/series_search.json"))) }

        repository.refreshTopResults(spec, force = false)
        repository.refreshTopResults(spec, force = false)
        assertEquals(1, server.requestCount)
        assertEquals(listOf(SERIES_ID), repository.observeTopResults(spec, limit = 1).first().map { it.id })

        repository.refreshTopResults(spec, force = true)
        assertEquals(2, server.requestCount)
        clock.now += SIX_HOURS_MILLIS + 1L
        repository.refreshTopResults(spec, force = false)
        assertEquals(3, server.requestCount)
    }

    @Test
    fun openSearch_startsAgainForAnotherMember() = runTest {
        repository.search(SearchSpec(query = "one piece")).test {
            awaitItem()

            member.value = "reader"

            awaitItem()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun topResults_areLoadedAgainForAnotherMemberAndStayUntilThen() = runTest {
        val spec = SearchSpec(chart = SeriesChart.TRENDING)
        repeat(2) { server.enqueue(jsonResponse(fixture("fixtures/series_search.json"))) }
        repository.refreshTopResults(spec, force = false)

        // Happens when somebody signs in or out.
        database.searchDao().makeQueriesADayOlder()
        assertEquals(listOf(SERIES_ID), repository.observeTopResults(spec, limit = 1).first().map { it.id })
        repository.refreshTopResults(spec, force = false)

        assertEquals(2, server.requestCount)
    }

    @Test
    fun oneRecentSearch_canBeRemovedWhateverItsCase() = runTest {
        repository.recordRecentSearch("One Piece")
        clock.now += 1L
        repository.recordRecentSearch("Naruto")

        repository.removeRecentSearch("ONE PIECE")

        assertEquals(listOf("Naruto"), repository.observeRecentSearches().first().map { it.query })
    }

    private fun jsonResponse(body: String): MockResponse = MockResponse
        .Builder()
        .code(200)
        .addHeader("Content-Type", "application/json")
        .body(body)
        .build()

    private suspend fun captureAppFailure(block: suspend () -> Unit): AppFailure = try {
        block()
        throw AssertionError("Expected AppFailure")
    } catch (failure: AppFailure) {
        failure
    }

    private companion object {
        const val SERIES_ID = 55_099_564_912L
        const val ONE_HOUR_MILLIS = 60L * 60L * 1_000L
        const val SIX_HOURS_MILLIS = 6L * ONE_HOUR_MILLIS
    }
}
