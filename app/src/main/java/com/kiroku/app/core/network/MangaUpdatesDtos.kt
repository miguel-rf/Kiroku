package com.kiroku.app.core.network

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement

@Serializable
data class SeriesSearchRequestDto(
    // Left out when browsing: the server rejects an empty text.
    val search: String? = null,
    val stype: String = "title",
    val type: List<String>? = null,
    val filters: List<String>? = null,
    val year: String? = null,
    val genre: List<String>? = null,
    val category: List<String>? = null,
    // The name of a magazine. Despite its name it does not match publishers.
    val pubname: String? = null,
    @SerialName("exclude_genre")
    val excludeGenre: List<String>? = null,
    val orderby: String? = null,
    val page: Int,
    val perpage: Int = 25,
)

@Serializable
data class SeriesSearchResponseDto(
    @SerialName("total_hits")
    val totalHits: Int? = null,
    val page: Int? = null,
    @SerialName("per_page")
    val perPage: Int? = null,
    val results: List<SeriesSearchResultDto>? = null,
)

@Serializable
data class SeriesSearchResultDto(
    val record: SeriesRecordDto? = null,
    @SerialName("hit_title")
    val hitTitle: String? = null,
    val metadata: SeriesSearchMetadataDto? = null,
)

/** See [ReleaseMetadataDto] about [userList]. */
@Serializable
data class SeriesSearchMetadataDto(
    @SerialName("user_list")
    val userList: JsonElement? = null,
)

@Serializable
data class SeriesRecordDto(
    @SerialName("series_id")
    val seriesId: Long? = null,
    val title: String? = null,
    val url: String? = null,
    val description: String? = null,
    val image: ImageDto? = null,
    val type: String? = null,
    val year: String? = null,
    @SerialName("bayesian_rating")
    val bayesianRating: Double? = null,
    @SerialName("rating_votes")
    val ratingVotes: Int? = null,
    val genres: List<GenreDto>? = null,
    @SerialName("latest_chapter")
    val latestChapter: Int? = null,
    @SerialName("last_updated")
    val lastUpdated: ApiTimeDto? = null,
)

@Serializable
data class SeriesDetailDto(
    @SerialName("series_id")
    val seriesId: Long? = null,
    val title: String? = null,
    val url: String? = null,
    val associated: List<AssociatedTitleDto>? = null,
    val description: String? = null,
    val image: ImageDto? = null,
    val type: String? = null,
    val year: String? = null,
    @SerialName("bayesian_rating")
    val bayesianRating: Double? = null,
    @SerialName("rating_votes")
    val ratingVotes: Int? = null,
    val genres: List<GenreDto>? = null,
    val categories: List<CategoryDto>? = null,
    @SerialName("latest_chapter")
    val latestChapter: Int? = null,
    val status: String? = null,
    val licensed: Boolean? = null,
    val completed: Boolean? = null,
    val authors: List<ContributorDto>? = null,
    val publishers: List<PublisherDto>? = null,
    val publications: List<PublicationDto>? = null,
    val rank: SeriesRankDto? = null,
    val anime: AnimeDto? = null,
    @SerialName("related_series")
    val relatedSeries: List<RelatedSeriesDto>? = null,
    val recommendations: List<RecommendedSeriesDto>? = null,
    @SerialName("last_updated")
    val lastUpdated: ApiTimeDto? = null,
)

@Serializable
data class SeriesRankDto(
    val position: RankPositionDto? = null,
    @SerialName("old_position")
    val oldPosition: RankPositionDto? = null,
    val lists: ListCountsDto? = null,
)

@Serializable
data class RankPositionDto(
    val month: Int? = null,
)

/** How many members keep the series on each of their lists. */
@Serializable
data class ListCountsDto(
    val reading: Int? = null,
    val wish: Int? = null,
    val complete: Int? = null,
    val unfinished: Int? = null,
)

/** Where in the series the anime starts and ends, as free text. */
@Serializable
data class AnimeDto(
    val start: String? = null,
    val end: String? = null,
)

@Serializable
data class RelatedSeriesDto(
    @SerialName("relation_type")
    val relationType: String? = null,
    @SerialName("related_series_id")
    val seriesId: Long? = null,
    @SerialName("related_series_name")
    val seriesName: String? = null,
)

@Serializable
data class RecommendedSeriesDto(
    @SerialName("series_id")
    val seriesId: Long? = null,
    @SerialName("series_name")
    val seriesName: String? = null,
    @SerialName("series_image")
    val seriesImage: ImageDto? = null,
)

@Serializable
data class ImageDto(
    val url: ImageUrlsDto? = null,
    val height: Int? = null,
    val width: Int? = null,
)

@Serializable
data class ImageUrlsDto(
    val original: String? = null,
    val thumb: String? = null,
)

@Serializable
data class GenreDto(
    val genre: String? = null,
)

@Serializable
data class AssociatedTitleDto(
    val title: String? = null,
)

@Serializable
data class CategoryDto(
    val category: String? = null,
)

@Serializable
data class CategoryPrefixRequestDto(
    val category: String,
)

@Serializable
data class ContributorDto(
    val name: String? = null,
    @SerialName("author_id")
    val authorId: Long? = null,
    val url: String? = null,
    val type: String? = null,
)

@Serializable
data class PublisherDto(
    @SerialName("publisher_name")
    val publisherName: String? = null,
    @SerialName("publisher_id")
    val publisherId: Long? = null,
    val url: String? = null,
    val type: String? = null,
    val notes: String? = null,
)

/** A magazine or web platform that serialises a series. */
@Serializable
data class PublicationDto(
    @SerialName("publication_name")
    val publicationName: String? = null,
    val count: Int? = null,
)

@Serializable
data class AuthorSeriesRequestDto(
    val orderby: String,
)

@Serializable
data class AuthorSeriesDto(
    @SerialName("series_list")
    val series: List<CreditedSeriesDto>? = null,
)

@Serializable
data class PublisherSeriesDto(
    @SerialName("series_list")
    val series: List<CreditedSeriesDto>? = null,
    @SerialName("publication_list")
    val publications: List<PublicationDto>? = null,
)

/** Only an author's list names the genres. The year is a number here, but empty text when it is unknown. */
@Serializable
data class CreditedSeriesDto(
    @SerialName("series_id")
    val seriesId: Long? = null,
    val title: String? = null,
    val year: JsonElement? = null,
    val genres: List<String>? = null,
)

@Serializable
data class PublisherProfileDto(
    val name: String? = null,
    val type: String? = null,
    val info: String? = null,
    val site: String? = null,
    val stats: PublisherStatsDto? = null,
)

@Serializable
data class PublisherStatsDto(
    @SerialName("total_series")
    val totalSeries: Int? = null,
)

@Serializable
data class ReleaseSearchRequestDto(
    // The identifier of the series, as text.
    val search: String,
    @SerialName("search_type")
    val searchType: String = "series",
    @SerialName("include_metadata")
    val includeMetadata: Boolean = true,
    val page: Int,
    val perpage: Int,
)

@Serializable
data class ReleaseListDto(
    @SerialName("total_hits")
    val totalHits: Int? = null,
    val page: Int? = null,
    @SerialName("per_page")
    val perPage: Int? = null,
    val results: List<ReleaseResultDto>? = null,
)

@Serializable
data class ReleaseResultDto(
    val record: ReleaseRecordDto? = null,
    val metadata: ReleaseMetadataDto? = null,
)

/** The volume and chapter are text, because they can be "19c", "11 (end)", or "257-258". */
@Serializable
data class ReleaseRecordDto(
    val id: Long? = null,
    val title: String? = null,
    val volume: String? = null,
    val chapter: String? = null,
    val groups: List<ReleaseGroupDto>? = null,
    @SerialName("release_date")
    val releaseDate: String? = null,
    @SerialName("time_added")
    val timeAdded: ApiTimeDto? = null,
)

@Serializable
data class ReleaseGroupDto(
    val name: String? = null,
)

/**
 * On which list the member who asked has the series is an extra. It is not read here but in the
 * mapper, piece by piece, so an unexpected form of it cannot make the whole answer unreadable.
 */
@Serializable
data class ReleaseMetadataDto(
    val series: ReleaseSeriesDto? = null,
    @SerialName("user_list")
    val userList: JsonElement? = null,
)

/** The identifier is missing for a few releases that belong to no listed series. */
@Serializable
data class ReleaseSeriesDto(
    @SerialName("series_id")
    val seriesId: Long? = null,
    val title: String? = null,
)

@Serializable
data class ReviewSearchRequestDto(
    @SerialName("series_id")
    val seriesId: Long,
    val page: Int,
    val perpage: Int,
)

@Serializable
data class ReviewListDto(
    @SerialName("total_hits")
    val totalHits: Int? = null,
    val results: List<ReviewResultDto>? = null,
)

@Serializable
data class ReviewResultDto(
    val record: ReviewRecordDto? = null,
)

/** The name of the member who wrote the review is left out: Kiroku does not collect it. */
@Serializable
data class ReviewRecordDto(
    val id: Long? = null,
    @SerialName("body_excerpt")
    val bodyExcerpt: String? = null,
    val review: ReviewScoresDto? = null,
    @SerialName("time_added")
    val timeAdded: ApiTimeDto? = null,
)

@Serializable
data class ReviewScoresDto(
    val overall: Double? = null,
    val plot: Double? = null,
    val drawing: Double? = null,
    val characters: Double? = null,
    val enjoy: Double? = null,
)

@Serializable
data class ReviewDto(
    val body: String? = null,
)

@Serializable
data class CommentSearchRequestDto(
    val method: String,
    val page: Int,
    val perpage: Int,
)

@Serializable
data class CommentListDto(
    @SerialName("total_hits")
    val totalHits: Int? = null,
    val results: List<CommentResultDto>? = null,
)

@Serializable
data class CommentResultDto(
    val record: CommentRecordDto? = null,
    val metadata: CommentMetadataDto? = null,
)

/** The name of the member who wrote the comment is left out: Kiroku does not collect it. */
@Serializable
data class CommentRecordDto(
    val id: Long? = null,
    val subject: String? = null,
    val content: String? = null,
    // Votes for it minus votes against it, so it can be negative.
    val useful: Int? = null,
    @SerialName("time_added")
    val timeAdded: ApiTimeDto? = null,
)

@Serializable
data class CommentMetadataDto(
    // The score that whoever wrote the comment gave the series.
    @SerialName("author_series_rating")
    val authorRating: Double? = null,
)

/** How many members gave each score from 1 to 10. */
@Serializable
data class ScoreVotesListDto(
    val rainbow: List<ScoreVotesDto>? = null,
)

@Serializable
data class ScoreVotesDto(
    val rating: Int? = null,
    val count: Int? = null,
)

@Serializable
data class SeriesGroupsDto(
    @SerialName("group_list")
    val groups: List<GroupDto>? = null,
)

/** A scanlation group or, when [isOfficialPublisher] is set, a company that publishes the series legally. */
@Serializable
data class GroupDto(
    val name: String? = null,
    val active: Boolean? = null,
    @SerialName("official_publisher")
    val isOfficialPublisher: Boolean? = null,
    val social: GroupLinksDto? = null,
)

@Serializable
data class GroupLinksDto(
    val site: String? = null,
)

@Serializable
data class ApiTimeDto(
    val timestamp: Long? = null,
    @SerialName("as_rfc3339")
    val asRfc3339: String? = null,
    @SerialName("as_string")
    val asString: String? = null,
)

@Serializable
data class ApiErrorDto(
    val status: String,
    val reason: String,
    val context: JsonElement? = null,
)
