package com.kiroku.app.alerts

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.kiroku.app.KirokuApplication
import kotlinx.coroutines.CancellationException

class ReleaseCheckWorker(
    context: Context,
    parameters: WorkerParameters,
) : CoroutineWorker(context, parameters) {
    override suspend fun doWork(): Result = try {
        (applicationContext as KirokuApplication).appContainer.releaseAlerts.checkAndNotify()
        Result.success()
    } catch (failure: CancellationException) {
        throw failure
    } catch (failure: Throwable) {
        // After a few tries the next planned check is soon enough.
        if (runAttemptCount < MAX_RETRIES) Result.retry() else Result.failure()
    }

    private companion object {
        const val MAX_RETRIES = 2
    }
}
