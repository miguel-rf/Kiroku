package com.kiroku.app.core.designsystem

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.withStyle
import com.kiroku.app.R
import com.kiroku.app.core.model.TextPart

/**
 * Puts what a member wrote together again. In place of a spoiler stands a link that shows it. Once it
 * is shown, a tint still tells where the spoiler begins and ends.
 */
@Composable
fun List<TextPart>.withCoveredSpoilers(): AnnotatedString {
    var uncovered by rememberSaveable { mutableStateOf(emptySet<Int>()) }
    val cover = stringResource(R.string.text_show_spoiler)
    val linkStyles =
        TextLinkStyles(SpanStyle(color = MaterialTheme.colorScheme.primary, textDecoration = TextDecoration.Underline))
    val uncoveredStyle =
        SpanStyle(
            color = MaterialTheme.colorScheme.onSecondaryContainer,
            background = MaterialTheme.colorScheme.secondaryContainer,
        )
    // Remembered, because a link is never equal to a new one. The text would otherwise be laid out all over again and again.
    return remember(this, uncovered, cover, linkStyles, uncoveredStyle) {
        buildAnnotatedString {
            this@withCoveredSpoilers.forEachIndexed { index, part ->
                when {
                    !part.isSpoiler -> append(part.text)

                    index in uncovered -> withStyle(uncoveredStyle) { append(part.text) }

                    else -> {
                        val link = LinkAnnotation.Clickable(tag = "spoiler $index", styles = linkStyles) { uncovered += index }
                        withLink(link) { append(cover) }
                    }
                }
            }
        }
    }
}
