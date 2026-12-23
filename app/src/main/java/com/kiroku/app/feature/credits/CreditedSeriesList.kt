package com.kiroku.app.feature.credits

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.kiroku.app.R
import com.kiroku.app.core.designsystem.DetailRow
import com.kiroku.app.core.designsystem.PAGE_PADDING
import com.kiroku.app.core.designsystem.QuietText
import com.kiroku.app.core.designsystem.raisedFieldColors
import com.kiroku.app.core.model.CreditedSeries

/**
 * Rows of titles below [header], with a field to find one of them when there
 * are many. The server sends these lists whole, so finding needs no request.
 */
@Composable
internal fun CreditedSeriesList(
    series: List<CreditedSeries>,
    onSeriesSelected: (Long) -> Unit,
    modifier: Modifier = Modifier,
    header: LazyListScope.() -> Unit = {},
) {
    var wanted by rememberSaveable { mutableStateOf("") }
    val shown =
        remember(series, wanted) {
            val text = wanted.trim()
            if (text.isEmpty()) series else series.filter { it.title.contains(text, ignoreCase = true) }
        }
    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(start = PAGE_PADDING, top = 8.dp, end = PAGE_PADDING, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
    ) {
        header()
        if (series.size >= SEARCHABLE_SIZE) {
            item(key = "find") {
                TextField(
                    value = wanted,
                    onValueChange = { wanted = it },
                    modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
                    label = { Text(stringResource(R.string.credits_find_in_list)) },
                    leadingIcon = { Icon(painter = painterResource(R.drawable.ic_search), contentDescription = null) },
                    keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, imeAction = ImeAction.Done),
                    singleLine = true,
                    shape = MaterialTheme.shapes.large,
                    colors = raisedFieldColors(),
                )
            }
        }
        if (shown.isEmpty() && series.isNotEmpty()) {
            item(key = "nothing-found") { QuietText(stringResource(R.string.credits_nothing_found)) }
        }
        itemsIndexed(shown, key = { _, entry -> entry.id }) { index, entry ->
            DetailRow(
                title = entry.title,
                shapes = ListItemDefaults.segmentedShapes(index, shown.size),
                supportingText = entry.supportingText(),
                onClick = { onSeriesSelected(entry.id) },
            )
        }
    }
}

@Composable
private fun CreditedSeries.supportingText(): String? {
    val names = genres?.takeIf(List<String>::isNotEmpty)?.joinToString(stringResource(R.string.list_separator))
    return listOfNotNull(year?.toString(), names)
        .takeIf(List<String>::isNotEmpty)
        ?.joinToString(stringResource(R.string.metadata_separator))
}

private const val SEARCHABLE_SIZE = 20
