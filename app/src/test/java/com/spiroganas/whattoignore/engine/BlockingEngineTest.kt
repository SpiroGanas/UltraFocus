package com.spiroganas.whattoignore.engine

import com.spiroganas.whattoignore.core.DelayedToggle
import com.spiroganas.whattoignore.core.ListRule
import com.spiroganas.whattoignore.core.RuleSnapshot
import com.spiroganas.whattoignore.testutil.FakeClock
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BlockingEngineTest {
    private class FakeWindow(
        override val packageName: String,
        private val byId: UrlBarReading? = null,
        private val byHeuristic: UrlBarReading? = null,
    ) : VisibleWindow {
        var idLookups = 0

        override fun urlBarById(adapter: BrowserAdapter): UrlBarReading? {
            idLookups++
            return byId
        }

        override fun urlBarByHeuristic(): UrlBarReading? = byHeuristic
    }

    private val clock = FakeClock()
    private var snapshot =
        RuleSnapshot(
            sites = listOf(ListRule("reddit.com")),
            apps = listOf(ListRule("com.game", "Game")),
            blocking = DelayedToggle.ON,
            blockUnsupportedBrowsers = DelayedToggle.ON,
        )
    private val misses = mutableListOf<String>()
    private val engine =
        BlockingEngine(
            clock = clock,
            snapshot = { snapshot },
            categorize = { BrowserRegistry.categorize(it, setOf(CHROME, ODD_BROWSER)) },
            ignoredPackages = { setOf(LAUNCHER) },
            onAdapterMiss = { misses += it },
        )

    private fun check(
        vararg windows: VisibleWindow,
        uptime: Long = 0L,
    ) = engine.check(windows.toList(), uptime)

    private fun blocked(outcome: CheckOutcome): BlockCommand = (outcome as CheckOutcome.Block).command

    private fun chrome(
        text: String,
        focused: Boolean = false,
    ) = FakeWindow(CHROME, byId = UrlBarReading(text, focused))

    @Test
    fun `listed app is covered by the block page`() {
        val command = blocked(check(FakeWindow("com.game")))
        assertEquals("com.game", command.packageName)
        assertEquals(BlockReason.LISTED_APP, command.block.reason)
        assertEquals(ExitAction.COVER, command.exit)
    }

    @Test
    fun `ordinary and ignored apps are clear`() {
        assertEquals(CheckOutcome.Clear, check(FakeWindow("com.calculator"), FakeWindow(LAUNCHER), FakeWindow("")))
    }

    @Test
    fun `listed launcher is never blocked`() {
        snapshot = snapshot.copy(apps = listOf(ListRule(LAUNCHER)))
        assertEquals(CheckOutcome.Clear, check(FakeWindow(LAUNCHER)))
    }

    @Test
    fun `unsupported browser is blocked while the setting is on`() {
        val command = blocked(check(FakeWindow(ODD_BROWSER)))
        assertEquals(BlockReason.UNSUPPORTED_BROWSER, command.block.reason)
        assertEquals(ExitAction.COVER, command.exit)
        snapshot = snapshot.copy(blockUnsupportedBrowsers = DelayedToggle.OFF)
        assertEquals(CheckOutcome.Clear, check(FakeWindow(ODD_BROWSER), uptime = 5_000L))
    }

    @Test
    fun `listed site in a supported browser goes back`() {
        val command = blocked(check(chrome("old.reddit.com/r/all")))
        assertEquals(CHROME, command.packageName)
        assertEquals(BlockReason.LISTED_SITE, command.block.reason)
        assertEquals("old.reddit.com", command.block.target)
        assertEquals("reddit.com", command.block.rule)
        assertEquals(ExitAction.GO_BACK, command.exit)
    }

    @Test
    fun `unlisted sites, searches and an empty address bar are clear`() {
        assertEquals(CheckOutcome.Clear, check(chrome("notreddit.com")))
        assertEquals(CheckOutcome.Clear, check(chrome("reddit memes")))
        assertEquals(CheckOutcome.Clear, check(FakeWindow(CHROME)))
    }

    @Test
    fun `typing a listed site does not block until the address bar loses focus`() {
        assertEquals(CheckOutcome.Clear, check(chrome("reddit.com", focused = true)))
        assertEquals(ExitAction.GO_BACK, blocked(check(chrome("reddit.com"))).exit)
    }

    @Test
    fun `heuristic is used when the view ID is missing, and the miss is reported`() {
        val window = FakeWindow(CHROME, byHeuristic = UrlBarReading("https://reddit.com", focused = false))
        assertEquals(BlockReason.LISTED_SITE, blocked(check(window)).block.reason)
        assertEquals(listOf(CHROME), misses)
    }

    @Test
    fun `a listed browser is blocked as an app before its address bar is read`() {
        snapshot = snapshot.copy(apps = listOf(ListRule(CHROME, "Chrome")))
        val window = chrome("wikipedia.org")
        val command = blocked(check(window))
        assertEquals(BlockReason.LISTED_APP, command.block.reason)
        assertEquals(0, window.idLookups)
    }

    @Test
    fun `split screen blocks the listed window`() {
        val command = blocked(check(FakeWindow("com.calculator"), FakeWindow("com.game")))
        assertEquals("com.game", command.packageName)
    }

    @Test
    fun `repeat blocks of the same package are suppressed for a second`() {
        snapshot = snapshot.copy(apps = listOf(ListRule("com.game"), ListRule("com.chat")))
        blocked(check(FakeWindow("com.game"), uptime = 1_000L))
        assertEquals(CheckOutcome.Suppressed(600L), check(FakeWindow("com.game"), uptime = 1_400L))
        assertEquals("com.chat", blocked(check(FakeWindow("com.chat"), uptime = 1_400L)).packageName)
        blocked(check(FakeWindow("com.game"), uptime = 2_000L))
    }

    @Test
    fun `nothing is blocked before rules load or while paused`() {
        snapshot = RuleSnapshot.EMPTY.copy(apps = listOf(ListRule("com.game")))
        assertEquals(CheckOutcome.Clear, check(FakeWindow("com.game")))
        snapshot = snapshot.copy(loaded = true, blocking = DelayedToggle.OFF)
        assertEquals(CheckOutcome.Clear, check(FakeWindow("com.game")))
    }

    @Test
    fun `blocking stops at the 2-hour mark without anything else running`() {
        val deadline = clock.time + 10L
        snapshot =
            snapshot.copy(
                sites = listOf(ListRule("reddit.com", removalEffectiveAt = deadline)),
                apps = listOf(ListRule("com.game", removalEffectiveAt = deadline)),
            )
        assertEquals(deadline, blocked(check(chrome("reddit.com"))).block.unblocksAt)
        clock.time = deadline
        assertEquals(CheckOutcome.Clear, check(chrome("reddit.com"), FakeWindow("com.game"), uptime = 5_000L))
    }

    @Test
    fun `pending pause keeps blocking until it takes effect`() {
        val deadline = clock.time + 10L
        snapshot = snapshot.copy(blocking = DelayedToggle(on = true, offEffectiveAt = deadline))
        assertTrue(check(FakeWindow("com.game")) is CheckOutcome.Block)
        clock.time = deadline
        assertEquals(CheckOutcome.Clear, check(FakeWindow("com.game"), uptime = 5_000L))
    }

    private companion object {
        const val CHROME = "com.android.chrome"
        const val ODD_BROWSER = "org.odd.browser"
        const val LAUNCHER = "com.launcher"
    }
}
