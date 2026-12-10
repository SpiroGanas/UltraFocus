package com.spiroganas.whattoignore.testutil

import android.graphics.drawable.Drawable
import com.spiroganas.whattoignore.system.InstalledApp
import com.spiroganas.whattoignore.system.InstalledApps

class FakeInstalledApps(
    private val apps: List<InstalledApp>,
    private val never: Set<String> = emptySet(),
) : InstalledApps {
    override fun launchableApps(): List<InstalledApp> = apps

    override fun neverBlockable(): Set<String> = never

    override fun isInstalled(packageName: String): Boolean = apps.any { it.packageName == packageName }

    override fun icon(packageName: String): Drawable? = null
}
