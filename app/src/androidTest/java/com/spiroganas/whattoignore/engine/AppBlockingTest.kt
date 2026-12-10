package com.spiroganas.whattoignore.engine

import android.content.Intent
import android.provider.Settings
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Until
import com.spiroganas.whattoignore.core.DelayPolicy
import com.spiroganas.whattoignore.data.AppChoice
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** End to end on a device: a listed app (the system Settings app) is blocked until its removal takes effect. */
@RunWith(AndroidJUnit4::class)
class AppBlockingTest {
    @get:Rule
    val service = BlockingServiceRule()

    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    @After
    fun tearDown() {
        removeAfterDelay { blockList.requestAppRemoval(TARGET) }
    }

    private fun openTarget() {
        context.startActivity(
            Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK),
        )
    }

    @Test
    fun listedAppIsBlockedUntilItsRemovalTakesEffect() {
        runBlocking { container.blockList.addApps(listOf(AppChoice(TARGET, "Settings"))) }
        waitUntil(5_000L, "The rule snapshot did not pick up the new app") {
            container.ruleSnapshots.snapshot.value
                .appInForce(TARGET, container.clock.now()) != null
        }

        openTarget()
        service.assertBlockPageShown("listed app")
        assertTrue(service.device.hasObject(By.text("This app is on your block list.")))
        service.device.findObject(By.text("Go to home screen")).click()
        assertTrue(service.device.wait(Until.gone(blockPageTitle), 5_000L))

        // Removal is requested; nothing changes until the 2-hour mark.
        runBlocking { container.blockList.requestAppRemoval(TARGET) }
        openTarget()
        service.assertBlockPageShown("pending removal")
        service.device.findObject(By.text("Go to home screen")).click()

        // At the 2-hour mark the app stops being blocked without anything restarting.
        val clock = checkNotNull(container.debugClock)
        clock.offsetMillis = DelayPolicy.LOOSEN_DELAY.inWholeMilliseconds + 1_000L
        try {
            openTarget()
            assertTrue(
                "Settings did not open after removal took effect\n${service.hierarchy()}",
                service.device.wait(Until.hasObject(By.pkg(TARGET).depth(0)), 10_000L),
            )
            service.assertNoBlockPage("removal took effect")
        } finally {
            clock.offsetMillis = 0L
        }
    }

    private companion object {
        const val TARGET = "com.android.settings"
    }
}
