package com.spiroganas.whattoignore.core

/**
 * Turns the raw text of a browser address bar into a host, or `null` when the
 * text is not a web address (a search phrase, an `about:` page, a browser
 * internal page such as `chrome://settings`, or text without a dot).
 */
object UrlBarParser {
    private val webSchemes = setOf("http", "https")
    private val wrapperPrefixes = listOf("view-source:")
    private val portPattern = Regex("[0-9]+(?:[/?#].*)?")

    fun parse(text: String): String? {
        var value = text.trim()
        if (value.isEmpty() || value.any { it.isWhitespace() }) return null
        wrapperPrefixes.forEach { prefix ->
            if (value.startsWith(prefix, ignoreCase = true)) value = value.substring(prefix.length)
        }
        val schemeEnd = value.indexOf("://")
        if (schemeEnd >= 0) {
            if (value.substring(0, schemeEnd).lowercase() !in webSchemes) return null
        } else if (hasNonWebScheme(value)) {
            return null
        }
        val host = HostSyntax.extractHost(value) ?: return null
        val ascii = HostSyntax.toAscii(host) ?: return null
        return ascii.takeIf { it.contains('.') && HostSyntax.validate(it) == null }
    }

    /** `about:blank` has a scheme; `example.com:8080/x` has a port. */
    private fun hasNonWebScheme(value: String): Boolean {
        val colon = value.indexOf(':')
        if (colon < 0) return false
        val before = value.substring(0, colon)
        val after = value.substring(colon + 1)
        return !before.contains('.') && !portPattern.matches(after)
    }
}
