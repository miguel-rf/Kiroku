package com.kiroku.app.core.designsystem

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.carousel.CarouselItemDrawInfo
import androidx.compose.material3.carousel.CarouselItemScope
import androidx.compose.material3.carousel.HorizontalMultiBrowseCarousel
import androidx.compose.material3.carousel.rememberCarouselState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.kiroku.app.R

/**
 * Large covers that shrink towards the edge, for the one row that introduces a
 * page. Titles are only readable on the large ones, so screen readers get them
 * from every cover.
 */
@Composable
fun CoverCarousel(
    items: List<CoverCardItem>,
    onSelected: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    // On a phone in landscape the large covers would not fit on the screen.
    val height = if (isWindowLow()) 208.dp else 300.dp
    HorizontalMultiBrowseCarousel(
        state = rememberCarouselState { items.size },
        preferredItemWidth = height * COVER_ASPECT_RATIO,
        modifier = modifier.fillMaxWidth().height(height),
        itemSpacing = COVER_SPACING,
        contentPadding = PaddingValues(horizontal = PAGE_PADDING),
    ) { index ->
        // The list can get shorter a moment before the carousel notices.
        items.getOrNull(index)?.let { item ->
            CarouselCover(item = item, onClick = { onSelected(item.id) })
        }
    }
}

@Composable
private fun CarouselItemScope.CarouselCover(
    item: CoverCardItem,
    onClick: () -> Unit,
) {
    val scrim = MaterialTheme.colorScheme.scrim
    val badge = stringResource(R.string.mark_badge).takeIf { item.isOnList }
    val description =
        listOfNotNull(item.title, item.supportingText, badge).joinToString(stringResource(R.string.list_separator))
    Box(
        modifier =
        Modifier
            .fillMaxSize()
            .maskClip(MaterialTheme.shapes.extraLarge)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = description },
    ) {
        SeriesCover(
            url = item.coverUrl,
            contentDescription = null,
            modifier = Modifier.fillMaxSize(),
            shape = RectangleShape,
        )
        if (item.isOnList) {
            val isLeftToRight = LocalLayoutDirection.current == LayoutDirection.Ltr
            ListMarkBadge(
                modifier =
                Modifier
                    .padding(BADGE_MARGIN)
                    // Stays at the visible edge while the cover is cut off there.
                    .graphicsLayer {
                        val cover = carouselItemDrawInfo
                        translationX = if (isLeftToRight) cover.maskRect.left else cover.maskRect.right - cover.maxSize
                    }
                    .clearAndSetSemantics {},
            )
        }
        Column(
            modifier =
            Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .graphicsLayer {
                    alpha = carouselItemDrawInfo.titleAlpha()
                    // Keeps the text at the visible edge while the cover is cut off there.
                    translationX = carouselItemDrawInfo.maskRect.left
                }
                .clearAndSetSemantics {},
        ) {
            // The shade is strong where the text begins, or a bright cover would swallow the first line.
            Spacer(
                modifier =
                Modifier
                    .fillMaxWidth()
                    .height(40.dp)
                    .background(shade(scrim, from = 0f, to = TEXT_SHADE)),
            )
            CoverText(
                item = item,
                modifier =
                Modifier
                    .fillMaxWidth()
                    .background(shade(scrim, from = TEXT_SHADE, to = 0.8f))
                    .padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
            )
        }
    }
}

@Composable
private fun CoverText(
    item: CoverCardItem,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier) {
        // Light on the dark shade in both themes.
        Text(
            text = item.title,
            color = MaterialTheme.colorScheme.primaryFixed,
            style = MaterialTheme.typography.titleMediumEmphasized,
            maxLines = titleLines(),
            overflow = TextOverflow.Ellipsis,
        )
        if (item.supportingText != null) {
            Text(
                text = item.supportingText,
                color = MaterialTheme.colorScheme.primaryFixedDim,
                style = MaterialTheme.typography.bodySmall,
                maxLines = supportingLines(),
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

private fun shade(
    color: Color,
    from: Float,
    to: Float,
): Brush = Brush.verticalGradient(listOf(color.copy(alpha = from), color.copy(alpha = to)))

/** Full on a large cover, and gone as soon as the cover is clearly cut off, because its text would be too. */
private fun CarouselItemDrawInfo.titleAlpha(): Float {
    val range = maxSize - minSize
    if (range <= 0f) return 1f
    val largeness = (size - minSize) / range
    return ((largeness - FADED_AT) / (1f - FADED_AT)).coerceIn(0f, 1f)
}

private const val FADED_AT = 0.85f
private const val TEXT_SHADE = 0.65f
