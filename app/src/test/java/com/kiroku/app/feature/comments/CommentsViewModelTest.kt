package com.kiroku.app.feature.comments

import com.kiroku.app.core.model.CommentOrder
import com.kiroku.app.test.FakeOnlineCatalogue
import com.kiroku.app.test.MainDispatcherRule
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class CommentsViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @Test
    fun eachOrder_isAskedForOnce() = runTest {
        val catalogue = FakeOnlineCatalogue()
        val viewModel = CommentsViewModel(seriesId = 42L, catalogue = catalogue)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.shown.collectLatest { stream -> stream.pages.collect {} }
        }
        runCurrent()
        assertEquals(CommentOrder.MOST_USEFUL, viewModel.shown.value.order)

        listOf(CommentOrder.NEWEST, CommentOrder.MOST_USEFUL).forEach { order ->
            viewModel.selectOrder(order)
            runCurrent()
            assertEquals(order, viewModel.shown.value.order)
        }

        assertEquals(listOf("comments 42 MOST_USEFUL", "comments 42 NEWEST"), catalogue.requests)
    }
}
