package com.kiroku.app.test

import androidx.paging.PagingData
import com.kiroku.app.core.database.ListMarkDao
import com.kiroku.app.core.database.ListMarkEntity
import com.kiroku.app.core.model.ListEntry
import com.kiroku.app.core.model.ListKind
import com.kiroku.app.core.model.ListMark
import com.kiroku.app.core.model.ListSort
import com.kiroku.app.core.model.ReadingList
import com.kiroku.app.core.session.Session
import com.kiroku.app.core.session.SessionStore
import com.kiroku.app.data.repository.AccountRepository
import com.kiroku.app.data.repository.AccountState
import com.kiroku.app.data.repository.ReadingListRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

class InMemorySessionStore(
    var session: Session? = null,
) : SessionStore {
    override suspend fun load(): Session? = session

    override suspend fun save(session: Session) {
        this.session = session
    }

    override suspend fun clear() {
        session = null
    }
}

class FakeAccountRepository(
    initial: AccountState = AccountState.SignedIn("reader"),
) : AccountRepository {
    override val state = MutableStateFlow(initial)
    var signInBlock: suspend () -> Unit = {}

    override suspend fun signIn(
        username: String,
        password: String,
    ) {
        signInBlock()
        state.value = AccountState.SignedIn(username)
    }

    override suspend fun signOut() {
        state.value = AccountState.SignedOut()
    }
}

class InMemoryListMarkDao : ListMarkDao {
    private val saved = MutableStateFlow<Map<Long, ListMarkEntity>>(emptyMap())

    /** The number of the list by series. */
    val lists: Map<Long, Long>
        get() = saved.value.mapValues { it.value.listId }

    override fun observeMarks(): Flow<List<ListMarkEntity>> = saved.map { it.values.toList() }

    override suspend fun save(marks: List<ListMarkEntity>) = saved.update { it + marks.associateBy(ListMarkEntity::seriesId) }

    override suspend fun updateChapter(
        seriesId: Long,
        chapter: Int,
    ) = saved.update { all -> all.mapValues { (id, mark) -> if (id == seriesId) mark.copy(chapter = chapter) else mark } }

    override suspend fun delete(seriesIds: List<Long>) = saved.update { it - seriesIds.toSet() }

    override suspend fun deleteList(listId: Long) = saved.update { all -> all.filterValues { it.listId != listId } }

    override suspend fun clear() = saved.update { emptyMap() }
}

class FakeReadingListRepository : ReadingListRepository {
    override val membershipChanges = MutableStateFlow(0)
    override val marks = MutableStateFlow<Map<Long, ListMark>>(emptyMap())
    val requests = mutableListOf<String>()
    var listsBlock: suspend () -> List<ReadingList> = { listOf(ReadingList(0L, "Reading"), ReadingList(1L, "Wish")) }
    var rows: List<ListEntry> = emptyList()
    var savedEntry: ListEntry? = null
    var savedRating: Double? = null
    var changeBlock: suspend () -> Unit = {}

    override suspend fun lists(force: Boolean): List<ReadingList> {
        requests += if (force) "lists again" else "lists"
        return listsBlock()
    }

    override suspend fun createList(
        title: String,
        kind: ListKind,
    ) = change("create $title as $kind")

    override suspend fun renameList(
        list: ReadingList,
        title: String,
    ) = change("rename ${list.id} to $title")

    override suspend fun deleteList(list: ReadingList) = change("delete ${list.id}")

    override suspend fun sortList(
        list: ReadingList,
        sort: ListSort,
    ) = change("sort ${list.id} by $sort")

    override fun entries(
        listId: Long,
        search: String,
        onLoaded: suspend (List<ListEntry>) -> Unit,
    ): Flow<PagingData<ListEntry>> {
        requests += if (search.isEmpty()) "entries $listId" else "entries $listId with $search"
        return flow {
            onLoaded(rows)
            emit(PagingData.from(rows))
        }
    }

    override suspend fun entry(seriesId: Long): ListEntry? = savedEntry

    override suspend fun add(
        seriesId: Long,
        listId: Long,
    ) = change("add $seriesId to $listId")

    override suspend fun move(
        entry: ListEntry,
        listId: Long,
    ) = change("move ${entry.seriesId} to $listId")

    override suspend fun remove(seriesId: Long) = change("remove $seriesId")

    override suspend fun setChapter(
        entry: ListEntry,
        chapter: Int,
    ) = change("chapter $chapter of ${entry.seriesId}")

    override suspend fun rating(seriesId: Long): Double? = savedRating

    override suspend fun setRating(
        seriesId: Long,
        rating: Double?,
    ) = change("rating $rating")

    override suspend fun importTitles(
        listId: Long,
        titles: List<String>,
    ) = change("import ${titles.size} to $listId")

    private suspend fun change(description: String) {
        requests += description
        changeBlock()
    }
}

fun listEntry(
    seriesId: Long = 42L,
    listId: Long = 0L,
    chapter: Int? = 5,
): ListEntry = ListEntry(
    seriesId = seriesId,
    title = "Series $seriesId",
    listId = listId,
    chapter = chapter,
    volume = 1,
)
