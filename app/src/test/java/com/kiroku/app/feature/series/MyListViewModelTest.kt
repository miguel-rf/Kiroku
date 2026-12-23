package com.kiroku.app.feature.series

import com.kiroku.app.core.common.SectionState
import com.kiroku.app.core.common.UiError
import com.kiroku.app.core.network.AppFailure
import com.kiroku.app.core.network.FailureKind
import com.kiroku.app.data.repository.AccountState
import com.kiroku.app.data.repository.ReadingProgress
import com.kiroku.app.test.FakeAccountRepository
import com.kiroku.app.test.FakeReadingListRepository
import com.kiroku.app.test.MainDispatcherRule
import com.kiroku.app.test.listEntry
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
class MyListViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val repository = FakeReadingListRepository()
    private val account = FakeAccountRepository()

    @Test
    fun series_isAddedThenMovedThenRemoved() = runTest {
        val viewModel = viewModel()
        viewModel.load()
        runCurrent()
        assertTrue(viewModel.uiState.value.isSignedIn)
        assertNull(viewModel.status().entry)

        viewModel.moveTo(1L)
        runCurrent()
        assertEquals("Wish", viewModel.status().currentList?.title)
        viewModel.moveTo(0L)
        runCurrent()
        assertEquals("Reading", viewModel.status().currentList?.title)
        viewModel.removeFromList()
        runCurrent()

        assertNull(viewModel.status().entry)
        assertEquals(listOf("lists", "add 42 to 1", "move 42 to 0", "remove 42"), repository.requests)
    }

    @Test
    fun addedSeries_startsAtTheChapterTheServerChose() = runTest {
        val viewModel = viewModel()
        viewModel.load()
        runCurrent()
        repository.changeBlock = { repository.savedEntry = listEntry(listId = 1L, chapter = 1) }

        viewModel.moveTo(1L)
        runCurrent()

        assertEquals(1, viewModel.status().entry?.chapter)
    }

    @Test
    fun removedSeries_startsOverOnTheNextList() = runTest {
        repository.savedEntry = listEntry(chapter = 5)
        val viewModel = viewModel()
        viewModel.load()
        runCurrent()
        repository.changeBlock = { repository.savedEntry = null }

        viewModel.removeFromList()
        runCurrent()
        viewModel.moveTo(1L)
        runCurrent()

        assertEquals(1L, viewModel.status().entry?.listId)
        assertNull(viewModel.status().entry?.chapter)
    }

    @Test
    fun movingASeries_keepsAChapterThatWasJustTapped() = runTest {
        repository.savedEntry = listEntry(chapter = 5)
        val viewModel = viewModel()
        viewModel.load()
        runCurrent()

        viewModel.setChapter(6)
        runCurrent()
        assertEquals(6, viewModel.status().entry?.chapter)
        viewModel.moveTo(1L)
        advanceTimeBy(5_000L)
        runCurrent()

        assertEquals(6, viewModel.status().entry?.chapter)
        assertEquals(1L, viewModel.status().entry?.listId)
        // The chapter travels with the move. Sent on its own, it would name the old list.
        assertEquals(listOf("lists", "move 42 to 1"), repository.requests)
    }

    @Test
    fun failedMove_goesBackToTheChapterThatWasSavedLast() = runTest {
        repository.savedEntry = listEntry(chapter = 5)
        val viewModel = viewModel()
        viewModel.load()
        runCurrent()
        viewModel.setChapter(8)
        advanceTimeBy(1_001L)
        runCurrent()
        repository.changeBlock = { throw AppFailure(FailureKind.SERVER) }

        viewModel.setChapter(9)
        viewModel.moveTo(1L)
        runCurrent()

        assertEquals(8, viewModel.status().entry?.chapter)
        assertEquals(0L, viewModel.status().entry?.listId)
    }

    @Test
    fun pageAndLists_showTheNumberThatWasReadLast() = runTest {
        repository.savedEntry = listEntry(chapter = 9)
        val progress = ReadingProgress(backgroundScope, account, repository)
        val viewModel = viewModel(progress)

        viewModel.load()
        runCurrent()

        assertEquals(mapOf(42L to 9), progress.chapters.value)

        progress.confirmRows(listOf(listEntry(chapter = 12)))
        runCurrent()

        assertEquals(12, viewModel.status().entry?.chapter)
    }

    @Test
    fun failedChange_keepsWhatWasThere() = runTest {
        repository.savedRating = 7.0
        repository.changeBlock = { throw AppFailure(FailureKind.PERMISSION) }
        val viewModel = viewModel()
        viewModel.load()
        runCurrent()

        viewModel.setRating(9.0)
        runCurrent()

        assertEquals(7.0, viewModel.status().rating)
        assertEquals(UiError.PERMISSION, viewModel.uiState.value.error)
        assertFalse(viewModel.uiState.value.isSaving)
    }

    @Test
    fun signingOut_forgetsWhatTheAccountShowed() = runTest {
        repository.savedEntry = listEntry()
        val viewModel = viewModel()
        viewModel.load()
        runCurrent()

        account.state.value = AccountState.SignedOut()
        runCurrent()

        assertEquals(MyListUiState(isSignedIn = false), viewModel.uiState.value)
    }

    private fun MyListViewModel.status(): ListStatus = (uiState.value.status as SectionState.Loaded).value

    private fun TestScope.viewModel(
        progress: ReadingProgress = ReadingProgress(backgroundScope, account, repository),
    ): MyListViewModel {
        val viewModel =
            MyListViewModel(
                seriesId = 42L,
                accountRepository = account,
                listRepository = repository,
                progress = progress,
            )
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect {} }
        runCurrent()
        return viewModel
    }
}
