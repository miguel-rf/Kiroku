package com.kiroku.app.feature.releases

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.ListItemShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.paging.LoadState
import androidx.paging.compose.LazyPagingItems
import androidx.paging.compose.itemKey
import com.kiroku.app.R
import com.kiroku.app.core.common.formatReleaseDay
import com.kiroku.app.core.common.label
import com.kiroku.app.core.designsystem.ListMarkLabel
import com.kiroku.app.core.designsystem.OpenOnWebButton
import com.kiroku.app.core.designsystem.PageScaffold
import com.kiroku.app.core.designsystem.PagedListFrame
import com.kiroku.app.core.designsystem.PagedListTexts
import com.kiroku.app.core.designsystem.ReconnectEffect
import com.kiroku.app.core.designsystem.RefreshButton
import com.kiroku.app.core.designsystem.ScreenTopBar
import com.kiroku.app.core.designsystem.SectionHeading
import com.kiroku.app.core.designsystem.SeriesRow
import com.kiroku.app.core.designsystem.supportingLines
import com.kiroku.app.core.model.NewRelease
import com.kiroku.app.core.model.contentRestriction
import kotlinx.coroutines.delay

/** Everything that came out lately, day by day. Groups are named, but nothing links to unofficial chapters. */
@Composable
fun NewReleasesScreen(
    releases: LazyPagingItems<NewRelease>,
    state: NewReleasesUiState,
    onCoverMissing: (Long) -> Unit,
    onSeriesSelected: (Long) -> Unit,
    onBack: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    ReconnectEffect(isOffline = state.isOffline, onReconnect = releases::retry)

    PageScaffold(
        modifier = modifier,
        topBar = {
            ScreenTopBar(
                title = stringResource(R.string.releases_title),
                onBack = onBack,
                scrollBehavior = scrollBehavior,
                actions = {
                    OpenOnWebButton(RELEASES_PAGE)
                    RefreshButton(
                        onClick = releases::refresh,
                        isEnabled = releases.loadState.refresh !is LoadState.Loading,
                    )
                },
            )
        },
    ) { contentPadding ->
        PagedListFrame(
            pages = releases,
            texts =
            PagedListTexts(
                loadingRes = R.string.releases_loading,
                emptyRes = R.string.history_empty,
                emptyIconRes = R.drawable.ic_today,
            ),
            topBar = scrollBehavior.nestedScrollConnection,
            modifier = Modifier.fillMaxSize().padding(contentPadding),
        ) {
            releasesByDay(releases, state, onCoverMissing, onSeriesSelected)
        }
    }
}

private fun LazyListScope.releasesByDay(
    releases: LazyPagingItems<NewRelease>,
    state: NewReleasesUiState,
    onCoverMissing: (Long) -> Unit,
    onSeriesSelected: (Long) -> Unit,
) {
    items(count = releases.itemCount, key = releases.itemKey { it.release.id }) { index ->
        val item = releases[index]
        // A title can turn out to be a hidden one only when its genres arrive. Its place then stays empty.
        if (item == null || !state.shows(item)) return@items
        val startsDay = releases.closestShown(index, step = -1, state)?.release?.day != item.release.day
        val endsDay = releases.closestShown(index, step = 1, state)?.release?.day != item.release.day
        val motion = MaterialTheme.motionScheme
        Column(
            modifier =
            Modifier.animateItem(
                fadeInSpec = motion.defaultEffectsSpec(),
                placementSpec = motion.defaultSpatialSpec(),
                fadeOutSpec = motion.fastEffectsSpec(),
            ),
        ) {
            if (startsDay) {
                SectionHeading(
                    text = formatReleaseDay(item.release.day),
                    modifier = Modifier.padding(top = if (index == 0) 0.dp else 24.dp, bottom = 8.dp),
                )
            }
            ReleaseRow(
                item = item,
                state = state,
                shapes = shapesInDay(isFirst = startsDay, isLast = endsDay),
                onCoverMissing = onCoverMissing,
                onSelected = { onSeriesSelected(item.seriesId) },
            )
        }
    }
}

@Composable
private fun ReleaseRow(
    item: NewRelease,
    state: NewReleasesUiState,
    shapes: ListItemShapes,
    onCoverMissing: (Long) -> Unit,
    onSelected: () -> Unit,
) {
    val summary = state.summaries[item.seriesId]
    if (summary == null) {
        // Asks once more when the connection is back.
        LaunchedEffect(item.seriesId, state.isOffline) {
            // A row that only flies past is gone before this ends.
            delay(FLYING_PAST_MILLIS)
            onCoverMissing(item.seriesId)
        }
    }
    SeriesRow(
        title = item.seriesTitle,
        coverUrl = summary?.cover?.smallUrl,
        shapes = shapes,
        onClick = onSelected,
        trailingContent =
        if (item.seriesId in state.followedIds) {
            { FollowedIcon() }
        } else {
            null
        },
    ) {
        Column(modifier = Modifier.padding(top = 2.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = item.release.label.resolve(),
                color = MaterialTheme.colorScheme.onSurface,
                style = MaterialTheme.typography.bodyMediumEmphasized,
            )
            if (item.release.groups.isNotEmpty()) {
                Text(
                    text = item.release.groups.joinToString(stringResource(R.string.list_separator)),
                    maxLines = supportingLines(),
                    overflow = TextOverflow.Ellipsis,
                )
            }
            state.marks[item.seriesId]?.let { ListMarkLabel(it) }
        }
    }
}

@Composable
private fun FollowedIcon() {
    Icon(
        painter = painterResource(R.drawable.ic_notifications_selected),
        contentDescription = stringResource(R.string.releases_followed),
        tint = MaterialTheme.colorScheme.primary,
    )
}

/** Rounds the rows of one day as a block. */
@Composable
private fun shapesInDay(
    isFirst: Boolean,
    isLast: Boolean,
): ListItemShapes {
    val index = if (isFirst) 0 else 1
    return ListItemDefaults.segmentedShapes(index = index, count = if (isLast) index + 1 else index + 2)
}

private fun NewReleasesUiState.shows(item: NewRelease): Boolean = contentRestriction(summaries[item.seriesId]?.genres.orEmpty(), showsAdultTitles) == null

/** The next release in the direction of [step] that is not left out. */
private fun LazyPagingItems<NewRelease>.closestShown(
    index: Int,
    step: Int,
    state: NewReleasesUiState,
): NewRelease? = generateSequence(index + step) { it + step }
    .takeWhile { it in 0 until itemCount }
    .mapNotNull { peek(it) }
    .firstOrNull { state.shows(it) }

/** Where the same list is on the website. */
private const val RELEASES_PAGE = "https://www.mangaupdates.com/releases"
private const val FLYING_PAST_MILLIS = 150L
