package com.kiroku.app.feature.following

import android.text.format.DateUtils
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.ListItemShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.kiroku.app.R
import com.kiroku.app.core.common.formatReleaseDay
import com.kiroku.app.core.common.label
import com.kiroku.app.core.designsystem.BannerButton
import com.kiroku.app.core.designsystem.InlineErrorBanner
import com.kiroku.app.core.designsystem.MessagePane
import com.kiroku.app.core.designsystem.NoticeBanner
import com.kiroku.app.core.designsystem.OfflineBanner
import com.kiroku.app.core.designsystem.PAGE_PADDING
import com.kiroku.app.core.designsystem.PageScaffold
import com.kiroku.app.core.designsystem.PageScrollState
import com.kiroku.app.core.designsystem.ReconnectEffect
import com.kiroku.app.core.designsystem.RefreshBox
import com.kiroku.app.core.designsystem.RefreshButton
import com.kiroku.app.core.designsystem.SectionHeading
import com.kiroku.app.core.designsystem.SeriesRow
import com.kiroku.app.core.designsystem.SettingsButton
import com.kiroku.app.core.designsystem.TabTopBar
import com.kiroku.app.core.designsystem.Tag
import com.kiroku.app.core.designsystem.rememberPageScrollState
import com.kiroku.app.core.model.FollowedSeries

class FollowingActions(
    val onSeriesSelected: (Long) -> Unit = {},
    val onRefresh: () -> Unit = {},
    val onReconnected: () -> Unit = {},
    val onMarkAllSeen: () -> Unit = {},
    val onOpenSettings: () -> Unit = {},
    val onOpenNotificationSettings: () -> Unit = {},
)

/** [areAlertsBlocked] is true while Android does not let the app show the alerts the user asked for. */
@Composable
fun FollowingScreen(
    state: FollowingUiState,
    areAlertsBlocked: Boolean,
    selectedSeriesId: Long?,
    actions: FollowingActions,
    modifier: Modifier = Modifier,
    scrollState: PageScrollState = rememberPageScrollState(),
) {
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior(scrollState.topBar)
    ReconnectEffect(isOffline = state.isOffline, onReconnect = actions.onReconnected)

    PageScaffold(
        modifier = modifier,
        topBar = {
            TabTopBar(
                title = stringResource(R.string.following_title),
                scrollBehavior = scrollBehavior,
                subtitle =
                state.lastCheckedAtEpochMillis?.let { stringResource(R.string.following_last_check, it.toRelativeTime()) },
                actions = {
                    if (state.series.isNotEmpty()) {
                        RefreshButton(
                            onClick = actions.onRefresh,
                            label = stringResource(R.string.following_check_now),
                            isEnabled = !state.isChecking,
                        )
                    }
                    SettingsButton(onClick = actions.onOpenSettings)
                },
            )
        },
    ) { contentPadding ->
        val contentModifier = Modifier.fillMaxSize().padding(contentPadding)
        when {
            state.isLoading -> Unit

            state.series.isEmpty() -> {
                MessagePane(
                    iconRes = R.drawable.ic_notifications,
                    titleRes = R.string.following_empty_title,
                    modifier = contentModifier,
                    messageRes = R.string.following_empty_message,
                )
            }

            else -> {
                RefreshBox(
                    isRefreshing = state.isChecking,
                    onRefresh = actions.onRefresh,
                    modifier = contentModifier,
                ) {
                    FollowedList(
                        state = state,
                        areAlertsBlocked = areAlertsBlocked,
                        selectedSeriesId = selectedSeriesId,
                        actions = actions,
                        scrollState = scrollState,
                        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
                    )
                }
            }
        }
    }
}

@Composable
private fun FollowedList(
    state: FollowingUiState,
    areAlertsBlocked: Boolean,
    selectedSeriesId: Long?,
    actions: FollowingActions,
    scrollState: PageScrollState,
    modifier: Modifier = Modifier,
) {
    val (updated, upToDate) = state.series.partition { it.newReleases.isNotEmpty() }
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        state = scrollState.list,
        contentPadding = PaddingValues(start = PAGE_PADDING, top = 8.dp, end = PAGE_PADDING, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
    ) {
        if (state.isOffline) {
            item(key = "offline") { OfflineBanner(modifier = Modifier.padding(bottom = 8.dp)) }
        } else if (state.error != null) {
            item(key = "error") {
                InlineErrorBanner(
                    error = state.error,
                    onAction = actions.onRefresh,
                    modifier = Modifier.padding(bottom = 8.dp),
                )
            }
        }
        if (areAlertsBlocked) {
            item(key = "alerts-blocked") {
                NoticeBanner(
                    message = stringResource(R.string.following_alerts_blocked),
                    modifier = Modifier.padding(bottom = 8.dp),
                    iconRes = R.drawable.ic_notifications_off,
                    action = {
                        BannerButton(
                            text = stringResource(R.string.following_alerts_blocked_action),
                            onClick = actions.onOpenNotificationSettings,
                        )
                    },
                )
            }
        }
        if (updated.isNotEmpty()) {
            item(key = "updated-heading") {
                SectionHeading(
                    text = stringResource(R.string.following_updated),
                    action = {
                        TextButton(onClick = actions.onMarkAllSeen, shapes = ButtonDefaults.shapes()) {
                            Text(stringResource(R.string.following_mark_all_seen))
                        }
                    },
                )
            }
            followedSeries(updated, selectedSeriesId, actions.onSeriesSelected)
        }
        if (upToDate.isNotEmpty()) {
            // On its own, the heading would only say what the page says already.
            if (updated.isNotEmpty()) {
                item(key = "up-to-date-heading") {
                    SectionHeading(
                        text = stringResource(R.string.following_up_to_date),
                        modifier = Modifier.padding(top = 24.dp, bottom = 8.dp),
                    )
                }
            }
            followedSeries(upToDate, selectedSeriesId, actions.onSeriesSelected)
        }
    }
}

private fun LazyListScope.followedSeries(
    series: List<FollowedSeries>,
    selectedSeriesId: Long?,
    onSeriesSelected: (Long) -> Unit,
) {
    itemsIndexed(series, key = { _, item -> item.id }) { index, item ->
        val motion = MaterialTheme.motionScheme
        FollowedRow(
            series = item,
            shapes = ListItemDefaults.segmentedShapes(index, series.size),
            isSelected = selectedSeriesId?.let { it == item.id },
            onClick = { onSeriesSelected(item.id) },
            // A series that was opened moves down to those without news.
            modifier =
            Modifier.animateItem(
                fadeInSpec = motion.defaultEffectsSpec(),
                placementSpec = motion.defaultSpatialSpec(),
                fadeOutSpec = motion.fastEffectsSpec(),
            ),
        )
    }
}

@Composable
private fun FollowedRow(
    series: FollowedSeries,
    shapes: ListItemShapes,
    isSelected: Boolean?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val newCount = series.newReleases.size
    SeriesRow(
        title = series.title,
        coverUrl = series.coverUrl,
        shapes = shapes,
        onClick = onClick,
        modifier = modifier,
        isSelected = isSelected,
        trailingContent =
        if (newCount > 0) {
            { NewChapterLabel(newCount) }
        } else {
            null
        },
    ) {
        Column(modifier = Modifier.padding(top = 2.dp)) {
            val release = series.latestRelease
            if (release == null) {
                Text(stringResource(R.string.following_no_releases))
            } else {
                Text(
                    text = release.label.resolve(),
                    style =
                    if (newCount > 0) {
                        MaterialTheme.typography.bodyMediumEmphasized
                    } else {
                        MaterialTheme.typography.bodyMedium
                    },
                )
                Text(formatReleaseDay(release.day))
            }
        }
    }
}

@Composable
private fun NewChapterLabel(count: Int) {
    val description = pluralStringResource(R.plurals.following_new_releases, count, count)
    Tag(
        text = pluralStringResource(R.plurals.following_new_count, count, count),
        modifier = Modifier.semantics { contentDescription = description },
        containerColor = MaterialTheme.colorScheme.primary,
        contentColor = MaterialTheme.colorScheme.onPrimary,
    )
}

@Composable
private fun Long.toRelativeTime(): String = DateUtils
    .getRelativeTimeSpanString(this, System.currentTimeMillis(), DateUtils.MINUTE_IN_MILLIS)
    .toString()
