package com.kiroku.app.core.designsystem

import android.content.Context
import android.os.Build
import android.provider.Settings
import androidx.annotation.ChecksSdkIntAtLeast
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.Typography
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp

// A bare `Typography()` makes the emphasized styles equal to the normal ones.
// Only the constructor that names a font sets them as the design system does.
private val KirokuTypography =
    Typography(fontFamily = FontFamily.SansSerif).let { base ->
        // The titles of the app bars come from these three styles. They are
        // strong everywhere, so the bars do not have to ask for it one by one.
        base.copy(
            displaySmall = base.displaySmallEmphasized,
            headlineMedium = base.headlineMediumEmphasized,
            titleLarge = base.titleLargeEmphasized,
        )
    }

/** True while animations are turned off on the device. What only moves for show is then left out. */
val LocalIsMotionReduced = staticCompositionLocalOf { false }

/** Whether Android offers colours taken from the wallpaper. */
@ChecksSdkIntAtLeast(api = Build.VERSION_CODES.S)
fun hasWallpaperColors(): Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

/** Whether the window is as low as a phone in landscape, which has no room for large titles and covers. */
@Composable
@ReadOnlyComposable
internal fun isWindowLow(): Boolean = LocalWindowInfo.current.containerDpSize.height < 480.dp

/** Whether the device uses text so large that the same words need clearly more room. */
@Composable
@ReadOnlyComposable
internal fun isTextLarge(): Boolean = LocalDensity.current.fontScale > 1.3f

@Composable
fun KirokuTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = true,
    isMotionReduced: Boolean = rememberIsMotionReduced(),
    content: @Composable () -> Unit,
) {
    val colorScheme =
        when {
            dynamicColor && hasWallpaperColors() -> {
                val context = LocalContext.current
                if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
            }

            darkTheme -> DarkColors

            else -> LightColors
        }
    CompositionLocalProvider(LocalIsMotionReduced provides isMotionReduced) {
        MaterialExpressiveTheme(
            colorScheme = colorScheme,
            motionScheme = MotionScheme.expressive(),
            typography = KirokuTypography,
            content = content,
        )
    }
}

@Composable
private fun rememberIsMotionReduced(): Boolean {
    val context = LocalContext.current
    return remember(context) { context.isMotionReduced() }
}

private fun Context.isMotionReduced(): Boolean = Settings.Global.getFloat(contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
