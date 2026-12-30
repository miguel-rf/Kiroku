package com.kiroku.app.feature.lists

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.ListItemShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.paging.LoadState
import androidx.paging.compose.LazyPagingItems
import com.kiroku.app.R
import com.kiroku.app.core.common.SectionState
import com.kiroku.app.core.designsystem.ButtonChoice
import com.kiroku.app.core.designsystem.ChoiceButtons
import com.kiroku.app.core.designsystem.DetailRow
import com.kiroku.app.core.designsystem.ErrorPane
import com.kiroku.app.core.designsystem.InlineErrorBanner
import com.kiroku.app.core.designsystem.LoadingPane
import com.kiroku.app.core.designsystem.MainButton
import com.kiroku.app.core.designsystem.MessagePane
import com.kiroku.app.core.designsystem.PAGE_PADDING
import com.kiroku.app.core.designsystem.PageScaffold
import com.kiroku.app.core.designsystem.PageScrollState
import com.kiroku.app.core.designsystem.PagedList
import com.kiroku.app.core.designsystem.PagedListTexts
import com.kiroku.app.core.designsystem.ReconnectEffect
import com.kiroku.app.core.designsystem.RefreshButton
import com.kiroku.app.core.designsystem.SeriesRow
import com.kiroku.app.core.designsystem.SettingsButton
import com.kiroku.app.core.designsystem.TabTopBar
import com.kiroku.app.core.designsystem.rememberPageScrollState
import com.kiroku.app.core.model.ListEntry
import com.kiroku.app.core.model.ListKind
import com.kiroku.app.core.model.ListSort
import com.kiroku.app.core.model.ReadingList
import com.kiroku.app.core.model.contentRestriction
import com.kiroku.app.data.repository.AccountState
import kotlinx.coroutines.delay

class ListsActions(
    val onSignIn: () -> Unit = {},
    val onListSelected: (Long) -> Unit = {},
    val onSortSelected: (ListSort) -> Unit = {},
    val onSearchChanged: (String?) -> Unit = {},
    val onListCreated: (String, ListKind) -> Unit = { _, _ -> },
    val onListRenamed: (String) -> Unit = {},
    val onListDeleted: () -> Unit = {},
    val onSeriesSelected: (Long) -> Unit = {},
    val onCoverMissing: (Long) -> Unit = {},
    val onChapterChanged: (ListEntry, Int) -> Unit = { _, _ -> },
    val onRefresh: () -> Unit = {},
    val onReconnected: () -> Unit = {},
    val onImport: () -> Unit = {},
    val onDismissError: () -> Unit = {},
    val onOpenSettings: () -> Unit = {},
)

/**
 * The reading lists of a MangaUpdates account, or the way to sign in to one. [searchText] is what
 * somebody looks for in the open list, or null while nobody does.
 */
@Composable
fun ListsScreen(
    state: ListsUiState,
    entries: LazyPagingItems<ListEntry>,
    selectedSeriesId: Long?,
    actions: ListsActions,
    modifier: Modifier = Modifier,
    searchText: String? = null,
    scrollState: PageScrollState = rememberPageScrollState(),
) {
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior(scrollState.topBar)
    val isRefreshing = state.isReloading || entries.loadState.refresh is LoadState.Loading
    ReconnectEffect(isOffline = state.isOffline) {
        actions.onReconnected()
        entries.retry()
    }

    PageScaffold(
        modifier = modifier,
        topBar = {
            val account = state.account as? AccountState.SignedIn
            TabTopBar(
                title = stringResource(R.string.lists_title),
                scrollBehavior = scrollBehavior,
                subtitle = account?.let { stringResource(R.string.lists_account, it.username) },
                actions = {
                    if (account != null) RefreshButton(onClick = actions.onRefresh, isEnabled = !isRefreshing)
                    SettingsButton(onClick = actions.onOpenSettings)
                    if (account != null) ListsMenu(selectedList = state.selectedList, actions = actions)
                },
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
                            searchText = searchText,
                            selectedSeriesId = selectedSeriesId,
                            isRefreshing = isRefreshing,
                            actions = actions,
                            topBar = scrollBehavior.nestedScrollConnection,
                            scrollState = scrollState,
                            modifier = contentModifier.consumeWindowInsets(contentPadding).imePadding(),
                        )
                    }
                }
            }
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
        iconRes = R.drawable.ic_bookmarks,
        titleRes = if (hasExpired) R.string.lists_expired_title else R.string.lists_signed_out_title,
        modifier = modifier,
        messageRes = if (hasExpired) R.string.lists_expired_message else R.string.lists_signed_out_message,
        action = { MainButton(text = stringResource(R.string.action_sign_in), onClick = onSignIn) },
    )
}

@Composable
private fun ListsContent(
    state: ListsUiState,
    lists: List<ReadingList>,
    entries: LazyPagingItems<ListEntry>,
    searchText: String?,
    selectedSeriesId: Long?,
    isRefreshing: Boolean,
    actions: ListsActions,
    topBar: NestedScrollConnection,
    scrollState: PageScrollState,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier) {
        ChoiceButtons(
            choices =
            lists.map { list ->
                ButtonChoice(
                    key = list.id,
                    text = list.title,
                    isSelected = list.id == state.selectedListId,
                    onSelected = { actions.onListSelected(list.id) },
                )
            },
        )
        ListTools(
            sort = state.selectedList?.sort,
            canSort = state.selectedList != null && !state.isChangingLists,
            searchText = searchText,
            onSortSelected = actions.onSortSelected,
            onSearchChanged = actions.onSearchChanged,
        )
        if (state.isChangingLists) {
            LinearWavyProgressIndicator(
                modifier = Modifier.fillMaxWidth().padding(horizontal = PAGE_PADDING, vertical = 4.dp),
            )
        }
        if (state.changeError != null) {
            InlineErrorBanner(
                error = state.changeError,
                onAction = actions.onDismissError,
                modifier = Modifier.padding(horizontal = PAGE_PADDING, vertical = 8.dp),
                actionLabelRes = R.string.action_close,
            )
        }
        PagedList(
            pages = entries,
            key = ListEntry::seriesId,
            texts =
            PagedListTexts(
                loadingRes = R.string.lists_loading,
                emptyRes = if (searchText.isNullOrBlank()) R.string.lists_empty else R.string.credits_nothing_found,
                emptyIconRes = if (searchText.isNullOrBlank()) R.drawable.ic_bookmarks else R.drawable.ic_search_off,
            ),
            topBar = topBar,
            modifier = Modifier.weight(1f).fillMaxWidth(),
            listState = scrollState.list,
            isRefreshing = isRefreshing,
            onRefresh = actions.onRefresh,
        ) { entry, shapes ->
            val summary = state.summaries[entry.seriesId]
            if (summary == null) {
                // Asks once more when the connection is back or the list was loaded again.
                LaunchedEffect(entry.seriesId, state.isOffline, state.isReloading) {
                    // A row that only flies past is gone before this ends.
                    delay(FLYING_PAST_MILLIS)
                    actions.onCoverMissing(entry.seriesId)
                }
            }
            if (contentRestriction(summary?.genres.orEmpty(), state.showsAdultTitles) == null) {
                EntryRow(
                    entry = entry,
                    coverUrl = summary?.cover?.smallUrl,
                    chapter = state.chapters[entry.seriesId] ?: entry.chapter ?: 0,
                    shapes = shapes,
                    isSelected = selectedSeriesId?.let { it == entry.seriesId },
                    actions = actions,
                )
            } else {
                // The entry is the user's own, so the list says that something
                // is missing instead of leaving it out.
                DetailRow(
                    title = stringResource(R.string.lists_hidden_entry),
                    shapes = shapes,
                    leadingIconRes = R.drawable.ic_visibility_off,
                )
            }
        }
    }
}

@Composable
private fun EntryRow(
    entry: ListEntry,
    coverUrl: String?,
    chapter: Int,
    shapes: ListItemShapes,
    isSelected: Boolean?,
    actions: ListsActions,
) {
    SeriesRow(
        title = entry.title,
        coverUrl = coverUrl,
        shapes = shapes,
        onClick = { actions.onSeriesSelected(entry.seriesId) },
        isSelected = isSelected,
        trailingContent = {
            val nextChapter = chapter + 1
            val description = stringResource(R.string.lists_read_next, nextChapter, entry.title)
            FilledTonalButton(
                onClick = { actions.onChapterChanged(entry, nextChapter) },
                shapes = ButtonDefaults.shapes(),
                modifier = Modifier.semantics { contentDescription = description },
            ) {
                Text(stringResource(R.string.lists_plus_one))
            }
        },
    ) {
        Column(
            modifier = Modifier.padding(top = 2.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            val latestChapter = entry.latestChapter?.takeIf { it > 0 }
            // Members can be further than the newest release that MangaUpdates knows.
            if (latestChapter == null || chapter > latestChapter) {
                Text(stringResource(R.string.lists_progress, chapter))
            } else {
                Text(stringResource(R.string.lists_progress_of, chapter, latestChapter))
            }
            if (latestChapter != null) ReadingProgressBar(share = chapter / latestChapter.toFloat())
        }
    }
}

/** How much of a series is read. The text next to it says the same, so screen readers skip the bar. */
@Composable
private fun ReadingProgressBar(share: Float) {
    val shownShare by
        animateFloatAsState(
            targetValue = share.coerceIn(0f, 1f),
            animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
            label = "reading progress",
        )
    LinearProgressIndicator(
        progress = { shownShare },
        modifier = Modifier.fillMaxWidth().clearAndSetSemantics {},
    )
}

private const val FLYING_PAST_MILLIS = 150L
