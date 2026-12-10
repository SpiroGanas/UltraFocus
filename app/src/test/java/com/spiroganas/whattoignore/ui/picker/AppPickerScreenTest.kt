package com.spiroganas.whattoignore.ui.picker

import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.spiroganas.whattoignore.system.InstalledApp
import com.spiroganas.whattoignore.ui.theme.WhatToIgnoreTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AppPickerScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private val calls = mutableListOf<String>()

    private fun show(state: AppPickerUiState) =
        compose.setContent {
            WhatToIgnoreTheme {
                AppPickerScreen(
                    state = state,
                    onQueryChange = { calls += "query:$it" },
                    onToggle = { calls += "toggle:$it" },
                    onConfirm = { calls += "confirm" },
                    onBack = { calls += "back" },
                )
            }
        }

    @Test
    fun listSearchAndSelect() {
        show(
            AppPickerUiState(
                loading = false,
                apps = listOf(InstalledApp("com.game", "Game"), InstalledApp("com.chat", "Chat")),
                selected = setOf("com.game"),
            ),
        )
        compose.onNodeWithText("Block 1 app").performClick()
        compose.onNodeWithText("Chat").performClick()
        compose.onNodeWithText("Search apps").performTextInput("ga")
        assertEquals(listOf("confirm", "toggle:com.chat", "query:ga"), calls)
    }

    @Test
    fun emptyResultAndDisabledButton() {
        show(AppPickerUiState(loading = false))
        compose.onNodeWithText("No apps found").assertExists()
        compose.onNodeWithText("Block 0 apps").assertIsNotEnabled()
    }
}
