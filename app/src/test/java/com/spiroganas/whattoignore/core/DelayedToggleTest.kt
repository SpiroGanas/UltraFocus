package com.spiroganas.whattoignore.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class DelayedToggleTest {
    private val delay = DelayPolicy.LOOSEN_DELAY.inWholeMilliseconds
    private val t0 = 1_000_000L

    @Test
    fun `on toggle is strict and not pending`() {
        assertTrue(DelayedToggle.ON.isOnAt(t0))
        assertFalse(DelayedToggle.ON.isPendingOffAt(t0))
        assertNull(DelayedToggle.ON.pendingDeadline())
    }

    @Test
    fun `requesting off starts a two hour countdown`() {
        val pending = DelayedToggle.ON.requestOff(t0)
        assertEquals(t0 + delay, pending.offEffectiveAt)
        assertTrue(pending.isOnAt(t0 + delay - 1))
        assertTrue(pending.isPendingOffAt(t0 + delay - 1))
        assertEquals(t0 + delay, pending.pendingDeadline())
    }

    @Test
    fun `switch-off takes effect exactly at the deadline even before a sweep`() {
        val pending = DelayedToggle.ON.requestOff(t0)
        assertFalse(pending.isOnAt(t0 + delay))
        assertFalse(pending.isPendingOffAt(t0 + delay))
    }

    @Test
    fun `requesting off again does not restart the timer`() {
        val pending = DelayedToggle.ON.requestOff(t0)
        assertSame(pending, pending.requestOff(t0 + 1_000))
    }

    @Test
    fun `requesting off when already off does nothing`() {
        assertSame(DelayedToggle.OFF, DelayedToggle.OFF.requestOff(t0))
        val effective = DelayedToggle.ON.requestOff(t0)
        assertSame(effective, effective.requestOff(t0 + delay))
    }

    @Test
    fun `cancel returns to strict`() {
        val pending = DelayedToggle.ON.requestOff(t0)
        assertEquals(DelayedToggle.ON, pending.cancelOff(t0 + 10))
    }

    @Test
    fun `cancel after the deadline does nothing`() {
        val pending = DelayedToggle.ON.requestOff(t0)
        assertSame(pending, pending.cancelOff(t0 + delay))
        assertSame(DelayedToggle.ON, DelayedToggle.ON.cancelOff(t0))
    }

    @Test
    fun `turning on is immediate from off and cancels a pending switch-off`() {
        assertEquals(DelayedToggle.ON, DelayedToggle.OFF.turnOn())
        assertEquals(DelayedToggle.ON, DelayedToggle.ON.requestOff(t0).turnOn())
    }

    @Test
    fun `sweep persists a due switch-off`() {
        val pending = DelayedToggle.ON.requestOff(t0)
        assertSame(pending, pending.sweep(t0 + delay - 1))
        assertEquals(DelayedToggle.OFF, pending.sweep(t0 + delay))
        assertSame(DelayedToggle.OFF, DelayedToggle.OFF.sweep(t0))
        assertSame(DelayedToggle.ON, DelayedToggle.ON.sweep(t0))
    }

    @Test
    fun `off toggle has no pending deadline`() {
        assertNull(DelayedToggle(on = false, offEffectiveAt = 5L).pendingDeadline())
        assertFalse(DelayedToggle.OFF.isOnAt(t0))
    }
}
