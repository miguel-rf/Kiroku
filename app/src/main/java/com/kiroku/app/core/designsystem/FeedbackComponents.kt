package com.kiroku.app.core.designsystem

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ContainedLoadingIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.kiroku.app.R
import com.kiroku.app.core.common.UiError

/** Content that can be pulled down to load it again. Screen readers offer the same as an action. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun RefreshBox(
    isRefreshing: Boolean,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val state = rememberPullToRefreshState()
    val refresh =
        CustomAccessibilityAction(stringResource(R.string.action_refresh)) {
            onRefresh()
            true
        }
    PullToRefreshBox(
        isRefreshing = isRefreshing,
        onRefresh = onRefresh,
        modifier = modifier.semantics { customActions = listOf(refresh) },
        state = state,
        indicator = {
            PullToRefreshDefaults.LoadingIndicator(
                state = state,
                isRefreshing = isRefreshing,
                modifier = Modifier.align(Alignment.TopCenter),
            )
        },
        content = content,
    )
}

/**
 * Says that saved content is on screen. Pass [onRetry] when a request also
 * failed, so one banner covers both facts instead of two saying the same thing.
 */
@Composable
fun OfflineBanner(
    modifier: Modifier = Modifier,
    onRetry: (() -> Unit)? = null,
) {
    Banner(
        iconRes = R.drawable.ic_cloud_off,
        message = stringResource(R.string.offline_banner),
        containerColor = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        modifier = modifier,
        action = onRetry?.let { { BannerButton(text = stringResource(R.string.action_retry), onClick = it) } },
    )
}

/** Something worth knowing that did not go wrong. */
@Composable
fun NoticeBanner(
    message: String,
    modifier: Modifier = Modifier,
    @DrawableRes iconRes: Int = R.drawable.ic_info,
    action: (@Composable () -> Unit)? = null,
) {
    Banner(
        iconRes = iconRes,
        message = message,
        containerColor = MaterialTheme.colorScheme.tertiaryContainer,
        contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
        modifier = modifier,
        action = action,
    )
}

@Composable
fun InlineErrorBanner(
    error: UiError,
    onAction: () -> Unit,
    modifier: Modifier = Modifier,
    @StringRes actionLabelRes: Int = R.string.action_retry,
) {
    Banner(
        iconRes = R.drawable.ic_error,
        title = stringResource(error.titleRes),
        message = stringResource(error.messageRes),
        containerColor = MaterialTheme.colorScheme.errorContainer,
        contentColor = MaterialTheme.colorScheme.onErrorContainer,
        modifier = modifier,
        action = { BannerButton(text = stringResource(actionLabelRes), onClick = onAction) },
    )
}

/** A message between the rows of a page. The action has its own line, so large text cannot squeeze it. */
@Composable
private fun Banner(
    @DrawableRes iconRes: Int,
    message: String,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier,
    title: String? = null,
    action: (@Composable () -> Unit)? = null,
) {
    Surface(
        modifier =
        modifier
            .fillMaxWidth()
            .semantics { liveRegion = LiveRegionMode.Polite },
        shape = MaterialTheme.shapes.large,
        color = containerColor,
        contentColor = contentColor,
    ) {
        Row(
            modifier =
            Modifier.padding(
                start = 16.dp,
                top = 14.dp,
                end = if (action == null) 16.dp else 8.dp,
                bottom = if (action == null) 14.dp else 4.dp,
            ),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(painter = painterResource(iconRes), contentDescription = null)
            Column(modifier = Modifier.weight(1f)) {
                if (title != null) Text(text = title, style = MaterialTheme.typography.titleMediumEmphasized)
                Text(text = message, style = MaterialTheme.typography.bodyMedium)
                if (action != null) {
                    Box(modifier = Modifier.align(Alignment.End)) { action() }
                }
            }
        }
    }
}

/** A text button in the colour of the banner around it. */
@Composable
fun BannerButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    TextButton(
        onClick = onClick,
        shapes = ButtonDefaults.shapes(),
        modifier = modifier,
        colors = ButtonDefaults.textButtonColors(contentColor = LocalContentColor.current),
    ) {
        Text(text = text, style = MaterialTheme.typography.labelLargeEmphasized)
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun LoadingPane(
    @StringRes messageRes: Int,
    modifier: Modifier = Modifier,
) {
    CenteredPane(modifier = modifier.semantics { liveRegion = LiveRegionMode.Polite }) {
        ContainedLoadingIndicator()
        Spacer(Modifier.height(16.dp))
        Text(
            text = stringResource(messageRes),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

/** Shown in place of one part of a page while that part loads. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun LoadingPart(
    @StringRes messageRes: Int,
    modifier: Modifier = Modifier,
) {
    val description = stringResource(messageRes)
    LoadingIndicator(modifier = modifier.semantics { contentDescription = description })
}

/** A picture, a title, and optionally a message and an action for a page without content. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun MessagePane(
    @DrawableRes iconRes: Int,
    @StringRes titleRes: Int,
    modifier: Modifier = Modifier,
    @StringRes messageRes: Int? = null,
    action: (@Composable () -> Unit)? = null,
) {
    PicturePane(
        iconRes = iconRes,
        pictureShape = MaterialShapes.Cookie9Sided.toShape(),
        pictureColor = MaterialTheme.colorScheme.primaryContainer,
        iconColor = MaterialTheme.colorScheme.onPrimaryContainer,
        title = stringResource(titleRes),
        message = messageRes?.let { stringResource(it) },
        modifier = modifier,
        action = action,
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ErrorPane(
    error: UiError,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    PicturePane(
        iconRes = R.drawable.ic_error,
        pictureShape = MaterialShapes.SoftBurst.toShape(),
        pictureColor = MaterialTheme.colorScheme.errorContainer,
        iconColor = MaterialTheme.colorScheme.onErrorContainer,
        title = stringResource(error.titleRes),
        message = stringResource(error.messageRes),
        modifier = modifier.semantics { liveRegion = LiveRegionMode.Assertive },
        action = { MainButton(text = stringResource(R.string.action_retry), onClick = onRetry) },
    )
}

@Composable
private fun PicturePane(
    @DrawableRes iconRes: Int,
    pictureShape: Shape,
    pictureColor: Color,
    iconColor: Color,
    title: String,
    message: String?,
    modifier: Modifier = Modifier,
    action: (@Composable () -> Unit)? = null,
) {
    CenteredPane(modifier = modifier) {
        Box(
            modifier = Modifier.size(128.dp).background(color = pictureColor, shape = pictureShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painter = painterResource(iconRes),
                contentDescription = null,
                modifier = Modifier.size(56.dp),
                tint = iconColor,
            )
        }
        Spacer(Modifier.height(24.dp))
        Text(
            modifier = Modifier.semantics { heading() },
            text = title,
            style = MaterialTheme.typography.headlineMediumEmphasized,
            textAlign = TextAlign.Center,
        )
        if (message != null) {
            Spacer(Modifier.height(8.dp))
            Text(
                text = message,
                modifier = Modifier.widthIn(max = READABLE_WIDTH),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
        if (action != null) {
            Spacer(Modifier.height(24.dp))
            action()
        }
    }
}

/**
 * Centres its content. It scrolls, because on a phone in landscape or with
 * large text the content is taller than the space left for it.
 */
@Composable
private fun CenteredPane(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Column(
        modifier =
        modifier
            .verticalScroll(rememberScrollState())
            .padding(pagePadding(sides = 32.dp, top = 32.dp, bottom = 32.dp)),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        content()
    }
}

/** A one-line error for a single section, so one missing part does not look like a broken screen. */
@Composable
fun SectionError(
    error: UiError,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier =
        modifier
            .fillMaxWidth()
            .semantics { liveRegion = LiveRegionMode.Polite },
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        QuietText(text = stringResource(error.messageRes), modifier = Modifier.weight(1f))
        TextButton(onClick = onRetry, shapes = ButtonDefaults.shapes()) {
            Text(stringResource(R.string.action_retry))
        }
    }
}

@get:StringRes
private val UiError.titleRes: Int
    get() =
        when (this) {
            UiError.OFFLINE -> R.string.error_offline_title
            UiError.TIMEOUT -> R.string.error_timeout_title
            UiError.AUTHENTICATION -> R.string.error_authentication_title
            UiError.PERMISSION -> R.string.error_permission_title
            UiError.RATE_LIMITED -> R.string.error_rate_limit_title
            UiError.VALIDATION -> R.string.error_validation_title
            UiError.NOT_FOUND -> R.string.error_not_found_title
            UiError.SERVER -> R.string.error_server_title
            UiError.DATA -> R.string.error_data_title
            UiError.UNKNOWN -> R.string.error_unknown_title
        }

@get:StringRes
internal val UiError.messageRes: Int
    get() =
        when (this) {
            UiError.OFFLINE -> R.string.error_offline_message
            UiError.TIMEOUT -> R.string.error_timeout_message
            UiError.AUTHENTICATION -> R.string.error_authentication_message
            UiError.PERMISSION -> R.string.error_permission_message
            UiError.RATE_LIMITED -> R.string.error_rate_limit_message
            UiError.VALIDATION -> R.string.error_validation_message
            UiError.NOT_FOUND -> R.string.error_not_found_message
            UiError.SERVER -> R.string.error_server_message
            UiError.DATA -> R.string.error_data_message
            UiError.UNKNOWN -> R.string.error_unknown_message
        }

private val READABLE_WIDTH = 480.dp
