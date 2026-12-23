package com.kiroku.app

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation3.runtime.NavKey
import com.kiroku.app.core.designsystem.KirokuTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    // The screen a tapped notification asks for, until it was opened.
    private var requestedRoute by mutableStateOf<NavKey?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        // A restored activity, or one opened again from the recent apps, still
        // has the intent of a notification that was dealt with long ago.
        val isRepeated = savedInstanceState != null || intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0
        if (!isRepeated) requestedRoute = intent.requestedRoute()

        val container = (application as KirokuApplication).appContainer
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) { container.releaseAlerts.keepUpToDate() }
        }
        setContent {
            val settings by container.settings.current.collectAsStateWithLifecycle()
            KirokuTheme(dynamicColor = settings.wallpaperColors) {
                KirokuApp(
                    container = container,
                    onExit = ::finish,
                    requestedRoute = requestedRoute,
                    onRequestHandled = { requestedRoute = null },
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        requestedRoute = intent.requestedRoute()
    }

    companion object {
        private const val EXTRA_OPEN_FOLLOWING = "com.kiroku.app.OPEN_FOLLOWING"
        private const val EXTRA_SERIES_ID = "com.kiroku.app.SERIES_ID"

        /** Opens the followed series, or one of them when [seriesId] is given. */
        fun openFollowing(
            context: Context,
            seriesId: Long?,
        ): Intent = Intent(context, MainActivity::class.java)
            .putExtra(EXTRA_OPEN_FOLLOWING, true)
            .putExtra(EXTRA_SERIES_ID, seriesId ?: 0L)

        private fun Intent.requestedRoute(): NavKey? {
            if (!getBooleanExtra(EXTRA_OPEN_FOLLOWING, false)) return null
            return getLongExtra(EXTRA_SERIES_ID, 0L).takeIf { it > 0L }?.let(::SeriesRoute) ?: FollowingRoute
        }
    }
}
