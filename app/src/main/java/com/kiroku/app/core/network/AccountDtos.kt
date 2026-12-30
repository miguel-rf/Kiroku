package com.kiroku.app.core.network

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject

@Serializable
class LoginRequestDto(
    val username: String,
    val password: String,
)

/** The contract leaves the content of [context] open. After signing in it holds the session token. */
@Serializable
class LoginResponseDto(
    val status: String? = null,
    val reason: String? = null,
    val context: JsonElement? = null,
)

/** The identifiers of the five standard lists start at zero, so zero is not a missing value here. */
@Serializable
data class ReadingListDto(
    @SerialName("list_id")
    val listId: Long? = null,
    val title: String? = null,
    val type: String? = null,
    val custom: Boolean? = null,
    // Kept as it came, because changing one option means sending all of them back.
    val options: JsonElement? = null,
)

/** Whatever is null is left out of the request and stays as it is. */
@Serializable
data class ReadingListUpdateDto(
    val title: String? = null,
    val type: String? = null,
    val options: JsonObject? = null,
)

@Serializable
data class ListSearchRequestDto(
    val page: Int,
    val perpage: Int,
    val search: String? = null,
)

@Serializable
data class ListSearchResponseDto(
    @SerialName("total_hits")
    val totalHits: Int? = null,
    val results: List<ListResultDto>? = null,
)

@Serializable
data class ListResultDto(
    val record: ListEntryDto? = null,
    val metadata: ListEntryMetadataDto? = null,
)

@Serializable
data class ListEntryMetadataDto(
    val series: SeriesRecordDto? = null,
    @SerialName("user_rating")
    val userRating: Double? = null,
)

@Serializable
data class ListEntryDto(
    val series: ListSeriesDto? = null,
    @SerialName("list_id")
    val listId: Long? = null,
    val status: ListStatusDto? = null,
)

@Serializable
data class ListSeriesDto(
    val id: Long,
    val title: String? = null,
)

@Serializable
data class ListStatusDto(
    val volume: Int? = null,
    val chapter: Int? = null,
)

@Serializable
data class ListImportDto(
    @SerialName("series_title")
    val seriesTitle: String,
)

@Serializable
data class RatingDto(
    val rating: Double? = null,
)
