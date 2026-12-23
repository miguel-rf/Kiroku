package com.kiroku.app.feature.lists

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.kiroku.app.R
import com.kiroku.app.core.common.SectionState
import com.kiroku.app.core.designsystem.ErrorPane
import com.kiroku.app.core.designsystem.InlineErrorBanner
import com.kiroku.app.core.designsystem.LoadingPane
import com.kiroku.app.core.designsystem.MainButton
import com.kiroku.app.core.designsystem.NoticeBanner
import com.kiroku.app.core.designsystem.PAGE_PADDING
import com.kiroku.app.core.designsystem.PageScaffold
import com.kiroku.app.core.designsystem.ScreenTopBar
import com.kiroku.app.core.designsystem.Section
import com.kiroku.app.core.designsystem.TagFlow
import com.kiroku.app.core.designsystem.ToggleChip
import com.kiroku.app.core.designsystem.raisedFieldColors
import com.kiroku.app.core.model.ReadingList
import com.kiroku.app.data.repository.ReadingListRepository

class ImportActions(
    val onListSelected: (Long) -> Unit = {},
    val onImport: (List<String>) -> Unit = {},
    val onRetryLists: () -> Unit = {},
)

/** Adds many series to a list at once from pasted titles. */
@Composable
fun ImportScreen(
    state: ImportUiState,
    actions: ImportActions,
    onBack: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    PageScaffold(
        modifier = modifier,
        topBar = {
            ScreenTopBar(
                title = stringResource(R.string.import_title),
                onBack = onBack,
                scrollBehavior = scrollBehavior,
            )
        },
    ) { contentPadding ->
        val contentModifier = Modifier.fillMaxSize().padding(contentPadding)
        when (state.lists) {
            SectionState.Loading -> LoadingPane(messageRes = R.string.lists_loading, modifier = contentModifier)

            is SectionState.Failed -> {
                ErrorPane(error = state.lists.error, onRetry = actions.onRetryLists, modifier = contentModifier)
            }

            is SectionState.Loaded -> {
                ImportForm(
                    state = state,
                    lists = state.lists.value,
                    actions = actions,
                    modifier = contentModifier.imePadding().nestedScroll(scrollBehavior.nestedScrollConnection),
                )
            }
        }
    }
}

@Composable
private fun ImportForm(
    state: ImportUiState,
    lists: List<ReadingList>,
    actions: ImportActions,
    modifier: Modifier = Modifier,
) {
    var text by rememberSaveable { mutableStateOf("") }
    val titles = remember(text) { text.toImportTitles() }
    val isTooLong = titles.size > ReadingListRepository.MAX_IMPORT_SIZE
    Column(
        modifier =
        modifier
            .verticalScroll(rememberScrollState())
            .padding(horizontal = PAGE_PADDING, vertical = 8.dp)
            .widthIn(max = FORM_WIDTH),
        verticalArrangement = Arrangement.spacedBy(24.dp),
    ) {
        Text(text = stringResource(R.string.import_explanation), style = MaterialTheme.typography.bodyLarge)
        Section(title = stringResource(R.string.import_target)) {
            TagFlow {
                lists.forEach { list ->
                    ToggleChip(
                        label = list.title,
                        selected = list.id == state.selectedListId,
                        onClick = { actions.onListSelected(list.id) },
                    )
                }
            }
        }
        TextField(
            value = text,
            onValueChange = { text = it },
            modifier = Modifier.fillMaxWidth(),
            enabled = !state.isImporting,
            label = { Text(stringResource(R.string.import_titles)) },
            supportingText = {
                Text(stringResource(R.string.import_count, titles.size, ReadingListRepository.MAX_IMPORT_SIZE))
            },
            isError = isTooLong,
            keyboardOptions = KeyboardOptions(autoCorrectEnabled = false),
            minLines = 6,
            maxLines = 12,
            shape = MaterialTheme.shapes.large,
            colors = raisedFieldColors(),
        )
        if (state.error != null) {
            InlineErrorBanner(error = state.error, onAction = { actions.onImport(titles) })
        }
        if (state.importedCount != null) {
            NoticeBanner(pluralStringResource(R.plurals.import_done, state.importedCount, state.importedCount))
        }
        MainButton(
            text = stringResource(R.string.import_action),
            onClick = { actions.onImport(titles) },
            modifier = Modifier.fillMaxWidth(),
            isEnabled = titles.isNotEmpty() && !isTooLong,
            isBusy = state.isImporting,
        )
    }
}

private val FORM_WIDTH = 560.dp
