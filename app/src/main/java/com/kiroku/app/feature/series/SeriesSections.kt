package com.kiroku.app.feature.series

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ListItemShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import com.kiroku.app.R
import com.kiroku.app.core.common.SectionState
import com.kiroku.app.core.designsystem.CollapsibleSection
import com.kiroku.app.core.designsystem.CoverCardItem
import com.kiroku.app.core.designsystem.CoverRow
import com.kiroku.app.core.designsystem.DetailRow
import com.kiroku.app.core.designsystem.FactRow
import com.kiroku.app.core.designsystem.QuietText
import com.kiroku.app.core.designsystem.RowGroup
import com.kiroku.app.core.designsystem.Section
import com.kiroku.app.core.designsystem.SectionHeading
import com.kiroku.app.core.designsystem.SelfLoadingContent
import com.kiroku.app.core.designsystem.SideButton
import com.kiroku.app.core.designsystem.Tag
import com.kiroku.app.core.designsystem.TagFlow
import com.kiroku.app.core.designsystem.ValueRow
import com.kiroku.app.core.designsystem.raised
import com.kiroku.app.core.model.OfficialSource
import com.kiroku.app.core.model.Popularity
import com.kiroku.app.core.model.ScoreVotes

@Composable
internal fun InformationSection(content: SeriesDetailsUiModel) {
    Section(title = stringResource(R.string.series_information)) {
        RowGroup {
            content.status?.let { value ->
                row { shapes -> FactRow(stringResource(R.string.series_status), value, shapes) }
            }
            content.licensed?.let { value ->
                row { shapes -> ValueRow(stringResource(R.string.series_licensed), yesOrNo(value), shapes) }
            }
            content.completed?.let { value ->
                row { shapes -> ValueRow(stringResource(R.string.series_completed), yesOrNo(value), shapes) }
            }
            content.animeStart?.let { value ->
                row { shapes -> FactRow(stringResource(R.string.series_anime_start), value, shapes) }
            }
            content.animeEnd?.let { value ->
                row { shapes -> FactRow(stringResource(R.string.series_anime_end), value, shapes) }
            }
        }
    }
}

@Composable
private fun yesOrNo(value: Boolean): String = stringResource(if (value) R.string.series_yes else R.string.series_no)

@Composable
internal fun OfficialSourcesSection(
    state: SectionState<List<OfficialSource>>?,
    onLoad: () -> Unit,
    onOpenLink: (String) -> Unit,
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
                        row { shapes ->
                            DetailRow(
                                title = source.name,
                                shapes = shapes,
                                supportingText = source.url.toUri().host,
                                trailingIconRes = R.drawable.ic_open_in_new,
                                onClick = { onOpenLink(source.url) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun PopularitySection(popularity: Popularity) {
    Section(title = stringResource(R.string.series_popularity)) {
        RowGroup {
            popularity.monthRank?.let { rank ->
                row { shapes ->
                    ValueRow(
                        label = stringResource(R.string.series_rank_month),
                        value = rankText(rank, popularity.previousMonthRank),
                        shapes = shapes,
                    )
                }
            }
            listOf(
                R.string.series_list_reading to popularity.reading,
                R.string.series_list_wish to popularity.wished,
                R.string.series_list_complete to popularity.completed,
                R.string.series_list_unfinished to popularity.unfinished,
            ).forEach { (labelRes, count) ->
                if (count != null) row { shapes -> CountRow(labelRes, count, shapes) }
            }
        }
    }
}

@Composable
private fun rankText(
    rank: Int,
    previous: Int?,
): String = if (previous == null || previous == rank) {
    stringResource(R.string.series_rank_value, rank)
} else {
    stringResource(R.string.series_rank_changed, rank, previous)
}

@Composable
private fun CountRow(
    @StringRes labelRes: Int,
    count: Int,
    shapes: ListItemShapes,
) {
    ValueRow(
        label = stringResource(labelRes),
        value = stringResource(R.string.count_value, count),
        shapes = shapes,
    )
}

/** Leads to the lists that have a screen of their own. */
@Composable
internal fun MoreSection(
    onHistoryOpened: () -> Unit,
    onReviewsOpened: () -> Unit,
    onCommentsOpened: () -> Unit,
) {
    Section(title = stringResource(R.string.series_more)) {
        RowGroup {
            row { shapes ->
                DetailRow(
                    title = stringResource(R.string.series_history),
                    shapes = shapes,
                    supportingText = stringResource(R.string.series_history_description),
                    leadingIconRes = R.drawable.ic_history,
                    onClick = onHistoryOpened,
                )
            }
            row { shapes ->
                DetailRow(
                    title = stringResource(R.string.series_reviews),
                    shapes = shapes,
                    supportingText = stringResource(R.string.series_reviews_description),
                    leadingIconRes = R.drawable.ic_rate_review,
                    onClick = onReviewsOpened,
                )
            }
            row { shapes ->
                DetailRow(
                    title = stringResource(R.string.series_comments),
                    shapes = shapes,
                    supportingText = stringResource(R.string.series_comments_description),
                    leadingIconRes = R.drawable.ic_forum,
                    onClick = onCommentsOpened,
                )
            }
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
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.raised,
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        scores.forEach { score -> ScoreBar(score, share = score.votes / mostVotes.toFloat()) }
                    }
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
                .height(12.dp)
                .background(color = MaterialTheme.colorScheme.secondaryContainer, shape = CircleShape),
        ) {
            Box(
                modifier =
                Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(share)
                    .background(color = MaterialTheme.colorScheme.primary, shape = CircleShape),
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
                row { shapes ->
                    DetailRow(
                        title = series.title,
                        shapes = shapes,
                        supportingText = series.relation,
                        onClick = { onSeriesSelected(series.id) },
                    )
                }
            }
        }
    }
}

@Composable
internal fun RecommendationsSection(
    recommendations: List<RecommendedSeriesUiModel>,
    sidePadding: Dp,
    onSeriesSelected: (Long) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SectionHeading(
            text = stringResource(R.string.series_recommendations),
            modifier = Modifier.padding(horizontal = sidePadding),
        )
        CoverRow(
            items = recommendations.map { CoverCardItem(id = it.id, title = it.title, coverUrl = it.coverUrl) },
            onSelected = onSeriesSelected,
            sidePadding = sidePadding,
        )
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
        TagFlow {
            shown.forEach { category ->
                Tag(
                    text = category,
                    containerColor = MaterialTheme.colorScheme.raised,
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
    ) { shown ->
        RowGroup {
            shown.forEach { title -> row { shapes -> DetailRow(title = title, shapes = shapes) } }
        }
    }
}

internal fun LazyListScope.contributorSections(
    content: SeriesDetailsUiModel,
    sidePadding: Dp,
    onAuthorSelected: (PersonUiModel) -> Unit,
) {
    fun people(
        key: String,
        @StringRes titleRes: Int,
        people: List<PersonUiModel>,
    ) {
        if (people.isNotEmpty()) {
            part(key, sidePadding) { PeopleSection(stringResource(titleRes), people, onAuthorSelected) }
        }
    }

    // Many series are written and drawn by the same person. One heading then
    // says more than the same name under two.
    if (content.authors == content.artists) {
        people("authors", R.string.series_authors_and_artists, content.authors)
    } else {
        people("authors", R.string.series_authors, content.authors)
        people("artists", R.string.series_artists, content.artists)
    }
    people("contributors", R.string.series_contributors, content.otherContributors)
}

@Composable
private fun PeopleSection(
    title: String,
    people: List<PersonUiModel>,
    onAuthorSelected: (PersonUiModel) -> Unit,
) {
    Section(title = title) {
        TagFlow {
            people.forEach { person ->
                val open = { onAuthorSelected(person) }
                Tag(text = person.name, onClick = open.takeIf { person.id != null })
            }
        }
    }
}

@Composable
internal fun PublishersSection(
    publishers: List<SeriesPublisherUiModel>,
    onPublisherSelected: (SeriesPublisherUiModel) -> Unit,
) {
    Section(title = stringResource(R.string.series_publishers)) {
        RowGroup {
            publishers.forEach { publisher ->
                row { shapes ->
                    val open = { onPublisherSelected(publisher) }
                    DetailRow(
                        title = publisher.name,
                        shapes = shapes,
                        supportingText =
                        listOfNotNull(publisher.type, publisher.notes)
                            .joinToString(stringResource(R.string.metadata_separator)),
                        onClick = open.takeIf { publisher.id != null },
                    )
                }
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
        TagFlow {
            magazines.forEach { magazine -> Tag(text = magazine, onClick = { onMagazineSelected(magazine) }) }
        }
    }
}

/** Credits MangaUpdates, as its acceptable use policy requires, and links to the source page. */
@Composable
internal fun SourceSection(
    webUrl: String?,
    onOpenLink: (String) -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        QuietText(stringResource(R.string.series_data_credit))
        if (webUrl != null) {
            SideButton(
                text = stringResource(R.string.action_open_in_browser),
                iconRes = R.drawable.ic_open_in_new,
                onClick = { onOpenLink(webUrl) },
            )
        }
    }
}

private const val COLLAPSED_CATEGORY_COUNT = 12
private const val COLLAPSED_TITLE_COUNT = 5
private const val COLLAPSED_RELATED_COUNT = 5
