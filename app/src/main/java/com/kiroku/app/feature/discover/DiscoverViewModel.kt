package com.kiroku.app.feature.discover

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kiroku.app.core.common.UiError
import com.kiroku.app.core.common.toUiError
import com.kiroku.app.core.model.SearchSpec
import com.kiroku.app.core.model.SeriesChart
import com.kiroku.app.core.model.SeriesSummary
import com.kiroku.app.core.network.NetworkMonitor
import com.kiroku.app.core.settings.SettingsStore
import com.kiroku.app.data.repository.CatalogueRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.transformLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch

data class ChartUiState(
    val chart: SeriesChart,
    val series: List<SeriesSummary> = emptyList(),
    val isLoading: Boolean = true,
    val error: UiError? = null,
)

data class DiscoverUiState(
    val charts: List<ChartUiState> = SeriesChart.entries.map { ChartUiState(it) },
    val includesAdult: Boolean = false,
    // Only while the user waits for a refresh, not while a row fills by itself.
    val isRefreshing: Boolean = false,
    val isOffline: Boolean = false,
)

data class TagSuggestions(
    val tags: List<String> = emptyList(),
    val isLoading: Boolean = false,
    val error: UiError? = null,
)

class DiscoverViewModel(
    private val repository: CatalogueRepository,
    networkMonitor: NetworkMonitor,
    private val settings: SettingsStore,
) : ViewModel() {
    // The attempt number lets the same text be asked for again after an error.
    private data class TagQuery(
        val prefix: String = "",
        val attempt: Int = 0,
    )

    private data class LoadStatus(
        val isLoading: Boolean = false,
        val error: UiError? = null,
    )

    private val loadStatus = MutableStateFlow<Map<SeriesChart, LoadStatus>>(emptyMap())
    private val loadJobs = mutableMapOf<SeriesChart, Job>()
    private val isRefreshing = MutableStateFlow(false)
    private var refreshJob: Job? = null

    /** Read directly by the text field, which must get typed text back at once. */
    var tagText by mutableStateOf("")
        private set
    private val tagQuery = MutableStateFlow(TagQuery())

    @OptIn(ExperimentalCoroutinesApi::class)
    private val series: Flow<Map<SeriesChart, List<SeriesSummary>>> =
        settings.current
            .map { it.showAdultTitles }
            .distinctUntilChanged()
            .flatMapLatest {
                combine(SeriesChart.entries.map(::savedSeries)) { lists ->
                    SeriesChart.entries.zip(lists).toMap()
                }
            }

    private val isOnline = networkMonitor.isOnline.catch { emit(true) }

    val uiState: StateFlow<DiscoverUiState> =
        combine(series, loadStatus, settings.current, isRefreshing, isOnline) { series, status, settings, refreshing, online ->
            DiscoverUiState(
                charts =
                SeriesChart.entries.map { chart ->
                    ChartUiState(
                        chart = chart,
                        series = series[chart].orEmpty(),
                        isLoading = status[chart]?.isLoading ?: true,
                        error = status[chart]?.error,
                    )
                },
                includesAdult = settings.showAdultTitles,
                isRefreshing = refreshing,
                isOffline = !online,
            )
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(stopTimeoutMillis = 5_000),
            initialValue = DiscoverUiState(includesAdult = settings.current.value.showAdultTitles),
        )

    @OptIn(ExperimentalCoroutinesApi::class)
    val tagSuggestions: StateFlow<TagSuggestions> =
        tagQuery
            .transformLatest { (prefix) ->
                if (prefix.length < MIN_TAG_PREFIX_LENGTH) {
                    emit(TagSuggestions())
                    return@transformLatest
                }
                emit(TagSuggestions(isLoading = true))
                delay(SETTLE_DELAY_MILLIS)
                emit(suggestTags(prefix))
            }.stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(stopTimeoutMillis = 5_000),
                initialValue = TagSuggestions(),
            )

    init {
        viewModelScope.launch {
            // The rankings differ with and without adult titles, so the ones on
            // screen are loaded again when that setting changes.
            settings.current
                .map { it.showAdultTitles }
                .distinctUntilChanged()
                .drop(1)
                .collect { loadStatus.value.keys.forEach { chart -> load(chart, force = false) } }
        }
    }

    /** Loads [chart] when its row comes into view, unless its saved copy is recent. */
    fun onChartVisible(chart: SeriesChart) {
        // Scrolling back and forth must not restart a request that is on its way.
        if (loadJobs[chart]?.isActive != true) load(chart, force = false)
    }

    /** Loads every ranking that was shown so far again. */
    fun refresh() {
        loadStatus.value.keys.forEach { chart -> load(chart, force = true) }
        val loading = loadJobs.values.toList()
        refreshJob?.cancel()
        refreshJob =
            viewModelScope.launch {
                isRefreshing.value = true
                loading.joinAll()
                isRefreshing.value = false
            }
    }

    /** Repeats the rankings that could not be loaded. */
    fun retryFailed() {
        loadStatus.value
            .filterValues { it.error != null }
            .keys
            .forEach { chart -> load(chart, force = false) }
    }

    fun updateTagText(text: String) {
        tagText = text
        tagQuery.value = TagQuery(prefix = text.trim())
    }

    fun retryTags() {
        tagQuery.update { it.copy(attempt = it.attempt + 1) }
    }

    private fun load(
        chart: SeriesChart,
        force: Boolean,
    ) {
        loadJobs[chart]?.cancel()
        loadJobs[chart] =
            viewModelScope.launch {
                setStatus(chart, LoadStatus(isLoading = true))
                val error =
                    try {
                        repository.refreshTopResults(specFor(chart), force)
                        null
                    } catch (failure: CancellationException) {
                        throw failure
                    } catch (failure: Throwable) {
                        failure.toUiError()
                    }
                setStatus(chart, LoadStatus(error = error))
            }
    }

    private suspend fun suggestTags(prefix: String): TagSuggestions = try {
        TagSuggestions(tags = repository.suggestTags(prefix).take(MAX_SUGGESTIONS))
    } catch (failure: CancellationException) {
        throw failure
    } catch (failure: Throwable) {
        TagSuggestions(error = failure.toUiError())
    }

    private fun savedSeries(chart: SeriesChart): Flow<List<SeriesSummary>> = repository
        .observeTopResults(specFor(chart), SERIES_PER_CHART)
        .catch { failure ->
            setStatus(chart, LoadStatus(error = failure.toUiError()))
            emit(emptyList())
        }

    private fun setStatus(
        chart: SeriesChart,
        status: LoadStatus,
    ) {
        loadStatus.update { it + (chart to status) }
    }

    private fun specFor(chart: SeriesChart): SearchSpec = SearchSpec(
        chart = chart,
        includesAdult = settings.current.value.showAdultTitles,
    )

    private companion object {
        const val SERIES_PER_CHART = 15
        const val MIN_TAG_PREFIX_LENGTH = 2
        const val MAX_SUGGESTIONS = 12
        const val SETTLE_DELAY_MILLIS = 500L
    }
}
