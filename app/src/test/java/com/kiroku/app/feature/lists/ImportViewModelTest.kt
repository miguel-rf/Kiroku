package com.kiroku.app.feature.lists

import com.kiroku.app.core.common.UiError
import com.kiroku.app.core.network.AppFailure
import com.kiroku.app.core.network.FailureKind
import com.kiroku.app.test.FakeReadingListRepository
import com.kiroku.app.test.MainDispatcherRule
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ImportViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val repository = FakeReadingListRepository()

    @Test
    fun pastedText_becomesOneTitlePerLine() {
        assertEquals(listOf("One Piece", "Naruto"), "One Piece\r\n\n  Naruto \none piece\n".toImportTitles())
    }

    @Test
    fun import_goesToTheChosenListAndReportsHowManyWereSent() = runTest {
        val viewModel = ImportViewModel(repository)
        advanceUntilIdle()
        assertEquals(0L, viewModel.uiState.value.selectedListId)

        viewModel.selectList(1L)
        viewModel.importTitles(listOf("One Piece", "Naruto"))
        advanceUntilIdle()

        assertEquals(listOf("lists", "import 2 to 1"), repository.requests)
        assertEquals(2, viewModel.uiState.value.importedCount)
    }

    @Test
    fun failedImport_saysWhyAndCountsNothing() = runTest {
        repository.changeBlock = { throw AppFailure(FailureKind.VALIDATION) }
        val viewModel = ImportViewModel(repository)
        advanceUntilIdle()

        viewModel.importTitles(listOf("One Piece"))
        advanceUntilIdle()

        assertEquals(UiError.VALIDATION, viewModel.uiState.value.error)
        assertNull(viewModel.uiState.value.importedCount)
    }
}
