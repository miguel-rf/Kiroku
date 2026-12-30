package com.kiroku.app.feature.lists

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.paging.PagingData
import androidx.paging.cachedIn
import com.kiroku.app.core.common.SectionState
import com.kiroku.app.core.common.UiError
import com.kiroku.app.core.common.errorOf
import com.kiroku.app.core.common.loadSection
import com.kiroku.app.core.model.ListEntry
import com.kiroku.app.core.model.ListKind
import com.kiroku.app.core.model.ListSort
import com.kiroku.app.core.model.ReadingList
import com.kiroku.app.core.model.SeriesSummary
import com.kiroku.app.core.network.NetworkMonitor
import com.kiroku.app.core.settings.SettingsStore
import com.kiroku.app.data.repository.AccountRepository
import com.kiroku.app.data.repository.AccountState
import com.kiroku.app.data.repository.CatalogueRepository
import com.kiroku.app.data.repository.ReadingListRepository
import com.kiroku.app.data.repository.ReadingProgress
import com.kiroku.app.data.repository.SummaryLookup
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.transformLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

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
    // True while a list itself is made, renamed, sorted, or deleted.
    val isChangingLists: Boolean = false,
    val isOffline: Boolean = false,
    val changeError: UiError? = null,
) {
    val selectedList: ReadingList?
        get() = (lists as? SectionState.Loaded)?.value?.firstOrNull { it.id == selectedListId }
}

/** What decides which rows are shown and in which order. */
data class ListQuery(
    val listId: Long,
    val sort: ListSort?,
    val search: String,
)

/**
 * The rows for one [query]. Every query has its own stream, so another list, order, or search starts
 * empty instead of showing the rows of the one before it.
 */
class ListEntryStream(
    val query: ListQuery? = null,
    val pages: Flow<PagingData<ListEntry>> = emptyFlow(),
)

class ListsViewModel(
    accountRepository: AccountRepository,
    private val listRepository: ReadingListRepository,
    catalogueRepository: CatalogueRepository,
    private val progress: ReadingProgress,
    networkMonitor: NetworkMonitor,
    settings: SettingsStore,
) : ViewModel() {
    private data class Content(
        val account: AccountState,
        val lists: SectionState<List<ReadingList>>,
        // Which reload this came from, so the entries are read again with it.
        val reload: Reload,
    )

    private data class Reload(
        val number: Int = 0,
        // False after a change, because the repository knows by itself that its lists are outdated.
        val isForced: Boolean = false,
    )

    private data class Shown(
        val query: ListQuery,
        val reload: Reload,
    )

    private data class Change(
        val isRunning: Boolean = false,
        val error: UiError? = null,
    )

    private val reloads = MutableStateFlow(Reload())
    private val chosenListId = MutableStateFlow<Long?>(null)
    private val change = MutableStateFlow(Change())
    private val lookup = SummaryLookup(viewModelScope, catalogueRepository)

    /** What to look for in the open list, or null while nobody does. Read directly by the text field, which must get typed text back at once. */
    var searchText by mutableStateOf<String?>(null)
        private set
    private val settledSearch = MutableStateFlow("")
    private var settlement: Job? = null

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
                val loaded = Content(account, loadSection { listRepository.lists(force = reload.isForced) }, reload)
                if (loaded.lists is SectionState.Failed && known != null) {
                    // They also stay when that fails. The entries are read again
                    // with them and say that something went wrong.
                    emit(known.copy(reload = reload))
                } else {
                    if (loaded.lists is SectionState.Loaded) lastLoaded = loaded
                    emit(loaded)
                }
            }.stateIn(viewModelScope, SharingStarted.Lazily, initialValue = null)

    private val shown: StateFlow<Shown?> =
        combine(content, chosenListId, settledSearch) { content, chosen, search ->
            val lists = (content?.lists as? SectionState.Loaded)?.value.orEmpty()
            val list = lists.firstOrNull { it.id == chosen } ?: lists.firstOrNull()
            if (content == null || list == null) null else Shown(ListQuery(list.id, list.sort, search), content.reload)
        }.stateIn(viewModelScope, SharingStarted.Lazily, initialValue = null)

    @OptIn(ExperimentalCoroutinesApi::class)
    val entries: StateFlow<ListEntryStream> =
        shown
            .map { it?.query }
            .distinctUntilChanged()
            .transformLatest { query ->
                if (query == null) {
                    emit(ListEntryStream())
                } else {
                    // The next query cancels this scope, and with it a request that is still on its way.
                    coroutineScope { emit(ListEntryStream(query, pagesOf(query).cachedIn(this))) }
                }
            }.stateIn(viewModelScope, SharingStarted.Lazily, initialValue = ListEntryStream())

    val uiState: StateFlow<ListsUiState> =
        combine(
            combine(content, shown, reloads, ::Triple),
            combine(progress.chapters, progress.error, change, ::Triple),
            settings.current,
            isOnline,
            lookup.summaries,
        ) { (content, shown, reload), (chapters, progressError, change), current, online, summaries ->
            ListsUiState(
                account = content?.account,
                lists = content?.lists ?: SectionState.Loading,
                selectedListId = shown?.query?.listId,
                chapters = chapters,
                summaries = summaries,
                showsAdultTitles = current.showAdultTitles,
                isReloading = content != null && content.reload != reload,
                isChangingLists = change.isRunning,
                isOffline = !online,
                changeError = change.error ?: progressError,
            )
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(stopTimeoutMillis = 5_000),
            initialValue = ListsUiState(),
        )

    /** Reads the rows of [query], and again with every reload and every series that was added, moved, or removed. */
    @OptIn(ExperimentalCoroutinesApi::class)
    private fun pagesOf(query: ListQuery): Flow<PagingData<ListEntry>> {
        val ownReloads = shown.filterNotNull().filter { it.query == query }.map { it.reload }.distinctUntilChanged()
        return combine(ownReloads, listRepository.membershipChanges, ::Pair).flatMapLatest {
            listRepository.entries(
                listId = query.listId,
                search = query.search,
                onLoaded = { rows ->
                    progress.confirmRows(rows)
                    lookup.addSaved(rows.map { it.seriesId })
                },
            )
        }
    }

    fun selectList(listId: Long) {
        chosenListId.value = listId
    }

    /** Reads the names of the lists again. The entries of the open one follow, as they do after signing in. */
    fun reload() {
        reloads.update { Reload(it.number + 1, isForced = true) }
    }

    fun retryFailed() {
        if (content.value?.lists is SectionState.Failed) reload()
    }

    /** Finds the cover and the genres for a row that is on the screen. */
    fun loadSummary(seriesId: Long) = lookup.request(seriesId)

    /** Searches the open list once the user pauses. Null ends the search. */
    fun updateSearch(text: String?) {
        searchText = text
        settlement?.cancel()
        val search = text.orEmpty().trim()
        if (search.isEmpty()) {
            settledSearch.value = ""
        } else {
            settlement =
                viewModelScope.launch {
                    delay(SETTLE_DELAY_MILLIS)
                    settledSearch.value = search
                }
        }
    }

    fun sortList(sort: ListSort) {
        val list = uiState.value.selectedList ?: return
        if (sort != list.sort) changeLists { listRepository.sortList(list, sort) }
    }

    /** Makes a list and opens it. */
    fun createList(
        title: String,
        kind: ListKind,
    ) = changeLists {
        listRepository.createList(title, kind)
        // MangaUpdates does not say which number it gave the list. A new one comes last.
        val made = loadSection { listRepository.lists().lastOrNull { it.title == title } } as? SectionState.Loaded
        made?.value?.let { chosenListId.value = it.id }
    }

    fun renameList(title: String) {
        val list = uiState.value.selectedList ?: return
        if (title != list.title) changeLists { listRepository.renameList(list, title) }
    }

    fun deleteList() {
        val list = uiState.value.selectedList ?: return
        changeLists { listRepository.deleteList(list) }
    }

    /** Changes the lists themselves and then shows what MangaUpdates made of it. */
    private fun changeLists(request: suspend () -> Unit) {
        if (change.value.isRunning) return
        change.value = Change(isRunning = true)
        viewModelScope.launch {
            // A change can wait a few seconds for its turn. Leaving the app meanwhile must not drop it.
            val error = errorOf { withContext(NonCancellable) { request() } }
            change.value = Change(error = error)
            if (error == null) reloads.update { Reload(it.number + 1) }
        }
    }

    fun setChapter(
        entry: ListEntry,
        chapter: Int,
    ) {
        progress.setChapter(entry, chapter)
    }

    fun dismissError() {
        change.update { it.copy(error = null) }
        progress.dismissError()
    }

    private companion object {
        const val SETTLE_DELAY_MILLIS = 500L
    }
}
