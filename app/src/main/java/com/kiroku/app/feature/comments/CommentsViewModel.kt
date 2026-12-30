package com.kiroku.app.feature.comments

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.paging.PagingData
import androidx.paging.cachedIn
import com.kiroku.app.core.model.CommentOrder
import com.kiroku.app.core.model.SeriesComment
import com.kiroku.app.data.repository.OnlineCatalogue
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** The comments in one [order]. The other order gets its own stream, so it starts at its top. */
class CommentStream(
    val order: CommentOrder,
    val pages: Flow<PagingData<SeriesComment>>,
)

class CommentsViewModel(
    private val seriesId: Long,
    private val catalogue: OnlineCatalogue,
) : ViewModel() {
    // Both are kept, so going back and forth between them asks the server only once for each.
    private val streams = mutableMapOf<CommentOrder, CommentStream>()
    private val mutableShown = MutableStateFlow(streamOf(CommentOrder.MOST_USEFUL))

    val shown: StateFlow<CommentStream> = mutableShown.asStateFlow()

    fun selectOrder(order: CommentOrder) {
        mutableShown.value = streamOf(order)
    }

    private fun streamOf(order: CommentOrder): CommentStream = streams.getOrPut(order) {
        CommentStream(order, catalogue.comments(seriesId, order).cachedIn(viewModelScope))
    }
}
