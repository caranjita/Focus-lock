package com.example.data

import android.content.Context
import android.content.SharedPreferences
import android.os.Build
import android.os.SystemClock
import com.example.security.DeviceProtectionManager
import com.example.security.LockGuardForegroundService
import com.example.security.LockNotificationHelper
import com.example.security.MidnightScheduler
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.max

/**
 * Single source of truth for Lock state & daily Auto-Lock schedule.
 * Persists in Device-Protected Storage so BootLockReceiver and AccessibilityService
 * enforce blocking immediately after shutdown/reboot (including Direct Boot).
 *
 * Daily cycle (default 6:00 AM Auto-Lock -> 12:00 AM Unlock):
 * - During Locked Window: apps cannot be unchecked, lock cannot be turned off,
 *   schedule timings cannot be edited, uninstall/force-stop/clock/safe-mode are blocked.
 * - During Open Window (12:00 AM - 6:00 AM): apps can be removed from the list,
 *   timings can be changed in Settings, or daily auto-lock can be stopped.
 * - At Auto-Lock time (6:00 AM): locks automatically with zero bypass.
 */
class LockRepository private constructor(appContext: Context) {

    private val storageContext: Context = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
        appContext.createDeviceProtectedStorageContext()
    } else {
        appContext
    }

    private val prefs: SharedPreferences =
        storageContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _lockState = MutableStateFlow(readStateFromPrefs())
    val lockState: StateFlow<LockState> = _lockState.asStateFlow()

    private val prefsListener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ ->
        _lockState.value = readStateFromPrefs()
    }

    init {
        prefs.registerOnSharedPreferenceChangeListener(prefsListener)
    }

    private fun readStateFromPrefs(): LockState {
        val packages = prefs.getStringSet(KEY_BLOCKED_PACKAGES, emptySet())?.toSet() ?: emptySet()
        return LockState(
            isScheduleActive = prefs.getBoolean(KEY_IS_SCHEDULE_ACTIVE, false),
            isArmed = prefs.getBoolean(KEY_IS_ARMED, false),
            autoLockMinutes = prefs.getInt(KEY_AUTO_LOCK_MINUTES, LockState.DEFAULT_AUTO_LOCK_MINUTES),
            unlockMinutes = prefs.getInt(KEY_UNLOCK_MINUTES, LockState.DEFAULT_UNLOCK_MINUTES),
            armedAtWallMs = prefs.getLong(KEY_ARMED_AT_WALL, 0L),
            unlockAtWallMs = prefs.getLong(KEY_UNLOCK_AT_WALL, 0L),
            requiredDurationMs = prefs.getLong(KEY_REQUIRED_DURATION, 0L),
            accumulatedElapsedMs = prefs.getLong(KEY_ACCUMULATED_ELAPSED, 0L),
            lastCheckpointElapsedMs = prefs.getLong(KEY_LAST_CHECKPOINT_ELAPSED, 0L),
            lastSeenWallMs = prefs.getLong(KEY_LAST_SEEN_WALL, 0L),
            survivedReboot = prefs.getBoolean(KEY_SURVIVED_REBOOT, false),
            bootSessionCount = prefs.getInt(KEY_BOOT_SESSION_COUNT, 0),
            blockedPackages = packages,
            blockedAttemptsToday = prefs.getInt(KEY_BLOCKED_ATTEMPTS, 0),
            tamperStopsToday = prefs.getInt(KEY_TAMPER_STOPS, 0),
            lastBlockedLabel = prefs.getString(KEY_LAST_BLOCKED_LABEL, null)
        )
    }

    /**
     * Computes remaining lock duration in milliseconds using BOTH wall clock and monotonic
     * elapsedRealtime() to defeat manual system clock-forward tampering.
     */
    fun getRemainingLockMillis(
        nowWallMs: Long = System.currentTimeMillis(),
        nowElapsedMs: Long = SystemClock.elapsedRealtime()
    ): Long {
        val state = readStateFromPrefs()
        if (!state.isArmed) return 0L

        val wallRemaining = (state.unlockAtWallMs - nowWallMs).coerceAtLeast(0L)

        val monotonicRemaining = if (!state.survivedReboot && nowElapsedMs >= state.lastCheckpointElapsedMs) {
            val totalElapsed = state.accumulatedElapsedMs + (nowElapsedMs - state.lastCheckpointElapsedMs)
            (state.requiredDurationMs - totalElapsed).coerceAtLeast(0L)
        } else if (nowElapsedMs >= state.lastCheckpointElapsedMs && state.lastSeenWallMs > 0L) {
            val wallDelta = nowWallMs - state.lastSeenWallMs
            val elapsedDelta = nowElapsedMs - state.lastCheckpointElapsedMs
            if (wallDelta > elapsedDelta + CLOCK_TAMPER_TOLERANCE_MS) {
                val correctedNow = state.lastSeenWallMs + elapsedDelta
                (state.unlockAtWallMs - correctedNow).coerceAtLeast(0L)
            } else {
                wallRemaining
            }
        } else {
            wallRemaining
        }

        val effective = max(wallRemaining, monotonicRemaining)
        return if (effective <= 5_000L && wallRemaining == 0L && monotonicRemaining <= 60_000L) {
            0L
        } else {
            effective
        }
    }

    /**
     * Core schedule evaluator called on alarms, boot, foreground ticks, and AccessibilityService
     * events. Automatically engages the lock at Auto-Lock time (default 6:00 AM) and
     * automatically opens the edit window at Unlock time (default 12:00 AM).
     */
    @Synchronized
    fun evaluateScheduleAndSync(context: Context, notifyTransitions: Boolean = true): Boolean {
        val state = readStateFromPrefs()
        val nowWall = System.currentTimeMillis()

        // 1. If currently armed/locked, check whether unlock time has genuinely been reached
        if (state.isArmed) {
            val remaining = getRemainingLockMillis(nowWall)
            if (remaining <= 0L) {
                transitionToOpenWindow(context, state, notifyUser = notifyTransitions)
                return false
            }
            return true
        }

        // 2. If not armed, but daily schedule is active with selected apps:
        //    Check if we have entered the Locked Window (e.g. >= 6:00 AM)
        if (state.isScheduleActive && state.blockedPackages.isNotEmpty()) {
            val nowMin = MidnightClock.currentMinutesOfDay(nowWall)
            if (MidnightClock.isInLockedWindow(nowMin, state.autoLockMinutes, state.unlockMinutes)) {
                engageLockNowInternal(
                    context = context,
                    unlockMinutes = state.unlockMinutes,
                    notifyAutoLocked = notifyTransitions
                )
                return true
            } else {
                // Still inside Open Window (e.g. 12:00 AM - 6:00 AM): make sure 6:00 AM alarm is set
                val nextAutoLockMs = MidnightClock.nextOccurrenceMillis(state.autoLockMinutes, nowWall)
                MidnightScheduler.scheduleNextTransition(context, nextAutoLockMs)
            }
        }

        return false
    }

    /**
     * Returns true if blocking is currently enforced. Also evaluates scheduled 6:00 AM auto-lock
     * and 12:00 AM auto-unlock so there is zero loophole even if an alarm was delayed.
     */
    @Synchronized
    fun isCurrentlyLocked(context: Context): Boolean {
        return evaluateScheduleAndSync(context, notifyTransitions = true)
    }

    /**
     * Called when user taps the primary "Start" button.
     * - Activates the persistent daily schedule (auto-locks every day at autoLockMinutes, default 6:00 AM).
     * - If current time is inside the Locked Window (default 6:00 AM - 12:00 AM), locks IMMEDIATELY.
     * - If current time is inside the Open Window (default 12:00 AM - 6:00 AM), arms the upcoming
     *   auto-lock alarm for 6:00 AM while keeping the Open Window editable until 6:00 AM.
     */
    @Synchronized
    fun startDailySchedule(context: Context): StartResult {
        val state = readStateFromPrefs()
        if (state.blockedPackages.isEmpty()) return StartResult.NO_APPS_SELECTED
        if (state.isArmed) return StartResult.ALREADY_LOCKED

        prefs.edit()
            .putBoolean(KEY_IS_SCHEDULE_ACTIVE, true)
            .commit()
        _lockState.value = readStateFromPrefs()

        val nowWall = System.currentTimeMillis()
        val nowMin = MidnightClock.currentMinutesOfDay(nowWall)

        return if (MidnightClock.isInLockedWindow(nowMin, state.autoLockMinutes, state.unlockMinutes)) {
            engageLockNowInternal(
                context = context,
                unlockMinutes = state.unlockMinutes,
                notifyAutoLocked = false
            )
            StartResult.LOCKED_IMMEDIATELY
        } else {
            val nextAutoLockMs = MidnightClock.nextOccurrenceMillis(state.autoLockMinutes, nowWall)
            MidnightScheduler.scheduleNextTransition(context, nextAutoLockMs)
            StartResult.ARMED_FOR_AUTO_LOCK
        }
    }

    /**
     * Optional strict "Lock Now" during the Open Window if user wants to lock early before 6:00 AM.
     * Once engaged, stays locked until the upcoming Unlock Time (default 12:00 AM) with no bypass.
     */
    @Synchronized
    fun lockImmediatelyUntilUnlockTime(context: Context): Boolean {
        val state = readStateFromPrefs()
        if (state.isArmed || state.blockedPackages.isEmpty()) return false

        prefs.edit()
            .putBoolean(KEY_IS_SCHEDULE_ACTIVE, true)
            .commit()
        engageLockNowInternal(
            context = context,
            unlockMinutes = state.unlockMinutes,
            notifyAutoLocked = false
        )
        return true
    }

    @Synchronized
    private fun engageLockNowInternal(
        context: Context,
        unlockMinutes: Int,
        notifyAutoLocked: Boolean
    ) {
        val nowWall = System.currentTimeMillis()
        val nowElapsed = SystemClock.elapsedRealtime()
        val unlockAt = MidnightClock.nextOccurrenceMillis(unlockMinutes, nowWall)
        val requiredDuration = (unlockAt - nowWall).coerceAtLeast(60_000L)

        prefs.edit()
            .putBoolean(KEY_IS_SCHEDULE_ACTIVE, true)
            .putBoolean(KEY_IS_ARMED, true)
            .putLong(KEY_ARMED_AT_WALL, nowWall)
            .putLong(KEY_UNLOCK_AT_WALL, unlockAt)
            .putLong(KEY_REQUIRED_DURATION, requiredDuration)
            .putLong(KEY_ACCUMULATED_ELAPSED, 0L)
            .putLong(KEY_LAST_CHECKPOINT_ELAPSED, nowElapsed)
            .putLong(KEY_LAST_SEEN_WALL, nowWall)
            .putBoolean(KEY_SURVIVED_REBOOT, false)
            .putInt(KEY_BOOT_SESSION_COUNT, 0)
            .putInt(KEY_BLOCKED_ATTEMPTS, 0)
            .putInt(KEY_TAMPER_STOPS, 0)
            .remove(KEY_LAST_BLOCKED_LABEL)
            .commit()

        val updated = readStateFromPrefs()
        _lockState.value = updated

        DeviceProtectionManager.applyLockedRestrictions(context)
        MidnightScheduler.scheduleNextTransition(context, unlockAt)
        LockGuardForegroundService.start(context)
        if (notifyAutoLocked) {
            LockNotificationHelper.showAutoLockedNotification(
                context = context,
                blockedCount = updated.blockedPackages.size,
                autoLockLabel = MidnightClock.formatTimeOfDay(updated.autoLockMinutes),
                unlockLabel = MidnightClock.formatTimeOfDay(updated.unlockMinutes)
            )
        }
    }

    @Synchronized
    private fun transitionToOpenWindow(
        context: Context,
        previousState: LockState,
        notifyUser: Boolean
    ) {
        prefs.edit()
            .putBoolean(KEY_IS_ARMED, false)
            .putLong(KEY_UNLOCK_AT_WALL, 0L)
            .putLong(KEY_REQUIRED_DURATION, 0L)
            .putLong(KEY_ACCUMULATED_ELAPSED, 0L)
            .putBoolean(KEY_SURVIVED_REBOOT, false)
            .commit()

        val updated = readStateFromPrefs()
        _lockState.value = updated

        DeviceProtectionManager.clearLockedRestrictions(context)
        LockGuardForegroundService.stop(context)

        // Schedule next automatic lock at autoLockMinutes (default 6:00 AM) if schedule remains active
        if (updated.isScheduleActive && updated.blockedPackages.isNotEmpty()) {
            val nextAutoLockMs = MidnightClock.nextOccurrenceMillis(updated.autoLockMinutes)
            MidnightScheduler.scheduleNextTransition(context, nextAutoLockMs)
        } else {
            MidnightScheduler.cancelTransition(context)
        }

        if (notifyUser) {
            LockNotificationHelper.showUnlockedNotification(
                context = context,
                unlockLabel = MidnightClock.formatTimeOfDay(previousState.unlockMinutes),
                autoLockLabel = MidnightClock.formatTimeOfDay(previousState.autoLockMinutes)
            )
        }
    }

    /**
     * Stops the daily auto-lock schedule ONLY when NOT currently locked (i.e., during the Open Window).
     * Strictly returns false during a locked session.
     */
    @Synchronized
    fun stopScheduleIfUnlocked(context: Context): Boolean {
        if (isCurrentlyLocked(context)) return false
        prefs.edit()
            .putBoolean(KEY_IS_SCHEDULE_ACTIVE, false)
            .putBoolean(KEY_IS_ARMED, false)
            .commit()
        _lockState.value = readStateFromPrefs()
        MidnightScheduler.cancelTransition(context)
        LockGuardForegroundService.stop(context)
        return true
    }

    /**
     * Updates daily Auto-Lock and Unlock timings ONLY when NOT currently locked.
     * Strictly refused while locked so user cannot bypass lock by moving unlock time.
     */
    @Synchronized
    fun updateScheduleTimings(
        context: Context,
        autoLockMinutes: Int,
        unlockMinutes: Int
    ): TimingUpdateResult {
        if (isCurrentlyLocked(context)) return TimingUpdateResult.BLOCKED_WHILE_LOCKED
        val normLock = ((autoLockMinutes % 1440) + 1440) % 1440
        val normUnlock = ((unlockMinutes % 1440) + 1440) % 1440
        if (normLock == normUnlock) return TimingUpdateResult.SAME_TIME_INVALID

        prefs.edit()
            .putInt(KEY_AUTO_LOCK_MINUTES, normLock)
            .putInt(KEY_UNLOCK_MINUTES, normUnlock)
            .commit()

        val updated = readStateFromPrefs()
        _lockState.value = updated

        // Re-evaluate immediately in case schedule is already active
        if (updated.isScheduleActive && updated.blockedPackages.isNotEmpty()) {
            evaluateScheduleAndSync(context, notifyTransitions = false)
        }
        return TimingUpdateResult.SUCCESS
    }

    /**
     * Records periodic monotonic progress while armed so reboot & clock tamper checks stay accurate.
     */
    @Synchronized
    fun recordHeartbeat(context: Context) {
        val state = readStateFromPrefs()
        if (!state.isArmed) return

        if (getRemainingLockMillis() <= 0L) {
            transitionToOpenWindow(context, state, notifyUser = true)
            return
        }

        val nowElapsed = SystemClock.elapsedRealtime()
        val nowWall = System.currentTimeMillis()
        val deltaElapsed = if (nowElapsed >= state.lastCheckpointElapsedMs) {
            nowElapsed - state.lastCheckpointElapsedMs
        } else {
            0L
        }

        val wallDelta = nowWall - state.lastSeenWallMs
        val safeWall = if (state.lastSeenWallMs == 0L ||
            (wallDelta in 0L..(deltaElapsed + CLOCK_TAMPER_TOLERANCE_MS))
        ) {
            nowWall
        } else {
            state.lastSeenWallMs + deltaElapsed
        }

        prefs.edit()
            .putLong(KEY_ACCUMULATED_ELAPSED, state.accumulatedElapsedMs + deltaElapsed)
            .putLong(KEY_LAST_CHECKPOINT_ELAPSED, nowElapsed)
            .putLong(KEY_LAST_SEEN_WALL, safeWall)
            .commit()

        _lockState.value = readStateFromPrefs()
    }

    @Synchronized
    fun onDeviceShuttingDown() {
        val state = readStateFromPrefs()
        if (!state.isArmed) return
        val nowElapsed = SystemClock.elapsedRealtime()
        val delta = (nowElapsed - state.lastCheckpointElapsedMs).coerceAtLeast(0L)
        prefs.edit()
            .putLong(KEY_ACCUMULATED_ELAPSED, state.accumulatedElapsedMs + delta)
            .putLong(KEY_LAST_CHECKPOINT_ELAPSED, nowElapsed)
            .commit()
    }

    /**
     * Called on BOOT_COMPLETED / LOCKED_BOOT_COMPLETED.
     * Resumes active lock OR immediately auto-locks if boot happened after 6:00 AM!
     */
    @Synchronized
    fun onDeviceBooted(context: Context) {
        val state = readStateFromPrefs()
        val nowWall = System.currentTimeMillis()
        val nowElapsed = SystemClock.elapsedRealtime()

        if (state.isArmed) {
            if (nowWall >= state.unlockAtWallMs && nowWall >= state.armedAtWallMs) {
                // Unlock time passed while phone was powered off
                transitionToOpenWindow(context, state, notifyUser = true)
                // Re-check in case phone booted after the next day's 6:00 AM auto-lock!
                evaluateScheduleAndSync(context, notifyTransitions = true)
                return
            }

            prefs.edit()
                .putBoolean(KEY_SURVIVED_REBOOT, true)
                .putInt(KEY_BOOT_SESSION_COUNT, state.bootSessionCount + 1)
                .putLong(KEY_LAST_CHECKPOINT_ELAPSED, nowElapsed)
                .putLong(KEY_LAST_SEEN_WALL, nowWall)
                .commit()

            _lockState.value = readStateFromPrefs()

            DeviceProtectionManager.applyLockedRestrictions(context)
            MidnightScheduler.scheduleNextTransition(context, state.unlockAtWallMs)
            LockGuardForegroundService.start(context)
        } else if (state.isScheduleActive && state.blockedPackages.isNotEmpty()) {
            // Check if 6:00 AM auto-lock arrived while phone was powered off, or reschedule alarm
            evaluateScheduleAndSync(context, notifyTransitions = true)
        }
    }

    /**
     * Toggles a package in the block list.
     * - While LOCKED (e.g. 6:00 AM - 12:00 AM): packages can ONLY be ADDED; removal is strictly denied!
     * - During OPEN WINDOW (e.g. 12:00 AM - 6:00 AM) or when Schedule OFF: freely adds or removes.
     */
    @Synchronized
    fun toggleBlockedPackage(context: Context, packageName: String): Boolean {
        val currentlyLocked = isCurrentlyLocked(context)
        val state = readStateFromPrefs()
        val updated = state.blockedPackages.toMutableSet()

        if (updated.contains(packageName)) {
            if (currentlyLocked) {
                return false
            }
            updated.remove(packageName)
        } else {
            updated.add(packageName)
        }

        val editor = prefs.edit().putStringSet(KEY_BLOCKED_PACKAGES, updated)
        if (updated.isEmpty() && !currentlyLocked) {
            editor.putBoolean(KEY_IS_SCHEDULE_ACTIVE, false)
            MidnightScheduler.cancelTransition(context)
        }
        editor.commit()
        _lockState.value = readStateFromPrefs()
        return true
    }

    @Synchronized
    fun recordBlockedAppAttempt(appLabel: String) {
        val state = readStateFromPrefs()
        prefs.edit()
            .putInt(KEY_BLOCKED_ATTEMPTS, state.blockedAttemptsToday + 1)
            .putString(KEY_LAST_BLOCKED_LABEL, appLabel)
            .commit()
        _lockState.value = readStateFromPrefs()
    }

    @Synchronized
    fun recordTamperStop(reason: String) {
        val state = readStateFromPrefs()
        prefs.edit()
            .putInt(KEY_TAMPER_STOPS, state.tamperStopsToday + 1)
            .putString(KEY_LAST_BLOCKED_LABEL, reason)
            .commit()
        _lockState.value = readStateFromPrefs()
    }

    enum class StartResult {
        NO_APPS_SELECTED,
        ALREADY_LOCKED,
        LOCKED_IMMEDIATELY,
        ARMED_FOR_AUTO_LOCK
    }

    enum class TimingUpdateResult {
        SUCCESS,
        BLOCKED_WHILE_LOCKED,
        SAME_TIME_INVALID
    }

    companion object {
        private const val PREFS_NAME = "midnight_lock_vault_de"
        private const val KEY_IS_SCHEDULE_ACTIVE = "is_schedule_active"
        private const val KEY_IS_ARMED = "is_armed"
        private const val KEY_AUTO_LOCK_MINUTES = "auto_lock_minutes"
        private const val KEY_UNLOCK_MINUTES = "unlock_minutes"
        private const val KEY_ARMED_AT_WALL = "armed_at_wall"
        private const val KEY_UNLOCK_AT_WALL = "unlock_at_wall"
        private const val KEY_REQUIRED_DURATION = "required_duration"
        private const val KEY_ACCUMULATED_ELAPSED = "accumulated_elapsed"
        private const val KEY_LAST_CHECKPOINT_ELAPSED = "last_checkpoint_elapsed"
        private const val KEY_LAST_SEEN_WALL = "last_seen_wall"
        private const val KEY_SURVIVED_REBOOT = "survived_reboot"
        private const val KEY_BOOT_SESSION_COUNT = "boot_session_count"
        private const val KEY_BLOCKED_PACKAGES = "blocked_packages"
        private const val KEY_BLOCKED_ATTEMPTS = "blocked_attempts"
        private const val KEY_TAMPER_STOPS = "tamper_stops"
        private const val KEY_LAST_BLOCKED_LABEL = "last_blocked_label"

        private const val CLOCK_TAMPER_TOLERANCE_MS = 120_000L

        @Volatile
        private var instance: LockRepository? = null

        fun getInstance(context: Context): LockRepository {
            return instance ?: synchronized(this) {
                instance ?: LockRepository(context.applicationContext).also { instance = it }
            }
        }
    }
}
