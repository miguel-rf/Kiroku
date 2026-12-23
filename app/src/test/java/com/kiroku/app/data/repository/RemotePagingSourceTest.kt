package com.kiroku.app.data.repository

import androidx.paging.PagingConfig
import androidx.paging.PagingSource.LoadResult
import androidx.paging.testing.TestPager
import com.kiroku.app.core.network.AppFailure
import com.kiroku.app.core.network.FailureKind
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RemotePagingSourceTest {
    @Test
    fun pages_followEachOtherUntilTheLastOne() = runTest {
        val requested = mutableListOf<Int>()
        val pager =
            pager { page ->
                requested += page
                RemotePage(items = listOf("$page a", "$page b"), isLast = page == 2)
            }

        pager.refresh()
        pager.append()

        assertEquals(listOf(1, 2), requested)
        assertEquals(listOf("1 a", "1 b", "2 a", "2 b"), pager.getPages().flatMap { it.data })
        assertNull(pager.getLastLoadedPage()?.nextKey)
        // There is nothing before the first page or after the last one.
        assertNull(pager.prepend())
        assertNull(pager.append())
    }

    @Test
    fun rowThatMovedToTheNextPage_isShownOnce() = runTest {
        val pager =
            pager { page ->
                RemotePage(items = if (page == 1) listOf("new", "shared") else listOf("shared", "old"), isLast = page == 2)
            }

        pager.refresh()
        pager.append()

        assertEquals(listOf("new", "shared", "old"), pager.getPages().flatMap { it.data })
    }

    @Test
    fun failedPage_reportsWhatWentWrong() = runTest {
        val failure = AppFailure(FailureKind.OFFLINE)
        val pager = pager { throw failure }

        val result = pager.refresh()

        assertEquals(failure, (result as LoadResult.Error).throwable)
    }

    private fun pager(loadPage: suspend (Int) -> RemotePage<String>): TestPager<Int, String> = TestPager(
        config = PagingConfig(pageSize = 2, enablePlaceholders = false),
        pagingSource = RemotePagingSource(key = { it }, loadPage = loadPage),
    )
}
