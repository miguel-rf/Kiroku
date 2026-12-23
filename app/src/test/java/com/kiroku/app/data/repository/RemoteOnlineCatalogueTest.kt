package com.kiroku.app.data.repository

import com.kiroku.app.core.model.OfficialSource
import com.kiroku.app.core.network.AppFailure
import com.kiroku.app.core.network.FailureKind
import com.kiroku.app.core.network.MangaUpdatesRemoteDataSource
import com.kiroku.app.core.network.RequestPacer
import com.kiroku.app.core.network.createMangaUpdatesApi
import com.kiroku.app.core.network.createNetworkJson
import com.kiroku.app.core.network.createOkHttpClient
import com.kiroku.app.test.MutableTestClock
import kotlinx.coroutines.test.runTest
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

class RemoteOnlineCatalogueTest {
    private lateinit var server: MockWebServer
    private lateinit var catalogue: RemoteOnlineCatalogue
    private val clock = MutableTestClock(now = 1_000L)

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
        val json = createNetworkJson()
        val api =
            createMangaUpdatesApi(
                client = createOkHttpClient(isDebug = false),
                json = json,
                baseUrl = server.url("/").toString(),
            )
        // A clock that jumps ahead keeps the requests from waiting for each other.
        var elapsed = 0L
        val pacer = RequestPacer { elapsed.also { elapsed += 60_000L } }
        catalogue = RemoteOnlineCatalogue(MangaUpdatesRemoteDataSource(api, json, pacer), clock)
    }

    @After
    fun tearDown() {
        server.close()
    }

    @Test
    fun officialSources_leaveOutScanlationGroupsAndBrokenLinks() = runTest {
        server.enqueue(
            json(
                """
                {
                  "group_list": [
                    {"name": "Viz", "active": true, "official_publisher": true, "social": {"site": "http://www.viz.com/shonenjump"}},
                    {"name": "Fans", "active": true, "official_publisher": false, "social": {"site": "https://fans.example"}},
                    {"name": "Closed", "active": false, "official_publisher": true, "social": {"site": "https://closed.example"}},
                    {"name": "No site", "active": true, "official_publisher": true, "social": {"site": null}},
                    {"name": "MANGA Plus", "active": true, "official_publisher": true, "social": {"site": "https://mangaplus.example/"}}
                  ],
                  "release_list": []
                }
                """.trimIndent(),
            ),
        )

        assertEquals(
            listOf(
                OfficialSource(name = "MANGA Plus", url = "https://mangaplus.example/"),
                OfficialSource(name = "Viz", url = "https://www.viz.com/shonenjump"),
            ),
            catalogue.officialSources(42L),
        )
        assertEquals("/series/42/groups", server.takeRequest().target)
    }

    @Test
    fun results_areRememberedForAnHourButFailuresAreNot() = runTest {
        server.enqueue(
            MockResponse
                .Builder()
                .code(503)
                .addHeader("Retry-After", "1")
                .build(),
        )
        val failure = runCatching { catalogue.officialSources(42L) }.exceptionOrNull()
        assertEquals(FailureKind.SERVER, (failure as AppFailure).kind)

        repeat(2) { server.enqueue(json("""{"group_list": []}""")) }
        catalogue.officialSources(42L)
        clock.now += 60L * 60L * 1_000L
        catalogue.officialSources(42L)
        assertEquals(2, server.requestCount)

        clock.now += 1L
        catalogue.officialSources(42L)
        assertEquals(3, server.requestCount)
    }

    private fun json(body: String): MockResponse = MockResponse
        .Builder()
        .code(200)
        .addHeader("Content-Type", "application/json")
        .body(body)
        .build()
}
