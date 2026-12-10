package com.spiroganas.whattoignore.ui.block

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.spiroganas.whattoignore.core.HoursMinutes
import com.spiroganas.whattoignore.engine.BlockPageInfo
import com.spiroganas.whattoignore.engine.BlockReason
import com.spiroganas.whattoignore.ui.theme.WhatToIgnoreTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class BlockScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private var wentHome = 0

    private fun show(
        info: BlockPageInfo,
        remaining: HoursMinutes? = null,
    ) = compose.setContent {
        WhatToIgnoreTheme {
            BlockScreen(info, remaining, listOf("Chrome", "Firefox"), onGoHome = { wentHome++ })
        }
    }

    @Test
    fun siteBlockShowsNameReasonAndCountdown() {
        show(BlockPageInfo("old.reddit.com", BlockReason.LISTED_SITE, 1L), HoursMinutes(1, 42))
        compose.onNodeWithText("Blocked by WhatToIgnore").assertExists()
        compose.onNodeWithText("old.reddit.com").assertExists()
        compose.onNodeWithText("This website is on your block list.").assertExists()
        compose.onNodeWithText("Unblocks in 1 h 42 m").assertExists()
        compose.onNodeWithText("Go to home screen").performClick()
        assertEquals(1, wentHome)
    }

    @Test
    fun appBlockWithoutPendingChange() {
        show(BlockPageInfo("Game", BlockReason.LISTED_APP, null))
        compose.onNodeWithText("This app is on your block list.").assertExists()
        compose.onNodeWithText("Unblocks in", substring = true).assertDoesNotExist()
    }

    @Test
    fun unsupportedBrowserListsTheSupportedOnes() {
        show(BlockPageInfo("Odd Browser", BlockReason.UNSUPPORTED_BROWSER, null))
        compose.onNodeWithText("Use one of these instead: Chrome, Firefox.", substring = true).assertExists()
    }
}
