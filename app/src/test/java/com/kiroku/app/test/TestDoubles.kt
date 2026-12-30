package com.kiroku.app.test

import androidx.paging.PagingData
import com.kiroku.app.core.common.Clock
import com.kiroku.app.core.model.CommentOrder
import com.kiroku.app.core.model.CreditedSeries
import com.kiroku.app.core.model.FollowedSeries
import com.kiroku.app.core.model.NewRelease
import com.kiroku.app.core.model.OfficialSource
import com.kiroku.app.core.model.PublisherCatalogue
import com.kiroku.app.core.model.PublisherProfile
import com.kiroku.app.core.model.RecentSearch
import com.kiroku.app.core.model.Review
import com.kiroku.app.core.model.ScoreVotes
import com.kiroku.app.core.model.SearchSpec
import com.kiroku.app.core.model.SeriesComment
import com.kiroku.app.core.model.SeriesDetails
import com.kiroku.app.core.model.SeriesRelease
import com.kiroku.app.core.model.SeriesSummary
import com.kiroku.app.core.model.TextPart
import com.kiroku.app.core.network.NetworkMonitor
import com.kiroku.app.core.settings.AppSettings
import com.kiroku.app.core.settings.SettingsStore
import com.kiroku.app.data.repository.CatalogueRepository
import com.kiroku.app.data.repository.FollowRepository
import com.kiroku.app.data.repository.OnlineCatalogue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.rules.TestWatcher
import org.junit.runner.Description

class MutableTestClock(
    var now: Long,
) : Clock {
    override fun nowEpochMillis(): Long = now
}

@OptIn(ExperimentalCoroutinesApi::class)
class MainDispatcherRule(
    val dispatcher: TestDispatcher = StandardTestDispatcher(),
) : TestWatcher() {
    override fun starting(description: Description) {
        Dispatchers.setMain(dispatcher)
    }

    override fun finished(description: Description) {
        Dispatchers.resetMain()
    }
}

class FakeNetworkMonitor(
    initialOnline: Boolean = true,
) : NetworkMonitor {
    val online = MutableStateFlow(initialOnline)
    override val isOnline: Flow<Boolean> = online
}

class FakeSettingsStore(
    initial: AppSettings = AppSettings(),
) : SettingsStore {
    private val state = MutableStateFlow(initial)
    override val current: StateFlow<AppSettings> = state

    override fun setShowAdultTitles(show: Boolean) {
        state.value = state.value.copy(showAdultTitles = show)
    }

    override fun setChapterAlerts(enabled: Boolean) {
        state.value = state.value.copy(chapterAlerts = enabled)
    }

    override fun setWallpaperColors(enabled: Boolean) {
        state.value = state.value.copy(wallpaperColors = enabled)
    }
}

class FakeFollowRepository : FollowRepository {
    override val followed = MutableStateFlow<List<FollowedSeries>>(emptyList())
    override val lastCheckedAtEpochMillis = MutableStateFlow<Long?>(null)
    val requestedMaxAges = mutableListOf<Long>()
    val seenSeriesIds = mutableListOf<Long>()
    var checkBlock: suspend () -> Set<Long> = { emptySet() }

    override fun isFollowed(seriesId: Long): Flow<Boolean> = followed.map { series -> series.any { it.id == seriesId } }

    override suspend fun follow(seriesId: Long) {
        followed.value += followedSeries(seriesId)
    }

    override suspend fun unfollow(seriesId: Long) {
        followed.value = followed.value.filterNot { it.id == seriesId }
    }

    override suspend fun markSeen(seriesId: Long) {
        seenSeriesIds += seriesId
    }

    override suspend fun markAllSeen() {
        followed.value = followed.value.map { it.copy(newReleases = emptyList()) }
    }

    override suspend fun checkForReleases(maxAgeMillis: Long): Set<Long> {
        requestedMaxAges += maxAgeMillis
        return checkBlock()
    }
}

class FakeCatalogueRepository : CatalogueRepository {
    val searchSpecs = mutableListOf<SearchSpec>()
    val recordedRecentSearches = mutableListOf<String>()
    val requestedSeriesIds = mutableListOf<Long>()
    val requestedSummaries = mutableListOf<Long>()
    val topResultRequests = mutableListOf<Pair<SearchSpec, Boolean>>()
    val topResults = MutableStateFlow<Map<String, List<SeriesSummary>>>(emptyMap())
    val recentSearches = MutableStateFlow<List<RecentSearch>>(emptyList())
    val series = MutableStateFlow<SeriesDetails?>(null)

    /** What the device knows already. */
    var saved: List<SeriesSummary> = emptyList()

    var searchFlow: (SearchSpec) -> Flow<PagingData<SeriesSummary>> = {
        flowOf(PagingData.empty())
    }
    var seriesFlow: () -> Flow<SeriesDetails?> = { series }
    var refreshTopResultsBlock: suspend (SearchSpec) -> Unit = {}
    var tagsBlock: suspend (String) -> List<String> = { emptyList() }
    var summaryBlock: suspend (Long) -> SeriesSummary = { seriesSummary(it) }
    var isSeriesFresh = false
    var refreshBlock: suspend (Long) -> Unit = {}

    override fun search(spec: SearchSpec): Flow<PagingData<SeriesSummary>> {
        searchSpecs += spec
        return searchFlow(spec)
    }

    override fun observeTopResults(
        spec: SearchSpec,
        limit: Int,
    ): Flow<List<SeriesSummary>> = topResults.map { it[spec.cacheKey].orEmpty().take(limit) }

    override suspend fun refreshTopResults(
        spec: SearchSpec,
        force: Boolean,
    ) {
        topResultRequests += spec to force
        refreshTopResultsBlock(spec)
    }

    override suspend fun suggestTags(prefix: String): List<String> = tagsBlock(prefix)

    override fun observeRecentSearches(): Flow<List<RecentSearch>> = recentSearches

    override suspend fun recordRecentSearch(query: String) {
        recordedRecentSearches += query
    }

    override suspend fun removeRecentSearch(query: String) {
        recentSearches.value = recentSearches.value.filterNot { it.query == query }
    }

    override suspend fun clearRecentSearches() {
        recentSearches.value = emptyList()
    }

    override suspend fun summary(seriesId: Long): SeriesSummary {
        requestedSummaries += seriesId
        return summaryBlock(seriesId)
    }

    override suspend fun savedSummaries(seriesIds: Collection<Long>): List<SeriesSummary> = saved.filter { it.id in seriesIds }

    override fun observeSeries(seriesId: Long): Flow<SeriesDetails?> = seriesFlow()

    override suspend fun hasFreshSeries(seriesId: Long): Boolean = isSeriesFresh

    override suspend fun refreshSeries(seriesId: Long) {
        requestedSeriesIds += seriesId
        refreshBlock(seriesId)
    }
}

class FakeOnlineCatalogue : OnlineCatalogue {
    val requests = mutableListOf<String>()
    var sourcesBlock: suspend () -> List<OfficialSource> = { emptyList() }
    var authorBlock: suspend () -> List<CreditedSeries> = { emptyList() }
    var publisherBlock: suspend () -> PublisherProfile = { publisherProfile() }
    var catalogueBlock: suspend () -> PublisherCatalogue = { PublisherCatalogue(emptyList(), emptyList()) }
    var reviewTextBlock: suspend () -> List<TextPart> = { emptyList() }
    var scoreVotesBlock: suspend () -> List<ScoreVotes> = { emptyList() }
    var newReleases: List<NewRelease> = emptyList()

    override suspend fun officialSources(seriesId: Long): List<OfficialSource> {
        requests += "sources $seriesId"
        return sourcesBlock()
    }

    override suspend fun seriesByAuthor(authorId: Long): List<CreditedSeries> {
        requests += "author $authorId"
        return authorBlock()
    }

    override suspend fun publisher(publisherId: Long): PublisherProfile {
        requests += "publisher $publisherId"
        return publisherBlock()
    }

    override suspend fun publisherCatalogue(publisherId: Long): PublisherCatalogue {
        requests += "catalogue $publisherId"
        return catalogueBlock()
    }

    override fun newReleases(onLoaded: suspend (List<NewRelease>) -> Unit): Flow<PagingData<NewRelease>> = flow {
        requests += "new releases"
        onLoaded(newReleases)
        emit(PagingData.from(newReleases))
    }

    override fun releaseHistory(seriesId: Long): Flow<PagingData<SeriesRelease>> = flowOf(PagingData.empty())

    override fun reviews(seriesId: Long): Flow<PagingData<Review>> = flowOf(PagingData.empty())

    override suspend fun reviewText(reviewId: Long): List<TextPart> {
        requests += "review $reviewId"
        return reviewTextBlock()
    }

    override fun comments(
        seriesId: Long,
        order: CommentOrder,
    ): Flow<PagingData<SeriesComment>> = flow {
        requests += "comments $seriesId $order"
        emit(PagingData.empty())
    }

    override suspend fun scoreVotes(seriesId: Long): List<ScoreVotes> {
        requests += "votes $seriesId"
        return scoreVotesBlock()
    }
}

fun publisherProfile(seriesCount: Int? = 3): PublisherProfile = PublisherProfile(
    name = "Shueisha",
    type = "Japanese",
    notes = null,
    siteUrl = null,
    seriesCount = seriesCount,
)

fun followedSeries(
    id: Long,
    genres: List<String> = listOf("Action"),
    newReleases: List<SeriesRelease> = emptyList(),
): FollowedSeries = FollowedSeries(
    id = id,
    title = "Series $id",
    coverUrl = null,
    genres = genres,
    newReleases = newReleases,
    latestRelease = newReleases.firstOrNull(),
)

fun seriesRelease(
    id: Long,
    chapter: String? = "$id",
    volume: String? = null,
): SeriesRelease = SeriesRelease(
    id = id,
    volume = volume,
    chapter = chapter,
    groups = listOf("Group"),
    day = "2026-12-20",
)

fun seriesSummary(
    id: Long,
    title: String = "Series $id",
    genres: List<String> = listOf("Action"),
): SeriesSummary = SeriesSummary(
    id = id,
    title = title,
    url = null,
    description = null,
    cover = null,
    type = "Manga",
    year = null,
    rating = null,
    ratingVotes = null,
    genres = genres,
    latestChapter = null,
    lastUpdatedEpochSeconds = null,
)
