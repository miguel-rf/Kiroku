package com.kiroku.app.core.common

import com.kiroku.app.core.model.TextPart

/**
 * Produces readable text from the small Markdown subset returned by the API.
 * Older catalogue entries also embed simple HTML line breaks, inline tags, and
 * character entities; those are reduced to plain text rather than interpreted.
 * URLs are not opened or interpreted here; link labels remain visible.
 */
fun markdownToPlainText(source: String): String = source
    .replace("\r\n", "\n")
    .replace(HTML_COMMENT, "")
    .replace(HTML_BLOCK_BREAK, "\n")
    .replace(HTML_INLINE_TAG, "")
    .replace(MARKDOWN_LINK) { match -> match.groupValues[1] }
    .replace("**", "")
    .replace("__", "")
    .replace(ASTERISK_EMPHASIS) { match -> match.groupValues[1] }
    .replace(HEADING_PREFIX, "")
    .decodeHtmlEntities()
    .replace(TRAILING_SPACES_BEFORE_NEWLINE, "\n")
    .replace(EXCESS_BLANK_LINES, "\n\n")
    .trim()

/**
 * The same for texts that members write, which can hold spoilers. A spoiler begins with ">!" at the
 * start of a line and goes on in the lines right below it that start with ">". Each part contains
 * the line breaks to the next one, so the parts together are the whole text.
 */
fun markdownToTextParts(source: String): List<TextPart> {
    var isInSpoiler = false
    val lines =
        source.replace("\r\n", "\n").split("\n").map { line ->
            isInSpoiler = SPOILER_START.containsMatchIn(line) || (isInSpoiler && QUOTE_START.containsMatchIn(line))
            TextPart(text = if (isInSpoiler) line.replace(QUOTE_START, "") else line, isSpoiler = isInSpoiler)
        }
    val blocks = lines.groupNeighbours()
    return blocks.mapIndexedNotNull { index, block ->
        val text = markdownToPlainText(block.joinToString("\n") { it.text })
        when {
            block.first().isSpoiler -> TextPart(text, isSpoiler = true).takeIf { text.isNotEmpty() }

            text.isEmpty() -> TextPart(PARAGRAPH_BREAK).takeIf { index in 1 until blocks.lastIndex }

            else -> {
                val before = if (index == 0) "" else block.first().breakAtEdge()
                val after = if (index == blocks.lastIndex) "" else block.last().breakAtEdge()
                TextPart(before + text + after)
            }
        }
    }
}

/** Lists of lines that follow each other and are all covered or all not. */
private fun List<TextPart>.groupNeighbours(): List<List<TextPart>> = fold(mutableListOf<MutableList<TextPart>>()) { groups, line ->
    if (groups.lastOrNull()?.last()?.isSpoiler != line.isSpoiler) groups.add(mutableListOf())
    groups.last().add(line)
    groups
}

/** How far apart a spoiler and the text next to it were, judged by the line where they meet. */
private fun TextPart.breakAtEdge(): String = if (text.isBlank()) PARAGRAPH_BREAK else "\n"

private fun String.decodeHtmlEntities(): String {
    if ('&' !in this) return this
    return replace(HTML_ENTITY) { match ->
        val body = match.groupValues[1]
        val decoded =
            if (body.startsWith("#")) {
                val codePoint =
                    if (body.startsWith("#x", ignoreCase = true)) {
                        body.drop(2).toIntOrNull(radix = 16)
                    } else {
                        body.drop(1).toIntOrNull()
                    }
                codePoint
                    ?.takeIf(::isDecodableCodePoint)
                    ?.let { String(Character.toChars(it)) }
            } else {
                NAMED_HTML_ENTITIES[body.lowercase()]
            }
        decoded ?: match.value
    }
}

private fun isDecodableCodePoint(codePoint: Int): Boolean = when (codePoint) {
    TAB_CODE_POINT, LINE_FEED_CODE_POINT -> true
    in SURROGATE_CODE_POINTS -> false
    else -> codePoint in PRINTABLE_CODE_POINTS
}

private val MARKDOWN_LINK = Regex("""\[([^\]]+)]\((?:[^()]|\([^)]*\))+\)""")

// Only spaces and tabs may surround the marker. Matching any whitespace here
// would swallow the blank line that separates a heading from the text above.
private val HEADING_PREFIX = Regex("""(?m)^[ \t]{0,3}#{1,6}[ \t]+""")
private val TRAILING_SPACES_BEFORE_NEWLINE = Regex("""[ \t]+\n""")
private val EXCESS_BLANK_LINES = Regex("""\n{3,}""")

// A single asterisk pair hugging its text is emphasis; "* item" bullets and
// spaced arithmetic such as "2 * 3" are left untouched.
private val ASTERISK_EMPHASIS = Regex("""(?<![*\w])\*(?![\s*])([^*\n]*[^*\s])\*(?![*\w])""")

private val SPOILER_START = Regex("""^[ \t]*>!""")
private val QUOTE_START = Regex("""^[ \t]*>!?[ \t]?""")
private const val PARAGRAPH_BREAK = "\n\n"

private val HTML_COMMENT = Regex("""(?s)<!--.*?-->""")
private val HTML_BLOCK_BREAK = Regex("""(?i)<br\s*/?>|</?(?:p|div|li|hr)\b[^<>]*>""")

// Only well-known inline tags are removed, so comparisons such as "a < b" and
// text such as "x<y and y>z" survive untouched.
private val HTML_INLINE_TAG =
    Regex("""(?i)</?(?:a|b|i|u|s|em|strong|span|font|center|strike|sup|sub|ul|ol|img)\b[^<>]*>""")
private val HTML_ENTITY = Regex("""&(#[xX]?[0-9A-Fa-f]{1,6}|[A-Za-z]{2,6});""")
private const val TAB_CODE_POINT = 0x09
private const val LINE_FEED_CODE_POINT = 0x0A
private val PRINTABLE_CODE_POINTS = 0x20..0x10FFFF
private val SURROGATE_CODE_POINTS = 0xD800..0xDFFF
private val NAMED_HTML_ENTITIES =
    mapOf(
        "amp" to "&",
        "lt" to "<",
        "gt" to ">",
        "quot" to "\"",
        "apos" to "'",
        "nbsp" to " ",
        "ndash" to "–",
        "mdash" to "—",
        "hellip" to "…",
        "lsquo" to "‘",
        "rsquo" to "’",
        "ldquo" to "“",
        "rdquo" to "”",
    )
