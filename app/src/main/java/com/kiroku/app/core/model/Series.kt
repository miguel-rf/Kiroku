package com.kiroku.app.core.model

data class CoverImage(
    val originalUrl: String?,
    val thumbnailUrl: String?,
    val width: Int?,
    val height: Int?,
) {
    /** Sharp enough for a cover that fills a good part of the screen. */
    val largeUrl: String?
        get() = originalUrl ?: thumbnailUrl

    /** A small download for the cover in a row. */
    val smallUrl: String?
        get() = thumbnailUrl ?: originalUrl
}

data class SeriesSummary(
    val id: Long,
    val title: String,
    val url: String?,
    val description: String?,
    val cover: CoverImage?,
    val type: String?,
    val year: String?,
    val rating: Double?,
    val ratingVotes: Int?,
    val genres: List<String>,
    val latestChapter: Int?,
    val lastUpdatedEpochSeconds: Long?,
)

data class Contributor(
    val id: Long?,
    val name: String,
    val role: String,
    val url: String?,
)

data class Publisher(
    val id: Long?,
    val name: String,
    val type: String,
    val notes: String?,
    val url: String?,
)

/** Another version, sequel, or side story. [genres] is null until that series was loaded once. */
data class RelatedSeries(
    val id: Long,
    val title: String,
    val relation: String?,
    val genres: List<String>? = null,
)

/** A series that members recommend. [genres] is null until that series was loaded once. */
data class RecommendedSeries(
    val id: Long,
    val title: String,
    val coverUrl: String?,
    val genres: List<String>? = null,
)

/** The place in the monthly ranking, and how many members keep the series on their lists. */
data class Popularity(
    val monthRank: Int?,
    val previousMonthRank: Int?,
    val reading: Int?,
    val wished: Int?,
    val completed: Int?,
    val unfinished: Int?,
)

data class SeriesDetails(
    val summary: SeriesSummary,
    val alternativeTitles: List<String>,
    val categories: List<String>,
    val contributors: List<Contributor>,
    val publishers: List<Publisher>,
    val status: String?,
    val licensed: Boolean?,
    val completed: Boolean?,
    val isFullDetailCached: Boolean,
    val relatedSeries: List<RelatedSeries> = emptyList(),
    val recommendations: List<RecommendedSeries> = emptyList(),
    val popularity: Popularity? = null,
    val animeStart: String? = null,
    val animeEnd: String? = null,
    val magazines: List<String> = emptyList(),
)

data class RecentSearch(
    val query: String,
    val searchedAtEpochMillis: Long,
)
