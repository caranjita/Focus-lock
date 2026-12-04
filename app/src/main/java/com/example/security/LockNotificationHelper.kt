package com.example.security

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R

object LockNotificationHelper {

    const val CHANNEL_GUARD = "lock_guard_channel"
    const val CHANNEL_UNLOCK = "lock_schedule_channel"
    const val NOTIF_ID_GUARD = 4101
    const val NOTIF_ID_SCHEDULE = 4102

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            ?: return

        val guardChannel = NotificationChannel(
            CHANNEL_GUARD,
            context.getString(R.string.notif_channel_guard_name),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = context.getString(R.string.notif_channel_guard_desc)
            setShowBadge(false)
        }

        val unlockChannel = NotificationChannel(
            CHANNEL_UNLOCK,
            context.getString(R.string.notif_channel_unlock_name),
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = context.getString(R.string.notif_channel_unlock_desc)
        }

        nm.createNotificationChannel(guardChannel)
        nm.createNotificationChannel(unlockChannel)
    }

    fun buildGuardNotification(
        context: Context,
        blockedCount: Int,
        unlockLabel: String,
        remainingShort: String
    ): Notification {
        ensureChannels(context)
        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            0,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(context, CHANNEL_GUARD)
            .setSmallIcon(android.R.drawable.ic_lock_lock)
            .setContentTitle(context.getString(R.string.notif_guard_title, unlockLabel))
            .setContentText(
                context.getString(R.string.notif_guard_body, blockedCount) + " · $remainingShort left"
            )
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setContentIntent(pendingIntent)
            .build()
    }

    fun showUnlockedNotification(
        context: Context,
        unlockLabel: String,
        autoLockLabel: String
    ) {
        postScheduleNotification(
            context = context,
            title = context.getString(R.string.notif_unlocked_title, unlockLabel, autoLockLabel),
            body = context.getString(R.string.notif_unlocked_body, autoLockLabel),
            icon = android.R.drawable.ic_lock_idle_alarm
        )
    }

    fun showAutoLockedNotification(
        context: Context,
        blockedCount: Int,
        autoLockLabel: String,
        unlockLabel: String
    ) {
        postScheduleNotification(
            context = context,
            title = context.getString(R.string.notif_autolocked_title, autoLockLabel),
            body = context.getString(R.string.notif_autolocked_body, blockedCount, unlockLabel),
            icon = android.R.drawable.ic_lock_lock
        )
    }

    private fun postScheduleNotification(
        context: Context,
        title: String,
        body: String,
        icon: Int
    ) {
        ensureChannels(context)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            1,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_UNLOCK)
            .setSmallIcon(icon)
            .setContentTitle(title)
            .setContentText(body)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(pendingIntent)
            .build()

        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
        nm?.notify(NOTIF_ID_SCHEDULE, notification)
    }
}
