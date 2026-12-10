package com.spiroganas.whattoignore.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class EventThrottleTest {
    private val throttle = EventThrottle(200L)

    @Test
    fun `first event runs at once`() = assertEquals(0L, throttle.onEvent(1_000L, urgent = false))

    @Test
    fun `events within the interval schedule one trailing check`() {
        throttle.onRun(1_000L)
        assertEquals(150L, throttle.onEvent(1_050L, urgent = false))
        assertNull(throttle.onEvent(1_100L, urgent = false))
        throttle.onRun(1_200L)
        assertEquals(200L, throttle.onEvent(1_200L, urgent = false))
    }

    @Test
    fun `events after the interval run at once`() {
        throttle.onRun(1_000L)
        assertEquals(0L, throttle.onEvent(1_200L, urgent = false))
    }

    @Test
    fun `urgent events always run at once`() {
        throttle.onRun(1_000L)
        assertEquals(150L, throttle.onEvent(1_050L, urgent = false))
        assertEquals(0L, throttle.onEvent(1_060L, urgent = true))
    }
}
