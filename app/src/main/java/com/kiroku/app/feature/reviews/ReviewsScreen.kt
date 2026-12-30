package com.kiroku.app.feature.reviews

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.paging.LoadState
import androidx.paging.compose.LazyPagingItems
import com.kiroku.app.R
import com.kiroku.app.core.common.SectionState
import com.kiroku.app.core.common.formatDate
import com.kiroku.app.core.designsystem.LoadingPart
import com.kiroku.app.core.designsystem.MoreButton
import com.kiroku.app.core.designsystem.OpenOnWebButton
import com.kiroku.app.core.designsystem.PageScaffold
import com.kiroku.app.core.designsystem.PagedList
import com.kiroku.app.core.designsystem.PagedListTexts
import com.kiroku.app.core.designsystem.QuietText
import com.kiroku.app.core.designsystem.READABLE_WIDTH
import com.kiroku.app.core.designsystem.ReconnectEffect
import com.kiroku.app.core.designsystem.RefreshButton
import com.kiroku.app.core.designsystem.ScreenTopBar
import com.kiroku.app.core.designsystem.SectionError
import com.kiroku.app.core.designsystem.raised
import com.kiroku.app.core.designsystem.withCoveredSpoilers
import com.kiroku.app.core.model.Review
import com.kiroku.app.core.model.ReviewScores
import com.kiroku.app.core.model.TextPart

/** What members wrote about a series. [texts] holds the whole texts that were asked for. */
@Composable
fun ReviewsScreen(
    reviews: LazyPagingItems<Review>,
    texts: Map<Long, SectionState<List<TextPart>>>,
    webUrl: String?,
    isOffline: Boolean,
    onReadAll: (Long) -> Unit,
    onBack: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    ReconnectEffect(isOffline = isOffline, onReconnect = reviews::retry)

    PageScaffold(
        modifier = modifier,
        topBar = {
            ScreenTopBar(
                title = stringResource(R.string.series_reviews),
                onBack = onBack,
                scrollBehavior = scrollBehavior,
                actions = {
                    if (webUrl != null) OpenOnWebButton(webUrl)
                    RefreshButton(
                        onClick = reviews::refresh,
                        isEnabled = reviews.loadState.refresh !is LoadState.Loading,
                    )
                },
            )
        },
    ) { contentPadding ->
        PagedList(
            pages = reviews,
            key = Review::id,
            texts =
            PagedListTexts(
                loadingRes = R.string.reviews_loading,
                emptyRes = R.string.reviews_empty,
                emptyIconRes = R.drawable.ic_rate_review,
            ),
            topBar = scrollBehavior.nestedScrollConnection,
            modifier = Modifier.fillMaxSize().padding(contentPadding),
            spacing = 8.dp,
        ) { review, _ ->
            ReviewCard(
                review = review,
                text = texts[review.id],
                onReadAll = { onReadAll(review.id) },
            )
        }
    }
}

@Composable
private fun ReviewCard(
    review: Review,
    text: SectionState<List<TextPart>>?,
    onReadAll: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.raised,
    ) {
        Column(
            modifier =
            Modifier
                .animateContentSize(MaterialTheme.motionScheme.defaultSpatialSpec())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            review.scores.overall?.let { overall -> OverallScore(overall) }
            val details = review.scores.details()
            if (details.isNotEmpty()) QuietText(details.joinToString(stringResource(R.string.metadata_separator)))
            val shownText = (text as? SectionState.Loaded)?.value ?: review.excerpt
            Text(
                text = shownText.withCoveredSpoilers(),
                modifier = Modifier.widthIn(max = READABLE_WIDTH),
                style = MaterialTheme.typography.bodyLarge,
            )
            when (text) {
                null -> MoreButton(text = stringResource(R.string.review_read_all), onClick = onReadAll)
                SectionState.Loading -> LoadingPart(R.string.review_text_loading)
                is SectionState.Failed -> SectionError(error = text.error, onRetry = onReadAll)
                is SectionState.Loaded -> Unit
            }
            QuietText(
                listOfNotNull(stringResource(R.string.reviews_credit), review.writtenAtEpochSeconds?.let { formatDate(it) })
                    .joinToString(stringResource(R.string.metadata_separator)),
            )
        }
    }
}

@Composable
private fun OverallScore(score: Double) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_star),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.tertiary,
        )
        Text(
            text = stringResource(R.string.review_overall, score),
            style = MaterialTheme.typography.titleLargeEmphasized,
        )
    }
}

@Composable
private fun ReviewScores.details(): List<String> = listOfNotNull(
    plot?.let { stringResource(R.string.review_plot, it) },
    drawing?.let { stringResource(R.string.review_drawing, it) },
    characters?.let { stringResource(R.string.review_characters, it) },
    enjoyment?.let { stringResource(R.string.review_enjoyment, it) },
)
