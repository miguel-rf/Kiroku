package com.kiroku.app.feature.following

import com.kiroku.app.core.common.UiError
import com.kiroku.app.core.network.AppFailure
import com.kiroku.app.core.network.FailureKind
import com.kiroku.app.test.FakeFollowRepository
import com.kiroku.app.test.FakeNetworkMonitor
import com.kiroku.app.test.FakeSettingsStore
import com.kiroku.app.test.MainDispatcherRule
import com.kiroku.app.test.followedSeries
import com.kiroku.app.test.seriesRelease
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class FollowingViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val repository = FakeFollowRepository()
    private val settings = FakeSettingsStore()

    @Test
    fun hiddenTitles_areNeitherListedNorCounted() = runTest {
        repository.followed.value =
            listOf(
                followedSeries(1L, newReleases = listOf(seriesRelease(10L))),
                followedSeries(2L, genres = listOf("Adult"), newReleases = listOf(seriesRelease(20L))),
            )
        val viewModel = viewModel()
        assertEquals(listOf(1L), viewModel.uiState.value.series.map { it.id })
        assertEquals(1, viewModel.uiState.value.updatedCount)

        settings.setShowAdultTitles(true)
        runCurrent()

        assertEquals(2, viewModel.uiState.value.updatedCount)
    }

    @Test
    fun openingTheList_checksOnlyWhenTheLastCheckIsOld() = runTest {
        val viewModel = viewModel()
        viewModel.refresh()
        runCurrent()

        assertEquals(listOf(60L * 60L * 1_000L, 0L), repository.requestedMaxAges)
        assertFalse(viewModel.uiState.value.isChecking)
    }

    @Test
    fun failedCheck_isRepeatedOnceTheDeviceIsOnlineAgain() = runTest {
        repository.checkBlock = { throw AppFailure(FailureKind.OFFLINE) }
        val viewModel = viewModel()
        assertEquals(UiError.OFFLINE, viewModel.uiState.value.error)

        repository.checkBlock = { emptySet() }
        viewModel.retryFailed()
        runCurrent()
        viewModel.retryFailed()
        runCurrent()

        assertNull(viewModel.uiState.value.error)
        assertEquals(2, repository.requestedMaxAges.size)
    }

    private fun TestScope.viewModel(): FollowingViewModel {
        val viewModel = FollowingViewModel(repository, FakeNetworkMonitor(), settings)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect {} }
        runCurrent()
        return viewModel
    }
}
