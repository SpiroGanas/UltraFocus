package com.spiroganas.whattoignore.data

import com.spiroganas.whattoignore.core.Clock
import com.spiroganas.whattoignore.core.DelayedToggle
import kotlinx.coroutines.flow.Flow

/** The settings whose loosening is delayed. */
enum class DelayedSetting {
    /** The master switch. Off means blocking is paused. */
    BLOCKING,

    /** "Block unsupported browsers". */
    BLOCK_UNSUPPORTED_BROWSERS,
}

/**
 * Applies the 2-hour rule to settings: STRICT → PENDING_LOOSEN → LOOSE, with
 * cancel back to STRICT and turning on from LOOSE immediately.
 */
class SettingsRepository(
    private val store: SettingsStore,
    private val clock: Clock,
) {
    val settings: Flow<StoredSettings> = store.settings

    /** Turns [setting] on now (the strict direction), cancelling any pending switch-off. */
    suspend fun tighten(setting: DelayedSetting) {
        store.update { it.withToggle(setting, it.toggle(setting).turnOn()) }
    }

    /** Starts the 2-hour countdown to turn [setting] off. Repeating the request does not restart it. */
    suspend fun requestLoosen(setting: DelayedSetting) {
        val now = clock.now()
        store.update { it.withToggle(setting, it.toggle(setting).requestOff(now)) }
    }

    /** Cancels a pending switch-off of [setting]. */
    suspend fun cancelLoosen(setting: DelayedSetting) {
        val now = clock.now()
        store.update { it.withToggle(setting, it.toggle(setting).cancelOff(now)) }
    }

    suspend fun setOnboardingCompleted(completed: Boolean) {
        store.update { it.copy(onboardingCompleted = completed) }
    }

    /** Persists every switch-off whose time has come. Returns the settings that changed. Idempotent. */
    suspend fun sweep(now: Long): List<DelayedSetting> {
        val changed = mutableListOf<DelayedSetting>()
        store.update { current ->
            changed.clear()
            DelayedSetting.entries.fold(current) { settings, setting ->
                val before = settings.toggle(setting)
                val after = before.sweep(now)
                if (after != before) changed += setting
                settings.withToggle(setting, after)
            }
        }
        return changed
    }
}

fun StoredSettings.toggle(setting: DelayedSetting): DelayedToggle =
    when (setting) {
        DelayedSetting.BLOCKING -> blocking
        DelayedSetting.BLOCK_UNSUPPORTED_BROWSERS -> blockUnsupportedBrowsers
    }

private fun StoredSettings.withToggle(
    setting: DelayedSetting,
    toggle: DelayedToggle,
): StoredSettings =
    when (setting) {
        DelayedSetting.BLOCKING -> copy(blocking = toggle)
        DelayedSetting.BLOCK_UNSUPPORTED_BROWSERS -> copy(blockUnsupportedBrowsers = toggle)
    }
