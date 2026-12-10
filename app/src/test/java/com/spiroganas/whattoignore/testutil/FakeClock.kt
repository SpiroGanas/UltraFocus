package com.spiroganas.whattoignore.testutil

import com.spiroganas.whattoignore.core.Clock
import kotlin.time.Duration

/** A clock that only moves when told to. */
class FakeClock(
    var time: Long = START,
) : Clock {
    override fun now(): Long = time

    fun advanceBy(duration: Duration) {
        time += duration.inWholeMilliseconds
    }

    companion object {
        /** 2026-01-01T00:00:00Z. */
        const val START = 1_767_225_600_000L
    }
}
