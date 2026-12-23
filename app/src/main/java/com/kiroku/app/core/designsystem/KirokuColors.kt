package com.kiroku.app.core.designsystem

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

// Kiroku's own colours, for devices without wallpaper colours and for people who
// turned those off. They were worked out with Google's Material Color Utilities
// from the blue of the app icon and an amber that suits the rating stars. Every
// role is set, so nothing falls back to the purple of the library.
internal val LightColors =
    lightColorScheme(
        primary = Color(0xFF006493),
        onPrimary = Color.White,
        primaryContainer = Color(0xFFCAE6FF),
        onPrimaryContainer = Color(0xFF004B70),
        inversePrimary = Color(0xFF8DCDFF),
        secondary = Color(0xFF50606F),
        onSecondary = Color.White,
        secondaryContainer = Color(0xFFD3E5F6),
        onSecondaryContainer = Color(0xFF384956),
        tertiary = Color(0xFF8D4F00),
        onTertiary = Color.White,
        tertiaryContainer = Color(0xFFFFDCC0),
        onTertiaryContainer = Color(0xFF6B3B00),
        error = Color(0xFFBA1A1A),
        onError = Color.White,
        errorContainer = Color(0xFFFFDAD6),
        onErrorContainer = Color(0xFF93000A),
        background = Color(0xFFF7F9FF),
        onBackground = Color(0xFF181C20),
        surface = Color(0xFFF7F9FF),
        onSurface = Color(0xFF181C20),
        surfaceVariant = Color(0xFFDDE3EA),
        onSurfaceVariant = Color(0xFF41474D),
        surfaceTint = Color(0xFF006493),
        inverseSurface = Color(0xFF2D3135),
        inverseOnSurface = Color(0xFFEEF1F6),
        outline = Color(0xFF72787E),
        outlineVariant = Color(0xFFC1C7CE),
        scrim = Color.Black,
        surfaceBright = Color(0xFFF7F9FF),
        surfaceDim = Color(0xFFD7DADF),
        surfaceContainerLowest = Color.White,
        surfaceContainerLow = Color(0xFFF1F4F9),
        surfaceContainer = Color(0xFFEBEEF3),
        surfaceContainerHigh = Color(0xFFE5E8ED),
        surfaceContainerHighest = Color(0xFFE0E3E8),
        primaryFixed = Color(0xFFCAE6FF),
        primaryFixedDim = Color(0xFF8DCDFF),
        onPrimaryFixed = Color(0xFF001E30),
        onPrimaryFixedVariant = Color(0xFF004B70),
        secondaryFixed = Color(0xFFD3E5F6),
        secondaryFixedDim = Color(0xFFB7C9D9),
        onSecondaryFixed = Color(0xFF0C1D29),
        onSecondaryFixedVariant = Color(0xFF384956),
        tertiaryFixed = Color(0xFFFFDCC0),
        tertiaryFixedDim = Color(0xFFFFB875),
        onTertiaryFixed = Color(0xFF2D1600),
        onTertiaryFixedVariant = Color(0xFF6B3B00),
    )

internal val DarkColors =
    darkColorScheme(
        primary = Color(0xFF8DCDFF),
        onPrimary = Color(0xFF00344F),
        primaryContainer = Color(0xFF004B70),
        onPrimaryContainer = Color(0xFFCAE6FF),
        inversePrimary = Color(0xFF006493),
        secondary = Color(0xFFB7C9D9),
        onSecondary = Color(0xFF22323F),
        secondaryContainer = Color(0xFF384956),
        onSecondaryContainer = Color(0xFFD3E5F6),
        tertiary = Color(0xFFFFB875),
        onTertiary = Color(0xFF4B2800),
        tertiaryContainer = Color(0xFF6B3B00),
        onTertiaryContainer = Color(0xFFFFDCC0),
        error = Color(0xFFFFB4AB),
        onError = Color(0xFF690005),
        errorContainer = Color(0xFF93000A),
        onErrorContainer = Color(0xFFFFDAD6),
        background = Color(0xFF101417),
        onBackground = Color(0xFFE0E3E8),
        surface = Color(0xFF101417),
        onSurface = Color(0xFFE0E3E8),
        surfaceVariant = Color(0xFF41474D),
        onSurfaceVariant = Color(0xFFC1C7CE),
        surfaceTint = Color(0xFF8DCDFF),
        inverseSurface = Color(0xFFE0E3E8),
        inverseOnSurface = Color(0xFF2D3135),
        outline = Color(0xFF8B9198),
        outlineVariant = Color(0xFF41474D),
        scrim = Color.Black,
        surfaceBright = Color(0xFF363A3E),
        surfaceDim = Color(0xFF101417),
        surfaceContainerLowest = Color(0xFF0B0F12),
        surfaceContainerLow = Color(0xFF181C20),
        surfaceContainer = Color(0xFF1C2024),
        surfaceContainerHigh = Color(0xFF262A2E),
        surfaceContainerHighest = Color(0xFF313539),
        primaryFixed = Color(0xFFCAE6FF),
        primaryFixedDim = Color(0xFF8DCDFF),
        onPrimaryFixed = Color(0xFF001E30),
        onPrimaryFixedVariant = Color(0xFF004B70),
        secondaryFixed = Color(0xFFD3E5F6),
        secondaryFixedDim = Color(0xFFB7C9D9),
        onSecondaryFixed = Color(0xFF0C1D29),
        onSecondaryFixedVariant = Color(0xFF384956),
        tertiaryFixed = Color(0xFFFFDCC0),
        tertiaryFixedDim = Color(0xFFFFB875),
        onTertiaryFixed = Color(0xFF2D1600),
        onTertiaryFixedVariant = Color(0xFF6B3B00),
    )

/** The colour behind rows and cards. The bars share it, so a screen reads as one sheet. */
val ColorScheme.page: Color
    get() = surfaceContainer

/** The colour of rows and cards. It is brighter than [page] in the light and in the dark theme. */
val ColorScheme.raised: Color
    get() = surfaceBright
