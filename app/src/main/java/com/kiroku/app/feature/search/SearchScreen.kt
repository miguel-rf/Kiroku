package com.kiroku.app.feature.search

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.SearchOff
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.paging.LoadState
import androidx.paging.compose.LazyPagingItems
import androidx.paging.compose.itemKey
import com.kiroku.app.R
import com.kiroku.app.core.common.toUiError
import com.kiroku.app.core.designsystem.ErrorPane
import com.kiroku.app.core.designsystem.InlineErrorBanner
import com.kiroku.app.core.designsystem.LoadingPane
import com.kiroku.app.core.designsystem.MessagePane
import com.kiroku.app.core.designsystem.OfflineBanner
import com.kiroku.app.core.designsystem.SeriesCover
import com.kiroku.app.core.model.SearchFilter
import com.kiroku.app.core.model.SeriesSummary
import com.kiroku.app.core.model.SeriesTypeFilter

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SearchScreen(
    state: SearchUiState,
    results: LazyPagingItems<SeriesSummary>,
    selectedSeriesId: Long?,
    onQueryChanged: (String) -> Unit,
    onSubmitQuery: () -> Unit,
    onRecentSearchSelected: (String) -> Unit,
    onClearRecentSearches: () -> Unit,
    onTypeToggled: (SeriesTypeFilter) -> Unit,
    onFilterToggled: (SearchFilter) -> Unit,
    onSeriesSelected: (Long) -> Unit,
    onDismissError: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val keyboardController = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    // Committing to a query or a result means typing is over, so the keyboard
    // should stop covering the results.
    val dismissKeyboard: () -> Unit = {
        keyboardController?.hide()
        focusManager.clearFocus()
    }

    Scaffold(
        modifier = modifier,
        topBar = {
            CenterAlignedTopAppBar(
                title = {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(stringResource(R.string.search_title))
                        Text(
                            text = stringResource(R.string.unofficial_attribution),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = results::refresh,
                        enabled =
                        state.canSearch &&
                            !state.isAwaitingResults &&
                            results.loadState.refresh !is LoadState.Loading,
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
        Column(
            modifier =
            Modifier
                .fillMaxSize()
                .padding(contentPadding)
                .consumeWindowInsets(contentPadding)
                .imePadding(),
        ) {
            SearchControls(
                state = state,
                onQueryChanged = onQueryChanged,
                onSubmitQuery = {
                    dismissKeyboard()
                    onSubmitQuery()
                },
                onRecentSearchSelected = { query ->
                    dismissKeyboard()
                    onRecentSearchSelected(query)
                },
                onClearRecentSearches = onClearRecentSearches,
                onTypeToggled = onTypeToggled,
                onFilterToggled = onFilterToggled,
            )
            if (state.error != null) {
                InlineErrorBanner(
                    error = state.error,
                    onAction = onDismissError,
                    actionLabelRes = R.string.action_close,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                )
            }
            SearchResults(
                state = state,
                results = results,
                selectedSeriesId = selectedSeriesId,
                onSeriesSelected = { seriesId ->
                    dismissKeyboard()
                    onSeriesSelected(seriesId)
                },
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun SearchControls(
    state: SearchUiState,
    onQueryChanged: (String) -> Unit,
    onSubmitQuery: () -> Unit,
    onRecentSearchSelected: (String) -> Unit,
    onClearRecentSearches: () -> Unit,
    onTypeToggled: (SeriesTypeFilter) -> Unit,
    onFilterToggled: (SearchFilter) -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        SearchField(
            query = state.query,
            onQueryChanged = onQueryChanged,
            onSubmitQuery = onSubmitQuery,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        )

        // Horizontal padding lives inside the rows so chips scroll edge to edge
        // instead of being clipped at an inset boundary.
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(SeriesTypeFilter.entries, key = SeriesTypeFilter::name) { type ->
                SearchFilterChip(
                    label = stringResource(type.labelRes),
                    selected = type in state.selectedTypes,
                    onClick = { onTypeToggled(type) },
                )
            }
            items(SearchFilter.entries, key = SearchFilter::name) { filter ->
                SearchFilterChip(
                    label = stringResource(filter.labelRes),
                    selected = filter in state.selectedFilters,
                    onClick = { onFilterToggled(filter) },
                )
            }
        }

        if (state.query.isBlank() && state.recentSearches.isNotEmpty()) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    modifier = Modifier.semantics { heading() },
                    text = stringResource(R.string.search_recent),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                IconButton(onClick = onClearRecentSearches) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = stringResource(R.string.search_clear_recent),
                    )
                }
            }
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(
                    items = state.recentSearches,
                    key = { it.query.lowercase() },
                ) { recent ->
                    AssistChip(
                        onClick = { onRecentSearchSelected(recent.query) },
                        label = {
                            Text(
                                text = recent.query,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Outlined.History,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun SearchField(
    query: String,
    onQueryChanged: (String) -> Unit,
    onSubmitQuery: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val fieldDescription = stringResource(R.string.search_hint)
    TextField(
        value = query,
        onValueChange = onQueryChanged,
        // The placeholder disappears once text is entered, so the field keeps
        // an explicit accessibility label.
        modifier = modifier.semantics { contentDescription = fieldDescription },
        singleLine = true,
        shape = CircleShape,
        placeholder = { Text(stringResource(R.string.search_hint)) },
        leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
        trailingIcon = {
            if (query.isNotEmpty()) {
                IconButton(onClick = { onQueryChanged("") }) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = stringResource(R.string.search_clear_query),
                    )
                }
            }
        },
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { onSubmitQuery() }),
        colors =
        TextFieldDefaults.colors(
            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            focusedIndicatorColor = Color.Transparent,
            unfocusedIndicatorColor = Color.Transparent,
        ),
    )
}

@Composable
private fun SearchFilterChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label) },
        leadingIcon =
        if (selected) {
            {
                Icon(
                    imageVector = Icons.Outlined.Check,
                    contentDescription = null,
                    modifier = Modifier.size(FilterChipDefaults.IconSize),
                )
            }
        } else {
            null
        },
    )
}

@Composable
private fun SearchResults(
    state: SearchUiState,
    results: LazyPagingItems<SeriesSummary>,
    selectedSeriesId: Long?,
    onSeriesSelected: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val refreshState = results.loadState.refresh
    when {
        !state.canSearch -> {
            MessagePane(
                icon = Icons.AutoMirrored.Outlined.MenuBook,
                titleRes = R.string.search_prompt_title,
                messageRes =
                if (state.query.isNotBlank()) {
                    R.string.search_minimum
                } else {
                    R.string.search_prompt_message
                },
                modifier = modifier.fillMaxSize(),
            )
        }

        state.isAwaitingResults -> {
            LoadingPane(
                messageRes = R.string.search_loading,
                modifier = modifier.fillMaxSize(),
            )
        }

        refreshState is LoadState.Loading && results.itemCount == 0 -> {
            LoadingPane(
                messageRes = R.string.search_loading,
                modifier = modifier.fillMaxSize(),
            )
        }

        refreshState is LoadState.Error && results.itemCount == 0 -> {
            ErrorPane(
                error = refreshState.error.toUiError(),
                onRetry = results::retry,
                modifier = modifier.fillMaxSize(),
            )
        }

        refreshState is LoadState.NotLoading && results.itemCount == 0 -> {
            MessagePane(
                icon = Icons.Outlined.SearchOff,
                titleRes = R.string.search_empty_title,
                messageRes = R.string.search_empty_message,
                modifier = modifier.fillMaxSize(),
            )
        }

        else -> {
            Box(modifier = modifier.fillMaxSize()) {
                SearchResultList(
                    state = state,
                    results = results,
                    selectedSeriesId = selectedSeriesId,
                    onSeriesSelected = onSeriesSelected,
                )
                // Pinned above the list so a background refresh never shifts
                // the rows the user is reading.
                if (refreshState is LoadState.Loading) {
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
    }
}

@Composable
private fun SearchResultList(
    state: SearchUiState,
    results: LazyPagingItems<SeriesSummary>,
    selectedSeriesId: Long?,
    onSeriesSelected: (Long) -> Unit,
) {
    val refreshState = results.loadState.refresh
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, top = 8.dp, end = 16.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (state.isOffline) {
            item(key = "offline") { OfflineBanner() }
        }
        if (refreshState is LoadState.Error) {
            item(key = "refresh-error") {
                InlineErrorBanner(
                    error = refreshState.error.toUiError(),
                    onAction = results::retry,
                )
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
                item(key = "append-loading") {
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
            SeriesCover(
                url = series.cover?.thumbnailUrl ?: series.cover?.originalUrl,
                contentDescription = stringResource(R.string.search_result_cover, series.title),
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
                if (series.rating != null || series.latestChapter != null) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        series.rating?.let { rating -> RatingLabel(rating) }
                        series.latestChapter?.let { chapter ->
                            Text(
                                text = stringResource(R.string.search_result_latest_chapter, chapter),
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
private fun RatingLabel(rating: Double) {
    // The star is decorative, so the pair is announced as one spoken phrase.
    val spokenRating = stringResource(R.string.search_result_rating, rating)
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
            text = stringResource(R.string.search_result_rating_value, rating),
            style = MaterialTheme.typography.labelLarge,
        )
    }
}

private val SeriesTypeFilter.labelRes: Int
    get() =
        when (this) {
            SeriesTypeFilter.MANGA -> R.string.series_type_manga
            SeriesTypeFilter.MANHWA -> R.string.series_type_manhwa
            SeriesTypeFilter.MANHUA -> R.string.series_type_manhua
            SeriesTypeFilter.NOVEL -> R.string.series_type_novel
        }

private val SearchFilter.labelRes: Int
    get() =
        when (this) {
            SearchFilter.COMPLETED -> R.string.filter_completed
            SearchFilter.SOME_RELEASES -> R.string.filter_some_releases
        }
