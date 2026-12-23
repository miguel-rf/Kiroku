package com.kiroku.app.data.repository

import com.kiroku.app.core.common.UiError
import com.kiroku.app.core.network.AppFailure
import com.kiroku.app.core.network.FailureKind
import com.kiroku.app.test.FakeAccountRepository
import com.kiroku.app.test.FakeReadingListRepository
import com.kiroku.app.test.listEntry
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ReadingProgressTest {
    private val account = FakeAccountRepository()
    private val repository = FakeReadingListRepository()

    @Test
    fun quickTaps_showAtOnceAndSendOnlyTheLastNumber() = runTest {
        val progress = progress()

        listOf(6, 7, 8).forEach { chapter -> progress.setChapter(listEntry(), chapter) }
        assertEquals(mapOf(42L to 8), progress.chapters.value)
        advanceTimeBy(999L)
        assertTrue(repository.requests.isEmpty())
        letChangesSettle()

        assertEquals(listOf("chapter 8 of 42"), repository.requests)
        assertEquals(mapOf(42L to 8), progress.chapters.value)
        assertNull(progress.error.value)
    }

    @Test
    fun failedChange_goesBackToTheSavedNumber() = runTest {
        repository.changeBlock = { throw AppFailure(FailureKind.OFFLINE) }
        val progress = progress()

        progress.setChapter(listEntry(), chapter = 6)
        letChangesSettle()

        assertTrue(progress.chapters.value.isEmpty())
        assertEquals(UiError.OFFLINE, progress.error.value)
        progress.dismissError()
        assertNull(progress.error.value)
    }

    @Test
    fun freshLists_replaceOnlyWhatWasSaved() = runTest {
        val progress = progress()
        progress.setChapter(listEntry(seriesId = 1L), chapter = -1)
        letChangesSettle()
        progress.setChapter(listEntry(seriesId = 2L), chapter = 9)

        progress.forgetSaved()

        // The second change is still waiting to be sent, so it keeps showing.
        assertEquals(mapOf(2L to 9), progress.chapters.value)
        letChangesSettle()
        assertEquals(listOf("chapter 0 of 1", "chapter 9 of 2"), repository.requests)
    }

    @Test
    fun numberFromTheServer_countsUnlessANewerOneIsOnItsWay() = runTest {
        val progress = progress()
        progress.confirm(seriesId = 42L, chapter = 5)
        assertEquals(mapOf(42L to 5), progress.chapters.value)

        progress.setChapter(listEntry(), chapter = 6)
        progress.confirm(seriesId = 42L, chapter = 5)
        assertEquals(mapOf(42L to 6), progress.chapters.value)

        letChangesSettle()
        progress.confirm(seriesId = 42L, chapter = null)
        assertTrue(progress.chapters.value.isEmpty())
    }

    @Test
    fun signingOut_forgetsEverythingAndSendsNothingMore() = runTest {
        val progress = progress()
        progress.setChapter(listEntry(), chapter = 6)
        runCurrent()

        account.signOut()
        letChangesSettle()

        assertTrue(progress.chapters.value.isEmpty())
        assertTrue(repository.requests.isEmpty())
        assertNull(progress.error.value)
    }

    private fun TestScope.progress(): ReadingProgress = ReadingProgress(backgroundScope, account, repository)

    private fun TestScope.letChangesSettle() {
        advanceTimeBy(1_001L)
        runCurrent()
    }
}
