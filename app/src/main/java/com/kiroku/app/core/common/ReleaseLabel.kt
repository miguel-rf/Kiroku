package com.kiroku.app.core.common

import android.content.Context
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.kiroku.app.R
import com.kiroku.app.core.model.SeriesRelease

/** What a release is called. Screens and notifications resolve the same text in different ways. */
class ReleaseLabel(
    @param:StringRes private val textRes: Int,
    private vararg val arguments: String,
) {
    fun resolve(context: Context): String = context.getString(textRes, *arguments)

    @Composable
    fun resolve(): String = stringResource(textRes, *arguments)
}

val SeriesRelease.label: ReleaseLabel
    get() {
        // Names such as "Oneshot" or "Extra" already say what they are.
        val isNumbered = chapter?.firstOrNull()?.isDigit() == true
        return when {
            chapter == null && volume == null -> ReleaseLabel(R.string.release_unnumbered)
            chapter == null -> ReleaseLabel(R.string.release_volume, volume.orEmpty())
            !isNumbered -> ReleaseLabel(R.string.release_named, chapter)
            volume == null -> ReleaseLabel(R.string.release_chapter, chapter)
            else -> ReleaseLabel(R.string.release_volume_and_chapter, volume, chapter)
        }
    }
