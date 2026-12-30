package com.kiroku.app.core.designsystem

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.kiroku.app.R

/**
 * A clipped series cover. A neutral placeholder is always drawn underneath the
 * image so the frame is never blank while the image loads or when it fails.
 * [missingCover] replaces that placeholder only when no URL exists at all.
 */
@Composable
fun SeriesCover(
    url: String?,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    shape: Shape = MaterialTheme.shapes.small,
    missingCover: @Composable () -> Unit = { CoverPlaceholderIcon() },
) {
    Box(
        modifier =
        modifier
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceContainerHighest),
        contentAlignment = Alignment.Center,
    ) {
        if (url == null) {
            missingCover()
        } else {
            CoverPlaceholderIcon()
            val context = LocalContext.current
            val request =
                remember(context, url) {
                    ImageRequest
                        .Builder(context)
                        .data(url)
                        .crossfade(true)
                        .build()
                }
            AsyncImage(
                model = request,
                contentDescription = contentDescription,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
            )
        }
    }
}

/** What a [CoverCard] shows. */
data class CoverCardItem(
    val id: Long,
    val title: String,
    val coverUrl: String?,
    val supportingText: String? = null,
    // Whether the series is on one of the lists of whoever is signed in.
    val isOnList: Boolean = false,
)

/** Covers with their titles in a row that scrolls sideways up to the edge of the page. */
@Composable
fun CoverRow(
    items: List<CoverCardItem>,
    onSelected: (Long) -> Unit,
    modifier: Modifier = Modifier,
    sidePadding: Dp = PAGE_PADDING,
) {
    LazyRow(
        modifier = modifier,
        contentPadding = PaddingValues(horizontal = sidePadding),
        horizontalArrangement = Arrangement.spacedBy(COVER_SPACING),
    ) {
        items(items, key = CoverCardItem::id) { item ->
            CoverCard(item = item, onClick = { onSelected(item.id) })
        }
    }
}

@Composable
private fun CoverCard(
    item: CoverCardItem,
    onClick: () -> Unit,
) {
    val shape = MaterialTheme.shapes.largeIncreased
    Column(
        modifier =
        Modifier
            .width(COVER_CARD_WIDTH)
            .clip(shape)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(bottom = 8.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Box {
            SeriesCover(
                url = item.coverUrl,
                contentDescription = null,
                modifier = Modifier.fillMaxWidth().aspectRatio(COVER_ASPECT_RATIO),
                shape = shape,
            )
            if (item.isOnList) ListMarkBadge(modifier = Modifier.padding(BADGE_MARGIN))
        }
        Text(
            text = item.title,
            modifier = Modifier.padding(start = 6.dp, top = 6.dp, end = 6.dp),
            style = MaterialTheme.typography.titleSmall,
            maxLines = titleLines(),
            overflow = TextOverflow.Ellipsis,
        )
        if (item.supportingText != null) {
            Text(
                text = item.supportingText,
                modifier = Modifier.padding(horizontal = 6.dp),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = supportingLines(),
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** Stands in for a row of covers while it loads. */
@Composable
fun CoverRowPlaceholder(
    loadingDescription: String,
    modifier: Modifier = Modifier,
) {
    PulsingBox(modifier = modifier.clearAndSetSemantics { contentDescription = loadingDescription }) {
        LazyRow(
            contentPadding = PaddingValues(horizontal = PAGE_PADDING),
            horizontalArrangement = Arrangement.spacedBy(COVER_SPACING),
            userScrollEnabled = false,
        ) {
            items(PLACEHOLDER_COUNT) {
                PlaceholderBlock(
                    modifier = Modifier.width(COVER_CARD_WIDTH).aspectRatio(COVER_ASPECT_RATIO),
                    shape = MaterialTheme.shapes.largeIncreased,
                )
            }
        }
    }
}

/** A quiet shape where something is about to appear. */
@Composable
fun PlaceholderBlock(
    modifier: Modifier = Modifier,
    shape: Shape = MaterialTheme.shapes.small,
) {
    Box(modifier = modifier.clip(shape).background(MaterialTheme.colorScheme.surfaceContainerHighest))
}

/** Fades placeholders gently in and out, which says that something is on its way. */
@Composable
fun PulsingBox(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val strength =
        rememberInfiniteTransition(label = "placeholder").animateFloat(
            initialValue = 1f,
            targetValue = 0.5f,
            animationSpec = infiniteRepeatable(tween(PULSE_MILLIS), RepeatMode.Reverse),
            label = "placeholder strength",
        )
    // Read while drawing, so the pulse does not compose the page again and again.
    Box(modifier = modifier.graphicsLayer { alpha = strength.value }) { content() }
}

@Composable
private fun CoverPlaceholderIcon() {
    Icon(
        painter = painterResource(R.drawable.ic_book),
        contentDescription = null,
        modifier = Modifier.size(32.dp),
        tint = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

/** A score with a star. */
@Composable
fun RatingLabel(
    rating: Double,
    modifier: Modifier = Modifier,
) {
    // The star is decorative, so the pair is announced as one spoken phrase.
    val spokenRating = stringResource(R.string.rating_spoken, rating)
    Row(
        modifier = modifier.clearAndSetSemantics { contentDescription = spokenRating },
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_star),
            contentDescription = null,
            modifier = Modifier.size(18.dp),
            tint = MaterialTheme.colorScheme.tertiary,
        )
        Text(
            text = stringResource(R.string.rating_value, rating),
            style = MaterialTheme.typography.labelLarge,
        )
    }
}

/** Lays small labels out next to each other and continues below when a line is full. */
@Composable
fun TagFlow(
    modifier: Modifier = Modifier,
    horizontalAlignment: Alignment.Horizontal = Alignment.Start,
    content: @Composable () -> Unit,
) {
    FlowRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp, horizontalAlignment),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        content()
    }
}

/**
 * A small label for genres, categories, and names, which opens something when
 * [onClick] is set. It is a single text node because some series have hundreds
 * of categories.
 */
@Composable
fun Tag(
    text: String,
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.secondaryContainer,
    contentColor: Color = MaterialTheme.colorScheme.onSecondaryContainer,
    onClick: (() -> Unit)? = null,
) {
    Text(
        text = text,
        modifier =
        modifier
            // The space around the label belongs to it, so a finger can hit it.
            .then(if (onClick == null) Modifier else Modifier.minimumInteractiveComponentSize())
            // Keeps the lines of a flow apart, also when large text makes them
            // taller than that space.
            .padding(vertical = 4.dp)
            .clip(CircleShape)
            .background(containerColor)
            .then(if (onClick == null) Modifier else Modifier.clickable(role = Role.Button, onClick = onClick))
            .padding(horizontal = 14.dp, vertical = 6.dp),
        color = contentColor,
        style = MaterialTheme.typography.labelLarge,
    )
}

/** How many lines a title may take. Large text needs more, and so do the narrow panes of a phone in landscape. */
@Composable
@ReadOnlyComposable
internal fun titleLines(): Int = when {
    isTextLarge() -> 4
    isWindowLow() -> 3
    else -> 2
}

/** The same for the short line that comes with the title of a cover. */
@Composable
@ReadOnlyComposable
internal fun supportingLines(): Int = if (isTextLarge()) 2 else 1

internal const val COVER_ASPECT_RATIO = 0.69f
internal val PAGE_PADDING = 16.dp
internal val COVER_SPACING = 8.dp
internal val BADGE_MARGIN = 10.dp
private val COVER_CARD_WIDTH = 140.dp
private const val PLACEHOLDER_COUNT = 6
private const val PULSE_MILLIS = 900
