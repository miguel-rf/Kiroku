package com.kiroku.app.core.network

import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path

/**
 * The parts of the API that act for a signed-in member. Every function takes the
 * authorization on its own, so no other request can carry it by accident.
 */
interface MangaUpdatesAccountApi {
    @PUT("account/login")
    suspend fun signIn(
        @Body request: LoginRequestDto,
    ): Response<LoginResponseDto>

    @GET("lists")
    suspend fun getLists(
        @Header("Authorization") authorization: String,
    ): Response<List<ReadingListDto>>

    @POST("lists")
    suspend fun createList(
        @Header("Authorization") authorization: String,
        @Body list: ReadingListUpdateDto,
    ): Response<ResponseBody>

    @GET("lists/{id}")
    suspend fun getList(
        @Header("Authorization") authorization: String,
        @Path("id") listId: Long,
    ): Response<ReadingListDto>

    @PATCH("lists/{id}")
    suspend fun updateList(
        @Header("Authorization") authorization: String,
        @Path("id") listId: Long,
        @Body list: ReadingListUpdateDto,
    ): Response<ResponseBody>

    /** Only for lists that the member made. The standard ones cannot be removed. */
    @DELETE("lists/{id}")
    suspend fun deleteList(
        @Header("Authorization") authorization: String,
        @Path("id") listId: Long,
    ): Response<ResponseBody>

    @POST("lists/{id}/search")
    suspend fun getListEntries(
        @Header("Authorization") authorization: String,
        @Path("id") listId: Long,
        @Body request: ListSearchRequestDto,
    ): Response<ListSearchResponseDto>

    /** Answers "not found" while the series is on no list. */
    @GET("lists/series/{id}")
    suspend fun getListEntry(
        @Header("Authorization") authorization: String,
        @Path("id") seriesId: Long,
    ): Response<ListEntryDto>

    @POST("lists/series")
    suspend fun addToList(
        @Header("Authorization") authorization: String,
        @Body entries: List<ListEntryDto>,
    ): Response<ResponseBody>

    @POST("lists/series/update")
    suspend fun updateListEntries(
        @Header("Authorization") authorization: String,
        @Body entries: List<ListEntryDto>,
    ): Response<ResponseBody>

    @POST("lists/series/delete")
    suspend fun removeFromLists(
        @Header("Authorization") authorization: String,
        @Body seriesIds: List<Long>,
    ): Response<ResponseBody>

    @POST("lists/{id}/series/bulk")
    suspend fun importTitles(
        @Header("Authorization") authorization: String,
        @Path("id") listId: Long,
        @Body titles: List<ListImportDto>,
    ): Response<ResponseBody>

    @GET("series/{id}/rating")
    suspend fun getRating(
        @Header("Authorization") authorization: String,
        @Path("id") seriesId: Long,
    ): Response<RatingDto>

    @PUT("series/{id}/rating")
    suspend fun setRating(
        @Header("Authorization") authorization: String,
        @Path("id") seriesId: Long,
        @Body rating: RatingDto,
    ): Response<ResponseBody>

    @DELETE("series/{id}/rating")
    suspend fun deleteRating(
        @Header("Authorization") authorization: String,
        @Path("id") seriesId: Long,
    ): Response<ResponseBody>
}
