package com.kiroku.app.feature.reviews

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.paging.PagingData
import androidx.paging.cachedIn
import com.kiroku.app.core.common.SectionState
import com.kiroku.app.core.common.loadSection
import com.kiroku.app.core.model.Review
import com.kiroku.app.core.model.TextPart
import com.kiroku.app.data.repository.OnlineCatalogue
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class ReviewsViewModel(
    seriesId: Long,
    private val catalogue: OnlineCatalogue,
) : ViewModel() {
    private val mutableTexts = MutableStateFlow<Map<Long, SectionState<List<TextPart>>>>(emptyMap())

    val reviews: Flow<PagingData<Review>> = catalogue.reviews(seriesId).cachedIn(viewModelScope)

    /** The whole texts that were asked for, by review. The list itself only holds the first lines. */
    val texts: StateFlow<Map<Long, SectionState<List<TextPart>>>> = mutableTexts.asStateFlow()

    fun loadText(reviewId: Long) {
        val current = texts.value[reviewId]
        if (current is SectionState.Loading || current is SectionState.Loaded) return
        mutableTexts.update { it + (reviewId to SectionState.Loading) }
        viewModelScope.launch {
            val text = loadSection { catalogue.reviewText(reviewId) }
            mutableTexts.update { it + (reviewId to text) }
        }
    }
}
