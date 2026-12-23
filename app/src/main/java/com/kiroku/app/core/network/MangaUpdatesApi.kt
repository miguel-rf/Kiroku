package com.kiroku.app.core.network

import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query

interface MangaUpdatesApi {
    @POST("series/search")
    suspend fun searchSeries(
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

    /** Every release of two days, newest first. Page 1 holds today and yesterday. */
    @GET("releases/days")
    suspend fun getReleaseDays(
        @Query("page") page: Int,
        @Query("include_metadata") includeMetadata: Boolean = true,
    ): Response<ReleaseListDto>
}
