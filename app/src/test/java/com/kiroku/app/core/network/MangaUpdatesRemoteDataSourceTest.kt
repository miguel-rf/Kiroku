package com.kiroku.app.core.network

import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.util.concurrent.TimeUnit

class MangaUpdatesRemoteDataSourceTest {
    private lateinit var server: MockWebServer
    private val json = createNetworkJson()

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
    }

    @After
    fun tearDown() {
        server.close()
    }

    @Test
    fun search_sendsConfirmedPathAndPagingBody() = runTest {
        server.enqueue(
            MockResponse
                .Builder()
                .code(200)
                .addHeader("Content-Type", "application/json")
                .body(fixture("fixtures/series_search.json"))
                .build(),
        )

        val response =
            dataSource().searchSeries(
                SeriesSearchRequestDto(
                    search = "One Piece",
                    type = listOf("Manga"),
                    filters = listOf("some_releases"),
                    page = 1,
                ),
            )
        val request = server.takeRequest()
        val body =
            json.parseToJsonElement(checkNotNull(request.body).utf8()).jsonObject

        assertEquals(10_000, response.totalHits)
        assertEquals("POST", request.method)
        assertEquals("/series/search", request.url.encodedPath)
        assertEquals("One Piece", body.getValue("search").jsonPrimitive.content)
        assertEquals(
            1,
            body
                .getValue("page")
                .jsonPrimitive.content
                .toInt(),
        )
        assertEquals(
            25,
            body
                .getValue("perpage")
                .jsonPrimitive.content
                .toInt(),
        )
        assertEquals("application/json", request.headers["Accept"])
        // MangaUpdates asks for the name of the app and a way to reach its developer.
        val userAgent = checkNotNull(request.headers["User-Agent"])
        assertTrue(userAgent.startsWith("Kiroku/"))
        assertTrue("(+https://" in userAgent)
    }

    @Test
    fun session_goesOnlyWithRequestsWhoseAnswerDependsOnIt() = runTest {
        repeat(4) {
            server.enqueue(
                MockResponse
                    .Builder()
                    .code(200)
                    .addHeader("Content-Type", "application/json")
                    .body("{}")
                    .build(),
            )
        }
        val dataSource = MangaUpdatesRemoteDataSource(api(), RequestRunner(json), authorization = { "Bearer test-token" })

        dataSource.searchSeries(SeriesSearchRequestDto(search = "One Piece", page = 1))
        dataSource.getReleaseDays(page = 1, asMember = true)
        // The check in the background.
        dataSource.getReleaseDays(page = 1)
        dataSource.searchComments(seriesId = 42L, request = CommentSearchRequestDto(method = "useful", page = 1, perpage = 25))

        val sent = List(4) { server.takeRequest().headers["Authorization"] }
        assertEquals(listOf("Bearer test-token", "Bearer test-token", null, null), sent)
    }

    @Test
    fun rateLimit_preservesRetryAfterMetadata() = runTest {
        server.enqueue(
            MockResponse
                .Builder()
                .code(429)
                .addHeader("Content-Type", "application/json")
                .addHeader("Retry-After", "12")
                .body(
                    """{"status":"error","reason":"Slow down","context":null}""",
                ).build(),
        )

        val failure =
            captureAppFailure { dataSource().getSeries(42L) }

        assertEquals(FailureKind.RATE_LIMITED, failure.kind)
        assertEquals("Slow down", failure.diagnosticReason)
        assertEquals(12L, failure.retryAfterSeconds)
    }

    @Test
    fun malformedSuccessBody_isASerializationFailure() = runTest {
        server.enqueue(
            MockResponse
                .Builder()
                .code(200)
                .addHeader("Content-Type", "application/json")
                .body("{")
                .build(),
        )

        val failure =
            captureAppFailure { dataSource().getSeries(42L) }

        assertEquals(FailureKind.SERIALIZATION, failure.kind)
    }

    @Test
    fun delayedHeaders_areMappedToTimeout() = runTest {
        server.enqueue(
            MockResponse
                .Builder()
                .code(200)
                .headersDelay(250L, TimeUnit.MILLISECONDS)
                .body(fixture("fixtures/series_detail.json"))
                .build(),
        )
        val timeouts =
            NetworkTimeouts(
                connectMillis = 100L,
                readMillis = 50L,
                writeMillis = 100L,
                callMillis = 100L,
            )

        val failure =
            captureAppFailure {
                dataSource(timeouts).getSeries(55_099_564_912L)
            }

        assertEquals(FailureKind.TIMEOUT, failure.kind)
    }

    @Test
    fun refusedConnection_isMappedToOffline() = runTest {
        val dataSource = dataSource()
        // Nothing listens on the port any more.
        server.close()

        val failure = captureAppFailure { dataSource.getSeries(42L) }

        assertEquals(FailureKind.OFFLINE, failure.kind)
    }

    private fun dataSource(timeouts: NetworkTimeouts = NetworkTimeouts()): MangaUpdatesRemoteDataSource = MangaUpdatesRemoteDataSource(api = api(timeouts), json = json)

    private fun api(timeouts: NetworkTimeouts = NetworkTimeouts()): MangaUpdatesApi = createMangaUpdatesApi(
        client = createOkHttpClient(isDebug = false, timeouts = timeouts),
        json = json,
        baseUrl = server.url("/").toString(),
    )

    private suspend fun captureAppFailure(block: suspend () -> Unit): AppFailure = try {
        block()
        throw AssertionError("Expected AppFailure")
    } catch (failure: AppFailure) {
        failure
    }
}
