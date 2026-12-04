package com.example.security

import android.app.admin.DeviceAdminReceiver
import android.content.Context
import android.content.Intent
import com.example.R
import com.example.data.LockRepository

class LockDeviceAdminReceiver : DeviceAdminReceiver() {

    override fun onDisableRequested(context: Context, intent: Intent): CharSequence {
        val repo = LockRepository.getInstance(context)
        return if (repo.isCurrentlyLocked(context)) {
            context.getString(R.string.device_admin_disable_warning)
        } else {
            super.onDisableRequested(context, intent)
                ?: context.getString(R.string.device_admin_disable_warning)
        }
    }

    override fun onEnabled(context: Context, intent: Intent) {
        super.onEnabled(context, intent)
        val repo = LockRepository.getInstance(context)
        if (repo.isCurrentlyLocked(context)) {
            DeviceProtectionManager.applyLockedRestrictions(context)
        }
    }
}
