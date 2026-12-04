package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockClock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TimePickerDefaults
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.MidnightClock
import com.example.ui.VaultUiState
import com.example.ui.theme.AmberFlare
import com.example.ui.theme.CrimsonLock
import com.example.ui.theme.EmeraldReady
import com.example.ui.theme.ObsidianBorder
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.ObsidianSurfaceHigh
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.ShieldCyan

private enum class EditingTimeTarget {
    NONE,
    AUTO_LOCK,
    UNLOCK
}

private data class SchedulePreset(
    val label: String,
    val autoLockMinutes: Int,
    val unlockMinutes: Int
)

private val PRESETS = listOf(
    SchedulePreset("6:00 AM – 12:00 AM (Default)", 6 * 60, 0),
    SchedulePreset("7:00 AM – 11:00 PM", 7 * 60, 23 * 60),
    SchedulePreset("8:00 AM – 12:00 AM", 8 * 60, 0),
    SchedulePreset("9:00 AM – 10:00 PM", 9 * 60, 22 * 60)
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    uiState: VaultUiState,
    onUpdateTimings: (autoLockMinutes: Int, unlockMinutes: Int) -> Unit,
    onStopSchedule: () -> Unit,
    modifier: Modifier = Modifier
) {
    val lockState = uiState.lockState
    val isLocked = lockState.isArmed
    val autoLockMinutes = lockState.autoLockMinutes
    val unlockMinutes = lockState.unlockMinutes
    val autoLockLabel = uiState.autoLockTimeLabel
    val unlockLabel = uiState.unlockTimeLabel

    val lockedDurationText = MidnightClock.formatDurationMinutes(
        MidnightClock.lockedWindowDurationMinutes(autoLockMinutes, unlockMinutes)
    )
    val openDurationText = MidnightClock.formatDurationMinutes(
        MidnightClock.openWindowDurationMinutes(autoLockMinutes, unlockMinutes)
    )

    var editingTarget by remember { mutableStateOf(EditingTimeTarget.NONE) }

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
                    text = stringResource(R.string.settings_title),
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = stringResource(R.string.settings_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (isLocked) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(containerColor = AmberFlare.copy(alpha = 0.12f)),
                    border = BorderStroke(1.dp, AmberFlare.copy(alpha = 0.5f))
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Lock,
                            contentDescription = null,
                            tint = AmberFlare,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = stringResource(R.string.settings_locked_banner, unlockLabel, autoLockLabel),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    }
                }
            }

            // 24-Hour Schedule Visualizer Card
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.extraLarge,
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
                            text = "24-Hour Daily Cycle",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = "$lockedDurationText Lock · $openDurationText Open",
                            style = MaterialTheme.typography.labelSmall,
                            color = ShieldCyan
                        )
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    DailyCycleBar(
                        autoLockMinutes = autoLockMinutes,
                        unlockMinutes = unlockMinutes,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(22.dp)
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        listOf("12 AM", "6 AM", "12 PM", "6 PM", "12 AM").forEach { tick ->
                            Text(
                                text = tick,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        LegendDot(color = AmberFlare, text = "Locked ($autoLockLabel – $unlockLabel)")
                        LegendDot(color = EmeraldReady, text = "Edit Window ($unlockLabel – $autoLockLabel)")
                    }
                }
            }

            // Auto-Lock Time Selector Card
            ScheduleTimeCard(
                icon = Icons.Filled.LockClock,
                title = stringResource(R.string.settings_autolock_label),
                description = stringResource(R.string.settings_autolock_desc),
                formattedTime = autoLockLabel,
                accent = AmberFlare,
                isLocked = isLocked,
                testTag = "edit_autolock_time_card",
                onClick = {
                    if (!isLocked) editingTarget = EditingTimeTarget.AUTO_LOCK
                }
            )

            // Unlock Time Selector Card
            ScheduleTimeCard(
                icon = Icons.Filled.LockOpen,
                title = stringResource(R.string.settings_unlock_label),
                description = stringResource(R.string.settings_unlock_desc),
                formattedTime = unlockLabel,
                accent = EmeraldReady,
                isLocked = isLocked,
                testTag = "edit_unlock_time_card",
                onClick = {
                    if (!isLocked) editingTarget = EditingTimeTarget.UNLOCK
                }
            )

            // Quick Presets
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = ObsidianSurface),
                border = BorderStroke(1.dp, ObsidianBorder)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = stringResource(R.string.settings_presets_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        PRESETS.forEach { preset ->
                            val selected = preset.autoLockMinutes == autoLockMinutes &&
                                preset.unlockMinutes == unlockMinutes
                            FilterChip(
                                selected = selected,
                                enabled = !isLocked,
                                onClick = {
                                    onUpdateTimings(preset.autoLockMinutes, preset.unlockMinutes)
                                },
                                label = {
                                    Text(
                                        text = preset.label,
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = AmberFlare.copy(alpha = 0.2f),
                                    selectedLabelColor = AmberFlare
                                )
                            )
                        }
                    }
                }
            }

            // Daily Auto-Lock Schedule Status & Stop Control (Only editable when unlocked)
            if (lockState.isScheduleActive) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(containerColor = ObsidianSurface),
                    border = BorderStroke(1.dp, ObsidianBorder)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Schedule,
                                contentDescription = null,
                                tint = if (isLocked) AmberFlare else ShieldCyan,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = "Daily Auto-Lock Schedule: ACTIVE",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = if (isLocked) {
                                "Schedule cannot be turned off while locked. Wait until $unlockLabel."
                            } else {
                                "You are currently in the Open Window ($unlockLabel – $autoLockLabel). You may stop the recurring auto-lock now."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        OutlinedButton(
                            onClick = onStopSchedule,
                            enabled = !isLocked,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("stop_schedule_button"),
                            border = BorderStroke(
                                1.dp,
                                if (isLocked) ObsidianBorder else CrimsonLock.copy(alpha = 0.65f)
                            )
                        ) {
                            Icon(
                                imageVector = if (isLocked) Icons.Filled.Lock else Icons.Filled.PowerSettingsNew,
                                contentDescription = null,
                                tint = if (isLocked) MaterialTheme.colorScheme.onSurfaceVariant else CrimsonLock,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (isLocked) {
                                    "Locked Until $unlockLabel"
                                } else {
                                    stringResource(R.string.settings_stop_schedule)
                                },
                                color = if (isLocked) MaterialTheme.colorScheme.onSurfaceVariant else CrimsonLock
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))
        }
    }

    if (editingTarget != EditingTimeTarget.NONE && !isLocked) {
        val initialMinutes = if (editingTarget == EditingTimeTarget.AUTO_LOCK) {
            autoLockMinutes
        } else {
            unlockMinutes
        }
        val pickerState = rememberTimePickerState(
            initialHour = initialMinutes / 60,
            initialMinute = initialMinutes % 60,
            is24Hour = false
        )

        AlertDialog(
            onDismissRequest = { editingTarget = EditingTimeTarget.NONE },
            containerColor = ObsidianSurfaceHigh,
            title = {
                Text(
                    text = if (editingTarget == EditingTimeTarget.AUTO_LOCK) {
                        stringResource(R.string.settings_autolock_label)
                    } else {
                        stringResource(R.string.settings_unlock_label)
                    },
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
            },
            text = {
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    TimePicker(
                        state = pickerState,
                        colors = TimePickerDefaults.colors(
                            clockDialColor = ObsidianVoid,
                            selectorColor = AmberFlare,
                            containerColor = ObsidianSurfaceHigh,
                            periodSelectorSelectedContainerColor = AmberFlare.copy(alpha = 0.25f),
                            periodSelectorSelectedContentColor = AmberFlare,
                            timeSelectorSelectedContainerColor = AmberFlare.copy(alpha = 0.22f),
                            timeSelectorSelectedContentColor = AmberFlare,
                            timeSelectorUnselectedContainerColor = ObsidianVoid
                        )
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val chosenMinutes = pickerState.hour * 60 + pickerState.minute
                        if (editingTarget == EditingTimeTarget.AUTO_LOCK) {
                            onUpdateTimings(chosenMinutes, unlockMinutes)
                        } else {
                            onUpdateTimings(autoLockMinutes, chosenMinutes)
                        }
                        editingTarget = EditingTimeTarget.NONE
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = AmberFlare,
                        contentColor = ObsidianVoid
                    ),
                    modifier = Modifier.testTag("confirm_time_picker_button")
                ) {
                    Text(text = stringResource(R.string.settings_save_time))
                }
            },
            dismissButton = {
                TextButton(onClick = { editingTarget = EditingTimeTarget.NONE }) {
                    Text(text = stringResource(R.string.action_cancel))
                }
            }
        )
    }
}

@Composable
private fun DailyCycleBar(
    autoLockMinutes: Int,
    unlockMinutes: Int,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val corner = CornerRadius(h / 2f, h / 2f)

        // Base bar = Open Edit Window (Emerald)
        drawRoundRect(
            color = EmeraldReady.copy(alpha = 0.45f),
            topLeft = Offset.Zero,
            size = Size(w, h),
            cornerRadius = corner
        )

        val startX = (autoLockMinutes / 1440f) * w
        val endX = (unlockMinutes / 1440f) * w

        if (autoLockMinutes < unlockMinutes) {
            drawRoundRect(
                color = AmberFlare,
                topLeft = Offset(startX, 0f),
                size = Size((endX - startX).coerceAtLeast(4f), h),
                cornerRadius = corner
            )
        } else {
            // Wraps across midnight: [startX .. w] and [0 .. endX]
            drawRoundRect(
                color = AmberFlare,
                topLeft = Offset(startX, 0f),
                size = Size((w - startX).coerceAtLeast(4f), h),
                cornerRadius = corner
            )
            if (endX > 0f) {
                drawRoundRect(
                    color = AmberFlare,
                    topLeft = Offset.Zero,
                    size = Size(endX.coerceAtLeast(4f), h),
                    cornerRadius = corner
                )
            }
        }
    }
}

@Composable
private fun LegendDot(color: Color, text: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .clip(MaterialTheme.shapes.small)
                .background(color)
        )
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun ScheduleTimeCard(
    icon: ImageVector,
    title: String,
    description: String,
    formattedTime: String,
    accent: Color,
    isLocked: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.large)
            .clickable(enabled = !isLocked, onClick = onClick)
            .testTag(testTag),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = ObsidianSurface),
        border = BorderStroke(1.dp, if (isLocked) ObsidianBorder else accent.copy(alpha = 0.45f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = accent.copy(alpha = 0.14f),
                modifier = Modifier.size(44.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (isLocked) Icons.Filled.Lock else icon,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Surface(
                shape = MaterialTheme.shapes.small,
                color = ObsidianSurfaceHigh,
                border = BorderStroke(1.dp, accent.copy(alpha = 0.55f))
            ) {
                Text(
                    text = formattedTime,
                    style = MaterialTheme.typography.labelLarge,
                    color = accent,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                )
            }
        }
    }
}
