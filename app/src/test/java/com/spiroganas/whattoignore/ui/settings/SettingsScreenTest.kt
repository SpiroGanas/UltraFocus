package com.spiroganas.whattoignore.ui.settings

import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.spiroganas.whattoignore.core.HoursMinutes
import com.spiroganas.whattoignore.data.DelayedSetting
import com.spiroganas.whattoignore.ui.theme.WhatToIgnoreTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SettingsScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private val calls = mutableListOf<String>()
    private val actions =
        SettingsActions(
            onSetEnabled = { setting, enabled -> calls += "$setting=$enabled" },
            onCancelPending = { calls += "cancel:$it" },
            onRequestNotifications = { calls += "notifications" },
            onOpenAccessibility = { calls += "accessibility" },
            onOpenDebug = { calls += "debug" },
        )

    private fun show(
        state: SettingsUiState,
        notificationsAllowed: Boolean = false,
        accessibilityEnabled: Boolean = true,
    ) = compose.setContent {
        WhatToIgnoreTheme { SettingsScreen(state, notificationsAllowed, accessibilityEnabled, "0.1.0", actions) }
    }

    @Test
    fun turningBlockingOffNeedsConfirmation() {
        show(SettingsUiState())
        compose.onAllNodes(isToggleable())[0].performClick()
        compose.onNodeWithText("Pause blocking?").assertExists()
        compose.onNodeWithText("Keep on").performClick()
        assertEquals(emptyList<String>(), calls)
        compose.onAllNodes(isToggleable())[0].performClick()
        compose.onNodeWithText("Start 2-hour countdown").performClick()
        assertEquals(listOf("${DelayedSetting.BLOCKING}=false"), calls)
    }

    @Test
    fun turningOnIsImmediate() {
        show(SettingsUiState(blockUnsupportedBrowsers = ToggleUi(on = false)))
        compose.onAllNodes(isToggleable())[1].performClick()
        assertEquals(listOf("${DelayedSetting.BLOCK_UNSUPPORTED_BROWSERS}=true"), calls)
    }

    @Test
    fun pendingSwitchShowsCountdownAndCancel() {
        show(SettingsUiState(blocking = ToggleUi(on = true, pendingOff = HoursMinutes(1, 5))))
        compose.onNodeWithText("Turns off in 1 h 5 m").assertExists()
        compose.onNodeWithText("Cancel").performClick()
        assertEquals(listOf("cancel:${DelayedSetting.BLOCKING}"), calls)
    }

    @Test
    fun offSwitchShowsOffLabel() {
        show(SettingsUiState(blockUnsupportedBrowsers = ToggleUi(on = false)))
        compose.onNodeWithText("Off — other browsers are allowed").assertExists()
    }

    @Test
    fun browsersNotificationsAboutAndDebug() {
        show(SettingsUiState(unsupportedBrowsers = listOf("Odd Browser")))
        compose.onNodeWithText("Odd Browser").performScrollTo().assertExists()
        compose.onNodeWithText("Allow").performScrollTo().performClick()
        compose.onNodeWithText("0.1.0").performScrollTo().assertExists()
        compose.onNodeWithText("Would this be blocked?").performScrollTo().assertExists()
        assertEquals(listOf("notifications"), calls)
    }

    @Test
    fun accessibilityServiceStatusAndShortcut() {
        show(SettingsUiState(), accessibilityEnabled = false)
        compose.onNodeWithText("Off. Nothing is blocked until you turn it on.").performScrollTo().assertExists()
        compose.onAllNodesWithText("Open")[0].performScrollTo().performClick()
        assertEquals(listOf("accessibility"), calls)
    }

    @Test
    fun accessibilityServiceOn() {
        show(SettingsUiState(), accessibilityEnabled = true)
        compose.onNodeWithText("On. Listed websites and apps are blocked.").performScrollTo().assertExists()
    }

    @Test
    fun notificationsAllowedHidesButton() {
        show(SettingsUiState(), notificationsAllowed = true)
        compose.onNodeWithText("Allow").assertDoesNotExist()
    }
}
