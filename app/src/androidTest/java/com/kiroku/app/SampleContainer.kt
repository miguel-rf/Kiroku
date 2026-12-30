package com.kiroku.app

import androidx.paging.LoadState
import androidx.paging.LoadStates
import androidx.paging.PagingData
import com.kiroku.app.core.model.CommentOrder
import com.kiroku.app.core.model.Contributor
import com.kiroku.app.core.model.CoverImage
import com.kiroku.app.core.model.CreditedSeries
import com.kiroku.app.core.model.FollowedSeries
import com.kiroku.app.core.model.ListEntry
import com.kiroku.app.core.model.ListKind
import com.kiroku.app.core.model.ListMark
import com.kiroku.app.core.model.ListSort
import com.kiroku.app.core.model.Magazine
import com.kiroku.app.core.model.NewRelease
import com.kiroku.app.core.model.OfficialSource
import com.kiroku.app.core.model.Popularity
import com.kiroku.app.core.model.Publisher
import com.kiroku.app.core.model.PublisherCatalogue
import com.kiroku.app.core.model.PublisherProfile
import com.kiroku.app.core.model.ReadingList
import com.kiroku.app.core.model.RecentSearch
import com.kiroku.app.core.model.RecommendedSeries
import com.kiroku.app.core.model.RelatedSeries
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
import java.util.Locale

/** Everything the app needs, filled with made-up series. Changes work, but only until the test ends. */
internal class SampleContainer(
    covers: SampleCovers,
    account: AccountState = AccountState.SignedIn("reader"),
    isOnline: Boolean = true,
    followsSeries: Boolean = true,
) : AppContainer {
    private val library = SampleLibrary(covers)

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

    companion object {
        /** A series with everything a page can show. */
        const val FULL_SERIES = 1L

        /** A series without a cover, of which little is known. */
        const val SPARSE_SERIES = 12L

        /** A series that was never loaded. */
        const val UNKNOWN_SERIES = 99L
    }
}

private class SampleLibrary(
    private val covers: SampleCovers,
) {
    val series: List<SeriesSummary> =
        listOf(
            summary(1, "The Lighthouse Keeper’s Atlas", "Manga", 2021, 8.74, 64, "Adventure", "Fantasy", "Mystery", "Slice of Life"),
            summary(2, "Seven Winters in the Glass Harbour", "Manhwa", 2019, 8.31, 112, "Drama", "Historical", "Romance"),
            summary(3, "Clockwork Harvest", "Manga", 2023, 7.92, 38, "Mecha", "Sci-fi"),
            summary(4, "My Neighbour Repairs Comets", "Manga", 2020, 8.05, 87, "Comedy", "Slice of Life"),
            summary(5, "Ember and Tide", "Manhua", 2022, 7.48, 203, "Action", "Fantasy", "Martial Arts"),
            summary(6, "The Night Train That Never Asked Where Anybody Wanted to Go", "Novel", 2018, 8.9, 9, "Psychological"),
            summary(7, "Moonlit Ledger", "Manga", 2017, 7.75, 51, "Mystery", "Supernatural"),
            summary(8, "Cedar Street Detectives", "Manhwa", 2024, 7.1, 26, "Mystery", "Shounen"),
            summary(9, "A Cartographer of Small Rooms", "Manga", 2016, 8.22, 44, "Josei", "Slice of Life"),
            summary(10, "Tea for the Ninth Dragon", "Manhua", 2021, 7.66, 178, "Comedy", "Fantasy"),
            summary(11, "Rooftop Orchestra", "Manga", 2015, 8.41, 95, "Drama", "School Life"),
            summary(12, "The Quiet Volcano", "Manga", 2025, null, null, "Drama").copy(cover = null, ratingVotes = null),
        )

    val releases: List<SeriesRelease> =
        (64 downTo 45).map { chapter ->
            SeriesRelease(
                id = chapter.toLong(),
                volume = if (chapter > 60) null else (chapter / 8 + 1).toString(),
                chapter = chapter.toString(),
                groups = if (chapter % 5 == 0) listOf("Harbour Scans", "Night Shift") else listOf("Harbour Scans"),
                day = "2026-%02d-%02d".format(Locale.ROOT, 12 - (64 - chapter) / 4, 27 - (64 - chapter) % 4 * 7),
            )
        }

    // On two days, so the pictures show where one of them ends.
    val newReleases: List<NewRelease> =
        series.mapIndexed { index, item ->
            NewRelease(
                seriesId = item.id,
                seriesTitle = item.title,
                release =
                SeriesRelease(
                    id = 1_000L - index,
                    volume = if (index % 5 == 3) (index + 1).toString() else null,
                    chapter = if (index % 5 == 3) null else (item.latestChapter ?: 1).toString(),
                    groups = if (index % 4 == 1) listOf("Harbour Scans", "Night Shift") else listOf("Harbour Scans"),
                    day = if (index < 5) "2026-12-30" else "2026-12-29",
                ),
            )
        }

    val followed: List<FollowedSeries> =
        listOf(
            follow(series[0], newReleases = releases.take(2)),
            follow(series[4], newReleases = releases.take(1)),
            follow(series[1]),
            follow(series[8]),
            follow(series[10]).copy(latestRelease = null),
            follow(series[11]),
        )

    val lists: List<ReadingList> =
        listOf("Reading List", "Wish List", "Complete List", "Unfinished List", "On Hold List", "Weekend reads")
            .mapIndexed { index, title ->
                ReadingList(id = index.toLong(), title = title, sort = ListSort.DATE_CHANGED, isOwn = index > 4)
            }

    val entries: List<ListEntry> =
        series.mapIndexed { index, item ->
            ListEntry(
                seriesId = item.id,
                title = item.title,
                listId = 0L,
                chapter = item.latestChapter?.let { it - index * 3 % it } ?: 1,
                volume = null,
                rating = if (index % 3 == 0) 10.0 - index / 3 else null,
                latestChapter = item.latestChapter,
            )
        }

    val marks: Map<Long, ListMark> =
        entries
            .filterIndexed { index, _ -> index % 3 != 0 }
            .associate { entry ->
                val hasBegun = entry.seriesId != 3L
                entry.seriesId to ListMark(lists[if (hasBegun) 0 else 1].title, entry.chapter.takeIf { hasBegun })
            }

    val comments: List<SeriesComment> =
        listOf(
            comment(
                id = 1L,
                subject = "Bring a scarf",
                rating = 9.5,
                usefulVotes = 52,
                TextPart("I came for the art and stayed for the weather reports. Every island feels like a place somebody has lived in."),
            ),
            comment(
                id = 2L,
                subject = "About the last letter",
                rating = 8.0,
                usefulVotes = 17,
                TextPart("Stop here if you have not finished volume 7.\n\n"),
                TextPart("The harbour master drew the island himself, and the cat knew all along.", isSpoiler = true),
                TextPart("\n\nReading the first chapters again after that is half the fun."),
            ),
            comment(
                id = 3L,
                subject = "Not for everybody",
                rating = null,
                usefulVotes = -3,
                TextPart(
                    "The first volume takes its time, and so does the second. There are eleven pages about how to fold a map. " +
                        "I like slow stories, but this one stops to look at every gull. The art is lovely, the letters are " +
                        "lovely, and I still could not say what the ferry captain wants. By the time the storm arrives, I had " +
                        "forgotten who was on the boat. Maybe it reads better in one go on a rainy weekend, with tea, a " +
                        "blanket, and nowhere to be. I will give it another try when the next volume is out.",
                ),
            ),
        )

    val credits: List<CreditedSeries> =
        series.map { CreditedSeries(id = it.id, title = it.title, year = it.year?.toInt(), genres = it.genres) }

    fun details(seriesId: Long): SeriesDetails? {
        val summary = series.firstOrNull { it.id == seriesId } ?: return null
        if (seriesId == SampleContainer.SPARSE_SERIES) return sparseDetails(summary)
        return SeriesDetails(
            summary = summary,
            alternativeTitles =
            listOf(
                "Toudaimori no Chizu",
                "燈台守の地図",
                "El atlas del farero",
                "Der Atlas des Leuchtturmwärters",
                "L’Atlas du gardien de phare",
                "Атлас смотрителя маяка",
            ),
            categories =
            listOf(
                "Beautiful Artwork",
                "Hidden Island",
                "Maps",
                "Sea Voyage",
                "Strong Female Lead",
                "Found Family",
                "Letters",
                "Storm",
                "Small Town",
                "Time Skip",
                "Travel",
                "Old Friends",
                "Mysterious Past",
                "Slow Romance",
                "Cats",
            ),
            contributors =
            listOf(
                Contributor(id = 1L, name = "KURODA Mio", role = "Author", url = WEB_URL),
                Contributor(id = 2L, name = "ANDERSEN Finn", role = "Artist", url = WEB_URL),
                Contributor(id = null, name = "Studio Beacon", role = "Assistant", url = null),
            ),
            publishers =
            listOf(
                Publisher(id = 1L, name = "Northwind Press", type = "Original", notes = null, url = WEB_URL),
                Publisher(id = 2L, name = "Paper Boat Books", type = "English", notes = "5 Volumes, Ongoing", url = WEB_URL),
            ),
            status = "9 Volumes (Ongoing)",
            licensed = true,
            completed = false,
            isFullDetailCached = true,
            relatedSeries =
            listOf(
                RelatedSeries(id = 2L, title = series[1].title, relation = "Prequel", genres = series[1].genres),
                RelatedSeries(id = 7L, title = series[6].title, relation = "Side Story", genres = series[6].genres),
            ),
            recommendations =
            series.drop(1).take(8).map {
                RecommendedSeries(id = it.id, title = it.title, coverUrl = it.cover?.largeUrl, genres = it.genres)
            },
            popularity =
            Popularity(
                monthRank = 12,
                previousMonthRank = 18,
                reading = 15_230,
                wished = 4_210,
                completed = 2_875,
                unfinished = 640,
            ),
            animeStart = "Volume 1, Chapter 1",
            magazines = listOf("Comic Harbour", "Monthly Compass"),
        )
    }

    private fun sparseDetails(summary: SeriesSummary): SeriesDetails = SeriesDetails(
        summary = summary,
        alternativeTitles = emptyList(),
        categories = emptyList(),
        contributors = listOf(Contributor(id = 1L, name = "KURODA Mio", role = "Author", url = WEB_URL)),
        publishers = emptyList(),
        status = null,
        licensed = false,
        completed = false,
        isFullDetailCached = true,
    )

    private fun summary(
        id: Int,
        title: String,
        type: String,
        year: Int,
        rating: Double?,
        latestChapter: Int?,
        vararg genres: String,
    ): SeriesSummary = SeriesSummary(
        id = id.toLong(),
        title = title,
        url = WEB_URL,
        description = DESCRIPTION,
        cover = CoverImage(originalUrl = covers.url(id), thumbnailUrl = covers.url(id), width = null, height = null),
        type = type,
        year = year.toString(),
        rating = rating,
        ratingVotes = id * 317,
        genres = genres.toList(),
        latestChapter = latestChapter,
        lastUpdatedEpochSeconds = null,
    )

    private fun comment(
        id: Long,
        subject: String,
        rating: Double?,
        usefulVotes: Int,
        vararg text: TextPart,
    ): SeriesComment = SeriesComment(
        id = id,
        subject = subject,
        text = text.toList(),
        rating = rating,
        usefulVotes = usefulVotes,
        writtenAtEpochSeconds = 1_700_000_000L + id * 20_000_000L,
    )

    private fun follow(
        summary: SeriesSummary,
        newReleases: List<SeriesRelease> = emptyList(),
    ): FollowedSeries = FollowedSeries(
        id = summary.id,
        title = summary.title,
        coverUrl = summary.cover?.largeUrl,
        genres = summary.genres,
        newReleases = newReleases,
        latestRelease = releases.first(),
    )

    private companion object {
        const val WEB_URL = "https://www.mangaupdates.com"
        const val DESCRIPTION =
            "Every light on the northern coast has a keeper, and every keeper draws one page of the same map. " +
                "When Hana inherits the oldest tower, she finds that her page shows an island nobody has ever seen. " +
                "The harbour master calls it a joke, the ferry captain changes the subject, and the cat refuses to " +
                "leave the boat.\n\nSo she packs a compass, a tin of tea, and the last letter her grandmother wrote, " +
                "and sets out to finish the drawing. A quiet story about weather, old friendships, and the places " +
                "that only exist once somebody has looked for them."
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
