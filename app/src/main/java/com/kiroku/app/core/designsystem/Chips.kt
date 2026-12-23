package com.kiroku.app.core.designsystem

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.size
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import com.kiroku.app.R

/** A choice that is on or off. A tick says so as well, so it does not depend on colour alone. */
@Composable
fun ToggleChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label) },
        shapes = FilterChipDefaults.shapes(),
        modifier = modifier,
        leadingIcon =
        if (selected) {
            { ChipIcon(R.drawable.ic_check) }
        } else {
            null
        },
    )
}

/** Leads to a larger choice, and shows what was chosen there. */
@Composable
fun OpeningChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    @DrawableRes iconRes: Int? = null,
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label) },
        shapes = FilterChipDefaults.shapes(),
        modifier = modifier,
        leadingIcon = iconRes?.let { { ChipIcon(it) } },
        trailingIcon = { ChipIcon(R.drawable.ic_expand) },
    )
}

@Composable
private fun ChipIcon(
    @DrawableRes iconRes: Int,
) {
    Icon(
        painter = painterResource(iconRes),
        contentDescription = null,
        modifier = Modifier.size(FilterChipDefaults.IconSize),
    )
}
