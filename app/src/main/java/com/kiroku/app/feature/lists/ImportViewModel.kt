package com.kiroku.app.feature.lists

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kiroku.app.core.common.SectionState
import com.kiroku.app.core.common.UiError
import com.kiroku.app.core.common.loadSection
import com.kiroku.app.core.common.toUiError
import com.kiroku.app.core.model.ReadingList
import com.kiroku.app.data.repository.ReadingListRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class ImportUiState(
    val lists: SectionState<List<ReadingList>> = SectionState.Loading,
    val selectedListId: Long? = null,
    val isImporting: Boolean = false,
    // How many titles were sent, once that has worked.
    val importedCount: Int? = null,
    val error: UiError? = null,
)

class ImportViewModel(
    private val repository: ReadingListRepository,
) : ViewModel() {
    private val mutableState = MutableStateFlow(ImportUiState())

    val uiState: StateFlow<ImportUiState> = mutableState.asStateFlow()

    init {
        loadLists()
    }

    fun loadLists() {
        mutableState.update { it.copy(lists = SectionState.Loading) }
        viewModelScope.launch {
            val lists = loadSection { repository.lists() }
            mutableState.update { state ->
                state.copy(
                    lists = lists,
                    selectedListId = (lists as? SectionState.Loaded)?.value?.firstOrNull()?.id,
                )
            }
        }
    }

    fun selectList(listId: Long) {
        mutableState.update { it.copy(selectedListId = listId) }
    }

    fun importTitles(titles: List<String>) {
        val listId = uiState.value.selectedListId ?: return
        if (uiState.value.isImporting || titles.isEmpty()) return
        mutableState.update { it.copy(isImporting = true, importedCount = null, error = null) }
        viewModelScope.launch {
            val error =
                try {
                    // Leaving the screen must not stop a request that is already changing the list.
                    withContext(NonCancellable) { repository.importTitles(listId, titles) }
                    null
                } catch (failure: CancellationException) {
                    throw failure
                } catch (failure: Throwable) {
                    failure.toUiError()
                }
            mutableState.update {
                it.copy(isImporting = false, importedCount = titles.size.takeIf { error == null }, error = error)
            }
        }
    }
}

/** One title per line, without blank lines and repetitions. */
internal fun String.toImportTitles(): List<String> = lines()
    .map(String::trim)
    .filter(String::isNotEmpty)
    .distinctBy(String::lowercase)
