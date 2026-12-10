package com.spiroganas.whattoignore.data

import com.spiroganas.whattoignore.core.RuleSnapshot
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn

/** Keeps an always-current, in-memory [RuleSnapshot] for the blocking engine. */
class RuleSnapshotProvider(
    blockList: BlockListRepository,
    settings: SettingsRepository,
    scope: CoroutineScope,
) {
    /** Emits a new snapshot whenever a list or setting changes. */
    val updates: Flow<RuleSnapshot> =
        combine(blockList.sites, blockList.apps, settings.settings) { sites, apps, stored ->
            RuleSnapshot(
                sites = sites.map { it.toRule() },
                apps = apps.map { it.toRule() },
                blocking = stored.blocking,
                blockUnsupportedBrowsers = stored.blockUnsupportedBrowsers,
            )
        }

    val snapshot: StateFlow<RuleSnapshot> = updates.stateIn(scope, SharingStarted.Eagerly, RuleSnapshot.EMPTY)

    /** Suspends until storage has been read, then returns the snapshot. */
    suspend fun current(): RuleSnapshot = snapshot.first { it.loaded }
}
