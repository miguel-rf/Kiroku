package com.kiroku.app.feature.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.kiroku.app.BuildConfig
import com.kiroku.app.R
import com.kiroku.app.core.designsystem.DetailRow
import com.kiroku.app.core.designsystem.PageScaffold
import com.kiroku.app.core.designsystem.RowGroup
import com.kiroku.app.core.designsystem.ScreenTopBar
import com.kiroku.app.core.designsystem.Section
import com.kiroku.app.core.designsystem.SwitchRow
import com.kiroku.app.core.designsystem.hasWallpaperColors
import com.kiroku.app.core.designsystem.pagePadding
import com.kiroku.app.core.designsystem.rememberLinkOpener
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
    onWallpaperColorsChanged: (Boolean) -> Unit,
    onOpenLicences: () -> Unit,
    onBack: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    PageScaffold(
        modifier = modifier,
        topBar = {
            ScreenTopBar(
                title = stringResource(R.string.settings_title),
                onBack = onBack,
                scrollBehavior = scrollBehavior,
            )
        },
    ) { contentPadding ->
        Column(
            modifier =
            Modifier
                .fillMaxSize()
                .padding(contentPadding)
                .nestedScroll(scrollBehavior.nestedScrollConnection)
                .verticalScroll(rememberScrollState())
                .padding(pagePadding(bottom = 32.dp)),
            verticalArrangement = Arrangement.spacedBy(24.dp),
        ) {
            AccountSection(account = account, onSignIn = onSignIn, onSignOut = onSignOut)
            if (hasWallpaperColors()) {
                Section(title = stringResource(R.string.settings_appearance)) {
                    RowGroup {
                        row { shapes ->
                            SwitchRow(
                                title = stringResource(R.string.settings_wallpaper_title),
                                supportingText = stringResource(R.string.settings_wallpaper_description),
                                checked = settings.wallpaperColors,
                                onCheckedChange = onWallpaperColorsChanged,
                                shapes = shapes,
                                leadingIconRes = R.drawable.ic_palette,
                            )
                        }
                    }
                }
            }
            ContentSection(showsAdultTitles = settings.showAdultTitles, onShowAdultTitlesChanged = onShowAdultTitlesChanged)
            Section(title = stringResource(R.string.settings_alerts)) {
                RowGroup {
                    row { shapes ->
                        SwitchRow(
                            title = stringResource(R.string.settings_alerts_title),
                            supportingText = stringResource(R.string.settings_alerts_description),
                            checked = settings.chapterAlerts,
                            onCheckedChange = onChapterAlertsChanged,
                            shapes = shapes,
                            leadingIconRes = R.drawable.ic_notifications,
                        )
                    }
                }
            }
            AboutSection(onOpenLicences = onOpenLicences)
        }
    }
}

@Composable
private fun AccountSection(
    account: AccountState?,
    onSignIn: () -> Unit,
    onSignOut: () -> Unit,
) {
    Section(title = stringResource(R.string.settings_account)) {
        RowGroup {
            row { shapes ->
                if (account is AccountState.SignedIn) {
                    DetailRow(
                        title = stringResource(R.string.action_sign_out),
                        shapes = shapes,
                        supportingText = stringResource(R.string.settings_signed_in, account.username),
                        leadingIconRes = R.drawable.ic_account,
                        trailingIconRes = null,
                        onClick = onSignOut,
                    )
                } else {
                    DetailRow(
                        title = stringResource(R.string.action_sign_in),
                        shapes = shapes,
                        supportingText = stringResource(R.string.settings_signed_out),
                        leadingIconRes = R.drawable.ic_account,
                        onClick = onSignIn,
                    )
                }
            }
        }
    }
}

@Composable
private fun ContentSection(
    showsAdultTitles: Boolean,
    onShowAdultTitlesChanged: (Boolean) -> Unit,
) {
    var isConfirming by rememberSaveable { mutableStateOf(false) }
    Section(title = stringResource(R.string.settings_content)) {
        RowGroup {
            row { shapes ->
                SwitchRow(
                    title = stringResource(R.string.settings_adult_title),
                    supportingText = stringResource(R.string.settings_adult_description),
                    checked = showsAdultTitles,
                    onCheckedChange = { show -> if (show) isConfirming = true else onShowAdultTitlesChanged(false) },
                    shapes = shapes,
                    leadingIconRes = R.drawable.ic_adult,
                )
            }
        }
    }
    if (isConfirming) {
        AdultTitlesDialog(
            onConfirm = {
                isConfirming = false
                onShowAdultTitlesChanged(true)
            },
            onDismiss = { isConfirming = false },
        )
    }
}

@Composable
private fun AdultTitlesDialog(
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(painter = painterResource(R.drawable.ic_adult), contentDescription = null) },
        title = { Text(stringResource(R.string.settings_adult_confirm_title)) },
        text = { Text(stringResource(R.string.settings_adult_confirm_message)) },
        confirmButton = {
            TextButton(onClick = onConfirm, shapes = ButtonDefaults.shapes()) {
                Text(stringResource(R.string.settings_adult_confirm_action))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, shapes = ButtonDefaults.shapes()) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    )
}

@Composable
private fun AboutSection(onOpenLicences: () -> Unit) {
    val openLink = rememberLinkOpener()
    Section(title = stringResource(R.string.settings_about)) {
        RowGroup {
            row { shapes ->
                DetailRow(
                    title = stringResource(R.string.unofficial_attribution),
                    shapes = shapes,
                    supportingText = stringResource(R.string.series_data_credit),
                    leadingIconRes = R.drawable.ic_info,
                    trailingIconRes = R.drawable.ic_open_in_new,
                    onClick = { openLink(MANGA_UPDATES_HOME_URL) },
                )
            }
            row { shapes ->
                DetailRow(
                    title = stringResource(R.string.settings_version, BuildConfig.VERSION_NAME),
                    shapes = shapes,
                    supportingText = stringResource(R.string.settings_contact),
                    leadingIconRes = R.drawable.ic_code,
                    trailingIconRes = R.drawable.ic_open_in_new,
                    onClick = { openLink(KIROKU_CONTACT_URL) },
                )
            }
            row { shapes ->
                DetailRow(
                    title = stringResource(R.string.licences_title),
                    shapes = shapes,
                    supportingText = stringResource(R.string.settings_licences_description),
                    leadingIconRes = R.drawable.ic_licence,
                    onClick = onOpenLicences,
                )
            }
        }
    }
}

private const val MANGA_UPDATES_HOME_URL = "https://www.mangaupdates.com"
