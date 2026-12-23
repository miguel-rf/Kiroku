package com.kiroku.app.data.repository

import androidx.paging.testing.asSnapshot
import com.kiroku.app.core.model.OfficialSource
import com.kiroku.app.core.model.ReviewScores
import com.kiroku.app.core.model.ScoreVotes
import com.kiroku.app.core.model.SeriesRelease
import com.kiroku.app.core.network.AppFailure
import com.kiroku.app.core.network.FailureKind
import com.kiroku.app.core.network.MangaUpdatesRemoteDataSource
import com.kiroku.app.core.network.RequestPacer
import com.kiroku.app.core.network.createMangaUpdatesApi
import com.kiroku.app.core.network.createNetworkJson
import com.kiroku.app.core.network.createOkHttpClient
import com.kiroku.app.test.MutableTestClock
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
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
    fun authorSeries_acceptYearsAsNumberOrText() = runTest {
        server.enqueue(
            json(
                """
                {
                  "total_series": 4,
                  "series_list": [
                    {"title": "Newest", "series_id": 1, "year": 2022, "genres": ["Adventure"]},
                    {"title": "Undated", "series_id": 2, "year": "", "genres": []},
                    {"title": "As text", "series_id": 3, "year": "1997"},
                    {"title": null, "series_id": 4, "year": null}
                  ]
                }
                """.trimIndent(),
            ),
        )

        val series = catalogue.seriesByAuthor(7L)

        assertEquals(listOf(2022, null, 1997), series.map { it.year })
        assertEquals(listOf("Adventure"), series.first().genres)
        assertNull(series.last().genres)
        val request = server.takeRequest()
        assertEquals("/authors/7/series", request.target)
        assertEquals("""{"orderby":"year"}""", checkNotNull(request.body).utf8())
    }

    @Test
    fun publisher_isReadInTwoSteps() = runTest {
        server.enqueue(
            json(
                """
                {
                  "publisher_id": 10, "name": "Shueisha", "type": "Japanese", "info": "**Home** of Jump",
                  "site": "https://www.shueisha.co.jp/", "stats": {"total_series": 13170, "total_publications": 158}
                }
                """.trimIndent(),
            ),
        )
        server.enqueue(
            json(
                """
                {
                  "series_list": [{"title": "One Piece", "series_id": 1, "year": 1997}],
                  "publication_list": [
                    {"publication_name": "Akamaru Jump", "count": 28},
                    {"publication_name": "Shuukan Shounen Jump", "count": 1500}
                  ]
                }
                """.trimIndent(),
            ),
        )

        val profile = catalogue.publisher(10L)
        val list = catalogue.publisherCatalogue(10L)

        assertEquals("Home of Jump", profile.notes)
        assertEquals(13_170, profile.seriesCount)
        assertEquals(listOf("One Piece"), list.series.map { it.title })
        assertEquals(listOf("Shuukan Shounen Jump", "Akamaru Jump"), list.magazines.map { it.name })
    }

    @Test
    fun releaseHistory_asksForOneSeriesAndSkipsOthers() = runTest {
        server.enqueue(
            json(
                """
                {
                  "total_hits": 3, "page": 1, "per_page": 25,
                  "results": [
                    {
                      "record": {
                        "id": 1307237, "title": "One Piece", "volume": null, "chapter": "1202",
                        "groups": [{"name": "Viz", "group_id": 1}, {"name": "MANGA Plus", "group_id": 2}],
                        "release_date": "2026-12-20"
                      },
                      "metadata": {"series": {"series_id": 42}}
                    },
                    {"record": {"id": 2, "chapter": "1", "release_date": "2026-12-19"}, "metadata": {"series": {"series_id": 7}}},
                    {"record": {"id": null, "chapter": "1", "release_date": "2026-12-18"}, "metadata": null}
                  ]
                }
                """.trimIndent(),
            ),
        )

        val releases = catalogue.releaseHistory(42L).asSnapshot()

        assertEquals(
            listOf(
                SeriesRelease(id = 1_307_237L, volume = null, chapter = "1202", groups = listOf("Viz", "MANGA Plus"), day = "2026-12-20"),
            ),
            releases,
        )
        val body = Json.parseToJsonElement(checkNotNull(server.takeRequest().body).utf8()).jsonObject
        assertEquals("42", body.getValue("search").jsonPrimitive.content)
        assertEquals("series", body.getValue("search_type").jsonPrimitive.content)
        assertEquals("true", body.getValue("include_metadata").jsonPrimitive.content)
    }

    @Test
    fun reviews_keepTheirScoresButNotWhoWroteThem() = runTest {
        server.enqueue(
            json(
                """
                {
                  "total_hits": 1, "page": 1, "per_page": 25,
                  "results": [
                    {
                      "record": {
                        "id": 122, "body_excerpt": "**Plot**  \nWealth, fame...",
                        "author": {"user_id": 5, "name": "Member"},
                        "review": {"plot": 4.6, "drawing": 4, "characters": null, "overall": 4.5},
                        "time_added": {"timestamp": 1158290415}
                      }
                    }
                  ]
                }
                """.trimIndent(),
            ),
        )
        server.enqueue(json("""{"id": 122, "body": "## Plot\n\nThe **whole** text", "author": {"name": "Member"}}"""))

        val review = catalogue.reviews(42L).asSnapshot().single()

        assertEquals("Plot\nWealth, fame...", review.excerpt)
        assertEquals(ReviewScores(overall = 4.5, plot = 4.6, drawing = 4.0, characters = null, enjoyment = null), review.scores)
        assertFalse("Member" in review.toString())
        assertEquals("Plot\n\nThe whole text", catalogue.reviewText(122L))
    }

    @Test
    fun votes_startWithTheBestScore() = runTest {
        server.enqueue(json("""{"average_rating": 8.9, "rainbow": [{"rating": 1, "count": 247}, {"rating": 10, "count": 3187}]}"""))

        assertEquals(listOf(ScoreVotes(10, 3_187), ScoreVotes(1, 247)), catalogue.scoreVotes(42L))
        assertEquals("/series/42/ratingrainbow", server.takeRequest().target)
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
