package com.kiroku.app.core.designsystem

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kiroku.app.R
import com.kiroku.app.core.model.ListMark

/** Says in a row of a series on which of their lists somebody has it, and how far they have read. */
@Composable
fun ListMarkLabel(
    mark: ListMark,
    modifier: Modifier = Modifier,
) {
    val list = mark.listTitle ?: stringResource(R.string.my_list_unknown)
    // Zero means that the series was not begun yet.
    val chapter = mark.chapter?.takeIf { it > 0 }?.let { stringResource(R.string.lists_progress, it) }
    val text = listOfNotNull(list, chapter).joinToString(stringResource(R.string.metadata_separator))
    val spokenText = stringResource(R.string.mark_spoken, text)
    Row(
        modifier = modifier.clearAndSetSemantics { contentDescription = spokenText },
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_bookmarks_selected),
            contentDescription = null,
            modifier = Modifier.size(18.dp),
            tint = MaterialTheme.colorScheme.primary,
        )
        Text(
            text = text,
            color = MaterialTheme.colorScheme.primary,
            style = MaterialTheme.typography.labelLarge,
            maxLines = supportingLines(),
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** The same in small, for the corner of a cover. */
@Composable
internal fun ListMarkBadge(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier.size(28.dp).background(color = MaterialTheme.colorScheme.primaryContainer, shape = CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_bookmarks_selected),
            contentDescription = stringResource(R.string.mark_badge),
            modifier = Modifier.size(18.dp),
            tint = MaterialTheme.colorScheme.onPrimaryContainer,
        )
    }
}
