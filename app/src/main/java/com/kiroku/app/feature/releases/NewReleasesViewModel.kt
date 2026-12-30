package com.kiroku.app.feature.releases

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.paging.PagingData
import androidx.paging.cachedIn
import com.kiroku.app.core.model.ListMark
import com.kiroku.app.core.model.NewRelease
import com.kiroku.app.core.model.SeriesSummary
import com.kiroku.app.core.network.NetworkMonitor
import com.kiroku.app.core.settings.SettingsStore
import com.kiroku.app.data.repository.CatalogueRepository
import com.kiroku.app.data.repository.FollowRepository
import com.kiroku.app.data.repository.OnlineCatalogue
import com.kiroku.app.data.repository.ReadingListRepository
import com.kiroku.app.data.repository.SummaryLookup
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

data class NewReleasesUiState(
    // Covers and genres, which MangaUpdates does not send with the releases, by series.
    val summaries: Map<Long, SeriesSummary> = emptyMap(),
    // Series on a list of whoever is signed in.
    val marks: Map<Long, ListMark> = emptyMap(),
    // Series followed on this device.
    val followedIds: Set<Long> = emptySet(),
    val showsAdultTitles: Boolean = false,
    val isOffline: Boolean = false,
)

class NewReleasesViewModel(
    onlineCatalogue: OnlineCatalogue,
    catalogueRepository: CatalogueRepository,
    followRepository: FollowRepository,
    listRepository: ReadingListRepository,
    networkMonitor: NetworkMonitor,
    settings: SettingsStore,
) : ViewModel() {
    private val lookup = SummaryLookup(viewModelScope, catalogueRepository)

    // What is saved is added before a page shows, so a title that is known to be hidden never flashes up.
    val releases: Flow<PagingData<NewRelease>> =
        onlineCatalogue
            .newReleases(onLoaded = { releases -> lookup.addSaved(releases.map { it.seriesId }) })
            .cachedIn(viewModelScope)

    val uiState: StateFlow<NewReleasesUiState> =
        combine(
            lookup.summaries,
            listRepository.marks,
            followRepository.followed.map { followed -> followed.map { it.id }.toSet() }.distinctUntilChanged(),
            settings.current,
            networkMonitor.isOnline.catch { emit(true) },
        ) { summaries, marks, followedIds, current, online ->
            NewReleasesUiState(
                summaries = summaries,
                marks = marks,
                followedIds = followedIds,
                showsAdultTitles = current.showAdultTitles,
                isOffline = !online,
            )
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(stopTimeoutMillis = 5_000),
            initialValue = NewReleasesUiState(showsAdultTitles = settings.current.value.showAdultTitles),
        )

    /** Finds the cover and the genres for a row that is on the screen. */
    fun loadSummary(seriesId: Long) = lookup.request(seriesId)
}
