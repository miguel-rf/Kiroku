package com.kiroku.app.feature.browse

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.paging.LoadState
import androidx.paging.compose.LazyPagingItems
import com.kiroku.app.core.designsystem.PageScaffold
import com.kiroku.app.core.designsystem.ReconnectEffect
import com.kiroku.app.core.designsystem.RefreshButton
import com.kiroku.app.core.designsystem.ScreenTopBar
import com.kiroku.app.core.model.ListMark
import com.kiroku.app.core.model.SeriesSummary
import com.kiroku.app.feature.search.SeriesFilterActions
import com.kiroku.app.feature.search.SeriesFilterRow
import com.kiroku.app.feature.search.SeriesResults

@Composable
fun BrowseScreen(
    title: String,
    state: BrowseUiState,
    results: LazyPagingItems<SeriesSummary>,
    marks: Map<Long, ListMark>,
    filterActions: SeriesFilterActions,
    onClearFilters: () -> Unit,
    onSeriesSelected: (Long) -> Unit,
    onBack: (() -> Unit)?,
    modifier: Modifier = Modifier,
    listState: LazyListState = rememberLazyListState(),
) {
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    ReconnectEffect(isOffline = state.isOffline, onReconnect = results::retry)

    PageScaffold(
        modifier = modifier,
        topBar = {
            ScreenTopBar(
                title = title,
                onBack = onBack,
                scrollBehavior = scrollBehavior,
                actions = {
                    RefreshButton(
                        onClick = results::refresh,
                        isEnabled = !state.isAwaitingResults && results.loadState.refresh !is LoadState.Loading,
                    )
                },
            )
        },
    ) { contentPadding ->
        Column(modifier = Modifier.fillMaxSize().padding(contentPadding)) {
            SeriesFilterRow(filters = state.filters, actions = filterActions)
            SeriesResults(
                results = results,
                marks = marks,
                isOffline = state.isOffline,
                isAwaitingResults = state.isAwaitingResults,
                canClearFilters = state.hasExtraFilters,
                onClearFilters = onClearFilters,
                onSeriesSelected = onSeriesSelected,
                modifier = Modifier.weight(1f).fillMaxWidth(),
                topBar = scrollBehavior.nestedScrollConnection,
                listState = listState,
            )
        }
    }
}
