package com.spiroganas.whattoignore.core

import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.milliseconds

/** The single rule of the app: tightening is immediate, loosening takes 2 hours. */
object DelayPolicy {
    val LOOSEN_DELAY: Duration = 2.hours

    /** When a loosening requested at [requestedAt] takes effect. */
    fun effectiveAt(requestedAt: Long): Long = requestedAt + LOOSEN_DELAY.inWholeMilliseconds

    /** Whether a pending change due at [effectiveAt] has taken effect at [now]. */
    fun isEffective(
        now: Long,
        effectiveAt: Long?,
    ): Boolean = effectiveAt != null && now >= effectiveAt

    /** Time left until [effectiveAt]; never negative. */
    fun remaining(
        now: Long,
        effectiveAt: Long,
    ): Duration = (effectiveAt - now).coerceAtLeast(0L).milliseconds
}

/** Hours and minutes for display, rounded up so a pending change never shows "0 m". */
data class HoursMinutes(
    val hours: Long,
    val minutes: Long,
) {
    companion object {
        private const val MINUTES_PER_HOUR = 60L
        private const val MILLIS_PER_MINUTE = 60_000L

        fun roundedUp(duration: Duration): HoursMinutes {
            val millis = duration.inWholeMilliseconds.coerceAtLeast(0L)
            val totalMinutes = (millis + MILLIS_PER_MINUTE - 1) / MILLIS_PER_MINUTE
            return HoursMinutes(totalMinutes / MINUTES_PER_HOUR, totalMinutes % MINUTES_PER_HOUR)
        }
    }
}
