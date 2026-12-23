package com.kiroku.app.test

import androidx.paging.PagingData
import com.kiroku.app.core.common.Clock
import com.kiroku.app.core.model.RecentSearch
import com.kiroku.app.core.model.SearchSpec
import com.kiroku.app.core.model.SeriesDetails
import com.kiroku.app.core.model.SeriesSummary
import com.kiroku.app.core.network.NetworkMonitor
import com.kiroku.app.core.settings.AppSettings
import com.kiroku.app.core.settings.SettingsStore
import com.kiroku.app.data.repository.CatalogueRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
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
}

class FakeCatalogueRepository : CatalogueRepository {
    val searchSpecs = mutableListOf<SearchSpec>()
    val recordedRecentSearches = mutableListOf<String>()
    val requestedSeriesIds = mutableListOf<Long>()
    val topResultRequests = mutableListOf<Pair<SearchSpec, Boolean>>()
    val topResults = MutableStateFlow<Map<String, List<SeriesSummary>>>(emptyMap())
    val recentSearches = MutableStateFlow<List<RecentSearch>>(emptyList())
    val series = MutableStateFlow<SeriesDetails?>(null)

    var searchFlow: (SearchSpec) -> Flow<PagingData<SeriesSummary>> = {
        flowOf(PagingData.empty())
    }
    var seriesFlow: () -> Flow<SeriesDetails?> = { series }
    var refreshTopResultsBlock: suspend (SearchSpec) -> Unit = {}
    var tagsBlock: suspend (String) -> List<String> = { emptyList() }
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

    override fun observeSeries(seriesId: Long): Flow<SeriesDetails?> = seriesFlow()

    override suspend fun hasFreshSeries(seriesId: Long): Boolean = isSeriesFresh

    override suspend fun refreshSeries(seriesId: Long) {
        requestedSeriesIds += seriesId
        refreshBlock(seriesId)
    }
}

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
