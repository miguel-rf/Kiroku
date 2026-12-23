package com.kiroku.app.alerts

import android.content.Context
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import java.util.concurrent.TimeUnit

class WorkManagerReleaseCheckScheduler(
    context: Context,
) : ReleaseCheckScheduler {
    private val applicationContext = context.applicationContext

    override fun start() {
        val request =
            PeriodicWorkRequestBuilder<ReleaseCheckWorker>(CHECK_INTERVAL_HOURS, TimeUnit.HOURS)
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .build()
        WorkManager
            .getInstance(applicationContext)
            .enqueueUniquePeriodicWork(WORK_NAME, ExistingPeriodicWorkPolicy.KEEP, request)
    }

    override fun stop() {
        WorkManager.getInstance(applicationContext).cancelUniqueWork(WORK_NAME)
    }

    private companion object {
        const val WORK_NAME = "release-check"

        // New chapters are added throughout the day. Checking more often would
        // cost battery and server time for little.
        const val CHECK_INTERVAL_HOURS = 6L
    }
}
