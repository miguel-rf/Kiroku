package com.kiroku.app.core.designsystem

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kiroku.app.R
import com.kiroku.app.core.common.SectionState

/** A part of a page under its own heading. */
@Composable
fun Section(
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

/** Shows the first [collapsedCount] values, with a button for the rest when there are more. */
@Composable
fun <T> CollapsibleSection(
    title: String,
    values: List<T>,
    collapsedCount: Int,
    content: @Composable (List<T>) -> Unit,
) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    Section(title = title) {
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

/**
 * Long text starts collapsed so that what follows it stays reachable. The
 * toggle only appears when the collapsed text is actually truncated.
 */
@Composable
fun ExpandableText(text: String) {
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

private const val COLLAPSED_DESCRIPTION_LINES = 8
