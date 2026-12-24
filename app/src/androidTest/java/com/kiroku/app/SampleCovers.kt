package com.kiroku.app

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Shader
import androidx.core.graphics.applyCanvas
import androidx.core.graphics.createBitmap
import androidx.core.net.toUri
import java.io.File

/** Draws covers for series that do not exist, so the pictures of the app contain no real ones. */
internal class SampleCovers(
    context: Context,
) {
    private val folder = File(context.cacheDir, "sample-covers").apply { mkdirs() }

    /** The address of cover [number]. The same number always gives the same cover. */
    fun url(number: Int): String {
        val file = File(folder, "$number.png")
        if (!file.exists()) {
            file.outputStream().use { drawCover(number).compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
        return file.toUri().toString()
    }

    /** A sky by day or night, a sun or moon, and three hills, with the nearest one darkest. */
    private fun drawCover(number: Int): Bitmap = createBitmap(WIDTH, HEIGHT).applyCanvas {
        val hue = number * 67f
        val isNight = number % 3 == 1
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.shader =
            LinearGradient(
                0f,
                0f,
                0f,
                HEIGHT.toFloat(),
                colorOf(hue, saturation = 0.55f, brightness = if (isNight) 0.28f else 0.95f),
                colorOf(hue + 45f, saturation = 0.45f, brightness = if (isNight) 0.5f else 1f),
                Shader.TileMode.CLAMP,
            )
        drawPaint(paint)
        paint.shader = null
        paint.color = colorOf(hue + 180f, saturation = 0.25f, brightness = 1f)
        drawCircle(WIDTH * (0.3f + number % 4 * 0.13f), HEIGHT * 0.32f, WIDTH * 0.17f, paint)
        repeat(3) { layer ->
            paint.color = colorOf(hue + 200f + layer * 12f, saturation = 0.5f, brightness = 0.75f - layer * 0.22f)
            drawPath(hill(top = HEIGHT * (0.55f + layer * 0.14f)), paint)
        }
    }

    private fun hill(top: Float): Path = Path().apply {
        val right = WIDTH.toFloat()
        val bottom = HEIGHT.toFloat()
        moveTo(0f, top)
        cubicTo(right * 0.3f, top - bottom * 0.16f, right * 0.6f, top + bottom * 0.1f, right, top - bottom * 0.06f)
        lineTo(right, bottom)
        lineTo(0f, bottom)
        close()
    }

    private fun colorOf(
        hue: Float,
        saturation: Float,
        brightness: Float,
    ): Int = Color.HSVToColor(floatArrayOf(hue % 360f, saturation, brightness))

    private companion object {
        const val WIDTH = 460
        const val HEIGHT = 667
    }
}
