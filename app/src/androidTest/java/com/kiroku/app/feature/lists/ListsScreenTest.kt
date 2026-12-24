package com.kiroku.app.feature.lists

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.paging.LoadState
import androidx.paging.LoadStates
import androidx.paging.PagingData
import androidx.paging.compose.collectAsLazyPagingItems
import com.kiroku.app.core.common.SectionState
import com.kiroku.app.core.designsystem.KirokuTheme
import com.kiroku.app.core.model.ListEntry
import com.kiroku.app.core.model.ReadingList
import com.kiroku.app.core.model.SeriesSummary
import com.kiroku.app.data.repository.AccountState
import kotlinx.coroutines.flow.flowOf
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class ListsScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    private var state by mutableStateOf(
        ListsUiState(
            account = AccountState.SignedIn("reader"),
            lists = SectionState.Loaded(listOf(ReadingList(id = 0L, title = "Reading List"))),
            selectedListId = 0L,
        ),
    )

    @Test
    fun rowsThatWereNotLookedUpYet_askForTheirCover() {
        val missing = mutableListOf<Long>()
        state = state.copy(summaries = mapOf(3L to summary(3L, genre = "Action")))
        setScreen(listOf(entry(1L), entry(2L), entry(3L)), onCoverMissing = { missing += it })

        composeRule.waitUntil(timeoutMillis = 10_000L) { missing.size == 2 }

        composeRule.runOnIdle { assertEquals(setOf(1L, 2L), missing.toSet()) }
    }

    @Test
    fun title_isHiddenOnceItsGenresAreKnown() {
        setScreen(listOf(entry(1L)))
        composeRule.onNodeWithText("Series 1").assertIsDisplayed()

        composeRule.runOnIdle { state = state.copy(summaries = mapOf(1L to summary(1L, genre = "Hentai"))) }

        composeRule.onNodeWithText("Series 1").assertDoesNotExist()
        composeRule.onNodeWithText("A title that is hidden by your settings").assertIsDisplayed()
    }

    @Test
    fun chapter_isNotComparedWithAnOlderOne() {
        setScreen(listOf(entry(1L, chapter = 70, latestChapter = 74), entry(2L, chapter = 111, latestChapter = 84)))

        composeRule.onNodeWithText("Chapter 70 of 74").assertIsDisplayed()
        composeRule.onNodeWithText("Chapter 111").assertIsDisplayed()
    }

    private fun setScreen(
        entries: List<ListEntry>,
        onCoverMissing: (Long) -> Unit = {},
    ) {
        val end = LoadState.NotLoading(endOfPaginationReached = true)
        val pages = PagingData.from(entries, sourceLoadStates = LoadStates(refresh = end, prepend = end, append = end))
        composeRule.setContent {
            val flow = remember { flowOf(pages) }
            KirokuTheme(dynamicColor = false) {
                ListsScreen(
                    state = state,
                    entries = flow.collectAsLazyPagingItems(),
                    selectedSeriesId = null,
                    actions = ListsActions(onCoverMissing = onCoverMissing),
                )
            }
        }
    }

    private fun entry(
        seriesId: Long,
        chapter: Int = 1,
        latestChapter: Int? = null,
    ): ListEntry = ListEntry(
        seriesId = seriesId,
        title = "Series $seriesId",
        listId = 0L,
        chapter = chapter,
        volume = null,
        latestChapter = latestChapter,
    )

    private fun summary(
        seriesId: Long,
        genre: String,
    ): SeriesSummary = SeriesSummary(
        id = seriesId,
        title = "Series $seriesId",
        url = null,
        description = null,
        cover = null,
        type = null,
        year = null,
        rating = null,
        ratingVotes = null,
        genres = listOf(genre),
        latestChapter = null,
        lastUpdatedEpochSeconds = null,
    )
}
