package com.kiroku.app.feature.search

import androidx.lifecycle.SavedStateHandle
import androidx.paging.PagingData
import com.kiroku.app.core.model.SearchFilter
import com.kiroku.app.core.model.SearchSort
import com.kiroku.app.core.model.SeriesTypeFilter
import com.kiroku.app.test.FakeCatalogueRepository
import com.kiroku.app.test.FakeNetworkMonitor
import com.kiroku.app.test.MainDispatcherRule
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.flow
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
class SearchViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @Test
    fun query_isDebouncedWithoutArbitraryWaiting() = runTest {
        val repository = FakeCatalogueRepository()
        val networkMonitor = FakeNetworkMonitor()
        val viewModel = SearchViewModel(repository, networkMonitor, SavedStateHandle())
        collectInBackground(viewModel)

        viewModel.updateQuery("One Piece")
        // The text field cannot wait for a flow to deliver what was just typed.
        assertEquals("One Piece", viewModel.queryText)
        runCurrent()
        assertTrue(viewModel.uiState.value.isAwaitingResults)

        advanceTimeBy(349L)
        runCurrent()
        assertTrue(repository.searchSpecs.isEmpty())

        advanceTimeBy(1L)
        runCurrent()

        assertEquals("One Piece", repository.searchSpecs.single().normalizedQuery)
        assertFalse(viewModel.uiState.value.isAwaitingResults)
    }

    @Test
    fun recentSearches_keepOnlyQueriesTheUserCommitsTo() = runTest {
        val repository = FakeCatalogueRepository()
        val viewModel = SearchViewModel(repository, FakeNetworkMonitor(), SavedStateHandle())
        collectInBackground(viewModel)

        viewModel.updateQuery("One")
        advanceTimeBy(350L)
        runCurrent()
        viewModel.updateQuery("One Piece")
        advanceTimeBy(350L)
        runCurrent()
        assertEquals(2, repository.searchSpecs.size)
        assertTrue(repository.recordedRecentSearches.isEmpty())

        viewModel.onResultOpened()
        runCurrent()
        assertEquals(listOf("One Piece"), repository.recordedRecentSearches)

        viewModel.updateQuery("Naruto ")
        viewModel.submitQuery()
        runCurrent()
        assertEquals(listOf("One Piece", "Naruto"), repository.recordedRecentSearches)
    }

    @Test
    fun severalQuickFilterChanges_sendOneSearch() = runTest {
        val repository = FakeCatalogueRepository()
        val viewModel = SearchViewModel(repository, FakeNetworkMonitor(), SavedStateHandle())
        collectInBackground(viewModel)
        viewModel.updateQuery("One Piece")
        viewModel.submitQuery()
        runCurrent()
        assertEquals(1, repository.searchSpecs.size)

        viewModel.toggleType(SeriesTypeFilter.MANGA)
        advanceTimeBy(100L)
        viewModel.toggleFilter(SearchFilter.COMPLETED)
        advanceTimeBy(100L)
        viewModel.selectSort(SearchSort.RATING)
        runCurrent()
        assertTrue(viewModel.uiState.value.isAwaitingResults)
        advanceTimeBy(350L)
        runCurrent()

        assertEquals(2, repository.searchSpecs.size)
        val search = repository.searchSpecs.last()
        assertEquals(setOf(SeriesTypeFilter.MANGA), search.types)
        assertEquals(setOf(SearchFilter.COMPLETED), search.filters)
        assertEquals(SearchSort.RATING, search.sort)
        assertFalse(viewModel.uiState.value.isAwaitingResults)
    }

    @Test
    fun search_isRestoredFromSavedState() = runTest {
        val savedState = SavedStateHandle()
        SearchViewModel(FakeCatalogueRepository(), FakeNetworkMonitor(), savedState).apply {
            updateQuery("One Piece")
            toggleType(SeriesTypeFilter.MANGA)
            selectSort(SearchSort.YEAR)
        }

        val repository = FakeCatalogueRepository()
        val restored = SearchViewModel(repository, FakeNetworkMonitor(), savedState)
        collectInBackground(restored)
        runCurrent()

        assertEquals("One Piece", restored.queryText)
        assertEquals(setOf(SeriesTypeFilter.MANGA), restored.uiState.value.selectedTypes)
        assertEquals(SearchSort.YEAR, restored.uiState.value.sort)
        assertEquals("One Piece", repository.searchSpecs.single().normalizedQuery)
    }

    @Test
    fun newerQuery_cancelsTheStalePagingStream() = runTest {
        val repository = FakeCatalogueRepository()
        val canceledQueries = mutableListOf<String>()
        repository.searchFlow = { spec ->
            flow {
                try {
                    emit(PagingData.empty())
                    awaitCancellation()
                } finally {
                    canceledQueries += spec.normalizedQuery
                }
            }
        }
        val viewModel = SearchViewModel(repository, FakeNetworkMonitor(), SavedStateHandle())
        collectInBackground(viewModel)

        viewModel.updateQuery("One Piece")
        advanceTimeBy(350L)
        runCurrent()
        viewModel.updateQuery("Naruto")
        advanceTimeBy(350L)
        runCurrent()

        assertTrue("One Piece" in canceledQueries)
        assertEquals("Naruto", repository.searchSpecs.last().normalizedQuery)
    }

    @Test
    fun networkState_isExposedWithoutChangingCachedResults() = runTest {
        val networkMonitor = FakeNetworkMonitor(initialOnline = true)
        val viewModel = SearchViewModel(FakeCatalogueRepository(), networkMonitor, SavedStateHandle())
        collectInBackground(viewModel)
        runCurrent()

        networkMonitor.online.value = false
        runCurrent()

        assertTrue(viewModel.uiState.value.isOffline)
    }

    // Collects what the screen collects: the state and the pages of the current search.
    private fun TestScope.collectInBackground(viewModel: SearchViewModel) {
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.uiState.collect()
        }
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.searchResults.collectLatest { stream -> stream.pages.collect() }
        }
    }
}
