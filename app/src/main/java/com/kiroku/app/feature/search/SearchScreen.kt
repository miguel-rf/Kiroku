package com.kiroku.app.feature.search

import android.os.Build
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.ListItemShapes
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusManager
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.paging.compose.LazyPagingItems
import com.kiroku.app.R
import com.kiroku.app.core.designsystem.BarButton
import com.kiroku.app.core.designsystem.InlineErrorBanner
import com.kiroku.app.core.designsystem.MessagePane
import com.kiroku.app.core.designsystem.PAGE_PADDING
import com.kiroku.app.core.designsystem.PageScaffold
import com.kiroku.app.core.designsystem.ReconnectEffect
import com.kiroku.app.core.designsystem.SectionHeading
import com.kiroku.app.core.designsystem.SettingsButton
import com.kiroku.app.core.designsystem.pagePadding
import com.kiroku.app.core.designsystem.raisedFieldColors
import com.kiroku.app.core.designsystem.raisedRowColors
import com.kiroku.app.core.model.ListMark
import com.kiroku.app.core.model.RecentSearch
import com.kiroku.app.core.model.SearchFilter
import com.kiroku.app.core.model.SearchSort
import com.kiroku.app.core.model.SeriesSummary
import com.kiroku.app.core.model.SeriesTypeFilter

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
    marks: Map<Long, ListMark> = emptyMap(),
    onGenreToggled: (String) -> Unit = {},
    onYearSelected: (Int?) -> Unit = {},
    onOpenSettings: () -> Unit = {},
    listState: LazyListState = rememberLazyListState(),
) {
    val keyboardController = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    val fieldFocus = remember { FieldFocus() }
    // Committing to a query or a result means typing is over, so the keyboard
    // should stop covering the results.
    val dismissKeyboard: () -> Unit = {
        keyboardController?.hide()
        fieldFocus.clear(focusManager)
    }

    ReconnectEffect(isOffline = state.isOffline, onReconnect = results::retry)
    LaunchedEffect(listState) {
        snapshotFlow { listState.isScrollInProgress }
            .collect { isScrolling -> if (isScrolling) dismissKeyboard() }
    }

    PageScaffold(
        modifier = modifier,
        topBar = {
            SearchBar(
                query = state.query,
                isSearching = state.canSearch && state.isAwaitingResults,
                onQueryChanged = onQueryChanged,
                onSubmitQuery = {
                    dismissKeyboard()
                    onSubmitQuery()
                },
                onOpenSettings = onOpenSettings,
                fieldFocus = fieldFocus,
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
            SeriesFilterRow(
                filters = state.filters,
                actions =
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
                    modifier = Modifier.padding(horizontal = PAGE_PADDING, vertical = 8.dp),
                )
            }
            SearchBody(
                state = state,
                results = results,
                marks = marks,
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

/**
 * Takes the focus from the search field, and from nothing else: a result can have it
 * too, while somebody moves through the list with a keyboard.
 *
 * Before Android 9, the system passes a cleared focus on to the first field it finds.
 * That would be the same one again, and its keyboard would open once more. So the field
 * must not take the focus while it is being cleared.
 */
private class FieldFocus {
    var isFocused = false
    var isAllowed = true
        private set

    fun clear(focusManager: FocusManager) {
        if (!isFocused) return
        isAllowed = Build.VERSION.SDK_INT >= Build.VERSION_CODES.P
        focusManager.clearFocus()
        isAllowed = true
    }
}

/** The bar of this screen is the search field itself. A title would only say the same once more. */
@Composable
private fun SearchBar(
    query: String,
    isSearching: Boolean,
    onQueryChanged: (String) -> Unit,
    onSubmitQuery: () -> Unit,
    onOpenSettings: () -> Unit,
    fieldFocus: FieldFocus,
) {
    Row(
        modifier =
        Modifier
            .fillMaxWidth()
            .windowInsetsPadding(TopAppBarDefaults.windowInsets)
            .padding(start = PAGE_PADDING, top = 8.dp, end = 4.dp, bottom = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SearchField(
            query = query,
            isSearching = isSearching,
            onQueryChanged = onQueryChanged,
            onSubmitQuery = onSubmitQuery,
            modifier =
            Modifier
                .weight(1f)
                .onFocusChanged { fieldFocus.isFocused = it.isFocused }
                .focusProperties { canFocus = fieldFocus.isAllowed },
        )
        SettingsButton(onClick = onOpenSettings)
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun SearchField(
    query: String,
    isSearching: Boolean,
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
        placeholder = { Text(text = stringResource(R.string.search_hint), maxLines = 1, overflow = TextOverflow.Ellipsis) },
        leadingIcon = {
            if (isSearching) {
                LoadingIndicator(modifier = Modifier.size(24.dp))
            } else {
                Icon(painter = painterResource(R.drawable.ic_search), contentDescription = null)
            }
        },
        trailingIcon = {
            if (query.isNotEmpty()) {
                BarButton(
                    iconRes = R.drawable.ic_close,
                    label = stringResource(R.string.search_clear_query),
                    onClick = { onQueryChanged("") },
                )
            }
        },
        // Autocorrect rewrites romanised titles into unrelated words.
        keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { onSubmitQuery() }),
        colors = raisedFieldColors(),
    )
}

@Composable
private fun SearchBody(
    state: SearchUiState,
    results: LazyPagingItems<SeriesSummary>,
    marks: Map<Long, ListMark>,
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
                iconRes = R.drawable.ic_book,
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
                marks = marks,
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
    val motion = MaterialTheme.motionScheme
    LazyColumn(
        modifier = modifier,
        contentPadding = pagePadding(),
        verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
    ) {
        item(key = "recent-header") {
            SectionHeading(
                text = stringResource(R.string.search_recent),
                action = {
                    TextButton(onClick = onClearRecentSearches, shapes = ButtonDefaults.shapes()) {
                        Text(stringResource(R.string.search_clear_recent))
                    }
                },
            )
        }
        itemsIndexed(
            items = recentSearches,
            key = { _, recent -> recent.query.lowercase() },
        ) { index, recent ->
            RecentSearchRow(
                query = recent.query,
                shapes = ListItemDefaults.segmentedShapes(index, recentSearches.size),
                onClick = { onRecentSearchSelected(recent.query) },
                onRemove = { onRecentSearchRemoved(recent.query) },
                modifier =
                Modifier.animateItem(
                    fadeInSpec = motion.defaultEffectsSpec(),
                    placementSpec = motion.defaultSpatialSpec(),
                    fadeOutSpec = motion.fastEffectsSpec(),
                ),
            )
        }
    }
}

@Composable
private fun RecentSearchRow(
    query: String,
    shapes: ListItemShapes,
    onClick: () -> Unit,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier,
) {
    SegmentedListItem(
        onClick = onClick,
        shapes = shapes,
        modifier = modifier,
        leadingContent = { Icon(painter = painterResource(R.drawable.ic_history), contentDescription = null) },
        trailingContent = {
            BarButton(
                iconRes = R.drawable.ic_close,
                label = stringResource(R.string.search_remove_recent, query),
                onClick = onRemove,
            )
        },
        colors = raisedRowColors(),
    ) {
        Text(text = query, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}
