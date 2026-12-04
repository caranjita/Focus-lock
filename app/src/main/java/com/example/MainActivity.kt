package com.example

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.security.DeviceProtectionManager
import com.example.ui.MidnightLockViewModel
import com.example.ui.screens.AppsPickerScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.ShieldScreen
import com.example.ui.screens.VaultDashboardScreen
import com.example.ui.theme.AmberFlare
import com.example.ui.theme.MidnightLockTheme
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.ObsidianSurfaceHigh
import com.example.ui.theme.ObsidianVoid

private enum class VaultTab(
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
) {
    VAULT(R.string.tab_vault, Icons.Filled.Lock, Icons.Outlined.Lock, "nav_tab_vault"),
    APPS(R.string.tab_apps, Icons.Filled.Apps, Icons.Outlined.Apps, "nav_tab_apps"),
    SHIELD(R.string.tab_shield, Icons.Filled.Shield, Icons.Outlined.Shield, "nav_tab_shield"),
    SETTINGS(R.string.tab_settings, Icons.Filled.Tune, Icons.Outlined.Tune, "nav_tab_settings")
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MidnightLockTheme {
                LockApp()
            }
        }
    }
}

@Composable
private fun LockApp(
    viewModel: MidnightLockViewModel = viewModel()
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var currentTab by rememberSaveable { mutableStateOf(VaultTab.VAULT) }
    val snackbarHostState = remember { SnackbarHostState() }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) {
        viewModel.refreshSystemStatus()
    }

    val settingsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) {
        viewModel.refreshSystemStatus()
    }

    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !uiState.protectionStatus.isNotificationGranted
        ) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        viewModel.refreshSystemStatus()
    }

    LaunchedEffect(uiState.feedbackMessage) {
        val message = uiState.feedbackMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message)
        viewModel.clearFeedback()
    }

    BackHandler(enabled = currentTab != VaultTab.VAULT) {
        currentTab = VaultTab.VAULT
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavRail = maxWidth >= 600.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = ObsidianVoid,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                if (!useNavRail) {
                    NavigationBar(
                        containerColor = ObsidianSurface,
                        tonalElevation = 0.dp
                    ) {
                        VaultTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.labelRes)
                                    )
                                },
                                label = {
                                    Text(
                                        text = stringResource(tab.labelRes),
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = AmberFlare,
                                    selectedTextColor = AmberFlare,
                                    indicatorColor = ObsidianSurfaceHigh,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                ),
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useNavRail) {
                    NavigationRail(
                        containerColor = ObsidianSurface
                    ) {
                        VaultTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.labelRes)
                                    )
                                },
                                label = {
                                    Text(
                                        text = stringResource(tab.labelRes),
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = AmberFlare,
                                    selectedTextColor = AmberFlare,
                                    indicatorColor = ObsidianSurfaceHigh,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                ),
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                }

                when (currentTab) {
                    VaultTab.VAULT -> VaultDashboardScreen(
                        uiState = uiState,
                        onStartClick = { viewModel.requestStartConfirmation() },
                        onConfirmStart = { viewModel.confirmStartSchedule() },
                        onDismissStartDialog = { viewModel.dismissStartConfirmation() },
                        onLockEarlyClick = { viewModel.lockNowDuringOpenWindow() },
                        onOpenAppsTab = { currentTab = VaultTab.APPS },
                        onOpenShieldTab = { currentTab = VaultTab.SHIELD },
                        onOpenSettingsTab = { currentTab = VaultTab.SETTINGS },
                        modifier = Modifier.weight(1f)
                    )

                    VaultTab.APPS -> AppsPickerScreen(
                        uiState = uiState,
                        onSearchQueryChange = { viewModel.onSearchQueryChange(it) },
                        onFilterModeChange = { viewModel.onFilterModeChange(it) },
                        onToggleApp = { viewModel.onToggleApp(it) },
                        modifier = Modifier.weight(1f)
                    )

                    VaultTab.SHIELD -> ShieldScreen(
                        uiState = uiState,
                        onOpenAccessibilitySettings = {
                            settingsLauncher.launch(
                                DeviceProtectionManager.createAccessibilitySettingsIntent()
                            )
                        },
                        onEnableDeviceAdmin = {
                            settingsLauncher.launch(
                                DeviceProtectionManager.createEnableDeviceAdminIntent(context)
                            )
                        },
                        onDeactivateDeviceAdmin = {
                            viewModel.deactivateDeviceAdminIfUnlocked()
                        },
                        onRequestBatteryExemption = {
                            runCatching {
                                settingsLauncher.launch(
                                    DeviceProtectionManager.createIgnoreBatteryOptimizationsIntent(context)
                                )
                            }
                        },
                        modifier = Modifier.weight(1f)
                    )

                    VaultTab.SETTINGS -> SettingsScreen(
                        uiState = uiState,
                        onUpdateTimings = { autoLockMin, unlockMin ->
                            viewModel.updateScheduleTimings(autoLockMin, unlockMin)
                        },
                        onStopSchedule = { viewModel.stopDailyScheduleIfUnlocked() },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}
