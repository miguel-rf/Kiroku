package com.kiroku.app.feature.discover

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.kiroku.app.R
import com.kiroku.app.core.common.currentYear
import com.kiroku.app.core.designsystem.CollapsibleSection
import com.kiroku.app.core.designsystem.CoverCardItem
import com.kiroku.app.core.designsystem.CoverCarousel
import com.kiroku.app.core.designsystem.CoverRow
import com.kiroku.app.core.designsystem.CoverRowPlaceholder
import com.kiroku.app.core.designsystem.DetailRow
import com.kiroku.app.core.designsystem.LocalIsMotionReduced
import com.kiroku.app.core.designsystem.OfflineBanner
import com.kiroku.app.core.designsystem.PAGE_PADDING
import com.kiroku.app.core.designsystem.PageScaffold
import com.kiroku.app.core.designsystem.PageScrollState
import com.kiroku.app.core.designsystem.ReconnectEffect
import com.kiroku.app.core.designsystem.RefreshBox
import com.kiroku.app.core.designsystem.RefreshButton
import com.kiroku.app.core.designsystem.RowGroup
import com.kiroku.app.core.designsystem.Section
import com.kiroku.app.core.designsystem.SectionError
import com.kiroku.app.core.designsystem.SectionHeading
import com.kiroku.app.core.designsystem.SettingsButton
import com.kiroku.app.core.designsystem.TabTopBar
import com.kiroku.app.core.designsystem.Tag
import com.kiroku.app.core.designsystem.TagFlow
import com.kiroku.app.core.designsystem.pagePadding
import com.kiroku.app.core.designsystem.raisedFieldColors
import com.kiroku.app.core.designsystem.rememberPageScrollState
import com.kiroku.app.core.model.Genres
import com.kiroku.app.core.model.ListMark
import com.kiroku.app.core.model.SeriesChart
import com.kiroku.app.core.model.SeriesSummary

class DiscoverActions(
    val onNewReleasesOpened: () -> Unit = {},
    val onChartVisible: (SeriesChart) -> Unit = {},
    val onChartOpened: (SeriesChart) -> Unit = {},
    val onSeriesSelected: (Long) -> Unit = {},
    val onGenreSelected: (String) -> Unit = {},
    val onYearSelected: (Int) -> Unit = {},
    val onTagTextChanged: (String) -> Unit = {},
    val onTagRetry: () -> Unit = {},
    val onTagSelected: (String) -> Unit = {},
    val onRefresh: () -> Unit = {},
    val onReconnected: () -> Unit = {},
    val onOpenSettings: () -> Unit = {},
)

@Composable
fun DiscoverScreen(
    state: DiscoverUiState,
    tagText: String,
    tagSuggestions: TagSuggestions,
    actions: DiscoverActions,
    modifier: Modifier = Modifier,
    marks: Map<Long, ListMark> = emptyMap(),
    scrollState: PageScrollState = rememberPageScrollState(),
) {
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior(scrollState.topBar)
    ReconnectEffect(isOffline = state.isOffline, onReconnect = actions.onReconnected)

    PageScaffold(
        modifier = modifier,
        topBar = {
            TabTopBar(
                title = stringResource(R.string.discover_title),
                scrollBehavior = scrollBehavior,
                subtitle = stringResource(R.string.unofficial_attribution),
                actions = {
                    RefreshButton(onClick = actions.onRefresh, isEnabled = !state.isRefreshing)
                    SettingsButton(onClick = actions.onOpenSettings)
                },
            )
        },
    ) { contentPadding ->
        RefreshBox(
            isRefreshing = state.isRefreshing,
            onRefresh = actions.onRefresh,
            modifier =
            Modifier
                .fillMaxSize()
                .padding(contentPadding)
                .consumeWindowInsets(contentPadding)
                .imePadding(),
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize().nestedScroll(scrollBehavior.nestedScrollConnection),
                state = scrollState.list,
                contentPadding = pagePadding(sides = 0.dp, bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(32.dp),
            ) {
                if (state.isOffline) {
                    item(key = "offline") { OfflineBanner(modifier = Modifier.padding(horizontal = PAGE_PADDING)) }
                }
                item(key = "new-releases") { NewReleasesEntry(onOpened = actions.onNewReleasesOpened) }
                items(state.charts, key = { it.chart.name }) { chart ->
                    ChartSection(state = chart, marks = marks, actions = actions)
                }
                item(key = "genres") {
                    GenreSection(
                        includesAdult = state.includesAdult,
                        onGenreSelected = actions.onGenreSelected,
                    )
                }
                item(key = "years") { YearSection(onYearSelected = actions.onYearSelected) }
                item(key = "tags") {
                    TagSection(
                        text = tagText,
                        suggestions = tagSuggestions,
                        onTextChanged = actions.onTagTextChanged,
                        onRetry = actions.onTagRetry,
                        onTagSelected = actions.onTagSelected,
                    )
                }
            }
        }
    }
}

/** What brings many people to MangaUpdates every day, so it stands above everything else. */
@Composable
private fun NewReleasesEntry(onOpened: () -> Unit) {
    RowGroup(modifier = Modifier.padding(horizontal = PAGE_PADDING)) {
        row { shapes ->
            DetailRow(
                title = stringResource(R.string.releases_title),
                shapes = shapes,
                supportingText = stringResource(R.string.releases_description),
                leadingIconRes = R.drawable.ic_today,
                onClick = onOpened,
            )
        }
    }
}

@Composable
private fun ChartSection(
    state: ChartUiState,
    marks: Map<Long, ListMark>,
    actions: DiscoverActions,
) {
    // Rows further down are loaded only once the user scrolls to them.
    LaunchedEffect(state.chart) { actions.onChartVisible(state.chart) }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        val title = stringResource(state.chart.titleRes)
        SectionHeading(
            text = title,
            modifier = Modifier.padding(horizontal = PAGE_PADDING),
            action = { SeeAllButton(chartTitle = title, onClick = { actions.onChartOpened(state.chart) }) },
        )
        when {
            state.series.isNotEmpty() -> {
                val covers = state.series.map { it.toCoverCardItem(isOnList = it.id in marks) }
                // Only the first ranking makes an entrance. Covers that change
                // their size all the time are too much for whoever turned
                // animations off.
                if (state.chart == SeriesChart.TRENDING && !LocalIsMotionReduced.current) {
                    CoverCarousel(items = covers, onSelected = actions.onSeriesSelected)
                } else {
                    CoverRow(items = covers, onSelected = actions.onSeriesSelected)
                }
            }

            state.error != null -> {
                SectionError(
                    error = state.error,
                    onRetry = { actions.onChartVisible(state.chart) },
                    modifier = Modifier.padding(start = PAGE_PADDING, end = 8.dp),
                )
            }

            state.isLoading -> CoverRowPlaceholder(loadingDescription = stringResource(R.string.discover_loading))
        }
    }
}

@Composable
private fun SeeAllButton(
    chartTitle: String,
    onClick: () -> Unit,
) {
    FilledTonalIconButton(onClick = onClick, shapes = IconButtonDefaults.shapes()) {
        Icon(
            painter = painterResource(R.drawable.ic_arrow_forward),
            contentDescription = stringResource(R.string.discover_see_all, chartTitle),
        )
    }
}

@Composable
private fun SeriesSummary.toCoverCardItem(isOnList: Boolean): CoverCardItem {
    // Zero means "no votes yet", not a real score.
    val shownRating = rating?.takeIf { it > 0.0 }?.let { stringResource(R.string.rating_value, it) }
    return CoverCardItem(
        id = id,
        title = title,
        coverUrl = cover?.largeUrl,
        supportingText =
        listOfNotNull(type, shownRating?.let { stringResource(R.string.rating_star, it) })
            .joinToString(stringResource(R.string.metadata_separator))
            .ifEmpty { null },
        isOnList = isOnList,
    )
}

@Composable
private fun GenreSection(
    includesAdult: Boolean,
    onGenreSelected: (String) -> Unit,
) {
    CollapsibleSection(
        title = stringResource(R.string.discover_by_genre),
        values = Genres.browsable(includesAdult),
        collapsedCount = COLLAPSED_GENRE_COUNT,
        modifier = Modifier.padding(horizontal = PAGE_PADDING),
    ) { shown ->
        TagFlow {
            shown.forEach { genre -> Tag(text = genre, onClick = { onGenreSelected(genre) }) }
        }
    }
}

@Composable
private fun YearSection(onYearSelected: (Int) -> Unit) {
    val years = remember { (currentYear() downTo FIRST_YEAR).toList() }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SectionHeading(
            text = stringResource(R.string.discover_by_year),
            modifier = Modifier.padding(horizontal = PAGE_PADDING),
        )
        LazyRow(
            contentPadding = PaddingValues(horizontal = PAGE_PADDING),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(years, key = { it }) { year -> Tag(text = year.toString(), onClick = { onYearSelected(year) }) }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun TagSection(
    text: String,
    suggestions: TagSuggestions,
    onTextChanged: (String) -> Unit,
    onRetry: () -> Unit,
    onTagSelected: (String) -> Unit,
) {
    Section(
        title = stringResource(R.string.discover_by_tag),
        modifier = Modifier.padding(horizontal = PAGE_PADDING),
    ) {
        TextField(
            value = text,
            onValueChange = onTextChanged,
            modifier = Modifier.widthIn(max = FIELD_WIDTH).fillMaxWidth(),
            label = { Text(stringResource(R.string.discover_tag_label)) },
            trailingIcon =
            if (suggestions.isLoading) {
                { LoadingIndicator(modifier = Modifier.size(24.dp)) }
            } else {
                null
            },
            supportingText = { Text(stringResource(R.string.discover_tag_hint)) },
            keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, imeAction = ImeAction.Done),
            singleLine = true,
            shape = MaterialTheme.shapes.large,
            colors = raisedFieldColors(),
        )
        if (suggestions.error != null) {
            SectionError(error = suggestions.error, onRetry = onRetry)
        } else {
            TagFlow {
                suggestions.tags.forEach { tag -> Tag(text = tag, onClick = { onTagSelected(tag) }) }
            }
        }
    }
}

private const val COLLAPSED_GENRE_COUNT = 12
private const val FIRST_YEAR = 1970
private val FIELD_WIDTH = 480.dp
