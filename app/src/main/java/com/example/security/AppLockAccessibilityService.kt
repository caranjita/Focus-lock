package com.example.security

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.content.pm.PackageManager
import android.os.SystemClock
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import com.example.BlockShieldActivity
import com.example.data.LockRepository
import com.example.data.MidnightClock
import java.util.ArrayDeque

/**
 * Core enforcement engine:
 * 1. Evaluates daily Auto-Lock schedule (default 6:00 AM) on every window event so even if
 *    an OEM delays alarms, blocking kicks in immediately at Auto-Lock time.
 * 2. Immediately intercepts any selected blocked app launch and routes to BlockShieldActivity.
 * 3. Actively guards against bypasses while locked:
 *    - Safe Mode reboot prompts in SystemUI / Android power menu
 *    - Uninstall prompts for Lock
 *    - System Settings Force-Stop / Clear Data / Device Admin / Accessibility disable screens
 *    - System Date & Time tampering screens
 */
class AppLockAccessibilityService : AccessibilityService() {

    private var lastInterceptElapsedMs: Long = 0L

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return
        val eventType = event.eventType
        if (eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED &&
            eventType != AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED
        ) {
            return
        }

        val repo = LockRepository.getInstance(this)
        if (!repo.isCurrentlyLocked(this)) return

        val pkg = event.packageName?.toString() ?: return
        if (pkg == packageName) return

        val state = repo.lockState.value
        val unlockLabel = MidnightClock.formatTimeOfDay(state.unlockMinutes)

        // 1. Direct selected-app blocking
        if (state.blockedPackages.contains(pkg)) {
            if (shouldDebounce()) return
            val appLabel = resolveAppLabel(pkg)
            repo.recordBlockedAppAttempt(appLabel)
            triggerBlockShield(
                targetLabel = appLabel,
                isTamperAttempt = false,
                tamperReason = null
            )
            return
        }

        // 2. Anti-bypass guard: Safe Mode power dialog, Uninstallers, System Settings
        if (isSystemGuardPackage(pkg)) {
            val screenText = collectVisibleTextLowercase(rootInActiveWindow)
            if (screenText.isEmpty()) return

            val tamperReason = detectTamperAttempt(pkg, screenText, unlockLabel)
            if (tamperReason != null) {
                if (shouldDebounce()) return
                repo.recordTamperStop(tamperReason)
                if (pkg == "android" || pkg == "com.android.systemui") {
                    performGlobalAction(GLOBAL_ACTION_BACK)
                }
                triggerBlockShield(
                    targetLabel = tamperReason,
                    isTamperAttempt = true,
                    tamperReason = tamperReason
                )
            }
        }
    }

    override fun onInterrupt() {
        // Nothing to release
    }

    private fun shouldDebounce(): Boolean {
        val now = SystemClock.elapsedRealtime()
        if (now - lastInterceptElapsedMs < 650L) return true
        lastInterceptElapsedMs = now
        return false
    }

    private fun triggerBlockShield(
        targetLabel: String,
        isTamperAttempt: Boolean,
        tamperReason: String?
    ) {
        performGlobalAction(GLOBAL_ACTION_HOME)
        val shieldIntent = Intent(this, BlockShieldActivity::class.java).apply {
            addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP or
                    Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS
            )
            putExtra(BlockShieldActivity.EXTRA_TARGET_LABEL, targetLabel)
            putExtra(BlockShieldActivity.EXTRA_IS_TAMPER, isTamperAttempt)
            putExtra(BlockShieldActivity.EXTRA_TAMPER_REASON, tamperReason)
        }
        try {
            startActivity(shieldIntent)
        } catch (_: Exception) {
            // Already routed to Home screen above
        }
    }

    private fun isSystemGuardPackage(pkg: String): Boolean {
        return pkg == "android" ||
            pkg == "com.android.systemui" ||
            pkg == "com.android.settings" ||
            pkg == "com.android.packageinstaller" ||
            pkg == "com.google.android.packageinstaller" ||
            pkg == "com.samsung.android.packageinstaller" ||
            pkg == "com.miui.securitycenter" ||
            pkg == "com.miui.packageinstaller" ||
            pkg == "com.samsung.android.lool" ||
            pkg == "com.coloros.safecenter" ||
            pkg == "com.oplus.safecenter" ||
            pkg == "com.vivo.permissionmanager" ||
            pkg == "com.oneplus.security"
    }

    private fun detectTamperAttempt(pkg: String, text: String, unlockLabel: String): String? {
        // A. Safe Mode reboot dialog interception (SystemUI / Android power menu)
        if (pkg == "android" || pkg == "com.android.systemui") {
            val isSafeModePrompt = text.contains("safe mode") ||
                text.contains("reboot to safe mode") ||
                text.contains("restart in safe mode") ||
                text.contains("सुरक्षित मोड")
            if (isSafeModePrompt) {
                return "Safe Mode Reboot Blocked"
            }
            return null
        }

        val mentionsSelf = text.contains(packageName.lowercase()) ||
            text.contains("lock app blocker guard") ||
            text.contains("lock uninstall protection") ||
            Regex("\\block\\b").containsMatchIn(text)

        // B. Package Installer uninstall interception
        if (pkg.contains("packageinstaller")) {
            if (mentionsSelf && (text.contains("uninstall") || text.contains("remove"))) {
                return "Uninstall Blocked Until $unlockLabel"
            }
            return null
        }

        // C. Settings & OEM Security Center override interception
        if (mentionsSelf) {
            val isDangerousAction = text.contains("uninstall") ||
                text.contains("force stop") ||
                text.contains("clear storage") ||
                text.contains("clear data") ||
                text.contains("deactivate") ||
                text.contains("device admin") ||
                text.contains("use lock") ||
                text.contains("lock app blocker") ||
                text.contains("stop service")
            if (isDangerousAction) {
                return "App Override / Uninstall Guard"
            }
        }

        // D. Date & Time settings guard (prevents rolling clock forward past unlock time)
        val isDateTimeScreen = (text.contains("date & time") || text.contains("date and time")) &&
            (text.contains("set time") ||
                text.contains("set date") ||
                text.contains("automatic date") ||
                text.contains("set time automatically") ||
                text.contains("time zone"))
        if (isDateTimeScreen) {
            return "Clock Tampering Blocked"
        }

        return null
    }

    private fun collectVisibleTextLowercase(root: AccessibilityNodeInfo?): String {
        if (root == null) return ""
        val sb = StringBuilder(512)
        val queue = ArrayDeque<AccessibilityNodeInfo>()
        queue.add(root)
        var visited = 0

        while (queue.isNotEmpty() && visited < 85) {
            val node = queue.removeFirst()
            visited++
            node.text?.let {
                if (it.isNotBlank()) {
                    sb.append(it).append(' ')
                }
            }
            node.contentDescription?.let {
                if (it.isNotBlank()) {
                    sb.append(it).append(' ')
                }
            }
            val childCount = node.childCount
            for (i in 0 until childCount) {
                val child = node.getChild(i)
                if (child != null) {
                    queue.add(child)
                }
            }
        }
        return sb.toString().lowercase()
    }

    private fun resolveAppLabel(pkg: String): String {
        return try {
            val appInfo = packageManager.getApplicationInfo(pkg, 0)
            packageManager.getApplicationLabel(appInfo).toString()
        } catch (_: PackageManager.NameNotFoundException) {
            pkg
        }
    }
}
