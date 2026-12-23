package com.kiroku.app.data.repository

import androidx.paging.ExperimentalPagingApi
import androidx.paging.LoadType
import androidx.paging.PagingState
import androidx.paging.RemoteMediator
import androidx.room.withTransaction
import com.kiroku.app.core.common.Clock
import com.kiroku.app.core.database.KirokuDatabase
import com.kiroku.app.core.database.SeriesSummaryEntity
import com.kiroku.app.core.model.SearchSpec
import com.kiroku.app.core.network.AppFailure
import com.kiroku.app.core.network.FailureKind
import com.kiroku.app.core.network.MangaUpdatesRemoteDataSource
import kotlinx.coroutines.CancellationException

@OptIn(ExperimentalPagingApi::class)
class SeriesSearchRemoteMediator(
    private val spec: SearchSpec,
    private val database: KirokuDatabase,
    remoteDataSource: MangaUpdatesRemoteDataSource,
    private val clock: Clock,
) : RemoteMediator<Int, SeriesSummaryEntity>() {
    private val searchDao = database.searchDao()
    private val pageLoader = SearchPageLoader(spec, database, remoteDataSource, clock)

    override suspend fun initialize(): InitializeAction {
        val now = clock.nowEpochMillis()
        val canReuseCache =
            database.withTransaction {
                val query = searchDao.getQuery(spec.cacheKey) ?: return@withTransaction false
                val key = searchDao.getRemoteKey(spec.cacheKey) ?: return@withTransaction false
                val ageMillis = now - query.updatedAtEpochMillis
                // The remaining pages of a partial result set come from the
                // server later, so the pages already stored must be recent
                // enough to still line up with them.
                val timeoutMillis =
                    if (key.endOfPaginationReached) {
                        COMPLETE_CACHE_TIMEOUT_MILLIS
                    } else {
                        PARTIAL_CACHE_TIMEOUT_MILLIS
                    }
                ageMillis in 0..timeoutMillis
            }
        return if (canReuseCache) {
            InitializeAction.SKIP_INITIAL_REFRESH
        } else {
            InitializeAction.LAUNCH_INITIAL_REFRESH
        }
    }

    override suspend fun load(
        loadType: LoadType,
        state: PagingState<Int, SeriesSummaryEntity>,
    ): MediatorResult {
        val page =
            when (loadType) {
                LoadType.REFRESH -> {
                    SearchPageLoader.FIRST_PAGE
                }

                LoadType.PREPEND -> {
                    return MediatorResult.Success(endOfPaginationReached = true)
                }

                LoadType.APPEND -> {
                    val key =
                        database.withTransaction {
                            searchDao.getRemoteKey(spec.cacheKey)
                        }
                    key?.nextPage
                        ?: return MediatorResult.Success(
                            endOfPaginationReached = key?.endOfPaginationReached ?: true,
                        )
                }
            }

        return try {
            val endReached = pageLoader.load(page = page, isRefresh = loadType == LoadType.REFRESH)
            MediatorResult.Success(endOfPaginationReached = endReached)
        } catch (failure: CancellationException) {
            throw failure
        } catch (failure: AppFailure) {
            MediatorResult.Error(failure)
        } catch (failure: Throwable) {
            MediatorResult.Error(
                AppFailure(
                    kind = FailureKind.UNKNOWN,
                    diagnosticReason = "Unexpected search paging failure",
                    cause = failure,
                ),
            )
        }
    }

    companion object {
        const val NETWORK_PAGE_SIZE = SearchPageLoader.PAGE_SIZE
        private const val COMPLETE_CACHE_TIMEOUT_MILLIS = 6L * 60L * 60L * 1_000L
        private const val PARTIAL_CACHE_TIMEOUT_MILLIS = 60L * 60L * 1_000L
    }
}
