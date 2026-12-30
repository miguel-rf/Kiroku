package com.kiroku.app.data.repository

import com.kiroku.app.test.FakeCatalogueRepository
import com.kiroku.app.test.seriesSummary
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The order of the requests is tested with the lists, which use this. */
@OptIn(ExperimentalCoroutinesApi::class)
class SummaryLookupTest {
    private val repository = FakeCatalogueRepository()

    @Test
    fun savedSeries_costNoRequest() = runTest {
        repository.saved = listOf(seriesSummary(1L), seriesSummary(2L))
        val lookup = SummaryLookup(backgroundScope, repository)

        lookup.addSaved(listOf(1L, 3L))
        assertEquals(setOf(1L), lookup.summaries.value.keys)
        lookup.request(1L)
        lookup.request(3L)
        runCurrent()

        assertEquals(setOf(1L, 3L), lookup.summaries.value.keys)
        assertEquals(listOf(3L), repository.requestedSummaries)
    }

    @Test
    fun rowsThatOnlyFlewPast_areLeftOutUntilTheyComeBack() = runTest {
        repository.summaryBlock = { seriesId ->
            delay(100L)
            seriesSummary(seriesId)
        }
        val lookup = SummaryLookup(backgroundScope, repository)

        // Three are looked up at once and twenty can wait, so the seven after the first three lose their place.
        (1L..30L).forEach { seriesId ->
            lookup.request(seriesId)
            runCurrent()
        }
        advanceTimeBy(1_000L)
        assertEquals((1L..3L) + (11L..30L), lookup.summaries.value.keys.sorted())

        lookup.request(4L)
        advanceTimeBy(101L)
        runCurrent()
        assertTrue(4L in lookup.summaries.value)
    }
}
