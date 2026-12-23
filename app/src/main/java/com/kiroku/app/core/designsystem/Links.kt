package com.kiroku.app.core.designsystem

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalUriHandler

/** Opens web pages in the browser. */
@Composable
fun rememberLinkOpener(): (url: String) -> Unit {
    val uriHandler = LocalUriHandler.current
    return remember(uriHandler) {
        { url ->
            try {
                uriHandler.openUri(url)
            } catch (failure: IllegalArgumentException) {
                // A device without a browser must not crash the app.
            }
        }
    }
}
