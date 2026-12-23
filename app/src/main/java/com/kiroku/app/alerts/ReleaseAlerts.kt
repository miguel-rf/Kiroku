package com.kiroku.app.alerts

import com.kiroku.app.core.model.FollowedSeries
import com.kiroku.app.core.model.contentRestriction
import com.kiroku.app.core.settings.SettingsStore
import com.kiroku.app.data.repository.FollowRepository
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/** Repeats the check for new chapters while the app is closed. */
interface ReleaseCheckScheduler {
    /** Does nothing when the checks are already planned. */
    fun start()

    fun stop()
}

interface ReleaseNotifier {
    /** Shows one notification about all [series], which all have new releases. */
    fun show(series: List<FollowedSeries>)

    fun clear()
}

/** Decides when to look for new chapters in the background and what to tell the user. */
class ReleaseAlerts(
    private val followRepository: FollowRepository,
    private val settings: SettingsStore,
    private val scheduler: ReleaseCheckScheduler,
    private val notifier: ReleaseNotifier,
) {
    /**
     * Keeps the background checks and the notification in step with what is
     * followed. Collected while the app is open, which also plans the checks
     * again after the app moved to another device.
     */
    suspend fun keepUpToDate() {
        coroutineScope {
            launch {
                combine(followRepository.followed, settings.current) { followed, current ->
                    followed.isNotEmpty() && current.chapterAlerts
                }.distinctUntilChanged()
                    .collect { isNeeded -> if (isNeeded) scheduler.start() else scheduler.stop() }
            }
            launch {
                followRepository.followed
                    .map { followed -> followed.any { it.newReleases.isNotEmpty() } }
                    .distinctUntilChanged()
                    .collect { hasNewReleases -> if (!hasNewReleases) notifier.clear() }
            }
        }
    }

    /** The background check itself. */
    suspend fun checkAndNotify() {
        if (!settings.current.value.chapterAlerts) {
            scheduler.stop()
            return
        }
        val updatedIds = followRepository.checkForReleases()
        // The notification replaces the one before it, so it repeats what the
        // user has not looked at yet.
        val unseen =
            followRepository.followed.first().filter { series ->
                series.newReleases.isNotEmpty() &&
                    contentRestriction(series.genres, settings.current.value.showAdultTitles) == null
            }
        if (unseen.any { it.id in updatedIds }) notifier.show(unseen)
    }
}
