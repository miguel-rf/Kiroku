package com.kiroku.app.data.repository

import com.kiroku.app.core.model.CreditedSeries
import com.kiroku.app.core.model.OfficialSource
import com.kiroku.app.core.model.PublisherCatalogue
import com.kiroku.app.core.model.PublisherProfile

/**
 * Parts of the catalogue that are only read online. They are remembered for a
 * short time while the app runs, and never saved on the device.
 */
interface OnlineCatalogue {
    /** Publishers that offer the series legally. Scanlation groups are left out on purpose. */
    suspend fun officialSources(seriesId: Long): List<OfficialSource>

    /** Everything a person wrote or drew, newest first. */
    suspend fun seriesByAuthor(authorId: Long): List<CreditedSeries>

    suspend fun publisher(publisherId: Long): PublisherProfile

    /** Everything a company published, in one answer that can take several megabytes. */
    suspend fun publisherCatalogue(publisherId: Long): PublisherCatalogue
}
