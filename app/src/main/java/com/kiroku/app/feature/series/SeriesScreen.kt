package com.kiroku.app.feature.series

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.kiroku.app.R
import com.kiroku.app.core.common.UiError
import com.kiroku.app.core.designsystem.BackButton
import com.kiroku.app.core.designsystem.CoverBackdrop
import com.kiroku.app.core.designsystem.ErrorPane
import com.kiroku.app.core.designsystem.ExpandableText
import com.kiroku.app.core.designsystem.InlineErrorBanner
import com.kiroku.app.core.designsystem.LoadingPane
import com.kiroku.app.core.designsystem.MessagePane
import com.kiroku.app.core.designsystem.NoticeBanner
import com.kiroku.app.core.designsystem.OfflineBanner
import com.kiroku.app.core.designsystem.OpenOnWebButton
import com.kiroku.app.core.designsystem.PageScaffold
import com.kiroku.app.core.designsystem.ReconnectEffect
import com.kiroku.app.core.designsystem.RefreshBox
import com.kiroku.app.core.designsystem.RefreshButton
import com.kiroku.app.core.designsystem.Section
import com.kiroku.app.core.designsystem.page
import com.kiroku.app.core.model.ContentRestriction

/** What can be done on the page of a series. */
class SeriesActions(
    val onBack: () -> Unit = {},
    val onRefresh: () -> Unit = {},
    val onOpenSettings: () -> Unit = {},
    val onGenreSelected: (String) -> Unit = {},
    val onTagSelected: (String) -> Unit = {},
    val onSeriesSelected: (Long) -> Unit = {},
    val onAuthorSelected: (PersonUiModel) -> Unit = {},
    val onPublisherSelected: (SeriesPublisherUiModel) -> Unit = {},
    val onMagazineSelected: (String) -> Unit = {},
    val onFollowChanged: (Boolean) -> Unit = {},
    val onOfficialSourcesNeeded: () -> Unit = {},
    val onScoreVotesNeeded: () -> Unit = {},
    val onHistoryOpened: () -> Unit = {},
    val onReviewsOpened: () -> Unit = {},
    val onReconnected: () -> Unit = {},
    val myList: MyListActions = MyListActions(),
)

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
    val listState = rememberLazyListState()
    val isTitleScrolledAway by remember(listState) {
        derivedStateOf { listState.isPastSeriesTitle() }
    }
    val screenName = stringResource(R.string.series_details_title)

    ReconnectEffect(isOffline = state.isOffline) {
        if (state.error != null) actions.onRefresh()
        actions.onReconnected()
    }

    PageScaffold(
        modifier = modifier.semantics { paneTitle = screenName },
        topBar = {
            SeriesTopBar(
                title = visibleContent?.title.orEmpty(),
                isTitleShown = isTitleScrolledAway,
                isAtTop = !listState.canScrollBackward,
                webUrl = visibleContent?.webUrl,
                canRefresh = !state.isRefreshing,
                onBack = actions.onBack.takeIf { showBackButton },
                onRefresh = actions.onRefresh,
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

/** Lets the cover shine through at the top of the page, and takes over the title once that has scrolled away. */
@Composable
private fun SeriesTopBar(
    title: String,
    isTitleShown: Boolean,
    isAtTop: Boolean,
    webUrl: String?,
    canRefresh: Boolean,
    onBack: (() -> Unit)?,
    onRefresh: () -> Unit,
) {
    val motion = MaterialTheme.motionScheme
    TopAppBar(
        title = {
            AnimatedVisibility(
                visible = isTitleShown,
                enter = fadeIn(motion.defaultEffectsSpec()),
                exit = fadeOut(motion.fastEffectsSpec()),
            ) {
                Text(text = title, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        },
        navigationIcon = { if (onBack != null) BackButton(onClick = onBack) },
        actions = {
            if (webUrl != null) OpenOnWebButton(webUrl)
            RefreshButton(onClick = onRefresh, isEnabled = canRefresh)
        },
        colors =
        TopAppBarDefaults.topAppBarColors(
            containerColor = if (isAtTop) Color.Transparent else MaterialTheme.colorScheme.page,
        ),
    )
}

@Composable
fun SeriesSelectionPrompt(modifier: Modifier = Modifier) {
    MessagePane(
        iconRes = R.drawable.ic_book,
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
                iconRes = R.drawable.ic_visibility_off,
                titleRes = R.string.series_adult_hidden_title,
                modifier = modifier,
                messageRes = R.string.series_adult_hidden_message,
                action = {
                    OutlinedButton(onClick = onOpenSettings, shapes = ButtonDefaults.shapes()) {
                        Text(stringResource(R.string.action_open_settings))
                    }
                },
            )
        }

        ContentRestriction.BLOCKED -> {
            MessagePane(
                iconRes = R.drawable.ic_block,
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
    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val useWideHeader = maxWidth >= WIDE_HEADER_MIN_WIDTH
        // Long lines are hard to read, so large windows get wider margins.
        val sidePadding = ((maxWidth - MAX_CONTENT_WIDTH) / 2).coerceAtLeast(MIN_SIDE_PADDING)
        if (content.coverUrl != null) {
            CoverBackdrop(
                url = content.coverUrl,
                modifier =
                Modifier
                    .fillMaxWidth()
                    .height(BACKDROP_HEIGHT)
                    // Moves and fades with the cover in front of it. Read while
                    // drawing, so scrolling does not compose the page again.
                    .graphicsLayer {
                        val coverOffset = listState.coverOffset()
                        translationY = coverOffset ?: 0f
                        alpha = if (coverOffset == null) 0f else (1f + 2f * coverOffset / size.height).coerceAtLeast(0f)
                    },
            )
        }
        RefreshBox(
            isRefreshing = state.isRefreshing,
            onRefresh = actions.onRefresh,
            // Nothing may hide behind the bar, or a keyboard or screen reader
            // could move to something that cannot be seen.
            modifier = Modifier.fillMaxSize().padding(top = contentPadding.calculateTopPadding()),
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                state = listState,
                contentPadding =
                PaddingValues(
                    start = contentPadding.calculateStartPadding(layoutDirection),
                    top = 8.dp,
                    end = contentPadding.calculateEndPadding(layoutDirection),
                    bottom = contentPadding.calculateBottomPadding() + 32.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(24.dp),
            ) {
                if (state.isOffline) {
                    part(OFFLINE_KEY, sidePadding) {
                        OfflineBanner(onRetry = if (failedWhileOffline) actions.onRefresh else null)
                    }
                }
                if (state.error != null && !failedWhileOffline) {
                    part(ERROR_KEY, sidePadding) {
                        InlineErrorBanner(error = state.error, onAction = actions.onRefresh)
                    }
                }
                // Shown only once loading the rest has failed. While it is still
                // loading, the banner would disappear again and make the page jump.
                if (state.error != null && !content.isFullDetailCached) {
                    part(CACHED_SUMMARY_KEY, sidePadding) { NoticeBanner(stringResource(R.string.cached_summary_banner)) }
                }

                if (useWideHeader) {
                    part(WIDE_HEADER_KEY, sidePadding) { WideHeader(content, state.isFollowed, actions) }
                } else {
                    compactHeader(content, state.isFollowed, actions, sidePadding)
                }
                seriesDetails(
                    content = content,
                    extras = extras,
                    myList = myList,
                    actions = actions,
                    sidePadding = sidePadding,
                    onOpenOnWeb = onOpenOnWeb,
                )
            }
        }
    }
}

/** Everything below the header. */
private fun LazyListScope.seriesDetails(
    content: SeriesDetailsUiModel,
    extras: SeriesExtras,
    myList: MyListUiState,
    actions: SeriesActions,
    sidePadding: Dp,
    onOpenOnWeb: (String) -> Unit,
) {
    if (myList.isSignedIn) {
        part("my-list", sidePadding) {
            MyListSection(
                state = myList,
                latestChapter = content.latestChapter,
                actions = actions.myList,
            )
        }
    }
    content.description?.let { description ->
        part("description", sidePadding) {
            Section(title = stringResource(R.string.series_description)) { ExpandableText(text = description) }
        }
    }
    part("official-sources", sidePadding) {
        OfficialSourcesSection(
            state = extras.officialSources,
            onLoad = actions.onOfficialSourcesNeeded,
            onOpenOnWeb = onOpenOnWeb,
        )
    }
    if (content.hasInformation) {
        part("information", sidePadding) { InformationSection(content) }
    }
    part("more", sidePadding) {
        MoreSection(
            onHistoryOpened = actions.onHistoryOpened,
            onReviewsOpened = actions.onReviewsOpened,
        )
    }
    content.popularity?.let { popularity ->
        part("popularity", sidePadding) { PopularitySection(popularity) }
    }
    if (content.rating != null) {
        part("score-votes", sidePadding) {
            ScoreVotesSection(state = extras.scoreVotes, onLoad = actions.onScoreVotesNeeded)
        }
    }
    if (content.relatedSeries.isNotEmpty()) {
        part("related", sidePadding) {
            RelatedSeriesSection(content.relatedSeries, onSeriesSelected = actions.onSeriesSelected)
        }
    }
    if (content.recommendations.isNotEmpty()) {
        // The covers scroll up to the edge of the page, so this part keeps its own distance.
        item(key = "recommendations") {
            RecommendationsSection(
                recommendations = content.recommendations,
                sidePadding = sidePadding,
                onSeriesSelected = actions.onSeriesSelected,
            )
        }
    }
    contributorSections(content, sidePadding, onAuthorSelected = actions.onAuthorSelected)
    if (content.publishers.isNotEmpty()) {
        part("publishers", sidePadding) {
            PublishersSection(content.publishers, onPublisherSelected = actions.onPublisherSelected)
        }
    }
    if (content.magazines.isNotEmpty()) {
        part("magazines", sidePadding) {
            MagazinesSection(content.magazines, onMagazineSelected = actions.onMagazineSelected)
        }
    }
    if (content.categories.isNotEmpty()) {
        part("categories", sidePadding) {
            CategoriesSection(content.categories, onTagSelected = actions.onTagSelected)
        }
    }
    if (content.alternativeTitles.isNotEmpty()) {
        part("alternative-titles", sidePadding) { AlternativeTitlesSection(content.alternativeTitles) }
    }
    part("source", sidePadding) { SourceSection(webUrl = content.webUrl, onOpenOnWeb = onOpenOnWeb) }
}

/** Adds a part of the page that keeps [sidePadding] to its sides. */
internal fun LazyListScope.part(
    key: String,
    sidePadding: Dp,
    content: @Composable () -> Unit,
) {
    item(key = key) {
        Box(modifier = Modifier.padding(horizontal = sidePadding)) { content() }
    }
}

/** Whether the first visible item comes after the one that holds the series title. */
private fun LazyListState.isPastSeriesTitle(): Boolean {
    val firstVisible = layoutInfo.visibleItemsInfo.firstOrNull { it.index == firstVisibleItemIndex }
    return firstVisible != null && firstVisible.key !in KEYS_THROUGH_TITLE
}

/** How far the cover has moved up behind the bar, as a negative number, or null once it is out of sight. */
private fun LazyListState.coverOffset(): Float? = layoutInfo.visibleItemsInfo
    .firstOrNull { it.key == COVER_KEY || it.key == WIDE_HEADER_KEY }
    ?.offset
    ?.coerceAtMost(0)
    ?.toFloat()

private const val OFFLINE_KEY = "offline"
private const val ERROR_KEY = "error"
private const val CACHED_SUMMARY_KEY = "cached-summary"
private const val WIDE_HEADER_KEY = "wide-header"
private val KEYS_THROUGH_TITLE: Set<Any> =
    setOf(OFFLINE_KEY, ERROR_KEY, CACHED_SUMMARY_KEY, COVER_KEY, TITLE_KEY, WIDE_HEADER_KEY)

private val MIN_SIDE_PADDING = 16.dp
private val MAX_CONTENT_WIDTH = 720.dp
private val WIDE_HEADER_MIN_WIDTH = 560.dp
private val BACKDROP_HEIGHT = 480.dp
