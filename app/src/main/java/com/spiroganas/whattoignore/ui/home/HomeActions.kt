package com.spiroganas.whattoignore.ui.home

/** Callbacks of [HomeScreen]. */
data class HomeActions(
    val onAddWebsite: () -> Unit = {},
    val onAddApps: () -> Unit = {},
    val onOpenSettings: () -> Unit = {},
    val onFixAccessibility: () -> Unit = {},
    val onRemoveSite: (String) -> Unit = {},
    val onCancelSiteRemoval: (String) -> Unit = {},
    val onRemoveApp: (String) -> Unit = {},
    val onCancelAppRemoval: (String, String) -> Unit = { _, _ -> },
    val onAddInputChanged: () -> Unit = {},
    val onSubmitWebsite: (String) -> Unit = {},
    val onDismissAddWebsite: () -> Unit = {},
)
