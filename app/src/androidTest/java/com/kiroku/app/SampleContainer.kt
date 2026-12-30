package com.kiroku.app

import androidx.paging.LoadState
import androidx.paging.LoadStates
import androidx.paging.PagingData
import com.kiroku.app.core.model.CommentOrder
import com.kiroku.app.core.model.CreditedSeries
import com.kiroku.app.core.model.FollowedSeries
import com.kiroku.app.core.model.ListEntry
import com.kiroku.app.core.model.ListKind
import com.kiroku.app.core.model.ListMark
import com.kiroku.app.core.model.ListSort
import com.kiroku.app.core.model.Magazine
import com.kiroku.app.core.model.NewRelease
import com.kiroku.app.core.model.OfficialSource
import com.kiroku.app.core.model.PublisherCatalogue
import com.kiroku.app.core.model.PublisherProfile
import com.kiroku.app.core.model.ReadingList
import com.kiroku.app.core.model.RecentSearch
import com.kiroku.app.core.model.Review
import com.kiroku.app.core.model.ReviewScores
import com.kiroku.app.core.model.ScoreVotes
import com.kiroku.app.core.model.SearchSpec
import com.kiroku.app.core.model.SeriesComment
import com.kiroku.app.core.model.SeriesDetails
import com.kiroku.app.core.model.SeriesRelease
import com.kiroku.app.core.model.SeriesSummary
import com.kiroku.app.core.model.TextPart
import com.kiroku.app.core.network.AppFailure
import com.kiroku.app.core.network.FailureKind
import com.kiroku.app.core.network.NetworkMonitor
import com.kiroku.app.core.settings.AppSettings
import com.kiroku.app.core.settings.SettingsStore
import com.kiroku.app.data.repository.AccountRepository
import com.kiroku.app.data.repository.AccountState
import com.kiroku.app.data.repository.CatalogueRepository
import com.kiroku.app.data.repository.FollowRepository
import com.kiroku.app.data.repository.OnlineCatalogue
import com.kiroku.app.data.repository.ReadingListRepository
import com.kiroku.app.data.repository.ReadingProgress
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

/** Everything the app needs, filled with made-up series. Changes work, but only until the test ends. */
internal class SampleContainer(
    real: RealSeries,
    account: AccountState = AccountState.SignedIn("reader"),
    isOnline: Boolean = true,
    followsSeries: Boolean = true,
) : AppContainer {
    private val library = SampleLibrary(real)

    override val catalogueRepository: CatalogueRepository = SampleCatalogue(library, isOnline)
    override val followRepository: FollowRepository = SampleFollows(if (followsSeries) library.followed else emptyList())
    override val onlineCatalogue: OnlineCatalogue = SampleOnlineCatalogue(library)
    override val accountRepository: AccountRepository = SampleAccount(account)
    override val readingLists: ReadingListRepository = SampleReadingLists(library)
    override val readingProgress = ReadingProgress(CoroutineScope(Dispatchers.Default), accountRepository, readingLists)
    override val networkMonitor: NetworkMonitor =
        object : NetworkMonitor {
            override val isOnline: Flow<Boolean> = flowOf(isOnline)
        }
    override val settings: SettingsStore = SampleSettings()
}

private class SampleLibrary(
    private val real: RealSeries,
) {
    val series: List<SeriesSummary> = real.series

    val releases: List<SeriesRelease> = real.releases(series.first().id)

    // Real releases, as if nothing else had come out.
    val newReleases: List<NewRelease> =
        series
            .flatMap { item -> real.releases(item.id).take(2).map { NewRelease(item.id, item.title, it) } }
            .sortedWith(compareByDescending<NewRelease> { it.release.day }.thenByDescending { it.release.id })

    val followed: List<FollowedSeries> =
        listOf(
            follow("One Piece", new = 2),
            follow("SPY x FAMILY", new = 1),
            follow("Akane-banashi"),
            follow("Sousou no Frieren"),
            follow("Ao no Hako"),
            follow("Dandadan"),
            follow("Kagurabachi"),
        )

    val lists: List<ReadingList> =
        listOf("Reading List", "Wish List", "Complete List", "Unfinished List", "On Hold List", "Weekend reads")
            .mapIndexed { index, title ->
                ReadingList(id = index.toLong(), title = title, sort = ListSort.UNREAD, isOwn = index > 4)
            }

    // By how many chapters the reader is behind.
    val entries: List<ListEntry> =
        listOf(
            "Vinland Saga" to 62,
            "Ao no Hako" to 40,
            "Sousou no Frieren" to 11,
            "Akane-banashi" to 5,
            "One Piece" to 3,
            "Dungeon Meshi" to 0,
            "Skip to Loafer" to 0,
        ).map { (title, behind) ->
            val item = real.named(title)
            ListEntry(
                seriesId = item.id,
                title = item.title,
                listId = 0L,
                chapter = item.latestChapter?.let { (it - behind).coerceAtLeast(1) } ?: 1,
                volume = null,
                latestChapter = item.latestChapter,
            )
        }

    val marks: Map<Long, ListMark> = entries.associate { it.seriesId to ListMark("Reading List", it.chapter) }

    val comments: List<SeriesComment> = emptyList()

    val credits: List<CreditedSeries> =
        series.map { CreditedSeries(id = it.id, title = it.title, year = it.year?.toInt(), genres = it.genres) }

    fun details(seriesId: Long): SeriesDetails? = real.details(seriesId)

    private fun follow(
        title: String,
        new: Int = 0,
    ): FollowedSeries {
        val summary = real.named(title)
        val releases = real.releases(summary.id)
        return FollowedSeries(
            id = summary.id,
            title = summary.title,
            coverUrl = summary.cover?.largeUrl,
            genres = summary.genres,
            newReleases = releases.take(new),
            latestRelease = releases.firstOrNull(),
        )
    }
}

private class SampleCatalogue(
    private val library: SampleLibrary,
    private val isOnline: Boolean,
) : CatalogueRepository {
    private val recentSearches = MutableStateFlow(listOf("lighthouse", "comets", "cedar street"))

    override fun search(spec: SearchSpec): Flow<PagingData<SeriesSummary>> = flowOf(wholeList(library.series))

    override fun observeTopResults(
        spec: SearchSpec,
        limit: Int,
    ): Flow<List<SeriesSummary>> {
        val start = (spec.chart?.ordinal ?: 0) * 3
        return flowOf((library.series.drop(start) + library.series.take(start)).take(limit))
    }

    override suspend fun refreshTopResults(
        spec: SearchSpec,
        force: Boolean,
    ) = Unit

    override suspend fun suggestTags(prefix: String): List<String> = listOf("Time Skip", "Time Travel", "Time Loop")

    override fun observeRecentSearches(): Flow<List<RecentSearch>> = recentSearches.map { queries ->
        queries.map { RecentSearch(query = it, searchedAtEpochMillis = 0L) }
    }

    override suspend fun recordRecentSearch(query: String) = recentSearches.update { (listOf(query) + it).distinct() }

    override suspend fun removeRecentSearch(query: String) = recentSearches.update { it - query }

    override suspend fun clearRecentSearches() = recentSearches.update { emptyList() }

    override suspend fun summary(seriesId: Long): SeriesSummary = library.series.first { it.id == seriesId }

    override suspend fun savedSummaries(seriesIds: Collection<Long>): List<SeriesSummary> = library.series.filter { it.id in seriesIds }

    override fun observeSeries(seriesId: Long): Flow<SeriesDetails?> = flowOf(library.details(seriesId))

    override suspend fun hasFreshSeries(seriesId: Long): Boolean = isOnline

    override suspend fun refreshSeries(seriesId: Long) {
        if (!isOnline) throw AppFailure(FailureKind.OFFLINE, "No connection in this test")
    }
}

private class SampleFollows(
    series: List<FollowedSeries>,
) : FollowRepository {
    override val followed = MutableStateFlow(series)
    override val lastCheckedAtEpochMillis: Flow<Long?> = flowOf(System.currentTimeMillis() - 25 * 60 * 1_000L)

    override fun isFollowed(seriesId: Long): Flow<Boolean> = followed.map { all -> all.any { it.id == seriesId } }

    override suspend fun follow(seriesId: Long) = Unit

    override suspend fun unfollow(seriesId: Long) = followed.update { all -> all.filterNot { it.id == seriesId } }

    // Opening a series would otherwise change the pictures that follow.
    override suspend fun markSeen(seriesId: Long) = Unit

    override suspend fun markAllSeen() = followed.update { all -> all.map { it.copy(newReleases = emptyList()) } }

    override suspend fun checkForReleases(maxAgeMillis: Long): Set<Long> = emptySet()
}

private class SampleOnlineCatalogue(
    private val library: SampleLibrary,
) : OnlineCatalogue {
    override suspend fun officialSources(seriesId: Long): List<OfficialSource> = listOf(
        OfficialSource(name = "Northwind Reader", url = "https://read.northwind.example"),
        OfficialSource(name = "Paper Boat Books", url = "https://paperboat.example"),
    )

    override suspend fun seriesByAuthor(authorId: Long): List<CreditedSeries> = library.credits

    override suspend fun publisher(publisherId: Long): PublisherProfile = PublisherProfile(
        name = "Northwind Press",
        type = "Japanese",
        notes = "Founded by three lighthouse enthusiasts. Best known for quiet stories about the sea.",
        siteUrl = "https://northwind.example",
        seriesCount = library.credits.size,
    )

    override suspend fun publisherCatalogue(publisherId: Long): PublisherCatalogue = PublisherCatalogue(
        magazines =
        listOf(
            Magazine(name = "Comic Harbour", seriesCount = 41),
            Magazine(name = "Monthly Compass", seriesCount = 17),
            Magazine(name = "Tide", seriesCount = 8),
        ),
        series = library.credits,
    )

    override fun newReleases(onLoaded: suspend (List<NewRelease>) -> Unit): Flow<PagingData<NewRelease>> = flow {
        onLoaded(library.newReleases)
        emit(wholeList(library.newReleases))
    }

    override fun releaseHistory(seriesId: Long): Flow<PagingData<SeriesRelease>> = flowOf(wholeList(library.releases))

    override fun reviews(seriesId: Long): Flow<PagingData<Review>> = flowOf(
        wholeList(
            listOf(
                review(1L, "The art alone is worth it. Every page looks like somebody waited for the right weather to draw it.", 4.8),
                review(2L, "Slow in the best way. Nothing much happens for three volumes, and I did not want it to end.", 4.2),
                review(3L, "Lovely start, but the middle part loses its way at sea, much like the ferry captain.", 3.1),
            ),
        ),
    )

    override suspend fun reviewText(reviewId: Long): List<TextPart> = listOf(TextPart("The whole review, which is longer than its first lines."))

    override fun comments(
        seriesId: Long,
        order: CommentOrder,
    ): Flow<PagingData<SeriesComment>> = flowOf(
        wholeList(
            when (order) {
                CommentOrder.MOST_USEFUL -> library.comments
                CommentOrder.NEWEST -> library.comments.sortedByDescending { it.writtenAtEpochSeconds }
            },
        ),
    )

    override suspend fun scoreVotes(seriesId: Long): List<ScoreVotes> = listOf(412, 655, 518, 240, 96, 41, 18, 9, 4, 11)
        .mapIndexed { index, votes -> ScoreVotes(score = 10 - index, votes = votes) }

    private fun review(
        id: Long,
        excerpt: String,
        score: Double,
    ): Review = Review(
        id = id,
        excerpt = listOf(TextPart(excerpt)),
        scores =
        ReviewScores(
            overall = score,
            plot = score - 0.4,
            drawing = (score + 0.3).coerceAtMost(5.0),
            characters = score,
            enjoyment = score - 0.1,
        ),
        writtenAtEpochSeconds = 1_760_000_000L - id * 9_000_000L,
    )
}

private class SampleAccount(
    initial: AccountState,
) : AccountRepository {
    override val state = MutableStateFlow(initial)

    override suspend fun signIn(
        username: String,
        password: String,
    ) {
        state.value = AccountState.SignedIn(username)
    }

    override suspend fun signOut() {
        state.value = AccountState.SignedOut()
    }
}

private class SampleReadingLists(
    private val library: SampleLibrary,
) : ReadingListRepository {
    override val membershipChanges = MutableStateFlow(0)
    override val marks: Flow<Map<Long, ListMark>> = flowOf(library.marks)

    override suspend fun lists(force: Boolean): List<ReadingList> = library.lists

    override suspend fun createList(
        title: String,
        kind: ListKind,
    ) = Unit

    override suspend fun renameList(
        list: ReadingList,
        title: String,
    ) = Unit

    override suspend fun deleteList(list: ReadingList) = Unit

    override suspend fun sortList(
        list: ReadingList,
        sort: ListSort,
    ) = Unit

    override fun entries(
        listId: Long,
        search: String,
        onLoaded: suspend (List<ListEntry>) -> Unit,
    ): Flow<PagingData<ListEntry>> = flow {
        val found = library.entries.filter { it.title.contains(search, ignoreCase = true) }
        onLoaded(found)
        emit(wholeList(found))
    }

    override suspend fun entry(seriesId: Long): ListEntry? = library.entries.firstOrNull { it.seriesId == seriesId }

    override suspend fun add(
        seriesId: Long,
        listId: Long,
    ) = Unit

    override suspend fun move(
        entry: ListEntry,
        listId: Long,
    ) = Unit

    override suspend fun remove(seriesId: Long) = Unit

    override suspend fun setChapter(
        entry: ListEntry,
        chapter: Int,
    ) = Unit

    override suspend fun rating(seriesId: Long): Double? = 9.0

    override suspend fun setRating(
        seriesId: Long,
        rating: Double?,
    ) = Unit

    override suspend fun importTitles(
        listId: Long,
        titles: List<String>,
    ) = Unit
}

private class SampleSettings : SettingsStore {
    override val current = MutableStateFlow(AppSettings())

    override fun setShowAdultTitles(show: Boolean) = current.update { it.copy(showAdultTitles = show) }

    override fun setChapterAlerts(enabled: Boolean) = current.update { it.copy(chapterAlerts = enabled) }

    override fun setWallpaperColors(enabled: Boolean) = current.update { it.copy(wallpaperColors = enabled) }
}

/** A list that ends with its first page. */
internal fun <T : Any> wholeList(items: List<T>): PagingData<T> {
    val end = LoadState.NotLoading(endOfPaginationReached = true)
    return PagingData.from(items, sourceLoadStates = LoadStates(refresh = end, prepend = end, append = end))
}
