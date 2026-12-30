package com.kiroku.app.core.designsystem

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenuGroup
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.DropdownMenuPopup
import androidx.compose.material3.Icon
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.SelectableDropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.kiroku.app.R

class MenuChoice(
    val text: String,
    val isSelected: Boolean,
    val onSelected: () -> Unit,
)

/** Something a menu does, such as taking a choice back. */
class MenuAction(
    val text: String,
    @param:DrawableRes val iconRes: Int,
    val onSelected: () -> Unit,
)

/**
 * A menu from which one thing is chosen. It closes with the choice, and a long one scrolls. A
 * [label] above the choices says what somebody should know before choosing.
 */
@Composable
fun ChoiceMenu(
    isOpen: Boolean,
    choices: List<MenuChoice>,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    label: String? = null,
    action: MenuAction? = null,
) {
    DropdownMenuPopup(expanded = isOpen, onDismissRequest = onClose, modifier = modifier) {
        val groupCount = if (action == null) 1 else 2
        DropdownMenuGroup(
            shapes = MenuDefaults.groupShape(index = 0, count = groupCount),
            modifier = Modifier.heightIn(max = MAX_MENU_HEIGHT).verticalScroll(rememberScrollState()),
        ) {
            if (label != null) MenuDefaults.DropdownMenuGroupLabel { Text(label) }
            choices.forEachIndexed { index, choice ->
                SelectableDropdownMenuItem(
                    selected = choice.isSelected,
                    onClick = {
                        onClose()
                        choice.onSelected()
                    },
                    text = { Text(choice.text) },
                    shapes = MenuDefaults.itemShape(index = index, count = choices.size),
                    // Keeps the texts below each other, whichever of them has the tick.
                    leadingIcon = { Spacer(Modifier.size(MenuDefaults.LeadingIconSize)) },
                    selectedLeadingIcon = { MenuIcon(R.drawable.ic_check) },
                )
            }
        }
        if (action != null) {
            Spacer(Modifier.height(MenuDefaults.GroupSpacing))
            DropdownMenuGroup(shapes = MenuDefaults.groupShape(index = 1, count = groupCount)) {
                ActionItem(action = action, shape = MenuDefaults.standaloneItemShape, onClose = onClose)
            }
        }
    }
}

/** A button in a bar that opens a menu, for what is done too seldom to have a button of its own. */
@Composable
fun BarMenu(
    label: String,
    actions: List<MenuAction>,
    modifier: Modifier = Modifier,
) {
    var isOpen by remember { mutableStateOf(false) }
    // The box anchors the menu to the button.
    Box(modifier = modifier) {
        BarButton(iconRes = R.drawable.ic_more, label = label, onClick = { isOpen = true })
        DropdownMenuPopup(expanded = isOpen, onDismissRequest = { isOpen = false }) {
            DropdownMenuGroup(shapes = MenuDefaults.groupShape(index = 0, count = 1)) {
                actions.forEachIndexed { index, action ->
                    ActionItem(
                        action = action,
                        shape = MenuDefaults.itemShape(index = index, count = actions.size).shape,
                        onClose = { isOpen = false },
                    )
                }
            }
        }
    }
}

@Composable
private fun ActionItem(
    action: MenuAction,
    shape: Shape,
    onClose: () -> Unit,
) {
    DropdownMenuItem(
        onClick = {
            onClose()
            action.onSelected()
        },
        text = { Text(action.text) },
        shape = shape,
        leadingIcon = { MenuIcon(action.iconRes) },
    )
}

@Composable
private fun MenuIcon(
    @DrawableRes iconRes: Int,
) {
    Icon(
        painter = painterResource(iconRes),
        contentDescription = null,
        modifier = Modifier.size(MenuDefaults.LeadingIconSize),
    )
}

// Enough for the orders of a list with what stands above them.
private val MAX_MENU_HEIGHT = 400.dp
