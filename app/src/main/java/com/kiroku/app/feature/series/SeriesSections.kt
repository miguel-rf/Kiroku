package com.kiroku.app.feature.series

import android.content.Context
import android.content.Intent
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import com.kiroku.app.R
import com.kiroku.app.core.common.SectionState
import com.kiroku.app.core.designsystem.CoverCard
import com.kiroku.app.core.designsystem.DetailRow
import com.kiroku.app.core.designsystem.RowGroup
import com.kiroku.app.core.designsystem.SectionError
import com.kiroku.app.core.designsystem.Tag
import com.kiroku.app.core.designsystem.WrappingRow
import com.kiroku.app.core.model.OfficialSource
import com.kiroku.app.core.model.Popularity

@Composable
internal fun InformationSection(content: SeriesDetailsUiModel) {
    SeriesSection(title = stringResource(R.string.series_information)) {
        FactGroup {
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
            content.animeStart?.let {
                LabelValue(stringResource(R.string.series_anime_start), it)
            }
            content.animeEnd?.let {
                LabelValue(stringResource(R.string.series_anime_end), it)
            }
        }
    }
}

@Composable
internal fun OfficialSourcesSection(
    state: SectionState<List<OfficialSource>>?,
    onLoad: () -> Unit,
    onOpenOnWeb: (String) -> Unit,
) {
    SeriesSection(title = stringResource(R.string.series_official_sources)) {
        SelfLoadingContent(
            state = state,
            loadingRes = R.string.series_official_sources_loading,
            onLoad = onLoad,
        ) { sources ->
            if (sources.isEmpty()) {
                QuietText(stringResource(R.string.series_official_sources_empty))
            } else {
                RowGroup {
                    sources.forEach { source ->
                        DetailRow(
                            title = source.name,
                            supportingText = source.url.toUri().host,
                            trailingIcon = Icons.AutoMirrored.Outlined.OpenInNew,
                            onClick = { onOpenOnWeb(source.url) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun PopularitySection(popularity: Popularity) {
    SeriesSection(title = stringResource(R.string.series_popularity)) {
        FactGroup {
            popularity.monthRank?.let { rank ->
                val previous = popularity.previousMonthRank
                LabelValue(
                    stringResource(R.string.series_rank_month),
                    if (previous == null || previous == rank) {
                        stringResource(R.string.series_rank_value, rank)
                    } else {
                        stringResource(R.string.series_rank_changed, rank, previous)
                    },
                )
            }
            popularity.reading?.let {
                LabelValue(stringResource(R.string.series_list_reading), stringResource(R.string.count_value, it))
            }
            popularity.wished?.let {
                LabelValue(stringResource(R.string.series_list_wish), stringResource(R.string.count_value, it))
            }
            popularity.completed?.let {
                LabelValue(stringResource(R.string.series_list_complete), stringResource(R.string.count_value, it))
            }
            popularity.unfinished?.let {
                LabelValue(stringResource(R.string.series_list_unfinished), stringResource(R.string.count_value, it))
            }
        }
    }
}

@Composable
internal fun RelatedSeriesSection(
    related: List<RelatedSeriesUiModel>,
    onSeriesSelected: (Long) -> Unit,
) {
    CollapsibleSection(
        title = stringResource(R.string.series_related),
        values = related,
        collapsedCount = COLLAPSED_RELATED_COUNT,
    ) { shown ->
        RowGroup {
            shown.forEach { series ->
                DetailRow(
                    title = series.title,
                    supportingText = series.relation,
                    onClick = { onSeriesSelected(series.id) },
                )
            }
        }
    }
}

@Composable
internal fun RecommendationsSection(
    recommendations: List<RecommendedSeriesUiModel>,
    onSeriesSelected: (Long) -> Unit,
) {
    SeriesSection(title = stringResource(R.string.series_recommendations)) {
        LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            items(recommendations) { series ->
                CoverCard(
                    title = series.title,
                    coverUrl = series.coverUrl,
                    onClick = { onSeriesSelected(series.id) },
                )
            }
        }
    }
}

@Composable
internal fun CategoriesSection(
    categories: List<String>,
    onTagSelected: (String) -> Unit,
) {
    CollapsibleSection(
        title = stringResource(R.string.series_categories),
        values = categories,
        collapsedCount = COLLAPSED_CATEGORY_COUNT,
    ) { shown ->
        WrappingRow(modifier = Modifier.fillMaxWidth()) {
            shown.forEach { category ->
                Tag(
                    text = category,
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    onClick = { onTagSelected(category) },
                )
            }
        }
    }
}

@Composable
internal fun AlternativeTitlesSection(titles: List<String>) {
    CollapsibleSection(
        title = stringResource(R.string.series_alternative_titles),
        values = titles,
        collapsedCount = COLLAPSED_TITLE_COUNT,
    ) { shown -> BulletList(shown) }
}

internal fun LazyListScope.contributorSections(content: SeriesDetailsUiModel) {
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
internal fun PublishersSection(publishers: List<SeriesPublisherUiModel>) {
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
internal fun SourceSection(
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

/** Asks for its content when it comes into view, so a page that is only glanced at costs one request. */
@Composable
private fun <T> SelfLoadingContent(
    state: SectionState<T>?,
    @StringRes loadingRes: Int,
    onLoad: () -> Unit,
    content: @Composable (T) -> Unit,
) {
    LaunchedEffect(Unit) { onLoad() }
    when (state) {
        null, SectionState.Loading -> {
            val loadingDescription = stringResource(loadingRes)
            LinearProgressIndicator(
                modifier = Modifier.fillMaxWidth().semantics { contentDescription = loadingDescription },
            )
        }

        is SectionState.Failed -> SectionError(error = state.error, onRetry = onLoad)

        is SectionState.Loaded -> content(state.value)
    }
}

@Composable
private fun QuietText(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
internal fun SeriesSection(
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
private fun <T> CollapsibleSection(
    title: String,
    values: List<T>,
    collapsedCount: Int,
    content: @Composable (List<T>) -> Unit,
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
internal fun ExpandableText(text: String) {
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

/** A quiet surface around the facts of one section. */
@Composable
private fun FactGroup(content: @Composable ColumnScope.() -> Unit) {
    RowGroup {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            content = content,
        )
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

private const val COLLAPSED_CATEGORY_COUNT = 12
private const val COLLAPSED_TITLE_COUNT = 5
private const val COLLAPSED_RELATED_COUNT = 5
private const val COLLAPSED_DESCRIPTION_LINES = 8
