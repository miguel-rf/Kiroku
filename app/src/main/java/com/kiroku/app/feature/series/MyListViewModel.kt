package com.kiroku.app.feature.series

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kiroku.app.core.common.SectionState
import com.kiroku.app.core.common.UiError
import com.kiroku.app.core.common.loadSection
import com.kiroku.app.core.model.ListEntry
import com.kiroku.app.core.model.ReadingList
import com.kiroku.app.data.repository.AccountRepository
import com.kiroku.app.data.repository.AccountState
import com.kiroku.app.data.repository.ReadingListRepository
import com.kiroku.app.data.repository.ReadingProgress
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** What the account knows about one series. [entry] is null while the series is on no list. */
data class ListStatus(
    val lists: List<ReadingList>,
    val entry: ListEntry?,
    val rating: Double?,
) {
    val currentList: ReadingList?
        get() = lists.firstOrNull { it.id == entry?.listId }
}

data class MyListUiState(
    // The section is left out while nobody is signed in.
    val isSignedIn: Boolean = false,
    val status: SectionState<ListStatus>? = null,
    val isSaving: Boolean = false,
    val error: UiError? = null,
)

class MyListViewModel(
    private val seriesId: Long,
    accountRepository: AccountRepository,
    private val listRepository: ReadingListRepository,
    private val progress: ReadingProgress,
) : ViewModel() {
    private data class Work(
        val status: SectionState<ListStatus>? = null,
        val isSaving: Boolean = false,
        val error: UiError? = null,
    )

    private val work = MutableStateFlow(Work())
    private var loading: Job? = null
    private val isSignedIn = accountRepository.state.map { it is AccountState.SignedIn }.distinctUntilChanged()

    val uiState: StateFlow<MyListUiState> =
        combine(isSignedIn, work, progress.chapters, progress.error) { isSignedIn, work, chapters, progressError ->
            MyListUiState(
                isSignedIn = isSignedIn,
                status = work.status?.withChapter(chapters[seriesId]),
                isSaving = work.isSaving,
                error = work.error ?: progressError,
            )
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(stopTimeoutMillis = 5_000),
            initialValue = MyListUiState(),
        )

    init {
        viewModelScope.launch {
            // Whoever signs in next must not see what belonged to the session before.
            isSignedIn.collect { isSignedIn ->
                if (!isSignedIn) {
                    loading?.cancel()
                    work.value = Work()
                }
            }
        }
    }

    /** Loads the state once the section is on screen, and again after an error. */
    fun load() {
        val current = work.value.status
        if (current is SectionState.Loading || current is SectionState.Loaded) return
        work.update { it.copy(status = SectionState.Loading) }
        loading =
            viewModelScope.launch {
                val status =
                    loadSection {
                        ListStatus(
                            lists = listRepository.lists(),
                            entry = listRepository.entry(seriesId),
                            rating = listRepository.rating(seriesId),
                        )
                    }
                if (status is SectionState.Loaded) progress.confirm(seriesId, status.value.entry?.chapter)
                work.update { it.copy(status = status) }
            }
    }

    fun retryFailed() {
        if (work.value.status is SectionState.Failed) load()
    }

    /** Puts the series on [listId], whether it was on another list before or on none. */
    fun moveTo(listId: Long) {
        val entry = (loadedStatus() ?: return).entry
        change(
            replacesChapterChange = true,
            request = {
                val saved =
                    if (entry == null) {
                        listRepository.add(seriesId, listId)
                        addedEntry(listId)
                    } else {
                        listRepository.move(entry, listId)
                        entry.copy(listId = listId)
                    }
                progress.confirm(seriesId, saved.chapter)
                saved
            },
            result = { status, saved -> status.copy(entry = saved) },
        )
    }

    fun removeFromList() {
        change(
            replacesChapterChange = true,
            request = {
                listRepository.remove(seriesId)
                // Added again later, the series starts over.
                progress.confirm(seriesId, chapter = null)
            },
            result = { status, _ -> status.copy(entry = null) },
        )
    }

    fun setChapter(chapter: Int) {
        val entry = loadedStatus()?.entry ?: return
        // While the series moves to another list, this would name the old one.
        if (!work.value.isSaving) progress.setChapter(entry, chapter)
    }

    fun setRating(rating: Double?) {
        change(
            request = { listRepository.setRating(seriesId, rating) },
            result = { status, _ -> status.copy(rating = rating) },
        )
    }

    fun dismissError() {
        work.update { it.copy(error = null) }
        progress.dismissError()
    }

    /**
     * Set [replacesChapterChange] when the series leaves its list. The request
     * then carries the chapter itself. A chapter sent on its own afterwards
     * would still name the old list and move the series back there.
     */
    private fun <T> change(
        replacesChapterChange: Boolean = false,
        request: suspend () -> T,
        result: (ListStatus, T) -> ListStatus,
    ) {
        if (work.value.isSaving) return
        work.update { it.copy(isSaving = true, error = null) }
        if (replacesChapterChange) progress.cancelPending(seriesId)
        viewModelScope.launch {
            val outcome =
                loadSection {
                    // A change can wait a few seconds for its turn. Closing the
                    // page meanwhile must not drop it.
                    withContext(NonCancellable) {
                        runCatching { request() }
                            .onFailure { if (replacesChapterChange) progress.undo(seriesId) }
                            .getOrThrow()
                    }
                }
            work.update { current ->
                val status = current.status
                current.copy(
                    status =
                    if (outcome is SectionState.Loaded && status is SectionState.Loaded) {
                        SectionState.Loaded(result(status.value, outcome.value))
                    } else {
                        status
                    },
                    isSaving = false,
                    error = (outcome as? SectionState.Failed)?.error,
                )
            }
        }
    }

    /** What the server made of a series that was just added. It decides at which chapter the series starts. */
    private suspend fun addedEntry(listId: Long): ListEntry {
        val saved = loadSection { listRepository.entry(seriesId) } as? SectionState.Loaded
        return saved?.value
            ?: ListEntry(seriesId = seriesId, title = "", listId = listId, chapter = null, volume = null)
    }

    private fun loadedStatus(): ListStatus? {
        val status = work.value.status as? SectionState.Loaded ?: return null
        return (status.withChapter(progress.chapters.value[seriesId]) as? SectionState.Loaded)?.value
    }

    private fun SectionState<ListStatus>.withChapter(chapter: Int?): SectionState<ListStatus> {
        if (chapter == null || this !is SectionState.Loaded) return this
        return SectionState.Loaded(value.copy(entry = value.entry?.copy(chapter = chapter)))
    }
}
