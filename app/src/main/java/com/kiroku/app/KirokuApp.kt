package com.kiroku.app

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfo
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import androidx.paging.compose.collectAsLazyPagingItems
import androidx.window.core.layout.WindowSizeClass
import com.kiroku.app.feature.search.SearchScreen
import com.kiroku.app.feature.search.SearchViewModel
import com.kiroku.app.feature.series.SeriesScreen
import com.kiroku.app.feature.series.SeriesSelectionPrompt
import com.kiroku.app.feature.series.SeriesViewModel
import com.kiroku.app.feature.settings.SettingsScreen
import kotlinx.serialization.Serializable

@Serializable
data object SearchRoute : NavKey

@Serializable
data class SeriesRoute(
    val seriesId: Long,
) : NavKey {
    init {
        require(seriesId > 0L) { "A positive series ID is required" }
    }
}

@Serializable
data object SettingsRoute : NavKey

@Composable
fun KirokuApp(
    container: AppContainer,
    onExit: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val backStack = rememberNavBackStack(SearchRoute)
    val searchFactory =
        remember(container) {
            SearchViewModel.Factory(
                repository = container.catalogueRepository,
                networkMonitor = container.networkMonitor,
                settings = container.settings,
            )
        }
    val searchViewModel: SearchViewModel = viewModel(factory = searchFactory)
    val searchState by searchViewModel.uiState.collectAsStateWithLifecycle()
    val resultStream by searchViewModel.searchResults.collectAsStateWithLifecycle()
    val searchResults = resultStream.pages.collectAsLazyPagingItems()
    // Remembered here, above the switch between one and two panes, so rotating
    // keeps the position. Keyed by the search, so a new one starts at the top.
    val searchListState = key(resultStream.spec.cacheKey) { rememberLazyListState() }
    val windowSizeClass = currentWindowAdaptiveInfo().windowSizeClass
    val isListDetail = windowSizeClass.isListDetailLayout()
    // With a single pane there is no open series next to the list to mark.
    val selectedSeriesId =
        (backStack.lastOrNull() as? SeriesRoute)?.seriesId.takeIf { isListDetail }

    fun selectSeries(seriesId: Long) {
        val route = SeriesRoute(seriesId)
        if (backStack.lastOrNull() == route) return
        if (backStack.lastOrNull() is SeriesRoute) {
            backStack.removeLastOrNull()
        }
        backStack.add(route)
    }

    fun openSettings() {
        if (SettingsRoute !in backStack) backStack.add(SettingsRoute)
    }

    fun navigateBack() {
        if (backStack.size > 1) {
            backStack.removeLastOrNull()
        } else {
            onExit()
        }
    }

    // The same search screen is either the list pane or a navigation
    // destination, so it is declared once and placed where the layout needs it.
    val searchContent: @Composable () -> Unit = {
        SearchScreen(
            state = searchState.copy(query = searchViewModel.queryText),
            results = searchResults,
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
                selectSeries(seriesId)
            },
            onDismissError = searchViewModel::dismissError,
            onOpenSettings = ::openSettings,
            listState = searchListState,
        )
    }

    Row(modifier = modifier.fillMaxSize()) {
        if (isListDetail) {
            // Halves suit a small window. A wide one gives the extra room to the
            // details, because the list gains nothing from longer rows.
            val listPaneSize =
                if (windowSizeClass.isWidthAtLeastBreakpoint(WindowSizeClass.WIDTH_DP_EXPANDED_LOWER_BOUND)) {
                    Modifier.width(LIST_PANE_WIDTH)
                } else {
                    Modifier.weight(1f)
                }
            // Each pane touches only one side of the window. Without this, both
            // would keep clear of the camera cutout and system bars on both.
            Box(modifier = listPaneSize.consumeWindowInsets(WindowInsets.safeDrawing.only(WindowInsetsSides.End))) {
                searchContent()
            }
            VerticalDivider()
        }

        val detailPaneInsets =
            if (isListDetail) {
                Modifier.consumeWindowInsets(WindowInsets.safeDrawing.only(WindowInsetsSides.Start))
            } else {
                Modifier
            }
        Box(modifier = Modifier.weight(1f).then(detailPaneInsets)) {
            AppNavDisplay(
                backStack = backStack,
                container = container,
                isListDetail = isListDetail,
                searchContent = searchContent,
                onBack = ::navigateBack,
                onOpenSettings = ::openSettings,
            )
        }
    }
}

@Composable
private fun AppNavDisplay(
    backStack: NavBackStack<NavKey>,
    container: AppContainer,
    isListDetail: Boolean,
    searchContent: @Composable () -> Unit,
    onBack: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    NavDisplay(
        backStack = backStack,
        onBack = onBack,
        entryDecorators =
        listOf(
            rememberSaveableStateHolderNavEntryDecorator(),
            rememberViewModelStoreNavEntryDecorator(),
        ),
        entryProvider =
        entryProvider {
            entry<SearchRoute> {
                if (isListDetail) {
                    SeriesSelectionPrompt(modifier = Modifier.fillMaxSize())
                } else {
                    searchContent()
                }
            }
            entry<SeriesRoute> { route ->
                val factory =
                    remember(route.seriesId, container) {
                        SeriesViewModel.Factory(
                            seriesId = route.seriesId,
                            repository = container.catalogueRepository,
                            networkMonitor = container.networkMonitor,
                            settings = container.settings,
                        )
                    }
                val seriesViewModel: SeriesViewModel = viewModel(factory = factory)
                val state by seriesViewModel.uiState.collectAsStateWithLifecycle()
                SeriesScreen(
                    state = state,
                    onBack = { backStack.closeIfOnTop(route) },
                    onRefresh = seriesViewModel::refresh,
                    showBackButton = !isListDetail,
                    onOpenSettings = onOpenSettings,
                )
            }
            entry<SettingsRoute> { route ->
                val settings by container.settings.current.collectAsStateWithLifecycle()
                SettingsScreen(
                    settings = settings,
                    onShowAdultTitlesChanged = container.settings::setShowAdultTitles,
                    onBack = { backStack.closeIfOnTop(route) },
                )
            }
        },
        modifier = Modifier.fillMaxSize(),
    )
}

private val LIST_PANE_WIDTH = 400.dp

/**
 * Closes [route] only while it is the top screen. A closed screen keeps reacting
 * to taps until its exit animation ends, so a quick second tap on its Back
 * button arrives here too. Without the check, that tap found just the search
 * screen left and closed the whole app.
 */
internal fun MutableList<NavKey>.closeIfOnTop(route: NavKey) {
    if (lastOrNull() == route) removeLastOrNull()
}

internal fun WindowSizeClass.isListDetailLayout(): Boolean = isWidthAtLeastBreakpoint(WindowSizeClass.WIDTH_DP_MEDIUM_LOWER_BOUND)
