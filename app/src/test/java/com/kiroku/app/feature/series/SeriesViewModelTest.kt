package com.kiroku.app.feature.series

import com.kiroku.app.core.common.UiError
import com.kiroku.app.core.model.ContentRestriction
import com.kiroku.app.core.model.Contributor
import com.kiroku.app.core.model.CoverImage
import com.kiroku.app.core.model.Publisher
import com.kiroku.app.core.model.SeriesDetails
import com.kiroku.app.core.model.SeriesSummary
import com.kiroku.app.core.network.AppFailure
import com.kiroku.app.core.network.FailureKind
import com.kiroku.app.test.FakeCatalogueRepository
import com.kiroku.app.test.FakeFollowRepository
import com.kiroku.app.test.FakeNetworkMonitor
import com.kiroku.app.test.FakeSettingsStore
import com.kiroku.app.test.MainDispatcherRule
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SeriesViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @Test
    fun cachedContent_remainsVisibleWhenRefreshFailsOffline() = runTest {
        val repository =
            FakeCatalogueRepository().apply {
                series.value = sampleDetails()
                refreshBlock = {
                    throw AppFailure(FailureKind.OFFLINE)
                }
            }
        val networkMonitor = FakeNetworkMonitor(initialOnline = false)
        val viewModel = SeriesViewModel(SERIES_ID, repository, FakeFollowRepository(), networkMonitor, FakeSettingsStore())
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.uiState.collect()
        }

        advanceUntilIdle()
        val state = viewModel.uiState.value

        assertNotNull(state.content)
        assertEquals("One Piece", state.content?.title)
        assertEquals(UiError.OFFLINE, state.error)
        assertTrue(state.isOffline)
        assertFalse(state.isLoading)
        assertFalse(state.isRefreshing)
        assertEquals(listOf(SERIES_ID), repository.requestedSeriesIds)
    }

    @Test
    fun successfulRetry_clearsThePreviousRefreshError() = runTest {
        var failRefresh = true
        val repository =
            FakeCatalogueRepository().apply {
                series.value = sampleDetails()
                refreshBlock = {
                    if (failRefresh) throw AppFailure(FailureKind.SERVER)
                }
            }
        val viewModel = SeriesViewModel(SERIES_ID, repository, FakeFollowRepository(), FakeNetworkMonitor(), FakeSettingsStore())
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.uiState.collect()
        }
        advanceUntilIdle()
        assertEquals(UiError.SERVER, viewModel.uiState.value.error)

        failRefresh = false
        viewModel.refresh()
        runCurrent()
        advanceUntilIdle()

        assertNull(viewModel.uiState.value.error)
        assertFalse(viewModel.uiState.value.isRefreshing)
        assertEquals(2, repository.requestedSeriesIds.size)
    }

    @Test
    fun freshDetails_areShownWithoutARequestUntilTheUserAsks() = runTest {
        val repository =
            FakeCatalogueRepository().apply {
                series.value = sampleDetails()
                isSeriesFresh = true
            }
        val viewModel = SeriesViewModel(SERIES_ID, repository, FakeFollowRepository(), FakeNetworkMonitor(), FakeSettingsStore())
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.uiState.collect()
        }
        advanceUntilIdle()
        assertEquals("One Piece", viewModel.uiState.value.content?.title)
        assertFalse(viewModel.uiState.value.isRefreshing)
        assertTrue(repository.requestedSeriesIds.isEmpty())

        viewModel.refresh()
        advanceUntilIdle()

        assertEquals(listOf(SERIES_ID), repository.requestedSeriesIds)
    }

    @Test
    fun failedCacheRead_isRepeatedAfterTheNextRefresh() = runTest {
        var isCacheReadable = false
        val repository =
            FakeCatalogueRepository().apply {
                seriesFlow = {
                    if (isCacheReadable) {
                        flowOf(sampleDetails())
                    } else {
                        flow { throw IllegalStateException("Unreadable cache") }
                    }
                }
            }
        val viewModel = SeriesViewModel(SERIES_ID, repository, FakeFollowRepository(), FakeNetworkMonitor(), FakeSettingsStore())
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.uiState.collect()
        }
        advanceUntilIdle()
        assertNull(viewModel.uiState.value.content)
        assertEquals(UiError.UNKNOWN, viewModel.uiState.value.error)

        isCacheReadable = true
        viewModel.refresh()
        advanceUntilIdle()

        assertEquals("One Piece", viewModel.uiState.value.content?.title)
        assertNull(viewModel.uiState.value.error)
        assertFalse(viewModel.uiState.value.isLoading)
    }

    @Test
    fun adultTitle_isRestrictedUntilTheSettingAllowsIt() = runTest {
        val repository =
            FakeCatalogueRepository().apply {
                series.value = sampleDetails(genres = listOf("Drama", "Adult"))
                isSeriesFresh = true
            }
        val settings = FakeSettingsStore()
        val viewModel = SeriesViewModel(SERIES_ID, repository, FakeFollowRepository(), FakeNetworkMonitor(), settings)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.uiState.collect()
        }
        advanceUntilIdle()
        assertEquals(ContentRestriction.ADULT_HIDDEN, viewModel.uiState.value.restriction)

        settings.setShowAdultTitles(true)
        advanceUntilIdle()

        assertNull(viewModel.uiState.value.restriction)
    }

    @Test
    fun followButton_changesWhatIsFollowed() = runTest {
        val repository =
            FakeCatalogueRepository().apply {
                series.value = sampleDetails()
                isSeriesFresh = true
            }
        val followRepository = FakeFollowRepository()
        val viewModel = SeriesViewModel(SERIES_ID, repository, followRepository, FakeNetworkMonitor(), FakeSettingsStore())
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.uiState.collect()
        }
        advanceUntilIdle()
        assertFalse(viewModel.uiState.value.isFollowed)
        // Opening the page counts as reading what is new.
        assertEquals(listOf(SERIES_ID), followRepository.seenSeriesIds)

        viewModel.setFollowed(true)
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.isFollowed)

        viewModel.setFollowed(false)
        advanceUntilIdle()
        assertFalse(viewModel.uiState.value.isFollowed)
    }

    private fun sampleDetails(genres: List<String> = listOf("Action")): SeriesDetails = SeriesDetails(
        summary =
        SeriesSummary(
            id = SERIES_ID,
            title = "One Piece",
            url = null,
            description = "**Pirate** adventure",
            cover = CoverImage(null, null, null, null),
            type = "Manga",
            year = "1997",
            rating = 8.9,
            ratingVotes = 100,
            genres = genres,
            latestChapter = 1120,
            lastUpdatedEpochSeconds = null,
        ),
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
    )

    private companion object {
        const val SERIES_ID = 55_099_564_912L
    }
}
