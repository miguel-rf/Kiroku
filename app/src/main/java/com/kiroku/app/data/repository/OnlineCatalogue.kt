package com.kiroku.app.data.repository

import com.kiroku.app.core.model.OfficialSource

/**
 * Parts of the catalogue that are only read online. They are remembered for a
 * short time while the app runs, and never saved on the device.
 */
interface OnlineCatalogue {
    /** Publishers that offer the series legally. Scanlation groups are left out on purpose. */
    suspend fun officialSources(seriesId: Long): List<OfficialSource>
}
