package com.kiroku.app.feature.credits

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import com.kiroku.app.R
import com.kiroku.app.core.common.SectionState
import com.kiroku.app.core.designsystem.CollapsibleSection
import com.kiroku.app.core.designsystem.DetailRow
import com.kiroku.app.core.designsystem.ErrorPane
import com.kiroku.app.core.designsystem.ExpandableText
import com.kiroku.app.core.designsystem.LoadingPane
import com.kiroku.app.core.designsystem.OpenOnWebButton
import com.kiroku.app.core.designsystem.QuietText
import com.kiroku.app.core.designsystem.ReconnectEffect
import com.kiroku.app.core.designsystem.RowGroup
import com.kiroku.app.core.designsystem.ScreenTopBar
import com.kiroku.app.core.designsystem.Section
import com.kiroku.app.core.designsystem.SectionError
import com.kiroku.app.core.designsystem.Tag
import com.kiroku.app.core.designsystem.WrappingRow
import com.kiroku.app.core.model.Magazine
import com.kiroku.app.core.model.PublisherCatalogue
import com.kiroku.app.core.model.PublisherProfile

class PublisherActions(
    val onLoadCatalogue: () -> Unit = {},
    val onRetry: () -> Unit = {},
    val onSeriesSelected: (Long) -> Unit = {},
    val onMagazineSelected: (String) -> Unit = {},
)

/** A company with its magazines and everything it published. */
@Composable
fun PublisherScreen(
    name: String,
    webUrl: String?,
    state: PublisherUiState,
    actions: PublisherActions,
    onBack: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    ReconnectEffect(isOffline = state.isOffline, onReconnect = actions.onRetry)

    Scaffold(
        modifier = modifier,
        topBar = {
            ScreenTopBar(
                title = name,
                onBack = onBack,
                actions = { if (webUrl != null) OpenOnWebButton(webUrl) },
            )
        },
    ) { contentPadding ->
        val contentModifier = Modifier.fillMaxSize().padding(contentPadding)
        when (state.profile) {
            SectionState.Loading -> LoadingPane(messageRes = R.string.publisher_loading, modifier = contentModifier)

            is SectionState.Failed -> {
                ErrorPane(error = state.profile.error, onRetry = actions.onRetry, modifier = contentModifier)
            }

            is SectionState.Loaded -> {
                val profile = state.profile.value
                val catalogue = state.catalogue as? SectionState.Loaded<PublisherCatalogue>
                CreditedSeriesList(
                    series = catalogue?.value?.series.orEmpty(),
                    onSeriesSelected = actions.onSeriesSelected,
                    modifier = contentModifier.imePadding(),
                    header = {
                        item(key = "profile") { Profile(profile) }
                        catalogueHeader(state, actions)
                    },
                )
            }
        }
    }
}

@Composable
private fun Profile(profile: PublisherProfile) {
    val uriHandler = LocalUriHandler.current
    Column(
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        val facts =
            listOfNotNull(
                profile.type,
                profile.seriesCount?.let { pluralStringResource(R.plurals.credits_series_count, it, it) },
            )
        if (facts.isNotEmpty()) QuietText(facts.joinToString(stringResource(R.string.metadata_separator)))
        profile.siteUrl?.let { url ->
            RowGroup {
                DetailRow(
                    title = stringResource(R.string.publisher_site),
                    supportingText = url.toUri().host,
                    trailingIcon = Icons.AutoMirrored.Outlined.OpenInNew,
                    // A device without a browser must not crash the app.
                    onClick = { runCatching { uriHandler.openUri(url) } },
                )
            }
        }
        profile.notes?.let { notes ->
            Section(title = stringResource(R.string.publisher_notes)) { ExpandableText(text = notes) }
        }
    }
}

/** What stands above the titles: the magazines, or how far the list has got. */
private fun LazyListScope.catalogueHeader(
    state: PublisherUiState,
    actions: PublisherActions,
) {
    when (val catalogue = state.catalogue) {
        null -> item(key = "ask") { LargeListPrompt(onLoad = actions.onLoadCatalogue) }

        SectionState.Loading -> {
            item(key = "loading") {
                val loadingDescription = stringResource(R.string.discover_loading)
                LinearProgressIndicator(
                    modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(16.dp)
                        .semantics { contentDescription = loadingDescription },
                )
            }
        }

        is SectionState.Failed -> {
            item(key = "error") {
                SectionError(
                    error = catalogue.error,
                    onRetry = actions.onRetry,
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
            }
        }

        is SectionState.Loaded -> {
            val magazines = catalogue.value.magazines
            if (magazines.isNotEmpty()) {
                item(key = "magazines") { Magazines(magazines, actions.onMagazineSelected) }
            }
            item(key = "series") {
                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                    Section(title = stringResource(R.string.publisher_series)) {
                        if (catalogue.value.series.isEmpty()) {
                            QuietText(stringResource(R.string.credits_empty))
                        } else if (state.hidesAdultTitles) {
                            QuietText(stringResource(R.string.publisher_adult_note))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LargeListPrompt(onLoad: () -> Unit) {
    Column(
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        QuietText(stringResource(R.string.publisher_large_list))
        Button(onClick = onLoad) { Text(stringResource(R.string.publisher_load_list)) }
    }
}

@Composable
private fun Magazines(
    magazines: List<Magazine>,
    onMagazineSelected: (String) -> Unit,
) {
    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
        CollapsibleSection(
            title = stringResource(R.string.series_magazines),
            values = magazines,
            collapsedCount = COLLAPSED_MAGAZINE_COUNT,
        ) { shown ->
            WrappingRow(modifier = Modifier.fillMaxWidth()) {
                shown.forEach { magazine ->
                    Tag(
                        text =
                        magazine.seriesCount?.let { count ->
                            stringResource(R.string.publisher_magazine, magazine.name, count)
                        } ?: magazine.name,
                        onClick = { onMagazineSelected(magazine.name) },
                    )
                }
            }
        }
    }
}

private const val COLLAPSED_MAGAZINE_COUNT = 12
