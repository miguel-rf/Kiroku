package com.kiroku.app.feature.series

import com.kiroku.app.core.common.markdownToPlainText
import com.kiroku.app.core.model.Contributor
import com.kiroku.app.core.model.SeriesDetails

data class SeriesPublisherUiModel(
    val name: String,
    val type: String,
    val notes: String?,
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
    val authors: List<String>,
    val artists: List<String>,
    val otherContributors: List<String>,
    val publishers: List<SeriesPublisherUiModel>,
    val status: String?,
    val licensed: Boolean?,
    val completed: Boolean?,
    val isFullDetailCached: Boolean,
    // The validated HTTPS catalogue page for this series, when the API supplied one.
    val webUrl: String? = null,
) {
    val hasStats: Boolean
        get() = rating != null || latestChapter != null

    val hasInformation: Boolean
        get() = status != null || licensed != null || completed != null
}

fun SeriesDetails.toUiModel(): SeriesDetailsUiModel = SeriesDetailsUiModel(
    id = summary.id,
    title = summary.title,
    coverUrl = summary.cover?.originalUrl ?: summary.cover?.thumbnailUrl,
    description = summary.description?.let(::markdownToPlainText)?.takeIf(String::isNotBlank),
    type = summary.type,
    year = summary.year,
    // Zero means "none yet" for a rating or chapter, so it is not shown as one.
    rating = summary.rating?.takeIf { it > 0.0 },
    ratingVotes = summary.ratingVotes,
    genres = summary.genres,
    latestChapter = summary.latestChapter?.takeIf { it > 0 },
    alternativeTitles = alternativeTitles,
    categories = categories,
    authors = contributors.namesWithRole(AUTHOR_ROLE),
    artists = contributors.namesWithRole(ARTIST_ROLE),
    otherContributors =
    contributors
        .filterNot {
            it.role.equals(AUTHOR_ROLE, ignoreCase = true) ||
                it.role.equals(ARTIST_ROLE, ignoreCase = true)
        }.map { it.name }
        .distinct(),
    publishers =
    publishers.map {
        SeriesPublisherUiModel(
            name = it.name,
            type = it.type,
            notes = it.notes?.let(::markdownToPlainText)?.takeIf(String::isNotBlank),
        )
    },
    status = status?.let(::markdownToPlainText)?.takeIf(String::isNotBlank),
    licensed = licensed,
    completed = completed,
    isFullDetailCached = isFullDetailCached,
    webUrl = summary.url,
)

// A contributor credited twice in the same role would otherwise render twice.
private fun List<Contributor>.namesWithRole(role: String): List<String> = this
    .filter { it.role.equals(role, ignoreCase = true) }
    .map { it.name }
    .distinct()

private const val AUTHOR_ROLE = "Author"
private const val ARTIST_ROLE = "Artist"
