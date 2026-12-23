package com.kiroku.app.feature.series

import com.kiroku.app.core.common.markdownToPlainText
import com.kiroku.app.core.model.Contributor
import com.kiroku.app.core.model.Genres
import com.kiroku.app.core.model.Popularity
import com.kiroku.app.core.model.SeriesDetails
import com.kiroku.app.core.model.contentRestriction

/** A person who worked on the series. Without an [id] there is no page to open. */
data class PersonUiModel(
    val id: Long?,
    val name: String,
    val webUrl: String? = null,
)

data class SeriesPublisherUiModel(
    val name: String,
    val type: String,
    val notes: String?,
    val id: Long? = null,
    val webUrl: String? = null,
)

data class RelatedSeriesUiModel(
    val id: Long,
    val title: String,
    val relation: String?,
)

data class RecommendedSeriesUiModel(
    val id: Long,
    val title: String,
    val coverUrl: String?,
)

data class SeriesDetailsUiModel(
    val id: Long,
    val title: String,
    val coverUrl: String?,
    val description: String?,
    val type: String?,
    val year: String?,
    val rating: Double?,
    val ratingVotes: Int?,
    val genres: List<String>,
    val latestChapter: Int?,
    val alternativeTitles: List<String>,
    val categories: List<String>,
    val authors: List<PersonUiModel>,
    val artists: List<PersonUiModel>,
    val otherContributors: List<PersonUiModel>,
    val publishers: List<SeriesPublisherUiModel>,
    val status: String?,
    val licensed: Boolean?,
    val completed: Boolean?,
    val isFullDetailCached: Boolean,
    // The validated HTTPS catalogue page for this series, when the API supplied one.
    val webUrl: String? = null,
    val animeStart: String? = null,
    val animeEnd: String? = null,
    val popularity: Popularity? = null,
    val relatedSeries: List<RelatedSeriesUiModel> = emptyList(),
    val recommendations: List<RecommendedSeriesUiModel> = emptyList(),
    val magazines: List<String> = emptyList(),
) {
    val hasStats: Boolean
        get() = rating != null || latestChapter != null

    val hasInformation: Boolean
        get() = status != null || licensed != null || completed != null || animeStart != null || animeEnd != null
}

fun SeriesDetails.toUiModel(showAdultTitles: Boolean = false): SeriesDetailsUiModel = SeriesDetailsUiModel(
    id = summary.id,
    title = summary.title,
    coverUrl = summary.cover?.originalUrl ?: summary.cover?.thumbnailUrl,
    description = summary.description.toPlainTextOrNull(),
    type = summary.type,
    year = summary.year,
    // Zero means "none yet" for a rating or chapter, so it is not shown as one.
    rating = summary.rating?.takeIf { it > 0.0 },
    ratingVotes = summary.ratingVotes,
    genres = summary.genres,
    latestChapter = summary.latestChapter?.takeIf { it > 0 },
    alternativeTitles = alternativeTitles,
    categories = categories,
    authors = contributors.filter { it.hasRole(AUTHOR_ROLE) }.toPeople(),
    artists = contributors.filter { it.hasRole(ARTIST_ROLE) }.toPeople(),
    otherContributors = contributors.filterNot { it.hasRole(AUTHOR_ROLE) || it.hasRole(ARTIST_ROLE) }.toPeople(),
    publishers =
    publishers.map {
        SeriesPublisherUiModel(
            name = it.name,
            type = it.type,
            notes = it.notes.toPlainTextOrNull(),
            id = it.id,
            webUrl = it.url,
        )
    },
    status = status.toPlainTextOrNull(),
    licensed = licensed,
    completed = completed,
    isFullDetailCached = isFullDetailCached,
    webUrl = summary.url,
    animeStart = animeStart.toPlainTextOrNull(),
    animeEnd = animeEnd.toPlainTextOrNull(),
    popularity = popularity,
    relatedSeries =
    relatedSeries
        .filter { it.genres.mayBeShown(showAdultTitles) }
        .map { RelatedSeriesUiModel(id = it.id, title = it.title, relation = it.relation) },
    recommendations =
    recommendations
        .filter { it.genres.mayBeShown(showAdultTitles) }
        .map {
            RecommendedSeriesUiModel(
                id = it.id,
                title = it.title,
                coverUrl = it.coverUrl.takeIf { _ -> it.genres != null || !hasSensitiveGenre() },
            )
        },
    magazines = magazines,
)

private fun SeriesDetails.hasSensitiveGenre(): Boolean = summary.genres.any { it in Genres.SENSITIVE }

/** Series that were never loaded have unknown genres. They are checked when they are opened. */
private fun List<String>?.mayBeShown(showAdultTitles: Boolean): Boolean = this == null || contentRestriction(this, showAdultTitles) == null

private fun String?.toPlainTextOrNull(): String? = this?.let(::markdownToPlainText)?.takeIf(String::isNotBlank)

private fun Contributor.hasRole(role: String): Boolean = this.role.equals(role, ignoreCase = true)

// A contributor credited twice in the same role would otherwise render twice.
private fun List<Contributor>.toPeople(): List<PersonUiModel> = this
    .map { PersonUiModel(id = it.id, name = it.name, webUrl = it.url) }
    .distinct()

private const val AUTHOR_ROLE = "Author"
private const val ARTIST_ROLE = "Artist"
