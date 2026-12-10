package com.spiroganas.whattoignore.engine

import com.spiroganas.whattoignore.core.DomainMatcher
import com.spiroganas.whattoignore.core.RuleSnapshot
import com.spiroganas.whattoignore.core.UrlBarParser

/** How an installed app is treated by the blocking engine. */
enum class PackageCategory {
    ORDINARY,
    SUPPORTED_BROWSER,
    UNSUPPORTED_BROWSER,
}

enum class BlockReason {
    LISTED_SITE,
    LISTED_APP,
    UNSUPPORTED_BROWSER,
}

enum class AllowReason {
    BLOCKING_OFF,
    NOT_A_WEB_ADDRESS,
    NOT_LISTED,
}

sealed interface BlockDecision {
    /**
     * Block [target] (a host or package name). [rule] is the matching list entry
     * and [unblocksAt] the earliest pending time at which this block would end.
     */
    data class Block(
        val reason: BlockReason,
        val target: String,
        val rule: String,
        val unblocksAt: Long?,
    ) : BlockDecision

    data class Allow(
        val reason: AllowReason,
    ) : BlockDecision
}

/**
 * Pure decision logic shared by the blocking engine and the debug
 * "Would this be blocked?" screen. Pending changes are evaluated against [now]
 * on every call, so a block ends exactly at its deadline.
 */
object BlockDecider {
    /** Decision for the raw text of a browser address bar. */
    fun decideForUrlBar(
        snapshot: RuleSnapshot,
        now: Long,
        text: String,
    ): BlockDecision {
        if (!snapshot.blocking.isOnAt(now)) return BlockDecision.Allow(AllowReason.BLOCKING_OFF)
        val host = UrlBarParser.parse(text) ?: return BlockDecision.Allow(AllowReason.NOT_A_WEB_ADDRESS)
        return decideForHost(snapshot, now, host)
    }

    /** Decision for a host that is already known to be a web address. */
    fun decideForHost(
        snapshot: RuleSnapshot,
        now: Long,
        host: String,
    ): BlockDecision {
        if (!snapshot.blocking.isOnAt(now)) return BlockDecision.Allow(AllowReason.BLOCKING_OFF)
        val match =
            DomainMatcher.match(host, snapshot.sitesInForce(now))
                ?: return BlockDecision.Allow(AllowReason.NOT_LISTED)
        val unblocksAt = earliest(snapshot.site(match)?.removalEffectiveAt, snapshot.blocking.pendingDeadline())
        return BlockDecision.Block(BlockReason.LISTED_SITE, host, match, unblocksAt)
    }

    /** Decision for a foreground app, before any address bar is read. */
    fun decideForPackage(
        snapshot: RuleSnapshot,
        now: Long,
        packageName: String,
        category: PackageCategory,
    ): BlockDecision {
        if (!snapshot.blocking.isOnAt(now)) return BlockDecision.Allow(AllowReason.BLOCKING_OFF)
        val pause = snapshot.blocking.pendingDeadline()
        val app = snapshot.appInForce(packageName, now)
        return when {
            app != null -> {
                BlockDecision.Block(
                    BlockReason.LISTED_APP,
                    packageName,
                    packageName,
                    earliest(app.removalEffectiveAt, pause),
                )
            }

            category == PackageCategory.UNSUPPORTED_BROWSER && snapshot.blockUnsupportedBrowsers.isOnAt(now) -> {
                BlockDecision.Block(
                    BlockReason.UNSUPPORTED_BROWSER,
                    packageName,
                    packageName,
                    earliest(snapshot.blockUnsupportedBrowsers.pendingDeadline(), pause),
                )
            }

            else -> {
                BlockDecision.Allow(AllowReason.NOT_LISTED)
            }
        }
    }

    private fun earliest(vararg times: Long?): Long? = times.filterNotNull().minOrNull()
}
