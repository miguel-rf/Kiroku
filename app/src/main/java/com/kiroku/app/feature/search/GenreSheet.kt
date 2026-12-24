package com.kiroku.app.feature.search

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.kiroku.app.R
import com.kiroku.app.core.designsystem.MainButton
import com.kiroku.app.core.designsystem.QuietText
import com.kiroku.app.core.designsystem.SectionHeading
import com.kiroku.app.core.designsystem.TagFlow
import com.kiroku.app.core.designsystem.ToggleChip
import com.kiroku.app.core.model.Genres
import kotlinx.coroutines.launch

/** All genres at a glance. The sheet stays open, because several genres can be combined. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun GenreSheet(
    selectedGenres: Set<String>,
    includesAdult: Boolean,
    onGenreToggled: (String) -> Unit,
    onClosed: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val sheetState =
        rememberBottomSheetState(
            initialValue = SheetValue.Hidden,
            enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
        )
    ModalBottomSheet(onDismissRequest = onClosed, sheetState = sheetState) {
        Column(
            modifier =
            Modifier
                .verticalScroll(rememberScrollState())
                .padding(start = 24.dp, end = 24.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SectionHeading(stringResource(R.string.filter_genres_title))
            QuietText(stringResource(R.string.filter_genres_hint))
            TagFlow {
                Genres.browsable(includesAdult).forEach { genre ->
                    ToggleChip(
                        label = genre,
                        selected = genre in selectedGenres,
                        onClick = { onGenreToggled(genre) },
                    )
                }
            }
            MainButton(
                text = stringResource(R.string.filter_genres_done),
                onClick = { scope.launch { sheetState.hide() }.invokeOnCompletion { onClosed() } },
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}
