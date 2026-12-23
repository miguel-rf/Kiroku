package com.kiroku.app.core.network

import kotlinx.coroutines.CancellationException
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import retrofit2.Response
import java.io.IOException
import java.io.InterruptedIOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

class MangaUpdatesRemoteDataSource(
    private val api: MangaUpdatesApi,
    private val json: Json,
    private val pacer: RequestPacer = RequestPacer(),
) {
    suspend fun searchSeries(request: SeriesSearchRequestDto): SeriesSearchResponseDto = execute(isSearch = true) { api.searchSeries(request) }

    // Counted as a search because it is sent while the user is typing.
    suspend fun findCategories(prefix: String): List<CategoryDto> = execute(isSearch = true) { api.findCategories(CategoryPrefixRequestDto(category = prefix)) }

    suspend fun getSeries(seriesId: Long): SeriesDetailDto = execute { api.getSeries(seriesId) }

    suspend fun getSeriesGroups(seriesId: Long): SeriesGroupsDto = execute { api.getSeriesGroups(seriesId) }

    suspend fun getAuthorSeries(authorId: Long): AuthorSeriesDto = execute {
        api.getAuthorSeries(authorId, AuthorSeriesRequestDto(orderby = "year"))
    }

    suspend fun getPublisher(publisherId: Long): PublisherProfileDto = execute { api.getPublisher(publisherId) }

    suspend fun getPublisherSeries(publisherId: Long): PublisherSeriesDto = execute { api.getPublisherSeries(publisherId) }

    suspend fun searchReleases(request: ReleaseSearchRequestDto): ReleaseListDto = execute(isSearch = true) { api.searchReleases(request) }

    suspend fun searchReviews(request: ReviewSearchRequestDto): ReviewListDto = execute(isSearch = true) { api.searchReviews(request) }

    suspend fun getReview(reviewId: Long): ReviewDto = execute { api.getReview(reviewId) }

    suspend fun getScoreVotes(seriesId: Long): ScoreVotesListDto = execute { api.getScoreVotes(seriesId) }

    // Release lists count against the same limit as searches.
    suspend fun getReleaseDays(page: Int): ReleaseListDto = execute(isSearch = true) { api.getReleaseDays(page) }

    private suspend fun <T> execute(
        isSearch: Boolean = false,
        block: suspend () -> Response<T>,
    ): T {
        val response =
            try {
                pacer.awaitTurn(isSearch)
                block()
            } catch (failure: CancellationException) {
                // Cancellation is control flow, not a failure. Wrapping it would
                // surface an "unknown error" for every superseded search.
                throw failure
            } catch (failure: AppFailure) {
                throw failure
            } catch (failure: SocketTimeoutException) {
                throw AppFailure(FailureKind.TIMEOUT, cause = failure)
            } catch (failure: InterruptedIOException) {
                throw AppFailure(FailureKind.TIMEOUT, cause = failure)
            } catch (failure: UnknownHostException) {
                throw AppFailure(FailureKind.OFFLINE, cause = failure)
            } catch (failure: ConnectException) {
                throw AppFailure(FailureKind.OFFLINE, cause = failure)
            } catch (failure: SerializationException) {
                throw AppFailure(FailureKind.SERIALIZATION, cause = failure)
            } catch (failure: IOException) {
                val serializationCause =
                    generateSequence(failure.cause, Throwable::cause)
                        .filterIsInstance<SerializationException>()
                        .firstOrNull()
                if (serializationCause != null) {
                    throw AppFailure(FailureKind.SERIALIZATION, cause = serializationCause)
                }
                throw AppFailure(FailureKind.OFFLINE, cause = failure)
            } catch (failure: Throwable) {
                throw AppFailure(FailureKind.UNKNOWN, cause = failure)
            }

        if (response.isSuccessful) {
            return response.body()
                ?: throw AppFailure(
                    kind = FailureKind.SERIALIZATION,
                    diagnosticReason = "Successful response did not contain a JSON body",
                )
        }

        // Reading or decoding the error body is best-effort: a truncated or
        // non-JSON body must not replace the HTTP status classification below.
        val error =
            runCatching {
                response.errorBody()?.string()?.let { body -> json.decodeFromString<ApiErrorDto>(body) }
            }.getOrNull()
        val retryAfterSeconds = response.headers()["Retry-After"]?.trim()?.toLongOrNull()
        if (response.code() == TOO_MANY_REQUESTS || response.code() == SERVICE_BUSY) {
            pacer.pause(retryAfterSeconds)
        }
        throw AppFailure(
            kind =
            when (response.code()) {
                400 -> FailureKind.VALIDATION
                401 -> FailureKind.AUTHENTICATION
                403 -> FailureKind.PERMISSION
                404 -> FailureKind.NOT_FOUND
                408 -> FailureKind.TIMEOUT
                TOO_MANY_REQUESTS -> FailureKind.RATE_LIMITED
                in 500..599 -> FailureKind.SERVER
                else -> FailureKind.UNKNOWN
            },
            diagnosticReason = error?.reason,
            retryAfterSeconds = retryAfterSeconds,
        )
    }

    private companion object {
        const val TOO_MANY_REQUESTS = 429
        const val SERVICE_BUSY = 503
    }
}
