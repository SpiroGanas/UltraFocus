package com.spiroganas.whattoignore.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RuleSnapshotTest {
    private val snapshot =
        RuleSnapshot(
            sites =
                listOf(
                    ListRule("reddit.com"),
                    ListRule("youtube.com", removalEffectiveAt = 500L),
                    ListRule("news.com", removalEffectiveAt = 100L),
                ),
            apps = listOf(ListRule("com.game", "Game", removalEffectiveAt = 300L)),
            blocking = DelayedToggle(on = true, offEffectiveAt = 400L),
            blockUnsupportedBrowsers = DelayedToggle(on = true, offEffectiveAt = 200L),
        )

    @Test
    fun `entries pending removal stay in force until their deadline`() {
        assertEquals(setOf("reddit.com", "youtube.com", "news.com"), snapshot.sitesInForce(99L))
        assertEquals(setOf("reddit.com", "youtube.com"), snapshot.sitesInForce(100L))
    }

    @Test
    fun `list rule states`() {
        val rule = ListRule("a.com", removalEffectiveAt = 10L)
        assertTrue(rule.isPendingRemovalAt(9L))
        assertFalse(rule.isPendingRemovalAt(10L))
        assertFalse(rule.isInForceAt(10L))
        assertFalse(ListRule("a.com").isPendingRemovalAt(0L))
        assertEquals("a.com", ListRule("a.com").label)
    }

    @Test
    fun `app lookup respects removal time`() {
        assertEquals("Game", snapshot.appInForce("com.game", 299L)?.label)
        assertNull(snapshot.appInForce("com.game", 300L))
        assertNull(snapshot.appInForce("com.other", 0L))
    }

    @Test
    fun `site lookup`() {
        assertEquals(500L, snapshot.site("youtube.com")?.removalEffectiveAt)
        assertNull(snapshot.site("missing.com"))
    }

    @Test
    fun `next deadline is the earliest pending time`() {
        assertEquals(100L, snapshot.nextDeadline())
        val nothingPending = snapshot.copy(sites = emptyList(), apps = emptyList())
        assertEquals(200L, nothingPending.nextDeadline())
        assertNull(RuleSnapshot.EMPTY.nextDeadline())
    }

    @Test
    fun `empty snapshot is not loaded`() {
        assertFalse(RuleSnapshot.EMPTY.loaded)
        assertTrue(snapshot.loaded)
    }
}
