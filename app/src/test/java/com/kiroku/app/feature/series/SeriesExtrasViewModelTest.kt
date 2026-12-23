package com.kiroku.app.feature.series

import com.kiroku.app.core.common.SectionState
import com.kiroku.app.core.common.UiError
import com.kiroku.app.core.model.OfficialSource
import com.kiroku.app.core.model.ScoreVotes
import com.kiroku.app.core.network.AppFailure
import com.kiroku.app.core.network.FailureKind
import com.kiroku.app.test.FakeOnlineCatalogue
import com.kiroku.app.test.MainDispatcherRule
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SeriesExtrasViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val catalogue = FakeOnlineCatalogue()
    private val viewModel = SeriesExtrasViewModel(seriesId = 42L, catalogue = catalogue)

    @Test
    fun sources_areRequestedOnceWhenTheyAreNeeded() = runTest {
        advanceUntilIdle()
        assertNull(viewModel.sections.value.officialSources)
        val sources = listOf(OfficialSource("Viz", "https://viz.example"))
        catalogue.sourcesBlock = { sources }

        viewModel.loadOfficialSources()
        viewModel.loadOfficialSources()
        assertEquals(SectionState.Loading, viewModel.sections.value.officialSources)
        advanceUntilIdle()
        viewModel.loadOfficialSources()
        advanceUntilIdle()

        assertEquals(SectionState.Loaded(sources), viewModel.sections.value.officialSources)
        assertEquals(listOf("sources 42"), catalogue.requests)
    }

    @Test
    fun sections_loadIndependently() = runTest {
        catalogue.scoreVotesBlock = { listOf(ScoreVotes(score = 10, votes = 3)) }

        viewModel.loadScoreVotes()
        advanceUntilIdle()

        assertEquals(SectionState.Loaded(listOf(ScoreVotes(score = 10, votes = 3))), viewModel.sections.value.scoreVotes)
        assertNull(viewModel.sections.value.officialSources)
        assertEquals(listOf("votes 42"), catalogue.requests)
    }

    @Test
    fun failedSection_isRepeatedOnlyWhileItIsMissing() = runTest {
        viewModel.retryFailed()
        advanceUntilIdle()
        assertEquals(emptyList<String>(), catalogue.requests)

        catalogue.sourcesBlock = { throw AppFailure(FailureKind.OFFLINE) }
        viewModel.loadOfficialSources()
        advanceUntilIdle()
        assertEquals(SectionState.Failed(UiError.OFFLINE), viewModel.sections.value.officialSources)

        catalogue.sourcesBlock = { emptyList() }
        viewModel.retryFailed()
        advanceUntilIdle()
        viewModel.retryFailed()
        advanceUntilIdle()

        assertEquals(SectionState.Loaded(emptyList<OfficialSource>()), viewModel.sections.value.officialSources)
        assertEquals(2, catalogue.requests.size)
    }
}
