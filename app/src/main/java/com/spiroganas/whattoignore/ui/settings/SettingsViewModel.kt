package com.spiroganas.whattoignore.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.spiroganas.whattoignore.core.DelayPolicy
import com.spiroganas.whattoignore.core.DelayedToggle
import com.spiroganas.whattoignore.core.HoursMinutes
import com.spiroganas.whattoignore.data.DelayedSetting
import com.spiroganas.whattoignore.data.SettingsRepository
import com.spiroganas.whattoignore.data.toggle
import com.spiroganas.whattoignore.engine.BrowserRegistry
import com.spiroganas.whattoignore.system.InstalledBrowser
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** A delayed switch as shown on screen. */
data class ToggleUi(
    val on: Boolean = true,
    /** Time until the switch-off takes effect, or null when none is pending. */
    val pendingOff: HoursMinutes? = null,
)

data class SettingsUiState(
    val blocking: ToggleUi = ToggleUi(),
    val blockUnsupportedBrowsers: ToggleUi = ToggleUi(),
    val supportedBrowsers: List<String> = BrowserRegistry.adapters.map { it.name },
    val unsupportedBrowsers: List<String> = emptyList(),
)

class SettingsViewModel(
    private val settings: SettingsRepository,
    now: Flow<Long>,
    browsers: () -> List<InstalledBrowser>,
    ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) : ViewModel() {
    private val unsupported = MutableStateFlow<List<String>>(emptyList())

    val uiState: StateFlow<SettingsUiState> =
        combine(settings.settings, now, unsupported) { stored, time, others ->
            SettingsUiState(
                blocking = stored.toggle(DelayedSetting.BLOCKING).toUi(time),
                blockUnsupportedBrowsers = stored.toggle(DelayedSetting.BLOCK_UNSUPPORTED_BROWSERS).toUi(time),
                unsupportedBrowsers = others,
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), SettingsUiState())

    init {
        viewModelScope.launch {
            unsupported.value = withContext(ioDispatcher) { browsers().filterNot { it.supported }.map { it.label } }
        }
    }

    /** Turning on is immediate; turning off starts the 2-hour countdown. */
    fun setEnabled(
        setting: DelayedSetting,
        enabled: Boolean,
    ) {
        viewModelScope.launch {
            if (enabled) settings.tighten(setting) else settings.requestLoosen(setting)
        }
    }

    fun cancelPending(setting: DelayedSetting) {
        viewModelScope.launch { settings.cancelLoosen(setting) }
    }

    private fun DelayedToggle.toUi(now: Long) =
        ToggleUi(
            on = isOnAt(now),
            pendingOff =
                offEffectiveAt
                    ?.takeIf { isPendingOffAt(now) }
                    ?.let { HoursMinutes.roundedUp(DelayPolicy.remaining(now, it)) },
        )

    private companion object {
        const val STOP_TIMEOUT_MILLIS = 5_000L
    }
}
