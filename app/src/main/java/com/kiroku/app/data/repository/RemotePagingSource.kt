package com.kiroku.app.data.repository

import androidx.paging.PagingSource
import androidx.paging.PagingState
import com.kiroku.app.core.network.AppFailure
import kotlinx.coroutines.CancellationException

internal class RemotePage<T>(
    val items: List<T>,
    val isLast: Boolean,
)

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
