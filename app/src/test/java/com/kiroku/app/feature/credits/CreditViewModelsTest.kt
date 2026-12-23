package com.kiroku.app.feature.credits

import com.kiroku.app.core.common.SectionState
import com.kiroku.app.core.common.UiError
import com.kiroku.app.core.model.CreditedSeries
import com.kiroku.app.core.network.AppFailure
import com.kiroku.app.core.network.FailureKind
import com.kiroku.app.test.FakeNetworkMonitor
import com.kiroku.app.test.FakeOnlineCatalogue
import com.kiroku.app.test.FakeSettingsStore
import com.kiroku.app.test.MainDispatcherRule
import com.kiroku.app.test.publisherProfile
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class CreditViewModelsTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val catalogue = FakeOnlineCatalogue()
    private val settings = FakeSettingsStore()

    @Test
    fun author_leavesOutTitlesTheSettingsHide() = runTest {
        catalogue.authorBlock = {
            listOf(
                CreditedSeries(id = 1L, title = "General", year = 2020, genres = listOf("Drama")),
                CreditedSeries(id = 2L, title = "Adult", year = 2019, genres = listOf("Smut")),
                CreditedSeries(id = 3L, title = "Blocked", year = 2018, genres = listOf("Lolicon")),
            )
        }
        val viewModel = AuthorViewModel(7L, catalogue, FakeNetworkMonitor(), settings)
        collect(viewModel.uiState)
        assertEquals(listOf("General"), viewModel.titles())

        settings.setShowAdultTitles(true)
        runCurrent()

        assertEquals(listOf("General", "Adult"), viewModel.titles())
        assertEquals(listOf("author 7"), catalogue.requests)
    }

    @Test
    fun author_isLoadedAgainOnlyAfterAFailure() = runTest {
        catalogue.authorBlock = { throw AppFailure(FailureKind.TIMEOUT) }
        val viewModel = AuthorViewModel(7L, catalogue, FakeNetworkMonitor(), settings)
        collect(viewModel.uiState)
        assertEquals(SectionState.Failed(UiError.TIMEOUT), viewModel.uiState.value.series)

        catalogue.authorBlock = { emptyList() }
        viewModel.retry()
        runCurrent()
        viewModel.retry()
        runCurrent()

        assertTrue(viewModel.titles().isEmpty())
        assertEquals(2, catalogue.requests.size)
    }

    @Test
    fun smallPublisher_showsItsListWithoutAsking() = runTest {
        val viewModel = PublisherViewModel(10L, catalogue, FakeNetworkMonitor(), settings)
        collect(viewModel.uiState)

        assertEquals(listOf("publisher 10", "catalogue 10"), catalogue.requests)
        assertTrue(viewModel.uiState.value.catalogue is SectionState.Loaded)
    }

    @Test
    fun largePublisher_waitsUntilTheUserAsksForItsList() = runTest {
        catalogue.publisherBlock = { publisherProfile(seriesCount = 13_170) }
        val viewModel = PublisherViewModel(10L, catalogue, FakeNetworkMonitor(), settings)
        collect(viewModel.uiState)
        assertNull(viewModel.uiState.value.catalogue)
        assertEquals(listOf("publisher 10"), catalogue.requests)

        viewModel.loadCatalogue()
        viewModel.loadCatalogue()
        runCurrent()

        assertEquals(listOf("publisher 10", "catalogue 10"), catalogue.requests)
    }

    private fun AuthorViewModel.titles(): List<String> = (uiState.value.series as SectionState.Loaded).value.map { it.title }

    private fun TestScope.collect(state: StateFlow<*>) {
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { state.collect {} }
        runCurrent()
    }
}
