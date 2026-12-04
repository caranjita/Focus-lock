package com.example.security

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.data.LockRepository

/**
 * Direct-Boot aware receiver that preserves and resumes strict blocking & 6:00 AM
 * auto-lock schedule across shutdowns, reboots, app updates, and clock changes.
 */
class BootLockReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        val repo = LockRepository.getInstance(context)

        when (action) {
            Intent.ACTION_SHUTDOWN -> {
                repo.onDeviceShuttingDown()
            }

            Intent.ACTION_LOCKED_BOOT_COMPLETED,
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED -> {
                repo.onDeviceBooted(context)
            }

            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED -> {
                val isLocked = repo.evaluateScheduleAndSync(context, notifyTransitions = true)
                if (isLocked) {
                    val remaining = repo.getRemainingLockMillis()
                    if (remaining > 0L) {
                        MidnightScheduler.scheduleNextTransition(
                            context,
                            System.currentTimeMillis() + remaining
                        )
                        LockGuardForegroundService.start(context)
                    }
                }
            }
        }
    }
}
