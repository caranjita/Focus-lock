package com.example.ui

import android.app.Application
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
import android.os.Build
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.InstalledAppInfo
import com.example.data.LockRepository
import com.example.data.LockState
import com.example.data.MidnightClock
import com.example.data.ProtectionStatus
import com.example.security.DeviceProtectionManager
import com.example.security.LockGuardForegroundService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class AppFilterMode {
    ALL,
    SELECTED
}

data class VaultUiState(
    val lockState: LockState = LockState(),
    val protectionStatus: ProtectionStatus = ProtectionStatus(),
    val countdownMillis: Long = 0L,
    val progressFraction: Float = 0f,
    val installedApps: List<InstalledAppInfo> = emptyList(),
    val isLoadingApps: Boolean = true,
    val searchQuery: String = "",
    val filterMode: AppFilterMode = AppFilterMode.ALL,
    val showStartConfirmationDialog: Boolean = false,
    val feedbackMessage: String? = null
) {
    val autoLockTimeLabel: String
        get() = MidnightClock.formatTimeOfDay(lockState.autoLockMinutes)

    val unlockTimeLabel: String
        get() = MidnightClock.formatTimeOfDay(lockState.unlockMinutes)

    val filteredApps: List<InstalledAppInfo>
        get() {
            val q = searchQuery.trim().lowercase()
            return installedApps.filter { app ->
                val matchesFilter = when (filterMode) {
                    AppFilterMode.ALL -> true
                    AppFilterMode.SELECTED -> app.isSelected
                }
                val matchesQuery = q.isEmpty() ||
                    app.label.lowercase().contains(q) ||
                    app.packageName.lowercase().contains(q)
                matchesFilter && matchesQuery
            }
        }
}

class MidnightLockViewModel(application: Application) : AndroidViewModel(application) {

    private val appContext = application.applicationContext
    private val repository = LockRepository.getInstance(appContext)

    private val _uiState = MutableStateFlow(VaultUiState())
    val uiState: StateFlow<VaultUiState> = _uiState.asStateFlow()

    init {
        observeLockState()
        refreshSystemStatus()
        loadInstalledApps()
        startTicker()
    }

    private fun observeLockState() {
        viewModelScope.launch {
            repository.lockState.collect { lockState ->
                _uiState.update { current ->
                    val updatedApps = current.installedApps.map { app ->
                        val selected = lockState.blockedPackages.contains(app.packageName)
                        app.copy(
                            isSelected = selected,
                            isLockedInSession = lockState.isArmed && selected
                        )
                    }
                    current.copy(
                        lockState = lockState,
                        installedApps = updatedApps
                    )
                }
                updateCountdownTick()
            }
        }
    }

    private fun startTicker() {
        viewModelScope.launch {
            while (isActive) {
                repository.evaluateScheduleAndSync(appContext, notifyTransitions = true)
                updateCountdownTick()
                delay(1_000L)
            }
        }
    }

    private fun updateCountdownTick() {
        val nowWall = System.currentTimeMillis()
        val state = repository.lockState.value

        when {
            state.isArmed -> {
                val remaining = repository.getRemainingLockMillis(nowWall)
                val total = state.requiredDurationMs.coerceAtLeast(1L)
                val progress = (1f - (remaining.toFloat() / total.toFloat())).coerceIn(0f, 1f)
                _uiState.update {
                    it.copy(
                        countdownMillis = remaining,
                        progressFraction = progress
                    )
                }
            }

            state.isScheduleActive -> {
                // In Open Window (e.g., 12:00 AM - 6:00 AM): count down live to Auto-Lock (6:00 AM)
                val nextAutoLockMs = MidnightClock.nextOccurrenceMillis(state.autoLockMinutes, nowWall)
                val remaining = (nextAutoLockMs - nowWall).coerceAtLeast(0L)
                val openWindowTotalMs = (
                    MidnightClock.openWindowDurationMinutes(
                        state.autoLockMinutes,
                        state.unlockMinutes
                    ) * 60_000L
                    ).coerceAtLeast(1L)
                val progress = (1f - (remaining.toFloat() / openWindowTotalMs.toFloat())).coerceIn(0f, 1f)
                _uiState.update {
                    it.copy(
                        countdownMillis = remaining,
                        progressFraction = progress
                    )
                }
            }

            else -> {
                // Schedule OFF: preview time until next Unlock or Auto-Lock boundary
                val nowMin = MidnightClock.currentMinutesOfDay(nowWall)
                val targetMin = if (MidnightClock.isInLockedWindow(
                        nowMin,
                        state.autoLockMinutes,
                        state.unlockMinutes
                    )
                ) {
                    state.unlockMinutes
                } else {
                    state.autoLockMinutes
                }
                val nextBoundary = MidnightClock.nextOccurrenceMillis(targetMin, nowWall)
                _uiState.update {
                    it.copy(
                        countdownMillis = (nextBoundary - nowWall).coerceAtLeast(0L),
                        progressFraction = 0f
                    )
                }
            }
        }
    }

    fun refreshSystemStatus() {
        val status = DeviceProtectionManager.getProtectionStatus(appContext)
        val isLocked = repository.evaluateScheduleAndSync(appContext, notifyTransitions = true)
        if (isLocked) {
            LockGuardForegroundService.start(appContext)
        }
        _uiState.update { it.copy(protectionStatus = status) }
        updateCountdownTick()
    }

    fun loadInstalledApps() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingApps = true) }
            val apps = withContext(Dispatchers.IO) {
                queryLaunchableApps()
            }
            _uiState.update {
                it.copy(
                    installedApps = apps,
                    isLoadingApps = false
                )
            }
        }
    }

    private fun queryLaunchableApps(): List<InstalledAppInfo> {
        val pm = appContext.packageManager
        val mainIntent = Intent(Intent.ACTION_MAIN, null).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }

        val resolveInfos: List<ResolveInfo> = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentActivities(
                mainIntent,
                PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_ALL.toLong())
            )
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(mainIntent, 0)
        }

        val homeIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        val defaultLauncherPkg = pm.resolveActivity(homeIntent, PackageManager.MATCH_DEFAULT_ONLY)
            ?.activityInfo?.packageName

        val excludedPackages = setOfNotNull(
            appContext.packageName,
            defaultLauncherPkg,
            "com.android.systemui",
            "com.android.phone",
            "com.android.dialer",
            "com.google.android.dialer",
            "com.android.emergency"
        )

        val currentState = repository.lockState.value
        val seen = HashSet<String>()
        val result = ArrayList<InstalledAppInfo>()

        for (info in resolveInfos) {
            val pkg = info.activityInfo?.packageName ?: continue
            if (pkg in excludedPackages || !seen.add(pkg)) continue
            val label = info.loadLabel(pm)?.toString()?.takeIf { it.isNotBlank() } ?: pkg
            val icon = try {
                info.loadIcon(pm)
            } catch (_: Exception) {
                null
            }
            val selected = currentState.blockedPackages.contains(pkg)
            result.add(
                InstalledAppInfo(
                    packageName = pkg,
                    label = label,
                    icon = icon,
                    isSelected = selected,
                    isLockedInSession = currentState.isArmed && selected
                )
            )
        }

        return result.sortedWith(
            compareByDescending<InstalledAppInfo> { it.isSelected }
                .thenBy { it.label.lowercase() }
        )
    }

    fun onSearchQueryChange(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
    }

    fun onFilterModeChange(mode: AppFilterMode) {
        _uiState.update { it.copy(filterMode = mode) }
    }

    fun onToggleApp(packageName: String) {
        val changed = repository.toggleBlockedPackage(appContext, packageName)
        if (!changed) {
            val state = repository.lockState.value
            val unlockLabel = MidnightClock.formatTimeOfDay(state.unlockMinutes)
            val lockLabel = MidnightClock.formatTimeOfDay(state.autoLockMinutes)
            _uiState.update {
                it.copy(
                    feedbackMessage = "Locked — selected apps can only be removed between $unlockLabel and $lockLabel."
                )
            }
        }
    }

    fun requestStartConfirmation() {
        val state = repository.lockState.value
        if (state.isArmed) return
        if (state.blockedPackages.isEmpty()) {
            _uiState.update {
                it.copy(feedbackMessage = "Select at least one app in the Apps tab first.")
            }
            return
        }
        _uiState.update { it.copy(showStartConfirmationDialog = true) }
    }

    fun dismissStartConfirmation() {
        _uiState.update { it.copy(showStartConfirmationDialog = false) }
    }

    fun confirmStartSchedule() {
        _uiState.update { it.copy(showStartConfirmationDialog = false) }
        val state = repository.lockState.value
        val autoLockLabel = MidnightClock.formatTimeOfDay(state.autoLockMinutes)
        val unlockLabel = MidnightClock.formatTimeOfDay(state.unlockMinutes)

        when (repository.startDailySchedule(appContext)) {
            LockRepository.StartResult.LOCKED_IMMEDIATELY -> {
                refreshSystemStatus()
                _uiState.update {
                    it.copy(
                        feedbackMessage = "Locked until $unlockLabel. Daily auto-lock set for $autoLockLabel."
                    )
                }
            }

            LockRepository.StartResult.ARMED_FOR_AUTO_LOCK -> {
                refreshSystemStatus()
                _uiState.update {
                    it.copy(
                        feedbackMessage = "Schedule started — Open Window active now, auto-locks at $autoLockLabel."
                    )
                }
            }

            LockRepository.StartResult.NO_APPS_SELECTED -> {
                _uiState.update {
                    it.copy(feedbackMessage = "Select at least one app first.")
                }
            }

            LockRepository.StartResult.ALREADY_LOCKED -> Unit
        }
    }

    fun lockNowDuringOpenWindow() {
        val locked = repository.lockImmediatelyUntilUnlockTime(appContext)
        if (locked) {
            val unlockLabel = MidnightClock.formatTimeOfDay(repository.lockState.value.unlockMinutes)
            refreshSystemStatus()
            _uiState.update {
                it.copy(feedbackMessage = "Locked early until $unlockLabel.")
            }
        }
    }

    fun updateScheduleTimings(autoLockMinutes: Int, unlockMinutes: Int) {
        when (repository.updateScheduleTimings(appContext, autoLockMinutes, unlockMinutes)) {
            LockRepository.TimingUpdateResult.SUCCESS -> {
                val lockLabel = MidnightClock.formatTimeOfDay(autoLockMinutes)
                val unlockLabel = MidnightClock.formatTimeOfDay(unlockMinutes)
                refreshSystemStatus()
                _uiState.update {
                    it.copy(
                        feedbackMessage = "Schedule updated: Auto-Lock $lockLabel · Unlock $unlockLabel."
                    )
                }
            }

            LockRepository.TimingUpdateResult.BLOCKED_WHILE_LOCKED -> {
                val unlockLabel = MidnightClock.formatTimeOfDay(repository.lockState.value.unlockMinutes)
                _uiState.update {
                    it.copy(feedbackMessage = "Timings are locked until $unlockLabel.")
                }
            }

            LockRepository.TimingUpdateResult.SAME_TIME_INVALID -> {
                _uiState.update {
                    it.copy(feedbackMessage = "Auto-Lock time and Unlock time cannot be identical.")
                }
            }
        }
    }

    fun stopDailyScheduleIfUnlocked() {
        val stopped = repository.stopScheduleIfUnlocked(appContext)
        if (stopped) {
            refreshSystemStatus()
            _uiState.update {
                it.copy(feedbackMessage = "Daily auto-lock schedule stopped.")
            }
        } else {
            val unlockLabel = MidnightClock.formatTimeOfDay(repository.lockState.value.unlockMinutes)
            _uiState.update {
                it.copy(feedbackMessage = "Cannot stop schedule while locked until $unlockLabel.")
            }
        }
    }

    fun deactivateDeviceAdminIfUnlocked() {
        val isLocked = repository.isCurrentlyLocked(appContext)
        if (isLocked) {
            val unlockLabel = MidnightClock.formatTimeOfDay(repository.lockState.value.unlockMinutes)
            _uiState.update {
                it.copy(feedbackMessage = "Device Admin cannot be deactivated until $unlockLabel.")
            }
            return
        }
        val removed = DeviceProtectionManager.removeDeviceAdminIfUnlocked(appContext, isLocked)
        refreshSystemStatus()
        if (removed) {
            _uiState.update {
                it.copy(feedbackMessage = "Uninstall protection deactivated.")
            }
        }
    }

    fun clearFeedback() {
        _uiState.update { it.copy(feedbackMessage = null) }
    }
}
