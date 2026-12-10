package com.spiroganas.whattoignore.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class UrlBarParserTest {
    @Test
    fun `full URL gives host`() = assertEquals("www.reddit.com", UrlBarParser.parse("https://www.reddit.com/r/all"))

    @Test
    fun `http URL gives host`() = assertEquals("example.com", UrlBarParser.parse("http://example.com"))

    @Test
    fun `text without scheme gives host`() = assertEquals("reddit.com", UrlBarParser.parse("reddit.com/r/all?x=1"))

    @Test
    fun `host with port gives host`() = assertEquals("example.com", UrlBarParser.parse("example.com:8080/path"))

    @Test
    fun `upper case is lowered`() = assertEquals("example.com", UrlBarParser.parse("HTTPS://EXAMPLE.COM"))

    @Test
    fun `surrounding whitespace is ignored`() = assertEquals("example.com", UrlBarParser.parse("  example.com  "))

    @Test
    fun `view-source prefix is unwrapped`() =
        assertEquals("reddit.com", UrlBarParser.parse("view-source:https://reddit.com/"))

    @Test
    fun `international host is converted`() = assertEquals("xn--mnchen-3ya.de", UrlBarParser.parse("münchen.de"))

    @Test
    fun `search phrase is ignored`() = assertNull(UrlBarParser.parse("how to block reddit.com"))

    @Test
    fun `text without a dot is ignored`() = assertNull(UrlBarParser.parse("reddit"))

    @Test
    fun `empty text is ignored`() = assertNull(UrlBarParser.parse(""))

    @Test
    fun `about page is ignored`() = assertNull(UrlBarParser.parse("about:blank"))

    @Test
    fun `chrome internal page is ignored`() = assertNull(UrlBarParser.parse("chrome://settings"))

    @Test
    fun `file URL is ignored`() = assertNull(UrlBarParser.parse("file:///sdcard/page.html"))

    @Test
    fun `mailto is ignored`() = assertNull(UrlBarParser.parse("mailto:someone@example.com"))

    @Test
    fun `IPv6 literal is ignored`() = assertNull(UrlBarParser.parse("http://[::1]:8080/"))

    @Test
    fun `invalid host is ignored`() = assertNull(UrlBarParser.parse("exa_mple.com"))

    @Test
    fun `unconvertible host is ignored`() = assertNull(UrlBarParser.parse("ü".repeat(70) + ".de"))

    @Test
    fun `single label with port is ignored`() = assertNull(UrlBarParser.parse("localhost:8080"))
}
