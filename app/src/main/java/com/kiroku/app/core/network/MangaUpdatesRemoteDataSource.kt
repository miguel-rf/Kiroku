package com.kiroku.app.core.network

import kotlinx.serialization.json.Json

/** The parts of the API that work without an account. */
class MangaUpdatesRemoteDataSource(
    private val api: MangaUpdatesApi,
    private val runner: RequestRunner,
    // The session of the signed-in member, or null. Only the requests that name it below carry it.
    private val authorization: suspend () -> String? = { null },
) {
    constructor(api: MangaUpdatesApi, json: Json, pacer: RequestPacer = RequestPacer()) : this(api, RequestRunner(json, pacer))

    /** Carries the session, so the answer says which series are on the member's lists. */
    suspend fun searchSeries(request: SeriesSearchRequestDto): SeriesSearchResponseDto = runner.execute(isSearch = true) {
        api.searchSeries(authorization(), request)
    }

    // Counted as a search because it is sent while the user is typing.
    suspend fun findCategories(prefix: String): List<CategoryDto> = runner.execute(isSearch = true) { api.findCategories(CategoryPrefixRequestDto(category = prefix)) }

    suspend fun getSeries(seriesId: Long): SeriesDetailDto = runner.execute { api.getSeries(seriesId) }

    suspend fun getSeriesGroups(seriesId: Long): SeriesGroupsDto = runner.execute { api.getSeriesGroups(seriesId) }

    suspend fun getAuthorSeries(authorId: Long): AuthorSeriesDto = runner.execute {
        api.getAuthorSeries(authorId, AuthorSeriesRequestDto(orderby = "year"))
    }

    suspend fun getPublisher(publisherId: Long): PublisherProfileDto = runner.execute { api.getPublisher(publisherId) }

    suspend fun getPublisherSeries(publisherId: Long): PublisherSeriesDto = runner.execute { api.getPublisherSeries(publisherId) }

    suspend fun searchReleases(request: ReleaseSearchRequestDto): ReleaseListDto = runner.execute(isSearch = true) { api.searchReleases(request) }

    suspend fun searchReviews(request: ReviewSearchRequestDto): ReviewListDto = runner.execute(isSearch = true) { api.searchReviews(request) }

    suspend fun getReview(reviewId: Long): ReviewDto = runner.execute { api.getReview(reviewId) }

    suspend fun searchComments(
        seriesId: Long,
        request: CommentSearchRequestDto,
    ): CommentListDto = runner.execute(isSearch = true) { api.searchComments(seriesId, request) }

    suspend fun getScoreVotes(seriesId: Long): ScoreVotesListDto = runner.execute { api.getScoreVotes(seriesId) }

    /**
     * Set [asMember] for a list on the screen, which marks the series on the member's lists. The
     * check in the background has no use for the session and sends none.
     */
    suspend fun getReleaseDays(
        page: Int,
        asMember: Boolean = false,
    ): ReleaseListDto = runner.execute(isSearch = true) {
        // Release lists count against the same limit as searches.
        api.getReleaseDays(authorization = if (asMember) authorization() else null, page = page)
    }
}
