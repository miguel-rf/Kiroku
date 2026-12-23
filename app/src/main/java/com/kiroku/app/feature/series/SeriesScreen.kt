package com.kiroku.app.feature.series

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kiroku.app.R
import com.kiroku.app.core.common.UiError
import com.kiroku.app.core.designsystem.BackButton
import com.kiroku.app.core.designsystem.ErrorPane
import com.kiroku.app.core.designsystem.ExpandableText
import com.kiroku.app.core.designsystem.InlineErrorBanner
import com.kiroku.app.core.designsystem.LoadingPane
import com.kiroku.app.core.designsystem.MessagePane
import com.kiroku.app.core.designsystem.OfflineBanner
import com.kiroku.app.core.designsystem.ReconnectEffect
import com.kiroku.app.core.designsystem.Section
import com.kiroku.app.core.model.ContentRestriction

/** What can be done on the page of a series. */
class SeriesActions(
    val onBack: () -> Unit = {},
    val onRefresh: () -> Unit = {},
    val onOpenSettings: () -> Unit = {},
    val onGenreSelected: (String) -> Unit = {},
    val onTagSelected: (String) -> Unit = {},
    val onSeriesSelected: (Long) -> Unit = {},
    val onAuthorSelected: (id: Long, name: String) -> Unit = { _, _ -> },
    val onPublisherSelected: (id: Long, name: String) -> Unit = { _, _ -> },
    val onMagazineSelected: (String) -> Unit = {},
    val onFollowChanged: (Boolean) -> Unit = {},
    val onOfficialSourcesNeeded: () -> Unit = {},
    val onScoreVotesNeeded: () -> Unit = {},
    val onHistoryOpened: () -> Unit = {},
    val onReviewsOpened: () -> Unit = {},
    val onReconnected: () -> Unit = {},
    val myList: MyListActions = MyListActions(),
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SeriesScreen(
    state: SeriesUiState,
    actions: SeriesActions,
    showBackButton: Boolean,
    modifier: Modifier = Modifier,
    extras: SeriesExtras = SeriesExtras(),
    myList: MyListUiState = MyListUiState(),
) {
    val uriHandler = LocalUriHandler.current
    // A device without a browser must not crash the app.
    val openOnWeb: (String) -> Unit = { url -> runCatching { uriHandler.openUri(url) } }
    // A title that may not be shown must not leak through the app bar either.
    val visibleContent = state.content?.takeIf { state.restriction == null }
    val webUrl = visibleContent?.webUrl
    val listState = rememberLazyListState()
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()
    val isTitleScrolledAway by remember(listState) {
        derivedStateOf { listState.isPastSeriesTitle() }
    }

    ReconnectEffect(isOffline = state.isOffline) {
        if (state.error != null) actions.onRefresh()
        actions.onReconnected()
    }

    Scaffold(
        modifier = modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            CenterAlignedTopAppBar(
                title = {
                    Text(
                        text =
                        if (visibleContent != null && isTitleScrolledAway) {
                            visibleContent.title
                        } else {
                            stringResource(R.string.series_details_title)
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                navigationIcon = {
                    if (showBackButton) BackButton(onClick = actions.onBack)
                },
                actions = {
                    if (webUrl != null) {
                        IconButton(onClick = { openOnWeb(webUrl) }) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.OpenInNew,
                                contentDescription = stringResource(R.string.action_open_in_browser),
                            )
                        }
                    }
                    IconButton(
                        onClick = actions.onRefresh,
                        enabled = !state.isRefreshing,
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Refresh,
                            contentDescription = stringResource(R.string.action_refresh),
                        )
                    }
                },
                scrollBehavior = scrollBehavior,
            )
        },
    ) { contentPadding ->
        when {
            state.restriction != null -> {
                RestrictedTitlePane(
                    restriction = state.restriction,
                    onOpenSettings = actions.onOpenSettings,
                    modifier = Modifier.fillMaxSize().padding(contentPadding),
                )
            }

            visibleContent != null -> {
                SeriesContent(
                    state = state,
                    content = visibleContent,
                    extras = extras,
                    myList = myList,
                    listState = listState,
                    actions = actions,
                    onOpenOnWeb = openOnWeb,
                    contentPadding = contentPadding,
                    modifier = Modifier.fillMaxSize(),
                )
            }

            state.error != null -> {
                ErrorPane(
                    error = state.error,
                    onRetry = actions.onRefresh,
                    modifier = Modifier.fillMaxSize().padding(contentPadding),
                )
            }

            else -> {
                LoadingPane(
                    messageRes = R.string.series_loading,
                    modifier = Modifier.fillMaxSize().padding(contentPadding),
                )
            }
        }
    }
}

@Composable
fun SeriesSelectionPrompt(modifier: Modifier = Modifier) {
    MessagePane(
        icon = Icons.AutoMirrored.Outlined.MenuBook,
        titleRes = R.string.series_select_prompt,
        modifier = modifier,
    )
}

@Composable
private fun RestrictedTitlePane(
    restriction: ContentRestriction,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    when (restriction) {
        ContentRestriction.ADULT_HIDDEN -> {
            MessagePane(
                icon = Icons.Outlined.VisibilityOff,
                titleRes = R.string.series_adult_hidden_title,
                modifier = modifier,
                messageRes = R.string.series_adult_hidden_message,
                action = {
                    OutlinedButton(onClick = onOpenSettings) {
                        Text(stringResource(R.string.action_open_settings))
                    }
                },
            )
        }

        ContentRestriction.BLOCKED -> {
            MessagePane(
                icon = Icons.Outlined.Block,
                titleRes = R.string.series_blocked_title,
                modifier = modifier,
                messageRes = R.string.series_blocked_message,
            )
        }
    }
}

@Composable
private fun SeriesContent(
    state: SeriesUiState,
    content: SeriesDetailsUiModel,
    extras: SeriesExtras,
    myList: MyListUiState,
    listState: LazyListState,
    actions: SeriesActions,
    onOpenOnWeb: (String) -> Unit,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
) {
    val layoutDirection = LocalLayoutDirection.current
    val failedWhileOffline = state.isOffline && state.error == UiError.OFFLINE
    BoxWithConstraints(modifier = modifier) {
        val useWideHeader = maxWidth >= WIDE_HEADER_MIN_WIDTH
        // Long lines are hard to read, so large windows get wider margins.
        val sidePadding = ((maxWidth - MAX_CONTENT_WIDTH) / 2).coerceAtLeast(MIN_SIDE_PADDING)
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            state = listState,
            contentPadding =
            PaddingValues(
                start = contentPadding.calculateStartPadding(layoutDirection) + sidePadding,
                top = contentPadding.calculateTopPadding() + 12.dp,
                end = contentPadding.calculateEndPadding(layoutDirection) + sidePadding,
                bottom = contentPadding.calculateBottomPadding() + 32.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            if (state.isOffline) {
                item(key = OFFLINE_KEY) {
                    OfflineBanner(onRetry = if (failedWhileOffline) actions.onRefresh else null)
                }
            }
            if (state.error != null && !failedWhileOffline) {
                item(key = ERROR_KEY) {
                    InlineErrorBanner(error = state.error, onAction = actions.onRefresh)
                }
            }
            // Shown only once loading the rest has failed. While it is still
            // loading, the banner would disappear again and make the page jump.
            if (state.error != null && !content.isFullDetailCached) {
                item(key = CACHED_SUMMARY_KEY) { CachedSummaryBanner() }
            }

            if (useWideHeader) {
                item(key = WIDE_HEADER_KEY) { WideHeader(content, state.isFollowed, actions) }
            } else {
                compactHeader(content, state.isFollowed, actions)
            }

            if (myList.isSignedIn) {
                item(key = "my-list") {
                    MyListSection(
                        state = myList,
                        latestChapter = content.latestChapter,
                        actions = actions.myList,
                    )
                }
            }
            content.description?.let { description ->
                item(key = "description") {
                    Section(title = stringResource(R.string.series_description)) {
                        ExpandableText(text = description)
                    }
                }
            }
            item(key = "official-sources") {
                OfficialSourcesSection(
                    state = extras.officialSources,
                    onLoad = actions.onOfficialSourcesNeeded,
                    onOpenOnWeb = onOpenOnWeb,
                )
            }
            if (content.hasInformation) {
                item(key = "information") { InformationSection(content) }
            }
            item(key = "more") {
                MoreSection(
                    onHistoryOpened = actions.onHistoryOpened,
                    onReviewsOpened = actions.onReviewsOpened,
                )
            }
            content.popularity?.let { popularity ->
                item(key = "popularity") { PopularitySection(popularity) }
            }
            if (content.rating != null) {
                item(key = "score-votes") {
                    ScoreVotesSection(state = extras.scoreVotes, onLoad = actions.onScoreVotesNeeded)
                }
            }
            if (content.relatedSeries.isNotEmpty()) {
                item(key = "related") {
                    RelatedSeriesSection(content.relatedSeries, onSeriesSelected = actions.onSeriesSelected)
                }
            }
            if (content.recommendations.isNotEmpty()) {
                item(key = "recommendations") {
                    RecommendationsSection(content.recommendations, onSeriesSelected = actions.onSeriesSelected)
                }
            }
            contributorSections(content, onAuthorSelected = actions.onAuthorSelected)
            if (content.publishers.isNotEmpty()) {
                item(key = "publishers") {
                    PublishersSection(content.publishers, onPublisherSelected = actions.onPublisherSelected)
                }
            }
            if (content.magazines.isNotEmpty()) {
                item(key = "magazines") {
                    MagazinesSection(content.magazines, onMagazineSelected = actions.onMagazineSelected)
                }
            }
            if (content.categories.isNotEmpty()) {
                item(key = "categories") {
                    CategoriesSection(content.categories, onTagSelected = actions.onTagSelected)
                }
            }
            if (content.alternativeTitles.isNotEmpty()) {
                item(key = "alternative-titles") { AlternativeTitlesSection(content.alternativeTitles) }
            }
            item(key = "source") {
                SourceSection(
                    title = content.title,
                    webUrl = content.webUrl,
                    onOpenOnWeb = onOpenOnWeb,
                )
            }
        }

        // Pinned under the app bar so a background refresh never shifts the
        // content the user is reading.
        if (state.isRefreshing) {
            LinearProgressIndicator(
                modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(top = contentPadding.calculateTopPadding())
                    .align(Alignment.TopCenter)
                    .semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
    }
}

@Composable
private fun CachedSummaryBanner() {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors =
        CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.tertiaryContainer,
            contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
        ),
    ) {
        Text(
            text = stringResource(R.string.cached_summary_banner),
            modifier = Modifier.padding(16.dp),
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}

/** Whether the first visible item comes after the one that holds the series title. */
private fun LazyListState.isPastSeriesTitle(): Boolean {
    val firstVisible = layoutInfo.visibleItemsInfo.firstOrNull { it.index == firstVisibleItemIndex }
    return firstVisible != null && firstVisible.key !in KEYS_THROUGH_TITLE
}

private const val OFFLINE_KEY = "offline"
private const val ERROR_KEY = "error"
private const val CACHED_SUMMARY_KEY = "cached-summary"
private const val WIDE_HEADER_KEY = "wide-header"
private val KEYS_THROUGH_TITLE: Set<Any> =
    setOf(OFFLINE_KEY, ERROR_KEY, CACHED_SUMMARY_KEY, COVER_KEY, TITLE_KEY, WIDE_HEADER_KEY)

private val MIN_SIDE_PADDING = 20.dp
private val MAX_CONTENT_WIDTH = 720.dp
private val WIDE_HEADER_MIN_WIDTH = 560.dp
