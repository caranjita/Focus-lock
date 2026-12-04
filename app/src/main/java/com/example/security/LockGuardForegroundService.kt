package com.example.security

import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.content.ContextCompat
import com.example.data.LockRepository
import com.example.data.MidnightClock
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class LockGuardForegroundService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var heartbeatJob: Job? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val repo = LockRepository.getInstance(this)
        if (!repo.isCurrentlyLocked(this)) {
            stopSelf()
            return START_NOT_STICKY
        }

        val state = repo.lockState.value
        val remaining = repo.getRemainingLockMillis()
        val notification = LockNotificationHelper.buildGuardNotification(
            context = this,
            blockedCount = state.blockedPackages.size,
            unlockLabel = MidnightClock.formatTimeOfDay(state.unlockMinutes),
            remainingShort = MidnightClock.formatDurationShort(remaining)
        )

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                LockNotificationHelper.NOTIF_ID_GUARD,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            startForeground(LockNotificationHelper.NOTIF_ID_GUARD, notification)
        }

        startHeartbeatLoop()
        return START_STICKY
    }

    private fun startHeartbeatLoop() {
        heartbeatJob?.cancel()
        heartbeatJob = serviceScope.launch {
            val repo = LockRepository.getInstance(this@LockGuardForegroundService)
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            while (isActive) {
                repo.recordHeartbeat(this@LockGuardForegroundService)
                if (!repo.isCurrentlyLocked(this@LockGuardForegroundService)) {
                    stopSelf()
                    break
                }
                val state = repo.lockState.value
                val remaining = repo.getRemainingLockMillis()
                val updatedNotification = LockNotificationHelper.buildGuardNotification(
                    context = this@LockGuardForegroundService,
                    blockedCount = state.blockedPackages.size,
                    unlockLabel = MidnightClock.formatTimeOfDay(state.unlockMinutes),
                    remainingShort = MidnightClock.formatDurationShort(remaining)
                )
                nm?.notify(LockNotificationHelper.NOTIF_ID_GUARD, updatedNotification)
                delay(30_000L)
            }
        }
    }

    override fun onDestroy() {
        heartbeatJob?.cancel()
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        fun start(context: Context) {
            val intent = Intent(context, LockGuardForegroundService::class.java)
            try {
                ContextCompat.startForegroundService(context, intent)
            } catch (_: Exception) {
                // Background start restrictions on certain OEMs; AccessibilityService & BootReceiver stay active.
            }
        }

        fun stop(context: Context) {
            val intent = Intent(context, LockGuardForegroundService::class.java)
            context.stopService(intent)
        }
    }
}
