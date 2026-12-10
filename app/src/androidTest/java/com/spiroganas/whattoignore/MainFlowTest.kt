package com.spiroganas.whattoignore

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * End-to-end on a device: onboarding on first run (declining the optional
 * steps), then add a website, request removal, see the countdown, cancel.
 */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class MainFlowTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    private lateinit var scenario: ActivityScenario<MainActivity>

    @Before
    fun setUp() {
        val app = InstrumentationRegistry.getInstrumentation().targetContext.applicationContext as WhatToIgnoreApp
        runBlocking { app.container.settings.setOnboardingCompleted(false) }
        scenario = ActivityScenario.launch(MainActivity::class.java)
    }

    @After
    fun tearDown() = scenario.close()

    @Test
    fun onboardingThenAddRemoveAndCancel() {
        compose.waitUntilAtLeastOneExists(hasText("Welcome to WhatToIgnore"), TIMEOUT)
        compose.onNodeWithText("Continue").performScrollTo().performClick()

        compose.waitUntilAtLeastOneExists(hasText("Accessibility permission"), TIMEOUT)
        compose.clickFirstExisting("Not now", "Continue")

        compose.waitUntilAtLeastOneExists(hasText("Unblock notices"), TIMEOUT)
        compose.clickFirstExisting("Skip", "Finish")

        compose.waitUntilAtLeastOneExists(hasContentDescription("Add website"), TIMEOUT)
        val domain = "flow-${System.currentTimeMillis()}.example.com"
        compose.onNodeWithContentDescription("Add website").performClick()
        compose.onNodeWithText("Website").performTextInput("https://$domain/path")
        compose.onNodeWithText("Blocks $domain and all its subdomains").assertExists()
        compose.onNodeWithText("Add").performClick()
        compose.waitUntilAtLeastOneExists(hasText(domain), TIMEOUT)

        compose.onNodeWithContentDescription("Remove $domain").performClick()
        compose.onNodeWithText("Remove").performClick()
        compose.waitUntilAtLeastOneExists(hasText("Unblocks in 2 h 0 m"), TIMEOUT)

        compose.onNodeWithText("Cancel").performClick()
        compose.waitUntilAtLeastOneExists(hasText("Blocked"), TIMEOUT)

        compose.onNodeWithContentDescription("Remove $domain").assertExists()
    }

    /** Onboarding steps show different buttons depending on what is already granted. */
    private fun ComposeTestRule.clickFirstExisting(vararg labels: String) {
        val label = labels.first { onAllNodes(hasText(it)).fetchSemanticsNodes().isNotEmpty() }
        onNodeWithText(label).performScrollTo().performClick()
    }

    private companion object {
        const val TIMEOUT = 10_000L
    }
}
