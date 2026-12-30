package com.kiroku.app.core.network

import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query

/**
 * The parts of the API that work without an account. Two of them also take the session of a
 * member. The answer then says which of the series are on the member's lists.
 */
interface MangaUpdatesApi {
    @POST("series/search")
    suspend fun searchSeries(
        @Header("Authorization") authorization: String?,
        @Body request: SeriesSearchRequestDto,
    ): Response<SeriesSearchResponseDto>

    /** Tag names that start with the given letters. The contract calls tags categories. */
    @POST("categories/findByPrefix")
    suspend fun findCategories(
        @Body request: CategoryPrefixRequestDto,
    ): Response<List<CategoryDto>>

    @GET("series/{id}")
    suspend fun getSeries(
        @Path("id") seriesId: Long,
    ): Response<SeriesDetailDto>

    @GET("series/{id}/groups")
    suspend fun getSeriesGroups(
        @Path("id") seriesId: Long,
    ): Response<SeriesGroupsDto>

    @POST("authors/{id}/series")
    suspend fun getAuthorSeries(
        @Path("id") authorId: Long,
        @Body request: AuthorSeriesRequestDto,
    ): Response<AuthorSeriesDto>

    @GET("publishers/{id}")
    suspend fun getPublisher(
        @Path("id") publisherId: Long,
    ): Response<PublisherProfileDto>

    /** The whole list in one answer, which is several megabytes for the largest publishers. */
    @GET("publishers/{id}/series")
    suspend fun getPublisherSeries(
        @Path("id") publisherId: Long,
    ): Response<PublisherSeriesDto>

    /** The releases of one series, newest first. */
    @POST("releases/search")
    suspend fun searchReleases(
        @Body request: ReleaseSearchRequestDto,
    ): Response<ReleaseListDto>

    @POST("reviews/search")
    suspend fun searchReviews(
        @Body request: ReviewSearchRequestDto,
    ): Response<ReviewListDto>

    @GET("reviews/{id}")
    suspend fun getReview(
        @Path("id") reviewId: Long,
    ): Response<ReviewDto>

    /** What members wrote about a series in a few lines. The answer holds the whole texts. */
    @POST("series/{id}/comments/search")
    suspend fun searchComments(
        @Path("id") seriesId: Long,
        @Body request: CommentSearchRequestDto,
    ): Response<CommentListDto>

    @GET("series/{id}/ratingrainbow")
    suspend fun getScoreVotes(
        @Path("id") seriesId: Long,
    ): Response<ScoreVotesListDto>

    /** Every release of two days, newest first. Page 1 holds today and yesterday. */
    @GET("releases/days")
    suspend fun getReleaseDays(
        @Header("Authorization") authorization: String?,
        @Query("page") page: Int,
        @Query("include_metadata") includeMetadata: Boolean = true,
    ): Response<ReleaseListDto>
}
