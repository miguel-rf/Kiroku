package com.kiroku.app.core.common

import com.kiroku.app.core.model.TextPart
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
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

    @Test
    fun spoilerWithinAParagraph_endsWithItsLine() {
        assertEquals(
            listOf(
                TextPart("I am curious about\n"),
                TextPart("how it ends", isSpoiler = true),
                TextPart("\n. The art is great."),
            ),
            markdownToTextParts("I am curious about \r\n>!  how it ends \r\n. The art is **great**."),
        )
    }

    @Test
    fun spoilerOfSeveralParagraphs_goesOnWhileLinesAreQuoted() {
        assertEquals(
            listOf(
                TextPart("Before\n\n"),
                TextPart("1. Levi:\nHidden\n\nHidden too", isSpoiler = true),
                TextPart("\n\nAfter"),
            ),
            markdownToTextParts("Before\n\n>! **1. Levi:**  \n> Hidden\n> \n> Hidden too\n\nAfter"),
        )
    }

    @Test
    fun spoilers_stayApartAndOrdinaryQuotesAreShown() {
        assertEquals(
            listOf(TextPart("One", isSpoiler = true), TextPart("\n\n"), TextPart("Two", isSpoiler = true)),
            markdownToTextParts(">! One\n\n>! Two\n"),
        )
        assertEquals(listOf(TextPart("> Quoted\nAnswer")), markdownToTextParts("> Quoted\nAnswer"))
        assertTrue(markdownToTextParts(" \n").isEmpty())
    }
}
