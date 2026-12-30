package com.kiroku.app.data.repository

import android.content.Context
import androidx.paging.ExperimentalPagingApi
import androidx.paging.LoadType
import androidx.paging.PagingConfig
import androidx.paging.PagingSource
import androidx.paging.PagingState
import androidx.paging.RemoteMediator
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.kiroku.app.core.database.KirokuDatabase
import com.kiroku.app.core.database.ListMarkEntity
import com.kiroku.app.core.database.SeriesSummaryEntity
import com.kiroku.app.core.model.Genres
import com.kiroku.app.core.model.SearchSort
import com.kiroku.app.core.model.SearchSpec
import com.kiroku.app.core.model.SeriesChart
import com.kiroku.app.core.network.GenreDto
import com.kiroku.app.core.network.MangaUpdatesRemoteDataSource
import com.kiroku.app.core.network.SeriesRecordDto
import com.kiroku.app.core.network.SeriesSearchResponseDto
import com.kiroku.app.core.network.SeriesSearchResultDto
import com.kiroku.app.core.network.createMangaUpdatesApi
import com.kiroku.app.core.network.createNetworkJson
import com.kiroku.app.core.network.createOkHttpClient
import com.kiroku.app.test.MutableTestClock
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
@OptIn(ExperimentalPagingApi::class)
class SeriesSearchRemoteMediatorTest {
    private lateinit var database: KirokuDatabase
    private lateinit var server: MockWebServer
    private lateinit var remoteDataSource: MangaUpdatesRemoteDataSource
    private val json = createNetworkJson()
    private val clock = MutableTestClock(now = 10_000L)
    private val spec = SearchSpec(query = "One Piece")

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
        remoteDataSource = MangaUpdatesRemoteDataSource(api, json)
    }

    @After
    fun tearDown() {
        database.close()
        server.close()
    }

    @Test
    fun refreshThenAppend_storeStableOrderAndCompleteRemoteKey() = runTest {
        server.enqueue(searchResponse(page = 1, ids = (1L..25L).toList(), totalHits = 26))
        server.enqueue(searchResponse(page = 2, ids = listOf(26L), totalHits = 26))
        val mediator = mediator()

        val refresh = mediator.load(LoadType.REFRESH, emptyPagingState())
        val append = mediator.load(LoadType.APPEND, emptyPagingState())

        assertFalse((refresh as RemoteMediator.MediatorResult.Success).endOfPaginationReached)
        assertTrue((append as RemoteMediator.MediatorResult.Success).endOfPaginationReached)
        val page = loadCachedPage()
        assertEquals((1L..26L).toList(), page.data.map { it.seriesId })
        val key = database.searchDao().getRemoteKey(spec.cacheKey)
        assertTrue(checkNotNull(key).endOfPaginationReached)
        assertNull(key.nextPage)
        assertEquals(2, server.requestCount)
    }

    @Test
    fun completeFreshCache_skipsInitialRefresh() = runTest {
        server.enqueue(searchResponse(page = 1, ids = listOf(1L, 2L), totalHits = 2))
        val initialMediator = mediator()
        initialMediator.load(LoadType.REFRESH, emptyPagingState())

        val action = mediator().initialize()

        assertEquals(
            RemoteMediator.InitializeAction.SKIP_INITIAL_REFRESH,
            action,
        )
    }

    @Test
    fun failedRefresh_keepsExistingRowsAndReturnsError() = runTest {
        server.enqueue(searchResponse(page = 1, ids = listOf(1L, 2L), totalHits = 2))
        val mediator = mediator()
        mediator.load(LoadType.REFRESH, emptyPagingState())
        server.enqueue(
            MockResponse
                .Builder()
                .code(500)
                .addHeader("Content-Type", "application/json")
                .body("""{"status":"error","reason":"Unavailable"}""")
                .build(),
        )

        val failed = mediator.load(LoadType.REFRESH, emptyPagingState())

        assertTrue(failed is RemoteMediator.MediatorResult.Error)
        assertEquals(listOf(1L, 2L), loadCachedPage().data.map { it.seriesId })
    }

    @Test
    fun successfulRefresh_prunesStaleQueryMappingsButKeepsSharedSummaries() = runTest {
        val staleSpec = SearchSpec(query = "Naruto")
        server.enqueue(searchResponse(page = 1, ids = listOf(90L), totalHits = 1))
        mediator(staleSpec).load(LoadType.REFRESH, emptyPagingState())
        clock.now += THIRTY_ONE_DAYS_MILLIS
        server.enqueue(searchResponse(page = 1, ids = listOf(1L), totalHits = 1))

        mediator().load(LoadType.REFRESH, emptyPagingState())

        assertNull(database.searchDao().getQuery(staleSpec.cacheKey))
        assertNull(database.searchDao().getRemoteKey(staleSpec.cacheKey))
        assertNotNull(database.searchDao().getQuery(spec.cacheKey))
        assertNotNull(database.seriesDao().getSummary(90L))
        assertEquals(listOf(1L), loadCachedPage().data.map { it.seriesId })
    }

    @Test
    fun partialCache_isReusedForAnHourAfterItsRefresh() = runTest {
        server.enqueue(searchResponse(page = 1, ids = (1L..25L).toList(), totalHits = 60))
        server.enqueue(searchResponse(page = 2, ids = (26L..50L).toList(), totalHits = 60))
        val mediator = mediator()
        mediator.load(LoadType.REFRESH, emptyPagingState())
        assertEquals(RemoteMediator.InitializeAction.SKIP_INITIAL_REFRESH, mediator().initialize())

        // A page loaded later must not make the first page look new again.
        clock.now += HALF_AN_HOUR_MILLIS
        mediator.load(LoadType.APPEND, emptyPagingState())
        clock.now += HALF_AN_HOUR_MILLIS + 1L

        assertEquals(RemoteMediator.InitializeAction.LAUNCH_INITIAL_REFRESH, mediator().initialize())
    }

    @Test
    fun unusableRecords_areSkippedWithoutEndingPagination() = runTest {
        val records =
            (1L..25L).map { id ->
                when (id) {
                    2L -> SeriesRecordDto(seriesId = 2L, title = " ")
                    3L -> SeriesRecordDto(seriesId = null, title = "No identifier")
                    4L -> SeriesRecordDto(seriesId = 1L, title = "Repeated")
                    else -> SeriesRecordDto(seriesId = id, title = "Series $id")
                }
            }
        server.enqueue(searchResponse(page = 1, totalHits = 60, records = records))

        val refresh = mediator().load(LoadType.REFRESH, emptyPagingState())

        assertFalse((refresh as RemoteMediator.MediatorResult.Success).endOfPaginationReached)
        assertEquals(listOf(1L) + (5L..25L), loadCachedPage().data.map { it.seriesId })
        assertEquals(2, database.searchDao().getRemoteKey(spec.cacheKey)?.nextPage)
    }

    @Test
    fun pageWithoutAnyUsableRecord_isAnError() = runTest {
        server.enqueue(
            searchResponse(page = 1, totalHits = 1, records = listOf(SeriesRecordDto(seriesId = 0L, title = "Invalid"))),
        )

        val refresh = mediator().load(LoadType.REFRESH, emptyPagingState())

        assertTrue(refresh is RemoteMediator.MediatorResult.Error)
    }

    @Test
    fun sortOrder_isSentOnlyWhenChosen() = runTest {
        server.enqueue(searchResponse(page = 1, ids = listOf(1L), totalHits = 1))
        server.enqueue(searchResponse(page = 1, ids = listOf(1L), totalHits = 1))

        mediator().load(LoadType.REFRESH, emptyPagingState())
        mediator(spec.copy(sort = SearchSort.RATING)).load(LoadType.REFRESH, emptyPagingState())

        assertFalse("orderby" in requestBody())
        assertEquals("rating", requestBody().getValue("orderby").jsonPrimitive.content)
    }

    @Test
    fun browsing_sendsItsCriteriaWithoutASearchText() = runTest {
        server.enqueue(searchResponse(page = 1, ids = listOf(1L), totalHits = 1))
        val browse =
            SearchSpec(genres = setOf("Mystery"), tags = setOf("Time Travel"), year = 2024, magazine = "Shounen Jump")

        mediator(browse).load(LoadType.REFRESH, emptyPagingState())

        val body = requestBody()
        assertFalse("search" in body)
        assertEquals("Mystery", body.getValue("genre").jsonArray.single().jsonPrimitive.content)
        assertEquals("Time Travel", body.getValue("category").jsonArray.single().jsonPrimitive.content)
        assertEquals("2024", body.getValue("year").jsonPrimitive.content)
        assertEquals("Shounen Jump", body.getValue("pubname").jsonPrimitive.content)
        assertEquals(SeriesChart.TRENDING.apiValue, body.getValue("orderby").jsonPrimitive.content)
    }

    @Test
    fun adultTitles_areLeftOutUnlessTurnedOn() = runTest {
        server.enqueue(searchResponse(page = 1, ids = listOf(1L), totalHits = 1))
        server.enqueue(searchResponse(page = 1, ids = listOf(1L), totalHits = 1))

        mediator().load(LoadType.REFRESH, emptyPagingState())
        mediator(spec.copy(includesAdult = true)).load(LoadType.REFRESH, emptyPagingState())

        assertEquals(Genres.excluded(includeAdult = false), excludedGenres())
        assertEquals(Genres.excluded(includeAdult = true), excludedGenres())
    }

    @Test
    fun hiddenGenres_areDroppedEvenWhenTheServerSendsThem() = runTest {
        val records =
            listOf(
                SeriesRecordDto(seriesId = 1L, title = "General", genres = listOf(GenreDto("Action"))),
                SeriesRecordDto(seriesId = 2L, title = "Adult", genres = listOf(GenreDto("Adult"))),
                SeriesRecordDto(seriesId = 3L, title = "Blocked", genres = listOf(GenreDto(Genres.BLOCKED.first()))),
            )
        server.enqueue(searchResponse(page = 1, totalHits = 3, records = records))

        mediator().load(LoadType.REFRESH, emptyPagingState())

        assertEquals(listOf(1L), loadCachedPage().data.map { it.seriesId })
    }

    @Test
    fun answer_saysWhichOfItsSeriesAreOnAList() = runTest {
        val elsewhere = ListMarkEntity(seriesId = 90L, listId = 1L, chapter = null)
        database.listMarkDao().save(listOf(ListMarkEntity(seriesId = 2L, listId = 0L, chapter = 5), elsewhere))
        server.enqueue(
            jsonResponse(
                """
                {
                  "total_hits": 3, "page": 1, "per_page": 25,
                  "results": [
                    {
                      "record": {"series_id": 1, "title": "On a list"},
                      "metadata": {
                        "user_list": {
                          "series": {"id": 1, "title": "On a list"}, "list_id": 0, "list_type": "read",
                          "status": {"volume": 2, "chapter": 12}, "priority": 3
                        },
                        "user_genre_highlights": []
                      }
                    },
                    {
                      "record": {"series_id": 2, "title": "Removed on the website"},
                      "metadata": {"user_list": {"list_type": null, "list_icon": null, "status": {"volume": null, "chapter": null}}}
                    },
                    {"record": {"series_id": 3, "title": "Described in another way"}, "metadata": {"user_list": []}}
                  ]
                }
                """.trimIndent(),
            ),
        )

        val refresh = mediator().load(LoadType.REFRESH, emptyPagingState())

        assertTrue(refresh is RemoteMediator.MediatorResult.Success)
        assertEquals(listOf(1L, 2L, 3L), loadCachedPage().data.map { it.seriesId })
        assertEquals(
            setOf(ListMarkEntity(seriesId = 1L, listId = 0L, chapter = 12), elsewhere),
            database.listMarkDao().observeMarks().first().toSet(),
        )
    }

    private fun excludedGenres(): List<String> = requestBody().getValue("exclude_genre").jsonArray.map { it.jsonPrimitive.content }

    private fun requestBody() = json.parseToJsonElement(checkNotNull(server.takeRequest().body).utf8()).jsonObject

    private fun mediator(searchSpec: SearchSpec = spec): SeriesSearchRemoteMediator = SeriesSearchRemoteMediator(
        spec = searchSpec,
        database = database,
        remoteDataSource = remoteDataSource,
        clock = clock,
    )

    private fun emptyPagingState(): PagingState<Int, SeriesSummaryEntity> = PagingState(
        pages = emptyList(),
        anchorPosition = null,
        config =
        PagingConfig(
            pageSize = SeriesSearchRemoteMediator.NETWORK_PAGE_SIZE,
            enablePlaceholders = false,
        ),
        leadingPlaceholderCount = 0,
    )

    private suspend fun loadCachedPage(): PagingSource.LoadResult.Page<Int, SeriesSummaryEntity> {
        val result =
            database.searchDao().pagingSource(spec.cacheKey).load(
                PagingSource.LoadParams.Refresh(
                    key = null,
                    loadSize = 50,
                    placeholdersEnabled = false,
                ),
            )
        return result as PagingSource.LoadResult.Page<Int, SeriesSummaryEntity>
    }

    private fun searchResponse(
        page: Int,
        ids: List<Long>,
        totalHits: Int,
    ): MockResponse = searchResponse(
        page = page,
        totalHits = totalHits,
        records = ids.map { id -> SeriesRecordDto(seriesId = id, title = "Series $id", type = "Manga") },
    )

    private fun searchResponse(
        page: Int,
        totalHits: Int,
        records: List<SeriesRecordDto>,
    ): MockResponse {
        val response =
            SeriesSearchResponseDto(
                totalHits = totalHits,
                page = page,
                perPage = SeriesSearchRemoteMediator.NETWORK_PAGE_SIZE,
                results = records.map { record -> SeriesSearchResultDto(record = record) },
            )
        return jsonResponse(json.encodeToString(response))
    }

    private fun jsonResponse(body: String): MockResponse = MockResponse
        .Builder()
        .code(200)
        .addHeader("Content-Type", "application/json")
        .body(body)
        .build()

    private companion object {
        const val HALF_AN_HOUR_MILLIS = 30L * 60L * 1_000L
        const val THIRTY_ONE_DAYS_MILLIS = 31L * 24L * 60L * 60L * 1_000L
    }
}
