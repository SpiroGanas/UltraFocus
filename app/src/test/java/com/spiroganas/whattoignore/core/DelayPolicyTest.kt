package com.spiroganas.whattoignore.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

class DelayPolicyTest {
    @Test
    fun `delay is two hours`() = assertEquals(2.hours, DelayPolicy.LOOSEN_DELAY)

    @Test
    fun `effective time is two hours after the request`() =
        assertEquals(1_000L + 2.hours.inWholeMilliseconds, DelayPolicy.effectiveAt(1_000L))

    @Test
    fun `nothing pending is never effective`() = assertFalse(DelayPolicy.isEffective(now = 5L, effectiveAt = null))

    @Test
    fun `before the deadline is not effective`() = assertFalse(DelayPolicy.isEffective(now = 9L, effectiveAt = 10L))

    @Test
    fun `exactly at the deadline is effective`() = assertTrue(DelayPolicy.isEffective(now = 10L, effectiveAt = 10L))

    @Test
    fun `after the deadline is effective`() = assertTrue(DelayPolicy.isEffective(now = 11L, effectiveAt = 10L))

    @Test
    fun `remaining time counts down`() =
        assertEquals(90.minutes, DelayPolicy.remaining(0L, 90.minutes.inWholeMilliseconds))

    @Test
    fun `remaining time is never negative`() = assertEquals(Duration.ZERO, DelayPolicy.remaining(100L, 50L))

    @Test
    fun `hours and minutes round up`() {
        assertEquals(HoursMinutes(2, 0), HoursMinutes.roundedUp(2.hours))
        assertEquals(HoursMinutes(1, 42), HoursMinutes.roundedUp(1.hours + 41.minutes + 1.seconds))
        assertEquals(HoursMinutes(0, 1), HoursMinutes.roundedUp(1.milliseconds))
        assertEquals(HoursMinutes(0, 0), HoursMinutes.roundedUp(Duration.ZERO))
        assertEquals(HoursMinutes(0, 0), HoursMinutes.roundedUp((-5).seconds))
    }
}
