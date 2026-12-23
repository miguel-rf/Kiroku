package com.kiroku.app.feature.following

import android.text.format.DateUtils
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DoneAll
import androidx.compose.material.icons.outlined.NotificationsNone
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Badge
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kiroku.app.R
import com.kiroku.app.core.common.formatReleaseDay
import com.kiroku.app.core.common.label
import com.kiroku.app.core.designsystem.DetailRow
import com.kiroku.app.core.designsystem.InlineErrorBanner
import com.kiroku.app.core.designsystem.MessagePane
import com.kiroku.app.core.designsystem.OfflineBanner
import com.kiroku.app.core.designsystem.ReconnectEffect
import com.kiroku.app.core.designsystem.RowGroup
import com.kiroku.app.core.designsystem.SeriesCover
import com.kiroku.app.core.model.FollowedSeries
import com.kiroku.app.core.model.SeriesRelease

class FollowingActions(
    val onSeriesSelected: (Long) -> Unit = {},
    val onRefresh: () -> Unit = {},
    val onReconnected: () -> Unit = {},
    val onMarkAllSeen: () -> Unit = {},
    val onOpenSettings: () -> Unit = {},
    val onOpenNotificationSettings: () -> Unit = {},
)

/** [areAlertsBlocked] is true while Android does not let the app show the alerts the user asked for. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FollowingScreen(
    state: FollowingUiState,
    areAlertsBlocked: Boolean,
    selectedSeriesId: Long?,
    actions: FollowingActions,
    modifier: Modifier = Modifier,
    listState: LazyListState = rememberLazyListState(),
) {
    ReconnectEffect(isOffline = state.isOffline, onReconnect = actions.onReconnected)

    Scaffold(
        modifier = modifier,
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text(stringResource(R.string.following_title)) },
                actions = {
                    if (state.updatedCount > 0) {
                        IconButton(onClick = actions.onMarkAllSeen) {
                            Icon(
                                imageVector = Icons.Outlined.DoneAll,
                                contentDescription = stringResource(R.string.following_mark_all_seen),
                            )
                        }
                    }
                    if (state.series.isNotEmpty()) {
                        IconButton(onClick = actions.onRefresh, enabled = !state.isChecking) {
                            Icon(
                                imageVector = Icons.Outlined.Refresh,
                                contentDescription = stringResource(R.string.following_check_now),
                            )
                        }
                    }
                    IconButton(onClick = actions.onOpenSettings) {
                        Icon(
                            imageVector = Icons.Outlined.Settings,
                            contentDescription = stringResource(R.string.settings_title),
                        )
                    }
                },
            )
        },
    ) { contentPadding ->
        Box(modifier = Modifier.fillMaxSize().padding(contentPadding)) {
            when {
                state.isLoading -> Unit

                state.series.isEmpty() -> {
                    MessagePane(
                        icon = Icons.Outlined.NotificationsNone,
                        titleRes = R.string.following_empty_title,
                        modifier = Modifier.fillMaxSize(),
                        messageRes = R.string.following_empty_message,
                    )
                }

                else -> {
                    FollowedList(
                        state = state,
                        areAlertsBlocked = areAlertsBlocked,
                        selectedSeriesId = selectedSeriesId,
                        actions = actions,
                        listState = listState,
                    )
                }
            }
            if (state.isChecking && state.series.isNotEmpty()) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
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
    listState: LazyListState,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        state = listState,
        contentPadding = PaddingValues(start = 16.dp, top = 8.dp, end = 16.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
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
                RowGroup(modifier = Modifier.padding(bottom = 8.dp)) {
                    DetailRow(
                        title = stringResource(R.string.following_alerts_blocked),
                        supportingText = stringResource(R.string.following_alerts_blocked_action),
                        leadingIcon = Icons.Outlined.NotificationsOff,
                        onClick = actions.onOpenNotificationSettings,
                    )
                }
            }
        }
        items(state.series, key = FollowedSeries::id) { series ->
            FollowedRow(
                series = series,
                isSelected = series.id == selectedSeriesId,
                onClick = { actions.onSeriesSelected(series.id) },
            )
        }
        state.lastCheckedAtEpochMillis?.let { checkedAt ->
            item(key = "last-check") {
                Text(
                    text = stringResource(R.string.following_last_check, checkedAt.toRelativeTime()),
                    modifier = Modifier.padding(top = 8.dp),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun FollowedRow(
    series: FollowedSeries,
    isSelected: Boolean,
    onClick: () -> Unit,
) {
    val hasNews = series.newReleases.isNotEmpty()
    Row(
        modifier =
        Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .clickable(onClick = onClick)
            .semantics(mergeDescendants = true) { selected = isSelected }
            .padding(8.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SeriesCover(
            url = series.coverUrl,
            contentDescription = null,
            modifier = Modifier.size(width = 56.dp, height = 80.dp),
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = series.title,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = series.latestRelease?.summary() ?: stringResource(R.string.following_no_releases),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = if (hasNews) FontWeight.SemiBold else null,
                color = if (hasNews) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (hasNews) {
            val count = series.newReleases.size
            val description = pluralStringResource(R.plurals.following_new_releases, count, count)
            Badge(modifier = Modifier.semantics { contentDescription = description }) { Text(count.toString()) }
        }
    }
}

@Composable
private fun SeriesRelease.summary(): String = listOf(label.resolve(), formatReleaseDay(day))
    .joinToString(stringResource(R.string.metadata_separator))

@Composable
private fun Long.toRelativeTime(): String = DateUtils
    .getRelativeTimeSpanString(this, System.currentTimeMillis(), DateUtils.MINUTE_IN_MILLIS)
    .toString()
