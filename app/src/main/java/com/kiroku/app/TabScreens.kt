package com.kiroku.app

import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation3.runtime.NavKey
import androidx.paging.compose.collectAsLazyPagingItems
import com.kiroku.app.alerts.openNotificationSettings
import com.kiroku.app.alerts.rememberAreNotificationsAllowed
import com.kiroku.app.feature.discover.DiscoverActions
import com.kiroku.app.feature.discover.DiscoverScreen
import com.kiroku.app.feature.discover.DiscoverViewModel
import com.kiroku.app.feature.following.FollowingActions
import com.kiroku.app.feature.following.FollowingScreen
import com.kiroku.app.feature.following.FollowingViewModel
import com.kiroku.app.feature.lists.ListsActions
import com.kiroku.app.feature.lists.ListsScreen
import com.kiroku.app.feature.lists.ListsViewModel
import com.kiroku.app.feature.search.SearchScreen
import com.kiroku.app.feature.search.SearchViewModel

/**
 * The main screens. Each one is either the list pane or a navigation
 * destination, so they are declared once and placed where the layout needs them.
 * Their state is held here, above that choice, so rotating keeps the position.
 */
@Composable
internal fun rememberTabScreen(
    container: AppContainer,
    followingViewModel: FollowingViewModel,
    selectedSeriesId: Long?,
    onOpen: (NavKey) -> Unit,
): @Composable (TopLevelRoute) -> Unit {
    val discover = rememberDiscoverTab(container, onOpen)
    val search = rememberSearchTab(container, selectedSeriesId, onOpen)
    val following = rememberFollowingTab(container, followingViewModel, selectedSeriesId, onOpen)
    val lists = rememberListsTab(container, selectedSeriesId, onOpen)
    return { tab ->
        when (tab) {
            DiscoverRoute -> discover()
            SearchRoute -> search()
            FollowingRoute -> following()
            ListsRoute -> lists()
        }
    }
}

@Composable
private fun rememberDiscoverTab(
    container: AppContainer,
    onOpen: (NavKey) -> Unit,
): @Composable () -> Unit {
    val discoverViewModel: DiscoverViewModel = viewModel(factory = remember(container) { discoverFactory(container) })
    val listState = rememberLazyListState()
    val actions =
        DiscoverActions(
            onChartVisible = discoverViewModel::onChartVisible,
            onChartOpened = { chart -> onOpen(BrowseRoute(chart = chart)) },
            onSeriesSelected = { seriesId -> onOpen(SeriesRoute(seriesId)) },
            onGenreSelected = { genre -> onOpen(BrowseRoute(genre = genre)) },
            onYearSelected = { year -> onOpen(BrowseRoute(year = year)) },
            onTagTextChanged = discoverViewModel::updateTagText,
            onTagRetry = discoverViewModel::retryTags,
            onTagSelected = { tag -> onOpen(BrowseRoute(tag = tag)) },
            onRefresh = discoverViewModel::refresh,
            onReconnected = discoverViewModel::retryFailed,
            onOpenSettings = { onOpen(SettingsRoute) },
        )
    return {
        val state by discoverViewModel.uiState.collectAsStateWithLifecycle()
        val tagSuggestions by discoverViewModel.tagSuggestions.collectAsStateWithLifecycle()
        DiscoverScreen(
            state = state,
            tagText = discoverViewModel.tagText,
            tagSuggestions = tagSuggestions,
            actions = actions,
            listState = listState,
        )
    }
}

@Composable
private fun rememberSearchTab(
    container: AppContainer,
    selectedSeriesId: Long?,
    onOpen: (NavKey) -> Unit,
): @Composable () -> Unit {
    val factory =
        remember(container) {
            SearchViewModel.Factory(
                repository = container.catalogueRepository,
                networkMonitor = container.networkMonitor,
                settings = container.settings,
            )
        }
    val searchViewModel: SearchViewModel = viewModel(factory = factory)
    val state by searchViewModel.uiState.collectAsStateWithLifecycle()
    val resultStream by searchViewModel.searchResults.collectAsStateWithLifecycle()
    val results = resultStream.pages.collectAsLazyPagingItems()
    // Keyed by the search, so a new one starts at the top.
    val listState = key(resultStream.spec.cacheKey) { rememberLazyListState() }
    return {
        SearchScreen(
            state = state.copy(query = searchViewModel.queryText),
            results = results,
            selectedSeriesId = selectedSeriesId,
            onQueryChanged = searchViewModel::updateQuery,
            onSubmitQuery = searchViewModel::submitQuery,
            onRecentSearchSelected = searchViewModel::selectRecentSearch,
            onRecentSearchRemoved = searchViewModel::removeRecentSearch,
            onClearRecentSearches = searchViewModel::clearRecentSearches,
            onTypeToggled = searchViewModel::toggleType,
            onFilterToggled = searchViewModel::toggleFilter,
            onSortSelected = searchViewModel::selectSort,
            onClearFilters = searchViewModel::clearFilters,
            onSeriesSelected = { seriesId ->
                searchViewModel.onResultOpened()
                onOpen(SeriesRoute(seriesId))
            },
            onDismissError = searchViewModel::dismissError,
            onGenreToggled = searchViewModel::toggleGenre,
            onYearSelected = searchViewModel::selectYear,
            onOpenSettings = { onOpen(SettingsRoute) },
            listState = listState,
        )
    }
}

@Composable
private fun rememberFollowingTab(
    container: AppContainer,
    followingViewModel: FollowingViewModel,
    selectedSeriesId: Long?,
    onOpen: (NavKey) -> Unit,
): @Composable () -> Unit {
    val listState = rememberLazyListState()
    return {
        val context = LocalContext.current
        val state by followingViewModel.uiState.collectAsStateWithLifecycle()
        val settings by container.settings.current.collectAsStateWithLifecycle()
        val areNotificationsAllowed = rememberAreNotificationsAllowed()
        FollowingScreen(
            state = state,
            areAlertsBlocked = settings.chapterAlerts && !areNotificationsAllowed,
            selectedSeriesId = selectedSeriesId,
            actions =
            FollowingActions(
                onSeriesSelected = { seriesId -> onOpen(SeriesRoute(seriesId)) },
                onRefresh = followingViewModel::refresh,
                onReconnected = followingViewModel::retryFailed,
                onMarkAllSeen = followingViewModel::markAllSeen,
                onOpenSettings = { onOpen(SettingsRoute) },
                onOpenNotificationSettings = { context.openNotificationSettings() },
            ),
            listState = listState,
        )
    }
}

@Composable
private fun rememberListsTab(
    container: AppContainer,
    selectedSeriesId: Long?,
    onOpen: (NavKey) -> Unit,
): @Composable () -> Unit {
    val listsViewModel: ListsViewModel = viewModel(factory = remember(container) { listsFactory(container) })
    return {
        // Collected here and not above, so nothing asks for the account before
        // the tab is opened.
        val state by listsViewModel.uiState.collectAsStateWithLifecycle()
        val entries = listsViewModel.entries.collectAsLazyPagingItems()
        ListsScreen(
            state = state,
            entries = entries,
            selectedSeriesId = selectedSeriesId,
            actions =
            ListsActions(
                onSignIn = { onOpen(SignInRoute) },
                onSignOut = listsViewModel::signOut,
                onListSelected = listsViewModel::selectList,
                onSeriesSelected = { seriesId -> onOpen(SeriesRoute(seriesId)) },
                onChapterChanged = listsViewModel::setChapter,
                onRefresh = {
                    listsViewModel.reload()
                    entries.refresh()
                },
                onReconnected = listsViewModel::retryFailed,
                onImport = { onOpen(ImportRoute) },
                onDismissError = listsViewModel::dismissError,
                onOpenSettings = { onOpen(SettingsRoute) },
            ),
        )
    }
}

private fun listsFactory(container: AppContainer) = viewModelFactory {
    initializer {
        ListsViewModel(
            accountRepository = container.accountRepository,
            listRepository = container.readingLists,
            progress = container.readingProgress,
            networkMonitor = container.networkMonitor,
            settings = container.settings,
        )
    }
}

internal fun followingFactory(container: AppContainer) = viewModelFactory {
    initializer {
        FollowingViewModel(
            repository = container.followRepository,
            networkMonitor = container.networkMonitor,
            settings = container.settings,
        )
    }
}

private fun discoverFactory(container: AppContainer) = viewModelFactory {
    initializer {
        DiscoverViewModel(
            repository = container.catalogueRepository,
            networkMonitor = container.networkMonitor,
            settings = container.settings,
        )
    }
}
