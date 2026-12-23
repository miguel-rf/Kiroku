package com.kiroku.app.feature.lists

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.FormatListBulleted
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material3.Button
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.paging.compose.LazyPagingItems
import com.kiroku.app.R
import com.kiroku.app.core.common.SectionState
import com.kiroku.app.core.designsystem.ErrorPane
import com.kiroku.app.core.designsystem.InlineErrorBanner
import com.kiroku.app.core.designsystem.LoadingPane
import com.kiroku.app.core.designsystem.MessagePane
import com.kiroku.app.core.designsystem.PagedList
import com.kiroku.app.core.designsystem.PagedListTexts
import com.kiroku.app.core.designsystem.ReconnectEffect
import com.kiroku.app.core.designsystem.SeriesCover
import com.kiroku.app.core.model.ListEntry
import com.kiroku.app.core.model.ReadingList
import com.kiroku.app.core.model.contentRestriction
import com.kiroku.app.data.repository.AccountState

class ListsActions(
    val onSignIn: () -> Unit = {},
    val onSignOut: () -> Unit = {},
    val onListSelected: (Long) -> Unit = {},
    val onSeriesSelected: (Long) -> Unit = {},
    val onChapterChanged: (ListEntry, Int) -> Unit = { _, _ -> },
    val onRefresh: () -> Unit = {},
    val onReconnected: () -> Unit = {},
    val onImport: () -> Unit = {},
    val onDismissError: () -> Unit = {},
    val onOpenSettings: () -> Unit = {},
)

/** The reading lists of a MangaUpdates account, or the way to sign in to one. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ListsScreen(
    state: ListsUiState,
    entries: LazyPagingItems<ListEntry>,
    selectedSeriesId: Long?,
    actions: ListsActions,
    modifier: Modifier = Modifier,
) {
    ReconnectEffect(isOffline = state.isOffline) {
        actions.onReconnected()
        entries.retry()
    }

    Scaffold(
        modifier = modifier,
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text(stringResource(R.string.lists_title)) },
                actions = { ListsMenu(isSignedIn = state.account is AccountState.SignedIn, actions = actions) },
            )
        },
    ) { contentPadding ->
        val contentModifier = Modifier.fillMaxSize().padding(contentPadding)
        when (state.account) {
            null -> LoadingPane(messageRes = R.string.lists_loading, modifier = contentModifier)

            is AccountState.SignedOut -> {
                SignedOutPane(
                    hasExpired = state.account.hasExpired,
                    onSignIn = actions.onSignIn,
                    modifier = contentModifier,
                )
            }

            is AccountState.SignedIn -> {
                when (state.lists) {
                    SectionState.Loading -> LoadingPane(messageRes = R.string.lists_loading, modifier = contentModifier)

                    is SectionState.Failed -> {
                        ErrorPane(error = state.lists.error, onRetry = actions.onRefresh, modifier = contentModifier)
                    }

                    is SectionState.Loaded -> {
                        ListsContent(
                            state = state,
                            lists = state.lists.value,
                            entries = entries,
                            selectedSeriesId = selectedSeriesId,
                            actions = actions,
                            modifier = contentModifier,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ListsMenu(
    isSignedIn: Boolean,
    actions: ListsActions,
) {
    var isOpen by remember { mutableStateOf(false) }

    fun choose(action: () -> Unit) {
        isOpen = false
        action()
    }

    Box {
        IconButton(onClick = { isOpen = true }) {
            Icon(imageVector = Icons.Outlined.MoreVert, contentDescription = stringResource(R.string.action_more))
        }
        DropdownMenu(expanded = isOpen, onDismissRequest = { isOpen = false }) {
            if (isSignedIn) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.action_refresh)) },
                    onClick = { choose(actions.onRefresh) },
                )
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.import_title)) },
                    onClick = { choose(actions.onImport) },
                )
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.action_sign_out)) },
                    onClick = { choose(actions.onSignOut) },
                )
            }
            DropdownMenuItem(
                text = { Text(stringResource(R.string.settings_title)) },
                onClick = { choose(actions.onOpenSettings) },
            )
        }
    }
}

@Composable
private fun SignedOutPane(
    hasExpired: Boolean,
    onSignIn: () -> Unit,
    modifier: Modifier = Modifier,
) {
    MessagePane(
        icon = Icons.AutoMirrored.Outlined.FormatListBulleted,
        titleRes = if (hasExpired) R.string.lists_expired_title else R.string.lists_signed_out_title,
        modifier = modifier,
        messageRes = if (hasExpired) R.string.lists_expired_message else R.string.lists_signed_out_message,
        action = {
            Button(onClick = onSignIn) { Text(stringResource(R.string.action_sign_in)) }
        },
    )
}

@Composable
private fun ListsContent(
    state: ListsUiState,
    lists: List<ReadingList>,
    entries: LazyPagingItems<ListEntry>,
    selectedSeriesId: Long?,
    actions: ListsActions,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier) {
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(lists, key = ReadingList::id) { list ->
                FilterChip(
                    selected = list.id == state.selectedListId,
                    onClick = { actions.onListSelected(list.id) },
                    label = { Text(list.title) },
                )
            }
        }
        if (state.changeError != null) {
            InlineErrorBanner(
                error = state.changeError,
                onAction = actions.onDismissError,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                actionLabelRes = R.string.action_close,
            )
        }
        PagedList(
            pages = entries,
            key = ListEntry::seriesId,
            texts =
            PagedListTexts(
                loadingRes = R.string.lists_loading,
                emptyRes = R.string.lists_empty,
                emptyIcon = Icons.AutoMirrored.Outlined.FormatListBulleted,
            ),
            modifier = Modifier.weight(1f).fillMaxWidth(),
        ) { entry ->
            if (contentRestriction(entry.genres, state.showsAdultTitles) == null) {
                EntryRow(
                    entry = entry,
                    chapter = state.chapters[entry.seriesId] ?: entry.chapter,
                    isSelected = entry.seriesId == selectedSeriesId,
                    actions = actions,
                )
            } else {
                // The entry is the user's own, so the list says that something
                // is missing instead of leaving it out.
                Text(
                    text = stringResource(R.string.lists_hidden_entry),
                    modifier = Modifier.padding(16.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun EntryRow(
    entry: ListEntry,
    chapter: Int?,
    isSelected: Boolean,
    actions: ListsActions,
) {
    Row(
        modifier =
        Modifier
            .fillMaxWidth()
            .clickable { actions.onSeriesSelected(entry.seriesId) }
            .semantics { selected = isSelected }
            .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SeriesCover(
            url = entry.coverUrl,
            contentDescription = null,
            modifier = Modifier.size(width = 56.dp, height = 80.dp),
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = entry.title,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text =
                if (entry.latestChapter != null) {
                    stringResource(R.string.lists_progress_of, chapter ?: 0, entry.latestChapter)
                } else {
                    stringResource(R.string.lists_progress, chapter ?: 0)
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        val nextChapter = (chapter ?: 0) + 1
        val description = stringResource(R.string.lists_read_next, nextChapter, entry.title)
        FilledTonalButton(
            onClick = { actions.onChapterChanged(entry, nextChapter) },
            modifier = Modifier.semantics { contentDescription = description },
        ) {
            Text(stringResource(R.string.lists_plus_one))
        }
    }
}
