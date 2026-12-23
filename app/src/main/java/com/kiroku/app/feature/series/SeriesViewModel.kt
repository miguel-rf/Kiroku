package com.kiroku.app.feature.series

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.kiroku.app.core.common.UiError
import com.kiroku.app.core.common.toUiError
import com.kiroku.app.core.model.ContentRestriction
import com.kiroku.app.core.model.contentRestriction
import com.kiroku.app.core.network.NetworkMonitor
import com.kiroku.app.core.settings.SettingsStore
import com.kiroku.app.data.repository.CatalogueRepository
import com.kiroku.app.data.repository.FollowRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SeriesUiState(
    val seriesId: Long,
    val content: SeriesDetailsUiModel? = null,
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val isOffline: Boolean = false,
    val error: UiError? = null,
    val restriction: ContentRestriction? = null,
    val isFollowed: Boolean = false,
)

class SeriesViewModel(
    private val seriesId: Long,
    private val repository: CatalogueRepository,
    private val followRepository: FollowRepository,
    networkMonitor: NetworkMonitor,
    settings: SettingsStore,
) : ViewModel() {
    private data class RefreshState(
        val isRefreshing: Boolean = false,
        val error: UiError? = null,
    )

    private val refreshState = MutableStateFlow(RefreshState())
    private var refreshJob: Job? = null

    // A failed read ends the flow it came from. Counting reads lets the next
    // refresh start a new one; without it the screen would load forever.
    private val cacheRead = MutableStateFlow(0)
    private var didCacheReadFail = false

    @OptIn(ExperimentalCoroutinesApi::class)
    private val content =
        cacheRead.flatMapLatest {
            combine(repository.observeSeries(seriesId), settings.current) { details, current ->
                details?.toUiModel(current.showAdultTitles)
            }.catch { failure ->
                didCacheReadFail = true
                refreshState.update { it.copy(error = failure.toUiError()) }
                emit(null)
            }
        }

    private val isOnline = networkMonitor.isOnline.catch { emit(true) }

    private val isFollowed = followRepository.isFollowed(seriesId).catch { emit(false) }

    val uiState =
        combine(content, refreshState, isOnline, settings.current, isFollowed) { content, refresh, online, settings, isFollowed ->
            SeriesUiState(
                seriesId = seriesId,
                content = content,
                isLoading = content == null && refresh.error == null,
                isRefreshing = refresh.isRefreshing,
                isOffline = !online,
                error = refresh.error,
                restriction =
                content?.let { contentRestriction(it.genres, settings.showAdultTitles) },
                isFollowed = isFollowed,
            )
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(stopTimeoutMillis = 5_000),
            initialValue = SeriesUiState(seriesId = seriesId),
        )

    init {
        // Going back and forth between the same few series must not send a
        // request every time.
        startRefresh(onlyIfStale = true)
        // Whoever opens the page sees the latest chapter on it.
        launchReportingFailure { followRepository.markSeen(seriesId) }
    }

    fun refresh() {
        startRefresh(onlyIfStale = false)
    }

    fun setFollowed(isFollowed: Boolean) {
        launchReportingFailure {
            if (isFollowed) followRepository.follow(seriesId) else followRepository.unfollow(seriesId)
        }
    }

    private fun launchReportingFailure(block: suspend () -> Unit) {
        viewModelScope.launch {
            try {
                block()
            } catch (failure: CancellationException) {
                throw failure
            } catch (failure: Throwable) {
                refreshState.update { it.copy(error = failure.toUiError()) }
            }
        }
    }

    private fun startRefresh(onlyIfStale: Boolean) {
        if (refreshJob?.isActive == true) return
        refreshJob =
            viewModelScope.launch {
                val error =
                    try {
                        if (!onlyIfStale || !repository.hasFreshSeries(seriesId)) {
                            refreshState.value = RefreshState(isRefreshing = true)
                            repository.refreshSeries(seriesId)
                        }
                        null
                    } catch (failure: CancellationException) {
                        throw failure
                    } catch (failure: Throwable) {
                        failure.toUiError()
                    }
                refreshState.value = RefreshState(error = error)
                if (didCacheReadFail) {
                    didCacheReadFail = false
                    cacheRead.update { it + 1 }
                }
            }
    }

    class Factory(
        private val seriesId: Long,
        private val repository: CatalogueRepository,
        private val followRepository: FollowRepository,
        private val networkMonitor: NetworkMonitor,
        private val settings: SettingsStore,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            require(modelClass.isAssignableFrom(SeriesViewModel::class.java)) {
                "Unsupported ViewModel type: " + modelClass.name
            }
            return SeriesViewModel(seriesId, repository, followRepository, networkMonitor, settings) as T
        }
    }
}
