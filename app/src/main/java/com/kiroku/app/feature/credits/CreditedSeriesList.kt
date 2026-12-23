package com.kiroku.app.feature.credits

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.kiroku.app.R
import com.kiroku.app.core.designsystem.DetailRow
import com.kiroku.app.core.designsystem.QuietText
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
        contentPadding = PaddingValues(top = 8.dp, bottom = 24.dp),
    ) {
        header()
        if (series.size >= SEARCHABLE_SIZE) {
            item(key = "find") {
                OutlinedTextField(
                    value = wanted,
                    onValueChange = { wanted = it },
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                    label = { Text(stringResource(R.string.credits_find_in_list)) },
                    leadingIcon = { Icon(imageVector = Icons.Outlined.Search, contentDescription = null) },
                    keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, imeAction = ImeAction.Done),
                    singleLine = true,
                )
            }
        }
        if (shown.isEmpty() && series.isNotEmpty()) {
            item(key = "nothing-found") {
                QuietText(
                    text = stringResource(R.string.credits_nothing_found),
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                )
            }
        }
        items(shown, key = CreditedSeries::id) { entry ->
            DetailRow(
                title = entry.title,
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
