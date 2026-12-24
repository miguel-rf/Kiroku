package com.kiroku.app.core.designsystem

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource

/** The one action a screen is about. It is larger than the other buttons and says when it is at work. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun MainButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isEnabled: Boolean = true,
    isBusy: Boolean = false,
) {
    val height = ButtonDefaults.MediumContainerHeight
    Button(
        onClick = onClick,
        shapes = ButtonDefaults.shapesFor(height),
        modifier = modifier.heightIn(min = height),
        enabled = isEnabled && !isBusy,
        contentPadding = ButtonDefaults.contentPaddingFor(height),
    ) {
        if (isBusy) {
            LoadingIndicator(
                modifier = Modifier.size(ButtonDefaults.iconSizeFor(height)),
                color = LocalContentColor.current,
            )
            Spacer(Modifier.width(ButtonDefaults.iconSpacingFor(height)))
        }
        Text(text = text, style = ButtonDefaults.textStyleFor(height))
    }
}

/** An action that follows a text. Its words begin at the same edge as that text. */
@Composable
fun MoreButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val padding = ButtonDefaults.TextButtonContentPadding
    TextButton(
        onClick = onClick,
        shapes = ButtonDefaults.shapes(),
        modifier = modifier.offset(x = -padding.calculateStartPadding(LocalLayoutDirection.current)),
        contentPadding = padding,
    ) {
        Text(text)
    }
}

/** An action next to the main one. */
@Composable
fun SideButton(
    text: String,
    @DrawableRes iconRes: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isEnabled: Boolean = true,
) {
    FilledTonalButton(
        onClick = onClick,
        shapes = ButtonDefaults.shapes(),
        modifier = modifier,
        enabled = isEnabled,
    ) {
        Icon(
            painter = painterResource(iconRes),
            contentDescription = null,
            modifier = Modifier.size(ButtonDefaults.SmallIconSize),
        )
        Spacer(Modifier.width(ButtonDefaults.IconSpacing))
        Text(text)
    }
}
