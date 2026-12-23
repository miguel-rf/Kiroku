package com.kiroku.app.feature.search

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.SearchOff
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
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
import com.kiroku.app.core.designsystem.SeriesCover
import com.kiroku.app.core.model.SeriesSummary
import kotlinx.coroutines.delay

/** The results of a search or of browsing, including their loading, empty, and error states. */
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
    listState: LazyListState = rememberLazyListState(),
) {
    val refreshState = results.loadState.refresh
    when {
        // Rows stay readable until the next search really starts. Swapping them
        // for a spinner on every key press made the screen flicker.
        results.itemCount > 0 -> {
            SeriesResultList(
                results = results,
                isOffline = isOffline,
                isAwaitingResults = isAwaitingResults,
                selectedSeriesId = selectedSeriesId,
                listState = listState,
                onSeriesSelected = onSeriesSelected,
                modifier = modifier,
            )
        }

        isAwaitingResults || refreshState is LoadState.Loading -> {
            SearchPlaceholder(modifier = modifier)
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
            icon = Icons.Outlined.SearchOff,
            titleRes = R.string.search_empty_title,
            messageRes = R.string.search_empty_message,
            modifier = modifier,
            action =
            if (canClearFilters) {
                {
                    OutlinedButton(onClick = onClearFilters) {
                        Text(stringResource(R.string.search_clear_filters))
                    }
                }
            } else {
                null
            },
        )
    } else {
        SearchPlaceholder(modifier = modifier)
    }
}

/** Stand-in cards shaped like results, so the layout does not jump when they arrive. */
@Composable
internal fun SearchPlaceholder(modifier: Modifier = Modifier) {
    val loadingDescription = stringResource(R.string.search_loading)
    Box(
        modifier =
        modifier.clearAndSetSemantics {
            contentDescription = loadingDescription
            liveRegion = LiveRegionMode.Polite
        },
    ) {
        // Not scrollable by touch: the scroll container only lets the last
        // card run past the bottom edge instead of being squeezed into it.
        Column(
            modifier =
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState(), enabled = false)
                .padding(start = 16.dp, top = 8.dp, end = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            repeat(PLACEHOLDER_CARD_COUNT) { PlaceholderCard() }
        }
        LinearProgressIndicator(modifier = Modifier.fillMaxWidth().align(Alignment.TopCenter))
    }
}

@Composable
private fun PlaceholderCard() {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors =
        CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PlaceholderBlock(Modifier.size(width = 72.dp, height = 104.dp))
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                PlaceholderBlock(Modifier.fillMaxWidth(0.8f).height(18.dp))
                PlaceholderBlock(Modifier.fillMaxWidth(0.4f).height(14.dp))
                PlaceholderBlock(Modifier.fillMaxWidth(0.6f).height(14.dp))
            }
        }
    }
}

@Composable
private fun PlaceholderBlock(modifier: Modifier) {
    Box(
        modifier =
        modifier
            .clip(MaterialTheme.shapes.small)
            .background(MaterialTheme.colorScheme.surfaceContainerHighest),
    )
}

@Composable
private fun SeriesResultList(
    results: LazyPagingItems<SeriesSummary>,
    isOffline: Boolean,
    isAwaitingResults: Boolean,
    selectedSeriesId: Long?,
    listState: LazyListState,
    onSeriesSelected: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val refreshState = results.loadState.refresh
    val refreshError = (refreshState as? LoadState.Error)?.error?.toUiError()
    val failedWhileOffline = isOffline && refreshError == UiError.OFFLINE
    Box(modifier = modifier) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            state = listState,
            contentPadding = PaddingValues(start = 16.dp, top = 8.dp, end = 16.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (isOffline) {
                item(key = "offline") {
                    OfflineBanner(onRetry = if (failedWhileOffline) results::retry else null)
                }
            }
            if (refreshError != null && !failedWhileOffline) {
                item(key = "refresh-error") {
                    InlineErrorBanner(error = refreshError, onAction = results::retry)
                }
            }
            items(
                count = results.itemCount,
                key = results.itemKey(SeriesSummary::id),
            ) { index ->
                val series = results[index] ?: return@items
                SeriesSearchCard(
                    series = series,
                    selected = series.id == selectedSeriesId,
                    onClick = { onSeriesSelected(series.id) },
                )
            }
            when (val appendState = results.loadState.append) {
                is LoadState.Loading -> {
                    item(key = "append-loading") { AppendProgress() }
                }

                is LoadState.Error -> {
                    item(key = "append-error") {
                        InlineErrorBanner(
                            error = appendState.error.toUiError(),
                            onAction = results::retry,
                        )
                    }
                }

                is LoadState.NotLoading -> Unit
            }
        }
        // Pinned above the list so a background refresh never shifts the rows
        // the user is reading.
        if (isAwaitingResults || refreshState is LoadState.Loading) {
            LinearProgressIndicator(
                modifier =
                Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
    }
}

@Composable
internal fun AppendProgress() {
    Row(
        modifier = Modifier.fillMaxWidth().padding(12.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CircularProgressIndicator(modifier = Modifier.size(24.dp))
        Spacer(Modifier.width(12.dp))
        Text(
            text = stringResource(R.string.search_append_loading),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun SeriesSearchCard(
    series: SeriesSummary,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Card(
        onClick = onClick,
        modifier =
        Modifier
            .fillMaxWidth()
            .semantics { this.selected = selected },
        colors =
        CardDefaults.cardColors(
            containerColor =
            if (selected) {
                MaterialTheme.colorScheme.secondaryContainer
            } else {
                MaterialTheme.colorScheme.surfaceContainerLow
            },
        ),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Decorative here: the title next to it already names the series,
            // and a screen reader would otherwise say it twice for every row.
            SeriesCover(
                url = series.cover?.thumbnailUrl ?: series.cover?.originalUrl,
                contentDescription = null,
                modifier = Modifier.size(width = 72.dp, height = 104.dp),
            )
            Spacer(Modifier.width(16.dp))
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = series.title,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                val metadata = listOfNotNull(series.type, series.year)
                if (metadata.isNotEmpty()) {
                    Text(
                        text = metadata.joinToString(stringResource(R.string.metadata_separator)),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (series.genres.isNotEmpty()) {
                    Text(
                        text =
                        series.genres
                            .take(3)
                            .joinToString(stringResource(R.string.list_separator)),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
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
                        if (latestChapter != null) {
                            Text(
                                text = stringResource(R.string.latest_chapter_value, latestChapter),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
            if (selected) {
                Spacer(Modifier.width(8.dp))
                Icon(
                    imageVector = Icons.Outlined.CheckCircle,
                    contentDescription = stringResource(R.string.search_selected),
                    tint = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}

@Composable
internal fun RatingLabel(rating: Double) {
    // The star is decorative, so the pair is announced as one spoken phrase.
    val spokenRating = stringResource(R.string.rating_spoken, rating)
    Row(
        modifier = Modifier.clearAndSetSemantics { contentDescription = spokenRating },
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = Icons.Filled.Star,
            contentDescription = null,
            modifier = Modifier.size(16.dp),
            tint = MaterialTheme.colorScheme.tertiary,
        )
        Text(
            text = stringResource(R.string.rating_value, rating),
            style = MaterialTheme.typography.labelLarge,
        )
    }
}

private const val EMPTY_CONFIRMATION_MILLIS = 200L
private const val PLACEHOLDER_CARD_COUNT = 8
