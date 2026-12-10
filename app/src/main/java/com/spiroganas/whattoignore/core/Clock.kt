package com.spiroganas.whattoignore.core

/**
 * Source of the current time in epoch milliseconds. All time access goes
 * through this interface so tests can use a fake and so a monotonic
 * implementation can be added later without touching callers.
 */
fun interface Clock {
    fun now(): Long
}

/** The device wall clock. */
object SystemClock : Clock {
    override fun now(): Long = System.currentTimeMillis()
}

/**
 * A clock that runs [offsetMillis] ahead of [base]. Debug builds use it to
 * "fast forward" time so the 2-hour delay can be checked by hand.
 */
class OffsetClock(
    private val base: Clock,
) : Clock {
    @Volatile
    var offsetMillis: Long = 0L

    override fun now(): Long = base.now() + offsetMillis
}
