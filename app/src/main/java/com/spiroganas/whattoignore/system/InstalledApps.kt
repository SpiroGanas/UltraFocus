package com.spiroganas.whattoignore.system

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.drawable.Drawable
import android.telecom.TelecomManager

/** An installed app that has a launcher icon. */
data class InstalledApp(
    val packageName: String,
    val label: String,
)

/** Read access to installed apps, abstracted for tests. */
interface InstalledApps {
    /** Apps with a launcher icon. Call off the main thread. */
    fun launchableApps(): List<InstalledApp>

    /** Apps that may never be blocked: this app, the launcher, the system UI and the phone app. */
    fun neverBlockable(): Set<String>

    fun isInstalled(packageName: String): Boolean

    fun icon(packageName: String): Drawable?
}

class AndroidInstalledApps(
    private val context: Context,
) : InstalledApps {
    private val pm: PackageManager = context.packageManager

    override fun launchableApps(): List<InstalledApp> {
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        return pm
            .queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(0L))
            .map { InstalledApp(it.activityInfo.packageName, it.loadLabel(pm).toString()) }
            .distinctBy { it.packageName }
    }

    override fun neverBlockable(): Set<String> {
        val home = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        val launcher =
            pm
                .resolveActivity(home, PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_DEFAULT_ONLY.toLong()))
                ?.activityInfo
                ?.packageName
        val dialer = context.getSystemService(TelecomManager::class.java)?.defaultDialerPackage
        return setOfNotNull(context.packageName, launcher, dialer, SYSTEM_UI)
    }

    override fun isInstalled(packageName: String): Boolean =
        try {
            pm.getApplicationInfo(packageName, PackageManager.ApplicationInfoFlags.of(0L))
            true
        } catch (ignored: PackageManager.NameNotFoundException) {
            false
        }

    override fun icon(packageName: String): Drawable? =
        try {
            pm.getApplicationIcon(packageName)
        } catch (ignored: PackageManager.NameNotFoundException) {
            null
        }

    companion object {
        const val SYSTEM_UI = "com.android.systemui"

        /** The framework itself: system dialogs and the app chooser. */
        const val ANDROID_SYSTEM = "android"
    }
}

/** Every installed home-screen app (launcher), not only the default one. */
fun Context.homeScreenPackages(): Set<String> {
    val home = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
    return packageManager
        .queryIntentActivities(home, PackageManager.ResolveInfoFlags.of(0L))
        .mapTo(HashSet()) { it.activityInfo.packageName }
}
