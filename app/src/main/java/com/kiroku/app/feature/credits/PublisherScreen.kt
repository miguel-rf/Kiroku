package com.kiroku.app.feature.credits

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import com.kiroku.app.R
import com.kiroku.app.core.common.SectionState
import com.kiroku.app.core.designsystem.CollapsibleSection
import com.kiroku.app.core.designsystem.DetailRow
import com.kiroku.app.core.designsystem.ErrorPane
import com.kiroku.app.core.designsystem.ExpandableText
import com.kiroku.app.core.designsystem.LoadingPane
import com.kiroku.app.core.designsystem.LoadingPart
import com.kiroku.app.core.designsystem.MainButton
import com.kiroku.app.core.designsystem.OpenOnWebButton
import com.kiroku.app.core.designsystem.PageScaffold
import com.kiroku.app.core.designsystem.QuietText
import com.kiroku.app.core.designsystem.ReconnectEffect
import com.kiroku.app.core.designsystem.RowGroup
import com.kiroku.app.core.designsystem.ScreenTopBar
import com.kiroku.app.core.designsystem.Section
import com.kiroku.app.core.designsystem.SectionError
import com.kiroku.app.core.designsystem.Tag
import com.kiroku.app.core.designsystem.TagFlow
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
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    ReconnectEffect(isOffline = state.isOffline, onReconnect = actions.onRetry)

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
                    modifier = contentModifier.imePadding().nestedScroll(scrollBehavior.nestedScrollConnection),
                    header = {
                        item(key = "profile") { Profile(profile, modifier = Modifier.padding(bottom = SECTION_SPACING)) }
                        catalogueHeader(state, actions)
                    },
                )
            }
        }
    }
}

@Composable
private fun Profile(
    profile: PublisherProfile,
    modifier: Modifier = Modifier,
) {
    val uriHandler = LocalUriHandler.current
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(SECTION_SPACING)) {
        val facts =
            listOfNotNull(
                profile.type,
                profile.seriesCount?.let { pluralStringResource(R.plurals.credits_series_count, it, it) },
            )
        if (facts.isNotEmpty()) QuietText(facts.joinToString(stringResource(R.string.metadata_separator)))
        profile.siteUrl?.let { url ->
            RowGroup {
                row { shapes ->
                    DetailRow(
                        title = stringResource(R.string.publisher_site),
                        shapes = shapes,
                        supportingText = url.toUri().host,
                        trailingIconRes = R.drawable.ic_open_in_new,
                        // A device without a browser must not crash the app.
                        onClick = { runCatching { uriHandler.openUri(url) } },
                    )
                }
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

        SectionState.Loading -> item(key = "loading") { LoadingPart(R.string.discover_loading) }

        is SectionState.Failed -> {
            item(key = "error") { SectionError(error = catalogue.error, onRetry = actions.onRetry) }
        }

        is SectionState.Loaded -> {
            val magazines = catalogue.value.magazines
            if (magazines.isNotEmpty()) {
                item(key = "magazines") {
                    Magazines(
                        magazines = magazines,
                        onMagazineSelected = actions.onMagazineSelected,
                        modifier = Modifier.padding(bottom = SECTION_SPACING),
                    )
                }
            }
            item(key = "series") {
                Section(
                    title = stringResource(R.string.publisher_series),
                    modifier = Modifier.padding(bottom = 12.dp),
                ) {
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

@Composable
private fun LargeListPrompt(onLoad: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        QuietText(stringResource(R.string.publisher_large_list))
        MainButton(text = stringResource(R.string.publisher_load_list), onClick = onLoad)
    }
}

@Composable
private fun Magazines(
    magazines: List<Magazine>,
    onMagazineSelected: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    CollapsibleSection(
        title = stringResource(R.string.series_magazines),
        values = magazines,
        collapsedCount = COLLAPSED_MAGAZINE_COUNT,
        modifier = modifier,
    ) { shown ->
        TagFlow {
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

private const val COLLAPSED_MAGAZINE_COUNT = 12
private val SECTION_SPACING = 24.dp
