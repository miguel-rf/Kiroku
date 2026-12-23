package com.kiroku.app.feature.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.kiroku.app.BuildConfig
import com.kiroku.app.R
import com.kiroku.app.core.designsystem.ScreenTopBar
import com.kiroku.app.core.network.KIROKU_CONTACT_URL
import com.kiroku.app.core.settings.AppSettings
import com.kiroku.app.data.repository.AccountState

@Composable
fun SettingsScreen(
    settings: AppSettings,
    account: AccountState?,
    onSignIn: () -> Unit,
    onSignOut: () -> Unit,
    onShowAdultTitlesChanged: (Boolean) -> Unit,
    onChapterAlertsChanged: (Boolean) -> Unit,
    onBack: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val uriHandler = LocalUriHandler.current
    // A device without a browser must not crash the app.
    val openPage: (String) -> Unit = { url -> runCatching { uriHandler.openUri(url) } }
    var isConfirmingAdultTitles by rememberSaveable { mutableStateOf(false) }

    Scaffold(
        modifier = modifier,
        topBar = { ScreenTopBar(title = stringResource(R.string.settings_title), onBack = onBack) },
    ) { contentPadding ->
        Column(
            modifier =
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(contentPadding)
                .padding(bottom = 24.dp),
        ) {
            SettingsHeading(stringResource(R.string.settings_account))
            if (account is AccountState.SignedIn) {
                ActionRow(
                    title = stringResource(R.string.action_sign_out),
                    description = stringResource(R.string.settings_signed_in, account.username),
                    onClick = onSignOut,
                )
            } else {
                ActionRow(
                    title = stringResource(R.string.action_sign_in),
                    description = stringResource(R.string.settings_signed_out),
                    onClick = onSignIn,
                )
            }
            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
            SettingsHeading(stringResource(R.string.settings_content))
            SwitchRow(
                title = stringResource(R.string.settings_adult_title),
                description = stringResource(R.string.settings_adult_description),
                checked = settings.showAdultTitles,
                onCheckedChange = { show ->
                    if (show) isConfirmingAdultTitles = true else onShowAdultTitlesChanged(false)
                },
            )
            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
            SettingsHeading(stringResource(R.string.settings_alerts))
            SwitchRow(
                title = stringResource(R.string.settings_alerts_title),
                description = stringResource(R.string.settings_alerts_description),
                checked = settings.chapterAlerts,
                onCheckedChange = onChapterAlertsChanged,
            )
            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
            SettingsHeading(stringResource(R.string.settings_about))
            ActionRow(
                title = stringResource(R.string.unofficial_attribution),
                description = stringResource(R.string.series_data_credit),
                onClick = { openPage(MANGA_UPDATES_HOME_URL) },
                opensBrowser = true,
            )
            ActionRow(
                title = stringResource(R.string.settings_version, BuildConfig.VERSION_NAME),
                description = stringResource(R.string.settings_contact),
                onClick = { openPage(KIROKU_CONTACT_URL) },
                opensBrowser = true,
            )
        }
    }

    if (isConfirmingAdultTitles) {
        AlertDialog(
            onDismissRequest = { isConfirmingAdultTitles = false },
            title = { Text(stringResource(R.string.settings_adult_confirm_title)) },
            text = { Text(stringResource(R.string.settings_adult_confirm_message)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        isConfirmingAdultTitles = false
                        onShowAdultTitlesChanged(true)
                    },
                ) {
                    Text(stringResource(R.string.settings_adult_confirm_action))
                }
            },
            dismissButton = {
                TextButton(onClick = { isConfirmingAdultTitles = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }
}

@Composable
private fun SettingsHeading(text: String) {
    Text(
        text = text,
        modifier =
        Modifier
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .semantics { heading() },
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
    )
}

@Composable
private fun SwitchRow(
    title: String,
    description: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        // The whole row is the switch, so there is one large target and one
        // announcement instead of a label and a separate control.
        modifier =
        Modifier
            .fillMaxWidth()
            .toggleable(value = checked, role = Role.Switch, onValueChange = onCheckedChange)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RowText(title = title, description = description, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = null)
    }
}

@Composable
private fun ActionRow(
    title: String,
    description: String,
    onClick: () -> Unit,
    opensBrowser: Boolean = false,
) {
    Row(
        modifier =
        Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RowText(title = title, description = description, modifier = Modifier.weight(1f))
        if (opensBrowser) {
            Icon(
                imageVector = Icons.AutoMirrored.Outlined.OpenInNew,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun RowText(
    title: String,
    description: String,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(text = title, style = MaterialTheme.typography.bodyLarge)
        Text(
            text = description,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

private const val MANGA_UPDATES_HOME_URL = "https://www.mangaupdates.com"
