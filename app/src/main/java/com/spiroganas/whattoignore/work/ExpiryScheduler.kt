package com.spiroganas.whattoignore.work

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.spiroganas.whattoignore.WhatToIgnoreApp
import com.spiroganas.whattoignore.core.Clock
import java.util.concurrent.TimeUnit

/** Arranges for [ExpirySweeper] to run at the next pending deadline. */
fun interface ExpiryScheduler {
    /** Schedules a sweep at [deadline] (epoch millis), or cancels it when [deadline] is null. */
    fun schedule(deadline: Long?)
}

/** WorkManager keeps the job across process death and reboots. */
class WorkManagerExpiryScheduler(
    private val workManager: WorkManager,
    private val clock: Clock,
) : ExpiryScheduler {
    override fun schedule(deadline: Long?) {
        if (deadline == null) {
            workManager.cancelUniqueWork(WORK_NAME)
            return
        }
        val delay = (deadline - clock.now()).coerceAtLeast(0L)
        val request =
            OneTimeWorkRequestBuilder<ExpiryWorker>()
                .setInitialDelay(delay, TimeUnit.MILLISECONDS)
                .build()
        workManager.enqueueUniqueWork(WORK_NAME, ExistingWorkPolicy.REPLACE, request)
    }

    companion object {
        const val WORK_NAME = "expiry-sweep"
    }
}

/**
 * Runs the sweep. The next sweep is scheduled by the app's snapshot observer,
 * which sees the change the sweep makes.
 */
class ExpiryWorker(
    context: Context,
    params: WorkerParameters,
) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        (applicationContext as? WhatToIgnoreApp)?.container?.expirySweeper?.sweep()
        return Result.success()
    }
}
