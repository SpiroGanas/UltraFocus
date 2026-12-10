package com.spiroganas.whattoignore.ui.home

import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.spiroganas.whattoignore.core.HoursMinutes
import com.spiroganas.whattoignore.ui.theme.WhatToIgnoreTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class HomeScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private val calls = mutableListOf<String>()

    private val actions =
        HomeActions(
            onAddWebsite = { calls += "addWebsite" },
            onAddApps = { calls += "addApps" },
            onOpenSettings = { calls += "settings" },
            onFixAccessibility = { calls += "fix" },
            onRemoveSite = { calls += "removeSite:$it" },
            onCancelSiteRemoval = { calls += "cancelSite:$it" },
            onRemoveApp = { calls += "removeApp:$it" },
            onCancelAppRemoval = { pkg, _ -> calls += "cancelApp:$pkg" },
            onSubmitWebsite = { calls += "submit:$it" },
            onDismissAddWebsite = { calls += "dismiss" },
        )

    private val state =
        HomeUiState(
            loaded = true,
            sites = listOf(SiteRow("reddit.com", null), SiteRow("youtube.com", HoursMinutes(1, 42))),
            apps = listOf(AppRow("com.game", "Game", installed = false, pending = null)),
        )

    private fun show(state: HomeUiState) =
        compose.setContent { WhatToIgnoreTheme { HomeScreen(state = state, actions = actions) } }

    @Test
    fun rowsShowStatusAndCountdown() {
        show(state)
        compose.onNodeWithText("Blocking active").assertExists()
        compose.onNodeWithText("reddit.com").assertExists()
        compose.onNodeWithText("Blocked").assertExists()
        compose.onNodeWithText("Unblocks in 1 h 42 m").assertExists()
        compose.onNodeWithText("Cancel").performClick()
        assertEquals(listOf("cancelSite:youtube.com"), calls)
    }

    @Test
    fun removeAsksForConfirmation() {
        show(state)
        compose.onNodeWithContentDescription("Remove reddit.com").performClick()
        val message = "This stays blocked for 2 more hours, then is removed. You can cancel any time before then."
        compose.onNodeWithText(message).assertExists()
        compose.onNodeWithText("Keep blocked").performClick()
        assertEquals(emptyList<String>(), calls)
        compose.onNodeWithContentDescription("Remove reddit.com").performClick()
        compose.onNodeWithText("Remove").performClick()
        assertEquals(listOf("removeSite:reddit.com"), calls)
    }

    @Test
    fun appsTabShowsAppsAndOpensPicker() {
        show(state)
        compose.onNodeWithText("Apps").performClick()
        compose.onNodeWithText("Game").assertExists()
        compose.onNodeWithText("Blocked · Not installed").assertExists()
        compose.onNodeWithContentDescription("Add apps").performClick()
        compose.onNodeWithContentDescription("Remove Game").performClick()
        compose.onNodeWithText("Remove").performClick()
        assertEquals(listOf("addApps", "removeApp:com.game"), calls)
    }

    @Test
    fun emptyStatesAndBanners() {
        show(HomeUiState(loaded = true, banner = StatusBanner.PausePending(HoursMinutes(1, 12))))
        compose.onNodeWithText("Pause pending — 1 h 12 m").assertExists()
        compose.onNodeWithText("No websites are blocked yet.\nTap + to add one.").assertExists()
        compose.onNodeWithContentDescription("Add website").performClick()
        compose.onNodeWithContentDescription("Settings").performClick()
        assertEquals(listOf("addWebsite", "settings"), calls)
    }

    @Test
    fun addDialogValidatesAndSubmits() {
        show(state.copy(addDialog = AddDialogState(visible = true)))
        compose.onNodeWithText("Add").assertIsNotEnabled()
        compose.onNodeWithText("Website").performTextInput("reddit")
        compose.onNodeWithText("Enter a full name such as example.com").assertExists()
        compose.onNodeWithText("Website").performTextInput(".com/r/all")
        compose.onNodeWithText("Blocks reddit.com and all its subdomains").assertExists()
        compose.onNodeWithText("Add").performClick()
        assertEquals(listOf("submit:reddit.com/r/all"), calls)
    }

    @Test
    fun addDialogShowsDuplicateError() {
        val error = AddWebsiteError.AlreadyListed("reddit.com")
        show(HomeUiState(loaded = true, addDialog = AddDialogState(visible = true, error = error)))
        compose.onNodeWithText("reddit.com is already blocked").assertExists()
        compose.onNodeWithText("Cancel").performClick()
        assertEquals(listOf("dismiss"), calls)
    }

    @Test
    fun serviceOffBannerOpensTheFix() {
        show(HomeUiState(loaded = true, banner = StatusBanner.ServiceOff))
        compose.onNodeWithText("Accessibility service is off — tap to fix").performClick()
        assertEquals(listOf("fix"), calls)
    }
}
