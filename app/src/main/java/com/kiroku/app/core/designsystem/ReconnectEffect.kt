package com.kiroku.app.core.designsystem

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue

/**
 * Calls [onReconnect] each time the device goes from offline to online while the
 * caller is on screen. Being tied to the screen keeps it from sending requests
 * for content nobody is looking at.
 */
@Composable
fun ReconnectEffect(
    isOffline: Boolean,
    onReconnect: () -> Unit,
) {
    val currentOnReconnect by rememberUpdatedState(onReconnect)
    var wasOffline by remember { mutableStateOf(isOffline) }
    LaunchedEffect(isOffline) {
        if (wasOffline && !isOffline) currentOnReconnect()
        wasOffline = isOffline
    }
}
