package com.kiroku.app

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.FormatListBulleted
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.NotificationsNone
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfoV2
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.window.core.layout.WindowSizeClass
import com.kiroku.app.feature.following.FollowingViewModel

@Composable
fun KirokuApp(
    container: AppContainer,
    onExit: () -> Unit,
    modifier: Modifier = Modifier,
    requestedRoute: NavKey? = null,
    onRequestHandled: () -> Unit = {},
) {
    val backStack = rememberNavBackStack(DiscoverRoute)
    val windowSizeClass = currentWindowAdaptiveInfoV2().windowSizeClass
    val isListDetail = windowSizeClass.isListDetailLayout()
    val usesRail = windowSizeClass.usesNavigationRail()
    val safeDrawing = WindowInsets.safeDrawing
    val currentTab = backStack.currentTab()
    // With a single pane there is no open series next to the list to mark.
    val selectedSeriesId =
        (backStack.lastOrNull() as? SeriesRoute)?.seriesId.takeIf { isListDetail }
    // Created here because the navigation bar shows how many series have news.
    val followingViewModel: FollowingViewModel =
        viewModel(factory = remember(container) { followingFactory(container) })
    val following by followingViewModel.uiState.collectAsStateWithLifecycle()
    val tabScreen =
        rememberTabScreen(
            container = container,
            followingViewModel = followingViewModel,
            selectedSeriesId = selectedSeriesId,
            onOpen = { route -> backStack.openFromTab(route) },
        )

    LaunchedEffect(requestedRoute) {
        if (requestedRoute != null) {
            backStack.openTab(FollowingRoute)
            if (requestedRoute !is TopLevelRoute) backStack.openFromTab(requestedRoute)
            onRequestHandled()
        }
    }

    fun navigateBack() {
        if (backStack.size > 1) backStack.removeAt(backStack.lastIndex) else onExit()
    }

    Row(modifier = modifier.fillMaxSize()) {
        if (usesRail) {
            NavigationRail {
                TopLevelTab.entries.forEach { tab ->
                    NavigationRailItem(
                        selected = tab.route == currentTab,
                        onClick = { backStack.openTab(tab.route) },
                        icon = { TabIcon(tab, updatedCount = following.updatedCount) },
                        label = { Text(stringResource(tab.labelRes)) },
                    )
                }
            }
        }
        Scaffold(
            modifier = Modifier.weight(1f),
            bottomBar = {
                if (!usesRail) {
                    NavigationBar {
                        TopLevelTab.entries.forEach { tab ->
                            NavigationBarItem(
                                selected = tab.route == currentTab,
                                onClick = { backStack.openTab(tab.route) },
                                icon = { TabIcon(tab, updatedCount = following.updatedCount) },
                                label = { Text(stringResource(tab.labelRes)) },
                            )
                        }
                    }
                }
            },
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
        ) { barPadding ->
            // Every pane touches only some sides of the window. Without the
            // insets used up here, each would keep clear of the camera cutout
            // and system bars on all of them.
            Row(
                modifier =
                Modifier
                    .fillMaxSize()
                    .padding(barPadding)
                    .consumeWindowInsets(barPadding)
                    .usesUp(safeDrawing.only(WindowInsetsSides.Start), isActive = usesRail),
            ) {
                if (isListDetail) {
                    // Halves suit a small window. A wide one gives the extra room to the
                    // details, because the list gains nothing from longer rows.
                    val listPaneSize =
                        if (windowSizeClass.isWidthAtLeastBreakpoint(WindowSizeClass.WIDTH_DP_EXPANDED_LOWER_BOUND)) {
                            Modifier.width(LIST_PANE_WIDTH)
                        } else {
                            Modifier.weight(1f)
                        }
                    Box(modifier = listPaneSize.usesUp(safeDrawing.only(WindowInsetsSides.End), isActive = true)) {
                        tabScreen(currentTab)
                    }
                    VerticalDivider()
                }
                Box(
                    modifier =
                    Modifier
                        .weight(1f)
                        .usesUp(safeDrawing.only(WindowInsetsSides.Start), isActive = isListDetail),
                ) {
                    AppNavDisplay(
                        backStack = backStack,
                        container = container,
                        isListDetail = isListDetail,
                        tabScreen = tabScreen,
                        onBack = ::navigateBack,
                    )
                }
            }
        }
    }
}

/** The icon of a tab, with the number of series that have new chapters on the one for followed series. */
@Composable
private fun TabIcon(
    tab: TopLevelTab,
    updatedCount: Int,
) {
    if (tab != TopLevelTab.FOLLOWING || updatedCount == 0) {
        Icon(imageVector = tab.icon, contentDescription = null)
        return
    }
    val description = pluralStringResource(R.plurals.alert_title, updatedCount, updatedCount)
    BadgedBox(
        badge = {
            Badge(modifier = Modifier.semantics { contentDescription = description }) { Text(updatedCount.toString()) }
        },
    ) {
        Icon(imageVector = tab.icon, contentDescription = null)
    }
}

/** Tells the content that something next to it already keeps clear of [insets]. */
private fun Modifier.usesUp(
    insets: WindowInsets,
    isActive: Boolean,
): Modifier = if (isActive) consumeWindowInsets(insets) else this

private enum class TopLevelTab(
    val route: TopLevelRoute,
    val icon: ImageVector,
    @param:StringRes val labelRes: Int,
) {
    DISCOVER(DiscoverRoute, Icons.Outlined.Explore, R.string.discover_title),
    SEARCH(SearchRoute, Icons.Outlined.Search, R.string.search_title),
    FOLLOWING(FollowingRoute, Icons.Outlined.NotificationsNone, R.string.following_title),
    LISTS(ListsRoute, Icons.AutoMirrored.Outlined.FormatListBulleted, R.string.lists_title),
}

private val LIST_PANE_WIDTH = 400.dp

internal fun WindowSizeClass.isListDetailLayout(): Boolean = isWidthAtLeastBreakpoint(WindowSizeClass.WIDTH_DP_MEDIUM_LOWER_BOUND)

/**
 * A rail at the side replaces the bar at the bottom in wide windows, and on
 * phones in landscape, where the bar would take a quarter of the height.
 */
internal fun WindowSizeClass.usesNavigationRail(): Boolean = isWidthAtLeastBreakpoint(WindowSizeClass.WIDTH_DP_EXPANDED_LOWER_BOUND) ||
    (isListDetailLayout() && !isHeightAtLeastBreakpoint(WindowSizeClass.HEIGHT_DP_MEDIUM_LOWER_BOUND))
