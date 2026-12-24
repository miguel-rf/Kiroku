package com.kiroku.app.feature.lists

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.paging.PagingData
import androidx.paging.cachedIn
import com.kiroku.app.core.common.SectionState
import com.kiroku.app.core.common.UiError
import com.kiroku.app.core.common.errorOf
import com.kiroku.app.core.common.loadSection
import com.kiroku.app.core.model.ListEntry
import com.kiroku.app.core.model.ReadingList
import com.kiroku.app.core.model.SeriesSummary
import com.kiroku.app.core.network.NetworkMonitor
import com.kiroku.app.core.settings.SettingsStore
import com.kiroku.app.data.repository.AccountRepository
import com.kiroku.app.data.repository.AccountState
import com.kiroku.app.data.repository.CatalogueRepository
import com.kiroku.app.data.repository.ReadingListRepository
import com.kiroku.app.data.repository.ReadingProgress
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.transformLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit

data class ListsUiState(
    // Null until the saved session was read.
    val account: AccountState? = null,
    val lists: SectionState<List<ReadingList>> = SectionState.Loading,
    val selectedListId: Long? = null,
    // Newer than the numbers in the list, by series.
    val chapters: Map<Long, Int> = emptyMap(),
    // Covers and genres, which MangaUpdates does not send with a list, by series.
    val summaries: Map<Long, SeriesSummary> = emptyMap(),
    val showsAdultTitles: Boolean = false,
    // True while the names of the lists are read once more and the old ones stay on screen.
    val isReloading: Boolean = false,
    val isOffline: Boolean = false,
    val changeError: UiError? = null,
)

class ListsViewModel(
    accountRepository: AccountRepository,
    private val listRepository: ReadingListRepository,
    private val catalogueRepository: CatalogueRepository,
    private val progress: ReadingProgress,
    networkMonitor: NetworkMonitor,
    settings: SettingsStore,
) : ViewModel() {
    private data class Content(
        val account: AccountState,
        val lists: SectionState<List<ReadingList>>,
        // Which reload this came from, so the entries are read again with it.
        val reload: Int,
    )

    private val reloads = MutableStateFlow(0)
    private val chosenListId = MutableStateFlow<Long?>(null)

    private val summaries = MutableStateFlow<Map<Long, SeriesSummary>>(emptyMap())
    private val summaryRequests = Semaphore(SUMMARIES_AT_ONCE)

    // Those that were found, those on their way, and those that wait for their turn.
    private val requestedSummaries = mutableSetOf<Long>()
    private val waitingSummaries = ArrayDeque<Long>()

    // The newest lists that could be read.
    private var lastLoaded: Content? = null
    private val isOnline = networkMonitor.isOnline.catch { emit(true) }

    // Starts with the first look at the tab, not with the app, and then stays.
    @OptIn(ExperimentalCoroutinesApi::class)
    private val content: StateFlow<Content?> =
        combine(accountRepository.state.distinctUntilChanged(), reloads, ::Pair)
            .transformLatest { (account, reload) ->
                val known = lastLoaded?.takeIf { it.account == account }
                lastLoaded = known
                // Lists that are on screen stay there until the new ones have arrived.
                if (known == null) emit(Content(account, SectionState.Loading, reload))
                if (account !is AccountState.SignedIn) return@transformLatest
                val loaded = Content(account, loadSection { listRepository.lists(force = reload > 0) }, reload)
                if (loaded.lists is SectionState.Failed && known != null) {
                    // They also stay when that fails. The entries are read again
                    // with them and say that something went wrong.
                    emit(known.copy(reload = reload))
                } else {
                    if (loaded.lists is SectionState.Loaded) lastLoaded = loaded
                    emit(loaded)
                }
            }.stateIn(viewModelScope, SharingStarted.Lazily, initialValue = null)

    private val selectedListId: Flow<Long?> =
        combine(content, chosenListId) { content, chosen ->
            val lists = (content?.lists as? SectionState.Loaded)?.value.orEmpty()
            (lists.firstOrNull { it.id == chosen } ?: lists.firstOrNull())?.id
        }.distinctUntilChanged()

    @OptIn(ExperimentalCoroutinesApi::class)
    val entries: Flow<PagingData<ListEntry>> =
        combine(
            selectedListId,
            content.map { it?.reload }.distinctUntilChanged(),
            listRepository.membershipChanges,
        ) { listId, _, _ -> listId }
            .flatMapLatest { listId ->
                if (listId == null) {
                    flowOf(PagingData.empty<ListEntry>())
                } else {
                    listRepository.entries(listId, onLoaded = progress::confirmRows)
                }
            }.cachedIn(viewModelScope)

    val uiState: StateFlow<ListsUiState> =
        combine(
            combine(content, selectedListId, reloads, ::Triple),
            combine(progress.chapters, progress.error, ::Pair),
            settings.current,
            isOnline,
            summaries,
        ) { (content, selected, reload), (chapters, error), current, online, summaries ->
            ListsUiState(
                account = content?.account,
                lists = content?.lists ?: SectionState.Loading,
                selectedListId = selected,
                chapters = chapters,
                summaries = summaries,
                showsAdultTitles = current.showAdultTitles,
                isReloading = content != null && content.reload != reload,
                isOffline = !online,
                changeError = error,
            )
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(stopTimeoutMillis = 5_000),
            initialValue = ListsUiState(),
        )

    fun selectList(listId: Long) {
        chosenListId.value = listId
    }

    /** Reads the names of the lists again. The entries of the open one follow, as they do after signing in. */
    fun reload() {
        reloads.update { it + 1 }
    }

    fun retryFailed() {
        if (content.value?.lists is SectionState.Failed) reload()
    }

    /**
     * Finds the cover and the genres for a row that is on the screen. Every series that is new
     * to this device costs a request, so only a few are looked up at the same time.
     */
    fun loadSummary(seriesId: Long) {
        if (!requestedSummaries.add(seriesId)) return
        waitingSummaries.addLast(seriesId)
        viewModelScope.launch {
            summaryRequests.withPermit {
                // Whoever scrolls through a long list looks at the rows that came last.
                val next = waitingSummaries.removeLast()
                val error =
                    errorOf {
                        val summary = catalogueRepository.summary(next)
                        summaries.update { it + (next to summary) }
                    }
                // The row still has its title, and may ask again.
                if (error != null) requestedSummaries -= next
            }
        }
    }

    fun setChapter(
        entry: ListEntry,
        chapter: Int,
    ) {
        progress.setChapter(entry, chapter)
    }

    fun dismissError() {
        progress.dismissError()
    }

    private companion object {
        const val SUMMARIES_AT_ONCE = 3
    }
}
