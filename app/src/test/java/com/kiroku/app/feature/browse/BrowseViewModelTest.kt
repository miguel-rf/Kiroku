package com.kiroku.app.feature.browse

import com.kiroku.app.core.model.SearchSort
import com.kiroku.app.core.model.SearchSpec
import com.kiroku.app.core.model.SeriesTypeFilter
import com.kiroku.app.test.FakeCatalogueRepository
import com.kiroku.app.test.FakeNetworkMonitor
import com.kiroku.app.test.FakeSettingsStore
import com.kiroku.app.test.MainDispatcherRule
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class BrowseViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val repository = FakeCatalogueRepository()

    @Test
    fun list_startsWithWhatItWasOpenedFor() = runTest {
        val viewModel = viewModel(SearchSpec(genres = setOf("Mystery")))

        assertEquals(setOf("Mystery"), repository.searchSpecs.single().genres)
        assertFalse(viewModel.uiState.value.hasExtraFilters)
    }

    @Test
    fun clearingFilters_returnsToTheStartAndKeepsTheOrder() = runTest {
        val start = SearchSpec(genres = setOf("Mystery"))
        val viewModel = viewModel(start)
        viewModel.toggleType(SeriesTypeFilter.MANHWA)
        viewModel.selectYear(2024)
        viewModel.selectSort(SearchSort.RATING)
        advanceTimeBy(500L)
        runCurrent()
        assertEquals(2, repository.searchSpecs.size)
        assertTrue(viewModel.uiState.value.hasExtraFilters)

        viewModel.clearFilters()
        runCurrent()

        assertEquals(start.copy(sort = SearchSort.RATING), repository.searchSpecs.last())
        assertFalse(viewModel.uiState.value.hasExtraFilters)
    }

    private fun TestScope.viewModel(start: SearchSpec): BrowseViewModel {
        val viewModel = BrowseViewModel(start, repository, FakeNetworkMonitor(), FakeSettingsStore())
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect {} }
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.results.collectLatest { stream -> stream.pages.collect {} }
        }
        runCurrent()
        return viewModel
    }
}
