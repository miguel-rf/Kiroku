package com.kiroku.app.feature.releases

import com.kiroku.app.core.model.ListMark
import com.kiroku.app.core.model.NewRelease
import com.kiroku.app.core.settings.AppSettings
import com.kiroku.app.test.FakeCatalogueRepository
import com.kiroku.app.test.FakeFollowRepository
import com.kiroku.app.test.FakeNetworkMonitor
import com.kiroku.app.test.FakeOnlineCatalogue
import com.kiroku.app.test.FakeReadingListRepository
import com.kiroku.app.test.FakeSettingsStore
import com.kiroku.app.test.MainDispatcherRule
import com.kiroku.app.test.followedSeries
import com.kiroku.app.test.seriesRelease
import com.kiroku.app.test.seriesSummary
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class NewReleasesViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val onlineCatalogue = FakeOnlineCatalogue()
    private val catalogue = FakeCatalogueRepository()
    private val follows = FakeFollowRepository()
    private val lists = FakeReadingListRepository()
    private val networkMonitor = FakeNetworkMonitor()

    @Test
    fun savedSeries_comeWithTheirPageAndTheOthersOnceTheyAreOnScreen() = runTest {
        onlineCatalogue.newReleases = listOf(newRelease(seriesId = 1L), newRelease(seriesId = 2L))
        catalogue.saved = listOf(seriesSummary(1L))
        val viewModel = viewModel()
        assertEquals(setOf(1L), viewModel.uiState.value.summaries.keys)

        viewModel.loadSummary(1L)
        viewModel.loadSummary(2L)
        runCurrent()

        assertEquals(setOf(1L, 2L), viewModel.uiState.value.summaries.keys)
        assertEquals(listOf(2L), catalogue.requestedSummaries)
        assertEquals(listOf("new releases"), onlineCatalogue.requests)
    }

    @Test
    fun state_saysWhatTheReaderHasToDoWithTheSeries() = runTest {
        val viewModel = viewModel()
        assertEquals(NewReleasesUiState(showsAdultTitles = true), viewModel.uiState.value)

        follows.followed.value = listOf(followedSeries(7L))
        lists.marks.value = mapOf(8L to ListMark("Reading", chapter = 5))
        networkMonitor.online.value = false
        runCurrent()

        val state = viewModel.uiState.value
        assertEquals(setOf(7L), state.followedIds)
        assertEquals(ListMark("Reading", chapter = 5), state.marks[8L])
        assertTrue(state.isOffline)
    }

    private fun TestScope.viewModel(): NewReleasesViewModel {
        val viewModel =
            NewReleasesViewModel(
                onlineCatalogue = onlineCatalogue,
                catalogueRepository = catalogue,
                followRepository = follows,
                listRepository = lists,
                networkMonitor = networkMonitor,
                settings = FakeSettingsStore(AppSettings(showAdultTitles = true)),
            )
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect {} }
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.releases.collect {} }
        runCurrent()
        return viewModel
    }

    private fun newRelease(seriesId: Long): NewRelease = NewRelease(
        seriesId = seriesId,
        seriesTitle = "Series $seriesId",
        release = seriesRelease(id = seriesId * 10L),
    )
}
