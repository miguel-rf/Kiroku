package com.kiroku.app.feature.lists

import com.kiroku.app.core.common.SectionState
import com.kiroku.app.core.common.UiError
import com.kiroku.app.core.model.ListKind
import com.kiroku.app.core.model.ListSort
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
import kotlinx.coroutines.flow.collectLatest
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
    fun search_startsAfterAPauseAndEndsAtOnce() = runTest {
        val viewModel = viewModel()

        viewModel.updateSearch("pie")
        advanceTimeBy(400L)
        viewModel.updateSearch(" piece ")
        assertEquals(" piece ", viewModel.searchText)
        advanceTimeBy(501L)
        runCurrent()
        assertEquals(listOf("lists", "entries 0", "entries 0 with piece"), repository.requests)

        viewModel.updateSearch(null)
        runCurrent()
        assertNull(viewModel.searchText)
        assertEquals(listOf("lists", "entries 0", "entries 0 with piece", "entries 0"), repository.requests)
    }

    @Test
    fun anotherOrder_isSavedBeforeTheListIsReadAgain() = runTest {
        var sort = ListSort.TITLE
        repository.listsBlock = { listOf(ReadingList(0L, "Reading", sort = sort)) }
        repository.changeBlock = { sort = ListSort.UNREAD }
        val viewModel = viewModel()

        // The first one is the order the list has already.
        viewModel.sortList(ListSort.TITLE)
        viewModel.sortList(ListSort.UNREAD)
        runCurrent()

        assertEquals(ListSort.UNREAD, viewModel.uiState.value.selectedList?.sort)
        assertEquals(listOf("lists", "entries 0", "sort 0 by UNREAD", "lists", "entries 0"), repository.requests)
    }

    @Test
    fun newList_isMadeOnceAndThenOpen() = runTest {
        val lists = mutableListOf(ReadingList(0L, "Reading"))
        repository.listsBlock = { lists.toList() }
        repository.changeBlock = {
            delay(100L)
            lists += ReadingList(101L, "Weekend", isOwn = true)
        }
        val viewModel = viewModel()

        repeat(2) {
            viewModel.createList("Weekend", ListKind.WISH)
            runCurrent()
        }
        assertTrue(viewModel.uiState.value.isChangingLists)
        advanceTimeBy(101L)
        runCurrent()

        assertFalse(viewModel.uiState.value.isChangingLists)
        assertEquals("Weekend", viewModel.uiState.value.selectedList?.title)
        assertEquals(listOf("create Weekend as WISH"), repository.requests.filter { it.startsWith("create") })
        assertEquals("entries 101", repository.requests.last())
    }

    @Test
    fun ownList_isRenamedAndDeleted() = runTest {
        var lists = listOf(ReadingList(0L, "Reading"), ReadingList(101L, "Mine", isOwn = true))
        repository.listsBlock = { lists }
        val viewModel = viewModel()
        viewModel.selectList(101L)
        runCurrent()

        repository.changeBlock = { lists = listOf(lists.first(), lists.last().copy(title = "Ours")) }
        viewModel.renameList("Ours")
        runCurrent()
        assertEquals("Ours", viewModel.uiState.value.selectedList?.title)
        repository.changeBlock = { lists = lists.take(1) }
        viewModel.deleteList()
        runCurrent()

        assertEquals("Reading", viewModel.uiState.value.selectedList?.title)
        assertTrue(repository.requests.containsAll(listOf("rename 101 to Ours", "delete 101")))
        assertEquals("entries 0", repository.requests.last())
    }

    @Test
    fun listThatCouldNotBeChanged_staysAsItWas() = runTest {
        repository.changeBlock = { throw AppFailure(FailureKind.OFFLINE) }
        val viewModel = viewModel()
        val shown = viewModel.uiState.value.lists

        viewModel.sortList(ListSort.UNREAD)
        runCurrent()

        assertEquals(UiError.OFFLINE, viewModel.uiState.value.changeError)
        assertEquals(shown, viewModel.uiState.value.lists)
        assertEquals(listOf("lists", "entries 0", "sort 0 by UNREAD"), repository.requests)
        viewModel.dismissError()
        runCurrent()
        assertNull(viewModel.uiState.value.changeError)
    }

    @Test
    fun savedCovers_showWithoutARequest() = runTest {
        repository.rows = listOf(listEntry())
        catalogue.saved = listOf(seriesSummary(42L))

        val viewModel = viewModel()
        viewModel.loadSummary(42L)
        runCurrent()

        assertEquals(setOf(42L), viewModel.uiState.value.summaries.keys)
        assertTrue(catalogue.requestedSummaries.isEmpty())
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
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.entries.collectLatest { stream -> stream.pages.collect {} }
        }
        runCurrent()
        return viewModel
    }
}
