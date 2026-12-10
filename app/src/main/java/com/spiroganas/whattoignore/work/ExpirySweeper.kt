package com.spiroganas.whattoignore.work

import com.spiroganas.whattoignore.core.Clock
import com.spiroganas.whattoignore.data.BlockListRepository
import com.spiroganas.whattoignore.data.DelayedSetting
import com.spiroganas.whattoignore.data.SettingsRepository
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** Something that became unblocked because its 2-hour delay ended. */
sealed interface UnblockEvent {
    data class SiteUnblocked(
        val domain: String,
    ) : UnblockEvent

    data class AppUnblocked(
        val label: String,
    ) : UnblockEvent

    data object BlockingPaused : UnblockEvent

    data object UnsupportedBrowsersAllowed : UnblockEvent
}

/** Announces [UnblockEvent]s to the user. */
fun interface UnblockNotifier {
    fun announce(event: UnblockEvent)
}

/**
 * Housekeeping only: deletes entries whose removal took effect, flips settings
 * whose switch-off took effect and posts a notice for each. Blocking itself
 * never waits for this (lazy expiry). Safe to run any number of times.
 */
class ExpirySweeper(
    private val blockList: BlockListRepository,
    private val settings: SettingsRepository,
    private val clock: Clock,
    private val notifier: UnblockNotifier,
) {
    private val mutex = Mutex()

    suspend fun sweep(): List<UnblockEvent> =
        mutex.withLock {
            val now = clock.now()
            val entries = blockList.sweep(now)
            val changedSettings = settings.sweep(now)
            val events =
                entries.domains.map { UnblockEvent.SiteUnblocked(it) } +
                    entries.appLabels.map { UnblockEvent.AppUnblocked(it) } +
                    changedSettings.map { setting ->
                        when (setting) {
                            DelayedSetting.BLOCKING -> UnblockEvent.BlockingPaused
                            DelayedSetting.BLOCK_UNSUPPORTED_BROWSERS -> UnblockEvent.UnsupportedBrowsersAllowed
                        }
                    }
            events.forEach(notifier::announce)
            events
        }
}
