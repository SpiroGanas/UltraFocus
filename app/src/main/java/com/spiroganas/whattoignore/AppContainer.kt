package com.spiroganas.whattoignore

import android.content.Context
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.preferencesDataStoreFile
import androidx.work.WorkManager
import com.spiroganas.whattoignore.core.Clock
import com.spiroganas.whattoignore.core.OffsetClock
import com.spiroganas.whattoignore.core.SystemClock
import com.spiroganas.whattoignore.data.BlockListRepository
import com.spiroganas.whattoignore.data.RuleSnapshotProvider
import com.spiroganas.whattoignore.data.SettingsRepository
import com.spiroganas.whattoignore.data.SettingsStore
import com.spiroganas.whattoignore.data.db.AppDatabase
import com.spiroganas.whattoignore.system.AccessibilityServiceStatus
import com.spiroganas.whattoignore.system.AndroidInstalledApps
import com.spiroganas.whattoignore.system.AndroidUnblockNotifier
import com.spiroganas.whattoignore.system.BrowserDetector
import com.spiroganas.whattoignore.system.InstalledApps
import com.spiroganas.whattoignore.work.ExpiryScheduler
import com.spiroganas.whattoignore.work.ExpirySweeper
import com.spiroganas.whattoignore.work.WorkManagerExpiryScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/** Manual dependency injection: one instance per process, owned by [WhatToIgnoreApp]. */
class AppContainer(
    context: Context,
) {
    private val appContext = context.applicationContext

    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    /** Debug builds can move this clock forward from the debug screen. */
    val debugClock: OffsetClock? = if (BuildConfig.DEBUG) OffsetClock(SystemClock) else null
    val clock: Clock = debugClock ?: SystemClock

    val database: AppDatabase = AppDatabase.build(appContext)
    val settingsStore =
        SettingsStore(
            PreferenceDataStoreFactory.create(
                scope = CoroutineScope(SupervisorJob() + Dispatchers.IO),
                produceFile = { appContext.preferencesDataStoreFile(SettingsStore.FILE_NAME) },
            ),
        )

    val blockList = BlockListRepository(database, clock)
    val settings = SettingsRepository(settingsStore, clock)
    val ruleSnapshots = RuleSnapshotProvider(blockList, settings, appScope)

    val notifier = AndroidUnblockNotifier(appContext)
    val expirySweeper = ExpirySweeper(blockList, settings, clock, notifier)
    val expiryScheduler: ExpiryScheduler by lazy {
        WorkManagerExpiryScheduler(WorkManager.getInstance(appContext), clock)
    }

    val installedApps: InstalledApps = AndroidInstalledApps(appContext)
    val browserDetector = BrowserDetector(appContext)
    val accessibilityStatus = AccessibilityServiceStatus(appContext)

    /** Called once at process start. */
    fun start() {
        notifier.createChannel()
        appScope.launch {
            expirySweeper.sweep()
            ruleSnapshots.updates
                .map { it.nextDeadline() }
                .distinctUntilChanged()
                .collect { expiryScheduler.schedule(it) }
        }
    }

    /** Runs a sweep now, e.g. when the app comes to the foreground. */
    fun sweepNow() {
        appScope.launch { expirySweeper.sweep() }
    }
}
