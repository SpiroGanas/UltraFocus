package com.spiroganas.whattoignore.system

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.core.net.toUri
import com.spiroganas.whattoignore.engine.BrowserRegistry

/** An installed web browser. */
data class InstalledBrowser(
    val packageName: String,
    val label: String,
    val supported: Boolean,
)

/** Finds installed apps that can open arbitrary `https://` links. */
class BrowserDetector(
    private val context: Context,
) {
    fun installedBrowsers(): List<InstalledBrowser> {
        val pm = context.packageManager
        val intent =
            Intent(Intent.ACTION_VIEW, "https://example.com".toUri())
                .addCategory(Intent.CATEGORY_BROWSABLE)
        val flags = PackageManager.MATCH_ALL.toLong() or PackageManager.GET_RESOLVED_FILTER.toLong()
        return pm
            .queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(flags))
            .filter { info -> info.filter == null || info.filter.countDataAuthorities() == 0 }
            .map { info ->
                val pkg = info.activityInfo.packageName
                InstalledBrowser(pkg, info.loadLabel(pm).toString(), BrowserRegistry.isSupported(pkg))
            }.filter { it.packageName != context.packageName }
            .distinctBy { it.packageName }
            .sortedBy { it.label.lowercase() }
    }
}
