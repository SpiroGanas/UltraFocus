package com.spiroganas.whattoignore.core

import org.junit.Assert.assertEquals
import org.junit.Test

class DomainNormalizerTest {
    private fun valid(input: String) = (DomainNormalizer.normalize(input) as NormalizedDomain.Valid).domain

    private fun error(input: String) = (DomainNormalizer.normalize(input) as NormalizedDomain.Invalid).error

    @Test
    fun `plain domain is kept`() = assertEquals("reddit.com", valid("reddit.com"))

    @Test
    fun `scheme www path query and fragment are stripped`() =
        assertEquals("reddit.com", valid("https://www.Reddit.com/r/all?x=1#top"))

    @Test
    fun `http scheme is stripped`() = assertEquals("example.org", valid("http://example.org"))

    @Test
    fun `subdomain is kept`() = assertEquals("old.reddit.com", valid("old.reddit.com"))

    @Test
    fun `upper case and surrounding whitespace are normalised`() = assertEquals("youtube.com", valid("  YouTube.COM  "))

    @Test
    fun `port is stripped`() = assertEquals("example.com", valid("example.com:8080/path"))

    @Test
    fun `user info is stripped`() = assertEquals("example.com", valid("https://user:pass@example.com/"))

    @Test
    fun `trailing dot is stripped`() = assertEquals("example.com", valid("example.com."))

    @Test
    fun `query without path is stripped`() = assertEquals("example.com", valid("example.com?q=1"))

    @Test
    fun `www alone in front of a single label is kept`() = assertEquals("www.com", valid("www.com"))

    @Test
    fun `international name is converted to ASCII`() = assertEquals("xn--mnchen-3ya.de", valid("münchen.de"))

    @Test
    fun `hyphen inside a label is allowed`() = assertEquals("my-site.co.uk", valid("my-site.co.uk"))

    @Test
    fun `empty input is rejected`() = assertEquals(DomainError.EMPTY, error(""))

    @Test
    fun `whitespace input is rejected`() = assertEquals(DomainError.EMPTY, error("   "))

    @Test
    fun `scheme only is rejected`() = assertEquals(DomainError.EMPTY, error("https://"))

    @Test
    fun `single label is rejected`() = assertEquals(DomainError.SINGLE_LABEL, error("reddit"))

    @Test
    fun `IPv4 address is rejected`() = assertEquals(DomainError.IP_ADDRESS, error("192.168.0.1"))

    @Test
    fun `IPv6 address is rejected`() = assertEquals(DomainError.IP_ADDRESS, error("http://[::1]/"))

    @Test
    fun `numeric top level label is rejected`() = assertEquals(DomainError.IP_ADDRESS, error("example.123"))

    @Test
    fun `inner space is rejected`() = assertEquals(DomainError.INVALID_CHARACTERS, error("red dit.com"))

    @Test
    fun `underscore is rejected`() = assertEquals(DomainError.INVALID_CHARACTERS, error("my_site.com"))

    @Test
    fun `leading hyphen is rejected`() = assertEquals(DomainError.INVALID_CHARACTERS, error("-site.com"))

    @Test
    fun `trailing hyphen is rejected`() = assertEquals(DomainError.INVALID_CHARACTERS, error("site-.com"))

    @Test
    fun `empty label is rejected`() = assertEquals(DomainError.INVALID_CHARACTERS, error("a..com"))

    @Test
    fun `over-long label is rejected`() = assertEquals(DomainError.LABEL_TOO_LONG, error("a".repeat(64) + ".com"))

    @Test
    fun `63 character label is accepted`() {
        val label = "a".repeat(63)
        assertEquals("$label.com", valid("$label.com"))
    }

    @Test
    fun `over-long name is rejected`() {
        val name = List(5) { "a".repeat(60) }.joinToString(".") + ".com"
        assertEquals(DomainError.TOO_LONG, error(name))
    }

    @Test
    fun `name that cannot be converted to ASCII is rejected`() =
        assertEquals(DomainError.INVALID_CHARACTERS, error("ü".repeat(70) + ".de"))
}
