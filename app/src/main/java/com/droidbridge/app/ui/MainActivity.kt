package com.droidbridge.app.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import com.droidbridge.app.service.BridgeForegroundService
import com.droidbridge.app.ui.screens.ControlsScreen
import com.droidbridge.app.ui.screens.DashboardScreen
import com.droidbridge.app.ui.screens.LogScreen
import com.droidbridge.app.ui.screens.SettingsDialog
import com.droidbridge.app.ui.theme.DbColors
import com.droidbridge.app.ui.theme.DroidBridgeTheme

class MainActivity : ComponentActivity() {

    private val viewModel: DroidBridgeViewModel by viewModels()

    private val notifPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) {
        viewModel.refresh()
    }

    private val locationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) {
        viewModel.refresh()
        viewModel.reconnectNow()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        window.statusBarColor = android.graphics.Color.parseColor("#141414")
        window.navigationBarColor = android.graphics.Color.parseColor("#18181A")

        BridgeForegroundService.ensureStarted(this)
        requestNotificationsIfNeeded()
        handleIncomingIntent(intent)

        setContent {
            DroidBridgeTheme {
                DroidBridgeApp(
                    viewModel = viewModel,
                    onLaunchIntent = { target -> runCatching { startActivity(target) } },
                    onRequestLocationPermission = {
                        locationPermissionLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION)
                    },
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.refresh()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        val data = intent?.dataString ?: return
        if (data.startsWith("droidbridge://pair", ignoreCase = true)) {
            viewModel.applyPairingUri(data)
        }
    }

    private fun requestNotificationsIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }
}

private enum class NavTab(val label: String, val icon: ImageVector) {
    DASHBOARD("Status", Icons.Rounded.Dashboard),
    CONTROLS("Controls", Icons.Rounded.Tune),
    LOG("Log", Icons.Rounded.ReceiptLong),
}

@Composable
private fun DroidBridgeApp(
    viewModel: DroidBridgeViewModel,
    onLaunchIntent: (Intent) -> Unit,
    onRequestLocationPermission: () -> Unit,
) {
    val state by viewModel.uiState.collectAsState()
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var showSettings by rememberSaveable { mutableStateOf(false) }

    val renderTabContent: @Composable () -> Unit = {
        when (NavTab.entries[selectedTab]) {
            NavTab.DASHBOARD -> DashboardScreen(
                state = state,
                onSelectTransportMode = viewModel::setTransportMode,
                onReconnect = viewModel::reconnectNow,
                onRefreshStatus = viewModel::refresh,
                onFixPermissions = { selectedTab = 1 },
            )

            NavTab.CONTROLS -> ControlsScreen(
                state = state,
                onToggleExposedControl = viewModel::toggleExposedControl,
                onApplyPreset = viewModel::applyExposedPreset,
                onCleanupHaEntities = viewModel::requestHaEntityCleanup,
                onTestChime = viewModel::testChime,
                onTestTts = viewModel::testTts,
                onLocalHttpToggle = viewModel::setLocalHttpEnabled,
                onGrantDeviceAdmin = { onLaunchIntent(viewModel.requestDeviceAdminIntent()) },
                onGrantWriteSettings = { onLaunchIntent(viewModel.openWriteSettingsIntent()) },
                onGrantOverlay = { onLaunchIntent(viewModel.openOverlaySettingsIntent()) },
                onGrantDndPolicy = { onLaunchIntent(viewModel.openDndSettingsIntent()) },
                onGrantBatteryUnrestricted = { onLaunchIntent(viewModel.openBatteryOptimizationIntent()) },
                onGrantNotifications = { onLaunchIntent(viewModel.openNotificationSettingsIntent()) },
                onGrantUsageStats = { onLaunchIntent(viewModel.openUsageAccessIntent()) },
                onGrantLocation = onRequestLocationPermission,
            )

            NavTab.LOG -> LogScreen(
                logs = state.logs,
                onClear = viewModel::clearLogs,
            )
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(DbColors.Canvas),
    ) {
        val isWide = maxWidth >= 600.dp

        if (isWide) {
            Row(modifier = Modifier.fillMaxSize()) {
                NavigationRail(
                    containerColor = DbColors.NavBar,
                    modifier = Modifier
                        .fillMaxHeight()
                        .statusBarsPadding()
                        .navigationBarsPadding()
                        .displayCutoutPadding(),
                    header = {
                        IconButton(onClick = { showSettings = true }) {
                            Icon(
                                imageVector = Icons.Rounded.Settings,
                                contentDescription = "Settings",
                                tint = DbColors.TextPrimary,
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        HorizontalDivider(
                            modifier = Modifier.width(40.dp),
                            color = DbColors.Outline.copy(alpha = 0.25f),
                        )
                    },
                ) {
                    Spacer(modifier = Modifier.weight(1f))
                    NavTab.entries.forEachIndexed { index, tab ->
                        val selected = selectedTab == index
                        NavigationRailItem(
                            selected = selected,
                            onClick = { selectedTab = index },
                            icon = {
                                Icon(
                                    imageVector = tab.icon,
                                    contentDescription = tab.label,
                                )
                            },
                            label = { Text(tab.label) },
                            colors = NavigationRailItemDefaults.colors(
                                selectedIconColor = DbColors.OnAccent,
                                selectedTextColor = DbColors.TextPrimary,
                                indicatorColor = DbColors.PrimaryAccent,
                                unselectedIconColor = DbColors.TextSecondary,
                                unselectedTextColor = DbColors.TextSecondary,
                            ),
                        )
                    }
                    Spacer(modifier = Modifier.weight(1f))
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .statusBarsPadding()
                        .navigationBarsPadding()
                        .displayCutoutPadding(),
                ) {
                    renderTabContent()
                }
            }
        } else {
            Scaffold(
                containerColor = DbColors.Canvas,
                topBar = {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(DbColors.Canvas)
                            .statusBarsPadding()
                            .padding(start = 20.dp, end = 12.dp, top = 10.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "DroidBridge",
                            color = DbColors.TextPrimary,
                            style = MaterialTheme.typography.headlineSmall,
                            modifier = Modifier.weight(1f),
                        )
                        IconButton(onClick = { showSettings = true }) {
                            Icon(
                                imageVector = Icons.Rounded.Settings,
                                contentDescription = "Settings",
                                tint = DbColors.TextPrimary,
                            )
                        }
                    }
                },
                bottomBar = {
                    NavigationBar(
                        containerColor = DbColors.NavBar,
                        tonalElevation = 0.dp,
                    ) {
                        NavTab.entries.forEachIndexed { index, tab ->
                            val selected = selectedTab == index
                            NavigationBarItem(
                                selected = selected,
                                onClick = { selectedTab = index },
                                icon = {
                                    Icon(
                                        imageVector = tab.icon,
                                        contentDescription = tab.label,
                                    )
                                },
                                label = { Text(tab.label) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = DbColors.OnAccent,
                                    selectedTextColor = DbColors.TextPrimary,
                                    indicatorColor = DbColors.PrimaryAccent,
                                    unselectedIconColor = DbColors.TextSecondary,
                                    unselectedTextColor = DbColors.TextSecondary,
                                ),
                            )
                        }
                    }
                },
            ) { padding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding),
                ) {
                    renderTabContent()
                }
            }
        }
    }

    if (showSettings) {
        val installedApps by produceState<List<com.droidbridge.app.model.LaunchableApp>>(
            initialValue = emptyList(),
            key1 = showSettings,
        ) {
            value = withContext(Dispatchers.IO) { viewModel.loadInstalledLauncherApps() }
        }
        SettingsDialog(
            initialConfig = state.config,
            installedApps = installedApps,
            onDismiss = { showSettings = false },
            onSave = viewModel::saveSettings,
        )
    }
}
