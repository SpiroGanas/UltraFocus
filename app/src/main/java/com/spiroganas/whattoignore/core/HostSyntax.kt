package com.spiroganas.whattoignore.core

import java.net.IDN
import java.util.Locale

/** Host-name parsing shared by [DomainNormalizer] and [UrlBarParser]. */
internal object HostSyntax {
    private const val MAX_HOST_LENGTH = 253
    private const val MAX_LABEL_LENGTH = 63
    private const val ASCII_LIMIT = 128
    private const val SCHEME_SEPARATOR = "://"
    private val labelPattern = Regex("[a-z0-9](?:[a-z0-9-]*[a-z0-9])?")
    private val numericLabel = Regex("[0-9]+")

    /**
     * Reduces URL-like [text] to its host part: drops the scheme, user-info,
     * port, path, query and fragment, lower-cases it and removes a trailing dot.
     * Returns `null` for an IPv6 literal. The result is not validated.
     */
    fun extractHost(text: String): String? {
        var rest = text.trim().lowercase(Locale.ROOT)
        val schemeEnd = rest.indexOf(SCHEME_SEPARATOR)
        if (schemeEnd >= 0) rest = rest.substring(schemeEnd + SCHEME_SEPARATOR.length)
        val pathStart = rest.indexOfFirst { it == '/' || it == '?' || it == '#' || it == '\\' }
        if (pathStart >= 0) rest = rest.substring(0, pathStart)
        rest = rest.substringAfterLast('@')
        if (rest.startsWith("[")) return null
        rest = rest.substringBefore(':')
        return rest.trimEnd('.')
    }

    /** Converts an international name to ASCII, or `null` if that is impossible. */
    fun toAscii(host: String): String? {
        if (host.all { it.code < ASCII_LIMIT }) return host
        return try {
            IDN.toASCII(host, IDN.ALLOW_UNASSIGNED).lowercase(Locale.ROOT)
        } catch (ignored: IllegalArgumentException) {
            null
        }
    }

    /** Checks a lower-case ASCII host; returns `null` when it is a valid domain name. */
    fun validate(host: String): DomainError? {
        val labels = host.split('.')
        return when {
            host.isEmpty() -> {
                DomainError.EMPTY
            }

            host.length > MAX_HOST_LENGTH -> {
                DomainError.TOO_LONG
            }

            labels.any { it.isEmpty() } -> {
                DomainError.INVALID_CHARACTERS
            }

            labels.size < 2 -> {
                DomainError.SINGLE_LABEL
            }

            labels.all { numericLabel.matches(it) } || numericLabel.matches(labels.last()) -> {
                DomainError.IP_ADDRESS
            }

            labels.any { it.length > MAX_LABEL_LENGTH } -> {
                DomainError.LABEL_TOO_LONG
            }

            labels.any { !labelPattern.matches(it) } -> {
                DomainError.INVALID_CHARACTERS
            }

            else -> {
                null
            }
        }
    }
}

/** Why typed text is not an acceptable website. */
enum class DomainError {
    EMPTY,
    INVALID_CHARACTERS,
    SINGLE_LABEL,
    LABEL_TOO_LONG,
    TOO_LONG,
    IP_ADDRESS,
}
