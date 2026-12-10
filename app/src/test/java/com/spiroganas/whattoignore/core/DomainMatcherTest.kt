package com.spiroganas.whattoignore.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DomainMatcherTest {
    private val rules = setOf("reddit.com", "news.example.org")

    @Test
    fun `exact host matches`() = assertEquals("reddit.com", DomainMatcher.match("reddit.com", rules))

    @Test
    fun `subdomain matches`() = assertEquals("reddit.com", DomainMatcher.match("old.reddit.com", rules))

    @Test
    fun `deep subdomain matches`() = assertEquals("reddit.com", DomainMatcher.match("a.b.c.reddit.com", rules))

    @Test
    fun `look-alike suffix does not match`() = assertNull(DomainMatcher.match("notreddit.com", rules))

    @Test
    fun `parent of a rule does not match`() = assertNull(DomainMatcher.match("example.org", rules))

    @Test
    fun `unrelated host does not match`() = assertNull(DomainMatcher.match("wikipedia.org", rules))

    @Test
    fun `host is normalised before matching`() =
        assertEquals("reddit.com", DomainMatcher.match(" WWW.Reddit.com. ", rules))

    @Test
    fun `most specific rule wins when parent and child are both listed`() {
        val both = setOf("reddit.com", "old.reddit.com")
        assertEquals("old.reddit.com", DomainMatcher.match("x.old.reddit.com", both))
        assertEquals("reddit.com", DomainMatcher.match("new.reddit.com", both))
    }

    @Test
    fun `empty rule set matches nothing`() = assertNull(DomainMatcher.match("reddit.com", emptySet()))

    @Test
    fun `empty host matches nothing`() = assertNull(DomainMatcher.match("", rules))
}
