package com.kiroku.app.core.designsystem

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade

/**
 * The colours of a cover, spread softly behind the top of a page and fading into
 * it. The page colour lies over them so strongly that text stays readable on
 * every cover, light or dark.
 */
@Composable
fun CoverBackdrop(
    url: String,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val request =
        remember(context, url) {
            ImageRequest
                .Builder(context)
                .data(url)
                // A few pixels hold all the colours. Stretched they are soft by
                // themselves, also below Android 12, which cannot blur.
                .size(width = 16, height = 23)
                // Otherwise the sharp cover in memory would be used here too.
                .memoryCacheKeyExtra("use", "backdrop")
                .crossfade(true)
                .build()
        }
    val page = MaterialTheme.colorScheme.page
    Box(modifier = modifier) {
        AsyncImage(
            model = request,
            contentDescription = null,
            modifier = Modifier.fillMaxSize().blur(BLUR_RADIUS),
            contentScale = ContentScale.Crop,
        )
        Box(
            modifier =
            Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0f to page.copy(alpha = VEIL_STRENGTH),
                        0.4f to page.copy(alpha = VEIL_STRENGTH),
                        1f to page,
                    ),
                ),
        )
    }
}

private val BLUR_RADIUS = 32.dp
private const val VEIL_STRENGTH = 0.65f
