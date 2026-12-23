package com.kiroku.app.core.designsystem

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.paging.LoadState
import androidx.paging.compose.LazyPagingItems
import androidx.paging.compose.itemKey
import com.kiroku.app.R
import com.kiroku.app.core.common.toUiError

/** What a [PagedList] says while it has no rows. */
class PagedListTexts(
    @param:StringRes val loadingRes: Int,
    @param:StringRes val emptyRes: Int,
    val emptyIcon: ImageVector,
)

/** A list that is only read online and loads further pages while it is scrolled. */
@Composable
fun <T : Any> PagedList(
    pages: LazyPagingItems<T>,
    key: (T) -> Any,
    texts: PagedListTexts,
    modifier: Modifier = Modifier,
    verticalArrangement: Arrangement.Vertical = Arrangement.Top,
    row: @Composable (T) -> Unit,
) {
    val refreshState = pages.loadState.refresh
    when {
        pages.itemCount > 0 -> {
            Box(modifier = modifier) {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(top = 8.dp, bottom = 24.dp),
                    verticalArrangement = verticalArrangement,
                ) {
                    items(count = pages.itemCount, key = pages.itemKey(key)) { index ->
                        pages[index]?.let { item -> row(item) }
                    }
                    when (val appendState = pages.loadState.append) {
                        is LoadState.Loading -> {
                            item(key = "append-loading") { AppendProgress() }
                        }

                        is LoadState.Error -> {
                            item(key = "append-error") {
                                InlineErrorBanner(
                                    error = appendState.error.toUiError(),
                                    onAction = pages::retry,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                                )
                            }
                        }

                        is LoadState.NotLoading -> Unit
                    }
                }
                if (refreshState is LoadState.Loading) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth().align(Alignment.TopCenter))
                }
            }
        }

        refreshState is LoadState.Error -> {
            ErrorPane(
                error = refreshState.error.toUiError(),
                onRetry = pages::retry,
                modifier = modifier,
            )
        }

        refreshState is LoadState.Loading -> LoadingPane(messageRes = texts.loadingRes, modifier = modifier)

        else -> MessagePane(icon = texts.emptyIcon, titleRes = texts.emptyRes, modifier = modifier)
    }
}

/** Shown below the last row while the next page loads. */
@Composable
fun AppendProgress(modifier: Modifier = Modifier) {
    Row(
        modifier = modifier.fillMaxWidth().padding(12.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CircularProgressIndicator(modifier = Modifier.size(24.dp))
        Spacer(Modifier.width(12.dp))
        Text(
            text = stringResource(R.string.append_loading),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
