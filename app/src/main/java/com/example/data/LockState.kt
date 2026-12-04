package com.example.data

import android.graphics.drawable.Drawable

data class LockState(
    val isScheduleActive: Boolean = false,
    val isArmed: Boolean = false,
    val autoLockMinutes: Int = DEFAULT_AUTO_LOCK_MINUTES, // 6:00 AM
    val unlockMinutes: Int = DEFAULT_UNLOCK_MINUTES,       // 12:00 AM
    val armedAtWallMs: Long = 0L,
    val unlockAtWallMs: Long = 0L,
    val requiredDurationMs: Long = 0L,
    val accumulatedElapsedMs: Long = 0L,
    val lastCheckpointElapsedMs: Long = 0L,
    val lastSeenWallMs: Long = 0L,
    val survivedReboot: Boolean = false,
    val bootSessionCount: Int = 0,
    val blockedPackages: Set<String> = emptySet(),
    val blockedAttemptsToday: Int = 0,
    val tamperStopsToday: Int = 0,
    val lastBlockedLabel: String? = null
) {
    val isInOpenWindow: Boolean
        get() = isScheduleActive && !isArmed

    companion object {
        const val DEFAULT_AUTO_LOCK_MINUTES = 6 * 60 // 06:00 AM
        const val DEFAULT_UNLOCK_MINUTES = 0         // 12:00 AM
    }
}

data class InstalledAppInfo(
    val packageName: String,
    val label: String,
    val icon: Drawable?,
    val isSelected: Boolean,
    val isLockedInSession: Boolean
)

data class ProtectionStatus(
    val isAccessibilityEnabled: Boolean = false,
    val isDeviceAdminActive: Boolean = false,
    val isDeviceOwnerActive: Boolean = false,
    val isBatteryOptimizationIgnored: Boolean = false,
    val isNotificationGranted: Boolean = true,
    val isSafeBootRestrictedByDpm: Boolean = false
) {
    val activeLayerCount: Int
        get() {
            var count = 1 // Reboot & Direct-Boot persistence is always built-in
            if (isAccessibilityEnabled) count++
            if (isDeviceAdminActive) count++
            if (isBatteryOptimizationIgnored) count++
            if (isDeviceOwnerActive) count++
            return count
        }

    val coreReady: Boolean
        get() = isAccessibilityEnabled && isDeviceAdminActive
}
