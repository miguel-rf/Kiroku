package com.kiroku.app.core.designsystem

import androidx.annotation.StringRes
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kiroku.app.R
import com.kiroku.app.core.common.SectionState

/** The title of a part of a page. [action] stands at the end of the line. */
@Composable
fun SectionHeading(
    text: String,
    modifier: Modifier = Modifier,
    action: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = text,
            modifier = Modifier.weight(1f).semantics { heading() },
            style = MaterialTheme.typography.titleLargeEmphasized,
        )
        action?.invoke()
    }
}

/** A part of a page under its own heading. */
@Composable
fun Section(
    title: String,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        SectionHeading(title)
        content()
    }
}

/** Shows the first [collapsedCount] values, with a button for the rest when there are more. */
@Composable
fun <T> CollapsibleSection(
    title: String,
    values: List<T>,
    collapsedCount: Int,
    modifier: Modifier = Modifier,
    content: @Composable (List<T>) -> Unit,
) {
    var isExpanded by rememberSaveable { mutableStateOf(false) }
    Section(
        title = title,
        modifier = modifier.animateContentSize(MaterialTheme.motionScheme.defaultSpatialSpec()),
    ) {
        content(if (isExpanded) values else values.take(collapsedCount))
        if (values.size > collapsedCount) {
            ExpandButton(
                text =
                if (isExpanded) {
                    stringResource(R.string.series_show_fewer)
                } else {
                    stringResource(R.string.series_show_all, values.size)
                },
                onClick = { isExpanded = !isExpanded },
            )
        }
    }
}

/** Asks for its content when it comes into view, so a page that is only glanced at costs one request. */
@Composable
fun <T> SelfLoadingContent(
    state: SectionState<T>?,
    @StringRes loadingRes: Int,
    onLoad: () -> Unit,
    content: @Composable (T) -> Unit,
) {
    LaunchedEffect(Unit) { onLoad() }
    when (state) {
        null, SectionState.Loading -> LoadingPart(loadingRes)
        is SectionState.Failed -> SectionError(error = state.error, onRetry = onLoad)
        is SectionState.Loaded -> content(state.value)
    }
}

/**
 * Long text starts collapsed so that what follows it stays reachable. The
 * toggle only appears when the collapsed text is actually truncated.
 */
@Composable
fun ExpandableText(text: String) {
    var isExpanded by rememberSaveable { mutableStateOf(false) }
    var isTruncated by remember(text) { mutableStateOf(false) }
    Text(
        text = text,
        modifier =
        Modifier
            .widthIn(max = READABLE_WIDTH)
            .animateContentSize(MaterialTheme.motionScheme.defaultSpatialSpec()),
        style = MaterialTheme.typography.bodyLarge,
        maxLines = if (isExpanded) Int.MAX_VALUE else COLLAPSED_DESCRIPTION_LINES,
        overflow = TextOverflow.Ellipsis,
        onTextLayout = { layoutResult ->
            // Expanded text never overflows, so only the collapsed layout says
            // whether a toggle is needed.
            if (!isExpanded) isTruncated = layoutResult.hasVisualOverflow
        },
    )
    // The expanded state outlives scrolling away and rotating, but the measured
    // answer does not. Expanded text therefore always offers a way back.
    if (isExpanded || isTruncated) {
        ExpandButton(
            text = stringResource(if (isExpanded) R.string.series_description_collapse else R.string.series_description_expand),
            onClick = { isExpanded = !isExpanded },
        )
    }
}

@Composable
private fun ExpandButton(
    text: String,
    onClick: () -> Unit,
) {
    TextButton(onClick = onClick, shapes = ButtonDefaults.shapes()) { Text(text) }
}

/** Says something in passing, such as why a section is empty. */
@Composable
fun QuietText(
    text: String,
    modifier: Modifier = Modifier,
) {
    Text(
        text = text,
        modifier = modifier,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

/** Longer lines make it hard to find the start of the next one. */
internal val READABLE_WIDTH = 560.dp
private const val COLLAPSED_DESCRIPTION_LINES = 6
