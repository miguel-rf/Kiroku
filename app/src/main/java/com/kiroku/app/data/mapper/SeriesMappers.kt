package com.kiroku.app.data.mapper

import com.kiroku.app.core.database.AlternativeTitleEntity
import com.kiroku.app.core.database.CategoryEntity
import com.kiroku.app.core.database.ContributorEntity
import com.kiroku.app.core.database.PublisherEntity
import com.kiroku.app.core.database.RecentSearchEntity
import com.kiroku.app.core.database.SeriesDetailEntity
import com.kiroku.app.core.database.SeriesDetailRecord
import com.kiroku.app.core.database.SeriesRecommendationEntity
import com.kiroku.app.core.database.SeriesRelationEntity
import com.kiroku.app.core.database.SeriesSummaryEntity
import com.kiroku.app.core.model.Contributor
import com.kiroku.app.core.model.CoverImage
import com.kiroku.app.core.model.Popularity
import com.kiroku.app.core.model.Publisher
import com.kiroku.app.core.model.RecentSearch
import com.kiroku.app.core.model.RecommendedSeries
import com.kiroku.app.core.model.RelatedSeries
import com.kiroku.app.core.model.SeriesDetails
import com.kiroku.app.core.model.SeriesSummary
import com.kiroku.app.core.network.ReleaseRecordDto
import com.kiroku.app.core.network.SeriesDetailDto
import com.kiroku.app.core.network.SeriesRecordDto
import com.kiroku.app.core.network.invalidPayload
import java.net.URI

data class MappedSeriesDetail(
    val summary: SeriesSummaryEntity,
    val detail: SeriesDetailEntity,
    val alternativeTitles: List<AlternativeTitleEntity>,
    val categories: List<CategoryEntity>,
    val contributors: List<ContributorEntity>,
    val publishers: List<PublisherEntity>,
    val relations: List<SeriesRelationEntity>,
    val recommendations: List<SeriesRecommendationEntity>,
)

/** Whether a search record can be stored without inventing its identifier or title. */
fun SeriesRecordDto.hasRequiredIdentity(): Boolean = (seriesId ?: 0L) > 0L && !title.isNullOrBlank()

fun SeriesRecordDto.genreNames(): List<String> = genres?.mapNotNull { it.genre.cleanText() }.orEmpty()

fun ReleaseRecordDto.groupNames(): List<String> = groups?.mapNotNull { it.name.cleanText() }.orEmpty()

fun SeriesRecordDto.toSearchSummaryEntity(
    cachedAtEpochMillis: Long,
    existing: SeriesSummaryEntity?,
): SeriesSummaryEntity {
    val id = requiredPositiveId(seriesId, "Search series ID")
    val mappedTitle = title.requiredText("Search series title")
    if (existing != null && existing.seriesId != id) {
        invalidPayload("Search cache record does not match the response series ID")
    }

    return SeriesSummaryEntity(
        seriesId = id,
        title = mappedTitle,
        url = url.httpsUrlOrNull() ?: existing?.url,
        description = description.cleanText() ?: existing?.description,
        imageOriginalUrl = image?.url?.original.httpsUrlOrNull() ?: existing?.imageOriginalUrl,
        imageThumbnailUrl = image?.url?.thumb.httpsUrlOrNull() ?: existing?.imageThumbnailUrl,
        imageWidth = image?.width.positiveOrNull() ?: existing?.imageWidth,
        imageHeight = image?.height.positiveOrNull() ?: existing?.imageHeight,
        type = type.cleanText() ?: existing?.type,
        year = year.cleanText() ?: existing?.year,
        rating = bayesianRating.validRatingOrNull() ?: existing?.rating,
        ratingVotes = ratingVotes.nonNegativeOrNull() ?: existing?.ratingVotes,
        genres = genres?.mapNotNull { it.genre.cleanText() } ?: existing?.genres.orEmpty(),
        latestChapter = latestChapter.nonNegativeOrNull() ?: existing?.latestChapter,
        apiLastUpdatedEpochSeconds =
        lastUpdated?.timestamp.positiveLongOrNull() ?: existing?.apiLastUpdatedEpochSeconds,
        cachedAtEpochMillis = cachedAtEpochMillis,
    )
}

/**
 * The series identifier and title are required. A child row without the text the
 * contract requires is left out, so one blank entry cannot hide a whole series.
 */
fun SeriesDetailDto.toMappedDetail(cachedAtEpochMillis: Long): MappedSeriesDetail {
    val id = requiredPositiveId(seriesId, "Series detail ID")
    val mappedSummary =
        SeriesSummaryEntity(
            seriesId = id,
            title = title.requiredText("Series detail title"),
            url = url.httpsUrlOrNull(),
            description = description.cleanText(),
            imageOriginalUrl = image?.url?.original.httpsUrlOrNull(),
            imageThumbnailUrl = image?.url?.thumb.httpsUrlOrNull(),
            imageWidth = image?.width.positiveOrNull(),
            imageHeight = image?.height.positiveOrNull(),
            type = type.cleanText(),
            year = year.cleanText(),
            rating = bayesianRating.validRatingOrNull(),
            ratingVotes = ratingVotes.nonNegativeOrNull(),
            genres = genres?.mapNotNull { it.genre.cleanText() }.orEmpty(),
            latestChapter = latestChapter.nonNegativeOrNull(),
            apiLastUpdatedEpochSeconds = lastUpdated?.timestamp.positiveLongOrNull(),
            cachedAtEpochMillis = cachedAtEpochMillis,
        )

    return MappedSeriesDetail(
        summary = mappedSummary,
        detail =
        SeriesDetailEntity(
            seriesId = id,
            status = status.cleanText(),
            licensed = licensed,
            completed = completed,
            cachedAtEpochMillis = cachedAtEpochMillis,
            rankMonth = rank?.position?.month.positiveOrNull(),
            rankMonthPrevious = rank?.oldPosition?.month.positiveOrNull(),
            readingCount = rank?.lists?.reading.nonNegativeOrNull(),
            wishCount = rank?.lists?.wish.nonNegativeOrNull(),
            completeCount = rank?.lists?.complete.nonNegativeOrNull(),
            unfinishedCount = rank?.lists?.unfinished.nonNegativeOrNull(),
            animeStart = anime?.start.cleanText(),
            animeEnd = anime?.end.cleanText(),
        ),
        alternativeTitles =
        associated
            ?.mapIndexedNotNull { index, value ->
                value.title.cleanText()?.let { title ->
                    AlternativeTitleEntity(seriesId = id, position = index, title = title)
                }
            }.orEmpty(),
        categories =
        categories
            ?.mapIndexedNotNull { index, value ->
                value.category.cleanText()?.let { name ->
                    CategoryEntity(seriesId = id, position = index, name = name)
                }
            }.orEmpty(),
        contributors =
        authors
            ?.mapIndexedNotNull { index, value ->
                val name = value.name.cleanText()
                val role = value.type.cleanText()
                if (name == null || role == null) {
                    null
                } else {
                    ContributorEntity(
                        seriesId = id,
                        position = index,
                        contributorId = value.authorId.positiveLongOrNull(),
                        name = name,
                        role = role,
                        url = value.url.httpsUrlOrNull(),
                    )
                }
            }.orEmpty(),
        publishers =
        publishers
            ?.mapIndexedNotNull { index, value ->
                val name = value.publisherName.cleanText()
                val type = value.type.cleanText()
                if (name == null || type == null) {
                    null
                } else {
                    PublisherEntity(
                        seriesId = id,
                        position = index,
                        publisherId = value.publisherId.positiveLongOrNull(),
                        name = name,
                        type = type,
                        notes = value.notes.cleanText(),
                        url = value.url.httpsUrlOrNull(),
                    )
                }
            }.orEmpty(),
        relations =
        relatedSeries
            ?.mapIndexedNotNull { index, value ->
                val relatedId = value.seriesId.positiveLongOrNull()
                val name = value.seriesName.cleanText()
                if (relatedId == null || name == null) {
                    null
                } else {
                    SeriesRelationEntity(
                        seriesId = id,
                        position = index,
                        relatedSeriesId = relatedId,
                        title = name,
                        relationType = value.relationType.cleanText(),
                    )
                }
            }.orEmpty(),
        recommendations =
        recommendations
            ?.mapIndexedNotNull { index, value ->
                val recommendedId = value.seriesId.positiveLongOrNull()
                val name = value.seriesName.cleanText()
                if (recommendedId == null || name == null) {
                    null
                } else {
                    SeriesRecommendationEntity(
                        seriesId = id,
                        position = index,
                        recommendedSeriesId = recommendedId,
                        title = name,
                        coverUrl =
                        value.seriesImage?.url?.thumb.httpsUrlOrNull()
                            ?: value.seriesImage?.url?.original.httpsUrlOrNull(),
                    )
                }
            }.orEmpty(),
    )
}

fun SeriesSummaryEntity.toDomain(): SeriesSummary = SeriesSummary(
    id = seriesId,
    title = title,
    url = url,
    description = description,
    cover =
    if (
        imageOriginalUrl == null &&
        imageThumbnailUrl == null &&
        imageWidth == null &&
        imageHeight == null
    ) {
        null
    } else {
        CoverImage(
            originalUrl = imageOriginalUrl,
            thumbnailUrl = imageThumbnailUrl,
            width = imageWidth,
            height = imageHeight,
        )
    },
    type = type,
    year = year,
    rating = rating,
    ratingVotes = ratingVotes,
    genres = genres,
    latestChapter = latestChapter,
    lastUpdatedEpochSeconds = apiLastUpdatedEpochSeconds,
)

fun SeriesDetailRecord.toDomain(): SeriesDetails = SeriesDetails(
    summary = summary.toDomain(),
    alternativeTitles = alternativeTitles.sortedBy { it.position }.map { it.title },
    categories = categories.sortedBy { it.position }.map { it.name },
    contributors =
    contributors.sortedBy { it.position }.map {
        Contributor(
            id = it.contributorId,
            name = it.name,
            role = it.role,
            url = it.url,
        )
    },
    publishers =
    publishers.sortedBy { it.position }.map {
        Publisher(
            id = it.publisherId,
            name = it.name,
            type = it.type,
            notes = it.notes,
            url = it.url,
        )
    },
    status = detail?.status,
    licensed = detail?.licensed,
    completed = detail?.completed,
    isFullDetailCached = detail != null,
    relatedSeries =
    relations.sortedBy { it.relation.position }.map { (relation, known) ->
        RelatedSeries(
            id = relation.relatedSeriesId,
            title = relation.title,
            relation = relation.relationType,
            genres = known?.genres,
        )
    },
    recommendations =
    recommendations.sortedBy { it.recommendation.position }.map { (recommendation, known) ->
        RecommendedSeries(
            id = recommendation.recommendedSeriesId,
            title = recommendation.title,
            coverUrl = recommendation.coverUrl,
            genres = known?.genres,
        )
    },
    popularity = detail?.toPopularity(),
    animeStart = detail?.animeStart,
    animeEnd = detail?.animeEnd,
)

private fun SeriesDetailEntity.toPopularity(): Popularity? = Popularity(
    monthRank = rankMonth,
    previousMonthRank = rankMonthPrevious,
    reading = readingCount,
    wished = wishCount,
    completed = completeCount,
    unfinished = unfinishedCount,
).takeIf { it != Popularity(null, null, null, null, null, null) }

fun RecentSearchEntity.toDomain(): RecentSearch = RecentSearch(
    query = displayQuery,
    searchedAtEpochMillis = searchedAtEpochMillis,
)

private fun requiredPositiveId(
    value: Long?,
    label: String,
): Long = value?.takeIf { it > 0L } ?: invalidPayload("$label must be a positive integer")

private fun String?.requiredText(label: String): String = cleanText() ?: invalidPayload("$label must be a non-blank string")

private fun String?.cleanText(): String? = this?.trim()?.takeIf(String::isNotEmpty)

private fun String?.httpsUrlOrNull(): String? {
    val value = cleanText() ?: return null
    val uri = runCatching { URI(value) }.getOrNull() ?: return null
    return value.takeIf {
        uri.scheme.equals("https", ignoreCase = true) && !uri.host.isNullOrBlank()
    }
}

private fun Int?.positiveOrNull(): Int? = this?.takeIf { it > 0 }

private fun Int?.nonNegativeOrNull(): Int? = this?.takeIf { it >= 0 }

private fun Long?.positiveLongOrNull(): Long? = this?.takeIf { it > 0L }

private fun Double?.validRatingOrNull(): Double? = this?.takeIf { it.isFinite() && it >= 0.0 }
