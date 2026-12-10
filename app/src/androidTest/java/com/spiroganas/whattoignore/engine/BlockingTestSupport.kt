package com.spiroganas.whattoignore.engine

import android.app.UiAutomation
import android.os.ParcelFileDescriptor
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.BySelector
import androidx.test.uiautomator.Configurator
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.Until
import com.spiroganas.whattoignore.AppContainer
import com.spiroganas.whattoignore.WhatToIgnoreApp
import com.spiroganas.whattoignore.core.DelayPolicy
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.rules.ExternalResource
import java.io.ByteArrayOutputStream

/** The block page's title, as UI Automator sees it. */
val blockPageTitle: BySelector = By.text("Blocked by WhatToIgnore")

val container: AppContainer
    get() =
        (InstrumentationRegistry.getInstrumentation().targetContext.applicationContext as WhatToIgnoreApp).container

private fun automation(): UiAutomation =
    InstrumentationRegistry
        .getInstrumentation()
        .getUiAutomation(UiAutomation.FLAG_DONT_SUPPRESS_ACCESSIBILITY_SERVICES)

/** Runs [command] as the shell user and returns its output. Arguments are split on spaces; there is no shell syntax. */
fun shell(command: String): String =
    ParcelFileDescriptor.AutoCloseInputStream(automation().executeShellCommand(command)).use {
        it.readBytes().decodeToString()
    }

/** Writes [content] to [path] as the shell user. */
fun writeDeviceFile(
    path: String,
    content: String,
) {
    val (output, input) = automation().executeShellCommandRw("tee $path")
    ParcelFileDescriptor.AutoCloseOutputStream(input).use { it.write(content.toByteArray()) }
    ParcelFileDescriptor.AutoCloseInputStream(output).use { it.readBytes() }
}

fun waitUntil(
    timeoutMillis: Long,
    message: String,
    condition: () -> Boolean,
) {
    val deadline = System.currentTimeMillis() + timeoutMillis
    while (!condition()) {
        if (System.currentTimeMillis() > deadline) fail(message)
        Thread.sleep(POLL_MILLIS)
    }
}

/**
 * Turns the blocking service on for the test and back off afterwards. UI
 * Automator is told not to suppress other accessibility services, which it
 * otherwise does while it is connected.
 */
class BlockingServiceRule : ExternalResource() {
    lateinit var device: UiDevice
        private set

    private var previous: String = ""

    override fun before() {
        Configurator.getInstance().setUiAutomationFlags(UiAutomation.FLAG_DONT_SUPPRESS_ACCESSIBILITY_SERVICES)
        device = UiDevice.getInstance(InstrumentationRegistry.getInstrumentation())
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val component = "${context.packageName}/${BlockerAccessibilityService::class.java.name}"
        previous = shell("settings get secure enabled_accessibility_services").trim()
        shell("settings put secure enabled_accessibility_services $component")
        shell("settings put secure accessibility_enabled 1")
        waitUntil(SERVICE_TIMEOUT_MILLIS, "The accessibility service did not connect") {
            BlockerAccessibilityService.isConnected.value
        }
        device.pressHome()
    }

    override fun after() {
        if (previous.isEmpty() || previous == "null") {
            shell("settings delete secure enabled_accessibility_services")
        } else {
            shell("settings put secure enabled_accessibility_services $previous")
        }
        device.pressHome()
    }

    fun assertBlockPageShown(context: String) {
        assertTrue(
            "Block page not shown: $context\n${hierarchy()}",
            device.wait(Until.hasObject(blockPageTitle), BLOCK_TIMEOUT_MILLIS),
        )
    }

    fun assertNoBlockPage(context: String) {
        val appeared = device.wait(Until.hasObject(blockPageTitle), QUIET_MILLIS)
        assertTrue("Unexpected block page: $context", appeared != true)
    }

    /** The packages of the windows on screen, then the start of the view hierarchy, for failure messages. */
    fun hierarchy(): String {
        val windows =
            automation().windows.joinToString { "${it.root?.packageName} (type ${it.type}, layer ${it.layer})" }
        val out = ByteArrayOutputStream()
        device.dumpWindowHierarchy(out)
        return "Windows: $windows\nService connected: ${BlockerAccessibilityService.isConnected.value}\n" +
            out.toString().take(MAX_DUMP_CHARS)
    }

    companion object {
        const val SERVICE_TIMEOUT_MILLIS = 15_000L
        const val BLOCK_TIMEOUT_MILLIS = 10_000L
        const val QUIET_MILLIS = 3_000L
        const val MAX_DUMP_CHARS = 6_000
    }
}

/**
 * Removes list entries the honest way: requests removal, then moves the debug
 * clock past the 2-hour mark, sweeps and puts the clock back.
 */
fun removeAfterDelay(request: suspend AppContainer.() -> Unit) {
    val clock = checkNotNull(container.debugClock) { "Instrumented tests need a debug build" }
    runBlocking {
        container.request()
        clock.offsetMillis += DelayPolicy.LOOSEN_DELAY.inWholeMilliseconds + 1_000L
        container.expirySweeper.sweep()
        clock.offsetMillis = 0L
    }
}

private const val POLL_MILLIS = 100L
