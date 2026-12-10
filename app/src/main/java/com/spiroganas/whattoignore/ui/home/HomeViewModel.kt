package com.spiroganas.whattoignore.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.spiroganas.whattoignore.core.DelayPolicy
import com.spiroganas.whattoignore.core.DelayedToggle
import com.spiroganas.whattoignore.core.DomainError
import com.spiroganas.whattoignore.core.HoursMinutes
import com.spiroganas.whattoignore.core.ListRule
import com.spiroganas.whattoignore.data.AddSiteResult
import com.spiroganas.whattoignore.data.BlockListRepository
import com.spiroganas.whattoignore.data.SettingsRepository
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SiteRow(
    val domain: String,
    /** Time left before the site is unblocked, or null when not pending removal. */
    val pending: HoursMinutes?,
)

data class AppRow(
    val packageName: String,
    val label: String,
    val installed: Boolean,
    val pending: HoursMinutes?,
)

sealed interface StatusBanner {
    data object Active : StatusBanner

    data object Paused : StatusBanner

    /** Blocking is on but the accessibility service is off, so nothing is actually blocked. */
    data object ServiceOff : StatusBanner

    data class PausePending(
        val remaining: HoursMinutes,
    ) : StatusBanner
}

sealed interface AddWebsiteError {
    data class Invalid(
        val error: DomainError,
    ) : AddWebsiteError

    data class AlreadyListed(
        val domain: String,
    ) : AddWebsiteError
}

data class AddDialogState(
    val visible: Boolean = false,
    val error: AddWebsiteError? = null,
)

data class HomeUiState(
    val loaded: Boolean = false,
    val banner: StatusBanner = StatusBanner.Active,
    val sites: List<SiteRow> = emptyList(),
    val apps: List<AppRow> = emptyList(),
    val addDialog: AddDialogState = AddDialogState(),
)

/** One-off messages shown in a snackbar. */
sealed interface HomeMessage {
    data class SiteAdded(
        val domain: String,
    ) : HomeMessage

    data class RemovalCancelled(
        val name: String,
    ) : HomeMessage
}

class HomeViewModel(
    private val blockList: BlockListRepository,
    settings: SettingsRepository,
    isInstalled: (String) -> Boolean,
    now: Flow<Long>,
    serviceEnabled: Flow<Boolean> = flowOf(true),
) : ViewModel() {
    private val addDialog = MutableStateFlow(AddDialogState())
    private val messageChannel = Channel<HomeMessage>(Channel.BUFFERED)
    val messages: Flow<HomeMessage> = messageChannel.receiveAsFlow()

    private val appsWithInstallState =
        blockList.apps.map { apps -> apps.map { it.toRule() to isInstalled(it.packageName) } }

    private val settingsWithService = combine(settings.settings, serviceEnabled) { stored, on -> stored to on }

    val uiState: StateFlow<HomeUiState> =
        combine(blockList.sites, appsWithInstallState, settingsWithService, now, addDialog) {
            sites,
            apps,
            (stored, serviceOn),
            time,
            dialog,
            ->
            HomeUiState(
                loaded = true,
                banner = banner(stored.blocking, serviceOn, time),
                sites =
                    sites
                        .map { it.toRule() }
                        .filter { it.isInForceAt(time) }
                        .map { SiteRow(it.key, pendingTime(it, time)) },
                apps =
                    apps
                        .filter { (rule, _) -> rule.isInForceAt(time) }
                        .map { (rule, installed) -> AppRow(rule.key, rule.label, installed, pendingTime(rule, time)) },
                addDialog = dialog,
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), HomeUiState())

    fun showAddDialog() {
        addDialog.value = AddDialogState(visible = true)
    }

    fun dismissAddDialog() {
        addDialog.value = AddDialogState()
    }

    /** Clears an error once the user edits the input again. */
    fun clearAddError() {
        addDialog.update { it.copy(error = null) }
    }

    fun addSite(input: String) {
        viewModelScope.launch {
            when (val result = blockList.addSite(input)) {
                is AddSiteResult.Added -> {
                    addDialog.value = AddDialogState()
                    messageChannel.send(HomeMessage.SiteAdded(result.domain))
                }

                is AddSiteResult.RemovalCancelled -> {
                    addDialog.value = AddDialogState()
                    messageChannel.send(HomeMessage.RemovalCancelled(result.domain))
                }

                is AddSiteResult.AlreadyListed -> {
                    addDialog.update { it.copy(error = AddWebsiteError.AlreadyListed(result.domain)) }
                }

                is AddSiteResult.Invalid -> {
                    addDialog.update { it.copy(error = AddWebsiteError.Invalid(result.error)) }
                }
            }
        }
    }

    fun requestSiteRemoval(domain: String) {
        viewModelScope.launch { blockList.requestSiteRemoval(domain) }
    }

    fun cancelSiteRemoval(domain: String) {
        viewModelScope.launch {
            if (blockList.cancelSiteRemoval(domain)) messageChannel.send(HomeMessage.RemovalCancelled(domain))
        }
    }

    fun requestAppRemoval(packageName: String) {
        viewModelScope.launch { blockList.requestAppRemoval(packageName) }
    }

    fun cancelAppRemoval(
        packageName: String,
        label: String,
    ) {
        viewModelScope.launch {
            if (blockList.cancelAppRemoval(packageName)) messageChannel.send(HomeMessage.RemovalCancelled(label))
        }
    }

    private fun banner(
        blocking: DelayedToggle,
        serviceOn: Boolean,
        now: Long,
    ): StatusBanner =
        when {
            !blocking.isOnAt(now) -> StatusBanner.Paused
            !serviceOn -> StatusBanner.ServiceOff
            blocking.isPendingOffAt(now) -> StatusBanner.PausePending(remaining(now, blocking.offEffectiveAt))
            else -> StatusBanner.Active
        }

    private fun pendingTime(
        rule: ListRule,
        now: Long,
    ): HoursMinutes? = rule.removalEffectiveAt?.takeIf { rule.isPendingRemovalAt(now) }?.let { remaining(now, it) }

    private fun remaining(
        now: Long,
        effectiveAt: Long?,
    ): HoursMinutes = HoursMinutes.roundedUp(DelayPolicy.remaining(now, effectiveAt ?: now))

    private companion object {
        const val STOP_TIMEOUT_MILLIS = 5_000L
    }
}
