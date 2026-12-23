package com.kiroku.app.core.designsystem

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TextFieldColors
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable

/** Text fields are as bright as rows and cards. The usual colour would vanish on the page behind them. */
@Composable
fun raisedFieldColors(): TextFieldColors {
    val container = MaterialTheme.colorScheme.raised
    return TextFieldDefaults.tonalColors().copy(
        focusedContainerColor = container,
        unfocusedContainerColor = container,
        disabledContainerColor = container,
    )
}
