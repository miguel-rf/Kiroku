package com.kiroku.app.feature.comments

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.paging.LoadState
import androidx.paging.compose.LazyPagingItems
import com.kiroku.app.R
import com.kiroku.app.core.common.formatDate
import com.kiroku.app.core.designsystem.ButtonChoice
import com.kiroku.app.core.designsystem.ChoiceButtons
import com.kiroku.app.core.designsystem.ExpandableText
import com.kiroku.app.core.designsystem.OpenOnWebButton
import com.kiroku.app.core.designsystem.PageScaffold
import com.kiroku.app.core.designsystem.PagedList
import com.kiroku.app.core.designsystem.PagedListTexts
import com.kiroku.app.core.designsystem.QuietText
import com.kiroku.app.core.designsystem.RatingLabel
import com.kiroku.app.core.designsystem.ReconnectEffect
import com.kiroku.app.core.designsystem.RefreshButton
import com.kiroku.app.core.designsystem.ScreenTopBar
import com.kiroku.app.core.designsystem.raised
import com.kiroku.app.core.designsystem.withCoveredSpoilers
import com.kiroku.app.core.model.CommentOrder
import com.kiroku.app.core.model.SeriesComment

/** What members say about a series in a few lines. */
@Composable
fun CommentsScreen(
    comments: LazyPagingItems<SeriesComment>,
    order: CommentOrder,
    webUrl: String?,
    isOffline: Boolean,
    onOrderSelected: (CommentOrder) -> Unit,
    onBack: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    ReconnectEffect(isOffline = isOffline, onReconnect = comments::retry)

    PageScaffold(
        modifier = modifier,
        topBar = {
            ScreenTopBar(
                title = stringResource(R.string.series_comments),
                onBack = onBack,
                scrollBehavior = scrollBehavior,
                actions = {
                    if (webUrl != null) OpenOnWebButton(webUrl)
                    RefreshButton(
                        onClick = comments::refresh,
                        isEnabled = comments.loadState.refresh !is LoadState.Loading,
                    )
                },
            )
        },
    ) { contentPadding ->
        Column(modifier = Modifier.fillMaxSize().padding(contentPadding)) {
            ChoiceButtons(
                choices =
                CommentOrder.entries.map { option ->
                    ButtonChoice(
                        key = option.name,
                        text = stringResource(option.labelRes),
                        isSelected = option == order,
                        onSelected = { onOrderSelected(option) },
                    )
                },
            )
            // Keyed, so the other order starts at the top.
            key(order) {
                PagedList(
                    pages = comments,
                    key = SeriesComment::id,
                    texts =
                    PagedListTexts(
                        loadingRes = R.string.comments_loading,
                        emptyRes = R.string.comments_empty,
                        emptyIconRes = R.drawable.ic_forum,
                    ),
                    topBar = scrollBehavior.nestedScrollConnection,
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    spacing = 8.dp,
                ) { comment, _ ->
                    CommentCard(comment)
                }
            }
        }
    }
}

@Composable
private fun CommentCard(
    comment: SeriesComment,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.raised,
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (comment.subject != null || comment.rating != null) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = comment.subject.orEmpty(),
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.titleMediumEmphasized,
                    )
                    if (comment.rating != null) RatingLabel(comment.rating)
                }
            }
            ExpandableText(comment.text.withCoveredSpoilers())
            // Zero says nothing, because nobody or as many for as against can be behind it.
            val votes = comment.usefulVotes.takeIf { it != 0 }?.let { stringResource(R.string.comment_votes, it) }
            QuietText(
                listOfNotNull(
                    stringResource(R.string.reviews_credit),
                    comment.writtenAtEpochSeconds?.let { formatDate(it) },
                    votes,
                ).joinToString(stringResource(R.string.metadata_separator)),
            )
        }
    }
}

@get:StringRes
private val CommentOrder.labelRes: Int
    get() =
        when (this) {
            CommentOrder.MOST_USEFUL -> R.string.comments_most_useful
            CommentOrder.NEWEST -> R.string.comments_newest
        }
