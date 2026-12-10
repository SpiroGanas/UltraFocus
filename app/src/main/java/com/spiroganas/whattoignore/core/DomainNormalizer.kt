package com.spiroganas.whattoignore.core

/** Result of normalising user input to a bare host. */
sealed interface NormalizedDomain {
    data class Valid(
        val domain: String,
    ) : NormalizedDomain

    data class Invalid(
        val error: DomainError,
    ) : NormalizedDomain
}

/**
 * Turns whatever the user typed into a bare host, e.g.
 * `https://www.Reddit.com/r/all?x=1` becomes `reddit.com`.
 */
object DomainNormalizer {
    private const val WWW = "www."

    fun normalize(input: String): NormalizedDomain {
        if (input.isBlank()) return NormalizedDomain.Invalid(DomainError.EMPTY)
        if (input.trim().any { it.isWhitespace() }) {
            return NormalizedDomain.Invalid(DomainError.INVALID_CHARACTERS)
        }
        val host =
            HostSyntax.extractHost(input)
                ?: return NormalizedDomain.Invalid(DomainError.IP_ADDRESS)
        if (host.isEmpty()) return NormalizedDomain.Invalid(DomainError.EMPTY)
        val ascii =
            HostSyntax.toAscii(host)
                ?: return NormalizedDomain.Invalid(DomainError.INVALID_CHARACTERS)
        val withoutWww = stripWww(ascii)
        val error = HostSyntax.validate(withoutWww)
        return if (error == null) NormalizedDomain.Valid(withoutWww) else NormalizedDomain.Invalid(error)
    }

    /** Strips a leading `www.` unless that would leave a single label. */
    private fun stripWww(host: String): String {
        if (!host.startsWith(WWW)) return host
        val rest = host.removePrefix(WWW)
        return if (rest.contains('.')) rest else host
    }
}
