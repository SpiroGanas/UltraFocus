package com.spiroganas.whattoignore.system

import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import com.spiroganas.whattoignore.engine.BlockerAccessibilityService
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged

/** Whether the user has turned on this app's accessibility service in system settings. */
class AccessibilityServiceStatus(
    private val context: Context,
) {
    private val component = ComponentName(context, BlockerAccessibilityService::class.java)

    fun isEnabled(): Boolean {
        val enabled =
            Settings.Secure.getString(context.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES)
                ?: return false
        return enabled.split(':').any { ComponentName.unflattenFromString(it) == component }
    }

    /** Emits the current state, then every change. */
    val enabled: Flow<Boolean> =
        callbackFlow {
            val observer =
                object : ContentObserver(Handler(Looper.getMainLooper())) {
                    override fun onChange(selfChange: Boolean) {
                        trySend(isEnabled())
                    }
                }
            context.contentResolver.registerContentObserver(
                Settings.Secure.getUriFor(Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES),
                false,
                observer,
            )
            trySend(isEnabled())
            awaitClose { context.contentResolver.unregisterContentObserver(observer) }
        }.distinctUntilChanged()

    /** Opens the system accessibility settings, where the service is turned on. */
    fun openSystemSettings(from: Context) {
        try {
            from.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (ignored: ActivityNotFoundException) {
            // No settings app to open; the status banner keeps reporting the service as off.
        }
    }
}
