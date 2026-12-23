package com.kiroku.app.data.repository

import androidx.paging.PagingData
import com.kiroku.app.core.model.ListEntry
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
import com.kiroku.app.core.network.elapsedSinceNow
import com.kiroku.app.core.network.invalidPayload
import com.kiroku.app.data.mapper.toListEntry
import com.kiroku.app.data.mapper.toReadingLists
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import okhttp3.ResponseBody
import retrofit2.Response

class RemoteReadingListRepository(
    private val api: MangaUpdatesAccountApi,
    private val account: SessionAccountRepository,
    private val elapsedMillis: () -> Long = elapsedSinceNow(),
) : ReadingListRepository {
    private class SavedLists(
        val username: String?,
        val lists: List<ReadingList>,
    )

    private val changes = MutableStateFlow(0)
    private val updateLock = Mutex()
    private var nextUpdateAt = 0L

    // The names of the lists hardly ever change, and every series page needs them.
    @Volatile
    private var savedLists: SavedLists? = null

    override val membershipChanges: StateFlow<Int> = changes.asStateFlow()

    override suspend fun lists(force: Boolean): List<ReadingList> {
        val username = (account.state.first() as? AccountState.SignedIn)?.username
        savedLists?.takeIf { !force && it.username == username }?.let { return it.lists }
        val loaded = account.authorized { authorization -> api.getLists(authorization) }.toReadingLists()
        savedLists = SavedLists(username, loaded)
        return loaded
    }

    override fun entries(
        listId: Long,
        onLoaded: (List<ListEntry>) -> Unit,
    ): Flow<PagingData<ListEntry>> = remotePages(key = ListEntry::seriesId) { page ->
        val request = ListSearchRequestDto(page = page, perpage = REMOTE_PAGE_SIZE)
        val response = account.authorized { authorization -> api.getListEntries(authorization, listId, request) }
        val results = response.results ?: invalidPayload("List did not include a results array")
        val entries = results.mapNotNull { it.toListEntry() }
        onLoaded(entries)
        RemotePage(
            items = entries,
            page = page,
            received = results.size,
            totalHits = response.totalHits,
        )
    }

    override suspend fun entry(seriesId: Long): ListEntry? = nullWhen(FailureKind.NOT_FOUND) {
        account.authorized { authorization -> api.getListEntry(authorization, seriesId) }.toListEntry()
    }

    override suspend fun add(
        seriesId: Long,
        listId: Long,
    ) {
        change { authorization ->
            api.addToList(authorization, listOf(ListEntryDto(series = ListSeriesDto(seriesId), listId = listId)))
        }
        changes.update { it + 1 }
    }

    override suspend fun move(
        entry: ListEntry,
        listId: Long,
    ) {
        change { authorization -> api.updateListEntries(authorization, listOf(entry.copy(listId = listId).toDto())) }
        changes.update { it + 1 }
    }

    override suspend fun remove(seriesId: Long) {
        change { authorization -> api.removeFromLists(authorization, listOf(seriesId)) }
        changes.update { it + 1 }
    }

    override suspend fun setChapter(
        entry: ListEntry,
        chapter: Int,
    ) {
        change { authorization -> api.updateListEntries(authorization, listOf(entry.copy(chapter = chapter).toDto())) }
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
    }
}
