package com.kiroku.app.feature.search

import androidx.compose.runtime.remember
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.paging.PagingData
import androidx.paging.compose.collectAsLazyPagingItems
import com.kiroku.app.core.designsystem.KirokuTheme
import com.kiroku.app.core.model.ListMark
import com.kiroku.app.core.model.RecentSearch
import com.kiroku.app.core.model.SearchSort
import com.kiroku.app.core.model.SeriesSummary
import kotlinx.coroutines.flow.flowOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test

class SearchScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun initialStateExplainsHowToSearch() {
        setScreen(state = SearchUiState(), pages = PagingData.empty())

        composeRule
            .onNodeWithText("Find your next series")
            .assertIsDisplayed()
    }

    @Test
    fun cachedResultCanBeSelectedWhileOffline() {
        var selectedId: Long? = null
        setScreen(
            state = SearchUiState(query = "One Piece", isOffline = true),
            pages = PagingData.from(listOf(summary())),
            onSeriesSelected = { selectedId = it },
        )

        composeRule.onNodeWithText("Offline · showing saved content").assertIsDisplayed()
        composeRule
            .onNode(
                hasText("One Piece") and
                    hasClickAction() and
                    hasSetTextAction().not(),
            )
            .performClick()

        composeRule.runOnIdle {
            assertEquals(SERIES_ID, selectedId)
        }
    }

    @Test
    fun resultOnAListSaysHowFarItIsRead() {
        setScreen(
            state = SearchUiState(query = "One Piece"),
            pages = PagingData.from(listOf(summary())),
            marks = mapOf(SERIES_ID to ListMark("Reading List", chapter = 5)),
        )

        composeRule.onNodeWithContentDescription("On your lists: Reading List · Chapter 5").assertIsDisplayed()
    }

    @Test
    fun recentSearchCanBeRepeatedAndRemoved() {
        var selected: String? = null
        var removed: String? = null
        setScreen(
            state =
            SearchUiState(
                recentSearches = listOf(RecentSearch(query = "One Piece", searchedAtEpochMillis = 1L)),
            ),
            pages = PagingData.empty(),
            onRecentSearchSelected = { selected = it },
            onRecentSearchRemoved = { removed = it },
        )

        composeRule.onNodeWithContentDescription("Remove One Piece from recent searches").performClick()
        composeRule.runOnIdle {
            assertEquals("One Piece", removed)
            assertNull(selected)
        }

        composeRule.onNodeWithText("One Piece").performClick()
        composeRule.runOnIdle { assertEquals("One Piece", selected) }
    }

    @Test
    fun sortOrderCanBeChosenFromTheMenu() {
        var selectedSort: SearchSort? = null
        setScreen(
            state = SearchUiState(),
            pages = PagingData.empty(),
            onSortSelected = { selectedSort = it },
        )

        composeRule.onNodeWithText("Sort").performClick()
        composeRule.onNodeWithText("Rating").performClick()

        composeRule.runOnIdle { assertEquals(SearchSort.RATING, selectedSort) }
    }

    private fun setScreen(
        state: SearchUiState,
        pages: PagingData<SeriesSummary>,
        marks: Map<Long, ListMark> = emptyMap(),
        onRecentSearchSelected: (String) -> Unit = {},
        onRecentSearchRemoved: (String) -> Unit = {},
        onSortSelected: (SearchSort) -> Unit = {},
        onSeriesSelected: (Long) -> Unit = {},
    ) {
        composeRule.setContent {
            val flow = remember { flowOf(pages) }
            KirokuTheme(dynamicColor = false) {
                SearchScreen(
                    state = state,
                    results = flow.collectAsLazyPagingItems(),
                    marks = marks,
                    selectedSeriesId = null,
                    onQueryChanged = {},
                    onSubmitQuery = {},
                    onRecentSearchSelected = onRecentSearchSelected,
                    onRecentSearchRemoved = onRecentSearchRemoved,
                    onClearRecentSearches = {},
                    onTypeToggled = {},
                    onFilterToggled = {},
                    onSortSelected = onSortSelected,
                    onClearFilters = {},
                    onSeriesSelected = onSeriesSelected,
                    onDismissError = {},
                )
            }
        }
    }

    private fun summary(): SeriesSummary = SeriesSummary(
        id = SERIES_ID,
        title = "One Piece",
        url = null,
        description = null,
        cover = null,
        type = "Manga",
        year = "1997",
        rating = 8.9,
        ratingVotes = 100,
        genres = listOf("Action"),
        latestChapter = 1120,
        lastUpdatedEpochSeconds = null,
    )

    private companion object {
        const val SERIES_ID = 55_099_564_912L
    }
}
