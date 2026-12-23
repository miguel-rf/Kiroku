package com.kiroku.app.feature.following

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kiroku.app.core.common.UiError
import com.kiroku.app.core.common.toUiError
import com.kiroku.app.core.model.FollowedSeries
import com.kiroku.app.core.model.contentRestriction
import com.kiroku.app.core.network.NetworkMonitor
import com.kiroku.app.core.settings.SettingsStore
import com.kiroku.app.data.repository.FollowRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class FollowingUiState(
    val series: List<FollowedSeries> = emptyList(),
    val isLoading: Boolean = true,
    val isChecking: Boolean = false,
    val lastCheckedAtEpochMillis: Long? = null,
    val isOffline: Boolean = false,
    val error: UiError? = null,
) {
    val updatedCount: Int
        get() = series.count { it.newReleases.isNotEmpty() }
}

class FollowingViewModel(
    private val repository: FollowRepository,
    networkMonitor: NetworkMonitor,
    settings: SettingsStore,
) : ViewModel() {
    private data class CheckStatus(
        val isChecking: Boolean = false,
        val error: UiError? = null,
    )

    private val status = MutableStateFlow(CheckStatus())
    private var checkJob: Job? = null

    // A title that is hidden everywhere else must not appear here either.
    private val visibleSeries =
        combine(repository.followed, settings.current) { followed, current ->
            followed.filter { contentRestriction(it.genres, current.showAdultTitles) == null }
        }.catch { failure ->
            status.update { it.copy(error = failure.toUiError()) }
            emit(emptyList())
        }

    private val lastCheck = repository.lastCheckedAtEpochMillis.catch { emit(null) }

    private val isOnline = networkMonitor.isOnline.catch { emit(true) }

    val uiState: StateFlow<FollowingUiState> =
        combine(visibleSeries, status, lastCheck, isOnline) { series, status, lastCheck, online ->
            FollowingUiState(
                series = series,
                isLoading = false,
                isChecking = status.isChecking,
                lastCheckedAtEpochMillis = lastCheck,
                isOffline = !online,
                error = status.error,
            )
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(stopTimeoutMillis = 5_000),
            initialValue = FollowingUiState(),
        )

    init {
        startCheck(maxAgeMillis = RECENT_CHECK_MILLIS)
    }

    fun refresh() {
        startCheck(maxAgeMillis = 0L)
    }

    /** Repeats a check that failed, for example once the device is online again. */
    fun retryFailed() {
        if (status.value.error != null) refresh()
    }

    fun markAllSeen() {
        viewModelScope.launch {
            try {
                repository.markAllSeen()
            } catch (failure: CancellationException) {
                throw failure
            } catch (failure: Throwable) {
                status.update { it.copy(error = failure.toUiError()) }
            }
        }
    }

    private fun startCheck(maxAgeMillis: Long) {
        if (checkJob?.isActive == true) return
        checkJob =
            viewModelScope.launch {
                status.value = CheckStatus(isChecking = true)
                val error =
                    try {
                        repository.checkForReleases(maxAgeMillis)
                        null
                    } catch (failure: CancellationException) {
                        throw failure
                    } catch (failure: Throwable) {
                        failure.toUiError()
                    }
                status.value = CheckStatus(error = error)
            }
    }

    private companion object {
        const val RECENT_CHECK_MILLIS = 60L * 60L * 1_000L
    }
}
