package com.kiroku.app.data.repository

import androidx.paging.PagingData
import com.kiroku.app.core.model.CreditedSeries
import com.kiroku.app.core.model.OfficialSource
import com.kiroku.app.core.model.PublisherCatalogue
import com.kiroku.app.core.model.PublisherProfile
import com.kiroku.app.core.model.Review
import com.kiroku.app.core.model.ScoreVotes
import com.kiroku.app.core.model.SeriesRelease
import kotlinx.coroutines.flow.Flow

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

    /** Every release of the series, newest first. */
    fun releaseHistory(seriesId: Long): Flow<PagingData<SeriesRelease>>

    fun reviews(seriesId: Long): Flow<PagingData<Review>>

    /** The whole text of a review as plain text. */
    suspend fun reviewText(reviewId: Long): String

    /** How the votes spread over the scores, best score first. */
    suspend fun scoreVotes(seriesId: Long): List<ScoreVotes>
}
