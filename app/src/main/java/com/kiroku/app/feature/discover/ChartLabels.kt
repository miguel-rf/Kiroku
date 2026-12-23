package com.kiroku.app.feature.discover

import androidx.annotation.StringRes
import com.kiroku.app.R
import com.kiroku.app.core.model.SeriesChart

@get:StringRes
internal val SeriesChart.titleRes: Int
    get() =
        when (this) {
            SeriesChart.TRENDING -> R.string.chart_trending
            SeriesChart.MOST_READ -> R.string.chart_most_read
            SeriesChart.TOP_RATED -> R.string.chart_top_rated
            SeriesChart.NEWEST -> R.string.chart_newest
        }
