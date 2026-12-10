package com.spiroganas.whattoignore.system

import android.content.Context
import android.provider.Settings
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.spiroganas.whattoignore.engine.BlockerAccessibilityService
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AccessibilityServiceStatusTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val status = AccessibilityServiceStatus(context)

    private fun setEnabledServices(value: String?) {
        Settings.Secure.putString(context.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES, value)
    }

    @Test
    fun `off when no services are enabled`() {
        setEnabledServices(null)
        assertFalse(status.isEnabled())
    }

    @Test
    fun `on when listed in full or short form among others`() {
        val full = "${context.packageName}/${BlockerAccessibilityService::class.java.name}"
        setEnabledServices("com.other/.Reader:$full")
        assertTrue(status.isEnabled())
        setEnabledServices("${context.packageName}/.engine.BlockerAccessibilityService")
        assertTrue(status.isEnabled())
    }

    @Test
    fun `off when only another app's service is enabled`() {
        setEnabledServices("com.other/com.other.engine.BlockerAccessibilityService")
        assertFalse(status.isEnabled())
    }
}
