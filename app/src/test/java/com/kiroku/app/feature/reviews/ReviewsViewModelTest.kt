package com.kiroku.app.feature.reviews

import com.kiroku.app.core.common.SectionState
import com.kiroku.app.core.common.UiError
import com.kiroku.app.core.model.TextPart
import com.kiroku.app.core.network.AppFailure
import com.kiroku.app.core.network.FailureKind
import com.kiroku.app.test.FakeOnlineCatalogue
import com.kiroku.app.test.MainDispatcherRule
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ReviewsViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val catalogue = FakeOnlineCatalogue()

    @Test
    fun wholeText_isLoadedForOneReviewAndCanBeRetried() = runTest {
        val viewModel = ReviewsViewModel(seriesId = 42L, catalogue = catalogue)
        assertTrue(viewModel.texts.value.isEmpty())

        catalogue.reviewTextBlock = { throw AppFailure(FailureKind.SERVER) }
        viewModel.loadText(1L)
        advanceUntilIdle()
        assertEquals(mapOf(1L to SectionState.Failed(UiError.SERVER)), viewModel.texts.value)

        val wholeText = listOf(TextPart("Whole text"))
        catalogue.reviewTextBlock = { wholeText }
        viewModel.loadText(1L)
        advanceUntilIdle()
        viewModel.loadText(1L)
        advanceUntilIdle()

        assertEquals(mapOf(1L to SectionState.Loaded(wholeText)), viewModel.texts.value)
        assertEquals(listOf("review 1", "review 1"), catalogue.requests)
    }
}
