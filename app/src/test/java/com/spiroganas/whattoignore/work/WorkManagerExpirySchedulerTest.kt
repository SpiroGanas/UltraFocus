package com.spiroganas.whattoignore.work

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.work.Configuration
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.testing.SynchronousExecutor
import androidx.work.testing.WorkManagerTestInitHelper
import com.spiroganas.whattoignore.testutil.FakeClock
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.time.Duration.Companion.hours

@RunWith(AndroidJUnit4::class)
class WorkManagerExpirySchedulerTest {
    private val clock = FakeClock()
    private lateinit var workManager: WorkManager

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        WorkManagerTestInitHelper.initializeTestWorkManager(
            context,
            Configuration.Builder().setExecutor(SynchronousExecutor()).build(),
        )
        workManager = WorkManager.getInstance(context)
    }

    private fun infos() = workManager.getWorkInfosForUniqueWork(WorkManagerExpiryScheduler.WORK_NAME).get()

    @Test
    fun `a deadline enqueues one delayed sweep`() {
        val scheduler = WorkManagerExpiryScheduler(workManager, clock)
        scheduler.schedule(clock.time + 2.hours.inWholeMilliseconds)
        scheduler.schedule(clock.time + 1.hours.inWholeMilliseconds)
        val enqueued = infos().filter { it.state == WorkInfo.State.ENQUEUED }
        assertEquals(1, enqueued.size)
        assertEquals(1.hours.inWholeMilliseconds, enqueued.single().initialDelayMillis)
    }

    @Test
    fun `a past deadline is scheduled without delay`() {
        WorkManagerExpiryScheduler(workManager, clock).schedule(clock.time - 1_000L)
        assertTrue(infos().none { it.initialDelayMillis > 0 })
    }

    @Test
    fun `no deadline cancels the sweep`() {
        val scheduler = WorkManagerExpiryScheduler(workManager, clock)
        scheduler.schedule(clock.time + 1_000L)
        scheduler.schedule(null)
        assertTrue(infos().all { it.state == WorkInfo.State.CANCELLED })
    }
}
