package com.kiroku.app.feature.series

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kiroku.app.core.common.SectionState
import com.kiroku.app.core.common.loadSection
import com.kiroku.app.core.model.OfficialSource
import com.kiroku.app.core.model.ScoreVotes
import com.kiroku.app.data.repository.OnlineCatalogue
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** The sections of a series page that load themselves. Each is null until it came into view. */
data class SeriesExtras(
    val officialSources: SectionState<List<OfficialSource>>? = null,
    val scoreVotes: SectionState<List<ScoreVotes>>? = null,
)

/** The parts of a series page that take a request of their own and are not saved. */
class SeriesExtrasViewModel(
    private val seriesId: Long,
    private val catalogue: OnlineCatalogue,
) : ViewModel() {
    private val mutableSections = MutableStateFlow(SeriesExtras())

    val sections: StateFlow<SeriesExtras> = mutableSections.asStateFlow()

    /** Loads the sources once they come into view, and again after an error. */
    fun loadOfficialSources() {
        load(
            current = sections.value.officialSources,
            request = { catalogue.officialSources(seriesId) },
            show = { copy(officialSources = it) },
        )
    }

    fun loadScoreVotes() {
        load(
            current = sections.value.scoreVotes,
            request = { catalogue.scoreVotes(seriesId) },
            show = { copy(scoreVotes = it) },
        )
    }

    /** Repeats the sections that could not be loaded, for example once the device is online again. */
    fun retryFailed() {
        if (sections.value.officialSources is SectionState.Failed) loadOfficialSources()
        if (sections.value.scoreVotes is SectionState.Failed) loadScoreVotes()
    }

    private fun <T> load(
        current: SectionState<T>?,
        request: suspend () -> T,
        show: SeriesExtras.(SectionState<T>) -> SeriesExtras,
    ) {
        if (current is SectionState.Loading || current is SectionState.Loaded) return
        mutableSections.update { it.show(SectionState.Loading) }
        viewModelScope.launch {
            val result = loadSection(request)
            mutableSections.update { it.show(result) }
        }
    }
}
