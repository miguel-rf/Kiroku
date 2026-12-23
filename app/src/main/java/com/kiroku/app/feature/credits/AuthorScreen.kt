package com.kiroku.app.feature.credits

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.kiroku.app.R
import com.kiroku.app.core.common.SectionState
import com.kiroku.app.core.designsystem.ErrorPane
import com.kiroku.app.core.designsystem.LoadingPane
import com.kiroku.app.core.designsystem.OpenOnWebButton
import com.kiroku.app.core.designsystem.PageScaffold
import com.kiroku.app.core.designsystem.QuietText
import com.kiroku.app.core.designsystem.ReconnectEffect
import com.kiroku.app.core.designsystem.ScreenTopBar

/** Everything one person wrote or drew. */
@Composable
fun AuthorScreen(
    name: String,
    webUrl: String?,
    state: AuthorUiState,
    onSeriesSelected: (Long) -> Unit,
    onRetry: () -> Unit,
    onBack: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    ReconnectEffect(isOffline = state.isOffline, onReconnect = onRetry)

    PageScaffold(
        modifier = modifier,
        topBar = {
            ScreenTopBar(
                title = name,
                onBack = onBack,
                scrollBehavior = scrollBehavior,
                actions = { if (webUrl != null) OpenOnWebButton(webUrl) },
            )
        },
    ) { contentPadding ->
        val contentModifier = Modifier.fillMaxSize().padding(contentPadding)
        when (state.series) {
            SectionState.Loading -> LoadingPane(messageRes = R.string.discover_loading, modifier = contentModifier)

            is SectionState.Failed -> {
                ErrorPane(error = state.series.error, onRetry = onRetry, modifier = contentModifier)
            }

            is SectionState.Loaded -> {
                val series = state.series.value
                CreditedSeriesList(
                    series = series,
                    onSeriesSelected = onSeriesSelected,
                    modifier = contentModifier.imePadding().nestedScroll(scrollBehavior.nestedScrollConnection),
                    header = {
                        item(key = "count") {
                            QuietText(
                                text =
                                if (series.isEmpty()) {
                                    stringResource(R.string.credits_empty)
                                } else {
                                    pluralStringResource(R.plurals.credits_series_count, series.size, series.size)
                                },
                                modifier = Modifier.padding(bottom = 12.dp),
                            )
                        }
                    },
                )
            }
        }
    }
}
