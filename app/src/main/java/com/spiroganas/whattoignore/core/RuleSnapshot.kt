package com.spiroganas.whattoignore.core

/**
 * One entry of a block list: a website (key = domain) or an app
 * (key = package name). [removalEffectiveAt] is set while removal is pending.
 */
data class ListRule(
    val key: String,
    val label: String = key,
    val removalEffectiveAt: Long? = null,
) {
    /** The entry still blocks until its removal time has passed. */
    fun isInForceAt(now: Long): Boolean = !DelayPolicy.isEffective(now, removalEffectiveAt)

    fun isPendingRemovalAt(now: Long): Boolean = removalEffectiveAt != null && isInForceAt(now)
}

/**
 * Immutable picture of every rule and setting, with pending timestamps, so
 * blocking decisions can be made with the current time on every check
 * without touching storage.
 */
data class RuleSnapshot(
    val sites: List<ListRule>,
    val apps: List<ListRule>,
    val blocking: DelayedToggle,
    val blockUnsupportedBrowsers: DelayedToggle,
    val loaded: Boolean = true,
) {
    fun sitesInForce(now: Long): Set<String> = sites.filter { it.isInForceAt(now) }.mapTo(HashSet()) { it.key }

    fun site(domain: String): ListRule? = sites.firstOrNull { it.key == domain }

    fun appInForce(
        packageName: String,
        now: Long,
    ): ListRule? = apps.firstOrNull { it.key == packageName && it.isInForceAt(now) }

    /** The earliest pending time of any entry or setting, or `null` when nothing is pending. */
    fun nextDeadline(): Long? =
        (
            sites.mapNotNull { it.removalEffectiveAt } +
                apps.mapNotNull { it.removalEffectiveAt } +
                listOfNotNull(blocking.pendingDeadline(), blockUnsupportedBrowsers.pendingDeadline())
        ).minOrNull()

    companion object {
        /** Placeholder until storage has been read. */
        val EMPTY =
            RuleSnapshot(
                sites = emptyList(),
                apps = emptyList(),
                blocking = DelayedToggle.ON,
                blockUnsupportedBrowsers = DelayedToggle.ON,
                loaded = false,
            )
    }
}
