package com.kiroku.app.feature.series

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.ListItemShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.kiroku.app.R
import com.kiroku.app.core.designsystem.ChoiceMenu
import com.kiroku.app.core.designsystem.DetailRow
import com.kiroku.app.core.designsystem.InlineErrorBanner
import com.kiroku.app.core.designsystem.MenuAction
import com.kiroku.app.core.designsystem.MenuChoice
import com.kiroku.app.core.designsystem.RowGroup
import com.kiroku.app.core.designsystem.Section
import com.kiroku.app.core.designsystem.SelfLoadingContent
import com.kiroku.app.core.designsystem.SideButton
import com.kiroku.app.core.designsystem.raisedRowColors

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
            // The wrapper keeps the parts apart: the content of a section is one slot.
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (state.error != null) {
                    InlineErrorBanner(
                        error = state.error,
                        onAction = actions.onDismissError,
                        actionLabelRes = R.string.action_close,
                    )
                }
                if (status.entry == null) {
                    AddToListButton(status = status, isEnabled = !state.isSaving, onListSelected = actions.onListSelected)
                }
                RowGroup {
                    if (status.entry != null) {
                        row { shapes ->
                            ListRow(status = status, isEnabled = !state.isSaving, shapes = shapes, actions = actions)
                        }
                        row { shapes ->
                            ChapterRow(
                                chapter = status.entry.chapter ?: 0,
                                latestChapter = latestChapter,
                                isEnabled = !state.isSaving,
                                shapes = shapes,
                                onChapterChanged = actions.onChapterChanged,
                            )
                        }
                    }
                    row { shapes ->
                        RatingRow(
                            rating = status.rating,
                            isEnabled = !state.isSaving,
                            shapes = shapes,
                            onRatingChanged = actions.onRatingChanged,
                        )
                    }
                }
                if (state.isSaving) LinearWavyProgressIndicator(modifier = Modifier.fillMaxWidth())
            }
        }
    }
}

@Composable
private fun AddToListButton(
    status: ListStatus,
    isEnabled: Boolean,
    onListSelected: (Long) -> Unit,
) {
    var isMenuOpen by remember { mutableStateOf(false) }
    // The box anchors the menu to the button.
    Box {
        SideButton(
            text = stringResource(R.string.my_list_add),
            iconRes = R.drawable.ic_playlist_add,
            onClick = { isMenuOpen = true },
            isEnabled = isEnabled,
        )
        ChoiceMenu(
            isOpen = isMenuOpen,
            choices = status.listChoices(onListSelected),
            onClose = { isMenuOpen = false },
        )
    }
}

@Composable
private fun ListRow(
    status: ListStatus,
    isEnabled: Boolean,
    shapes: ListItemShapes,
    actions: MyListActions,
) {
    var isMenuOpen by remember { mutableStateOf(false) }
    var isConfirmingRemoval by remember { mutableStateOf(false) }
    Box {
        DetailRow(
            title = status.currentList?.title ?: stringResource(R.string.my_list_unknown),
            shapes = shapes,
            supportingText = stringResource(R.string.my_list_change),
            leadingIconRes = R.drawable.ic_bookmarks_selected,
            trailingIconRes = R.drawable.ic_expand,
            isEnabled = isEnabled,
            onClick = { isMenuOpen = true },
        )
        ChoiceMenu(
            isOpen = isMenuOpen,
            choices = status.listChoices(actions.onListSelected),
            onClose = { isMenuOpen = false },
            action =
            MenuAction(
                text = stringResource(R.string.my_list_remove),
                iconRes = R.drawable.ic_delete,
                onSelected = { isConfirmingRemoval = true },
            ),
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

/** The lists to choose from. Choosing the one the series is on already changes nothing. */
private fun ListStatus.listChoices(onListSelected: (Long) -> Unit): List<MenuChoice> = lists.map { list ->
    val isCurrent = list == currentList
    MenuChoice(
        text = list.title,
        isSelected = isCurrent,
        onSelected = { if (!isCurrent) onListSelected(list.id) },
    )
}

/** Removing a series also deletes how far it was read, which cannot be undone. */
@Composable
private fun RemovalDialog(
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(painter = painterResource(R.drawable.ic_delete), contentDescription = null) },
        title = { Text(stringResource(R.string.my_list_remove_title)) },
        text = { Text(stringResource(R.string.my_list_remove_message)) },
        confirmButton = {
            TextButton(onClick = onConfirm, shapes = ButtonDefaults.shapes()) {
                Text(stringResource(R.string.my_list_remove))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, shapes = ButtonDefaults.shapes()) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    )
}

@Composable
private fun ChapterRow(
    chapter: Int,
    latestChapter: Int?,
    isEnabled: Boolean,
    shapes: ListItemShapes,
    onChapterChanged: (Int) -> Unit,
) {
    SegmentedListItem(
        shapes = shapes,
        trailingContent = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilledTonalIconButton(
                    onClick = { onChapterChanged(chapter - 1) },
                    shapes = IconButtonDefaults.shapes(),
                    enabled = isEnabled && chapter > 0,
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_remove),
                        contentDescription = stringResource(R.string.my_list_chapter_back),
                    )
                }
                // Reading on is the usual way, so this button is the stronger one.
                FilledIconButton(
                    onClick = { onChapterChanged(chapter + 1) },
                    shapes = IconButtonDefaults.shapes(),
                    enabled = isEnabled,
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_add),
                        contentDescription = stringResource(R.string.my_list_chapter_next),
                    )
                }
            }
        },
        supportingContent = latestChapter?.let { { Text(stringResource(R.string.latest_chapter_value, it)) } },
        verticalAlignment = Alignment.CenterVertically,
        colors = raisedRowColors(),
    ) {
        Text(
            text = stringResource(R.string.lists_progress, chapter),
            style = MaterialTheme.typography.titleLargeEmphasized,
        )
    }
}

@Composable
private fun RatingRow(
    rating: Double?,
    isEnabled: Boolean,
    shapes: ListItemShapes,
    onRatingChanged: (Double?) -> Unit,
) {
    var isMenuOpen by remember { mutableStateOf(false) }
    Box {
        DetailRow(
            title =
            if (rating == null) {
                stringResource(R.string.my_list_no_rating)
            } else {
                stringResource(R.string.my_list_rating, rating)
            },
            shapes = shapes,
            leadingIconRes = R.drawable.ic_star,
            trailingIconRes = R.drawable.ic_expand,
            isEnabled = isEnabled,
            onClick = { isMenuOpen = true },
        )
        ChoiceMenu(
            isOpen = isMenuOpen,
            choices =
            (BEST_SCORE downTo WORST_SCORE).map { score ->
                MenuChoice(
                    text = score.toString(),
                    isSelected = score.toDouble() == rating,
                    onSelected = { if (score.toDouble() != rating) onRatingChanged(score.toDouble()) },
                )
            },
            onClose = { isMenuOpen = false },
            action =
            if (rating == null) {
                null
            } else {
                MenuAction(
                    text = stringResource(R.string.my_list_remove_rating),
                    iconRes = R.drawable.ic_delete,
                    onSelected = { onRatingChanged(null) },
                )
            },
        )
    }
}

private const val BEST_SCORE = 10
private const val WORST_SCORE = 1
