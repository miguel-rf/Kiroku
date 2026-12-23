package com.kiroku.app.core.designsystem

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight

// Every role is declared so devices without dynamic colour (below Android 12)
// get tonal surfaces and error colours from the same palette instead of the
// library's purple baseline.
private val LightColors =
    lightColorScheme(
        primary = Color(0xFF006493),
        onPrimary = Color.White,
        primaryContainer = Color(0xFFC9E6FF),
        onPrimaryContainer = Color(0xFF001E30),
        inversePrimary = Color(0xFF8DCDFF),
        secondary = Color(0xFF4F616E),
        onSecondary = Color.White,
        secondaryContainer = Color(0xFFD2E5F5),
        onSecondaryContainer = Color(0xFF0B1E29),
        tertiary = Color(0xFF65587B),
        onTertiary = Color.White,
        tertiaryContainer = Color(0xFFEBDDFF),
        onTertiaryContainer = Color(0xFF201634),
        error = Color(0xFFBA1A1A),
        onError = Color.White,
        errorContainer = Color(0xFFFFDAD6),
        onErrorContainer = Color(0xFF410002),
        background = Color(0xFFF8F9FF),
        onBackground = Color(0xFF191C1E),
        surface = Color(0xFFF8F9FF),
        onSurface = Color(0xFF191C1E),
        surfaceVariant = Color(0xFFDDE3EA),
        onSurfaceVariant = Color(0xFF41484D),
        surfaceTint = Color(0xFF006493),
        inverseSurface = Color(0xFF2E3133),
        inverseOnSurface = Color(0xFFF0F1F3),
        outline = Color(0xFF71787E),
        outlineVariant = Color(0xFFC1C7CE),
        surfaceBright = Color(0xFFF8F9FF),
        surfaceDim = Color(0xFFD8DADF),
        surfaceContainerLowest = Color.White,
        surfaceContainerLow = Color(0xFFF2F3F9),
        surfaceContainer = Color(0xFFECEEF3),
        surfaceContainerHigh = Color(0xFFE6E8EE),
        surfaceContainerHighest = Color(0xFFE1E2E8),
    )

private val DarkColors =
    darkColorScheme(
        primary = Color(0xFF8DCDFF),
        onPrimary = Color(0xFF00344F),
        primaryContainer = Color(0xFF004B70),
        onPrimaryContainer = Color(0xFFC9E6FF),
        inversePrimary = Color(0xFF006493),
        secondary = Color(0xFFB6C9D9),
        onSecondary = Color(0xFF21333E),
        secondaryContainer = Color(0xFF374955),
        onSecondaryContainer = Color(0xFFD2E5F5),
        tertiary = Color(0xFFCFC0E8),
        onTertiary = Color(0xFF362B4B),
        tertiaryContainer = Color(0xFF4D4162),
        onTertiaryContainer = Color(0xFFEBDDFF),
        error = Color(0xFFFFB4AB),
        onError = Color(0xFF690005),
        errorContainer = Color(0xFF93000A),
        onErrorContainer = Color(0xFFFFDAD6),
        background = Color(0xFF111416),
        onBackground = Color(0xFFE1E2E6),
        surface = Color(0xFF111416),
        onSurface = Color(0xFFE1E2E6),
        surfaceVariant = Color(0xFF41484D),
        onSurfaceVariant = Color(0xFFC1C7CE),
        surfaceTint = Color(0xFF8DCDFF),
        inverseSurface = Color(0xFFE1E2E6),
        inverseOnSurface = Color(0xFF2E3133),
        outline = Color(0xFF8B9198),
        outlineVariant = Color(0xFF41484D),
        surfaceBright = Color(0xFF37393C),
        surfaceDim = Color(0xFF111416),
        surfaceContainerLowest = Color(0xFF0C0F11),
        surfaceContainerLow = Color(0xFF191C1E),
        surfaceContainer = Color(0xFF1D2022),
        surfaceContainerHigh = Color(0xFF282A2D),
        surfaceContainerHighest = Color(0xFF323538),
    )

private val KirokuTypography =
    Typography().let { base ->
        base.copy(
            headlineMedium = base.headlineMedium.copy(fontWeight = FontWeight.SemiBold),
            headlineSmall = base.headlineSmall.copy(fontWeight = FontWeight.SemiBold),
            titleLarge = base.titleLarge.copy(fontWeight = FontWeight.SemiBold),
            titleMedium = base.titleMedium.copy(fontWeight = FontWeight.SemiBold),
        )
    }

@Composable
fun KirokuTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = true,
    content: @Composable () -> Unit,
) {
    val colorScheme =
        when {
            dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
                val context = LocalContext.current
                if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
            }

            darkTheme -> DarkColors

            else -> LightColors
        }
    MaterialTheme(
        colorScheme = colorScheme,
        typography = KirokuTypography,
        content = content,
    )
}
