package com.kiroku.app.feature.lists

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kiroku.app.R
import com.kiroku.app.core.designsystem.ActionChip
import com.kiroku.app.core.designsystem.BarButton
import com.kiroku.app.core.designsystem.ChoiceMenu
import com.kiroku.app.core.designsystem.MenuChoice
import com.kiroku.app.core.designsystem.OpeningChip
import com.kiroku.app.core.designsystem.PAGE_PADDING
import com.kiroku.app.core.designsystem.raisedFieldColors
import com.kiroku.app.core.model.ListSort

/** Puts the open list in another order, and finds titles on it. While [searchText] is not null, its field takes the place of the rest. */
@Composable
internal fun ListTools(
    sort: ListSort?,
    canSort: Boolean,
    searchText: String?,
    onSortSelected: (ListSort) -> Unit,
    onSearchChanged: (String?) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (searchText != null) {
        ListSearchField(text = searchText, onTextChanged = onSearchChanged, modifier = modifier)
        return
    }
    LazyRow(
        modifier = modifier,
        contentPadding = PaddingValues(horizontal = PAGE_PADDING),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item(key = "sort") { ListSortChip(sort = sort, isEnabled = canSort, onSortSelected = onSortSelected) }
        item(key = "find") {
            ActionChip(
                label = stringResource(R.string.credits_find_in_list),
                iconRes = R.drawable.ic_search,
                onClick = { onSearchChanged("") },
            )
        }
    }
}

@Composable
private fun ListSortChip(
    sort: ListSort?,
    isEnabled: Boolean,
    onSortSelected: (ListSort) -> Unit,
) {
    var isMenuOpen by remember { mutableStateOf(false) }
    // The box anchors the menu to the chip.
    Box {
        OpeningChip(
            label =
            if (sort == null) {
                stringResource(R.string.search_sort)
            } else {
                stringResource(R.string.search_sort_selected, stringResource(sort.labelRes))
            },
            // A list always has an order, so none of them stands out.
            selected = false,
            onClick = { isMenuOpen = true },
            iconRes = R.drawable.ic_sort,
            isEnabled = isEnabled,
        )
        ChoiceMenu(
            isOpen = isMenuOpen,
            choices =
            ListSort.entries.map { option ->
                MenuChoice(
                    text = stringResource(option.labelRes),
                    isSelected = option == sort,
                    onSelected = { onSortSelected(option) },
                )
            },
            onClose = { isMenuOpen = false },
            label = stringResource(R.string.lists_sort_hint),
        )
    }
}

@Composable
private fun ListSearchField(
    text: String,
    onTextChanged: (String?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val keyboardController = LocalSoftwareKeyboardController.current
    val focusRequester = remember { FocusRequester() }
    val label = stringResource(R.string.credits_find_in_list)
    // Only for the tap that opened the field. Coming back to the tab must not open the keyboard.
    LaunchedEffect(Unit) { if (text.isEmpty()) focusRequester.requestFocus() }
    TextField(
        value = text,
        onValueChange = onTextChanged,
        modifier =
        modifier
            .fillMaxWidth()
            .padding(horizontal = PAGE_PADDING)
            .focusRequester(focusRequester)
            // The placeholder disappears with the first letter.
            .semantics { contentDescription = label },
        placeholder = { Text(text = label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        leadingIcon = { Icon(painter = painterResource(R.drawable.ic_search), contentDescription = null) },
        trailingIcon = {
            BarButton(
                iconRes = R.drawable.ic_close,
                label = stringResource(R.string.lists_find_close),
                onClick = { onTextChanged(null) },
            )
        },
        keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, imeAction = ImeAction.Search),
        // The list is searched while typing, so this only makes room for the results.
        keyboardActions = KeyboardActions(onSearch = { keyboardController?.hide() }),
        singleLine = true,
        shape = CircleShape,
        colors = raisedFieldColors(),
    )
}

@get:StringRes
private val ListSort.labelRes: Int
    get() =
        when (this) {
            ListSort.TITLE -> R.string.search_sort_title
            ListSort.UNREAD -> R.string.list_sort_unread
            ListSort.LATEST_RELEASE -> R.string.list_sort_release
            ListSort.DATE_CHANGED -> R.string.list_sort_changed
            ListSort.OWN_SCORE -> R.string.list_sort_own_score
            ListSort.RATING -> R.string.search_sort_rating
            ListSort.PRIORITY -> R.string.list_sort_priority
        }
