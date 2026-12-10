package com.spiroganas.whattoignore.ui

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.core.net.toUri
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.spiroganas.whattoignore.AppContainer
import com.spiroganas.whattoignore.BuildConfig
import com.spiroganas.whattoignore.R
import com.spiroganas.whattoignore.system.AndroidUnblockNotifier
import com.spiroganas.whattoignore.ui.common.AppIcon
import com.spiroganas.whattoignore.ui.common.tickerFlow
import com.spiroganas.whattoignore.ui.debug.DebugScreen
import com.spiroganas.whattoignore.ui.debug.DebugViewModel
import com.spiroganas.whattoignore.ui.home.HomeActions
import com.spiroganas.whattoignore.ui.home.HomeMessage
import com.spiroganas.whattoignore.ui.home.HomeScreen
import com.spiroganas.whattoignore.ui.home.HomeViewModel
import com.spiroganas.whattoignore.ui.onboarding.AccessibilityDisclosureScreen
import com.spiroganas.whattoignore.ui.onboarding.OnboardingActions
import com.spiroganas.whattoignore.ui.onboarding.OnboardingScreen
import com.spiroganas.whattoignore.ui.onboarding.OnboardingStep
import com.spiroganas.whattoignore.ui.picker.AppPickerScreen
import com.spiroganas.whattoignore.ui.picker.AppPickerViewModel
import com.spiroganas.whattoignore.ui.settings.SettingsActions
import com.spiroganas.whattoignore.ui.settings.SettingsScreen
import com.spiroganas.whattoignore.ui.settings.SettingsViewModel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

private object Routes {
    const val ONBOARDING = "onboarding"
    const val ACCESSIBILITY = "accessibility"
    const val HOME = "home"
    const val PICKER = "picker"
    const val SETTINGS = "settings"
    const val DEBUG = "debug"
}

@Composable
fun WhatToIgnoreNavHost(
    container: AppContainer,
    navController: NavHostController = rememberNavController(),
) {
    // Onboarding is the start destination until it has been completed once.
    val startDestination by produceState<String?>(null) {
        val done =
            container.settings.settings
                .first()
                .onboardingCompleted
        value = if (done) Routes.HOME else Routes.ONBOARDING
    }
    val start = startDestination ?: return
    NavHost(navController = navController, startDestination = start) {
        composable(Routes.ONBOARDING) { OnboardingRoute(container, navController) }
        composable(Routes.ACCESSIBILITY) { AccessibilityRoute(container, navController) }
        composable(Routes.HOME) { HomeRoute(container, navController) }
        composable(Routes.PICKER) { PickerRoute(container, navController) }
        composable(Routes.SETTINGS) { SettingsRoute(container, navController) }
        if (BuildConfig.DEBUG) {
            composable(Routes.DEBUG) { DebugRoute(container, navController) }
        }
    }
}

@Composable
private fun OnboardingRoute(
    container: AppContainer,
    navController: NavHostController,
) {
    val context = LocalContext.current
    var step by rememberSaveable { mutableStateOf(OnboardingStep.HOW_IT_WORKS) }
    var agreed by rememberSaveable { mutableStateOf(false) }
    val serviceEnabled by container.accessibilityStatus.enabled
        .collectAsStateWithLifecycle(container.accessibilityStatus.isEnabled())
    var notificationsAllowed by remember { mutableStateOf(AndroidUnblockNotifier.hasPermission(context)) }
    val finish = {
        // Guards against a double tap navigating twice.
        if (navController.currentDestination?.route == Routes.ONBOARDING) {
            container.appScope.launch { container.settings.setOnboardingCompleted(true) }
            navController.navigate(Routes.HOME) { popUpTo(Routes.ONBOARDING) { inclusive = true } }
        }
    }
    val permissionLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            notificationsAllowed = granted
            finish()
        }
    OnboardingScreen(
        step = step,
        serviceEnabled = serviceEnabled,
        notificationsAllowed = notificationsAllowed,
        agreed = agreed,
        actions =
            OnboardingActions(
                onContinue = { step = nextStep(step) },
                onAgree = {
                    agreed = true
                    container.accessibilityStatus.openSystemSettings(context)
                },
                onNotNow = { step = OnboardingStep.NOTIFICATIONS },
                onAllowNotifications = { permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) },
                onFinish = { finish() },
            ),
    )
}

private fun nextStep(step: OnboardingStep): OnboardingStep =
    OnboardingStep.entries.getOrElse(step.ordinal + 1) { OnboardingStep.NOTIFICATIONS }

/** The disclosure on its own, reached from the home banner or Settings once onboarding is done. */
@Composable
private fun AccessibilityRoute(
    container: AppContainer,
    navController: NavHostController,
) {
    val context = LocalContext.current
    var agreed by rememberSaveable { mutableStateOf(false) }
    val serviceEnabled by container.accessibilityStatus.enabled
        .collectAsStateWithLifecycle(container.accessibilityStatus.isEnabled())
    // Back to where the user came from as soon as the service is on.
    LaunchedEffect(serviceEnabled) { if (serviceEnabled) navController.popBackStack() }
    AccessibilityDisclosureScreen(
        agreed = agreed,
        onAgree = {
            agreed = true
            container.accessibilityStatus.openSystemSettings(context)
        },
        onNotNow = { navController.popBackStack() },
    )
}

@Composable
private fun HomeRoute(
    container: AppContainer,
    navController: NavHostController,
) {
    val viewModel: HomeViewModel =
        viewModel(
            factory =
                viewModelFactory {
                    initializer {
                        HomeViewModel(
                            container.blockList,
                            container.settings,
                            container.installedApps::isInstalled,
                            tickerFlow(container.clock),
                            container.accessibilityStatus.enabled,
                        )
                    }
                },
        )
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val resources = LocalResources.current
    LaunchedEffect(viewModel) {
        viewModel.messages.collect { message ->
            val text =
                when (message) {
                    is HomeMessage.SiteAdded -> {
                        resources.getString(R.string.message_site_added, message.domain)
                    }

                    is HomeMessage.RemovalCancelled -> {
                        resources.getString(R.string.message_removal_cancelled, message.name)
                    }
                }
            snackbarHostState.showSnackbar(text)
        }
    }
    HomeScreen(
        state = state,
        snackbarHostState = snackbarHostState,
        appIcon = { AppIcon(it, container.installedApps) },
        actions =
            HomeActions(
                onAddWebsite = viewModel::showAddDialog,
                onAddApps = { navController.navigate(Routes.PICKER) },
                onOpenSettings = { navController.navigate(Routes.SETTINGS) },
                onFixAccessibility = { navController.navigate(Routes.ACCESSIBILITY) },
                onRemoveSite = viewModel::requestSiteRemoval,
                onCancelSiteRemoval = viewModel::cancelSiteRemoval,
                onRemoveApp = viewModel::requestAppRemoval,
                onCancelAppRemoval = viewModel::cancelAppRemoval,
                onAddInputChanged = viewModel::clearAddError,
                onSubmitWebsite = viewModel::addSite,
                onDismissAddWebsite = viewModel::dismissAddDialog,
            ),
    )
}

@Composable
private fun PickerRoute(
    container: AppContainer,
    navController: NavHostController,
) {
    val viewModel: AppPickerViewModel =
        viewModel(
            factory =
                viewModelFactory {
                    initializer { AppPickerViewModel(container.installedApps, container.blockList, container.clock) }
                },
        )
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    LaunchedEffect(state.done) { if (state.done) navController.popBackStack() }
    AppPickerScreen(
        state = state,
        onQueryChange = viewModel::setQuery,
        onToggle = viewModel::toggle,
        onConfirm = viewModel::confirm,
        onBack = { navController.popBackStack() },
        appIcon = { AppIcon(it, container.installedApps) },
    )
}

@Composable
private fun SettingsRoute(
    container: AppContainer,
    navController: NavHostController,
) {
    val context = LocalContext.current
    val sourceUrl = stringResource(R.string.about_source_url)
    val viewModel: SettingsViewModel =
        viewModel(
            factory =
                viewModelFactory {
                    initializer {
                        SettingsViewModel(
                            container.settings,
                            tickerFlow(container.clock),
                            container.browserDetector::installedBrowsers,
                        )
                    }
                },
        )
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var notificationsAllowed by remember { mutableStateOf(AndroidUnblockNotifier.hasPermission(context)) }
    LifecycleResumeEffect(Unit) {
        notificationsAllowed = AndroidUnblockNotifier.hasPermission(context)
        onPauseOrDispose {}
    }
    val openNotificationSettings = {
        context.startActivity(
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName),
        )
    }
    var askedForPermission by remember { mutableStateOf(false) }
    val permissionLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            notificationsAllowed = granted
            askedForPermission = true
        }
    val accessibilityEnabled by container.accessibilityStatus.enabled
        .collectAsStateWithLifecycle(container.accessibilityStatus.isEnabled())
    SettingsScreen(
        state = state,
        notificationsAllowed = notificationsAllowed,
        accessibilityEnabled = accessibilityEnabled,
        versionName = BuildConfig.VERSION_NAME,
        actions =
            SettingsActions(
                onSetEnabled = viewModel::setEnabled,
                onCancelPending = viewModel::cancelPending,
                onRequestNotifications = {
                    // After one refusal the system may stop showing the prompt, so open the settings page.
                    if (askedForPermission) {
                        openNotificationSettings()
                    } else {
                        permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                },
                onOpenAccessibility = {
                    if (accessibilityEnabled) {
                        container.accessibilityStatus.openSystemSettings(context)
                    } else {
                        navController.navigate(Routes.ACCESSIBILITY)
                    }
                },
                onOpenSource = {
                    try {
                        context.startActivity(
                            Intent(Intent.ACTION_VIEW, sourceUrl.toUri()),
                        )
                    } catch (ignored: ActivityNotFoundException) {
                        // No browser installed; nothing to open.
                    }
                },
                onOpenDebug = if (BuildConfig.DEBUG) ({ navController.navigate(Routes.DEBUG) }) else null,
                onBack = { navController.popBackStack() },
            ),
    )
}

@Composable
private fun DebugRoute(
    container: AppContainer,
    navController: NavHostController,
) {
    val viewModel: DebugViewModel =
        viewModel(
            factory =
                viewModelFactory {
                    initializer {
                        DebugViewModel(
                            container.ruleSnapshots,
                            container.clock,
                            container.debugClock,
                            container.expirySweeper,
                        )
                    }
                },
        )
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    DebugScreen(
        state = state,
        onUrlChange = viewModel::setUrl,
        onCheck = viewModel::check,
        onAdvanceClock = viewModel::advanceClock,
        onResetClock = viewModel::resetClock,
        onBack = { navController.popBackStack() },
    )
}
