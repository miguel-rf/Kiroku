package com.kiroku.app.feature.lists

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.paging.compose.collectAsLazyPagingItems
import com.kiroku.app.core.common.SectionState
import com.kiroku.app.core.designsystem.KirokuTheme
import com.kiroku.app.core.model.ListEntry
import com.kiroku.app.core.model.ListKind
import com.kiroku.app.core.model.ListSort
import com.kiroku.app.core.model.ReadingList
import com.kiroku.app.core.model.SeriesSummary
import com.kiroku.app.data.repository.AccountState
import com.kiroku.app.wholeList
import kotlinx.coroutines.flow.flowOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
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
    private var searchText by mutableStateOf<String?>(null)

    @Test
    fun rowsThatWereNotLookedUpYet_askForTheirCover() {
        val missing = mutableListOf<Long>()
        state = state.copy(summaries = mapOf(3L to summary(3L, genre = "Action")))
        setScreen(listOf(entry(1L), entry(2L), entry(3L)), ListsActions(onCoverMissing = { missing += it }))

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

    @Test
    fun order_isChosenFromAMenuThatMentionsTheWebsite() {
        var chosen: ListSort? = null
        showList(ReadingList(id = 0L, title = "Reading List", sort = ListSort.TITLE))
        setScreen(actions = ListsActions(onSortSelected = { chosen = it }))

        composeRule.onNodeWithText("Sort: Title").performClick()
        composeRule.onNodeWithText("The order changes on the website too.").assertIsDisplayed()
        composeRule.onNodeWithText("Unread chapters").performClick()

        composeRule.runOnIdle { assertEquals(ListSort.UNREAD, chosen) }
    }

    @Test
    fun newList_needsANameAndSaysWhatItIsFor() {
        var created: Pair<String, ListKind>? = null
        setScreen(actions = ListsActions(onListCreated = { title, kind -> created = title to kind }))

        composeRule.onNodeWithContentDescription("More options").performClick()
        // The open list is one of those that MangaUpdates gives everybody.
        composeRule.onNodeWithText("Delete this list").assertDoesNotExist()
        composeRule.onNodeWithText("New list").performClick()
        composeRule.onNodeWithText("Create").assertIsNotEnabled()
        composeRule.onNode(hasSetTextAction()).performTextInput("Weekend reads ")
        composeRule.onNodeWithText("Wish list").performScrollTo().performClick()
        composeRule.onNodeWithText("Create").performClick()

        composeRule.runOnIdle { assertEquals("Weekend reads" to ListKind.WISH, created) }
    }

    @Test
    fun ownList_isDeletedOnlyAfterAQuestion() {
        var deletions = 0
        showList(ReadingList(id = 0L, title = "Mine", isOwn = true))
        setScreen(actions = ListsActions(onListDeleted = { deletions++ }))

        composeRule.onNodeWithContentDescription("More options").performClick()
        composeRule.onNodeWithText("Delete this list").performClick()
        composeRule.onNodeWithText("Delete “Mine”?").assertIsDisplayed()
        composeRule.runOnIdle { assertEquals(0, deletions) }
        composeRule.onNodeWithText("Delete").performClick()

        composeRule.runOnIdle { assertEquals(1, deletions) }
    }

    @Test
    fun findField_opensWithTheKeyboardAndCloses() {
        setScreen(actions = ListsActions(onSearchChanged = { searchText = it }))

        composeRule.onNodeWithText("Find in this list").performClick()
        composeRule.onNode(hasSetTextAction()).assertIsFocused().performTextInput("piece")
        composeRule.runOnIdle { assertEquals("piece", searchText) }
        // The keyboard can leave no room for it.
        composeRule.onNodeWithText("No title in this list matches.").assertExists()
        composeRule.onNodeWithContentDescription("End the search").performClick()

        composeRule.onNode(hasSetTextAction()).assertDoesNotExist()
        composeRule.runOnIdle { assertNull(searchText) }
    }

    private fun showList(list: ReadingList) {
        state = state.copy(lists = SectionState.Loaded(listOf(list)))
    }

    private fun setScreen(
        entries: List<ListEntry> = emptyList(),
        actions: ListsActions = ListsActions(),
    ) {
        composeRule.setContent {
            val flow = remember { flowOf(wholeList(entries)) }
            KirokuTheme(dynamicColor = false) {
                ListsScreen(
                    state = state,
                    entries = flow.collectAsLazyPagingItems(),
                    selectedSeriesId = null,
                    actions = actions,
                    searchText = searchText,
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
