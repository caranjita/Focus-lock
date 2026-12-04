package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.GppGood
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import com.example.R
import com.example.data.InstalledAppInfo
import com.example.data.MidnightClock
import com.example.ui.VaultUiState
import com.example.ui.components.VaultDialCanvas
import com.example.ui.theme.AmberFlare
import com.example.ui.theme.CrimsonLock
import com.example.ui.theme.EmeraldReady
import com.example.ui.theme.ObsidianBorder
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.ObsidianSurfaceHigh
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.ShieldCyan

@Composable
fun VaultDashboardScreen(
    uiState: VaultUiState,
    onStartClick: () -> Unit,
    onConfirmStart: () -> Unit,
    onDismissStartDialog: () -> Unit,
    onLockEarlyClick: () -> Unit,
    onOpenAppsTab: () -> Unit,
    onOpenShieldTab: () -> Unit,
    onOpenSettingsTab: () -> Unit,
    modifier: Modifier = Modifier
) {
    val lockState = uiState.lockState
    val isArmed = lockState.isArmed
    val isOpenWindow = lockState.isInOpenWindow
    val autoLockLabel = uiState.autoLockTimeLabel
    val unlockLabel = uiState.unlockTimeLabel

    val selectedApps = remember(uiState.installedApps) {
        uiState.installedApps.filter { it.isSelected }
    }
    val selectedCount = lockState.blockedPackages.size

    val statusText = when {
        isArmed -> stringResource(R.string.status_armed, unlockLabel)
        isOpenWindow -> stringResource(R.string.status_open_window, autoLockLabel)
        else -> stringResource(R.string.status_disarmed)
    }
    val statusColor = when {
        isArmed -> AmberFlare
        isOpenWindow -> ShieldCyan
        else -> EmeraldReady
    }
    val dialSubtitle = when {
        isArmed -> stringResource(R.string.countdown_label, unlockLabel)
        isOpenWindow -> stringResource(R.string.autolock_countdown_label, autoLockLabel)
        else -> stringResource(R.string.ready_to_lock_label, autoLockLabel, unlockLabel)
    }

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
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Top Brand Bar & Shield Pill
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.app_name),
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = statusText,
                        style = MaterialTheme.typography.labelMedium,
                        color = statusColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(modifier = Modifier.width(10.dp))

                Surface(
                    color = if (uiState.protectionStatus.coreReady) {
                        ShieldCyan.copy(alpha = 0.14f)
                    } else {
                        AmberFlare.copy(alpha = 0.14f)
                    },
                    shape = MaterialTheme.shapes.medium,
                    border = BorderStroke(
                        1.dp,
                        if (uiState.protectionStatus.coreReady) {
                            ShieldCyan.copy(alpha = 0.45f)
                        } else {
                            AmberFlare.copy(alpha = 0.45f)
                        }
                    ),
                    modifier = Modifier
                        .clip(MaterialTheme.shapes.medium)
                        .clickable(onClick = onOpenShieldTab)
                        .testTag("shield_status_pill")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = if (uiState.protectionStatus.coreReady) {
                                Icons.Filled.GppGood
                            } else {
                                Icons.Filled.WarningAmber
                            },
                            contentDescription = "Shield readiness",
                            tint = if (uiState.protectionStatus.coreReady) ShieldCyan else AmberFlare,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "${uiState.protectionStatus.activeLayerCount}/5 Shields",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            // Hero Lock Card with Dial
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.extraLarge,
                colors = CardDefaults.cardColors(containerColor = ObsidianSurface),
                border = BorderStroke(
                    width = 1.dp,
                    color = when {
                        isArmed -> AmberFlare.copy(alpha = 0.45f)
                        isOpenWindow -> ShieldCyan.copy(alpha = 0.45f)
                        else -> ObsidianBorder
                    }
                )
            ) {
                Box(modifier = Modifier.fillMaxWidth()) {
                    Image(
                        painter = painterResource(id = R.drawable.img_midnight_vault_hero_1796383304855),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        alpha = if (isArmed) 0.24f else 0.12f,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(330.dp)
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(330.dp)
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        ObsidianSurface.copy(alpha = 0.35f),
                                        ObsidianSurface.copy(alpha = 0.96f)
                                    )
                                )
                            )
                    )

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 22.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        VaultDialCanvas(
                            isArmed = isArmed,
                            isOpenWindow = isOpenWindow,
                            countdownMillis = uiState.countdownMillis,
                            progressFraction = uiState.progressFraction,
                            subtitleText = dialSubtitle
                        )

                        Spacer(modifier = Modifier.height(14.dp))

                        // Schedule summary pill (tappable to open Settings when unlocked)
                        Surface(
                            color = ObsidianSurfaceHigh,
                            shape = MaterialTheme.shapes.small,
                            border = BorderStroke(1.dp, ObsidianBorder),
                            modifier = Modifier
                                .clip(MaterialTheme.shapes.small)
                                .clickable(onClick = onOpenSettingsTab)
                                .testTag("schedule_summary_chip")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Schedule,
                                    contentDescription = null,
                                    tint = if (isArmed) AmberFlare else ShieldCyan,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = "Auto-Lock $autoLockLabel · Open Window $unlockLabel – $autoLockLabel",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onBackground
                                )
                            }
                        }

                        if (isArmed && lockState.bootSessionCount > 0) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Surface(
                                color = ShieldCyan.copy(alpha = 0.14f),
                                shape = MaterialTheme.shapes.small
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.RestartAlt,
                                        contentDescription = null,
                                        tint = ShieldCyan,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = "Survived ${lockState.bootSessionCount} reboot(s)",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = ShieldCyan
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        // Primary CTA
                        when {
                            isArmed -> {
                                Button(
                                    onClick = {},
                                    enabled = false,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(54.dp)
                                        .testTag("vault_locked_button"),
                                    shape = MaterialTheme.shapes.large,
                                    colors = ButtonDefaults.buttonColors(
                                        disabledContainerColor = ObsidianSurfaceHigh,
                                        disabledContentColor = AmberFlare
                                    )
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Lock,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = stringResource(R.string.action_locked_disabled, unlockLabel),
                                        style = MaterialTheme.typography.labelLarge
                                    )
                                }
                            }

                            isOpenWindow -> {
                                // Currently in 12:00 AM - 6:00 AM Open Edit Window with daily auto-lock armed
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Button(
                                        onClick = onLockEarlyClick,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(52.dp)
                                            .testTag("lock_early_button"),
                                        shape = MaterialTheme.shapes.large,
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = AmberFlare,
                                            contentColor = ObsidianVoid
                                        )
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Lock,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = stringResource(R.string.action_lock_early, unlockLabel),
                                            style = MaterialTheme.typography.labelLarge
                                        )
                                    }

                                    OutlinedButton(
                                        onClick = onOpenAppsTab,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(48.dp)
                                            .testTag("open_window_edit_apps_button"),
                                        shape = MaterialTheme.shapes.large,
                                        border = BorderStroke(1.dp, ShieldCyan.copy(alpha = 0.5f))
                                    ) {
                                        Text(
                                            text = "Edit Blocked Apps Before $autoLockLabel",
                                            color = ShieldCyan,
                                            style = MaterialTheme.typography.labelLarge
                                        )
                                    }
                                }
                            }

                            selectedCount == 0 -> {
                                Button(
                                    onClick = onOpenAppsTab,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(54.dp)
                                        .testTag("select_apps_cta_button"),
                                    shape = MaterialTheme.shapes.large,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = EmeraldReady,
                                        contentColor = ObsidianVoid
                                    )
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Apps,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = stringResource(R.string.action_select_apps_first),
                                        style = MaterialTheme.typography.labelLarge
                                    )
                                }
                            }

                            else -> {
                                Button(
                                    onClick = onStartClick,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(54.dp)
                                        .testTag("start_lock_button"),
                                    shape = MaterialTheme.shapes.large,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = AmberFlare,
                                        contentColor = ObsidianVoid
                                    )
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.PlayArrow,
                                        contentDescription = null,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = stringResource(R.string.action_start_lock),
                                        style = MaterialTheme.typography.labelLarge
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        Text(
                            text = if (isArmed && lockState.unlockAtWallMs > 0L) {
                                "Unlocks at ${MidnightClock.formatUnlockLabel(lockState.unlockAtWallMs)} · Auto-locks again at $autoLockLabel"
                            } else {
                                stringResource(R.string.strict_rule_banner, autoLockLabel, unlockLabel)
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            if (!uiState.protectionStatus.coreReady) {
                Spacer(modifier = Modifier.height(14.dp))
                Card(
                    onClick = onOpenShieldTab,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("setup_warning_card"),
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(
                        containerColor = AmberFlare.copy(alpha = 0.11f)
                    ),
                    border = BorderStroke(1.dp, AmberFlare.copy(alpha = 0.4f))
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Shield,
                            contentDescription = null,
                            tint = AmberFlare,
                            modifier = Modifier.size(22.dp)
                        )
                        Text(
                            text = stringResource(R.string.warning_setup_incomplete),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                TelemetryTile(
                    label = stringResource(R.string.metric_blocked_apps),
                    value = selectedCount.toString(),
                    accent = if (isArmed) AmberFlare else EmeraldReady,
                    modifier = Modifier.weight(1f)
                )
                TelemetryTile(
                    label = stringResource(R.string.metric_intercepts),
                    value = lockState.blockedAttemptsToday.toString(),
                    accent = ShieldCyan,
                    modifier = Modifier.weight(1f)
                )
                TelemetryTile(
                    label = stringResource(R.string.metric_tamper_stops),
                    value = lockState.tamperStopsToday.toString(),
                    accent = CrimsonLock,
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(modifier = Modifier.height(18.dp))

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
                            text = if (isArmed) "Locked Apps ($selectedCount)" else "Selected Apps ($selectedCount)",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        TextButton(
                            onClick = onOpenAppsTab,
                            modifier = Modifier.testTag("manage_apps_button")
                        ) {
                            Text(
                                text = if (isArmed) "Add More" else "Manage",
                                color = if (isArmed) AmberFlare else ShieldCyan
                            )
                        }
                    }

                    if (selectedApps.isEmpty()) {
                        Text(
                            text = "No apps selected yet. Tap Manage to pick apps you want locked on schedule.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    } else {
                        Spacer(modifier = Modifier.height(8.dp))
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            contentPadding = PaddingValues(vertical = 4.dp)
                        ) {
                            items(selectedApps, key = { it.packageName }) { app ->
                                SelectedAppChip(app = app, isArmed = isArmed)
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }

    if (uiState.showStartConfirmationDialog) {
        AlertDialog(
            onDismissRequest = onDismissStartDialog,
            containerColor = ObsidianSurfaceHigh,
            icon = {
                Icon(
                    imageVector = Icons.Filled.Lock,
                    contentDescription = null,
                    tint = AmberFlare,
                    modifier = Modifier.size(28.dp)
                )
            },
            title = {
                Text(
                    text = stringResource(R.string.confirm_lock_title),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
            },
            text = {
                Text(
                    text = stringResource(
                        R.string.confirm_lock_body,
                        selectedCount,
                        autoLockLabel,
                        unlockLabel
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            confirmButton = {
                Button(
                    onClick = onConfirmStart,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = AmberFlare,
                        contentColor = ObsidianVoid
                    ),
                    modifier = Modifier.testTag("confirm_start_button")
                ) {
                    Text(
                        text = stringResource(R.string.confirm_lock_cta),
                        fontWeight = FontWeight.Bold
                    )
                }
            },
            dismissButton = {
                TextButton(
                    onClick = onDismissStartDialog,
                    modifier = Modifier.testTag("cancel_start_button")
                ) {
                    Text(text = stringResource(R.string.action_cancel))
                }
            }
        )
    }
}

@Composable
private fun TelemetryTile(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = ObsidianSurface),
        border = BorderStroke(1.dp, ObsidianBorder)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.Start
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.headlineMedium,
                color = accent
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun SelectedAppChip(
    app: InstalledAppInfo,
    isArmed: Boolean
) {
    val iconBitmap = remember(app.packageName, app.icon) {
        app.icon?.let { drawable ->
            runCatching { drawable.toBitmap(96, 96).asImageBitmap() }.getOrNull()
        }
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.width(64.dp)
    ) {
        Box(contentAlignment = Alignment.BottomEnd) {
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = ObsidianSurfaceHigh,
                border = BorderStroke(
                    1.dp,
                    if (isArmed) AmberFlare.copy(alpha = 0.6f) else ObsidianBorder
                ),
                modifier = Modifier.size(50.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    if (iconBitmap != null) {
                        Image(
                            bitmap = iconBitmap,
                            contentDescription = app.label,
                            modifier = Modifier
                                .size(34.dp)
                                .clip(MaterialTheme.shapes.small)
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Filled.Apps,
                            contentDescription = app.label,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            if (isArmed) {
                Surface(
                    shape = CircleShape,
                    color = AmberFlare,
                    modifier = Modifier.size(18.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Filled.Lock,
                            contentDescription = "Locked",
                            tint = ObsidianVoid,
                            modifier = Modifier.size(11.dp)
                        )
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(5.dp))
        Text(
            text = app.label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
