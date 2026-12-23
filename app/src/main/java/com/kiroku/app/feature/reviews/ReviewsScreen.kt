package com.kiroku.app.feature.reviews

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.RateReview
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.paging.compose.LazyPagingItems
import com.kiroku.app.R
import com.kiroku.app.core.common.SectionState
import com.kiroku.app.core.common.formatDate
import com.kiroku.app.core.designsystem.OpenOnWebButton
import com.kiroku.app.core.designsystem.PagedList
import com.kiroku.app.core.designsystem.PagedListTexts
import com.kiroku.app.core.designsystem.QuietText
import com.kiroku.app.core.designsystem.ReconnectEffect
import com.kiroku.app.core.designsystem.ScreenTopBar
import com.kiroku.app.core.designsystem.SectionError
import com.kiroku.app.core.model.Review
import com.kiroku.app.core.model.ReviewScores

/** What members wrote about a series. [texts] holds the whole texts that were asked for. */
@Composable
fun ReviewsScreen(
    reviews: LazyPagingItems<Review>,
    texts: Map<Long, SectionState<String>>,
    webUrl: String?,
    isOffline: Boolean,
    onReadAll: (Long) -> Unit,
    onBack: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    ReconnectEffect(isOffline = isOffline, onReconnect = reviews::retry)

    Scaffold(
        modifier = modifier,
        topBar = {
            ScreenTopBar(
                title = stringResource(R.string.series_reviews),
                onBack = onBack,
                actions = { if (webUrl != null) OpenOnWebButton(webUrl) },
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
                emptyIcon = Icons.Outlined.RateReview,
            ),
            modifier = Modifier.fillMaxSize().padding(contentPadding),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) { review ->
            ReviewCard(
                review = review,
                text = texts[review.id],
                onReadAll = { onReadAll(review.id) },
                modifier = Modifier.padding(horizontal = 16.dp),
            )
        }
    }
}

@Composable
private fun ReviewCard(
    review: Review,
    text: SectionState<String>?,
    onReadAll: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            review.scores.overall?.let { overall ->
                Text(
                    text = stringResource(R.string.review_overall, overall),
                    style = MaterialTheme.typography.titleMedium,
                )
            }
            val details = review.scores.details()
            if (details.isNotEmpty()) QuietText(details.joinToString(stringResource(R.string.metadata_separator)))
            Text(
                text = (text as? SectionState.Loaded<String>)?.value ?: review.excerpt,
                style = MaterialTheme.typography.bodyLarge,
            )
            when (text) {
                null -> TextButton(onClick = onReadAll) { Text(stringResource(R.string.review_read_all)) }

                SectionState.Loading -> {
                    val loadingDescription = stringResource(R.string.review_text_loading)
                    LinearProgressIndicator(
                        modifier = Modifier.fillMaxWidth().semantics { contentDescription = loadingDescription },
                    )
                }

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
private fun ReviewScores.details(): List<String> = listOfNotNull(
    plot?.let { stringResource(R.string.review_plot, it) },
    drawing?.let { stringResource(R.string.review_drawing, it) },
    characters?.let { stringResource(R.string.review_characters, it) },
    enjoyment?.let { stringResource(R.string.review_enjoyment, it) },
)
