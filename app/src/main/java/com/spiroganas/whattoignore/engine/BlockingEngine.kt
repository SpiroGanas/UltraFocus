package com.spiroganas.whattoignore.engine

import com.spiroganas.whattoignore.core.Clock
import com.spiroganas.whattoignore.core.RuleSnapshot
import com.spiroganas.whattoignore.engine.ExitAction.COVER
import com.spiroganas.whattoignore.engine.ExitAction.GO_BACK

/** A visible application window, as the blocking engine sees it. */
interface VisibleWindow {
    val packageName: String

    /** Reads the address bar by [adapter]'s view ID, or returns null when it is not on screen. */
    fun urlBarById(adapter: BrowserAdapter): UrlBarReading?

    /** Searches for the address bar without a view ID; see [UrlBarLocator]. */
    fun urlBarByHeuristic(): UrlBarReading?
}

/** How to get the user away from what is blocked. */
enum class ExitAction {
    /**
     * Blocked apps and unsupported browsers: the block page covers them at once,
     * and its only way out is the home screen.
     */
    COVER,

    /** Blocked sites: go back in the browser, so it is usable again after the block page. */
    GO_BACK,
}

data class BlockCommand(
    val packageName: String,
    val block: BlockDecision.Block,
    val exit: ExitAction,
)

sealed interface CheckOutcome {
    /** Nothing on screen is blocked. */
    data object Clear : CheckOutcome

    data class Block(
        val command: BlockCommand,
    ) : CheckOutcome

    /** The same package was blocked moments ago; check again after [retryInMillis]. */
    data class Suppressed(
        val retryInMillis: Long,
    ) : CheckOutcome
}

/**
 * Decides, for the windows currently on screen, whether something must be
 * blocked (project plan, section 4.5). Reads only the in-memory [snapshot],
 * never storage. Not thread-safe: call from one thread.
 */
class BlockingEngine(
    private val clock: Clock,
    private val snapshot: () -> RuleSnapshot,
    private val categorize: (String) -> PackageCategory,
    private val ignoredPackages: () -> Set<String>,
    private val onAdapterMiss: (String) -> Unit = {},
) {
    private val suppressor = RepeatSuppressor(REPEAT_BLOCK_MILLIS)

    /** [uptime] is a monotonic time in milliseconds, used only to suppress repeat blocks. */
    fun check(
        windows: List<VisibleWindow>,
        uptime: Long,
    ): CheckOutcome {
        val rules = snapshot()
        val now = clock.now()
        if (!rules.loaded || !rules.blocking.isOnAt(now)) return CheckOutcome.Clear
        val ignored = ignoredPackages()
        val command =
            windows
                .asSequence()
                .filter { it.packageName.isNotEmpty() && it.packageName !in ignored }
                .firstNotNullOfOrNull { decide(it, rules, now) }
                ?: return CheckOutcome.Clear
        val wait = suppressor.remaining(command.packageName, uptime)
        if (wait > 0) return CheckOutcome.Suppressed(wait)
        suppressor.record(command.packageName, uptime)
        return CheckOutcome.Block(command)
    }

    private fun decide(
        window: VisibleWindow,
        rules: RuleSnapshot,
        now: Long,
    ): BlockCommand? {
        val packageName = window.packageName
        val category = categorize(packageName)
        val packageDecision = BlockDecider.decideForPackage(rules, now, packageName, category)
        if (packageDecision is BlockDecision.Block) return BlockCommand(packageName, packageDecision, COVER)
        if (category != PackageCategory.SUPPORTED_BROWSER) return null
        val adapter = BrowserRegistry.adapterFor(packageName) ?: return null
        val reading =
            window.urlBarById(adapter)
                ?: window.urlBarByHeuristic()?.also { onAdapterMiss(packageName) }
                ?: return null
        // Never block while the user is typing in the address bar; only once they navigate.
        if (reading.focused) return null
        val siteDecision = BlockDecider.decideForUrlBar(rules, now, reading.text)
        return (siteDecision as? BlockDecision.Block)?.let { BlockCommand(packageName, it, GO_BACK) }
    }

    companion object {
        /** A package that was just blocked is not blocked again for this long. */
        const val REPEAT_BLOCK_MILLIS = 1_000L
    }
}

/** Remembers when each key was last acted on, to drop repeats within [windowMillis]. */
class RepeatSuppressor(
    private val windowMillis: Long,
) {
    private val last = HashMap<String, Long>()

    /** Milliseconds until [key] may be acted on again; 0 when it may be now. */
    fun remaining(
        key: String,
        now: Long,
    ): Long {
        val previous = last[key] ?: return 0L
        return (previous + windowMillis - now).coerceAtLeast(0L)
    }

    fun record(
        key: String,
        now: Long,
    ) {
        last[key] = now
    }
}

/**
 * Limits screen checks to one per [intervalMillis] while content keeps
 * changing, without losing the last change: the first event runs a check at
 * once, later ones schedule a single trailing check. Urgent events (a new
 * window) always run at once.
 */
class EventThrottle(
    private val intervalMillis: Long,
) {
    private var lastRun: Long? = null
    private var scheduled = false

    /**
     * Returns the delay before the check should run (0 for now), or null when a
     * check is already scheduled and covers this event.
     */
    fun onEvent(
        now: Long,
        urgent: Boolean,
    ): Long? {
        if (urgent) return 0L
        if (scheduled) return null
        val previous = lastRun ?: return 0L
        val wait = (previous + intervalMillis - now).coerceAtLeast(0L)
        if (wait > 0L) scheduled = true
        return wait
    }

    /** Call whenever a check runs. */
    fun onRun(now: Long) {
        lastRun = now
        scheduled = false
    }
}
