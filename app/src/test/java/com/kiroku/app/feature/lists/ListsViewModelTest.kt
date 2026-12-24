package com.kiroku.app.feature.lists

import com.kiroku.app.core.common.SectionState
import com.kiroku.app.core.common.UiError
import com.kiroku.app.core.model.ReadingList
import com.kiroku.app.core.network.AppFailure
import com.kiroku.app.core.network.FailureKind
import com.kiroku.app.data.repository.AccountState
import com.kiroku.app.data.repository.ReadingProgress
import com.kiroku.app.test.FakeAccountRepository
import com.kiroku.app.test.FakeCatalogueRepository
import com.kiroku.app.test.FakeNetworkMonitor
import com.kiroku.app.test.FakeReadingListRepository
import com.kiroku.app.test.FakeSettingsStore
import com.kiroku.app.test.MainDispatcherRule
import com.kiroku.app.test.listEntry
import com.kiroku.app.test.seriesSummary
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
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
class ListsViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val repository = FakeReadingListRepository()
    private val catalogue = FakeCatalogueRepository()

    @Test
    fun withoutAnAccount_nothingIsRequested() = runTest {
        val viewModel = viewModel(FakeAccountRepository(AccountState.SignedOut()))

        assertEquals(AccountState.SignedOut(), viewModel.uiState.value.account)
        assertTrue(repository.requests.isEmpty())
    }

    @Test
    fun firstList_isOpenUntilAnotherOneIsChosen() = runTest {
        val viewModel = viewModel()
        assertEquals(0L, viewModel.uiState.value.selectedListId)

        viewModel.selectList(1L)
        runCurrent()

        assertEquals(1L, viewModel.uiState.value.selectedListId)
        assertEquals(listOf("lists", "entries 0", "entries 1"), repository.requests)
    }

    @Test
    fun changedMembership_loadsTheOpenListAgain() = runTest {
        viewModel()

        repository.membershipChanges.value++
        runCurrent()

        assertEquals(listOf("lists", "entries 0", "entries 0"), repository.requests)
    }

    @Test
    fun failedLists_canBeLoadedAgain() = runTest {
        repository.listsBlock = { throw AppFailure(FailureKind.TIMEOUT) }
        val viewModel = viewModel()
        assertEquals(SectionState.Failed(UiError.TIMEOUT), viewModel.uiState.value.lists)
        assertNull(viewModel.uiState.value.selectedListId)

        repository.listsBlock = { emptyList() }
        viewModel.retryFailed()
        runCurrent()

        assertEquals(SectionState.Loaded(emptyList<Nothing>()), viewModel.uiState.value.lists)
        assertEquals(listOf("lists", "lists again"), repository.requests)
    }

    @Test
    fun reload_readsTheOpenListAgainAndKeepsTheOldNamesUntilThen() = runTest {
        repository.listsBlock = {
            delay(100L)
            listOf(ReadingList(0L, "Reading"))
        }
        val viewModel = viewModel()
        advanceTimeBy(101L)
        runCurrent()

        viewModel.reload()
        runCurrent()
        assertTrue(viewModel.uiState.value.isReloading)
        assertEquals(SectionState.Loaded(listOf(ReadingList(0L, "Reading"))), viewModel.uiState.value.lists)
        advanceTimeBy(101L)
        runCurrent()

        assertFalse(viewModel.uiState.value.isReloading)
        assertEquals(listOf("lists", "entries 0", "lists again", "entries 0"), repository.requests)
    }

    @Test
    fun reload_thatFailsKeepsTheListsAndAsksForTheOpenOneAgain() = runTest {
        val viewModel = viewModel()
        val shown = viewModel.uiState.value.lists
        assertTrue(shown is SectionState.Loaded)
        repository.listsBlock = { throw AppFailure(FailureKind.OFFLINE) }

        viewModel.reload()
        runCurrent()

        assertEquals(shown, viewModel.uiState.value.lists)
        assertFalse(viewModel.uiState.value.isReloading)
        assertEquals(listOf("lists", "entries 0", "lists again", "entries 0"), repository.requests)
    }

    @Test
    fun covers_areLoadedThreeAtATimeWithTheLatestRowsFirst() = runTest {
        catalogue.summaryBlock = { seriesId ->
            delay(100L)
            seriesSummary(seriesId)
        }
        val viewModel = viewModel()

        (1L..6L).forEach { seriesId ->
            viewModel.loadSummary(seriesId)
            runCurrent()
        }
        assertEquals(listOf(1L, 2L, 3L), catalogue.requestedSummaries)
        advanceTimeBy(101L)
        runCurrent()

        assertEquals(setOf(1L, 2L, 3L), viewModel.uiState.value.summaries.keys)
        assertEquals(listOf(1L, 2L, 3L, 6L, 5L, 4L), catalogue.requestedSummaries)
    }

    @Test
    fun cover_isLookedUpOnlyOnce() = runTest {
        val viewModel = viewModel()

        repeat(2) {
            viewModel.loadSummary(1L)
            runCurrent()
        }

        assertEquals(setOf(1L), viewModel.uiState.value.summaries.keys)
        assertEquals(listOf(1L), catalogue.requestedSummaries)
    }

    @Test
    fun coverThatCouldNotBeLoaded_canBeAskedForAgain() = runTest {
        catalogue.summaryBlock = { throw AppFailure(FailureKind.OFFLINE) }
        val viewModel = viewModel()
        viewModel.loadSummary(1L)
        runCurrent()
        assertTrue(viewModel.uiState.value.summaries.isEmpty())

        catalogue.summaryBlock = { seriesSummary(it) }
        viewModel.loadSummary(1L)
        runCurrent()

        assertEquals(setOf(1L), viewModel.uiState.value.summaries.keys)
    }

    @Test
    fun plusOne_showsAtOnceAndIsSentSoonAfter() = runTest {
        val viewModel = viewModel()

        viewModel.setChapter(listEntry(), chapter = 6)
        runCurrent()
        assertEquals(mapOf(42L to 6), viewModel.uiState.value.chapters)
        advanceTimeBy(1_001L)
        runCurrent()

        assertEquals("chapter 6 of 42", repository.requests.last())
    }

    @Test
    fun rowsThatAreLoadedAgain_replaceAnEarlierPlusOne() = runTest {
        val viewModel = viewModel()
        viewModel.setChapter(listEntry(), chapter = 6)
        advanceTimeBy(1_001L)
        runCurrent()

        // Read further on the website in the meantime.
        repository.rows = listOf(listEntry(chapter = 9))
        repository.membershipChanges.value++
        runCurrent()

        assertEquals(mapOf(42L to 9), viewModel.uiState.value.chapters)
    }

    @Test
    fun signingOut_hidesTheLists() = runTest {
        val account = FakeAccountRepository()
        val viewModel = viewModel(account)

        account.signOut()
        runCurrent()

        assertEquals(AccountState.SignedOut(), viewModel.uiState.value.account)
        assertNull(viewModel.uiState.value.selectedListId)
    }

    private fun TestScope.viewModel(account: FakeAccountRepository = FakeAccountRepository()): ListsViewModel {
        val viewModel =
            ListsViewModel(
                accountRepository = account,
                listRepository = repository,
                catalogueRepository = catalogue,
                progress = ReadingProgress(backgroundScope, account, repository),
                networkMonitor = FakeNetworkMonitor(),
                settings = FakeSettingsStore(),
            )
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect {} }
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.entries.collect {} }
        runCurrent()
        return viewModel
    }
}
