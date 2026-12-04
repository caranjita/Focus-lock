package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessibilityNew
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.security.DeviceProtectionManager
import com.example.ui.VaultUiState
import com.example.ui.theme.AmberFlare
import com.example.ui.theme.EmeraldReady
import com.example.ui.theme.ObsidianBorder
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.ObsidianSurfaceHigh
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.ShieldCyan

@Composable
fun ShieldScreen(
    uiState: VaultUiState,
    onOpenAccessibilitySettings: () -> Unit,
    onEnableDeviceAdmin: () -> Unit,
    onDeactivateDeviceAdmin: () -> Unit,
    onRequestBatteryExemption: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val status = uiState.protectionStatus
    val isArmed = uiState.lockState.isArmed
    val adbCommand = remember(context) { DeviceProtectionManager.getDeviceOwnerAdbCommand(context) }
    var showAdbGuide by remember { mutableStateOf(false) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianVoid),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 600.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Column {
                Text(
                    text = stringResource(R.string.shield_title),
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = stringResource(R.string.shield_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Overall Defense Readiness Bar
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = ObsidianSurface),
                border = BorderStroke(1.dp, ObsidianBorder)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Defense Readiness",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = "${status.activeLayerCount} / 5 ACTIVE",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (status.coreReady) EmeraldReady else AmberFlare
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    LinearProgressIndicator(
                        progress = { status.activeLayerCount / 5f },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp),
                        color = if (status.coreReady) EmeraldReady else AmberFlare,
                        trackColor = ObsidianSurfaceHigh,
                        strokeCap = StrokeCap.Round
                    )
                }
            }

            // Layer 1: Accessibility Blocker + Tamper & Safe Mode Dialog Guard
            ShieldLayerCard(
                icon = Icons.Filled.AccessibilityNew,
                title = stringResource(R.string.layer_accessibility_title),
                description = stringResource(R.string.layer_accessibility_desc),
                isActive = status.isAccessibilityEnabled,
                inactiveBadge = stringResource(R.string.badge_required),
                inactiveAccent = AmberFlare,
                actionLabel = if (!status.isAccessibilityEnabled) stringResource(R.string.action_enable) else null,
                actionTestTag = "enable_accessibility_button",
                onActionClick = onOpenAccessibilitySettings
            )

            // Layer 2: Device Admin Uninstall Protection
            ShieldLayerCard(
                icon = Icons.Filled.AdminPanelSettings,
                title = stringResource(R.string.layer_admin_title),
                description = stringResource(R.string.layer_admin_desc),
                isActive = status.isDeviceAdminActive,
                inactiveBadge = stringResource(R.string.badge_required),
                inactiveAccent = AmberFlare,
                actionLabel = if (!status.isDeviceAdminActive) stringResource(R.string.action_enable) else null,
                actionTestTag = "enable_device_admin_button",
                onActionClick = onEnableDeviceAdmin,
                extraFooter = {
                    if (status.isDeviceAdminActive && !isArmed) {
                        Spacer(modifier = Modifier.height(10.dp))
                        OutlinedButton(
                            onClick = onDeactivateDeviceAdmin,
                            modifier = Modifier.testTag("deactivate_admin_button"),
                            border = BorderStroke(1.dp, ObsidianBorder)
                        ) {
                            Text(
                                text = stringResource(R.string.action_deactivate_admin),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else if (status.isDeviceAdminActive && isArmed) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = stringResource(R.string.admin_locked_until_midnight),
                            style = MaterialTheme.typography.bodySmall,
                            color = AmberFlare
                        )
                    }
                }
            )

            // Layer 3: Shutdown & Reboot Persistence (Built-In)
            ShieldLayerCard(
                icon = Icons.Filled.PowerSettingsNew,
                title = stringResource(R.string.layer_reboot_title),
                description = stringResource(R.string.layer_reboot_desc),
                isActive = true,
                activeBadge = stringResource(R.string.badge_protected),
                inactiveBadge = "",
                inactiveAccent = ShieldCyan,
                actionLabel = null,
                actionTestTag = "reboot_layer_card",
                onActionClick = {}
            )

            // Layer 4: Battery Optimization Exemption
            ShieldLayerCard(
                icon = Icons.Filled.BatteryChargingFull,
                title = stringResource(R.string.layer_battery_title),
                description = stringResource(R.string.layer_battery_desc),
                isActive = status.isBatteryOptimizationIgnored,
                inactiveBadge = stringResource(R.string.badge_recommended),
                inactiveAccent = ShieldCyan,
                actionLabel = if (!status.isBatteryOptimizationIgnored) stringResource(R.string.action_enable) else null,
                actionTestTag = "enable_battery_exemption_button",
                onActionClick = onRequestBatteryExemption
            )

            // Layer 5: Kernel-Level Hardware Safe Mode Lock (Device Owner DISALLOW_SAFE_BOOT)
            ShieldLayerCard(
                icon = Icons.Filled.Security,
                title = stringResource(R.string.layer_safe_mode_title),
                description = stringResource(R.string.layer_safe_mode_desc),
                isActive = status.isDeviceOwnerActive,
                activeBadge = if (status.isSafeBootRestrictedByDpm) "SAFE BOOT LOCKED" else "DEVICE OWNER",
                inactiveBadge = stringResource(R.string.badge_advanced),
                inactiveAccent = ShieldCyan,
                actionLabel = null,
                actionTestTag = "safe_mode_layer_card",
                onActionClick = {},
                extraFooter = {
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedButton(
                        onClick = { showAdbGuide = !showAdbGuide },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("toggle_adb_guide_button"),
                        border = BorderStroke(1.dp, ObsidianBorder)
                    ) {
                        Text(
                            text = if (showAdbGuide) "Hide Hardware Safe Mode Setup" else "Setup Hardware Safe Mode Lock (ADB)",
                            color = ShieldCyan
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Icon(
                            imageVector = if (showAdbGuide) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                            contentDescription = null,
                            tint = ShieldCyan,
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    AnimatedVisibility(visible = showAdbGuide) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 10.dp)
                        ) {
                            Text(
                                text = "Android blocks hardware-button Safe Mode via DISALLOW_SAFE_BOOT only when provisioned as Device Owner (while Accessibility already blocks in-OS Safe Mode power prompts). Run once via USB debugging:",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Surface(
                                color = ObsidianVoid,
                                shape = MaterialTheme.shapes.small,
                                border = BorderStroke(1.dp, ObsidianBorder),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = adbCommand,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = EmeraldReady,
                                    modifier = Modifier.padding(12.dp)
                                )
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            Button(
                                onClick = {
                                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                    clipboard?.setPrimaryClip(
                                        ClipData.newPlainText("Lock Device Owner ADB", adbCommand)
                                    )
                                    Toast.makeText(
                                        context,
                                        context.getString(R.string.adb_copied_toast),
                                        Toast.LENGTH_SHORT
                                    ).show()
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = ShieldCyan,
                                    contentColor = ObsidianVoid
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("copy_adb_command_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.ContentCopy,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(text = stringResource(R.string.action_copy_adb))
                            }
                        }
                    }
                }
            )

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
private fun ShieldLayerCard(
    icon: ImageVector,
    title: String,
    description: String,
    isActive: Boolean,
    activeBadge: String = stringResource(R.string.badge_active),
    inactiveBadge: String,
    inactiveAccent: Color,
    actionLabel: String?,
    actionTestTag: String,
    onActionClick: () -> Unit,
    extraFooter: (@Composable () -> Unit)? = null
) {
    val badgeColor = if (isActive) EmeraldReady else inactiveAccent
    val badgeText = if (isActive) activeBadge else inactiveBadge

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = ObsidianSurface),
        border = BorderStroke(
            width = 1.dp,
            color = if (isActive) EmeraldReady.copy(alpha = 0.35f) else ObsidianBorder
        )
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = badgeColor.copy(alpha = 0.14f),
                    modifier = Modifier.size(42.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (isActive) Icons.Filled.CheckCircle else icon,
                            contentDescription = null,
                            tint = badgeColor,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }

                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Surface(
                            color = badgeColor.copy(alpha = 0.16f),
                            shape = MaterialTheme.shapes.small
                        ) {
                            Text(
                                text = badgeText,
                                style = MaterialTheme.typography.labelSmall,
                                color = badgeColor,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    Text(
                        text = description,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (actionLabel != null) {
                Spacer(modifier = Modifier.height(12.dp))
                Button(
                    onClick = onActionClick,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag(actionTestTag),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = inactiveAccent,
                        contentColor = ObsidianVoid
                    )
                ) {
                    Text(text = actionLabel, style = MaterialTheme.typography.labelLarge)
                }
            }

            extraFooter?.invoke()
        }
    }
}
