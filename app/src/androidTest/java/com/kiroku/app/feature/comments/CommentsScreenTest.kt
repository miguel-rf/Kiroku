package com.kiroku.app.feature.comments

import androidx.compose.runtime.remember
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performFirstLinkClick
import androidx.paging.compose.collectAsLazyPagingItems
import com.kiroku.app.core.designsystem.KirokuTheme
import com.kiroku.app.core.model.CommentOrder
import com.kiroku.app.core.model.SeriesComment
import com.kiroku.app.core.model.TextPart
import com.kiroku.app.wholeList
import kotlinx.coroutines.flow.flowOf
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class CommentsScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun spoiler_staysCoveredUntilItIsAskedFor() {
        setScreen()
        composeRule.onNodeWithText("Read volume 7 first.", substring = true).assertIsDisplayed()
        composeRule.onNodeWithText("The butler did it.", substring = true).assertDoesNotExist()

        composeRule.onNodeWithText("Show spoiler", substring = true).performFirstLinkClick()

        composeRule.onNodeWithText("The butler did it.", substring = true).assertIsDisplayed()
        composeRule.onNodeWithText("Show spoiler", substring = true).assertDoesNotExist()
    }

    @Test
    fun otherOrder_isOneTapAway() {
        var chosen: CommentOrder? = null
        setScreen(onOrderSelected = { chosen = it })

        composeRule.onNodeWithText("Newest").performClick()

        composeRule.runOnIdle { assertEquals(CommentOrder.NEWEST, chosen) }
    }

    private fun setScreen(onOrderSelected: (CommentOrder) -> Unit = {}) {
        val comment =
            SeriesComment(
                id = 1L,
                subject = "The end",
                text = listOf(TextPart("Read volume 7 first.\n"), TextPart("The butler did it.", isSpoiler = true)),
                rating = 9.0,
                usefulVotes = 12,
                writtenAtEpochSeconds = 1_700_000_000L,
            )
        composeRule.setContent {
            val flow = remember { flowOf(wholeList(listOf(comment))) }
            KirokuTheme(dynamicColor = false) {
                CommentsScreen(
                    comments = flow.collectAsLazyPagingItems(),
                    order = CommentOrder.MOST_USEFUL,
                    webUrl = null,
                    isOffline = false,
                    onOrderSelected = onOrderSelected,
                    onBack = {},
                )
            }
        }
    }
}
