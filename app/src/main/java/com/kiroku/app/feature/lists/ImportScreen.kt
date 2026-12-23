package com.kiroku.app.feature.lists

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.kiroku.app.R
import com.kiroku.app.core.common.SectionState
import com.kiroku.app.core.designsystem.ErrorPane
import com.kiroku.app.core.designsystem.InlineErrorBanner
import com.kiroku.app.core.designsystem.LoadingPane
import com.kiroku.app.core.designsystem.ScreenTopBar
import com.kiroku.app.core.designsystem.Section
import com.kiroku.app.core.designsystem.WrappingRow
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
    Scaffold(
        modifier = modifier,
        topBar = { ScreenTopBar(title = stringResource(R.string.import_title), onBack = onBack) },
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
                    modifier = contentModifier.imePadding(),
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
        modifier = modifier.verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(text = stringResource(R.string.import_explanation), style = MaterialTheme.typography.bodyLarge)
        Section(title = stringResource(R.string.import_target)) {
            WrappingRow(modifier = Modifier.fillMaxWidth(), verticalSpacing = 0.dp) {
                lists.forEach { list ->
                    FilterChip(
                        selected = list.id == state.selectedListId,
                        onClick = { actions.onListSelected(list.id) },
                        label = { Text(list.title) },
                    )
                }
            }
        }
        OutlinedTextField(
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
        )
        if (state.error != null) {
            InlineErrorBanner(error = state.error, onAction = { actions.onImport(titles) })
        }
        if (state.importedCount != null) {
            Text(
                text = pluralStringResource(R.plurals.import_done, state.importedCount, state.importedCount),
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                style = MaterialTheme.typography.bodyLarge,
            )
        }
        Button(
            onClick = { actions.onImport(titles) },
            modifier = Modifier.fillMaxWidth(),
            enabled = titles.isNotEmpty() && !isTooLong && !state.isImporting,
        ) {
            Text(stringResource(R.string.import_action))
        }
        if (state.isImporting) LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
    }
}
