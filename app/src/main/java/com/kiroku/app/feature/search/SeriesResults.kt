package com.kiroku.app.feature.search

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.ListItemShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.paging.LoadState
import androidx.paging.compose.LazyPagingItems
import androidx.paging.compose.itemKey
import com.kiroku.app.R
import com.kiroku.app.core.common.UiError
import com.kiroku.app.core.common.toUiError
import com.kiroku.app.core.designsystem.ErrorPane
import com.kiroku.app.core.designsystem.InlineErrorBanner
import com.kiroku.app.core.designsystem.MessagePane
import com.kiroku.app.core.designsystem.OfflineBanner
import com.kiroku.app.core.designsystem.PAGE_PADDING
import com.kiroku.app.core.designsystem.PlaceholderBlock
import com.kiroku.app.core.designsystem.PulsingBox
import com.kiroku.app.core.designsystem.ROW_COVER_SIZE
import com.kiroku.app.core.designsystem.RefreshBox
import com.kiroku.app.core.designsystem.RowGroup
import com.kiroku.app.core.designsystem.SeriesRow
import com.kiroku.app.core.designsystem.nextPageState
import com.kiroku.app.core.designsystem.raisedRowColors
import com.kiroku.app.core.model.SeriesSummary
import kotlinx.coroutines.delay

/** The results of a search or of browsing, including their loading, empty, and error states. A [topBar] moves along with the rows. */
@Composable
internal fun SeriesResults(
    results: LazyPagingItems<SeriesSummary>,
    isOffline: Boolean,
    isAwaitingResults: Boolean,
    canClearFilters: Boolean,
    onClearFilters: () -> Unit,
    onSeriesSelected: (Long) -> Unit,
    modifier: Modifier = Modifier,
    selectedSeriesId: Long? = null,
    topBar: NestedScrollConnection? = null,
    listState: LazyListState = rememberLazyListState(),
) {
    val refreshState = results.loadState.refresh
    when {
        // Rows stay readable until the next search really starts. Swapping them
        // for placeholders on every key press made the screen flicker.
        results.itemCount > 0 -> {
            RefreshBox(
                isRefreshing = refreshState is LoadState.Loading,
                onRefresh = results::refresh,
                modifier = modifier,
            ) {
                SeriesResultList(
                    results = results,
                    isOffline = isOffline,
                    selectedSeriesId = selectedSeriesId,
                    listState = listState,
                    onSeriesSelected = onSeriesSelected,
                    modifier = if (topBar == null) Modifier else Modifier.nestedScroll(topBar),
                )
            }
        }

        isAwaitingResults || refreshState is LoadState.Loading -> {
            ResultsPlaceholder(modifier = modifier)
        }

        refreshState is LoadState.Error -> {
            ErrorPane(
                error = refreshState.error.toUiError(),
                onRetry = results::retry,
                modifier = modifier,
            )
        }

        else -> {
            EmptyResults(
                canClearFilters = canClearFilters,
                onClearFilters = onClearFilters,
                modifier = modifier,
            )
        }
    }
}

@Composable
private fun EmptyResults(
    canClearFilters: Boolean,
    onClearFilters: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // Between saving the first page and reading it back, paging reports a
    // finished search with no rows. Waiting a moment keeps "nothing found" from
    // flashing up just before the results appear.
    var isConfirmed by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(EMPTY_CONFIRMATION_MILLIS)
        isConfirmed = true
    }
    if (isConfirmed) {
        MessagePane(
            iconRes = R.drawable.ic_search_off,
            titleRes = R.string.search_empty_title,
            messageRes = R.string.search_empty_message,
            modifier = modifier,
            action =
            if (canClearFilters) {
                {
                    OutlinedButton(onClick = onClearFilters, shapes = ButtonDefaults.shapes()) {
                        Text(stringResource(R.string.search_clear_filters))
                    }
                }
            } else {
                null
            },
        )
    } else {
        ResultsPlaceholder(modifier = modifier)
    }
}

/** Stand-in rows shaped like results, so the layout does not jump when they arrive. */
@Composable
private fun ResultsPlaceholder(modifier: Modifier = Modifier) {
    val loadingDescription = stringResource(R.string.search_loading)
    PulsingBox(
        modifier =
        modifier.clearAndSetSemantics {
            contentDescription = loadingDescription
            liveRegion = LiveRegionMode.Polite
        },
    ) {
        RowGroup(
            modifier =
            Modifier
                // Not scrollable by touch: the scroll container only lets the last
                // row run past the bottom edge instead of being squeezed into it.
                .verticalScroll(rememberScrollState(), enabled = false)
                .padding(start = PAGE_PADDING, top = 8.dp, end = PAGE_PADDING),
        ) {
            repeat(PLACEHOLDER_ROW_COUNT) { row { shapes -> PlaceholderRow(shapes) } }
        }
    }
}

@Composable
private fun PlaceholderRow(shapes: ListItemShapes) {
    SegmentedListItem(
        shapes = shapes,
        leadingContent = { PlaceholderBlock(Modifier.size(ROW_COVER_SIZE)) },
        supportingContent = {
            Column(modifier = Modifier.padding(top = 10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                PlaceholderBlock(Modifier.fillMaxWidth(0.4f).height(14.dp))
                PlaceholderBlock(Modifier.fillMaxWidth(0.6f).height(14.dp))
            }
        },
        verticalAlignment = Alignment.CenterVertically,
        colors = raisedRowColors(),
    ) {
        PlaceholderBlock(Modifier.fillMaxWidth(0.8f).height(18.dp))
    }
}

@Composable
private fun SeriesResultList(
    results: LazyPagingItems<SeriesSummary>,
    isOffline: Boolean,
    selectedSeriesId: Long?,
    listState: LazyListState,
    onSeriesSelected: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val refreshError = (results.loadState.refresh as? LoadState.Error)?.error?.toUiError()
    val failedWhileOffline = isOffline && refreshError == UiError.OFFLINE
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        state = listState,
        contentPadding = PaddingValues(start = PAGE_PADDING, top = 8.dp, end = PAGE_PADDING, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
    ) {
        if (isOffline) {
            item(key = "offline") {
                OfflineBanner(
                    modifier = Modifier.padding(bottom = 8.dp),
                    onRetry = if (failedWhileOffline) results::retry else null,
                )
            }
        }
        if (refreshError != null && !failedWhileOffline) {
            item(key = "refresh-error") {
                InlineErrorBanner(
                    error = refreshError,
                    onAction = results::retry,
                    modifier = Modifier.padding(bottom = 8.dp),
                )
            }
        }
        items(
            count = results.itemCount,
            key = results.itemKey(SeriesSummary::id),
        ) { index ->
            val series = results[index] ?: return@items
            SeriesRow(
                title = series.title,
                coverUrl = series.cover?.smallUrl,
                shapes = ListItemDefaults.segmentedShapes(index, results.itemCount),
                onClick = { onSeriesSelected(series.id) },
                isSelected = selectedSeriesId?.let { it == series.id },
            ) {
                ResultDetails(series)
            }
        }
        nextPageState(results)
    }
}

@Composable
private fun ResultDetails(series: SeriesSummary) {
    Column(modifier = Modifier.padding(top = 2.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        val metadata = listOfNotNull(series.type, series.year)
        if (metadata.isNotEmpty()) SingleLine(metadata.joinToString(stringResource(R.string.metadata_separator)))
        if (series.genres.isNotEmpty()) {
            SingleLine(series.genres.take(SHOWN_GENRES).joinToString(stringResource(R.string.list_separator)))
        }
        // Zero means "none yet" for both values, not a real score or chapter.
        val rating = series.rating?.takeIf { it > 0.0 }
        val latestChapter = series.latestChapter?.takeIf { it > 0 }
        if (rating != null || latestChapter != null) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (rating != null) RatingLabel(rating)
                if (latestChapter != null) SingleLine(stringResource(R.string.latest_chapter_value, latestChapter))
            }
        }
    }
}

@Composable
private fun SingleLine(text: String) {
    Text(text = text, maxLines = 1, overflow = TextOverflow.Ellipsis)
}

@Composable
private fun RatingLabel(rating: Double) {
    // The star is decorative, so the pair is announced as one spoken phrase.
    val spokenRating = stringResource(R.string.rating_spoken, rating)
    Row(
        modifier = Modifier.clearAndSetSemantics { contentDescription = spokenRating },
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_star),
            contentDescription = null,
            modifier = Modifier.size(18.dp),
            tint = MaterialTheme.colorScheme.tertiary,
        )
        Text(
            text = stringResource(R.string.rating_value, rating),
            style = MaterialTheme.typography.labelLargeEmphasized,
        )
    }
}

private const val EMPTY_CONFIRMATION_MILLIS = 200L
private const val PLACEHOLDER_ROW_COUNT = 8
private const val SHOWN_GENRES = 3
