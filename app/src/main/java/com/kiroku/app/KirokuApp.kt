package com.kiroku.app

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationItemIconPosition
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ShortNavigationBar
import androidx.compose.material3.ShortNavigationBarArrangement
import androidx.compose.material3.ShortNavigationBarItem
import androidx.compose.material3.Text
import androidx.compose.material3.WideNavigationRail
import androidx.compose.material3.WideNavigationRailDefaults
import androidx.compose.material3.WideNavigationRailItem
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfoV2
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.window.core.layout.WindowSizeClass
import com.kiroku.app.core.designsystem.page
import com.kiroku.app.feature.following.FollowingViewModel
import kotlinx.coroutines.launch

@Composable
fun KirokuApp(
    container: AppContainer,
    onExit: () -> Unit,
    modifier: Modifier = Modifier,
    requestedRoute: NavKey? = null,
    onRequestHandled: () -> Unit = {},
) {
    val backStack = rememberNavBackStack(DiscoverRoute)
    val scope = rememberCoroutineScope()
    val windowSizeClass = currentWindowAdaptiveInfoV2().windowSizeClass
    val isListDetail = windowSizeClass.isListDetailLayout()
    val usesRail = windowSizeClass.usesNavigationRail()
    val safeDrawing = WindowInsets.safeDrawing
    val currentTab = backStack.currentTab()
    // Discover is there to look around, so it keeps the whole window until
    // something is opened from it. The other tabs are lists, which leave room
    // for the details from the start.
    val showsDetailPane = isListDetail && (currentTab != DiscoverRoute || backStack.last() !is TopLevelRoute)
    // With a single pane there is no open series next to the list to mark.
    val selectedSeriesId =
        (backStack.lastOrNull() as? SeriesRoute)?.seriesId.takeIf { isListDetail }
    // Created here because the navigation bar shows how many series have news.
    val followingViewModel: FollowingViewModel =
        viewModel(factory = remember(container) { followingFactory(container) })
    val following = followingViewModel.uiState.collectAsStateWithLifecycle()
    // Each check for new chapters changes the state twice. Only a new number
    // concerns the frame of the app.
    val updatedCount by remember(following) { derivedStateOf { following.value.updatedCount } }
    val tabScreens =
        rememberTabScreens(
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

    // Tapping the tab that is already open leads back to its top.
    fun selectTab(tab: TopLevelRoute) {
        if (backStack.last() == tab) {
            scope.launch { tabScreens.getValue(tab).scrollToTop() }
        } else {
            backStack.openTab(tab)
        }
    }

    Row(modifier = modifier.fillMaxSize().background(MaterialTheme.colorScheme.page)) {
        if (usesRail) {
            TabRail(currentTab = currentTab, updatedCount = updatedCount, onTabSelected = ::selectTab)
        }
        Scaffold(
            modifier = Modifier.weight(1f),
            bottomBar = {
                if (!usesRail) {
                    TabBar(
                        currentTab = currentTab,
                        updatedCount = updatedCount,
                        isWide = isListDetail,
                        onTabSelected = ::selectTab,
                    )
                }
            },
            containerColor = MaterialTheme.colorScheme.page,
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
                    val fixedWidth = windowSizeClass.listPaneWidth().takeIf { showsDetailPane }
                    val listPaneSize = if (fixedWidth == null) Modifier.weight(1f) else Modifier.width(fixedWidth)
                    Box(
                        modifier =
                        listPaneSize.usesUp(safeDrawing.only(WindowInsetsSides.End), isActive = showsDetailPane),
                    ) {
                        tabScreens.getValue(currentTab).content()
                    }
                }
                if (!isListDetail || showsDetailPane) {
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
                            tabScreens = tabScreens,
                            onBack = ::navigateBack,
                        )
                    }
                }
            }
        }
    }
}

/** The main screens at the bottom of a phone, or of a small tablet, where there is room for icon and label side by side. */
@Composable
private fun TabBar(
    currentTab: TopLevelRoute,
    updatedCount: Int,
    isWide: Boolean,
    onTabSelected: (TopLevelRoute) -> Unit,
) {
    ShortNavigationBar(
        arrangement = if (isWide) ShortNavigationBarArrangement.Centered else ShortNavigationBarArrangement.EqualWeight,
    ) {
        TopLevelTab.entries.forEach { tab ->
            ShortNavigationBarItem(
                selected = tab.route == currentTab,
                onClick = { onTabSelected(tab.route) },
                icon = { TabIcon(tab, isSelected = tab.route == currentTab, updatedCount = updatedCount) },
                label = { TabLabel(tab, isBelowIcon = !isWide, hasBadge = tab.hasBadge(updatedCount)) },
                iconPosition = if (isWide) NavigationItemIconPosition.Start else NavigationItemIconPosition.Top,
            )
        }
    }
}

@Composable
private fun TabRail(
    currentTab: TopLevelRoute,
    updatedCount: Int,
    onTabSelected: (TopLevelRoute) -> Unit,
) {
    WideNavigationRail(
        colors = WideNavigationRailDefaults.colors(containerColor = MaterialTheme.colorScheme.page),
        arrangement = Arrangement.Center,
    ) {
        TopLevelTab.entries.forEach { tab ->
            WideNavigationRailItem(
                selected = tab.route == currentTab,
                onClick = { onTabSelected(tab.route) },
                icon = { TabIcon(tab, isSelected = tab.route == currentTab, updatedCount = updatedCount) },
                label = { TabLabel(tab, isBelowIcon = true, hasBadge = tab.hasBadge(updatedCount)) },
                railExpanded = false,
            )
        }
    }
}

/** The icon of a tab, with the number of series that have new chapters on the one for followed series. */
@Composable
private fun TabIcon(
    tab: TopLevelTab,
    isSelected: Boolean,
    updatedCount: Int,
) {
    val icon = painterResource(if (isSelected) tab.selectedIconRes else tab.iconRes)
    if (!tab.hasBadge(updatedCount)) {
        Icon(painter = icon, contentDescription = null)
        return
    }
    val description = pluralStringResource(R.plurals.alert_title, updatedCount, updatedCount)
    val density = LocalDensity.current
    // Very large text would let the number cover the icon.
    val badgeDensity = Density(density.density, fontScale = density.fontScale.coerceAtMost(1.3f))
    BadgedBox(
        badge = {
            CompositionLocalProvider(LocalDensity provides badgeDensity) {
                Badge(modifier = Modifier.semantics { contentDescription = description }) { Text(updatedCount.toString()) }
            }
        },
    ) {
        Icon(painter = icon, contentDescription = null)
    }
}

/** Gets smaller where very large text would otherwise break a word in the middle, or touch the label beside it. */
@Composable
private fun TabLabel(
    tab: TopLevelTab,
    isBelowIcon: Boolean,
    hasBadge: Boolean,
) {
    val space =
        when {
            isBelowIcon -> PaddingValues(horizontal = 4.dp)
            hasBadge -> PaddingValues(start = 6.dp)
            else -> PaddingValues()
        }
    Text(
        text = stringResource(tab.labelRes),
        modifier = Modifier.padding(space),
        autoSize = TextAutoSize.StepBased(minFontSize = 8.sp, maxFontSize = LocalTextStyle.current.fontSize),
        maxLines = 1,
    )
}

private fun TopLevelTab.hasBadge(updatedCount: Int): Boolean = this == TopLevelTab.FOLLOWING && updatedCount > 0

/** Tells the content that something next to it already keeps clear of [insets]. */
private fun Modifier.usesUp(
    insets: WindowInsets,
    isActive: Boolean,
): Modifier = if (isActive) consumeWindowInsets(insets) else this

private enum class TopLevelTab(
    val route: TopLevelRoute,
    @param:DrawableRes val iconRes: Int,
    @param:DrawableRes val selectedIconRes: Int,
    @param:StringRes val labelRes: Int,
) {
    DISCOVER(DiscoverRoute, R.drawable.ic_explore, R.drawable.ic_explore_selected, R.string.discover_title),
    SEARCH(SearchRoute, R.drawable.ic_search, R.drawable.ic_search_selected, R.string.search_title),
    FOLLOWING(
        FollowingRoute,
        R.drawable.ic_notifications,
        R.drawable.ic_notifications_selected,
        R.string.following_title,
    ),
    LISTS(ListsRoute, R.drawable.ic_bookmarks, R.drawable.ic_bookmarks_selected, R.string.lists_title),
}

internal fun WindowSizeClass.isListDetailLayout(): Boolean = isWidthAtLeastBreakpoint(WindowSizeClass.WIDTH_DP_MEDIUM_LOWER_BOUND)

/**
 * A rail at the side replaces the bar at the bottom in wide windows, and on
 * phones in landscape, where the bar would take a quarter of the height.
 */
internal fun WindowSizeClass.usesNavigationRail(): Boolean = isWidthAtLeastBreakpoint(WindowSizeClass.WIDTH_DP_EXPANDED_LOWER_BOUND) ||
    (isListDetailLayout() && !isHeightAtLeastBreakpoint(WindowSizeClass.HEIGHT_DP_MEDIUM_LOWER_BOUND))

/**
 * Halves suit a small window, which is what null stands for. A wide one gives the
 * extra room to the details, because the list gains nothing from longer rows.
 */
private fun WindowSizeClass.listPaneWidth(): Dp? = when {
    isWidthAtLeastBreakpoint(WindowSizeClass.WIDTH_DP_LARGE_LOWER_BOUND) -> 412.dp
    isWidthAtLeastBreakpoint(WindowSizeClass.WIDTH_DP_EXPANDED_LOWER_BOUND) -> 360.dp
    else -> null
}
