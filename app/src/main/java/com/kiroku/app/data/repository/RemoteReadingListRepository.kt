package com.kiroku.app.data.repository

import androidx.paging.PagingData
import com.kiroku.app.core.common.errorOf
import com.kiroku.app.core.database.ListMarkDao
import com.kiroku.app.core.database.ListMarkEntity
import com.kiroku.app.core.model.ListEntry
import com.kiroku.app.core.model.ListKind
import com.kiroku.app.core.model.ListMark
import com.kiroku.app.core.model.ListSort
import com.kiroku.app.core.model.ReadingList
import com.kiroku.app.core.network.AppFailure
import com.kiroku.app.core.network.FailureKind
import com.kiroku.app.core.network.ListEntryDto
import com.kiroku.app.core.network.ListImportDto
import com.kiroku.app.core.network.ListSearchRequestDto
import com.kiroku.app.core.network.ListSeriesDto
import com.kiroku.app.core.network.ListStatusDto
import com.kiroku.app.core.network.MangaUpdatesAccountApi
import com.kiroku.app.core.network.RatingDto
import com.kiroku.app.core.network.ReadingListUpdateDto
import com.kiroku.app.core.network.elapsedSinceNow
import com.kiroku.app.core.network.invalidPayload
import com.kiroku.app.data.mapper.toListEntry
import com.kiroku.app.data.mapper.toListMark
import com.kiroku.app.data.mapper.toReadingLists
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import okhttp3.ResponseBody
import retrofit2.Response

class RemoteReadingListRepository(
    private val api: MangaUpdatesAccountApi,
    private val account: SessionAccountRepository,
    private val markDao: ListMarkDao,
    private val elapsedMillis: () -> Long = elapsedSinceNow(),
) : ReadingListRepository {
    private data class SavedLists(
        val username: String?,
        val lists: List<ReadingList>,
        // True once one of them was changed. Until they are read again, the old names are better than none.
        val isOutdated: Boolean = false,
    )

    private val changes = MutableStateFlow(0)
    private val updateLock = Mutex()
    private var nextUpdateAt = 0L

    // The names of the lists hardly ever change, and every series page needs them.
    private val savedLists = MutableStateFlow<SavedLists?>(null)

    override val membershipChanges: StateFlow<Int> = changes.asStateFlow()

    @OptIn(ExperimentalCoroutinesApi::class)
    override val marks: Flow<Map<Long, ListMark>> =
        account.state
            .distinctUntilChanged()
            .flatMapLatest { state -> if (state is AccountState.SignedIn) namedMarks() else flowOf(emptyMap()) }
            // Whoever combines this with something else must not wait for the names of the lists.
            .onStart { emit(emptyMap()) }

    private fun namedMarks(): Flow<Map<Long, ListMark>> = combine(markDao.observeMarks().distinctUntilChanged(), savedLists) { marks, saved ->
        val titles = saved?.lists.orEmpty().associate { it.id to it.title }
        marks.associate { it.seriesId to ListMark(listTitle = titles[it.listId], chapter = it.chapter) }
    }.onStart {
        // A mark only holds the number of its list. Should the names not be available, it shows without one.
        errorOf { lists() }
    }

    override suspend fun lists(force: Boolean): List<ReadingList> {
        val username = (account.state.first() as? AccountState.SignedIn)?.username
        savedLists.value
            ?.takeIf { !force && !it.isOutdated && it.username == username }
            ?.let { return it.lists }
        val loaded = account.authorized { authorization -> api.getLists(authorization) }.toReadingLists()
        savedLists.value = SavedLists(username, loaded)
        return loaded
    }

    override suspend fun createList(
        title: String,
        kind: ListKind,
    ) {
        // Said outright, because MangaUpdates would otherwise decide who can see the list.
        val options = JsonObject(mapOf(PUBLIC_OPTION to JsonPrimitive(false)))
        changeLists { authorization ->
            api.createList(authorization, ReadingListUpdateDto(title = title, type = kind.apiValue, options = options))
        }
    }

    override suspend fun renameList(
        list: ReadingList,
        title: String,
    ) {
        requireOwn(list)
        changeLists { authorization -> api.updateList(authorization, list.id, ReadingListUpdateDto(title = title)) }
    }

    override suspend fun deleteList(list: ReadingList) {
        requireOwn(list)
        changeLists { authorization -> api.deleteList(authorization, list.id) }
        markDao.deleteList(list.id)
    }

    /**
     * The order is one of several options of a list. Another one decides who can see it, and the
     * contract does not say what happens to those that are missing. So all of them are sent back
     * the way they are at that moment.
     */
    override suspend fun sortList(
        list: ReadingList,
        sort: ListSort,
    ) {
        val current = account.authorized { authorization -> api.getList(authorization, list.id) }.options as? JsonObject
        val options = JsonObject(current.orEmpty() + (SORT_OPTION to JsonPrimitive(sort.apiValue)))
        changeLists { authorization -> api.updateList(authorization, list.id, ReadingListUpdateDto(options = options)) }
    }

    private suspend fun changeLists(request: suspend (authorization: String) -> Response<ResponseBody>) {
        change(request = request)
        savedLists.update { it?.copy(isOutdated = true) }
    }

    private fun requireOwn(list: ReadingList) = require(list.isOwn) { "The standard lists belong to MangaUpdates" }

    override fun entries(
        listId: Long,
        search: String,
        onLoaded: suspend (List<ListEntry>) -> Unit,
    ): Flow<PagingData<ListEntry>> = remotePages(key = ListEntry::seriesId) { page ->
        val request = ListSearchRequestDto(page = page, perpage = REMOTE_PAGE_SIZE, search = search.takeIf(String::isNotEmpty))
        val response = account.authorized { authorization -> api.getListEntries(authorization, listId, request) }
        val results = response.results ?: invalidPayload("List did not include a results array")
        val entries = results.mapNotNull { it.toListEntry() }
        markDao.save(entries.map { it.toListMark() })
        onLoaded(entries)
        RemotePage(
            items = entries,
            page = page,
            received = results.size,
            totalHits = response.totalHits,
        )
    }

    override suspend fun entry(seriesId: Long): ListEntry? {
        val entry =
            nullWhen(FailureKind.NOT_FOUND) {
                account.authorized { authorization -> api.getListEntry(authorization, seriesId) }.toListEntry()
            }
        markDao.replace(seriesIds = listOf(seriesId), marks = listOfNotNull(entry?.toListMark()))
        return entry
    }

    override suspend fun add(
        seriesId: Long,
        listId: Long,
    ) {
        change { authorization ->
            api.addToList(authorization, listOf(ListEntryDto(series = ListSeriesDto(seriesId), listId = listId)))
        }
        markDao.save(listOf(ListMarkEntity(seriesId = seriesId, listId = listId, chapter = null)))
        changes.update { it + 1 }
    }

    override suspend fun move(
        entry: ListEntry,
        listId: Long,
    ) {
        val moved = entry.copy(listId = listId)
        change { authorization -> api.updateListEntries(authorization, listOf(moved.toDto())) }
        markDao.save(listOf(moved.toListMark()))
        changes.update { it + 1 }
    }

    override suspend fun remove(seriesId: Long) {
        change { authorization -> api.removeFromLists(authorization, listOf(seriesId)) }
        markDao.delete(listOf(seriesId))
        changes.update { it + 1 }
    }

    override suspend fun setChapter(
        entry: ListEntry,
        chapter: Int,
    ) {
        change { authorization -> api.updateListEntries(authorization, listOf(entry.copy(chapter = chapter).toDto())) }
        markDao.updateChapter(entry.seriesId, chapter)
    }

    override suspend fun rating(seriesId: Long): Double? = nullWhen(FailureKind.NOT_FOUND, FailureKind.PERMISSION) {
        account
            .authorized(canLackPermission = true) { authorization -> api.getRating(authorization, seriesId) }
            .rating
            ?.takeIf { it > 0.0 }
    }

    override suspend fun setRating(
        seriesId: Long,
        rating: Double?,
    ) {
        // Ratings answer "unauthorized" when the account may not vote yet. The
        // session itself is fine then.
        change(canLackPermission = true) { authorization ->
            if (rating == null) {
                api.deleteRating(authorization, seriesId)
            } else {
                api.setRating(authorization, seriesId, RatingDto(rating))
            }
        }
    }

    override suspend fun importTitles(
        listId: Long,
        titles: List<String>,
    ) {
        require(titles.size in 1..ReadingListRepository.MAX_IMPORT_SIZE) { "Between 1 and 100 titles can be imported at once" }
        change { authorization -> api.importTitles(authorization, listId, titles.map(::ListImportDto)) }
        changes.update { it + 1 }
    }

    /** MangaUpdates accepts one change every five seconds. Later ones wait here for their turn. */
    private suspend fun change(
        canLackPermission: Boolean = false,
        request: suspend (authorization: String) -> Response<ResponseBody>,
    ) {
        updateLock.withLock {
            delay(nextUpdateAt - elapsedMillis())
            try {
                account.authorized(canLackPermission, request).close()
            } catch (failure: AppFailure) {
                // The user can have changed something on the website a moment ago.
                if (failure.kind != FailureKind.RATE_LIMITED) throw failure
                delay(UPDATE_INTERVAL_MILLIS)
                account.authorized(canLackPermission, request).close()
            } finally {
                nextUpdateAt = elapsedMillis() + UPDATE_INTERVAL_MILLIS
            }
        }
    }

    private suspend fun <T> nullWhen(
        vararg kinds: FailureKind,
        request: suspend () -> T?,
    ): T? = try {
        request()
    } catch (failure: AppFailure) {
        if (failure.kind in kinds) null else throw failure
    }

    private fun ListEntry.toDto(): ListEntryDto = ListEntryDto(
        series = ListSeriesDto(id = seriesId),
        listId = listId,
        status = ListStatusDto(volume = volume, chapter = chapter),
    )

    private companion object {
        const val UPDATE_INTERVAL_MILLIS = 5_000L
        const val SORT_OPTION = "sort"
        const val PUBLIC_OPTION = "public"
    }
}
