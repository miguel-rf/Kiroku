package com.kiroku.app.core.designsystem

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemColors
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.ListItemShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import com.kiroku.app.R

class RowGroupScope internal constructor() {
    internal val rows = mutableListOf<@Composable (ListItemShapes) -> Unit>()

    /** Adds a row. It gets the shape that fits its place in the group. */
    fun row(content: @Composable (ListItemShapes) -> Unit) {
        rows += content
    }
}

/** Rows that belong together, set close to each other and rounded as one block. */
@Composable
fun RowGroup(
    modifier: Modifier = Modifier,
    content: RowGroupScope.() -> Unit,
) {
    val rows = RowGroupScope().apply(content).rows
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
    ) {
        rows.forEachIndexed { index, row -> row(ListItemDefaults.segmentedShapes(index, rows.size)) }
    }
}

/** Rows and cards share one colour, which is brighter than the page behind them. */
@Composable
fun raisedRowColors(): ListItemColors = ListItemDefaults.segmentedColors(
    containerColor = MaterialTheme.colorScheme.raised,
    disabledContainerColor = MaterialTheme.colorScheme.raised,
)

/** A fact with an optional second line. With [onClick] it opens something, and [trailingIconRes] shows what kind of place that is. */
@Composable
fun DetailRow(
    title: String,
    shapes: ListItemShapes,
    modifier: Modifier = Modifier,
    supportingText: String? = null,
    @DrawableRes leadingIconRes: Int? = null,
    @DrawableRes trailingIconRes: Int? = R.drawable.ic_chevron_right,
    isEnabled: Boolean = true,
    onClick: (() -> Unit)? = null,
) {
    val leading: (@Composable () -> Unit)? = leadingIconRes?.let { { RowIcon(it) } }
    val supporting: (@Composable () -> Unit)? = supportingText?.let { { Text(it) } }
    if (onClick == null) {
        SegmentedListItem(
            shapes = shapes,
            modifier = modifier,
            leadingContent = leading,
            supportingContent = supporting,
            colors = raisedRowColors(),
        ) {
            Text(title)
        }
    } else {
        SegmentedListItem(
            onClick = onClick,
            shapes = shapes,
            modifier = modifier.semantics { role = Role.Button },
            enabled = isEnabled,
            leadingContent = leading,
            trailingContent = trailingIconRes?.let { { RowIcon(it) } },
            supportingContent = supporting,
            colors = raisedRowColors(),
        ) {
            Text(title)
        }
    }
}

/** A fact with its name in small above it, for values that can be long. */
@Composable
fun FactRow(
    label: String,
    value: String,
    shapes: ListItemShapes,
    modifier: Modifier = Modifier,
) {
    SegmentedListItem(
        shapes = shapes,
        modifier = modifier,
        overlineContent = { Text(text = label, style = MaterialTheme.typography.labelMedium) },
        colors = raisedRowColors(),
    ) {
        Text(value)
    }
}

/** A name and a number, or another value as short. */
@Composable
fun ValueRow(
    label: String,
    value: String,
    shapes: ListItemShapes,
    modifier: Modifier = Modifier,
) {
    SegmentedListItem(
        shapes = shapes,
        modifier = modifier,
        trailingContent = {
            Text(
                text = value,
                color = MaterialTheme.colorScheme.onSurface,
                style = MaterialTheme.typography.titleMediumEmphasized,
            )
        },
        colors = raisedRowColors(),
    ) {
        Text(label)
    }
}

/** A setting that is on or off. The whole row is the switch, so there is one large target and one announcement. */
@Composable
fun SwitchRow(
    title: String,
    supportingText: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    shapes: ListItemShapes,
    modifier: Modifier = Modifier,
    @DrawableRes leadingIconRes: Int? = null,
) {
    SegmentedListItem(
        checked = checked,
        onCheckedChange = onCheckedChange,
        shapes = shapes.copy(selectedShape = shapes.shape),
        modifier = modifier.semantics { role = Role.Switch },
        leadingContent = leadingIconRes?.let { { RowIcon(it) } },
        trailingContent = { Switch(checked = checked, onCheckedChange = null) },
        supportingContent = { Text(supportingText) },
        // The switch already shows that it is on. A coloured row would look like a selection.
        colors =
        ListItemDefaults.segmentedColors(
            containerColor = MaterialTheme.colorScheme.raised,
            selectedContainerColor = MaterialTheme.colorScheme.raised,
            selectedContentColor = MaterialTheme.colorScheme.onSurface,
            selectedLeadingContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            selectedTrailingContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            selectedSupportingContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        ),
    ) {
        Text(title)
    }
}

/**
 * One series in a list: its cover, its title, and below it what the list has to
 * say about it. [isSelected] is null where no second pane shows the open series.
 */
@Composable
fun SeriesRow(
    title: String,
    coverUrl: String?,
    shapes: ListItemShapes,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isSelected: Boolean? = null,
    trailingContent: (@Composable () -> Unit)? = null,
    details: @Composable () -> Unit,
) {
    val cover: @Composable () -> Unit = {
        // Decorative here: the title next to it already names the series, and a
        // screen reader would otherwise say it twice for every row.
        SeriesCover(url = coverUrl, contentDescription = null, modifier = Modifier.size(ROW_COVER_SIZE))
    }
    val titleText: @Composable () -> Unit = {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMediumEmphasized,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
    if (isSelected == null) {
        SegmentedListItem(
            onClick = onClick,
            shapes = shapes,
            modifier = modifier,
            leadingContent = cover,
            trailingContent = trailingContent,
            supportingContent = details,
            verticalAlignment = Alignment.CenterVertically,
            colors = raisedRowColors(),
            content = titleText,
        )
    } else {
        SegmentedListItem(
            selected = isSelected,
            onClick = onClick,
            shapes = shapes,
            modifier = modifier,
            leadingContent = cover,
            trailingContent = trailingContent,
            supportingContent = details,
            verticalAlignment = Alignment.CenterVertically,
            colors = raisedRowColors(),
            content = titleText,
        )
    }
}

@Composable
private fun RowIcon(
    @DrawableRes iconRes: Int,
) {
    Icon(painter = painterResource(iconRes), contentDescription = null)
}

internal val ROW_COVER_SIZE = DpSize(width = 64.dp, height = 92.dp)
