package com.kiroku.app

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import com.kiroku.app.core.designsystem.rememberPageScrollState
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

/** A main screen, with the way back to its top. */
internal class TabScreen(
    val scrollToTop: suspend () -> Unit,
    val content: @Composable () -> Unit,
)

/**
 * The main screens. Each one is either the list pane or a navigation
 * destination, so they are declared once and placed where the layout needs them.
 * Their state is held here, above that choice, so rotating keeps the position.
 */
@Composable
internal fun rememberTabScreens(
    container: AppContainer,
    followingViewModel: FollowingViewModel,
    selectedSeriesId: Long?,
    onOpen: (NavKey) -> Unit,
): Map<TopLevelRoute, TabScreen> = mapOf(
    DiscoverRoute to rememberDiscoverTab(container, onOpen),
    SearchRoute to rememberSearchTab(container, selectedSeriesId, onOpen),
    FollowingRoute to rememberFollowingTab(container, followingViewModel, selectedSeriesId, onOpen),
    ListsRoute to rememberListsTab(container, selectedSeriesId, onOpen),
)

@Composable
private fun rememberDiscoverTab(
    container: AppContainer,
    onOpen: (NavKey) -> Unit,
): TabScreen {
    val discoverViewModel: DiscoverViewModel = viewModel(factory = remember(container) { discoverFactory(container) })
    val scrollState = rememberPageScrollState()
    // Remembered here and in the other tabs: with a new object each time, all
    // that is on screen would be composed again whenever something is opened.
    val actions =
        remember(discoverViewModel, onOpen) {
            DiscoverActions(
                onNewReleasesOpened = { onOpen(NewReleasesRoute) },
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
        }
    return TabScreen(scrollToTop = scrollState::scrollToTop) {
        val state by discoverViewModel.uiState.collectAsStateWithLifecycle()
        val tagSuggestions by discoverViewModel.tagSuggestions.collectAsStateWithLifecycle()
        val marks by container.readingLists.marks.collectAsStateWithLifecycle(initialValue = emptyMap())
        DiscoverScreen(
            state = state,
            tagText = discoverViewModel.tagText,
            tagSuggestions = tagSuggestions,
            actions = actions,
            marks = marks,
            scrollState = scrollState,
        )
    }
}

@Composable
private fun rememberSearchTab(
    container: AppContainer,
    selectedSeriesId: Long?,
    onOpen: (NavKey) -> Unit,
): TabScreen {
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
    val scrollState = key(resultStream.spec.cacheKey) { rememberPageScrollState() }
    return TabScreen(scrollToTop = scrollState::scrollToTop) {
        val marks by container.readingLists.marks.collectAsStateWithLifecycle(initialValue = emptyMap())
        SearchScreen(
            state = state.copy(query = searchViewModel.queryText),
            results = results,
            marks = marks,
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
            listState = scrollState.list,
        )
    }
}

@Composable
private fun rememberFollowingTab(
    container: AppContainer,
    followingViewModel: FollowingViewModel,
    selectedSeriesId: Long?,
    onOpen: (NavKey) -> Unit,
): TabScreen {
    val scrollState = rememberPageScrollState()
    return TabScreen(scrollToTop = scrollState::scrollToTop) {
        val context = LocalContext.current
        val state by followingViewModel.uiState.collectAsStateWithLifecycle()
        val settings by container.settings.current.collectAsStateWithLifecycle()
        val areNotificationsAllowed = rememberAreNotificationsAllowed()
        val actions =
            remember(context, followingViewModel, onOpen) {
                FollowingActions(
                    onSeriesSelected = { seriesId -> onOpen(SeriesRoute(seriesId)) },
                    onRefresh = followingViewModel::refresh,
                    onReconnected = followingViewModel::retryFailed,
                    onMarkAllSeen = followingViewModel::markAllSeen,
                    onOpenSettings = { onOpen(SettingsRoute) },
                    onOpenNotificationSettings = { context.openNotificationSettings() },
                )
            }
        FollowingScreen(
            state = state,
            areAlertsBlocked = settings.chapterAlerts && !areNotificationsAllowed,
            selectedSeriesId = selectedSeriesId,
            actions = actions,
            scrollState = scrollState,
        )
    }
}

@Composable
private fun rememberListsTab(
    container: AppContainer,
    selectedSeriesId: Long?,
    onOpen: (NavKey) -> Unit,
): TabScreen {
    val listsViewModel: ListsViewModel = viewModel(factory = remember(container) { listsFactory(container) })
    val scrollState = rememberPageScrollState()
    return TabScreen(scrollToTop = scrollState::scrollToTop) {
        // Collected here and not above, so nothing asks for the account before
        // the tab is opened.
        val state by listsViewModel.uiState.collectAsStateWithLifecycle()
        val stream by listsViewModel.entries.collectAsStateWithLifecycle()
        LaunchedEffect(stream) { stream.query?.let(scrollState::startAtTopOf) }
        val actions =
            remember(listsViewModel, onOpen) {
                ListsActions(
                    onSignIn = { onOpen(SignInRoute) },
                    onListSelected = listsViewModel::selectList,
                    onSortSelected = listsViewModel::sortList,
                    onSearchChanged = listsViewModel::updateSearch,
                    onListCreated = listsViewModel::createList,
                    onListRenamed = listsViewModel::renameList,
                    onListDeleted = listsViewModel::deleteList,
                    onSeriesSelected = { seriesId -> onOpen(SeriesRoute(seriesId)) },
                    onCoverMissing = listsViewModel::loadSummary,
                    onChapterChanged = listsViewModel::setChapter,
                    onRefresh = listsViewModel::reload,
                    onReconnected = listsViewModel::retryFailed,
                    onImport = { onOpen(ImportRoute) },
                    onDismissError = listsViewModel::dismissError,
                    onOpenSettings = { onOpen(SettingsRoute) },
                )
            }
        ListsScreen(
            state = state,
            entries = stream.pages.collectAsLazyPagingItems(),
            selectedSeriesId = selectedSeriesId,
            actions = actions,
            searchText = listsViewModel.searchText,
            scrollState = scrollState,
        )
    }
}

private fun listsFactory(container: AppContainer) = viewModelFactory {
    initializer {
        ListsViewModel(
            accountRepository = container.accountRepository,
            listRepository = container.readingLists,
            catalogueRepository = container.catalogueRepository,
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
