package com.kiroku.app.core.designsystem

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.ListItemShapes
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.unit.Dp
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
    @param:DrawableRes val emptyIconRes: Int,
)

/** A list that is only read online and loads further pages while it is scrolled. [topBar] moves along with it. */
@Composable
fun <T : Any> PagedList(
    pages: LazyPagingItems<T>,
    key: (T) -> Any,
    texts: PagedListTexts,
    topBar: NestedScrollConnection,
    modifier: Modifier = Modifier,
    listState: LazyListState = rememberLazyListState(),
    spacing: Dp = ListItemDefaults.SegmentedGap,
    isRefreshing: Boolean = pages.loadState.refresh is LoadState.Loading,
    onRefresh: () -> Unit = pages::refresh,
    row: @Composable (item: T, shapes: ListItemShapes) -> Unit,
) {
    PagedListFrame(
        pages = pages,
        texts = texts,
        topBar = topBar,
        modifier = modifier,
        listState = listState,
        spacing = spacing,
        isRefreshing = isRefreshing,
        onRefresh = onRefresh,
    ) {
        items(count = pages.itemCount, key = pages.itemKey(key)) { index ->
            pages[index]?.let { item ->
                row(item, ListItemDefaults.segmentedShapes(index, pages.itemCount))
            }
        }
    }
}

/** What every [PagedList] has around its rows, for lists that put their [rows] together by themselves. */
@Composable
fun <T : Any> PagedListFrame(
    pages: LazyPagingItems<T>,
    texts: PagedListTexts,
    topBar: NestedScrollConnection,
    modifier: Modifier = Modifier,
    listState: LazyListState = rememberLazyListState(),
    spacing: Dp = ListItemDefaults.SegmentedGap,
    isRefreshing: Boolean = pages.loadState.refresh is LoadState.Loading,
    onRefresh: () -> Unit = pages::refresh,
    rows: LazyListScope.() -> Unit,
) {
    val refreshState = pages.loadState.refresh
    when {
        pages.itemCount > 0 -> {
            RefreshBox(
                isRefreshing = isRefreshing,
                onRefresh = onRefresh,
                modifier = modifier,
            ) {
                LazyColumn(
                    modifier = Modifier.fillMaxSize().nestedScroll(topBar),
                    state = listState,
                    contentPadding = pagePadding(),
                    verticalArrangement = Arrangement.spacedBy(spacing),
                ) {
                    // The rows from before stay, so only this says that they are not new.
                    if (refreshState is LoadState.Error) {
                        item(key = "refresh-error") {
                            InlineErrorBanner(
                                error = refreshState.error.toUiError(),
                                onAction = pages::retry,
                                modifier = Modifier.padding(bottom = 8.dp),
                            )
                        }
                    }
                    rows()
                    nextPageState(pages)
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

        else -> MessagePane(iconRes = texts.emptyIconRes, titleRes = texts.emptyRes, modifier = modifier)
    }
}

/** What stands below the last row while the next page loads, or when it could not be loaded. */
fun LazyListScope.nextPageState(pages: LazyPagingItems<*>) {
    when (val appendState = pages.loadState.append) {
        is LoadState.Loading -> {
            item(key = "append-loading") {
                Box(modifier = Modifier.fillMaxWidth().padding(8.dp), contentAlignment = Alignment.Center) {
                    LoadingPart(R.string.append_loading)
                }
            }
        }

        is LoadState.Error -> {
            item(key = "append-error") {
                InlineErrorBanner(
                    error = appendState.error.toUiError(),
                    onAction = pages::retry,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
        }

        is LoadState.NotLoading -> Unit
    }
}
