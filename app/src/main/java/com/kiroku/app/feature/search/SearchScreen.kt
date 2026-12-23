package com.kiroku.app.feature.search

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.paging.LoadState
import androidx.paging.compose.LazyPagingItems
import com.kiroku.app.R
import com.kiroku.app.core.designsystem.InlineErrorBanner
import com.kiroku.app.core.designsystem.MessagePane
import com.kiroku.app.core.designsystem.ReconnectEffect
import com.kiroku.app.core.model.RecentSearch
import com.kiroku.app.core.model.SearchFilter
import com.kiroku.app.core.model.SearchSort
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
    onRecentSearchRemoved: (String) -> Unit,
    onClearRecentSearches: () -> Unit,
    onTypeToggled: (SeriesTypeFilter) -> Unit,
    onFilterToggled: (SearchFilter) -> Unit,
    onSortSelected: (SearchSort) -> Unit,
    onClearFilters: () -> Unit,
    onSeriesSelected: (Long) -> Unit,
    onDismissError: () -> Unit,
    modifier: Modifier = Modifier,
    onGenreToggled: (String) -> Unit = {},
    onYearSelected: (Int?) -> Unit = {},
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
                filterActions =
                SeriesFilterActions(
                    onTypeToggled = onTypeToggled,
                    onFilterToggled = onFilterToggled,
                    onSortSelected = onSortSelected,
                    onGenreToggled = onGenreToggled,
                    onYearSelected = onYearSelected,
                ),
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
    filterActions: SeriesFilterActions,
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

        SeriesFilterRow(filters = state.filters, actions = filterActions)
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
    when {
        !state.canSearch && state.query.isBlank() && state.recentSearches.isNotEmpty() -> {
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

        else -> {
            SeriesResults(
                results = results,
                isOffline = state.isOffline,
                isAwaitingResults = state.isAwaitingResults,
                canClearFilters = state.hasActiveFilters,
                onClearFilters = onClearFilters,
                onSeriesSelected = onSeriesSelected,
                modifier = modifier,
                selectedSeriesId = selectedSeriesId,
                listState = listState,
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
