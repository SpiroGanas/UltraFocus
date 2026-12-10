package com.spiroganas.whattoignore.ui.settings

import com.spiroganas.whattoignore.data.DelayedSetting

/** Callbacks of [SettingsScreen]. */
data class SettingsActions(
    val onSetEnabled: (DelayedSetting, Boolean) -> Unit = { _, _ -> },
    val onCancelPending: (DelayedSetting) -> Unit = {},
    val onRequestNotifications: () -> Unit = {},
    val onOpenAccessibility: () -> Unit = {},
    val onOpenSource: () -> Unit = {},
    val onOpenDebug: (() -> Unit)? = null,
    val onBack: () -> Unit = {},
)
