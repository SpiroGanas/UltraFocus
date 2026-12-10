package com.spiroganas.whattoignore.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.longPreferencesKey
import com.spiroganas.whattoignore.core.DelayedToggle
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

/** Everything kept in the settings DataStore. */
data class StoredSettings(
    val blocking: DelayedToggle = DelayedToggle.ON,
    val blockUnsupportedBrowsers: DelayedToggle = DelayedToggle.ON,
    val onboardingCompleted: Boolean = false,
)

/** Thin wrapper that maps the Preferences DataStore to [StoredSettings]. */
class SettingsStore(
    private val dataStore: DataStore<Preferences>,
) {
    val settings: Flow<StoredSettings> =
        dataStore.data
            .catch { error -> if (error is IOException) emit(emptyPreferences()) else throw error }
            .map { it.toSettings() }

    /** Atomically reads, transforms and writes the settings; returns the new value. */
    suspend fun update(transform: (StoredSettings) -> StoredSettings): StoredSettings {
        var result = StoredSettings()
        dataStore.edit { prefs ->
            result = transform(prefs.toSettings())
            prefs.write(result)
        }
        return result
    }

    private fun Preferences.toSettings() =
        StoredSettings(
            blocking = DelayedToggle(this[BLOCKING_ENABLED] ?: true, this[BLOCKING_DISABLE_EFFECTIVE_AT]),
            blockUnsupportedBrowsers =
                DelayedToggle(this[BLOCK_UNKNOWN_BROWSERS] ?: true, this[UNKNOWN_BROWSERS_OFF_EFFECTIVE_AT]),
            onboardingCompleted = this[ONBOARDING_COMPLETED] ?: false,
        )

    private fun MutablePreferences.write(settings: StoredSettings) {
        this[BLOCKING_ENABLED] = settings.blocking.on
        setOrRemove(BLOCKING_DISABLE_EFFECTIVE_AT, settings.blocking.offEffectiveAt)
        this[BLOCK_UNKNOWN_BROWSERS] = settings.blockUnsupportedBrowsers.on
        setOrRemove(UNKNOWN_BROWSERS_OFF_EFFECTIVE_AT, settings.blockUnsupportedBrowsers.offEffectiveAt)
        this[ONBOARDING_COMPLETED] = settings.onboardingCompleted
    }

    private fun MutablePreferences.setOrRemove(
        key: Preferences.Key<Long>,
        value: Long?,
    ) {
        if (value == null) remove(key) else this[key] = value
    }

    companion object {
        const val FILE_NAME = "settings"
        val BLOCKING_ENABLED = booleanPreferencesKey("blocking_enabled")
        val BLOCKING_DISABLE_EFFECTIVE_AT = longPreferencesKey("blocking_disable_effective_at")
        val BLOCK_UNKNOWN_BROWSERS = booleanPreferencesKey("block_unknown_browsers")
        val UNKNOWN_BROWSERS_OFF_EFFECTIVE_AT = longPreferencesKey("unknown_browsers_off_effective_at")
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
    }
}
