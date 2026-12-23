package com.kiroku.app.core.common

import org.junit.Assert.assertEquals
import org.junit.Test

class MarkdownPlainTextTest {
    @Test
    fun markdownSubset_isReducedToReadableText() {
        val source = "## A pirate adventure\n\nFollow **Luffy** and [his crew](https://example.invalid)."

        assertEquals(
            "A pirate adventure\n\nFollow Luffy and his crew.",
            markdownToPlainText(source),
        )
    }

    @Test
    fun headingAfterABlankLine_keepsItsParagraphBreak() {
        assertEquals(
            "Intro\n\nHeading\nBody",
            markdownToPlainText("Intro\n\n## Heading\nBody"),
        )
    }

    @Test
    fun legacyHtmlBreaksTagsAndEntities_becomePlainText() {
        val source = "Line one<BR><BR>Line &quot;two&quot; &amp; it&#039;s <b>bold</b>"

        assertEquals(
            "Line one\n\nLine \"two\" & it's bold",
            markdownToPlainText(source),
        )
    }

    @Test
    fun entities_areDecodedOnlyOnce() {
        assertEquals("&lt; and &foo;", markdownToPlainText("&amp;lt; and &foo;"))
    }

    @Test
    fun singleAsteriskEmphasis_isRemovedWithoutTouchingBulletsOrArithmetic() {
        assertEquals(
            "Luffy sails\n* item\n2 * 3 * 4",
            markdownToPlainText("*Luffy* sails\n* item\n2 * 3 * 4"),
        )
    }

    @Test
    fun comparisons_areNotMistakenForTags() {
        val source = "a < b and x<y and y>z"

        assertEquals(source, markdownToPlainText(source))
    }
}
