package com.kiroku.app.feature.browse

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.paging.LoadState
import androidx.paging.compose.LazyPagingItems
import com.kiroku.app.R
import com.kiroku.app.core.designsystem.ReconnectEffect
import com.kiroku.app.core.designsystem.ScreenTopBar
import com.kiroku.app.core.model.SeriesSummary
import com.kiroku.app.feature.search.SeriesFilterActions
import com.kiroku.app.feature.search.SeriesFilterRow
import com.kiroku.app.feature.search.SeriesResults

@Composable
fun BrowseScreen(
    title: String,
    state: BrowseUiState,
    results: LazyPagingItems<SeriesSummary>,
    filterActions: SeriesFilterActions,
    onClearFilters: () -> Unit,
    onSeriesSelected: (Long) -> Unit,
    onBack: (() -> Unit)?,
    modifier: Modifier = Modifier,
    listState: LazyListState = rememberLazyListState(),
) {
    ReconnectEffect(isOffline = state.isOffline, onReconnect = results::retry)

    Scaffold(
        modifier = modifier,
        topBar = {
            ScreenTopBar(
                title = title,
                onBack = onBack,
                actions = {
                    IconButton(
                        onClick = results::refresh,
                        enabled = !state.isAwaitingResults && results.loadState.refresh !is LoadState.Loading,
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Refresh,
                            contentDescription = stringResource(R.string.action_refresh),
                        )
                    }
                },
            )
        },
    ) { contentPadding ->
        Column(modifier = Modifier.fillMaxSize().padding(contentPadding)) {
            SeriesFilterRow(
                filters = state.filters,
                actions = filterActions,
                modifier = Modifier.padding(vertical = 8.dp),
            )
            SeriesResults(
                results = results,
                isOffline = state.isOffline,
                isAwaitingResults = state.isAwaitingResults,
                canClearFilters = state.hasExtraFilters,
                onClearFilters = onClearFilters,
                onSeriesSelected = onSeriesSelected,
                modifier = Modifier.weight(1f).fillMaxWidth(),
                listState = listState,
            )
        }
    }
}
