package com.kiroku.app.feature.series

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kiroku.app.R
import com.kiroku.app.core.common.UiError
import com.kiroku.app.core.designsystem.ErrorPane
import com.kiroku.app.core.designsystem.InlineErrorBanner
import com.kiroku.app.core.designsystem.LoadingPane
import com.kiroku.app.core.designsystem.MessagePane
import com.kiroku.app.core.designsystem.OfflineBanner
import com.kiroku.app.core.designsystem.ReconnectEffect
import com.kiroku.app.core.designsystem.SeriesCover
import com.kiroku.app.core.designsystem.Tag
import com.kiroku.app.core.designsystem.WrappingRow
import com.kiroku.app.core.model.ContentRestriction

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SeriesScreen(
    state: SeriesUiState,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    showBackButton: Boolean,
    modifier: Modifier = Modifier,
    onOpenSettings: () -> Unit = {},
) {
    val uriHandler = LocalUriHandler.current
    // A device without a browser must not crash the app.
    val openOnWeb: (String) -> Unit = { url -> runCatching { uriHandler.openUri(url) } }
    // A title that may not be shown must not leak through the app bar either.
    val visibleContent = state.content?.takeIf { state.restriction == null }
    val webUrl = visibleContent?.webUrl
    val listState = rememberLazyListState()
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()
    val isTitleScrolledAway by remember(listState) {
        derivedStateOf { listState.isPastSeriesTitle() }
    }

    ReconnectEffect(isOffline = state.isOffline) {
        if (state.error != null) onRefresh()
    }

    Scaffold(
        modifier = modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            CenterAlignedTopAppBar(
                title = {
                    Text(
                        text =
                        if (visibleContent != null && isTitleScrolledAway) {
                            visibleContent.title
                        } else {
                            stringResource(R.string.series_details_title)
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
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
                        IconButton(onClick = { openOnWeb(webUrl) }) {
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
                scrollBehavior = scrollBehavior,
            )
        },
    ) { contentPadding ->
        when {
            state.restriction != null -> {
                RestrictedTitlePane(
                    restriction = state.restriction,
                    onOpenSettings = onOpenSettings,
                    modifier = Modifier.fillMaxSize().padding(contentPadding),
                )
            }

            visibleContent != null -> {
                SeriesContent(
                    state = state,
                    content = visibleContent,
                    listState = listState,
                    onRefresh = onRefresh,
                    onOpenOnWeb = openOnWeb,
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
private fun RestrictedTitlePane(
    restriction: ContentRestriction,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    when (restriction) {
        ContentRestriction.ADULT_HIDDEN -> {
            MessagePane(
                icon = Icons.Outlined.VisibilityOff,
                titleRes = R.string.series_adult_hidden_title,
                modifier = modifier,
                messageRes = R.string.series_adult_hidden_message,
                action = {
                    OutlinedButton(onClick = onOpenSettings) {
                        Text(stringResource(R.string.action_open_settings))
                    }
                },
            )
        }

        ContentRestriction.BLOCKED -> {
            MessagePane(
                icon = Icons.Outlined.Block,
                titleRes = R.string.series_blocked_title,
                modifier = modifier,
                messageRes = R.string.series_blocked_message,
            )
        }
    }
}

@Composable
private fun SeriesContent(
    state: SeriesUiState,
    content: SeriesDetailsUiModel,
    listState: LazyListState,
    onRefresh: () -> Unit,
    onOpenOnWeb: (String) -> Unit,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
) {
    val layoutDirection = LocalLayoutDirection.current
    val failedWhileOffline = state.isOffline && state.error == UiError.OFFLINE
    BoxWithConstraints(modifier = modifier) {
        val useWideHeader = maxWidth >= WIDE_HEADER_MIN_WIDTH
        // Long lines are hard to read, so large windows get wider margins.
        val sidePadding = ((maxWidth - MAX_CONTENT_WIDTH) / 2).coerceAtLeast(MIN_SIDE_PADDING)
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            state = listState,
            contentPadding =
            PaddingValues(
                start = contentPadding.calculateStartPadding(layoutDirection) + sidePadding,
                top = contentPadding.calculateTopPadding() + 12.dp,
                end = contentPadding.calculateEndPadding(layoutDirection) + sidePadding,
                bottom = contentPadding.calculateBottomPadding() + 32.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            if (state.isOffline) {
                item(key = OFFLINE_KEY) {
                    OfflineBanner(onRetry = if (failedWhileOffline) onRefresh else null)
                }
            }
            if (state.error != null && !failedWhileOffline) {
                item(key = ERROR_KEY) {
                    InlineErrorBanner(error = state.error, onAction = onRefresh)
                }
            }
            // Shown only once loading the rest has failed. While it is still
            // loading, the banner would disappear again and make the page jump.
            if (state.error != null && !content.isFullDetailCached) {
                item(key = CACHED_SUMMARY_KEY) { CachedSummaryBanner() }
            }

            if (useWideHeader) {
                item(key = WIDE_HEADER_KEY) { WideHeader(content) }
            } else {
                compactHeader(content)
            }

            content.description?.let { description ->
                item(key = "description") {
                    SeriesSection(title = stringResource(R.string.series_description)) {
                        ExpandableText(text = description)
                    }
                }
            }
            if (content.hasInformation) {
                item(key = "information") { InformationSection(content) }
            }
            contributorSections(content)
            if (content.publishers.isNotEmpty()) {
                item(key = "publishers") { PublishersSection(content.publishers) }
            }
            if (content.categories.isNotEmpty()) {
                item(key = "categories") {
                    CollapsibleSection(
                        title = stringResource(R.string.series_categories),
                        values = content.categories,
                        collapsedCount = COLLAPSED_CATEGORY_COUNT,
                    ) { shown ->
                        WrappingRow(modifier = Modifier.fillMaxWidth()) {
                            shown.forEach { category ->
                                Tag(
                                    text = category,
                                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
            if (content.alternativeTitles.isNotEmpty()) {
                item(key = "alternative-titles") {
                    CollapsibleSection(
                        title = stringResource(R.string.series_alternative_titles),
                        values = content.alternativeTitles,
                        collapsedCount = COLLAPSED_TITLE_COUNT,
                    ) { shown -> BulletList(shown) }
                }
            }
            item(key = "source") {
                SourceSection(
                    title = content.title,
                    webUrl = content.webUrl,
                    onOpenOnWeb = onOpenOnWeb,
                )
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

// Separate items, so the app bar can take over the title as soon as the title
// itself has scrolled away rather than after the whole header has.
private fun LazyListScope.compactHeader(content: SeriesDetailsUiModel) {
    item(key = COVER_KEY) {
        Box(
            modifier = Modifier.fillMaxWidth(),
            contentAlignment = Alignment.Center,
        ) {
            HeaderCover(content)
        }
    }
    item(key = TITLE_KEY) { SeriesTitle(content, textAlign = TextAlign.Center) }
    if (content.hasStats) {
        item(key = "stats") { SeriesStats(content) }
    }
    if (content.genres.isNotEmpty()) {
        item(key = "genres") { GenreTags(content.genres, centered = true) }
    }
}

@Composable
private fun WideHeader(content: SeriesDetailsUiModel) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(24.dp),
    ) {
        HeaderCover(content)
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            SeriesTitle(content, textAlign = TextAlign.Start)
            if (content.hasStats) SeriesStats(content)
            if (content.genres.isNotEmpty()) GenreTags(content.genres, centered = false)
        }
    }
}

@Composable
private fun HeaderCover(content: SeriesDetailsUiModel) {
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
}

@Composable
private fun SeriesTitle(
    content: SeriesDetailsUiModel,
    textAlign: TextAlign,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            text = content.title,
            modifier = Modifier.fillMaxWidth().semantics { heading() },
            style = MaterialTheme.typography.headlineMedium,
            textAlign = textAlign,
        )
        val metadata = listOfNotNull(content.type, content.year)
        if (metadata.isNotEmpty()) {
            Text(
                text = metadata.joinToString(stringResource(R.string.metadata_separator)),
                modifier = Modifier.fillMaxWidth(),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = textAlign,
            )
        }
    }
}

@Composable
private fun SeriesStats(content: SeriesDetailsUiModel) {
    Row(
        // Both tiles take the height of the taller one, whichever wraps.
        modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (content.rating != null) {
            RatingTile(
                rating = content.rating,
                votes = content.ratingVotes,
                modifier = Modifier.weight(1f).fillMaxHeight(),
            )
        }
        if (content.latestChapter != null) {
            StatTile(
                value = content.latestChapter.toString(),
                label = stringResource(R.string.series_latest_chapter),
                spokenText = stringResource(R.string.latest_chapter_value, content.latestChapter),
                modifier = Modifier.weight(1f).fillMaxHeight(),
            )
        }
    }
}

@Composable
private fun RatingTile(
    rating: Double,
    votes: Int?,
    modifier: Modifier = Modifier,
) {
    StatTile(
        value = stringResource(R.string.rating_value_detailed, rating),
        label =
        if (votes != null) {
            pluralStringResource(R.plurals.rating_votes, votes, votes)
        } else {
            stringResource(R.string.series_rating)
        },
        spokenText =
        if (votes != null) {
            pluralStringResource(R.plurals.rating_spoken_with_votes, votes, rating, votes)
        } else {
            stringResource(R.string.rating_spoken, rating)
        },
        modifier = modifier,
        icon = Icons.Filled.Star,
    )
}

/** One headline number. Screen readers get [spokenText] instead of loose fragments. */
@Composable
private fun StatTile(
    value: String,
    label: String,
    spokenText: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
) {
    Surface(
        modifier = modifier.clearAndSetSemantics { contentDescription = spokenText },
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (icon != null) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp),
                        tint = MaterialTheme.colorScheme.tertiary,
                    )
                }
                Text(text = value, style = MaterialTheme.typography.titleLarge)
            }
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun GenreTags(
    genres: List<String>,
    centered: Boolean,
) {
    WrappingRow(
        modifier = Modifier.fillMaxWidth(),
        centerRows = centered,
    ) {
        genres.forEach { genre -> Tag(genre) }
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
                content.status?.let {
                    LabelValue(stringResource(R.string.series_status), it)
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

private fun LazyListScope.contributorSections(content: SeriesDetailsUiModel) {
    // Many series are written and drawn by the same person. One heading then
    // says more than the same name under two.
    if (content.authors.isNotEmpty() && content.authors == content.artists) {
        item(key = "authors") {
            TagSection(
                title = stringResource(R.string.series_authors_and_artists),
                values = content.authors,
            )
        }
    } else {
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
    }
    if (content.otherContributors.isNotEmpty()) {
        item(key = "contributors") {
            TagSection(
                title = stringResource(R.string.series_contributors),
                values = content.otherContributors,
            )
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

/** Credits MangaUpdates, as its acceptable use policy requires, and links to the source page. */
@Composable
private fun SourceSection(
    title: String,
    webUrl: String?,
    onOpenOnWeb: (String) -> Unit,
) {
    val context = LocalContext.current
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        HorizontalDivider()
        Text(
            text = stringResource(R.string.series_data_credit),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        if (webUrl != null) {
            WrappingRow(
                modifier = Modifier.fillMaxWidth(),
                centerRows = true,
            ) {
                IconTextButton(
                    icon = Icons.AutoMirrored.Outlined.OpenInNew,
                    text = stringResource(R.string.action_open_in_browser),
                    onClick = { onOpenOnWeb(webUrl) },
                )
                IconTextButton(
                    icon = Icons.Outlined.Share,
                    text = stringResource(R.string.action_share),
                    onClick = { context.shareSeries(title, webUrl) },
                )
            }
        }
    }
}

@Composable
private fun IconTextButton(
    icon: ImageVector,
    text: String,
    onClick: () -> Unit,
) {
    OutlinedButton(onClick = onClick) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(ButtonDefaults.IconSize),
        )
        Spacer(Modifier.width(ButtonDefaults.IconSpacing))
        Text(text)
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

/** Shows the first [collapsedCount] values, with a button for the rest when there are more. */
@Composable
private fun CollapsibleSection(
    title: String,
    values: List<String>,
    collapsedCount: Int,
    content: @Composable (List<String>) -> Unit,
) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    SeriesSection(title = title) {
        content(if (expanded) values else values.take(collapsedCount))
        if (values.size > collapsedCount) {
            TextButton(onClick = { expanded = !expanded }) {
                Text(
                    if (expanded) {
                        stringResource(R.string.series_show_fewer)
                    } else {
                        stringResource(R.string.series_show_all, values.size)
                    },
                )
            }
        }
    }
}

/**
 * Long descriptions start collapsed so the facts below stay reachable. The
 * toggle only appears when the collapsed text is actually truncated.
 */
@Composable
private fun ExpandableText(text: String) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    var isTruncated by remember(text) { mutableStateOf(false) }
    Text(
        text = text,
        style = MaterialTheme.typography.bodyLarge,
        maxLines = if (expanded) Int.MAX_VALUE else COLLAPSED_DESCRIPTION_LINES,
        overflow = TextOverflow.Ellipsis,
        onTextLayout = { layoutResult ->
            // Expanded text never overflows, so only the collapsed layout says
            // whether a toggle is needed.
            if (!expanded) isTruncated = layoutResult.hasVisualOverflow
        },
    )
    // The expanded state outlives scrolling away and rotating, but the measured
    // answer does not. Expanded text therefore always offers a way back.
    if (expanded || isTruncated) {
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
        modifier = Modifier.fillMaxWidth().semantics(mergeDescendants = true) {},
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

/** Whether the first visible item comes after the one that holds the series title. */
private fun LazyListState.isPastSeriesTitle(): Boolean {
    val firstVisible = layoutInfo.visibleItemsInfo.firstOrNull { it.index == firstVisibleItemIndex }
    return firstVisible != null && firstVisible.key !in KEYS_THROUGH_TITLE
}

private fun Context.shareSeries(
    title: String,
    url: String,
) {
    val shareIntent =
        Intent(Intent.ACTION_SEND)
            .setType("text/plain")
            .putExtra(Intent.EXTRA_SUBJECT, title)
            .putExtra(Intent.EXTRA_TEXT, "$title\n$url")
    startActivity(Intent.createChooser(shareIntent, null))
}

private const val OFFLINE_KEY = "offline"
private const val ERROR_KEY = "error"
private const val CACHED_SUMMARY_KEY = "cached-summary"
private const val COVER_KEY = "cover"
private const val TITLE_KEY = "title"
private const val WIDE_HEADER_KEY = "wide-header"
private val KEYS_THROUGH_TITLE: Set<Any> =
    setOf(OFFLINE_KEY, ERROR_KEY, CACHED_SUMMARY_KEY, COVER_KEY, TITLE_KEY, WIDE_HEADER_KEY)

private const val COLLAPSED_CATEGORY_COUNT = 12
private const val COLLAPSED_TITLE_COUNT = 5
private const val COLLAPSED_DESCRIPTION_LINES = 8
private val MIN_SIDE_PADDING = 20.dp
private val MAX_CONTENT_WIDTH = 720.dp
private val WIDE_HEADER_MIN_WIDTH = 560.dp
