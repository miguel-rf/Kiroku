package com.kiroku.app.data.repository

import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.PagingData
import androidx.paging.PagingSource
import androidx.paging.PagingState
import com.kiroku.app.core.network.AppFailure
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow

internal class RemotePage<T>(
    val items: List<T>,
    val isLast: Boolean,
) {
    /** [received] counts what the server sent, which can be more than the [items] that were usable. */
    constructor(
        items: List<T>,
        page: Int,
        received: Int,
        totalHits: Int?,
    ) : this(
        items = items,
        isLast = received < REMOTE_PAGE_SIZE || (totalHits != null && page * REMOTE_PAGE_SIZE >= totalHits),
    )
}

/** Pages that come straight from the server and are not saved. They can only be read from the first one on. */
internal class RemotePagingSource<T : Any>(
    private val loadPage: suspend (page: Int) -> RemotePage<T>,
) : PagingSource<Int, T>() {
    override suspend fun load(params: LoadParams<Int>): LoadResult<Int, T> {
        val page = params.key ?: FIRST_PAGE
        return try {
            val loaded = loadPage(page)
            LoadResult.Page(
                data = loaded.items,
                prevKey = null,
                nextKey = if (loaded.isLast) null else page + 1,
            )
        } catch (failure: CancellationException) {
            throw failure
        } catch (failure: AppFailure) {
            LoadResult.Error(failure)
        }
    }

    override fun getRefreshKey(state: PagingState<Int, T>): Int? = null

    private companion object {
        const val FIRST_PAGE = 1
    }
}

/** Loads page after page while the list is scrolled. */
internal fun <T : Any> remotePages(loadPage: suspend (page: Int) -> RemotePage<T>): Flow<PagingData<T>> = Pager(
    config =
    PagingConfig(
        pageSize = REMOTE_PAGE_SIZE,
        initialLoadSize = REMOTE_PAGE_SIZE,
        prefetchDistance = 5,
        enablePlaceholders = false,
    ),
    pagingSourceFactory = { RemotePagingSource(loadPage) },
).flow

internal const val REMOTE_PAGE_SIZE = 25
