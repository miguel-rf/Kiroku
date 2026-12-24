package com.kiroku.app.feature.discover

import com.kiroku.app.core.common.UiError
import com.kiroku.app.core.model.SearchSpec
import com.kiroku.app.core.model.SeriesChart
import com.kiroku.app.core.model.SeriesSummary
import com.kiroku.app.core.network.AppFailure
import com.kiroku.app.core.network.FailureKind
import com.kiroku.app.test.FakeCatalogueRepository
import com.kiroku.app.test.FakeNetworkMonitor
import com.kiroku.app.test.FakeSettingsStore
import com.kiroku.app.test.MainDispatcherRule
import com.kiroku.app.test.seriesSummary
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class DiscoverViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val repository = FakeCatalogueRepository()
    private val settings = FakeSettingsStore()

    @Test
    fun charts_areLoadedOnlyOnceTheyAreVisible() = runTest {
        val viewModel = viewModel()
        assertTrue(repository.topResultRequests.isEmpty())
        assertTrue(viewModel.chart(SeriesChart.TRENDING).isLoading)

        viewModel.onChartVisible(SeriesChart.TRENDING)
        runCurrent()

        assertEquals(listOf(SeriesChart.TRENDING), repository.topResultRequests.map { (spec) -> spec.chart })
        assertFalse(viewModel.chart(SeriesChart.TRENDING).isLoading)
    }

    @Test
    fun savedSeries_stayVisibleWhenLoadingFails() = runTest {
        repository.saveChart(SeriesChart.TOP_RATED, listOf(seriesSummary(id = 7L)))
        repository.refreshTopResultsBlock = { throw AppFailure(FailureKind.SERVER) }
        val viewModel = viewModel()

        viewModel.onChartVisible(SeriesChart.TOP_RATED)
        runCurrent()

        val chart = viewModel.chart(SeriesChart.TOP_RATED)
        assertEquals(listOf(7L), chart.series.map(SeriesSummary::id))
        assertEquals(UiError.SERVER, chart.error)
    }

    @Test
    fun reconnecting_repeatsOnlyTheChartsThatFailed() = runTest {
        repository.refreshTopResultsBlock = { spec ->
            if (spec.chart == SeriesChart.MOST_READ) throw AppFailure(FailureKind.OFFLINE)
        }
        val viewModel = viewModel()
        viewModel.onChartVisible(SeriesChart.TRENDING)
        viewModel.onChartVisible(SeriesChart.MOST_READ)
        runCurrent()
        repository.topResultRequests.clear()
        repository.refreshTopResultsBlock = {}

        viewModel.retryFailed()
        runCurrent()

        assertEquals(listOf(SeriesChart.MOST_READ), repository.topResultRequests.map { (spec) -> spec.chart })
        assertNull(viewModel.chart(SeriesChart.MOST_READ).error)
    }

    @Test
    fun refresh_lastsUntilEveryVisibleChartIsLoaded() = runTest {
        val viewModel = viewModel()
        viewModel.onChartVisible(SeriesChart.TRENDING)
        viewModel.onChartVisible(SeriesChart.NEWEST)
        runCurrent()
        repository.topResultRequests.clear()
        val slowAnswer = CompletableDeferred<Unit>()
        repository.refreshTopResultsBlock = { spec -> if (spec.chart == SeriesChart.NEWEST) slowAnswer.await() }

        viewModel.refresh()
        runCurrent()

        assertEquals(
            setOf(SeriesChart.TRENDING to true, SeriesChart.NEWEST to true),
            repository.topResultRequests.map { (spec, force) -> spec.chart to force }.toSet(),
        )
        assertTrue(viewModel.uiState.value.isRefreshing)

        slowAnswer.complete(Unit)
        runCurrent()

        assertFalse(viewModel.uiState.value.isRefreshing)
    }

    @Test
    fun adultSetting_loadsTheVisibleChartsAgain() = runTest {
        val viewModel = viewModel()
        viewModel.onChartVisible(SeriesChart.TRENDING)
        runCurrent()

        settings.setShowAdultTitles(true)
        runCurrent()

        assertEquals(listOf(false, true), repository.topResultRequests.map { (spec) -> spec.includesAdult })
        assertTrue(viewModel.uiState.value.includesAdult)
    }

    @Test
    fun tagSuggestions_waitForAPauseAndCanBeRepeated() = runTest {
        val prefixes = mutableListOf<String>()
        repository.tagsBlock = { prefix ->
            prefixes += prefix
            if (prefixes.size == 1) throw AppFailure(FailureKind.TIMEOUT)
            listOf("Time Travel")
        }
        val viewModel = viewModel()

        viewModel.updateTagText("t")
        viewModel.updateTagText("tim")
        advanceTimeBy(499L)
        runCurrent()
        assertTrue(prefixes.isEmpty())
        advanceTimeBy(1L)
        runCurrent()
        assertEquals(UiError.TIMEOUT, viewModel.tagSuggestions.value.error)

        viewModel.retryTags()
        advanceTimeBy(500L)
        runCurrent()

        assertEquals(listOf("tim", "tim"), prefixes)
        assertEquals(listOf("Time Travel"), viewModel.tagSuggestions.value.tags)
        assertEquals("tim", viewModel.tagText)
    }

    private fun TestScope.viewModel(): DiscoverViewModel {
        val viewModel = DiscoverViewModel(repository, FakeNetworkMonitor(), settings)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect {} }
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.tagSuggestions.collect {} }
        runCurrent()
        return viewModel
    }

    private fun DiscoverViewModel.chart(chart: SeriesChart): ChartUiState = uiState.value.charts.single { it.chart == chart }

    private fun FakeCatalogueRepository.saveChart(
        chart: SeriesChart,
        series: List<SeriesSummary>,
    ) {
        topResults.value += SearchSpec(chart = chart).cacheKey to series
    }
}
