package com.kiroku.app.feature.series

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kiroku.app.R
import com.kiroku.app.core.designsystem.ErrorPane
import com.kiroku.app.core.designsystem.InlineErrorBanner
import com.kiroku.app.core.designsystem.LoadingPane
import com.kiroku.app.core.designsystem.MessagePane
import com.kiroku.app.core.designsystem.OfflineBanner
import com.kiroku.app.core.designsystem.SeriesCover
import com.kiroku.app.core.designsystem.Tag
import com.kiroku.app.core.designsystem.WrappingRow

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SeriesScreen(
    state: SeriesUiState,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    showBackButton: Boolean,
    modifier: Modifier = Modifier,
) {
    val uriHandler = LocalUriHandler.current
    val webUrl = state.content?.webUrl
    Scaffold(
        modifier = modifier,
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text(stringResource(R.string.series_details_title)) },
                navigationIcon = {
                    if (showBackButton) {
                        IconButton(onClick = onBack) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                                contentDescription = stringResource(R.string.action_back),
                            )
                        }
                    }
                },
                actions = {
                    if (webUrl != null) {
                        IconButton(
                            onClick = {
                                // A device without a browser must not crash the app.
                                runCatching { uriHandler.openUri(webUrl) }
                            },
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.OpenInNew,
                                contentDescription = stringResource(R.string.action_open_in_browser),
                            )
                        }
                    }
                    IconButton(
                        onClick = onRefresh,
                        enabled = !state.isRefreshing,
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Refresh,
                            contentDescription = stringResource(R.string.action_refresh),
                        )
                    }
                },
            )
        },
    ) { contentPadding ->
        when {
            state.content != null -> {
                SeriesContent(
                    state = state,
                    content = state.content,
                    onRefresh = onRefresh,
                    contentPadding = contentPadding,
                    modifier = Modifier.fillMaxSize(),
                )
            }

            state.error != null -> {
                ErrorPane(
                    error = state.error,
                    onRetry = onRefresh,
                    modifier = Modifier.fillMaxSize().padding(contentPadding),
                )
            }

            else -> {
                LoadingPane(
                    messageRes = R.string.series_loading,
                    modifier = Modifier.fillMaxSize().padding(contentPadding),
                )
            }
        }
    }
}

@Composable
fun SeriesSelectionPrompt(modifier: Modifier = Modifier) {
    MessagePane(
        icon = Icons.AutoMirrored.Outlined.MenuBook,
        titleRes = R.string.series_select_prompt,
        modifier = modifier,
    )
}

@Composable
private fun SeriesContent(
    state: SeriesUiState,
    content: SeriesDetailsUiModel,
    onRefresh: () -> Unit,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
) {
    var categoriesExpanded by rememberSaveable(content.id) { mutableStateOf(false) }
    val layoutDirection = LocalLayoutDirection.current
    Box(modifier = modifier) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding =
            PaddingValues(
                start = contentPadding.calculateStartPadding(layoutDirection) + 20.dp,
                top = contentPadding.calculateTopPadding() + 12.dp,
                end = contentPadding.calculateEndPadding(layoutDirection) + 20.dp,
                bottom = contentPadding.calculateBottomPadding() + 32.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            if (state.isOffline) {
                item(key = "offline") { OfflineBanner() }
            }
            if (!content.isFullDetailCached) {
                item(key = "cached-summary") { CachedSummaryBanner() }
            }
            state.error?.let { error ->
                item(key = "error") {
                    InlineErrorBanner(error = error, onAction = onRefresh)
                }
            }
            item(key = "header") { SeriesHeader(content) }

            content.description?.let { description ->
                item(key = "description") {
                    SeriesSection(title = stringResource(R.string.series_description)) {
                        ExpandableText(text = description, seriesId = content.id)
                    }
                }
            }
            if (content.hasInformation) {
                item(key = "information") { InformationSection(content) }
            }
            if (content.alternativeTitles.isNotEmpty()) {
                item(key = "alternative-titles") {
                    SeriesSection(title = stringResource(R.string.series_alternative_titles)) {
                        BulletList(content.alternativeTitles)
                    }
                }
            }
            if (content.categories.isNotEmpty()) {
                item(key = "categories") {
                    CategoriesSection(
                        categories = content.categories,
                        expanded = categoriesExpanded,
                        onToggleExpanded = { categoriesExpanded = !categoriesExpanded },
                    )
                }
            }
            if (content.authors.isNotEmpty()) {
                item(key = "authors") {
                    TagSection(
                        title = stringResource(R.string.series_authors),
                        values = content.authors,
                    )
                }
            }
            if (content.artists.isNotEmpty()) {
                item(key = "artists") {
                    TagSection(
                        title = stringResource(R.string.series_artists),
                        values = content.artists,
                    )
                }
            }
            if (content.otherContributors.isNotEmpty()) {
                item(key = "contributors") {
                    TagSection(
                        title = stringResource(R.string.series_contributors),
                        values = content.otherContributors,
                    )
                }
            }
            if (content.publishers.isNotEmpty()) {
                item(key = "publishers") { PublishersSection(content.publishers) }
            }
        }

        // Pinned under the app bar so a background refresh never shifts the
        // content the user is reading.
        if (state.isRefreshing) {
            LinearProgressIndicator(
                modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(top = contentPadding.calculateTopPadding())
                    .align(Alignment.TopCenter)
                    .semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
    }
}

@Composable
private fun CachedSummaryBanner() {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors =
        CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.tertiaryContainer,
            contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
        ),
    ) {
        Text(
            text = stringResource(R.string.cached_summary_banner),
            modifier = Modifier.padding(16.dp),
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}

@Composable
private fun SeriesHeader(content: SeriesDetailsUiModel) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        SeriesCover(
            url = content.coverUrl,
            contentDescription = stringResource(R.string.series_cover, content.title),
            modifier =
            Modifier
                .shadow(elevation = 6.dp, shape = MaterialTheme.shapes.large)
                .size(width = 200.dp, height = 290.dp),
            shape = MaterialTheme.shapes.large,
            missingCover = {
                Column(
                    modifier = Modifier.padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.MenuBook,
                        contentDescription = null,
                        modifier = Modifier.size(48.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = stringResource(R.string.series_no_cover),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                }
            },
        )
        Spacer(Modifier.height(20.dp))
        Text(
            modifier = Modifier.semantics { heading() },
            text = content.title,
            style = MaterialTheme.typography.headlineMedium,
            textAlign = TextAlign.Center,
        )
        if (content.genres.isNotEmpty()) {
            Spacer(Modifier.height(12.dp))
            WrappingRow(
                modifier = Modifier.fillMaxWidth(),
                centerRows = true,
            ) {
                content.genres.forEach { genre -> Tag(genre) }
            }
        }
    }
}

@Composable
private fun InformationSection(content: SeriesDetailsUiModel) {
    SeriesSection(title = stringResource(R.string.series_information)) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surfaceContainerLow,
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                content.type?.let {
                    LabelValue(stringResource(R.string.series_type), it)
                }
                content.year?.let {
                    LabelValue(stringResource(R.string.series_year), it)
                }
                content.status?.let {
                    LabelValue(stringResource(R.string.series_status), it)
                }
                content.latestChapter?.let {
                    LabelValue(
                        stringResource(R.string.series_latest_chapter),
                        it.toString(),
                    )
                }
                if (content.rating != null) {
                    LabelValue(
                        label = stringResource(R.string.series_rating),
                        value =
                        if (content.ratingVotes != null) {
                            pluralStringResource(
                                R.plurals.series_rating_value,
                                content.ratingVotes,
                                content.rating,
                                content.ratingVotes,
                            )
                        } else {
                            stringResource(R.string.series_rating_only, content.rating)
                        },
                    )
                }
                content.licensed?.let {
                    LabelValue(
                        stringResource(R.string.series_licensed),
                        stringResource(if (it) R.string.series_yes else R.string.series_no),
                    )
                }
                content.completed?.let {
                    LabelValue(
                        stringResource(R.string.series_completed),
                        stringResource(if (it) R.string.series_yes else R.string.series_no),
                    )
                }
            }
        }
    }
}

@Composable
private fun CategoriesSection(
    categories: List<String>,
    expanded: Boolean,
    onToggleExpanded: () -> Unit,
) {
    SeriesSection(title = stringResource(R.string.series_categories)) {
        val shown = if (expanded) categories else categories.take(COLLAPSED_CATEGORY_COUNT)
        BulletList(shown)
        if (categories.size > COLLAPSED_CATEGORY_COUNT) {
            TextButton(onClick = onToggleExpanded) {
                Text(
                    if (expanded) {
                        stringResource(R.string.series_categories_expanded)
                    } else {
                        pluralStringResource(
                            R.plurals.series_categories_collapsed,
                            categories.size,
                            categories.size,
                        )
                    },
                )
            }
        }
    }
}

@Composable
private fun PublishersSection(publishers: List<SeriesPublisherUiModel>) {
    SeriesSection(title = stringResource(R.string.series_publishers)) {
        publishers.forEach { publisher ->
            Column {
                Text(
                    text =
                    stringResource(
                        R.string.series_publisher_value,
                        publisher.name,
                        publisher.type,
                    ),
                    style = MaterialTheme.typography.bodyLarge,
                )
                publisher.notes?.let {
                    Text(
                        text = it,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun SeriesSection(
    title: String,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            modifier = Modifier.semantics { heading() },
            text = title,
            style = MaterialTheme.typography.titleMedium,
        )
        content()
    }
}

@Composable
private fun TagSection(
    title: String,
    values: List<String>,
) {
    SeriesSection(title = title) {
        WrappingRow(modifier = Modifier.fillMaxWidth()) {
            values.forEach { value -> Tag(value) }
        }
    }
}

/**
 * Long descriptions start collapsed so the facts below stay reachable. The
 * toggle only appears when the collapsed text is actually truncated.
 */
@Composable
private fun ExpandableText(
    text: String,
    seriesId: Long,
) {
    var expanded by rememberSaveable(seriesId) { mutableStateOf(false) }
    var isTruncated by remember(text) { mutableStateOf(false) }
    Text(
        text = text,
        style = MaterialTheme.typography.bodyLarge,
        maxLines = if (expanded) Int.MAX_VALUE else COLLAPSED_DESCRIPTION_LINES,
        overflow = TextOverflow.Ellipsis,
        onTextLayout = { layoutResult ->
            // While expanded nothing overflows; keep the last collapsed answer
            // so the "show less" action stays available.
            if (!expanded) isTruncated = layoutResult.hasVisualOverflow
        },
    )
    if (isTruncated) {
        TextButton(onClick = { expanded = !expanded }) {
            Text(
                stringResource(
                    if (expanded) {
                        R.string.series_description_collapse
                    } else {
                        R.string.series_description_expand
                    },
                ),
            )
        }
    }
}

@Composable
private fun BulletList(values: List<String>) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        values.forEach { value ->
            Row(verticalAlignment = Alignment.Top) {
                Box(
                    modifier =
                    Modifier
                        .padding(top = 8.dp)
                        .size(5.dp)
                        .clip(MaterialTheme.shapes.extraSmall)
                        .background(MaterialTheme.colorScheme.primary),
                )
                Spacer(Modifier.width(12.dp))
                Text(
                    text = value,
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.bodyLarge,
                )
            }
        }
    }
}

@Composable
private fun LabelValue(
    label: String,
    value: String,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Text(
            text = label,
            modifier = Modifier.weight(0.4f),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = value,
            modifier = Modifier.weight(0.6f),
            style = MaterialTheme.typography.bodyLarge,
        )
    }
}

private const val COLLAPSED_CATEGORY_COUNT = 12
private const val COLLAPSED_DESCRIPTION_LINES = 8
