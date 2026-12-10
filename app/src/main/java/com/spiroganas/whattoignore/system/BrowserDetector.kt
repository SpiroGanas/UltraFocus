package com.spiroganas.whattoignore.system

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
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
    /** Installed browsers with their labels, sorted by label. Call off the main thread. */
    fun installedBrowsers(): List<InstalledBrowser> {
        val pm = context.packageManager
        return browserActivities()
            .map { info ->
                val pkg = info.activityInfo.packageName
                InstalledBrowser(pkg, info.loadLabel(pm).toString(), BrowserRegistry.isSupported(pkg))
            }.distinctBy { it.packageName }
            .sortedBy { it.label.lowercase() }
    }

    /** Package names of installed browsers, without loading labels. Call off the main thread. */
    fun browserPackages(): Set<String> = browserActivities().mapTo(HashSet()) { it.activityInfo.packageName }

    /** Activities that open an arbitrary https host (not only links to their own sites). */
    private fun browserActivities(): List<ResolveInfo> {
        val intent =
            Intent(Intent.ACTION_VIEW, "https://example.com".toUri())
                .addCategory(Intent.CATEGORY_BROWSABLE)
        val flags = PackageManager.MATCH_ALL.toLong() or PackageManager.GET_RESOLVED_FILTER.toLong()
        return context.packageManager
            .queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(flags))
            .filter { info -> info.filter == null || info.filter.countDataAuthorities() == 0 }
            .filter { it.activityInfo.packageName != context.packageName }
    }
}
