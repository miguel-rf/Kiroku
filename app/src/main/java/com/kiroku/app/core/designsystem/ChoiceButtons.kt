package com.kiroku.app.core.designsystem

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics

/** One button of [ChoiceButtons]. */
class ButtonChoice(
    val key: Any,
    val text: String,
    val isSelected: Boolean,
    val onSelected: () -> Unit,
)

/** Choices as one row of buttons, of which one is always pressed. The row scrolls up to the edge of the page. */
@Composable
fun ChoiceButtons(
    choices: List<ButtonChoice>,
    modifier: Modifier = Modifier,
) {
    val rowState = rememberLazyListState()
    val selectedIndex = choices.indexOfFirst(ButtonChoice::isSelected)
    // The pressed button can be a new one at the end of the row, or one from an earlier visit.
    LaunchedEffect(selectedIndex, choices.size) {
        val isInSight = rowState.layoutInfo.visibleItemsInfo.any { it.index == selectedIndex }
        if (selectedIndex >= 0 && !isInSight) rowState.animateScrollToItem(selectedIndex)
    }
    LazyRow(
        modifier = modifier.selectableGroup(),
        state = rowState,
        contentPadding = PaddingValues(horizontal = PAGE_PADDING),
        horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
    ) {
        itemsIndexed(choices, key = { _, choice -> choice.key }) { index, choice ->
            ToggleButton(
                checked = choice.isSelected,
                onCheckedChange = { choice.onSelected() },
                modifier = Modifier.semantics { role = Role.RadioButton },
                shapes =
                when (index) {
                    0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                    choices.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                    else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                },
                colors = ToggleButtonDefaults.colors(containerColor = MaterialTheme.colorScheme.raised),
            ) {
                Text(choice.text)
            }
        }
    }
}
