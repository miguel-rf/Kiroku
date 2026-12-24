package com.kiroku.app.alerts

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import androidx.lifecycle.compose.LifecycleResumeEffect

/** Whether Android currently lets the app show notifications. Read again each time the app comes back. */
@Composable
internal fun rememberAreNotificationsAllowed(): Boolean {
    val context = LocalContext.current
    var areAllowed by remember { mutableStateOf(context.areNotificationsAllowed()) }
    LifecycleResumeEffect(context) {
        areAllowed = context.areNotificationsAllowed()
        onPauseOrDispose {}
    }
    return areAllowed
}

/** Asks for the permission to show notifications, unless it is granted or not needed on this device. */
@Composable
internal fun rememberNotificationRequest(): () -> Unit {
    val context = LocalContext.current
    // Following works either way. The list of followed series says when alerts cannot be shown.
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    return {
        if (
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
}

internal fun Context.openNotificationSettings() {
    val intent =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, packageName)
        } else {
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, "package:$packageName".toUri())
        }
    try {
        startActivity(intent)
    } catch (failure: ActivityNotFoundException) {
        // A device without this settings page must not crash the app.
    }
}

private fun Context.areNotificationsAllowed(): Boolean = NotificationManagerCompat.from(this).areNotificationsEnabled()
