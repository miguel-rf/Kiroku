package com.kiroku.app.feature.series

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import com.kiroku.app.core.common.SectionState
import com.kiroku.app.core.common.UiError
import com.kiroku.app.core.designsystem.KirokuTheme
import com.kiroku.app.core.model.OfficialSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class SeriesScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun compactDetailShowsMetadataAndBackAction() {
        var backClicked = false
        composeRule.setContent {
            KirokuTheme(dynamicColor = false) {
                SeriesScreen(
                    state =
                    SeriesUiState(
                        seriesId = SERIES_ID,
                        content = detail(),
                        isLoading = false,
                    ),
                    actions = SeriesActions(onBack = { backClicked = true }),
                    showBackButton = true,
                )
            }
        }

        composeRule.onNodeWithText("One Piece").assertIsDisplayed()
        // Scroll by content rather than by index so the assertion does not
        // depend on how many sections precede the description.
        composeRule.onNode(hasScrollAction()).performScrollToNode(hasText("A pirate adventure"))
        composeRule.onNodeWithText("A pirate adventure").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Back").performClick()
        composeRule.runOnIdle { assertTrue(backClicked) }
    }

    @Test
    fun listDetailPaneHidesBackButton() {
        composeRule.setContent {
            KirokuTheme(dynamicColor = false) {
                SeriesScreen(
                    state =
                    SeriesUiState(
                        seriesId = SERIES_ID,
                        content = detail(),
                        isLoading = false,
                    ),
                    actions = SeriesActions(),
                    showBackButton = false,
                )
            }
        }

        composeRule.onNodeWithContentDescription("Back").assertDoesNotExist()
        composeRule.onNodeWithText("One Piece").assertIsDisplayed()
    }

    @Test
    fun expandedDescriptionCanBeCollapsedAfterScrollingAway() {
        val longDescription = List(80) { line -> "Line $line of a long description." }.joinToString(" ")
        composeRule.setContent {
            KirokuTheme(dynamicColor = false) {
                SeriesScreen(
                    state =
                    SeriesUiState(
                        seriesId = SERIES_ID,
                        content = detail().copy(description = longDescription),
                        isLoading = false,
                    ),
                    actions = SeriesActions(),
                    showBackButton = true,
                )
            }
        }
        val list = composeRule.onNode(hasScrollAction())

        list.performScrollToNode(hasText("Read more"))
        composeRule.onNodeWithText("Read more").performClick()
        list.performScrollToNode(hasText("Series data provided by MangaUpdates"))
        list.performScrollToNode(hasText("Show less"))

        composeRule.onNodeWithText("Show less").assertIsDisplayed()
    }

    @Test
    fun genreAndRelatedSeriesOpenTheirPages() {
        val opened = mutableListOf<Any>()
        composeRule.setContent {
            KirokuTheme(dynamicColor = false) {
                SeriesScreen(
                    state =
                    SeriesUiState(
                        seriesId = SERIES_ID,
                        content =
                        detail().copy(
                            relatedSeries =
                            listOf(RelatedSeriesUiModel(id = 7L, title = "One Piece Party", relation = "Spin-Off")),
                        ),
                        isLoading = false,
                    ),
                    actions =
                    SeriesActions(
                        onGenreSelected = { opened += it },
                        onSeriesSelected = { opened += it },
                    ),
                    showBackButton = true,
                )
            }
        }
        val list = composeRule.onNode(hasScrollAction())

        list.performScrollToNode(hasText("Adventure"))
        composeRule.onNodeWithText("Adventure").performClick()
        list.performScrollToNode(hasText("One Piece Party"))
        composeRule.onNodeWithText("One Piece Party").performClick()

        composeRule.runOnIdle { assertEquals(listOf<Any>("Adventure", 7L), opened) }
    }

    @Test
    fun officialSourcesLoadThemselvesAndAreListed() {
        var requestCount = 0
        val sources = SectionState.Loaded(listOf(OfficialSource(name = "MANGA Plus", url = "https://mangaplus.example")))
        composeRule.setContent {
            var extras by remember { mutableStateOf(SeriesExtras()) }
            KirokuTheme(dynamicColor = false) {
                SeriesScreen(
                    state =
                    SeriesUiState(
                        seriesId = SERIES_ID,
                        content = detail(),
                        isLoading = false,
                    ),
                    actions =
                    SeriesActions(
                        onOfficialSourcesNeeded = {
                            requestCount++
                            extras = SeriesExtras(officialSources = sources)
                        },
                    ),
                    showBackButton = true,
                    extras = extras,
                )
            }
        }

        composeRule.onNode(hasScrollAction()).performScrollToNode(hasText("MANGA Plus"))

        composeRule.onNodeWithText("mangaplus.example").assertIsDisplayed()
        composeRule.runOnIdle { assertTrue(requestCount > 0) }
    }

    @Test
    fun fatalOfflineStateOffersRetry() {
        var retried = false
        composeRule.setContent {
            KirokuTheme(dynamicColor = false) {
                SeriesScreen(
                    state =
                    SeriesUiState(
                        seriesId = SERIES_ID,
                        isLoading = false,
                        error = UiError.OFFLINE,
                    ),
                    actions = SeriesActions(onRefresh = { retried = true }),
                    showBackButton = true,
                )
            }
        }

        composeRule.onNodeWithText("You are offline").assertIsDisplayed()
        composeRule.onNodeWithText("Try again").performClick()
        composeRule.runOnIdle { assertTrue(retried) }
    }

    private fun detail(): SeriesDetailsUiModel = SeriesDetailsUiModel(
        id = SERIES_ID,
        title = "One Piece",
        coverUrl = null,
        description = "A pirate adventure",
        type = "Manga",
        year = "1997",
        rating = 8.9,
        ratingVotes = 100,
        genres = listOf("Action", "Adventure"),
        latestChapter = 1120,
        alternativeTitles = listOf("ONE PIECE"),
        categories = listOf("Pirates"),
        authors = listOf(PersonUiModel(id = 7L, name = "Eiichiro Oda")),
        artists = listOf(PersonUiModel(id = 7L, name = "Eiichiro Oda")),
        otherContributors = emptyList(),
        publishers =
        listOf(
            SeriesPublisherUiModel(
                name = "Shueisha",
                type = "Original",
                notes = null,
            ),
        ),
        status = "Ongoing",
        licensed = true,
        completed = false,
        isFullDetailCached = true,
    )

    private companion object {
        const val SERIES_ID = 55_099_564_912L
    }
}
