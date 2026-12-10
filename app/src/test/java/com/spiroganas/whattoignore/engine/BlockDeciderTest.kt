package com.spiroganas.whattoignore.engine

import com.spiroganas.whattoignore.core.DelayedToggle
import com.spiroganas.whattoignore.core.ListRule
import com.spiroganas.whattoignore.core.RuleSnapshot
import org.junit.Assert.assertEquals
import org.junit.Test

class BlockDeciderTest {
    private val now = 1_000L
    private val base =
        RuleSnapshot(
            sites = listOf(ListRule("reddit.com"), ListRule("youtube.com", removalEffectiveAt = 2_000L)),
            apps = listOf(ListRule("com.game", "Game"), ListRule("com.chat", "Chat", removalEffectiveAt = 1_500L)),
            blocking = DelayedToggle.ON,
            blockUnsupportedBrowsers = DelayedToggle.ON,
        )

    private fun allow(reason: AllowReason) = BlockDecision.Allow(reason)

    @Test
    fun `listed site is blocked`() =
        assertEquals(
            BlockDecision.Block(BlockReason.LISTED_SITE, "old.reddit.com", "reddit.com", null),
            BlockDecider.decideForUrlBar(base, now, "https://old.reddit.com/r/all"),
        )

    @Test
    fun `site pending removal is blocked until its deadline`() {
        assertEquals(
            BlockDecision.Block(BlockReason.LISTED_SITE, "youtube.com", "youtube.com", 2_000L),
            BlockDecider.decideForUrlBar(base, 1_999L, "youtube.com"),
        )
        assertEquals(allow(AllowReason.NOT_LISTED), BlockDecider.decideForUrlBar(base, 2_000L, "youtube.com"))
    }

    @Test
    fun `unlisted site is allowed`() =
        assertEquals(allow(AllowReason.NOT_LISTED), BlockDecider.decideForUrlBar(base, now, "wikipedia.org"))

    @Test
    fun `search text is not a web address`() =
        assertEquals(allow(AllowReason.NOT_A_WEB_ADDRESS), BlockDecider.decideForUrlBar(base, now, "cute kittens"))

    @Test
    fun `paused blocking allows everything`() {
        val paused = base.copy(blocking = DelayedToggle.OFF)
        assertEquals(allow(AllowReason.BLOCKING_OFF), BlockDecider.decideForUrlBar(paused, now, "reddit.com"))
        assertEquals(allow(AllowReason.BLOCKING_OFF), BlockDecider.decideForHost(paused, now, "reddit.com"))
        assertEquals(
            allow(AllowReason.BLOCKING_OFF),
            BlockDecider.decideForPackage(paused, now, "com.game", PackageCategory.ORDINARY),
        )
    }

    @Test
    fun `pending pause keeps blocking and reports the earlier unblock time`() {
        val pausing = base.copy(blocking = DelayedToggle(on = true, offEffectiveAt = 1_800L))
        assertEquals(
            BlockDecision.Block(BlockReason.LISTED_SITE, "youtube.com", "youtube.com", 1_800L),
            BlockDecider.decideForHost(pausing, now, "youtube.com"),
        )
        assertEquals(allow(AllowReason.BLOCKING_OFF), BlockDecider.decideForHost(pausing, 1_800L, "youtube.com"))
    }

    @Test
    fun `listed app is blocked whatever its category`() {
        for (category in PackageCategory.entries) {
            assertEquals(
                BlockDecision.Block(BlockReason.LISTED_APP, "com.game", "com.game", null),
                BlockDecider.decideForPackage(base, now, "com.game", category),
            )
        }
    }

    @Test
    fun `app pending removal is blocked until its deadline`() {
        assertEquals(
            BlockDecision.Block(BlockReason.LISTED_APP, "com.chat", "com.chat", 1_500L),
            BlockDecider.decideForPackage(base, 1_499L, "com.chat", PackageCategory.ORDINARY),
        )
        assertEquals(
            allow(AllowReason.NOT_LISTED),
            BlockDecider.decideForPackage(base, 1_500L, "com.chat", PackageCategory.ORDINARY),
        )
    }

    @Test
    fun `unsupported browser is blocked while the setting is in force`() {
        assertEquals(
            BlockDecision.Block(BlockReason.UNSUPPORTED_BROWSER, "com.odd.browser", "com.odd.browser", null),
            BlockDecider.decideForPackage(base, now, "com.odd.browser", PackageCategory.UNSUPPORTED_BROWSER),
        )
        val loosening = base.copy(blockUnsupportedBrowsers = DelayedToggle(on = true, offEffectiveAt = 1_200L))
        assertEquals(
            BlockDecision.Block(BlockReason.UNSUPPORTED_BROWSER, "com.odd.browser", "com.odd.browser", 1_200L),
            BlockDecider.decideForPackage(loosening, now, "com.odd.browser", PackageCategory.UNSUPPORTED_BROWSER),
        )
        assertEquals(
            allow(AllowReason.NOT_LISTED),
            BlockDecider.decideForPackage(loosening, 1_200L, "com.odd.browser", PackageCategory.UNSUPPORTED_BROWSER),
        )
    }

    @Test
    fun `supported browsers and ordinary apps are allowed at package level`() {
        assertEquals(
            allow(AllowReason.NOT_LISTED),
            BlockDecider.decideForPackage(base, now, "com.android.chrome", PackageCategory.SUPPORTED_BROWSER),
        )
        assertEquals(
            allow(AllowReason.NOT_LISTED),
            BlockDecider.decideForPackage(base, now, "com.notes", PackageCategory.ORDINARY),
        )
    }
}
