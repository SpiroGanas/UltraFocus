package com.spiroganas.whattoignore.engine

import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.UiObject2
import androidx.test.uiautomator.Until
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertNotNull
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.util.regex.Pattern

/**
 * End to end in real browsers that are installed on the device (Chrome on the
 * CI emulator image; Firefox when present). Each test is skipped when its
 * browser is missing.
 */
@RunWith(AndroidJUnit4::class)
class BrowserBlockingTest {
    @get:Rule
    val service = BlockingServiceRule()

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val device get() = service.device

    @After
    fun tearDown() {
        removeAfterDelay { blockList.requestSiteRemoval(LISTED) }
    }

    @Test
    fun chrome() = runBrowserScenario(CHROME, urlBarId = "url_bar", prepare = ::prepareChrome)

    @Test
    fun firefox() = runBrowserScenario(FIREFOX, urlBarId = "mozac_browser_toolbar_url_view", prepare = {})

    private fun runBrowserScenario(
        browser: String,
        urlBarId: String,
        prepare: () -> Unit,
    ) {
        assumeTrue("$browser is not installed", isInstalled(browser))
        prepare()
        runBlocking { container.blockList.addSite(LISTED) }
        waitUntil(5_000L, "The rule snapshot did not pick up the new site") {
            LISTED in
                container.ruleSnapshots.snapshot.value
                    .sitesInForce(container.clock.now())
        }

        // An unlisted site is never blocked.
        open(browser, "https://$UNLISTED/")
        val urlBar = settle(browser, urlBarId)
        service.assertNoBlockPage("unlisted site in $browser")

        // Typing a listed site does not block until navigation.
        urlBar.click()
        val editor =
            device.wait(Until.findObject(By.pkg(browser).focused(true).clazz(Pattern.compile(".*EditText"))), 5_000L)
        assertNotNull("No focused address bar in $browser\n${service.hierarchy()}", editor)
        editor.text = LISTED
        service.assertNoBlockPage("typing in $browser")
        device.pressEnter()
        service.assertBlockPageShown("listed site in $browser")
        device.findObject(By.text("Go to home screen")).click()

        // Back in the browser, it is usable: the blocked page was left before the block page covered it.
        val launch = checkNotNull(context.packageManager.getLaunchIntentForPackage(browser))
        context.startActivity(launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        device.wait(Until.hasObject(By.pkg(browser).depth(0)), 10_000L)
        service.assertNoBlockPage("returning to $browser")
    }

    private fun open(
        browser: String,
        url: String,
    ) {
        context.startActivity(
            Intent(Intent.ACTION_VIEW, Uri.parse(url))
                .setPackage(browser)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
    }

    /** Clicks through first-run screens and permission prompts until the address bar shows. */
    private fun settle(
        browser: String,
        urlBarId: String,
    ): UiObject2 {
        val deadline = System.currentTimeMillis() + SETTLE_MILLIS
        while (System.currentTimeMillis() < deadline) {
            val dismiss = device.findObject(By.text(DISMISS_BUTTONS).clickable(true))
            if (dismiss != null) {
                dismiss.click()
                Thread.sleep(1_000L)
                continue
            }
            device.findObject(By.res(browser, urlBarId))?.let { return it }
            Thread.sleep(500L)
        }
        throw AssertionError("The address bar of $browser never appeared\n${service.hierarchy()}")
    }

    /** Skips Chrome's first-run experience (the emulator image is debuggable). */
    private fun prepareChrome() {
        shell("am set-debug-app --persistent $CHROME")
        writeDeviceFile(
            "/data/local/tmp/chrome-command-line",
            "chrome --disable-fre --no-default-browser-check --no-first-run\n",
        )
        shell("am force-stop $CHROME")
    }

    private fun isInstalled(packageName: String): Boolean =
        try {
            context.packageManager.getPackageInfo(packageName, PackageManager.PackageInfoFlags.of(0L))
            true
        } catch (ignored: PackageManager.NameNotFoundException) {
            false
        }

    private companion object {
        const val CHROME = "com.android.chrome"
        const val FIREFOX = "org.mozilla.firefox"
        const val LISTED = "example.com"
        const val UNLISTED = "example.org"
        const val SETTLE_MILLIS = 45_000L
        val DISMISS_BUTTONS: Pattern =
            Pattern.compile(
                "(?i)(accept & continue|accept and continue|use without an account|no thanks|no, thanks|" +
                    "not now|skip|got it|don.t allow|continue as guest|dismiss)",
            )
    }
}
