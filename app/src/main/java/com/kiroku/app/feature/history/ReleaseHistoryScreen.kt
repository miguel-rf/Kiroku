package com.kiroku.app.feature.history

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.paging.LoadState
import androidx.paging.PagingData
import androidx.paging.cachedIn
import androidx.paging.compose.LazyPagingItems
import com.kiroku.app.R
import com.kiroku.app.core.common.formatReleaseDay
import com.kiroku.app.core.common.label
import com.kiroku.app.core.designsystem.DetailRow
import com.kiroku.app.core.designsystem.OpenOnWebButton
import com.kiroku.app.core.designsystem.PageScaffold
import com.kiroku.app.core.designsystem.PagedList
import com.kiroku.app.core.designsystem.PagedListTexts
import com.kiroku.app.core.designsystem.ReconnectEffect
import com.kiroku.app.core.designsystem.RefreshButton
import com.kiroku.app.core.designsystem.ScreenTopBar
import com.kiroku.app.core.model.SeriesRelease
import com.kiroku.app.data.repository.OnlineCatalogue
import kotlinx.coroutines.flow.Flow

class ReleaseHistoryViewModel(
    seriesId: Long,
    catalogue: OnlineCatalogue,
) : ViewModel() {
    val releases: Flow<PagingData<SeriesRelease>> = catalogue.releaseHistory(seriesId).cachedIn(viewModelScope)
}

/** Every release of a series. Groups are named, but nothing links to unofficial chapters. */
@Composable
fun ReleaseHistoryScreen(
    releases: LazyPagingItems<SeriesRelease>,
    webUrl: String?,
    isOffline: Boolean,
    onBack: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    ReconnectEffect(isOffline = isOffline, onReconnect = releases::retry)

    PageScaffold(
        modifier = modifier,
        topBar = {
            ScreenTopBar(
                title = stringResource(R.string.series_history),
                onBack = onBack,
                scrollBehavior = scrollBehavior,
                actions = {
                    if (webUrl != null) OpenOnWebButton(webUrl)
                    RefreshButton(
                        onClick = releases::refresh,
                        isEnabled = releases.loadState.refresh !is LoadState.Loading,
                    )
                },
            )
        },
    ) { contentPadding ->
        PagedList(
            pages = releases,
            key = SeriesRelease::id,
            texts =
            PagedListTexts(
                loadingRes = R.string.history_loading,
                emptyRes = R.string.history_empty,
                emptyIconRes = R.drawable.ic_history,
            ),
            topBar = scrollBehavior.nestedScrollConnection,
            modifier = Modifier.fillMaxSize().padding(contentPadding),
        ) { release, shapes ->
            val groups = release.groups.joinToString(stringResource(R.string.list_separator))
            DetailRow(
                title = release.label.resolve(),
                shapes = shapes,
                supportingText =
                listOf(formatReleaseDay(release.day), groups)
                    .filter(String::isNotEmpty)
                    .joinToString(stringResource(R.string.metadata_separator)),
            )
        }
    }
}
