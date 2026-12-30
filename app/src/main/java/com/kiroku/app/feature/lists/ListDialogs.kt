package com.kiroku.app.feature.lists

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.kiroku.app.R
import com.kiroku.app.core.designsystem.BarMenu
import com.kiroku.app.core.designsystem.MenuAction
import com.kiroku.app.core.designsystem.TagFlow
import com.kiroku.app.core.designsystem.ToggleChip
import com.kiroku.app.core.model.ListKind
import com.kiroku.app.core.model.ReadingList

private enum class ListDialog { NONE, CREATE, RENAME, DELETE }

/** What is done with whole lists, and the dialogs that ask for what this needs. */
@Composable
internal fun ListsMenu(
    selectedList: ReadingList?,
    actions: ListsActions,
    modifier: Modifier = Modifier,
) {
    var openDialog by rememberSaveable(stateSaver = nameSaver()) { mutableStateOf(ListDialog.NONE) }
    BarMenu(
        label = stringResource(R.string.lists_more),
        actions =
        listOfNotNull(
            MenuAction(stringResource(R.string.list_new), R.drawable.ic_add) { openDialog = ListDialog.CREATE },
            MenuAction(stringResource(R.string.list_rename), R.drawable.ic_edit) { openDialog = ListDialog.RENAME }
                .takeIf { selectedList?.isOwn == true },
            MenuAction(stringResource(R.string.list_delete), R.drawable.ic_delete) { openDialog = ListDialog.DELETE }
                .takeIf { selectedList?.isOwn == true },
            MenuAction(stringResource(R.string.import_title), R.drawable.ic_playlist_add, actions.onImport),
        ),
        modifier = modifier,
    )
    val close = { openDialog = ListDialog.NONE }
    when (openDialog) {
        ListDialog.NONE -> Unit

        ListDialog.CREATE -> {
            NewListDialog(
                onConfirm = { title, kind ->
                    close()
                    actions.onListCreated(title, kind)
                },
                onDismiss = close,
            )
        }

        ListDialog.RENAME -> {
            RenameListDialog(
                currentTitle = selectedList?.title.orEmpty(),
                onConfirm = { title ->
                    close()
                    actions.onListRenamed(title)
                },
                onDismiss = close,
            )
        }

        ListDialog.DELETE -> {
            DeleteListDialog(
                title = selectedList?.title.orEmpty(),
                onConfirm = {
                    close()
                    actions.onListDeleted()
                },
                onDismiss = close,
            )
        }
    }
}

@Composable
private fun NewListDialog(
    onConfirm: (String, ListKind) -> Unit,
    onDismiss: () -> Unit,
) {
    var title by rememberSaveable { mutableStateOf("") }
    var kind by rememberSaveable(stateSaver = nameSaver()) { mutableStateOf(ListKind.READING) }
    ListDialogFrame(
        iconRes = R.drawable.ic_playlist_add,
        title = stringResource(R.string.list_new),
        confirmText = stringResource(R.string.list_new_action),
        onConfirm = { onConfirm(title.trim(), kind) },
        onDismiss = onDismiss,
        canConfirm = title.isNotBlank(),
    ) {
        TitleField(title = title, onTitleChanged = { title = it })
        Text(stringResource(R.string.list_kind))
        TagFlow {
            ListKind.entries.forEach { option ->
                ToggleChip(
                    label = stringResource(option.labelRes),
                    selected = option == kind,
                    onClick = { kind = option },
                )
            }
        }
        Text(stringResource(R.string.list_new_visibility))
    }
}

@Composable
private fun RenameListDialog(
    currentTitle: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var title by rememberSaveable { mutableStateOf(currentTitle) }
    ListDialogFrame(
        iconRes = R.drawable.ic_edit,
        title = stringResource(R.string.list_rename),
        confirmText = stringResource(R.string.list_rename_action),
        onConfirm = { onConfirm(title.trim()) },
        onDismiss = onDismiss,
        canConfirm = title.isNotBlank(),
    ) {
        TitleField(title = title, onTitleChanged = { title = it })
    }
}

/** Nothing brings a deleted list back, so this always asks first. */
@Composable
private fun DeleteListDialog(
    title: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    ListDialogFrame(
        iconRes = R.drawable.ic_delete,
        title = stringResource(R.string.list_delete_title, title),
        confirmText = stringResource(R.string.list_delete_action),
        onConfirm = onConfirm,
        onDismiss = onDismiss,
    ) {
        Text(stringResource(R.string.list_delete_message))
    }
}

@Composable
private fun ListDialogFrame(
    @DrawableRes iconRes: Int,
    title: String,
    confirmText: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    canConfirm: Boolean = true,
    content: @Composable () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        // With the properties below, the dialog makes room for the keyboard. Otherwise that covers its buttons.
        modifier = Modifier.safeDrawingPadding(),
        icon = { Icon(painter = painterResource(iconRes), contentDescription = null) },
        title = { Text(title) },
        text = {
            // With large text or an open keyboard, there is not always room for everything.
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                content()
            }
        },
        confirmButton = {
            TextButton(onClick = onConfirm, shapes = ButtonDefaults.shapes(), enabled = canConfirm) { Text(confirmText) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, shapes = ButtonDefaults.shapes()) { Text(stringResource(R.string.action_cancel)) }
        },
        properties = DialogProperties(decorFitsSystemWindows = false),
    )
}

@Composable
private fun TitleField(
    title: String,
    onTitleChanged: (String) -> Unit,
) {
    OutlinedTextField(
        value = title,
        onValueChange = onTitleChanged,
        modifier = Modifier.fillMaxWidth(),
        label = { Text(stringResource(R.string.list_name)) },
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
        singleLine = true,
    )
}

/** Saves a choice by its name. The class behind it is called something else in every release. */
private inline fun <reified T : Enum<T>> nameSaver(): Saver<T, String> = Saver(
    save = { it.name },
    restore = { name -> enumValues<T>().firstOrNull { it.name == name } },
)

@get:StringRes
private val ListKind.labelRes: Int
    get() =
        when (this) {
            ListKind.READING -> R.string.list_kind_reading
            ListKind.WISH -> R.string.list_kind_wish
            ListKind.COMPLETE -> R.string.list_kind_complete
            ListKind.UNFINISHED -> R.string.list_kind_unfinished
            ListKind.ON_HOLD -> R.string.list_kind_on_hold
        }
