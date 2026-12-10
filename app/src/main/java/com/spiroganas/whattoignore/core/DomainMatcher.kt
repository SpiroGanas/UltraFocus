package com.spiroganas.whattoignore.core

import java.util.Locale

/**
 * A visited host `h` is blocked by rule `d` when `h == d` or `h` ends with
 * `"." + d`. So `reddit.com` blocks `old.reddit.com` but not `notreddit.com`.
 */
object DomainMatcher {
    /** Returns the most specific rule in [rules] that matches [host], or `null`. */
    fun match(
        host: String,
        rules: Set<String>,
    ): String? {
        if (rules.isEmpty()) return null
        var candidate = host.trim().trimEnd('.').lowercase(Locale.ROOT)
        while (candidate.isNotEmpty()) {
            if (candidate in rules) return candidate
            val dot = candidate.indexOf('.')
            if (dot < 0) return null
            candidate = candidate.substring(dot + 1)
        }
        return null
    }
}
