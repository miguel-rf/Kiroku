package com.kiroku.app.feature.series

import android.content.Context
import android.content.Intent
import androidx.annotation.DrawableRes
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.material3.ToggleButtonSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.kiroku.app.R
import com.kiroku.app.core.designsystem.COVER_ASPECT_RATIO
import com.kiroku.app.core.designsystem.SeriesCover
import com.kiroku.app.core.designsystem.Tag
import com.kiroku.app.core.designsystem.TagFlow

// Separate items, so the app bar can take over the title as soon as the title
// itself has scrolled away rather than after the whole header has.
internal fun LazyListScope.compactHeader(
    content: SeriesDetailsUiModel,
    isFollowed: Boolean,
    actions: SeriesActions,
    coverHeight: Dp,
    sidePadding: Dp,
) {
    part(COVER_KEY, sidePadding) {
        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            HeaderCover(content, height = coverHeight)
        }
    }
    part(TITLE_KEY, sidePadding) { SeriesTitle(content, textAlign = TextAlign.Center) }
    part("header-actions", sidePadding) {
        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            HeaderActions(content, isFollowed, actions, modifier = Modifier.widthIn(max = ACTIONS_WIDTH))
        }
    }
    if (content.hasStats) {
        part("stats", sidePadding) { SeriesStats(content) }
    }
    if (content.genres.isNotEmpty()) {
        part("genres", sidePadding) {
            GenreTags(
                genres = content.genres,
                horizontalAlignment = Alignment.CenterHorizontally,
                onGenreSelected = actions.onGenreSelected,
            )
        }
    }
}

@Composable
internal fun WideHeader(
    content: SeriesDetailsUiModel,
    isFollowed: Boolean,
    actions: SeriesActions,
    coverHeight: Dp,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(24.dp),
    ) {
        HeaderCover(content, height = coverHeight)
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            SeriesTitle(content, textAlign = TextAlign.Start)
            HeaderActions(content, isFollowed, actions, modifier = Modifier.widthIn(max = ACTIONS_WIDTH))
            if (content.hasStats) SeriesStats(content)
            if (content.genres.isNotEmpty()) {
                GenreTags(
                    genres = content.genres,
                    horizontalAlignment = Alignment.Start,
                    onGenreSelected = actions.onGenreSelected,
                )
            }
        }
    }
}

@Composable
private fun HeaderCover(
    content: SeriesDetailsUiModel,
    height: Dp,
) {
    val shape = MaterialTheme.shapes.extraLarge
    SeriesCover(
        url = content.coverUrl,
        contentDescription = stringResource(R.string.series_cover, content.title),
        modifier =
        Modifier
            .shadow(elevation = 12.dp, shape = shape)
            .size(width = height * COVER_ASPECT_RATIO, height = height),
        shape = shape,
        missingCover = {
            Column(
                modifier = Modifier.padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_book),
                    contentDescription = null,
                    modifier = Modifier.size(56.dp),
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
            style = MaterialTheme.typography.headlineLargeEmphasized,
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
private fun HeaderActions(
    content: SeriesDetailsUiModel,
    isFollowed: Boolean,
    actions: SeriesActions,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        FollowButton(
            isFollowed = isFollowed,
            onFollowChanged = actions.onFollowChanged,
            modifier = Modifier.weight(1f),
        )
        if (content.webUrl != null) ShareButton(title = content.title, webUrl = content.webUrl)
    }
}

/**
 * Follows the series on this device, or stops doing so. Following is the point
 * of the page, so the button steps back once that is done.
 */
@Composable
private fun FollowButton(
    isFollowed: Boolean,
    onFollowChanged: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    ToggleButton(
        checked = isFollowed,
        onCheckedChange = onFollowChanged,
        modifier = modifier.semantics { role = Role.Switch },
        buttonSize = ToggleButtonSize.Medium,
        icon = {
            Icon(
                painter =
                painterResource(if (isFollowed) R.drawable.ic_notifications_active else R.drawable.ic_notifications),
                contentDescription = null,
            )
        },
        colors =
        ToggleButtonDefaults.colors(
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            checkedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
            checkedContentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        ),
    ) {
        Text(stringResource(if (isFollowed) R.string.action_following else R.string.action_follow))
    }
}

@Composable
private fun ShareButton(
    title: String,
    webUrl: String,
) {
    val context = LocalContext.current
    FilledTonalIconButton(
        onClick = { context.shareSeries(title, webUrl) },
        shapes =
        IconButtonDefaults.shapes(
            shape = IconButtonDefaults.mediumRoundShape,
            pressedShape = IconButtonDefaults.mediumPressedShape,
        ),
        modifier = Modifier.size(IconButtonDefaults.mediumContainerSize()),
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_share),
            contentDescription = stringResource(R.string.action_share),
            modifier = Modifier.size(IconButtonDefaults.mediumIconSize),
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

@Composable
private fun SeriesStats(content: SeriesDetailsUiModel) {
    Row(
        // Both tiles take the height of the taller one, whichever wraps.
        modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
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
                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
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
        containerColor = MaterialTheme.colorScheme.tertiaryContainer,
        contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
        modifier = modifier,
        iconRes = R.drawable.ic_star,
    )
}

/** One headline number. Screen readers get [spokenText] instead of loose fragments. */
@Composable
private fun StatTile(
    value: String,
    label: String,
    spokenText: String,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier,
    @DrawableRes iconRes: Int? = null,
) {
    Surface(
        modifier = modifier.clearAndSetSemantics { contentDescription = spokenText },
        shape = MaterialTheme.shapes.largeIncreased,
        color = containerColor,
        contentColor = contentColor,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (iconRes != null) Icon(painter = painterResource(iconRes), contentDescription = null)
                Text(text = value, style = MaterialTheme.typography.headlineMediumEmphasized)
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun GenreTags(
    genres: List<String>,
    horizontalAlignment: Alignment.Horizontal,
    onGenreSelected: (String) -> Unit,
) {
    TagFlow(horizontalAlignment = horizontalAlignment) {
        genres.forEach { genre -> Tag(text = genre, onClick = { onGenreSelected(genre) }) }
    }
}

internal const val COVER_KEY = "cover"
internal const val TITLE_KEY = "title"

private val ACTIONS_WIDTH = 400.dp
