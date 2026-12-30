package com.kiroku.app.feature.releases

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.paging.compose.collectAsLazyPagingItems
import com.kiroku.app.core.common.formatReleaseDay
import com.kiroku.app.core.designsystem.KirokuTheme
import com.kiroku.app.core.model.ListMark
import com.kiroku.app.core.model.NewRelease
import com.kiroku.app.core.model.SeriesRelease
import com.kiroku.app.core.model.SeriesSummary
import com.kiroku.app.wholeList
import kotlinx.coroutines.flow.flowOf
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class NewReleasesScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    private var state by mutableStateOf(NewReleasesUiState())

    @Test
    fun titleThatTurnsOutToBeHidden_leavesTheDayToTheOthers() {
        setScreen(listOf(release(1L, TODAY), release(2L, TODAY), release(3L, YESTERDAY)))
        composeRule.onNodeWithText("Series 1").assertIsDisplayed()

        composeRule.runOnIdle {
            state = state.copy(summaries = mapOf(1L to summary(1L, "Hentai"), 3L to summary(3L, "Hentai")))
        }

        composeRule.onNodeWithText("Series 1").assertDoesNotExist()
        composeRule.onNodeWithText("Series 2").assertIsDisplayed()
        composeRule.onNodeWithText(formatReleaseDay(TODAY)).assertIsDisplayed()
        // A day of which nothing is left has no heading either.
        composeRule.onNodeWithText(formatReleaseDay(YESTERDAY)).assertDoesNotExist()
    }

    @Test
    fun rows_askForTheirCoverAndOpenTheirSeries() {
        val missing = mutableListOf<Long>()
        val opened = mutableListOf<Long>()
        state = state.copy(summaries = mapOf(2L to summary(2L, "Action")))
        setScreen(
            listOf(release(1L, TODAY), release(2L, TODAY)),
            onCoverMissing = { missing += it },
            onSeriesSelected = { opened += it },
        )

        composeRule.waitUntil(timeoutMillis = 10_000L) { missing.isNotEmpty() }
        composeRule.onNodeWithText("Series 2").performClick()

        composeRule.runOnIdle {
            assertEquals(listOf(1L), missing)
            assertEquals(listOf(2L), opened)
        }
    }

    @Test
    fun seriesOfTheReader_standOut() {
        state = state.copy(followedIds = setOf(1L), marks = mapOf(2L to ListMark(listTitle = null, chapter = 0)))
        setScreen(listOf(release(1L, TODAY), release(2L, TODAY)))

        composeRule.onNodeWithContentDescription("You follow this series").assertIsDisplayed()
        // The names of the lists can be unknown, and nobody has read chapter 0.
        composeRule.onNodeWithContentDescription("On your lists: One of your lists").assertIsDisplayed()
    }

    private fun setScreen(
        releases: List<NewRelease>,
        onCoverMissing: (Long) -> Unit = {},
        onSeriesSelected: (Long) -> Unit = {},
    ) {
        composeRule.setContent {
            val flow = remember { flowOf(wholeList(releases)) }
            KirokuTheme(dynamicColor = false) {
                NewReleasesScreen(
                    releases = flow.collectAsLazyPagingItems(),
                    state = state,
                    onCoverMissing = onCoverMissing,
                    onSeriesSelected = onSeriesSelected,
                    onBack = {},
                )
            }
        }
    }

    private fun release(
        seriesId: Long,
        day: String,
    ): NewRelease = NewRelease(
        seriesId = seriesId,
        seriesTitle = "Series $seriesId",
        release = SeriesRelease(id = seriesId * 10L, volume = null, chapter = "5", groups = listOf("Group"), day = day),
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

    private companion object {
        const val TODAY = "2026-12-30"
        const val YESTERDAY = "2026-12-29"
    }
}
