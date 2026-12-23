package com.kiroku.app.feature.search

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.automirrored.outlined.Sort
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.SearchOff
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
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
import com.kiroku.app.core.common.UiError
import com.kiroku.app.core.common.toUiError
import com.kiroku.app.core.designsystem.ErrorPane
import com.kiroku.app.core.designsystem.InlineErrorBanner
import com.kiroku.app.core.designsystem.MessagePane
import com.kiroku.app.core.designsystem.OfflineBanner
import com.kiroku.app.core.designsystem.ReconnectEffect
import com.kiroku.app.core.designsystem.SeriesCover
import com.kiroku.app.core.model.RecentSearch
import com.kiroku.app.core.model.SearchFilter
import com.kiroku.app.core.model.SearchSort
import com.kiroku.app.core.model.SeriesSummary
import com.kiroku.app.core.model.SeriesTypeFilter
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SearchScreen(
    state: SearchUiState,
    results: LazyPagingItems<SeriesSummary>,
    selectedSeriesId: Long?,
    onQueryChanged: (String) -> Unit,
    onSubmitQuery: () -> Unit,
    onRecentSearchSelected: (String) -> Unit,
    onRecentSearchRemoved: (String) -> Unit,
    onClearRecentSearches: () -> Unit,
    onTypeToggled: (SeriesTypeFilter) -> Unit,
    onFilterToggled: (SearchFilter) -> Unit,
    onSortSelected: (SearchSort) -> Unit,
    onClearFilters: () -> Unit,
    onSeriesSelected: (Long) -> Unit,
    onDismissError: () -> Unit,
    modifier: Modifier = Modifier,
    onOpenSettings: () -> Unit = {},
    listState: LazyListState = rememberLazyListState(),
) {
    val keyboardController = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    // Committing to a query or a result means typing is over, so the keyboard
    // should stop covering the results.
    val dismissKeyboard: () -> Unit = {
        keyboardController?.hide()
        focusManager.clearFocus()
    }
    // The title slides away while the list scrolls down. In landscape it would
    // otherwise leave room for barely one result.
    val scrollBehavior = TopAppBarDefaults.enterAlwaysScrollBehavior()
    val hasRows = state.canSearch && results.itemCount > 0

    ReconnectEffect(isOffline = state.isOffline, onReconnect = results::retry)
    LaunchedEffect(listState) {
        snapshotFlow { listState.isScrollInProgress }
            .collect { isScrolling -> if (isScrolling) dismissKeyboard() }
    }
    // Only scrolling brings the title back, so it returns by itself whenever
    // there are no rows to scroll.
    LaunchedEffect(hasRows) {
        if (!hasRows) scrollBehavior.state.heightOffset = 0f
    }

    Scaffold(
        modifier = modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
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
                    IconButton(onClick = onOpenSettings) {
                        Icon(
                            imageVector = Icons.Outlined.Settings,
                            contentDescription = stringResource(R.string.settings_title),
                        )
                    }
                },
                // The search field sits right below on the plain surface, so the
                // bar must not change colour on its own when the list scrolls.
                colors =
                TopAppBarDefaults.topAppBarColors(
                    scrolledContainerColor = MaterialTheme.colorScheme.surface,
                ),
                scrollBehavior = scrollBehavior,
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
                onTypeToggled = onTypeToggled,
                onFilterToggled = onFilterToggled,
                onSortSelected = onSortSelected,
            )
            if (state.error != null) {
                InlineErrorBanner(
                    error = state.error,
                    onAction = onDismissError,
                    actionLabelRes = R.string.action_close,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                )
            }
            SearchBody(
                state = state,
                results = results,
                selectedSeriesId = selectedSeriesId,
                listState = listState,
                onRecentSearchSelected = { query ->
                    dismissKeyboard()
                    onRecentSearchSelected(query)
                },
                onRecentSearchRemoved = onRecentSearchRemoved,
                onClearRecentSearches = onClearRecentSearches,
                onClearFilters = onClearFilters,
                onSeriesSelected = { seriesId ->
                    dismissKeyboard()
                    onSeriesSelected(seriesId)
                },
                modifier = Modifier.weight(1f).fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun SearchControls(
    state: SearchUiState,
    onQueryChanged: (String) -> Unit,
    onSubmitQuery: () -> Unit,
    onTypeToggled: (SeriesTypeFilter) -> Unit,
    onFilterToggled: (SearchFilter) -> Unit,
    onSortSelected: (SearchSort) -> Unit,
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

        // Horizontal padding lives inside the row so chips scroll edge to edge
        // instead of being clipped at an inset boundary.
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item(key = "sort") {
                SortChip(selectedSort = state.sort, onSortSelected = onSortSelected)
            }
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
        // Autocorrect rewrites romanised titles into unrelated words.
        keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, imeAction = ImeAction.Search),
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
private fun SortChip(
    selectedSort: SearchSort,
    onSortSelected: (SearchSort) -> Unit,
) {
    var isMenuOpen by remember { mutableStateOf(false) }
    val isSorted = selectedSort != SearchSort.DEFAULT
    // The box anchors the menu to the chip.
    Box {
        FilterChip(
            selected = isSorted,
            onClick = { isMenuOpen = true },
            label = {
                Text(
                    if (isSorted) {
                        stringResource(R.string.search_sort_selected, stringResource(selectedSort.labelRes))
                    } else {
                        stringResource(R.string.search_sort)
                    },
                )
            },
            leadingIcon = {
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.Sort,
                    contentDescription = null,
                    modifier = Modifier.size(FilterChipDefaults.IconSize),
                )
            },
        )
        DropdownMenu(
            expanded = isMenuOpen,
            onDismissRequest = { isMenuOpen = false },
        ) {
            SearchSort.entries.forEach { sort ->
                val isSelected = sort == selectedSort
                DropdownMenuItem(
                    text = { Text(stringResource(sort.labelRes)) },
                    onClick = {
                        isMenuOpen = false
                        onSortSelected(sort)
                    },
                    modifier = Modifier.semantics { selected = isSelected },
                    trailingIcon = {
                        if (isSelected) {
                            Icon(imageVector = Icons.Outlined.Check, contentDescription = null)
                        }
                    },
                )
            }
        }
    }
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
private fun SearchBody(
    state: SearchUiState,
    results: LazyPagingItems<SeriesSummary>,
    selectedSeriesId: Long?,
    listState: LazyListState,
    onRecentSearchSelected: (String) -> Unit,
    onRecentSearchRemoved: (String) -> Unit,
    onClearRecentSearches: () -> Unit,
    onClearFilters: () -> Unit,
    onSeriesSelected: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val refreshState = results.loadState.refresh
    when {
        state.query.isBlank() && state.recentSearches.isNotEmpty() -> {
            RecentSearchList(
                recentSearches = state.recentSearches,
                onRecentSearchSelected = onRecentSearchSelected,
                onRecentSearchRemoved = onRecentSearchRemoved,
                onClearRecentSearches = onClearRecentSearches,
                modifier = modifier,
            )
        }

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
                modifier = modifier,
            )
        }

        // Rows stay readable until the next search really starts. Swapping them
        // for a spinner on every key press made the screen flicker.
        results.itemCount > 0 -> {
            SearchResultList(
                state = state,
                results = results,
                selectedSeriesId = selectedSeriesId,
                listState = listState,
                onSeriesSelected = onSeriesSelected,
                modifier = modifier,
            )
        }

        state.isAwaitingResults || refreshState is LoadState.Loading -> {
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
                canClearFilters = state.hasActiveFilters,
                onClearFilters = onClearFilters,
                modifier = modifier,
            )
        }
    }
}

@Composable
private fun RecentSearchList(
    recentSearches: List<RecentSearch>,
    onRecentSearchSelected: (String) -> Unit,
    onRecentSearchRemoved: (String) -> Unit,
    onClearRecentSearches: () -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(bottom = 16.dp),
    ) {
        item(key = "recent-header") {
            Row(
                modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.search_recent),
                    modifier = Modifier.weight(1f).semantics { heading() },
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                TextButton(onClick = onClearRecentSearches) {
                    Text(stringResource(R.string.search_clear_recent))
                }
            }
        }
        items(
            items = recentSearches,
            key = { it.query.lowercase() },
        ) { recent ->
            RecentSearchRow(
                query = recent.query,
                onClick = { onRecentSearchSelected(recent.query) },
                onRemove = { onRecentSearchRemoved(recent.query) },
            )
        }
    }
}

@Composable
private fun RecentSearchRow(
    query: String,
    onClick: () -> Unit,
    onRemove: () -> Unit,
) {
    Row(
        modifier =
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(start = 16.dp, end = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = Icons.Outlined.History,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = query,
            modifier = Modifier.weight(1f).padding(vertical = 12.dp),
            style = MaterialTheme.typography.bodyLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        IconButton(onClick = onRemove) {
            Icon(
                imageVector = Icons.Outlined.Close,
                contentDescription = stringResource(R.string.search_remove_recent, query),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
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
private fun SearchPlaceholder(modifier: Modifier = Modifier) {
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
private fun SearchResultList(
    state: SearchUiState,
    results: LazyPagingItems<SeriesSummary>,
    selectedSeriesId: Long?,
    listState: LazyListState,
    onSeriesSelected: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val refreshState = results.loadState.refresh
    val refreshError = (refreshState as? LoadState.Error)?.error?.toUiError()
    val failedWhileOffline = state.isOffline && refreshError == UiError.OFFLINE
    Box(modifier = modifier) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            state = listState,
            contentPadding = PaddingValues(start = 16.dp, top = 8.dp, end = 16.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (state.isOffline) {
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
        if (state.isAwaitingResults || refreshState is LoadState.Loading) {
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
private fun AppendProgress() {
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
private fun RatingLabel(rating: Double) {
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
            SearchFilter.SCANLATED -> R.string.filter_scanlated
        }

private val SearchSort.labelRes: Int
    get() =
        when (this) {
            SearchSort.DEFAULT -> R.string.search_sort_default
            SearchSort.RATING -> R.string.search_sort_rating
            SearchSort.TITLE -> R.string.search_sort_title
            SearchSort.YEAR -> R.string.search_sort_year
            SearchSort.DATE_ADDED -> R.string.search_sort_date_added
        }
