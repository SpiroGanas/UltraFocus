package com.spiroganas.whattoignore.system

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.spiroganas.whattoignore.MainActivity
import com.spiroganas.whattoignore.R
import com.spiroganas.whattoignore.work.UnblockEvent
import com.spiroganas.whattoignore.work.UnblockNotifier

/** Posts "no longer blocked" notices on the low-importance "Unblock notices" channel. */
class AndroidUnblockNotifier(
    private val context: Context,
) : UnblockNotifier {
    private var nextId = 1

    fun createChannel() {
        val channel =
            NotificationChannel(
                CHANNEL_ID,
                context.getString(R.string.notification_channel_name),
                NotificationManager.IMPORTANCE_LOW,
            ).apply { description = context.getString(R.string.notification_channel_description) }
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    override fun announce(event: UnblockEvent) {
        if (!hasPermission(context)) return
        val text =
            when (event) {
                is UnblockEvent.SiteUnblocked -> {
                    context.getString(R.string.notification_site_unblocked, event.domain)
                }

                is UnblockEvent.AppUnblocked -> {
                    context.getString(R.string.notification_app_unblocked, event.label)
                }

                UnblockEvent.BlockingPaused -> {
                    context.getString(R.string.notification_blocking_paused)
                }

                UnblockEvent.UnsupportedBrowsersAllowed -> {
                    context.getString(R.string.notification_unsupported_browsers_allowed)
                }
            }
        val openApp =
            PendingIntent.getActivity(
                context,
                0,
                Intent(context, MainActivity::class.java),
                PendingIntent.FLAG_IMMUTABLE,
            )
        val notification =
            NotificationCompat
                .Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_notification)
                .setContentTitle(context.getString(R.string.app_name))
                .setContentText(text)
                .setContentIntent(openApp)
                .setAutoCancel(true)
                .setPriority(NotificationCompat.PRIORITY_LOW)
                .build()
        try {
            NotificationManagerCompat.from(context).notify(nextId++, notification)
        } catch (ignored: SecurityException) {
            // Permission revoked between the check and the post: stay silent.
        }
    }

    companion object {
        const val CHANNEL_ID = "unblock_notices"

        fun hasPermission(context: Context): Boolean =
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED
    }
}
