package com.example.security

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.data.LockRepository

/**
 * Handles scheduled daily transitions:
 * - Unlocks at configured Unlock Time (default 12:00 AM) and opens Edit Window
 * - Automatically locks at configured Auto-Lock Time (default 6:00 AM) with zero bypass
 */
class MidnightUnlockReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val repo = LockRepository.getInstance(context)
        val stillLocked = repo.evaluateScheduleAndSync(context, notifyTransitions = true)
        if (stillLocked) {
            val remaining = repo.getRemainingLockMillis()
            if (remaining > 0L) {
                MidnightScheduler.scheduleNextTransition(
                    context,
                    System.currentTimeMillis() + remaining
                )
            }
        }
    }
}
