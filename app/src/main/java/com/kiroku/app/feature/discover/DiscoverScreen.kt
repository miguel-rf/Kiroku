package com.kiroku.app.feature.discover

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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.kiroku.app.R
import com.kiroku.app.core.common.currentYear
import com.kiroku.app.core.designsystem.CoverCard
import com.kiroku.app.core.designsystem.CoverCardPlaceholder
import com.kiroku.app.core.designsystem.OfflineBanner
import com.kiroku.app.core.designsystem.ReconnectEffect
import com.kiroku.app.core.designsystem.SectionError
import com.kiroku.app.core.designsystem.WrappingRow
import com.kiroku.app.core.model.Genres
import com.kiroku.app.core.model.SeriesChart
import com.kiroku.app.core.model.SeriesSummary

class DiscoverActions(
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DiscoverScreen(
    state: DiscoverUiState,
    tagText: String,
    tagSuggestions: TagSuggestions,
    actions: DiscoverActions,
    modifier: Modifier = Modifier,
    listState: LazyListState = rememberLazyListState(),
) {
    ReconnectEffect(isOffline = state.isOffline, onReconnect = actions.onReconnected)

    Scaffold(
        modifier = modifier,
        topBar = {
            CenterAlignedTopAppBar(
                title = {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(stringResource(R.string.discover_title))
                        Text(
                            text = stringResource(R.string.unofficial_attribution),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
                actions = {
                    IconButton(onClick = actions.onRefresh) {
                        Icon(
                            imageVector = Icons.Outlined.Refresh,
                            contentDescription = stringResource(R.string.action_refresh),
                        )
                    }
                    IconButton(onClick = actions.onOpenSettings) {
                        Icon(
                            imageVector = Icons.Outlined.Settings,
                            contentDescription = stringResource(R.string.settings_title),
                        )
                    }
                },
            )
        },
    ) { contentPadding ->
        LazyColumn(
            modifier =
            Modifier
                .fillMaxSize()
                .padding(contentPadding)
                .consumeWindowInsets(contentPadding)
                .imePadding(),
            state = listState,
            contentPadding = PaddingValues(top = 8.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp),
        ) {
            if (state.isOffline) {
                item(key = "offline") { OfflineBanner(modifier = Modifier.padding(horizontal = 16.dp)) }
            }
            items(state.charts, key = { it.chart.name }) { chart ->
                ChartSection(state = chart, actions = actions)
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

@Composable
private fun ChartSection(
    state: ChartUiState,
    actions: DiscoverActions,
) {
    // Rows further down are loaded only once the user scrolls to them.
    LaunchedEffect(state.chart) { actions.onChartVisible(state.chart) }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SectionHeading(
                text = stringResource(state.chart.titleRes),
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = { actions.onChartOpened(state.chart) }) {
                Text(stringResource(R.string.discover_see_all))
            }
        }
        when {
            state.series.isNotEmpty() -> ChartRow(state.series, actions.onSeriesSelected)

            state.error != null -> {
                SectionError(
                    error = state.error,
                    onRetry = { actions.onChartVisible(state.chart) },
                    modifier = Modifier.padding(start = 16.dp, end = 8.dp),
                )
            }

            state.isLoading -> LoadingRow()
        }
    }
}

@Composable
private fun ChartRow(
    series: List<SeriesSummary>,
    onSeriesSelected: (Long) -> Unit,
) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        items(series, key = SeriesSummary::id) { item ->
            // Zero means "no votes yet", not a real score.
            val rating = item.rating?.takeIf { it > 0.0 }?.let { stringResource(R.string.rating_value, it) }
            CoverCard(
                title = item.title,
                coverUrl = item.cover?.thumbnailUrl ?: item.cover?.originalUrl,
                onClick = { onSeriesSelected(item.id) },
                supportingText =
                listOfNotNull(item.type, rating?.let { stringResource(R.string.rating_star, it) })
                    .joinToString(stringResource(R.string.metadata_separator)),
            )
        }
    }
}

@Composable
private fun LoadingRow() {
    val loadingDescription = stringResource(R.string.discover_loading)
    LazyRow(
        modifier = Modifier.clearAndSetSemantics { contentDescription = loadingDescription },
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        userScrollEnabled = false,
    ) {
        items(PLACEHOLDER_COUNT) { CoverCardPlaceholder() }
    }
}

@Composable
private fun GenreSection(
    includesAdult: Boolean,
    onGenreSelected: (String) -> Unit,
) {
    Column(
        modifier = Modifier.padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        SectionHeading(stringResource(R.string.discover_by_genre))
        WrappingRow(modifier = Modifier.fillMaxWidth(), verticalSpacing = 0.dp) {
            Genres.browsable(includesAdult).forEach { genre ->
                SuggestionChip(onClick = { onGenreSelected(genre) }, label = { Text(genre) })
            }
        }
    }
}

@Composable
private fun YearSection(onYearSelected: (Int) -> Unit) {
    val years = remember { (currentYear() downTo FIRST_YEAR).toList() }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        SectionHeading(
            text = stringResource(R.string.discover_by_year),
            modifier = Modifier.padding(horizontal = 16.dp),
        )
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(years, key = { it }) { year ->
                SuggestionChip(onClick = { onYearSelected(year) }, label = { Text(year.toString()) })
            }
        }
    }
}

@Composable
private fun TagSection(
    text: String,
    suggestions: TagSuggestions,
    onTextChanged: (String) -> Unit,
    onRetry: () -> Unit,
    onTagSelected: (String) -> Unit,
) {
    Column(
        modifier = Modifier.padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        SectionHeading(stringResource(R.string.discover_by_tag))
        OutlinedTextField(
            value = text,
            onValueChange = onTextChanged,
            modifier = Modifier.fillMaxWidth(),
            label = { Text(stringResource(R.string.discover_tag_label)) },
            supportingText = { Text(stringResource(R.string.discover_tag_hint)) },
            keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, imeAction = ImeAction.Done),
            singleLine = true,
        )
        when {
            suggestions.isLoading -> LinearProgressIndicator(modifier = Modifier.fillMaxWidth())

            suggestions.error != null -> {
                SectionError(error = suggestions.error, onRetry = onRetry)
            }

            else -> {
                WrappingRow(modifier = Modifier.fillMaxWidth(), verticalSpacing = 0.dp) {
                    suggestions.tags.forEach { tag ->
                        SuggestionChip(onClick = { onTagSelected(tag) }, label = { Text(tag) })
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionHeading(
    text: String,
    modifier: Modifier = Modifier,
) {
    Text(
        text = text,
        modifier = modifier.semantics { heading() },
        style = MaterialTheme.typography.titleMedium,
    )
}

private const val PLACEHOLDER_COUNT = 6
private const val FIRST_YEAR = 1970
