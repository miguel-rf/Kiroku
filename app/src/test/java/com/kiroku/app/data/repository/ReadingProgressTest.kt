package com.kiroku.app.data.repository

import com.kiroku.app.core.common.UiError
import com.kiroku.app.core.network.AppFailure
import com.kiroku.app.core.network.FailureKind
import com.kiroku.app.test.FakeReadingListRepository
import com.kiroku.app.test.listEntry
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ReadingProgressTest {
    private val repository = FakeReadingListRepository()

    @Test
    fun quickTaps_showAtOnceAndSendOnlyTheLastNumber() = runTest {
        val progress = ReadingProgress(this, repository)

        listOf(6, 7, 8).forEach { chapter -> progress.setChapter(listEntry(), chapter) }
        assertEquals(mapOf(42L to 8), progress.chapters.value)
        assertTrue(repository.requests.isEmpty())
        advanceUntilIdle()

        assertEquals(listOf("chapter 8 of 42"), repository.requests)
        assertEquals(mapOf(42L to 8), progress.chapters.value)
        assertNull(progress.error.value)
    }

    @Test
    fun failedChange_goesBackToTheSavedNumber() = runTest {
        repository.changeBlock = { throw AppFailure(FailureKind.OFFLINE) }
        val progress = ReadingProgress(this, repository)

        progress.setChapter(listEntry(), chapter = 6)
        advanceUntilIdle()

        assertTrue(progress.chapters.value.isEmpty())
        assertEquals(UiError.OFFLINE, progress.error.value)
        progress.dismissError()
        assertNull(progress.error.value)
    }

    @Test
    fun freshNumbersFromTheServer_replaceOnlyWhatWasSaved() = runTest {
        val progress = ReadingProgress(this, repository)
        progress.setChapter(listEntry(seriesId = 1L), chapter = -1)
        advanceUntilIdle()
        progress.setChapter(listEntry(seriesId = 2L), chapter = 9)
        runCurrent()

        progress.forgetSaved()

        // The second change is still waiting to be sent, so it keeps showing.
        assertEquals(mapOf(2L to 9), progress.chapters.value)
        advanceUntilIdle()
        assertEquals(listOf("chapter 0 of 1", "chapter 9 of 2"), repository.requests)
    }
}
