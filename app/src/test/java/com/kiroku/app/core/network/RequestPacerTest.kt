package com.kiroku.app.core.network

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.fail
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class RequestPacerTest {
    @Test
    fun searches_startHalfASecondApart() = runTest {
        val pacer = pacer()

        val starts =
            List(3) {
                pacer.awaitTurn(isSearch = true)
                currentTime
            }

        assertEquals(listOf(0L, 500L, 1_000L), starts)
    }

    @Test
    fun otherRequests_doNotWaitForSearches() = runTest {
        val pacer = pacer()

        pacer.awaitTurn(isSearch = true)
        pacer.awaitTurn(isSearch = false)

        assertEquals(0L, currentTime)
    }

    @Test
    fun busyAnswer_holdsEveryRequestForTheAskedTime() = runTest {
        val pacer = pacer()

        pacer.pause(retryAfterSeconds = 4L)
        pacer.awaitTurn(isSearch = false)

        assertEquals(4_000L, currentTime)
    }

    @Test
    fun busyAnswerWithoutATime_holdsRequestsForAFewSeconds() = runTest {
        val pacer = pacer()

        pacer.pause(retryAfterSeconds = null)
        pacer.awaitTurn(isSearch = true)

        assertEquals(RequestPacer.DEFAULT_PAUSE_MILLIS, currentTime)
    }

    @Test
    fun longPause_failsAtOnceAndSaysHowLongIsLeft() = runTest {
        val pacer = pacer()
        pacer.pause(retryAfterSeconds = 60L)

        try {
            pacer.awaitTurn(isSearch = false)
            fail("Expected AppFailure")
        } catch (failure: AppFailure) {
            assertEquals(FailureKind.RATE_LIMITED, failure.kind)
            assertEquals(60L, failure.retryAfterSeconds)
        }
        assertEquals(0L, currentTime)
    }

    private fun TestScope.pacer(): RequestPacer = RequestPacer(elapsedMillis = { currentTime })
}
