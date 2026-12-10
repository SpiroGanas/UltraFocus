package com.spiroganas.whattoignore.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BrowserRegistryTest {
    @Test
    fun `ten browsers are supported`() = assertEquals(10, BrowserRegistry.adapters.size)

    @Test
    fun `chrome channels share one adapter`() {
        val adapter = BrowserRegistry.adapterFor("com.chrome.beta")
        assertEquals("Chrome", adapter?.name)
        assertEquals("url_bar", adapter?.urlBarViewId)
        assertTrue(BrowserRegistry.isSupported("com.android.chrome"))
    }

    @Test
    fun `unknown package has no adapter`() {
        assertNull(BrowserRegistry.adapterFor("com.example"))
        assertFalse(BrowserRegistry.isSupported("com.example"))
    }

    @Test
    fun `packages are categorised`() {
        val browsers = setOf("org.mozilla.firefox", "com.odd.browser")
        assertEquals(PackageCategory.SUPPORTED_BROWSER, BrowserRegistry.categorize("org.mozilla.firefox", browsers))
        assertEquals(PackageCategory.UNSUPPORTED_BROWSER, BrowserRegistry.categorize("com.odd.browser", browsers))
        assertEquals(PackageCategory.ORDINARY, BrowserRegistry.categorize("com.notes", browsers))
    }
}
