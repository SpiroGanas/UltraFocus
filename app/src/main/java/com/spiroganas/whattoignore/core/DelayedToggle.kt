package com.spiroganas.whattoignore.core

/**
 * A setting whose "on" state is the strict one. Turning it on is immediate;
 * turning it off takes [DelayPolicy.LOOSEN_DELAY].
 *
 * States: STRICT (`on`, no pending time), PENDING_LOOSEN (`on`, pending time in
 * the future) and LOOSE (`off`). Once the pending time has passed the toggle
 * reads as off even before [sweep] persists that, so correctness never depends
 * on a background job running on time.
 */
data class DelayedToggle(
    val on: Boolean,
    val offEffectiveAt: Long? = null,
) {
    /** Whether the strict behaviour is in force at [now]. */
    fun isOnAt(now: Long): Boolean = on && !DelayPolicy.isEffective(now, offEffectiveAt)

    /** Whether a switch-off has been requested and has not yet taken effect. */
    fun isPendingOffAt(now: Long): Boolean = isOnAt(now) && offEffectiveAt != null

    /** Tighten: on immediately, cancelling any pending switch-off. */
    fun turnOn(): DelayedToggle = DelayedToggle(on = true, offEffectiveAt = null)

    /**
     * Loosen: schedule the switch-off. Does nothing if the toggle is already off
     * or a switch-off is already pending (the timer is not restarted).
     */
    fun requestOff(now: Long): DelayedToggle =
        if (!isOnAt(now) || offEffectiveAt != null) {
            this
        } else {
            copy(offEffectiveAt = DelayPolicy.effectiveAt(now))
        }

    /** Cancel a pending switch-off. */
    fun cancelOff(now: Long): DelayedToggle = if (isPendingOffAt(now)) copy(offEffectiveAt = null) else this

    /** Persist a switch-off whose time has come. Returns this toggle when nothing is due. */
    fun sweep(now: Long): DelayedToggle = if (on && DelayPolicy.isEffective(now, offEffectiveAt)) OFF else this

    /** The pending deadline, if any, for scheduling. */
    fun pendingDeadline(): Long? = if (on) offEffectiveAt else null

    companion object {
        val ON = DelayedToggle(on = true)
        val OFF = DelayedToggle(on = false)
    }
}
