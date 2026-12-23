package com.kiroku.app.feature.series

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.kiroku.app.R
import com.kiroku.app.core.designsystem.SeriesCover
import com.kiroku.app.core.designsystem.Tag
import com.kiroku.app.core.designsystem.WrappingRow

// Separate items, so the app bar can take over the title as soon as the title
// itself has scrolled away rather than after the whole header has.
internal fun LazyListScope.compactHeader(
    content: SeriesDetailsUiModel,
    onGenreSelected: (String) -> Unit,
) {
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
        item(key = "genres") {
            GenreTags(
                genres = content.genres,
                centered = true,
                onGenreSelected = onGenreSelected,
            )
        }
    }
}

@Composable
internal fun WideHeader(
    content: SeriesDetailsUiModel,
    onGenreSelected: (String) -> Unit,
) {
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
            if (content.genres.isNotEmpty()) {
                GenreTags(
                    genres = content.genres,
                    centered = false,
                    onGenreSelected = onGenreSelected,
                )
            }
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
    onGenreSelected: (String) -> Unit,
) {
    WrappingRow(
        modifier = Modifier.fillMaxWidth(),
        centerRows = centered,
    ) {
        genres.forEach { genre -> Tag(text = genre, onClick = { onGenreSelected(genre) }) }
    }
}

internal const val COVER_KEY = "cover"
internal const val TITLE_KEY = "title"
