package com.kiroku.app.feature.credits

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kiroku.app.core.common.SectionState
import com.kiroku.app.core.common.loadSection
import com.kiroku.app.core.model.CreditedSeries
import com.kiroku.app.core.model.contentRestriction
import com.kiroku.app.core.network.NetworkMonitor
import com.kiroku.app.core.settings.SettingsStore
import com.kiroku.app.data.repository.OnlineCatalogue
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class AuthorUiState(
    val series: SectionState<List<CreditedSeries>> = SectionState.Loading,
    val isOffline: Boolean = false,
)

class AuthorViewModel(
    private val authorId: Long,
    private val catalogue: OnlineCatalogue,
    networkMonitor: NetworkMonitor,
    settings: SettingsStore,
) : ViewModel() {
    private val series = MutableStateFlow<SectionState<List<CreditedSeries>>>(SectionState.Loading)
    private val isOnline = networkMonitor.isOnline.catch { emit(true) }

    val uiState: StateFlow<AuthorUiState> =
        combine(series, settings.current, isOnline) { series, current, online ->
            AuthorUiState(
                series = series.withoutRestricted(current.showAdultTitles),
                isOffline = !online,
            )
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(stopTimeoutMillis = 5_000),
            initialValue = AuthorUiState(),
        )

    init {
        load()
    }

    fun retry() {
        if (series.value is SectionState.Failed) load()
    }

    private fun load() {
        series.value = SectionState.Loading
        viewModelScope.launch {
            series.value = loadSection { catalogue.seriesByAuthor(authorId) }
        }
    }

    private fun SectionState<List<CreditedSeries>>.withoutRestricted(
        showAdultTitles: Boolean,
    ): SectionState<List<CreditedSeries>> = if (this is SectionState.Loaded) {
        SectionState.Loaded(value.filter { contentRestriction(it.genres.orEmpty(), showAdultTitles) == null })
    } else {
        this
    }
}
