package com.kiroku.app.feature.series

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ArrowDropDown
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.kiroku.app.R
import com.kiroku.app.core.designsystem.DetailRow
import com.kiroku.app.core.designsystem.InlineErrorBanner
import com.kiroku.app.core.designsystem.RowGroup
import com.kiroku.app.core.designsystem.Section
import com.kiroku.app.core.designsystem.SelfLoadingContent
import com.kiroku.app.core.model.ReadingList

class MyListActions(
    val onLoad: () -> Unit = {},
    val onListSelected: (Long) -> Unit = {},
    val onRemove: () -> Unit = {},
    val onChapterChanged: (Int) -> Unit = {},
    val onRatingChanged: (Double?) -> Unit = {},
    val onDismissError: () -> Unit = {},
)

/** The user's own list, chapter, and score for this series on MangaUpdates. */
@Composable
internal fun MyListSection(
    state: MyListUiState,
    latestChapter: Int?,
    actions: MyListActions,
) {
    Section(title = stringResource(R.string.my_list_title)) {
        SelfLoadingContent(
            state = state.status,
            loadingRes = R.string.lists_loading,
            onLoad = actions.onLoad,
        ) { status ->
            if (state.error != null) {
                InlineErrorBanner(
                    error = state.error,
                    onAction = actions.onDismissError,
                    actionLabelRes = R.string.action_close,
                )
            }
            RowGroup {
                ListRow(status = status, isEnabled = !state.isSaving, actions = actions)
                if (status.entry != null) {
                    HorizontalDivider()
                    ChapterRow(
                        chapter = status.entry.chapter ?: 0,
                        latestChapter = latestChapter,
                        isEnabled = !state.isSaving,
                        onChapterChanged = actions.onChapterChanged,
                    )
                }
                HorizontalDivider()
                RatingRow(
                    rating = status.rating,
                    isEnabled = !state.isSaving,
                    onRatingChanged = actions.onRatingChanged,
                )
            }
            if (state.isSaving) LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        }
    }
}

@Composable
private fun ListRow(
    status: ListStatus,
    isEnabled: Boolean,
    actions: MyListActions,
) {
    var isMenuOpen by remember { mutableStateOf(false) }
    var isConfirmingRemoval by remember { mutableStateOf(false) }
    val currentList = status.currentList

    Box {
        if (status.entry == null) {
            Button(
                onClick = { isMenuOpen = true },
                modifier = Modifier.padding(16.dp),
                enabled = isEnabled,
            ) {
                Text(stringResource(R.string.my_list_add))
            }
        } else {
            DetailRow(
                title = currentList?.title ?: stringResource(R.string.my_list_unknown),
                supportingText = stringResource(R.string.my_list_change),
                trailingIcon = Icons.Outlined.ArrowDropDown,
                onClick = { if (isEnabled) isMenuOpen = true },
            )
        }
        ListMenu(
            lists = status.lists.filter { it != currentList },
            isOpen = isMenuOpen,
            canRemove = status.entry != null,
            onDismiss = { isMenuOpen = false },
            onListSelected = { listId ->
                isMenuOpen = false
                actions.onListSelected(listId)
            },
            onRemove = {
                isMenuOpen = false
                isConfirmingRemoval = true
            },
        )
    }

    if (isConfirmingRemoval) {
        RemovalDialog(
            onConfirm = {
                isConfirmingRemoval = false
                actions.onRemove()
            },
            onDismiss = { isConfirmingRemoval = false },
        )
    }
}

@Composable
private fun ListMenu(
    lists: List<ReadingList>,
    isOpen: Boolean,
    canRemove: Boolean,
    onDismiss: () -> Unit,
    onListSelected: (Long) -> Unit,
    onRemove: () -> Unit,
) {
    DropdownMenu(expanded = isOpen, onDismissRequest = onDismiss) {
        lists.forEach { list ->
            DropdownMenuItem(text = { Text(list.title) }, onClick = { onListSelected(list.id) })
        }
        if (canRemove) {
            HorizontalDivider()
            DropdownMenuItem(text = { Text(stringResource(R.string.my_list_remove)) }, onClick = onRemove)
        }
    }
}

/** Removing a series also deletes how far it was read, which cannot be undone. */
@Composable
private fun RemovalDialog(
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.my_list_remove_title)) },
        text = { Text(stringResource(R.string.my_list_remove_message)) },
        confirmButton = {
            TextButton(onClick = onConfirm) { Text(stringResource(R.string.my_list_remove)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
        },
    )
}

@Composable
private fun ChapterRow(
    chapter: Int,
    latestChapter: Int?,
    isEnabled: Boolean,
    onChapterChanged: (Int) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(start = 16.dp, top = 8.dp, end = 8.dp, bottom = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(R.string.lists_progress, chapter),
                style = MaterialTheme.typography.bodyLarge,
            )
            if (latestChapter != null) {
                Text(
                    text = stringResource(R.string.latest_chapter_value, latestChapter),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        IconButton(onClick = { onChapterChanged(chapter - 1) }, enabled = isEnabled && chapter > 0) {
            Icon(imageVector = Icons.Outlined.Remove, contentDescription = stringResource(R.string.my_list_chapter_back))
        }
        FilledTonalIconButton(onClick = { onChapterChanged(chapter + 1) }, enabled = isEnabled) {
            Icon(imageVector = Icons.Outlined.Add, contentDescription = stringResource(R.string.my_list_chapter_next))
        }
    }
}

@Composable
private fun RatingRow(
    rating: Double?,
    isEnabled: Boolean,
    onRatingChanged: (Double?) -> Unit,
) {
    var isMenuOpen by remember { mutableStateOf(false) }

    fun choose(value: Double?) {
        isMenuOpen = false
        if (value != rating) onRatingChanged(value)
    }

    Box {
        DetailRow(
            title =
            if (rating == null) {
                stringResource(R.string.my_list_no_rating)
            } else {
                stringResource(R.string.my_list_rating, rating)
            },
            trailingIcon = Icons.Outlined.ArrowDropDown,
            onClick = { if (isEnabled) isMenuOpen = true },
        )
        DropdownMenu(expanded = isMenuOpen, onDismissRequest = { isMenuOpen = false }) {
            for (score in BEST_SCORE downTo WORST_SCORE) {
                DropdownMenuItem(text = { Text(score.toString()) }, onClick = { choose(score.toDouble()) })
            }
            if (rating != null) {
                HorizontalDivider()
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.my_list_remove_rating)) },
                    onClick = { choose(null) },
                )
            }
        }
    }
}

private const val BEST_SCORE = 10
private const val WORST_SCORE = 1
