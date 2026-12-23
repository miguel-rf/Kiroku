package com.kiroku.app.core.network

import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.concurrent.TimeUnit

/**
 * Keeps the app inside the limits MangaUpdates publishes: about two searches per
 * second, and no request at all until the waiting time has passed after the
 * server says that it is busy or that there were too many requests.
 *
 * One instance is shared by all requests, because the limits count per app and
 * not per screen.
 */
class RequestPacer(
    private val elapsedMillis: () -> Long = elapsedSinceNow(),
) {
    private val lock = Mutex()
    private var nextSearchAt = 0L
    private var pausedUntil = 0L

    /** Returns when the next request may start. A long pause fails instead of leaving the user waiting. */
    suspend fun awaitTurn(isSearch: Boolean) {
        val waitMillis =
            lock.withLock {
                val now = elapsedMillis()
                val pausedFor = pausedUntil - now
                if (pausedFor > LONGEST_WAIT_MILLIS) {
                    throw AppFailure(
                        kind = FailureKind.RATE_LIMITED,
                        diagnosticReason = "The server asked for a longer pause",
                        retryAfterSeconds = TimeUnit.MILLISECONDS.toSeconds(pausedFor + ALMOST_A_SECOND_MILLIS),
                    )
                }
                var startAt = maxOf(now, pausedUntil)
                if (isSearch) {
                    startAt = maxOf(startAt, nextSearchAt)
                    nextSearchAt = startAt + SEARCH_INTERVAL_MILLIS
                }
                startAt - now
            }
        if (waitMillis > 0L) delay(waitMillis)
    }

    /** Remembers a "too many requests" or "busy" answer. */
    suspend fun pause(retryAfterSeconds: Long?) {
        val pauseMillis =
            retryAfterSeconds
                ?.takeIf { it > 0L }
                ?.let(TimeUnit.SECONDS::toMillis)
                ?: DEFAULT_PAUSE_MILLIS
        lock.withLock {
            pausedUntil = maxOf(pausedUntil, elapsedMillis() + pauseMillis)
        }
    }

    companion object {
        const val SEARCH_INTERVAL_MILLIS = 500L
        const val DEFAULT_PAUSE_MILLIS = 5_000L
        const val LONGEST_WAIT_MILLIS = 10_000L

        // Rounds a waiting time up to whole seconds.
        private const val ALMOST_A_SECOND_MILLIS = 999L
    }
}

/** A clock that starts at zero and, unlike the time of day, never jumps. */
internal fun elapsedSinceNow(): () -> Long {
    val startNanos = System.nanoTime()
    return { TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startNanos) }
}
