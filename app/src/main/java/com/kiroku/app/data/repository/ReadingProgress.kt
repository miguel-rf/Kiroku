package com.kiroku.app.data.repository

import com.kiroku.app.core.common.UiError
import com.kiroku.app.core.common.toUiError
import com.kiroku.app.core.model.ListEntry
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap

/**
 * Chapter changes that show at once and are sent a moment later, so tapping +1
 * five times sends one request with the final number. This belongs to the app
 * and not to a screen, because leaving the screen must not lose the last tap.
 * It also lets the lists and the page of a series show the same number.
 */
class ReadingProgress(
    private val scope: CoroutineScope,
    private val accountRepository: AccountRepository,
    private val repository: ReadingListRepository,
) {
    private val mutableChapters = MutableStateFlow<Map<Long, Int>>(emptyMap())
    private val mutableError = MutableStateFlow<UiError?>(null)

    // What the server has, as far as that is known. A change that fails goes back to it.
    private val savedChapters = ConcurrentHashMap<Long, Int>()
    private val jobs = ConcurrentHashMap<Long, Job>()
    private var signOutWatch: Job? = null

    /** The newest chapters of the series that were changed or opened. Rows of a list can be older. */
    val chapters: StateFlow<Map<Long, Int>> = mutableChapters.asStateFlow()

    /** Why the last change could not be saved. */
    val error: StateFlow<UiError?> = mutableError.asStateFlow()

    fun setChapter(
        entry: ListEntry,
        chapter: Int,
    ) {
        val seriesId = entry.seriesId
        val wanted = chapter.coerceAtLeast(0)
        show(seriesId, wanted)
        jobs[seriesId]?.cancel()
        jobs[seriesId] =
            scope.launch {
                delay(SETTLE_DELAY_MILLIS)
                try {
                    repository.setChapter(entry, wanted)
                    savedChapters[seriesId] = wanted
                    mutableError.value = null
                } catch (failure: CancellationException) {
                    throw failure
                } catch (failure: Throwable) {
                    // Showing a number that was not saved would be worse than going back.
                    showSaved(seriesId)
                    mutableError.value = failure.toUiError()
                }
            }
    }

    /**
     * Takes over the number that the server has for one series, or null when it
     * has none. A change that is still on its way there keeps showing.
     */
    fun confirm(
        seriesId: Long,
        chapter: Int?,
    ) {
        if (chapter == null) savedChapters.remove(seriesId) else savedChapters[seriesId] = chapter
        if (jobs[seriesId]?.isActive != true) showSaved(seriesId)
    }

    /** Does the same for rows of a list. They only matter where a known number would hide a newer one. */
    fun confirmRows(entries: List<ListEntry>) {
        entries
            .filter { it.seriesId in chapters.value }
            .forEach { confirm(it.seriesId, it.chapter ?: 0) }
    }

    /**
     * Stops a change that was not sent yet. Another request about the same
     * series carries the number, and this one would undo what that one does.
     */
    fun cancelPending(seriesId: Long) {
        jobs[seriesId]?.cancel()
    }

    /** Drops a change that was not saved and goes back to the number the server has. */
    fun undo(seriesId: Long) {
        cancelPending(seriesId)
        showSaved(seriesId)
    }

    fun dismissError() {
        mutableError.value = null
    }

    private fun show(
        seriesId: Long,
        chapter: Int,
    ) {
        mutableChapters.update { it + (seriesId to chapter) }
        forgetAllAfterSigningOut()
    }

    private fun showSaved(seriesId: Long) {
        val saved = savedChapters[seriesId]
        if (saved == null) mutableChapters.update { it - seriesId } else show(seriesId, saved)
    }

    /** Another account that signs in later must not see these numbers. */
    @Synchronized
    private fun forgetAllAfterSigningOut() {
        if (signOutWatch?.isActive == true) return
        signOutWatch =
            scope.launch {
                accountRepository.state.first { it is AccountState.SignedOut }
                jobs.values.forEach { it.cancel() }
                savedChapters.clear()
                mutableChapters.value = emptyMap()
                mutableError.value = null
            }
    }

    private companion object {
        const val SETTLE_DELAY_MILLIS = 1_000L
    }
}
