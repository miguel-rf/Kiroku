package com.kiroku.app.core.designsystem

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.Placeable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade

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
    shape: Shape = MaterialTheme.shapes.medium,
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

/** A cover with its title below, for rows that scroll sideways. */
@Composable
fun CoverCard(
    title: String,
    coverUrl: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    supportingText: String? = null,
) {
    Column(
        modifier =
        modifier
            .width(COVER_CARD_WIDTH)
            .clip(MaterialTheme.shapes.medium)
            .clickable(onClick = onClick),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        SeriesCover(
            url = coverUrl,
            contentDescription = null,
            modifier = Modifier.fillMaxWidth().aspectRatio(COVER_ASPECT_RATIO),
        )
        Text(
            text = title,
            modifier = Modifier.padding(horizontal = 4.dp),
            style = MaterialTheme.typography.labelLarge,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        if (supportingText != null) {
            Text(
                text = supportingText,
                modifier = Modifier.padding(start = 4.dp, end = 4.dp, bottom = 4.dp),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** Stands in for a row of [CoverCard] while it loads. */
@Composable
fun CoverCardPlaceholder(modifier: Modifier = Modifier) {
    Box(
        modifier =
        modifier
            .width(COVER_CARD_WIDTH)
            .aspectRatio(COVER_ASPECT_RATIO)
            .clip(MaterialTheme.shapes.medium)
            .background(MaterialTheme.colorScheme.surfaceContainerHighest),
    )
}

@Composable
fun CoverPlaceholderIcon(modifier: Modifier = Modifier) {
    Icon(
        imageVector = Icons.AutoMirrored.Outlined.MenuBook,
        contentDescription = null,
        modifier = modifier.size(32.dp),
        tint = MaterialTheme.colorScheme.onSurfaceVariant,
    )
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
            .clip(MaterialTheme.shapes.small)
            .background(containerColor)
            .then(if (onClick == null) Modifier else Modifier.clickable(role = Role.Button, onClick = onClick))
            .padding(horizontal = 12.dp, vertical = 6.dp),
        color = contentColor,
        style = MaterialTheme.typography.labelLarge,
    )
}

/**
 * Lays children out left to right and wraps onto new rows when a row is full.
 * This is deliberately a plain [Layout] so it uses only stable Compose APIs and
 * adds no scrollable container to the screen.
 */
@Composable
fun WrappingRow(
    modifier: Modifier = Modifier,
    horizontalSpacing: Dp = 8.dp,
    verticalSpacing: Dp = 8.dp,
    centerRows: Boolean = false,
    content: @Composable () -> Unit,
) {
    Layout(
        content = content,
        modifier = modifier,
    ) { measurables, constraints ->
        val spacingX = horizontalSpacing.roundToPx()
        val spacingY = verticalSpacing.roundToPx()
        val childConstraints = constraints.copy(minWidth = 0, minHeight = 0)

        val rows = mutableListOf<List<Placeable>>()
        val rowWidths = mutableListOf<Int>()
        val rowHeights = mutableListOf<Int>()
        var currentRow = mutableListOf<Placeable>()
        var currentWidth = 0
        var currentHeight = 0

        measurables.forEach { measurable ->
            val placeable = measurable.measure(childConstraints)
            val widthWithChild =
                if (currentRow.isEmpty()) placeable.width else currentWidth + spacingX + placeable.width
            if (currentRow.isNotEmpty() && widthWithChild > constraints.maxWidth) {
                rows.add(currentRow)
                rowWidths.add(currentWidth)
                rowHeights.add(currentHeight)
                currentRow = mutableListOf()
                currentWidth = placeable.width
                currentHeight = placeable.height
            } else {
                currentWidth = widthWithChild
                currentHeight = maxOf(currentHeight, placeable.height)
            }
            currentRow.add(placeable)
        }
        if (currentRow.isNotEmpty()) {
            rows.add(currentRow)
            rowWidths.add(currentWidth)
            rowHeights.add(currentHeight)
        }

        val contentWidth = rowWidths.maxOrNull() ?: 0
        val contentHeight = rowHeights.sum() + spacingY * (rows.size - 1).coerceAtLeast(0)
        val layoutWidth =
            if (centerRows && constraints.hasBoundedWidth) {
                constraints.maxWidth
            } else {
                contentWidth.coerceIn(constraints.minWidth, constraints.maxWidth)
            }
        val layoutHeight = contentHeight.coerceIn(constraints.minHeight, constraints.maxHeight)

        layout(layoutWidth, layoutHeight) {
            var y = 0
            rows.forEachIndexed { index, row ->
                var x = if (centerRows) ((layoutWidth - rowWidths[index]) / 2).coerceAtLeast(0) else 0
                row.forEach { placeable ->
                    placeable.placeRelative(x, y)
                    x += placeable.width + spacingX
                }
                y += rowHeights[index] + spacingY
            }
        }
    }
}

private val COVER_CARD_WIDTH = 120.dp
private const val COVER_ASPECT_RATIO = 0.69f
