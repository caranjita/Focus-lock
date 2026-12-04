package com.example.data

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

object MidnightClock {

    /**
     * Current minute of the local day in [0, 1439].
     */
    fun currentMinutesOfDay(nowMillis: Long = System.currentTimeMillis()): Int {
        val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }
        return cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
    }

    /**
     * Returns true if [nowMinutes] falls inside the daily locked window
     * [autoLockMinutes, unlockMinutes), properly handling wrap-around across midnight
     * (e.g. 6:00 AM -> 12:00 AM where start = 360, end = 0).
     */
    fun isInLockedWindow(
        nowMinutes: Int,
        autoLockMinutes: Int,
        unlockMinutes: Int
    ): Boolean {
        if (autoLockMinutes == unlockMinutes) return false
        return if (autoLockMinutes < unlockMinutes) {
            nowMinutes in autoLockMinutes until unlockMinutes
        } else {
            nowMinutes >= autoLockMinutes || nowMinutes < unlockMinutes
        }
    }

    /**
     * Returns the exact epoch milliseconds for the next occurrence of [targetMinutesOfDay]
     * strictly after [nowMillis].
     */
    fun nextOccurrenceMillis(
        targetMinutesOfDay: Int,
        nowMillis: Long = System.currentTimeMillis()
    ): Long {
        val normalized = ((targetMinutesOfDay % 1440) + 1440) % 1440
        val hour = normalized / 60
        val minute = normalized % 60
        val cal = Calendar.getInstance().apply {
            timeInMillis = nowMillis
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (timeInMillis <= nowMillis) {
                add(Calendar.DAY_OF_YEAR, 1)
            }
        }
        return cal.timeInMillis
    }

    /**
     * Total locked window length in minutes (e.g. 6:00 AM -> 12:00 AM = 1080 min = 18h).
     */
    fun lockedWindowDurationMinutes(autoLockMinutes: Int, unlockMinutes: Int): Int {
        val diff = unlockMinutes - autoLockMinutes
        return if (diff > 0) diff else diff + 1440
    }

    /**
     * Total open edit window length in minutes (e.g. 12:00 AM -> 6:00 AM = 360 min = 6h).
     */
    fun openWindowDurationMinutes(autoLockMinutes: Int, unlockMinutes: Int): Int {
        return (1440 - lockedWindowDurationMinutes(autoLockMinutes, unlockMinutes)).coerceAtLeast(0)
    }

    /**
     * Formats minute-of-day (e.g. 0 -> "12:00 AM", 360 -> "6:00 AM", 1350 -> "10:30 PM").
     */
    fun formatTimeOfDay(minutesOfDay: Int): String {
        val normalized = ((minutesOfDay % 1440) + 1440) % 1440
        val hour24 = normalized / 60
        val minute = normalized % 60
        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, hour24)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return SimpleDateFormat("h:mm a", Locale.US).format(cal.time)
    }

    /**
     * Formats milliseconds into HH:MM:SS monospace countdown string.
     */
    fun formatCountdown(remainingMs: Long): String {
        val safeMs = remainingMs.coerceAtLeast(0L)
        val totalSeconds = safeMs / 1000L
        val hours = totalSeconds / 3600L
        val minutes = (totalSeconds % 3600L) / 60L
        val seconds = totalSeconds % 60L
        return String.format(Locale.US, "%02d:%02d:%02d", hours, minutes, seconds)
    }

    /**
     * Formats duration like "6h 42m" or "14m".
     */
    fun formatDurationShort(remainingMs: Long): String {
        val safeMs = remainingMs.coerceAtLeast(0L)
        val totalMinutes = (safeMs + 59_999L) / 60_000L
        val hours = totalMinutes / 60L
        val minutes = totalMinutes % 60L
        return when {
            hours > 0 && minutes > 0 -> "${hours}h ${minutes}m"
            hours > 0 -> "${hours}h"
            else -> "${minutes}m"
        }
    }

    fun formatDurationMinutes(totalMinutes: Int): String {
        val safe = totalMinutes.coerceAtLeast(0)
        val h = safe / 60
        val m = safe % 60
        return when {
            h > 0 && m > 0 -> "${h}h ${m}m"
            h > 0 -> "${h}h"
            else -> "${m}m"
        }
    }

    fun formatUnlockLabel(unlockWallMs: Long): String {
        val formatter = SimpleDateFormat("h:mm a, EEE d MMM", Locale.getDefault())
        return formatter.format(Date(unlockWallMs))
    }
}
