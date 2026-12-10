package com.spiroganas.whattoignore.ui.onboarding

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.spiroganas.whattoignore.ui.theme.WhatToIgnoreTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class OnboardingScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private val calls = mutableListOf<String>()
    private val actions =
        OnboardingActions(
            onContinue = { calls += "continue" },
            onAgree = { calls += "agree" },
            onNotNow = { calls += "notNow" },
            onAllowNotifications = { calls += "allow" },
            onFinish = { calls += "finish" },
        )

    private fun show(
        step: OnboardingStep,
        serviceEnabled: Boolean = false,
        notificationsAllowed: Boolean = false,
        agreed: Boolean = false,
    ) = compose.setContent {
        WhatToIgnoreTheme { OnboardingScreen(step, serviceEnabled, notificationsAllowed, agreed, actions) }
    }

    @Test
    fun howItWorksExplainsTheDelayAndHonorSystem() {
        show(OnboardingStep.HOW_IT_WORKS)
        compose.onNodeWithText("Welcome to WhatToIgnore").assertExists()
        compose.onNodeWithText("2 hours later", substring = true).assertExists()
        compose.onNodeWithText("honor system", substring = true).assertExists()
        compose.onNodeWithText("Continue").performScrollTo().performClick()
        assertEquals(listOf("continue"), calls)
    }

    @Test
    fun disclosureSaysWhatIsReadAndAsksForConsent() {
        show(OnboardingStep.ACCESSIBILITY)
        compose.onNodeWithText("Accessibility permission").assertExists()
        compose.onNodeWithText("address shown in a supported browser", substring = true).assertExists()
        compose.onNodeWithText("nothing is ever sent anywhere", substring = true).assertExists()
        compose.onNodeWithText("Is the switch greyed out?", substring = true).assertDoesNotExist()
        compose.onNodeWithText("Agree").performScrollTo().performClick()
        compose.onNodeWithText("Not now").performScrollTo().performClick()
        assertEquals(listOf("agree", "notNow"), calls)
    }

    @Test
    fun afterAgreeingTheRestrictedSettingsHelpIsShown() {
        show(OnboardingStep.ACCESSIBILITY, agreed = true)
        compose.onNodeWithText("Allow restricted settings", substring = true).performScrollTo().assertExists()
    }

    @Test
    fun serviceAlreadyOnOnlyNeedsContinue() {
        show(OnboardingStep.ACCESSIBILITY, serviceEnabled = true)
        compose.onNodeWithText("The accessibility service is on. Blocking is ready.").assertExists()
        compose.onNodeWithText("Agree").assertDoesNotExist()
        compose.onNodeWithText("Continue").performClick()
        assertEquals(listOf("continue"), calls)
    }

    @Test
    fun notificationsCanBeAllowedOrSkipped() {
        show(OnboardingStep.NOTIFICATIONS)
        compose.onNodeWithText("Allow notifications").performScrollTo().performClick()
        compose.onNodeWithText("Skip").performScrollTo().performClick()
        assertEquals(listOf("allow", "finish"), calls)
    }

    @Test
    fun notificationsAlreadyAllowedOnlyNeedsFinish() {
        show(OnboardingStep.NOTIFICATIONS, notificationsAllowed = true)
        compose.onNodeWithText("Skip").assertDoesNotExist()
        compose.onNodeWithText("Finish").performScrollTo().performClick()
        assertEquals(listOf("finish"), calls)
    }

    @Test
    fun standaloneDisclosure() {
        compose.setContent {
            WhatToIgnoreTheme {
                AccessibilityDisclosureScreen(agreed = false, onAgree = { calls += "agree" }, onNotNow = {
                    calls += "notNow"
                })
            }
        }
        compose.onNodeWithText("Not now").performScrollTo().performClick()
        assertEquals(listOf("notNow"), calls)
    }
}
