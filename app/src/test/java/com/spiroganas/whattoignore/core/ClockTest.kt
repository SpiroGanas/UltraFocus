package com.spiroganas.whattoignore.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ClockTest {
    @Test
    fun `system clock follows the wall clock`() {
        val before = System.currentTimeMillis()
        val now = SystemClock.now()
        assertTrue(now >= before && now <= System.currentTimeMillis())
    }

    @Test
    fun `offset clock runs ahead of its base`() {
        val clock = OffsetClock { 1_000L }
        assertEquals(1_000L, clock.now())
        clock.offsetMillis = 500L
        assertEquals(1_500L, clock.now())
    }
}
