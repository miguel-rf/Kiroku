package com.kiroku.app.core.designsystem

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MediumFlexibleTopAppBar
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TooltipAnchorPosition
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarColors
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.material3.TopAppBarState
import androidx.compose.material3.rememberTooltipState
import androidx.compose.material3.rememberTopAppBarState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.kiroku.app.R

/** How much of a page lies below the system bar at the bottom. */
private val LocalBottomInset = compositionLocalOf { 0.dp }

/**
 * The frame of a screen. The bar and what is behind the content share one quiet
 * colour. The padding that [content] gets leaves out the system bar at the
 * bottom: lists are drawn behind it and use [pagePadding] to end above it.
 */
@Composable
fun PageScaffold(
    topBar: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable (PaddingValues) -> Unit,
) {
    Scaffold(
        modifier = modifier,
        topBar = topBar,
        containerColor = MaterialTheme.colorScheme.page,
    ) { padding ->
        val direction = LocalLayoutDirection.current
        CompositionLocalProvider(LocalBottomInset provides padding.calculateBottomPadding()) {
            content(
                PaddingValues(
                    start = padding.calculateStartPadding(direction),
                    top = padding.calculateTopPadding(),
                    end = padding.calculateEndPadding(direction),
                ),
            )
        }
    }
}

/** The space around what scrolls on a page, so that its end can be scrolled clear of the system bar. */
@Composable
fun pagePadding(
    sides: Dp = PAGE_PADDING,
    top: Dp = 8.dp,
    bottom: Dp = 24.dp,
): PaddingValues = PaddingValues(start = sides, top = top, end = sides, bottom = bottom + LocalBottomInset.current)

/**
 * Where a main screen has been scrolled to, with the title that shrinks along.
 * It is kept above the tabs, so switching between them loses nothing.
 */
@Stable
class PageScrollState(
    val list: LazyListState,
    val topBar: TopAppBarState,
) {
    suspend fun scrollToTop() {
        list.animateScrollToItem(0)
        topBar.heightOffset = 0f
        topBar.contentOffset = 0f
    }
}

@Composable
fun rememberPageScrollState(
    list: LazyListState = rememberLazyListState(),
    topBar: TopAppBarState = rememberTopAppBarState(),
): PageScrollState = remember(list, topBar) { PageScrollState(list, topBar) }

/** The bar of a main screen. Its large title shrinks while the content scrolls. */
@Composable
fun TabTopBar(
    title: String,
    scrollBehavior: TopAppBarScrollBehavior,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    actions: @Composable RowScope.() -> Unit = {},
) {
    if (isWindowLow()) {
        TopAppBar(
            title = { BarTitle(title) },
            subtitle = { if (subtitle != null) BarTitle(subtitle) },
            modifier = modifier,
            actions = actions,
            colors = pageBarColors(),
            scrollBehavior = scrollBehavior,
        )
    } else {
        LargeFlexibleTopAppBar(
            title = { BarTitle(title) },
            modifier = modifier,
            subtitle = subtitle?.let { { BarTitle(it) } },
            actions = actions,
            colors = pageBarColors(),
            scrollBehavior = scrollBehavior,
        )
    }
}

/** The bar of a screen that was opened from another one. A null [onBack] hides the Back button. */
@Composable
fun ScreenTopBar(
    title: String,
    onBack: (() -> Unit)?,
    scrollBehavior: TopAppBarScrollBehavior,
    modifier: Modifier = Modifier,
    actions: @Composable RowScope.() -> Unit = {},
) {
    val navigationIcon = @Composable { if (onBack != null) BackButton(onClick = onBack) }
    if (isWindowLow()) {
        TopAppBar(
            title = { BarTitle(title) },
            modifier = modifier,
            navigationIcon = navigationIcon,
            actions = actions,
            colors = pageBarColors(),
            scrollBehavior = scrollBehavior,
        )
    } else {
        MediumFlexibleTopAppBar(
            title = { BarTitle(title, maxLines = 2) },
            modifier = modifier,
            navigationIcon = navigationIcon,
            actions = actions,
            colors = pageBarColors(),
            scrollBehavior = scrollBehavior,
        )
    }
}

/** A button in a bar. It shows only an icon, so [label] says what it does: aloud, and in a tooltip after a long press. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BarButton(
    @DrawableRes iconRes: Int,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isEnabled: Boolean = true,
) {
    TooltipBox(
        positionProvider = TooltipDefaults.rememberTooltipPositionProvider(TooltipAnchorPosition.Below),
        tooltip = { PlainTooltip { Text(label) } },
        state = rememberTooltipState(),
        modifier = modifier,
    ) {
        IconButton(
            onClick = onClick,
            shapes = IconButtonDefaults.shapes(),
            enabled = isEnabled,
        ) {
            Icon(painter = painterResource(iconRes), contentDescription = label)
        }
    }
}

@Composable
fun BackButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BarButton(
        iconRes = R.drawable.ic_arrow_back,
        label = stringResource(R.string.action_back),
        onClick = onClick,
        modifier = modifier,
    )
}

/** Does the same as pulling the content down, for everybody who cannot or does not want to use that gesture. */
@Composable
fun RefreshButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    label: String = stringResource(R.string.action_refresh),
    isEnabled: Boolean = true,
) {
    BarButton(
        iconRes = R.drawable.ic_refresh,
        label = label,
        onClick = onClick,
        modifier = modifier,
        isEnabled = isEnabled,
    )
}

@Composable
fun SettingsButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BarButton(
        iconRes = R.drawable.ic_settings,
        label = stringResource(R.string.settings_title),
        onClick = onClick,
        modifier = modifier,
    )
}

/** Leads to the page on MangaUpdates that the data on screen comes from. */
@Composable
fun OpenOnWebButton(
    url: String,
    modifier: Modifier = Modifier,
) {
    val uriHandler = LocalUriHandler.current
    BarButton(
        iconRes = R.drawable.ic_open_in_new,
        label = stringResource(R.string.action_open_in_browser),
        // A device without a browser must not crash the app.
        onClick = { runCatching { uriHandler.openUri(url) } },
        modifier = modifier,
    )
}

/** Bars that keep the colour of the page, also while the content scrolls below them. */
@Composable
private fun pageBarColors(): TopAppBarColors = TopAppBarDefaults.topAppBarColors(
    containerColor = MaterialTheme.colorScheme.page,
    scrolledContainerColor = MaterialTheme.colorScheme.page,
)

@Composable
private fun BarTitle(
    text: String,
    maxLines: Int = 1,
) {
    Text(text = text, maxLines = maxLines, overflow = TextOverflow.Ellipsis)
}

/** Whether the window is as low as a phone in landscape, which has no room for large titles and covers. */
@Composable
internal fun isWindowLow(): Boolean = LocalWindowInfo.current.containerDpSize.height < LOW_WINDOW_HEIGHT

private val LOW_WINDOW_HEIGHT = 480.dp
