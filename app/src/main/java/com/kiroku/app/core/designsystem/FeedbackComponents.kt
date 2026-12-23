package com.kiroku.app.core.designsystem

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.kiroku.app.R
import com.kiroku.app.core.common.UiError

/**
 * Says that saved content is on screen. Pass [onRetry] when a request also
 * failed, so one banner covers both facts instead of two saying the same thing.
 */
@Composable
fun OfflineBanner(
    modifier: Modifier = Modifier,
    onRetry: (() -> Unit)? = null,
) {
    Card(
        modifier =
        modifier
            .fillMaxWidth()
            .semantics { liveRegion = LiveRegionMode.Polite },
        colors =
        CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.secondaryContainer,
            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        ),
    ) {
        Row(
            modifier = Modifier.padding(start = 16.dp, end = if (onRetry == null) 16.dp else 8.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(imageVector = Icons.Outlined.CloudOff, contentDescription = null)
            Text(
                text = stringResource(R.string.offline_banner),
                modifier = Modifier.weight(1f).padding(vertical = 12.dp),
                style = MaterialTheme.typography.bodyMedium,
            )
            if (onRetry != null) {
                TextButton(
                    onClick = onRetry,
                    colors =
                    ButtonDefaults.textButtonColors(
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    ),
                ) {
                    Text(stringResource(R.string.action_retry))
                }
            }
        }
    }
}

@Composable
fun LoadingPane(
    @StringRes messageRes: Int,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier =
        modifier
            .verticalScroll(rememberScrollState())
            .padding(32.dp)
            .semantics { liveRegion = LiveRegionMode.Polite },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        CircularProgressIndicator()
        Spacer(Modifier.height(16.dp))
        Text(
            text = stringResource(messageRes),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

/**
 * A centred icon, title, and optional message and action for empty and prompt
 * states. Like the other panes it scrolls, because on a phone in landscape or
 * with large text the content is taller than the space left for it.
 */
@Composable
fun MessagePane(
    icon: ImageVector,
    @StringRes titleRes: Int,
    modifier: Modifier = Modifier,
    @StringRes messageRes: Int? = null,
    action: (@Composable () -> Unit)? = null,
) {
    Column(
        modifier = modifier.verticalScroll(rememberScrollState()).padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(56.dp),
            tint = MaterialTheme.colorScheme.primary,
        )
        Spacer(Modifier.height(16.dp))
        Text(
            modifier = Modifier.semantics { heading() },
            text = stringResource(titleRes),
            style = MaterialTheme.typography.headlineSmall,
            textAlign = TextAlign.Center,
        )
        if (messageRes != null) {
            Spacer(Modifier.height(8.dp))
            Text(
                text = stringResource(messageRes),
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

@Composable
fun ErrorPane(
    error: UiError,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier =
        modifier
            .verticalScroll(rememberScrollState())
            .padding(32.dp)
            .semantics { liveRegion = LiveRegionMode.Assertive },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(
            imageVector = Icons.Outlined.ErrorOutline,
            contentDescription = null,
            modifier = Modifier.size(56.dp),
            tint = MaterialTheme.colorScheme.error,
        )
        Spacer(Modifier.height(16.dp))
        Text(
            modifier = Modifier.semantics { heading() },
            text = stringResource(error.titleRes),
            style = MaterialTheme.typography.headlineSmall,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = stringResource(error.messageRes),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(24.dp))
        Button(onClick = onRetry) {
            Text(stringResource(R.string.action_retry))
        }
    }
}

@Composable
fun InlineErrorBanner(
    error: UiError,
    onAction: () -> Unit,
    modifier: Modifier = Modifier,
    @StringRes actionLabelRes: Int = R.string.action_retry,
) {
    Card(
        modifier =
        modifier
            .fillMaxWidth()
            .semantics { liveRegion = LiveRegionMode.Assertive },
        colors =
        CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.errorContainer,
            contentColor = MaterialTheme.colorScheme.onErrorContainer,
        ),
    ) {
        Row(
            modifier = Modifier.padding(start = 16.dp, top = 12.dp, end = 8.dp, bottom = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Icon(imageVector = Icons.Outlined.ErrorOutline, contentDescription = null)
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(error.titleRes),
                    style = MaterialTheme.typography.titleSmall,
                )
                Text(
                    text = stringResource(error.messageRes),
                    style = MaterialTheme.typography.bodyMedium,
                )
                TextButton(
                    onClick = onAction,
                    modifier = Modifier.align(Alignment.End),
                    colors =
                    ButtonDefaults.textButtonColors(
                        contentColor = MaterialTheme.colorScheme.onErrorContainer,
                    ),
                ) {
                    Text(stringResource(actionLabelRes))
                }
            }
        }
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
        Text(
            text = stringResource(error.messageRes),
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        TextButton(onClick = onRetry) {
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
