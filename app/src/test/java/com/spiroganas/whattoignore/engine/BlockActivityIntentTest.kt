package com.spiroganas.whattoignore.engine

import android.content.Context
import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class BlockActivityIntentTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()

    @Test
    fun `block page details survive the intent`() {
        val info = BlockPageInfo("reddit.com", BlockReason.LISTED_SITE, 1_234L)
        val intent = BlockActivity.intent(context, info)
        assertEquals(info, BlockActivity.readInfo(intent))
        assertTrue(intent.flags and Intent.FLAG_ACTIVITY_NEW_TASK != 0)
        assertTrue(intent.flags and Intent.FLAG_ACTIVITY_CLEAR_TASK != 0)
    }

    @Test
    fun `missing unblock time stays missing`() {
        val info = BlockPageInfo("Game", BlockReason.LISTED_APP, null)
        assertEquals(info, BlockActivity.readInfo(BlockActivity.intent(context, info)))
    }
}
