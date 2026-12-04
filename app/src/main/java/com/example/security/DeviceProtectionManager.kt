package com.example.security

import android.Manifest
import android.accessibilityservice.AccessibilityServiceInfo
import android.annotation.SuppressLint
import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.os.UserManager
import android.provider.Settings
import android.view.accessibility.AccessibilityManager
import androidx.core.content.ContextCompat
import com.example.R
import com.example.data.ProtectionStatus

object DeviceProtectionManager {

    fun getAdminComponent(context: Context): ComponentName {
        return ComponentName(context, LockDeviceAdminReceiver::class.java)
    }

    fun getDeviceOwnerAdbCommand(context: Context): String {
        val component = getAdminComponent(context).flattenToShortString()
        return "adb shell dpm set-device-owner $component"
    }

    fun getProtectionStatus(context: Context): ProtectionStatus {
        val dpm = context.getSystemService(Context.DEVICE_POLICY_SERVICE) as? DevicePolicyManager
        val adminComponent = getAdminComponent(context)
        val isDeviceAdmin = dpm?.isAdminActive(adminComponent) == true
        val isDeviceOwner = dpm?.isDeviceOwnerApp(context.packageName) == true
        val isSafeBootRestricted = if (isDeviceOwner && dpm != null) {
            try {
                dpm.getUserRestrictions(adminComponent)
                    .getBoolean(UserManager.DISALLOW_SAFE_BOOT, false)
            } catch (_: SecurityException) {
                false
            }
        } else {
            false
        }

        val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
        val isBatteryIgnored = pm?.isIgnoringBatteryOptimizations(context.packageName) == true

        val isNotifGranted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }

        return ProtectionStatus(
            isAccessibilityEnabled = isAccessibilityServiceEnabled(context),
            isDeviceAdminActive = isDeviceAdmin,
            isDeviceOwnerActive = isDeviceOwner,
            isBatteryOptimizationIgnored = isBatteryIgnored,
            isNotificationGranted = isNotifGranted,
            isSafeBootRestrictedByDpm = isSafeBootRestricted
        )
    }

    fun isAccessibilityServiceEnabled(context: Context): Boolean {
        val am = context.getSystemService(Context.ACCESSIBILITY_SERVICE) as? AccessibilityManager
            ?: return false
        val enabledServices = am.getEnabledAccessibilityServiceList(
            AccessibilityServiceInfo.FEEDBACK_ALL_MASK
        )
        val expectedClass = AppLockAccessibilityService::class.java.name
        if (enabledServices.any { info ->
                val svc = info.resolveInfo?.serviceInfo
                svc != null && svc.packageName == context.packageName && svc.name == expectedClass
            }
        ) {
            return true
        }

        // Fallback check via Settings.Secure string
        val expectedComponent = ComponentName(context, AppLockAccessibilityService::class.java)
            .flattenToString()
        val enabledSetting = Settings.Secure.getString(
            context.contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        ) ?: return false

        return enabledSetting.split(':').any { entry ->
            entry.equals(expectedComponent, ignoreCase = true) ||
                entry.equals(
                    ComponentName(context, AppLockAccessibilityService::class.java)
                        .flattenToShortString(),
                    ignoreCase = true
                )
        }
    }

    /**
     * Enforces OS-level hardware Safe Mode lock, clock tamper lock, and uninstall block
     * when the app is provisioned as Device Owner.
     */
    fun applyLockedRestrictions(context: Context) {
        val dpm = context.getSystemService(Context.DEVICE_POLICY_SERVICE) as? DevicePolicyManager
            ?: return
        val admin = getAdminComponent(context)
        if (!dpm.isDeviceOwnerApp(context.packageName)) return

        try {
            dpm.addUserRestriction(admin, UserManager.DISALLOW_SAFE_BOOT)
            dpm.addUserRestriction(admin, UserManager.DISALLOW_CONFIG_DATE_TIME)
            dpm.addUserRestriction(admin, UserManager.DISALLOW_UNINSTALL_APPS)
            dpm.setUninstallBlocked(admin, context.packageName, true)
        } catch (_: SecurityException) {
            // Gracefully ignore if OEM restricts specific policy flags
        }
    }

    /**
     * Releases OS-level Device Owner restrictions at 12:00 AM midnight unlock.
     */
    fun clearLockedRestrictions(context: Context) {
        val dpm = context.getSystemService(Context.DEVICE_POLICY_SERVICE) as? DevicePolicyManager
            ?: return
        val admin = getAdminComponent(context)
        if (!dpm.isDeviceOwnerApp(context.packageName)) return

        try {
            dpm.clearUserRestriction(admin, UserManager.DISALLOW_SAFE_BOOT)
            dpm.clearUserRestriction(admin, UserManager.DISALLOW_CONFIG_DATE_TIME)
            dpm.clearUserRestriction(admin, UserManager.DISALLOW_UNINSTALL_APPS)
            dpm.setUninstallBlocked(admin, context.packageName, false)
        } catch (_: SecurityException) {
            // Ignore
        }
    }

    /**
     * Allows user to deactivate Device Admin ONLY when the vault is disarmed.
     */
    fun removeDeviceAdminIfUnlocked(context: Context, isCurrentlyLocked: Boolean): Boolean {
        if (isCurrentlyLocked) return false
        val dpm = context.getSystemService(Context.DEVICE_POLICY_SERVICE) as? DevicePolicyManager
            ?: return false
        val admin = getAdminComponent(context)
        if (dpm.isAdminActive(admin)) {
            dpm.removeActiveAdmin(admin)
            return true
        }
        return false
    }

    fun createEnableDeviceAdminIntent(context: Context): Intent {
        return Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN).apply {
            putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN, getAdminComponent(context))
            putExtra(
                DevicePolicyManager.EXTRA_ADD_EXPLANATION,
                context.getString(R.string.device_admin_description)
            )
        }
    }

    fun createAccessibilitySettingsIntent(): Intent {
        return Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    @SuppressLint("BatteryLife")
    fun createIgnoreBatteryOptimizationsIntent(context: Context): Intent {
        return Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
            data = Uri.parse("package:${context.packageName}")
        }
    }
}
