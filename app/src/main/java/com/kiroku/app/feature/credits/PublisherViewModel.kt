package com.kiroku.app.feature.credits

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kiroku.app.core.common.SectionState
import com.kiroku.app.core.common.loadSection
import com.kiroku.app.core.model.PublisherCatalogue
import com.kiroku.app.core.model.PublisherProfile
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

data class PublisherUiState(
    val profile: SectionState<PublisherProfile> = SectionState.Loading,
    // Null while the user has not asked for a list that is large to download.
    val catalogue: SectionState<PublisherCatalogue>? = null,
    val hidesAdultTitles: Boolean = true,
    val isOffline: Boolean = false,
)

class PublisherViewModel(
    private val publisherId: Long,
    private val onlineCatalogue: OnlineCatalogue,
    networkMonitor: NetworkMonitor,
    settings: SettingsStore,
) : ViewModel() {
    private val profile = MutableStateFlow<SectionState<PublisherProfile>>(SectionState.Loading)
    private val catalogue = MutableStateFlow<SectionState<PublisherCatalogue>?>(null)
    private val isOnline = networkMonitor.isOnline.catch { emit(true) }

    val uiState: StateFlow<PublisherUiState> =
        combine(profile, catalogue, settings.current, isOnline) { profile, catalogue, current, online ->
            PublisherUiState(
                profile = profile,
                catalogue = catalogue,
                hidesAdultTitles = !current.showAdultTitles,
                isOffline = !online,
            )
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(stopTimeoutMillis = 5_000),
            initialValue = PublisherUiState(),
        )

    init {
        loadProfile()
    }

    fun loadCatalogue() {
        val current = catalogue.value
        if (current is SectionState.Loading || current is SectionState.Loaded) return
        catalogue.value = SectionState.Loading
        viewModelScope.launch {
            catalogue.value = loadSection { onlineCatalogue.publisherCatalogue(publisherId) }
        }
    }

    /** Repeats whatever could not be loaded. */
    fun retry() {
        if (profile.value is SectionState.Failed) loadProfile()
        if (catalogue.value is SectionState.Failed) loadCatalogue()
    }

    private fun loadProfile() {
        profile.value = SectionState.Loading
        viewModelScope.launch {
            val loaded = loadSection { onlineCatalogue.publisher(publisherId) }
            profile.value = loaded
            val seriesCount = (loaded as? SectionState.Loaded)?.value?.seriesCount
            if (seriesCount != null && seriesCount <= LARGEST_AUTOMATIC_LIST) loadCatalogue()
        }
    }

    private companion object {
        // About 100 kilobytes. The largest publishers have more than 13,000 series.
        const val LARGEST_AUTOMATIC_LIST = 1_500
    }
}
