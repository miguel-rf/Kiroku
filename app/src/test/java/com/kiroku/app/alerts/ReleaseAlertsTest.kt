package com.kiroku.app.alerts

import com.kiroku.app.core.model.FollowedSeries
import com.kiroku.app.test.FakeFollowRepository
import com.kiroku.app.test.FakeSettingsStore
import com.kiroku.app.test.followedSeries
import com.kiroku.app.test.seriesRelease
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ReleaseAlertsTest {
    private val repository = FakeFollowRepository()
    private val settings = FakeSettingsStore()
    private val scheduler = RecordingScheduler()
    private val notifier = RecordingNotifier()
    private val alerts = ReleaseAlerts(repository, settings, scheduler, notifier)

    @Test
    fun checks_arePlannedOnlyWhileSomethingIsFollowedAndAlertsAreOn() = runTest {
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { alerts.keepUpToDate() }
        assertEquals(listOf("stop"), scheduler.calls)

        val steps: List<suspend () -> Unit> =
            listOf(
                { repository.follow(1L) },
                { repository.follow(2L) },
                { settings.setChapterAlerts(false) },
                { settings.setChapterAlerts(true) },
                { repository.unfollow(1L) },
                { repository.unfollow(2L) },
            )
        steps.forEach { step ->
            step()
            runCurrent()
        }

        assertEquals(listOf("stop", "start", "stop", "start", "stop"), scheduler.calls)
    }

    @Test
    fun notification_disappearsOnceEverythingWasRead() = runTest {
        repository.followed.value = listOf(followedSeries(1L, newReleases = listOf(seriesRelease(10L))))
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { alerts.keepUpToDate() }
        assertEquals(0, notifier.clearCount)

        repository.markAllSeen()

        assertEquals(1, notifier.clearCount)
    }

    @Test
    fun notification_repeatsUnreadSeriesButOnlyWhenOneGainedSomething() = runTest {
        repository.followed.value =
            listOf(
                followedSeries(1L, newReleases = listOf(seriesRelease(10L))),
                followedSeries(2L, newReleases = listOf(seriesRelease(20L))),
                followedSeries(3L),
            )
        alerts.checkAndNotify()
        assertTrue(notifier.shown.isEmpty())

        repository.checkBlock = { setOf(2L) }
        alerts.checkAndNotify()

        assertEquals(listOf(listOf(1L, 2L)), notifier.shown.map { series -> series.map(FollowedSeries::id) })
    }

    @Test
    fun hiddenTitlesAndSwitchedOffAlerts_neverReachTheNotification() = runTest {
        repository.followed.value =
            listOf(followedSeries(1L, genres = listOf("Smut"), newReleases = listOf(seriesRelease(10L))))
        repository.checkBlock = { setOf(1L) }
        alerts.checkAndNotify()

        settings.setShowAdultTitles(true)
        settings.setChapterAlerts(false)
        alerts.checkAndNotify()

        assertTrue(notifier.shown.isEmpty())
        assertEquals(1, repository.requestedMaxAges.size)
        assertEquals(listOf("stop"), scheduler.calls)
    }

    private class RecordingScheduler : ReleaseCheckScheduler {
        val calls = mutableListOf<String>()

        override fun start() {
            calls += "start"
        }

        override fun stop() {
            calls += "stop"
        }
    }

    private class RecordingNotifier : ReleaseNotifier {
        val shown = mutableListOf<List<FollowedSeries>>()
        var clearCount = 0

        override fun show(series: List<FollowedSeries>) {
            shown += series
        }

        override fun clear() {
            clearCount++
        }
    }
}
