package com.kiroku.app.feature.series

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.RateReview
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import com.kiroku.app.R
import com.kiroku.app.core.common.SectionState
import com.kiroku.app.core.designsystem.CollapsibleSection
import com.kiroku.app.core.designsystem.CoverCard
import com.kiroku.app.core.designsystem.DetailRow
import com.kiroku.app.core.designsystem.QuietText
import com.kiroku.app.core.designsystem.RowGroup
import com.kiroku.app.core.designsystem.Section
import com.kiroku.app.core.designsystem.SelfLoadingContent
import com.kiroku.app.core.designsystem.Tag
import com.kiroku.app.core.designsystem.WrappingRow
import com.kiroku.app.core.model.OfficialSource
import com.kiroku.app.core.model.Popularity
import com.kiroku.app.core.model.ScoreVotes

@Composable
internal fun InformationSection(content: SeriesDetailsUiModel) {
    Section(title = stringResource(R.string.series_information)) {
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
    Section(title = stringResource(R.string.series_official_sources)) {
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
    Section(title = stringResource(R.string.series_popularity)) {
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

/** Leads to the lists that have a screen of their own. */
@Composable
internal fun MoreSection(
    onHistoryOpened: () -> Unit,
    onReviewsOpened: () -> Unit,
) {
    Section(title = stringResource(R.string.series_more)) {
        RowGroup {
            DetailRow(
                title = stringResource(R.string.series_history),
                supportingText = stringResource(R.string.series_history_description),
                leadingIcon = Icons.Outlined.History,
                onClick = onHistoryOpened,
            )
            DetailRow(
                title = stringResource(R.string.series_reviews),
                supportingText = stringResource(R.string.series_reviews_description),
                leadingIcon = Icons.Outlined.RateReview,
                onClick = onReviewsOpened,
            )
        }
    }
}

@Composable
internal fun ScoreVotesSection(
    state: SectionState<List<ScoreVotes>>?,
    onLoad: () -> Unit,
) {
    Section(title = stringResource(R.string.series_score_votes)) {
        SelfLoadingContent(
            state = state,
            loadingRes = R.string.series_score_votes_loading,
            onLoad = onLoad,
        ) { scores ->
            val mostVotes = scores.maxOfOrNull { it.votes } ?: 0
            if (mostVotes == 0) {
                QuietText(stringResource(R.string.series_score_votes_empty))
            } else {
                FactGroup {
                    scores.forEach { score -> ScoreBar(score, share = score.votes / mostVotes.toFloat()) }
                }
            }
        }
    }
}

/** One score with a bar as long as its [share] of the most frequent score. Screen readers get one sentence. */
@Composable
private fun ScoreBar(
    score: ScoreVotes,
    share: Float,
) {
    val spokenText = pluralStringResource(R.plurals.score_votes_spoken, score.votes, score.score, score.votes)
    Row(
        modifier = Modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = spokenText },
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = score.score.toString(),
            modifier = Modifier.widthIn(min = 24.dp),
            style = MaterialTheme.typography.labelLarge,
        )
        Box(
            modifier =
            Modifier
                .weight(1f)
                .height(8.dp)
                .clip(MaterialTheme.shapes.small)
                .background(MaterialTheme.colorScheme.surfaceContainerHighest),
        ) {
            Box(
                modifier =
                Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(share)
                    .background(MaterialTheme.colorScheme.primary),
            )
        }
        Text(
            text = stringResource(R.string.count_value, score.votes),
            modifier = Modifier.widthIn(min = 48.dp),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.End,
        )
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
    Section(title = stringResource(R.string.series_recommendations)) {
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

internal fun LazyListScope.contributorSections(
    content: SeriesDetailsUiModel,
    onAuthorSelected: (id: Long, name: String) -> Unit,
) {
    // Many series are written and drawn by the same person. One heading then
    // says more than the same name under two.
    if (content.authors.isNotEmpty() && content.authors == content.artists) {
        item(key = "authors") {
            PeopleSection(
                title = stringResource(R.string.series_authors_and_artists),
                people = content.authors,
                onAuthorSelected = onAuthorSelected,
            )
        }
    } else {
        if (content.authors.isNotEmpty()) {
            item(key = "authors") {
                PeopleSection(
                    title = stringResource(R.string.series_authors),
                    people = content.authors,
                    onAuthorSelected = onAuthorSelected,
                )
            }
        }
        if (content.artists.isNotEmpty()) {
            item(key = "artists") {
                PeopleSection(
                    title = stringResource(R.string.series_artists),
                    people = content.artists,
                    onAuthorSelected = onAuthorSelected,
                )
            }
        }
    }
    if (content.otherContributors.isNotEmpty()) {
        item(key = "contributors") {
            PeopleSection(
                title = stringResource(R.string.series_contributors),
                people = content.otherContributors,
                onAuthorSelected = onAuthorSelected,
            )
        }
    }
}

@Composable
internal fun PublishersSection(
    publishers: List<SeriesPublisherUiModel>,
    onPublisherSelected: (id: Long, name: String) -> Unit,
) {
    Section(title = stringResource(R.string.series_publishers)) {
        RowGroup {
            publishers.forEach { publisher ->
                DetailRow(
                    title = publisher.name,
                    supportingText =
                    listOfNotNull(publisher.type, publisher.notes)
                        .joinToString(stringResource(R.string.metadata_separator)),
                    onClick = publisher.id?.let { id -> { onPublisherSelected(id, publisher.name) } },
                )
            }
        }
    }
}

@Composable
internal fun MagazinesSection(
    magazines: List<String>,
    onMagazineSelected: (String) -> Unit,
) {
    Section(title = stringResource(R.string.series_magazines)) {
        WrappingRow(modifier = Modifier.fillMaxWidth()) {
            magazines.forEach { magazine -> Tag(text = magazine, onClick = { onMagazineSelected(magazine) }) }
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

@Composable
private fun PeopleSection(
    title: String,
    people: List<PersonUiModel>,
    onAuthorSelected: (id: Long, name: String) -> Unit,
) {
    Section(title = title) {
        WrappingRow(modifier = Modifier.fillMaxWidth()) {
            people.forEach { person ->
                Tag(
                    text = person.name,
                    onClick = person.id?.let { id -> { onAuthorSelected(id, person.name) } },
                )
            }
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
