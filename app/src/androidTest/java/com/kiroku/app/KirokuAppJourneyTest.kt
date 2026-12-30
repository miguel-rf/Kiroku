package com.kiroku.app

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performTextInput
import androidx.paging.PagingData
import androidx.test.platform.app.InstrumentationRegistry
import com.kiroku.app.core.designsystem.KirokuTheme
import com.kiroku.app.core.model.CommentOrder
import com.kiroku.app.core.model.Contributor
import com.kiroku.app.core.model.CreditedSeries
import com.kiroku.app.core.model.FollowedSeries
import com.kiroku.app.core.model.ListEntry
import com.kiroku.app.core.model.ListKind
import com.kiroku.app.core.model.ListMark
import com.kiroku.app.core.model.ListSort
import com.kiroku.app.core.model.NewRelease
import com.kiroku.app.core.model.OfficialSource
import com.kiroku.app.core.model.Publisher
import com.kiroku.app.core.model.PublisherCatalogue
import com.kiroku.app.core.model.PublisherProfile
import com.kiroku.app.core.model.ReadingList
import com.kiroku.app.core.model.RecentSearch
import com.kiroku.app.core.model.Review
import com.kiroku.app.core.model.ScoreVotes
import com.kiroku.app.core.model.SearchSpec
import com.kiroku.app.core.model.SeriesComment
import com.kiroku.app.core.model.SeriesDetails
import com.kiroku.app.core.model.SeriesRelease
import com.kiroku.app.core.model.SeriesSummary
import com.kiroku.app.core.model.TextPart
import com.kiroku.app.core.network.AppFailure
import com.kiroku.app.core.network.FailureKind
import com.kiroku.app.core.network.NetworkMonitor
import com.kiroku.app.core.settings.AppSettings
import com.kiroku.app.core.settings.SettingsStore
import com.kiroku.app.data.repository.AccountRepository
import com.kiroku.app.data.repository.AccountState
import com.kiroku.app.data.repository.CatalogueRepository
import com.kiroku.app.data.repository.FollowRepository
import com.kiroku.app.data.repository.OnlineCatalogue
import com.kiroku.app.data.repository.ReadingListRepository
import com.kiroku.app.data.repository.ReadingProgress
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import org.junit.Rule
import org.junit.Test
import java.util.concurrent.atomic.AtomicInteger

class KirokuAppJourneyTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun searchResult_opensCachedDetailsAndUsesExpectedPaneNavigation() {
        val repository = JourneyRepository()
        setAppContent(container(repository))

        openCachedResult()

        assertCachedDetailsDisplayed()
        if (isListDetailWindow()) {
            composeRule.onNode(hasContentDescription("Back")).assertDoesNotExist()
            composeRule.onNode(hasSetTextAction()).assertIsDisplayed()
        } else {
            composeRule.onNode(hasContentDescription("Back")).performClick()
            composeRule.onNode(hasSetTextAction()).assertIsDisplayed()
        }
    }

    @Test
    fun selectedSeries_survivesSavedInstanceStateRestore() {
        val repository = JourneyRepository()
        val restorationTester = StateRestorationTester(composeRule)
        restorationTester.setContent {
            AppUnderTest(container(repository))
        }

        openCachedResult()
        assertCachedDetailsDisplayed()

        restorationTester.emulateSavedInstanceStateRestore()

        assertCachedDetailsDisplayed()
        val backButton = composeRule.onNode(hasContentDescription("Back"))
        if (isListDetailWindow()) {
            backButton.assertDoesNotExist()
        } else {
            backButton.assertIsDisplayed()
        }
    }

    @Test
    fun cachedDetailsRemainVisibleOfflineAndRetryRecovers() {
        val repository = JourneyRepository(refreshShouldFail = true)
        val isOnline = MutableStateFlow(false)
        setAppContent(container(repository, isOnline))

        openCachedResult()
        assertCachedDetailsDisplayed()
        waitForRefreshFailure()

        repository.refreshShouldFail = false
        composeRule.onNode(hasText("Try again") and hasClickAction()).performClick()

        composeRule.waitUntil(timeoutMillis = 5_000L) {
            repository.refreshAttempts.get() >= 2 && !isShown("Try again")
        }
        assertCachedDetailsDisplayed()
    }

    @Test
    fun reconnecting_refreshesDetailsThatFailedOffline() {
        val repository = JourneyRepository(refreshShouldFail = true)
        val isOnline = MutableStateFlow(false)
        setAppContent(container(repository, isOnline))

        openCachedResult()
        waitForRefreshFailure()

        repository.refreshShouldFail = false
        isOnline.value = true

        composeRule.waitUntil(timeoutMillis = 5_000L) {
            repository.refreshAttempts.get() >= 2 &&
                !isShown("Try again") &&
                !isShown("Offline · showing saved content")
        }
        assertCachedDetailsDisplayed()
    }

    @Test
    fun newRelease_opensItsSeriesAndLeadsBackToTheOthers() {
        setAppContent(container(JourneyRepository()))

        composeRule.onNode(hasText("New releases") and hasClickAction()).performClick()
        composeRule.waitUntil(timeoutMillis = 5_000L) { isShown("Chapter 1121") }
        composeRule.onNode(hasText("One Piece") and hasClickAction()).performClick()
        assertCachedDetailsDisplayed()
        composeRule.onNode(hasContentDescription("Back")).performClick()

        composeRule.onNode(hasText("Chapter 1121")).assertIsDisplayed()
    }

    @Test
    fun listsTab_offersToSignInWithoutAskingForAnything() {
        setAppContent(container(JourneyRepository()))

        composeRule.onNode(hasText("My lists") and hasClickAction()).performClick()
        composeRule.onNode(hasText("Your reading lists")).assertIsDisplayed()
        composeRule.onNode(hasText("Sign in") and hasClickAction()).performClick()

        composeRule.onNode(hasText("Password")).assertIsDisplayed()
    }

    private fun setAppContent(container: AppContainer) {
        composeRule.setContent { AppUnderTest(container) }
    }

    @androidx.compose.runtime.Composable
    private fun AppUnderTest(container: AppContainer) {
        KirokuTheme(dynamicColor = false) {
            KirokuApp(
                container = container,
                onExit = {},
            )
        }
    }

    private fun hasPaneTitle(title: String): SemanticsMatcher = SemanticsMatcher.expectValue(SemanticsProperties.PaneTitle, title)

    private fun waitForRefreshFailure() {
        composeRule.waitUntil(timeoutMillis = 5_000L) {
            isShown("Offline · showing saved content") && isShown("Try again")
        }
    }

    private fun isShown(text: String): Boolean = composeRule
        .onAllNodes(hasText(text))
        .fetchSemanticsNodes()
        .isNotEmpty()

    private fun openCachedResult() {
        composeRule.onNode(hasText("Search") and hasClickAction()).performClick()
        composeRule.onNode(hasSetTextAction()).performTextInput("One Piece")
        composeRule.onNode(hasSetTextAction()).performImeAction()
        composeRule.waitUntil(timeoutMillis = 5_000L) {
            composeRule
                .onAllNodes(
                    hasText("One Piece") and
                        hasClickAction() and
                        hasSetTextAction().not(),
                )
                .fetchSemanticsNodes()
                .isNotEmpty()
        }
        composeRule
            .onNode(
                hasText("One Piece") and
                    hasClickAction() and
                    hasSetTextAction().not(),
            )
            .performClick()
    }

    private fun assertCachedDetailsDisplayed() {
        composeRule.onNode(hasPaneTitle("Series details")).assertIsDisplayed()
        composeRule.onNode(hasText("No cover available")).assertIsDisplayed()
    }

    private fun container(
        repository: JourneyRepository,
        isOnline: Flow<Boolean> = flowOf(true),
    ): AppContainer = object : AppContainer {
        override val catalogueRepository: CatalogueRepository = repository
        override val followRepository: FollowRepository = JourneyFollowRepository()
        override val onlineCatalogue: OnlineCatalogue =
            object : OnlineCatalogue {
                override suspend fun officialSources(seriesId: Long): List<OfficialSource> = emptyList()

                override suspend fun seriesByAuthor(authorId: Long): List<CreditedSeries> = emptyList()

                override suspend fun publisher(publisherId: Long): PublisherProfile = error("Not opened in these tests")

                override suspend fun publisherCatalogue(publisherId: Long): PublisherCatalogue = error("Not opened in these tests")

                override fun newReleases(onLoaded: suspend (List<NewRelease>) -> Unit): Flow<PagingData<NewRelease>> = flowOf(wholeList(listOf(NEW_RELEASE)))

                override fun releaseHistory(seriesId: Long): Flow<PagingData<SeriesRelease>> = flowOf(PagingData.empty())

                override fun reviews(seriesId: Long): Flow<PagingData<Review>> = flowOf(PagingData.empty())

                override suspend fun reviewText(reviewId: Long): List<TextPart> = error("Not opened in these tests")

                override fun comments(
                    seriesId: Long,
                    order: CommentOrder,
                ): Flow<PagingData<SeriesComment>> = flowOf(PagingData.empty())

                override suspend fun scoreVotes(seriesId: Long): List<ScoreVotes> = emptyList()
            }
        override val accountRepository: AccountRepository = SignedOutAccount()
        override val readingLists: ReadingListRepository = NoReadingLists()
        override val readingProgress =
            ReadingProgress(CoroutineScope(Dispatchers.Default), accountRepository, readingLists)
        override val networkMonitor: NetworkMonitor =
            object : NetworkMonitor {
                override val isOnline: Flow<Boolean> = isOnline
            }
        override val settings: SettingsStore =
            object : SettingsStore {
                override val current = MutableStateFlow(AppSettings())

                override fun setShowAdultTitles(show: Boolean) = Unit

                override fun setChapterAlerts(enabled: Boolean) = Unit

                override fun setWallpaperColors(enabled: Boolean) = Unit
            }
    }

    private fun isListDetailWindow(): Boolean = InstrumentationRegistry
        .getInstrumentation()
        .targetContext
        .resources
        .configuration
        .screenWidthDp >= 600

    private class JourneyRepository(
        @Volatile var refreshShouldFail: Boolean = false,
    ) : CatalogueRepository {
        val refreshAttempts = AtomicInteger()

        private val summary =
            SeriesSummary(
                id = SERIES_ID,
                title = "One Piece",
                url = null,
                description = "A pirate adventure",
                cover = null,
                type = "Manga",
                year = "1997",
                rating = 8.9,
                ratingVotes = 100,
                genres = listOf("Action"),
                latestChapter = 1120,
                lastUpdatedEpochSeconds = null,
            )
        private val detail =
            MutableStateFlow<SeriesDetails?>(
                SeriesDetails(
                    summary = summary,
                    alternativeTitles = listOf("ONE PIECE"),
                    categories = listOf("Pirates"),
                    contributors =
                    listOf(
                        Contributor(
                            id = 7L,
                            name = "Eiichiro Oda",
                            role = "Author",
                            url = null,
                        ),
                    ),
                    publishers =
                    listOf(
                        Publisher(
                            id = 10L,
                            name = "Shueisha",
                            type = "Original",
                            notes = null,
                            url = null,
                        ),
                    ),
                    status = "Ongoing",
                    licensed = true,
                    completed = false,
                    isFullDetailCached = true,
                ),
            )

        override fun search(spec: SearchSpec): Flow<PagingData<SeriesSummary>> {
            check(spec.normalizedQuery == "One Piece") { "Unexpected search query: ${spec.query}" }
            check(spec.types.isEmpty()) { "Unexpected search types: ${spec.types}" }
            check(spec.filters.isEmpty()) { "Unexpected search filters: ${spec.filters}" }
            return flowOf(PagingData.from(listOf(summary)))
        }

        override fun observeTopResults(
            spec: SearchSpec,
            limit: Int,
        ): Flow<List<SeriesSummary>> = flowOf(emptyList())

        override suspend fun refreshTopResults(
            spec: SearchSpec,
            force: Boolean,
        ) = Unit

        override suspend fun suggestTags(prefix: String): List<String> = emptyList()

        override fun observeRecentSearches(): Flow<List<RecentSearch>> = flowOf(emptyList())

        override suspend fun recordRecentSearch(query: String) = Unit

        override suspend fun summary(seriesId: Long): SeriesSummary = summary

        override suspend fun savedSummaries(seriesIds: Collection<Long>): List<SeriesSummary> = emptyList()

        override suspend fun removeRecentSearch(query: String) = Unit

        override suspend fun clearRecentSearches() = Unit

        override fun observeSeries(seriesId: Long): Flow<SeriesDetails?> {
            check(seriesId == SERIES_ID) { "Unexpected selected series ID: $seriesId" }
            return detail
        }

        override suspend fun hasFreshSeries(seriesId: Long): Boolean = false

        override suspend fun refreshSeries(seriesId: Long) {
            check(seriesId == SERIES_ID) { "Unexpected refreshed series ID: $seriesId" }
            refreshAttempts.incrementAndGet()
            if (refreshShouldFail) {
                throw AppFailure(FailureKind.OFFLINE, "Device validation offline fixture")
            }
        }
    }

    private class SignedOutAccount : AccountRepository {
        override val state: Flow<AccountState> = flowOf(AccountState.SignedOut())

        override suspend fun signIn(
            username: String,
            password: String,
        ) = Unit

        override suspend fun signOut() = Unit
    }

    /** Nobody signs in here, so no list may ever be asked for. */
    private class NoReadingLists : ReadingListRepository {
        override val membershipChanges = MutableStateFlow(0)
        override val marks = flowOf(emptyMap<Long, ListMark>())

        override suspend fun lists(force: Boolean): List<ReadingList> = notExpected()

        override suspend fun createList(
            title: String,
            kind: ListKind,
        ) = notExpected()

        override suspend fun renameList(
            list: ReadingList,
            title: String,
        ) = notExpected()

        override suspend fun deleteList(list: ReadingList) = notExpected()

        override suspend fun sortList(
            list: ReadingList,
            sort: ListSort,
        ) = notExpected()

        override fun entries(
            listId: Long,
            search: String,
            onLoaded: suspend (List<ListEntry>) -> Unit,
        ): Flow<PagingData<ListEntry>> = notExpected()

        override suspend fun entry(seriesId: Long): ListEntry? = notExpected()

        override suspend fun add(
            seriesId: Long,
            listId: Long,
        ) = notExpected()

        override suspend fun move(
            entry: ListEntry,
            listId: Long,
        ) = notExpected()

        override suspend fun remove(seriesId: Long) = notExpected()

        override suspend fun setChapter(
            entry: ListEntry,
            chapter: Int,
        ) = notExpected()

        override suspend fun rating(seriesId: Long): Double? = notExpected()

        override suspend fun setRating(
            seriesId: Long,
            rating: Double?,
        ) = notExpected()

        override suspend fun importTitles(
            listId: Long,
            titles: List<String>,
        ) = notExpected()

        private fun notExpected(): Nothing = error("Requested without an account")
    }

    private class JourneyFollowRepository : FollowRepository {
        override val followed = MutableStateFlow<List<FollowedSeries>>(emptyList())
        override val lastCheckedAtEpochMillis = flowOf<Long?>(null)

        override fun isFollowed(seriesId: Long): Flow<Boolean> = flowOf(false)

        override suspend fun follow(seriesId: Long) = Unit

        override suspend fun unfollow(seriesId: Long) = Unit

        override suspend fun markSeen(seriesId: Long) = Unit

        override suspend fun markAllSeen() = Unit

        override suspend fun checkForReleases(maxAgeMillis: Long): Set<Long> = emptySet()
    }

    private companion object {
        const val SERIES_ID = 55_099_564_912L
        val NEW_RELEASE =
            NewRelease(
                seriesId = SERIES_ID,
                seriesTitle = "One Piece",
                release = SeriesRelease(id = 1L, volume = null, chapter = "1121", groups = emptyList(), day = "2026-12-30"),
            )
    }
}
