package com.kiroku.app.data.repository

import androidx.paging.testing.asSnapshot
import com.kiroku.app.core.model.ListEntry
import com.kiroku.app.core.model.ReadingList
import com.kiroku.app.core.network.AppFailure
import com.kiroku.app.core.network.FailureKind
import com.kiroku.app.core.network.MangaUpdatesAccountApi
import com.kiroku.app.core.network.RequestRunner
import com.kiroku.app.core.network.createMangaUpdatesRetrofit
import com.kiroku.app.core.network.createNetworkJson
import com.kiroku.app.core.network.createOkHttpClient
import com.kiroku.app.core.session.Session
import com.kiroku.app.test.InMemorySessionStore
import com.kiroku.app.test.listEntry
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** The account and list requests, against a server that answers as the API contract describes. */
@OptIn(ExperimentalCoroutinesApi::class)
class AccountRepositoriesTest {
    private lateinit var server: MockWebServer
    private lateinit var api: MangaUpdatesAccountApi
    private val json = createNetworkJson()
    private val store = InMemorySessionStore()
    private val account by lazy { SessionAccountRepository(api, RequestRunner(json), store) }

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
        api =
            createMangaUpdatesRetrofit(
                client = createOkHttpClient(isDebug = false),
                json = json,
                baseUrl = server.url("/").toString(),
            ).create(MangaUpdatesAccountApi::class.java)
    }

    @After
    fun tearDown() {
        server.close()
    }

    @Test
    fun signingIn_keepsTheTokenAndNotThePassword() = runTest {
        server.enqueue(json("""{"status":"success","reason":"","context":{"session_token":"abc","uid":7}}"""))
        assertEquals(AccountState.SignedOut(), account.state.first())

        account.signIn(username = " reader ", password = " secret ")

        val request = server.takeRequest()
        assertEquals("PUT", request.method)
        assertEquals("/account/login", request.target)
        // The name loses its outer spaces. The password is sent exactly as typed.
        assertEquals("""{"username":"reader","password":" secret "}""", checkNotNull(request.body).utf8())
        assertEquals(AccountState.SignedIn("reader"), account.state.first())
        assertEquals("abc", store.session?.token)
        assertEquals("reader", store.session?.username)
    }

    @Test
    fun refusedPasswordOrMissingToken_leavesTheUserSignedOut() = runTest {
        server.enqueue(json("""{"status":"exception","reason":"Wrong"}""", code = 401))
        server.enqueue(json("""{"status":"success","context":{}}"""))

        assertEquals(FailureKind.AUTHENTICATION, failureOf { account.signIn("reader", "secret") }.kind)
        // Not a wrong password: the server changed its answer.
        assertEquals(FailureKind.SERIALIZATION, failureOf { account.signIn("reader", "secret") }.kind)

        assertNull(store.session)
        assertEquals(AccountState.SignedOut(), account.state.first())
    }

    @Test
    fun signingOut_forgetsTheSessionWithoutTellingTheServer() = runTest {
        store.session = Session("reader", "abc")
        assertEquals(AccountState.SignedIn("reader"), account.state.first())

        account.signOut()

        assertNull(store.session)
        assertEquals(AccountState.SignedOut(hasExpired = false), account.state.first())
        assertEquals(0, server.requestCount)
    }

    @Test
    fun rejectedToken_endsTheSession() = runTest {
        store.session = Session("reader", "old")
        server.enqueue(json("""{"status":"exception","reason":"Expired"}""", code = 401))

        assertEquals(FailureKind.AUTHENTICATION, failureOf { lists().lists() }.kind)

        assertNull(store.session)
        assertEquals(AccountState.SignedOut(hasExpired = true), account.state.first())
    }

    @Test
    fun lists_areNumberedFromZeroAndReadOnce() = runTest {
        store.session = Session("reader", "abc")
        val answer = """[{"list_id":0,"title":"Reading List","type":"read"},{"list_id":null,"title":"Broken"},{"list_id":101,"title":"Mine"}]"""
        repeat(2) { server.enqueue(json(answer)) }
        val repository = lists()

        assertEquals(listOf(ReadingList(0L, "Reading List"), ReadingList(101L, "Mine")), repository.lists())
        repository.lists()
        assertEquals(1, server.requestCount)
        assertEquals("Bearer abc", server.takeRequest().headers["Authorization"])

        repository.lists(force = true)
        assertEquals(2, server.requestCount)
    }

    @Test
    fun rowsOfAList_holdWhatTheListShows() = runTest {
        store.session = Session("reader", "abc")
        server.enqueue(
            json(
                """
                {
                  "total_hits": 2, "page": 1, "per_page": 25,
                  "results": [
                    {
                      "record": {
                        "series": {"id": 42, "title": "One Piece"}, "list_id": 0, "status": {"volume": 2, "chapter": 12}
                      },
                      "metadata": {
                        "series": {
                          "series_id": 42, "title": "One Piece", "latest_chapter": 1200, "genres": [{"genre": "Action"}],
                          "image": {"url": {"original": "https://example.com/full.png", "thumb": "https://example.com/thumb.png"}}
                        },
                        "user_rating": 9.5
                      }
                    },
                    {"record": {"list_id": 0}, "metadata": null}
                  ]
                }
                """.trimIndent(),
            ),
        )
        val loaded = mutableListOf<ListEntry>()

        val rows = lists().entries(listId = 0L, onLoaded = { loaded += it }).asSnapshot()

        assertEquals(
            listOf(
                ListEntry(
                    seriesId = 42L,
                    title = "One Piece",
                    listId = 0L,
                    chapter = 12,
                    volume = 2,
                    rating = 9.5,
                    coverUrl = "https://example.com/thumb.png",
                    latestChapter = 1_200,
                    genres = listOf("Action"),
                ),
            ),
            rows,
        )
        assertEquals(rows, loaded)
        val request = server.takeRequest()
        assertEquals("/lists/0/search", request.target)
        assertEquals("""{"page":1,"perpage":25}""", checkNotNull(request.body).utf8())
    }

    @Test
    fun rowsOfARealList_haveNoCovers() = runTest {
        store.session = Session("reader", "abc")
        // The contract promises covers and genres here too, but a real list came without covers.
        val bare = """{"series_id": 1, "latest_chapter": 84}"""
        val withoutGenres = """{"series_id": 2, "image": {"url": {"thumb": "https://example.com/thumb.png"}}}"""
        val rows =
            listOf(bare, withoutGenres).mapIndexed { index, series ->
                """{"record": {"series": {"id": ${index + 1}, "title": "A"}, "list_id": 0}, "metadata": {"series": $series}}"""
            }
        server.enqueue(json("""{"total_hits": 2, "page": 1, "per_page": 25, "results": $rows}"""))

        val entries = lists().entries(listId = 0L, onLoaded = {}).asSnapshot()

        assertEquals(listOf(84, null), entries.map { it.latestChapter })
        assertEquals(listOf(null, null), entries.map { it.coverUrl })
    }

    @Test
    fun entry_isNullWhileTheSeriesIsOnNoList() = runTest {
        store.session = Session("reader", "abc")
        server.enqueue(json("""{"status":"exception","reason":"Not found"}""", code = 404))
        server.enqueue(json("""{"series":{"id":42,"title":"One Piece"},"list_id":0,"status":{"volume":2,"chapter":12}}"""))
        val repository = lists()

        assertNull(repository.entry(42L))
        val entry = repository.entry(42L)

        assertEquals(0L, entry?.listId)
        assertEquals(12, entry?.chapter)
        assertEquals(2, entry?.volume)
    }

    @Test
    fun changes_sendWholeNumbersFiveSecondsApart() = runTest {
        store.session = Session("reader", "abc")
        repeat(3) { server.enqueue(json("""{"status":"success"}""")) }
        val repository = lists()
        val startedAt = currentTime

        repository.add(seriesId = 42L, listId = 0L)
        assertEquals(startedAt, currentTime)
        repository.setChapter(listEntry(), chapter = 6)
        assertTrue(currentTime - startedAt >= 5_000L)
        repository.remove(42L)
        assertTrue(currentTime - startedAt >= 10_000L)

        val add = server.takeRequest()
        assertEquals("/lists/series", add.target)
        assertEquals("""[{"series":{"id":42},"list_id":0}]""", checkNotNull(add.body).utf8())
        val update = server.takeRequest()
        assertEquals("/lists/series/update", update.target)
        assertEquals("""[{"series":{"id":42},"list_id":0,"status":{"volume":1,"chapter":6}}]""", checkNotNull(update.body).utf8())
        val remove = server.takeRequest()
        assertEquals("/lists/series/delete", remove.target)
        assertEquals("[42]", checkNotNull(remove.body).utf8())
        // Only adding and removing change what a list contains.
        assertEquals(2, repository.membershipChanges.value)
    }

    @Test
    fun changeThatComesTooSoon_isRepeatedOnce() = runTest {
        store.session = Session("reader", "abc")
        server.enqueue(json("""{"status":"exception","reason":"Wait"}""", code = 412))
        server.enqueue(json("""{"status":"success"}"""))
        repeat(2) { server.enqueue(json("""{"status":"exception","reason":"Wait"}""", code = 412)) }
        val repository = lists()

        repository.remove(42L)
        assertEquals(2, server.requestCount)

        assertEquals(FailureKind.RATE_LIMITED, failureOf { repository.remove(42L) }.kind)
        assertEquals(4, server.requestCount)
    }

    @Test
    fun refusedRating_doesNotEndTheSession() = runTest {
        store.session = Session("reader", "abc")
        repeat(2) { server.enqueue(json("""{"status":"exception","reason":"Role"}""", code = 401)) }
        val repository = lists()

        assertNull(repository.rating(42L))
        assertEquals(FailureKind.PERMISSION, failureOf { repository.setRating(42L, 8.0) }.kind)

        assertEquals(AccountState.SignedIn("reader"), account.state.first())
        server.takeRequest()
        val change = server.takeRequest()
        assertEquals("PUT", change.method)
        assertEquals("""{"rating":8.0}""", checkNotNull(change.body).utf8())
    }

    @Test
    fun import_sendsTitlesToTheChosenList() = runTest {
        store.session = Session("reader", "abc")
        server.enqueue(json("""{"status":"success"}"""))

        lists().importTitles(listId = 1L, titles = listOf("One Piece", "Naruto"))

        val request = server.takeRequest()
        assertEquals("/lists/1/series/bulk", request.target)
        assertEquals("""[{"series_title":"One Piece"},{"series_title":"Naruto"}]""", checkNotNull(request.body).utf8())
    }

    // The virtual clock of the test also counts the pause between two changes.
    private fun TestScope.lists(): RemoteReadingListRepository = RemoteReadingListRepository(api, account, elapsedMillis = { currentTime })

    private suspend fun failureOf(block: suspend () -> Unit): AppFailure = try {
        block()
        throw AssertionError("Expected AppFailure")
    } catch (failure: AppFailure) {
        failure
    }

    private fun json(
        body: String,
        code: Int = 200,
    ): MockResponse = MockResponse
        .Builder()
        .code(code)
        .addHeader("Content-Type", "application/json")
        .body(body)
        .build()
}
