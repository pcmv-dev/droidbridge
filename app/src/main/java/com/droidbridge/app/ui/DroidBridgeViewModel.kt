package com.droidbridge.app.ui

import android.app.Application
import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.droidbridge.app.control.DroidBridgeAdminReceiver
import com.droidbridge.app.model.BridgeConfig
import com.droidbridge.app.model.CommandLogEntry
import com.droidbridge.app.model.ConnectionStatus
import com.droidbridge.app.model.DeviceSnapshot
import com.droidbridge.app.model.LaunchableApp
import com.droidbridge.app.model.TransportMode
import com.droidbridge.app.net.ProtocolCodec
import com.droidbridge.app.service.BridgeRuntime
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

data class DroidBridgeUiState(
    val config: BridgeConfig = BridgeConfig(),
    val connection: ConnectionStatus = ConnectionStatus(),
    val snapshot: DeviceSnapshot = DeviceSnapshot(),
    val logs: List<CommandLogEntry> = emptyList(),
)

class DroidBridgeViewModel(application: Application) : AndroidViewModel(application) {

    private val runtime = BridgeRuntime.get(application)

    val uiState: StateFlow<DroidBridgeUiState> = combine(
        runtime.config,
        runtime.connectionStatus,
        runtime.snapshot,
        runtime.logs,
    ) { cfg, conn, snap, logs ->
        DroidBridgeUiState(
            config = cfg,
            connection = conn,
            snapshot = snap,
            logs = logs,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = DroidBridgeUiState(
            config = runtime.config.value,
            connection = runtime.connectionStatus.value,
            snapshot = runtime.snapshot.value,
            logs = runtime.logs.value,
        ),
    )

    fun refresh() {
        runtime.refreshSnapshot()
    }

    fun setTransportMode(mode: TransportMode) {
        runtime.updateConfig { it.copy(transportMode = mode) }
    }

    fun toggleScreen() {
        val snap = runtime.snapshot.value
        if (snap.screenOn) {
            runtime.executeLocalAction("screen_sleep")
        } else {
            runtime.executeLocalAction("screen_wake", mapOf("launch_pinned" to true))
        }
    }

    fun wakeAndLaunch() {
        runtime.executeLocalAction("screen_wake", mapOf("launch_pinned" to true))
    }

    fun sleepScreen() {
        runtime.executeLocalAction("screen_sleep")
    }

    fun relaunchPinned() {
        runtime.executeLocalAction("launch_app")
    }

    fun toggleBlackout() {
        val next = !runtime.snapshot.value.blackout
        runtime.executeLocalAction("set_blackout", mapOf("enabled" to next))
    }

    fun toggleKeepAwake() {
        val next = !runtime.snapshot.value.keepAwake
        runtime.executeLocalAction("set_keep_awake", mapOf("enabled" to next))
    }

    fun toggleDnd() {
        val next = !runtime.snapshot.value.dnd
        runtime.executeLocalAction("set_dnd", mapOf("enabled" to next))
    }

    fun setAutoBrightness(enabled: Boolean) {
        runtime.executeLocalAction("set_auto_brightness", mapOf("enabled" to enabled))
    }

    fun setBrightness(pct: Int) {
        runtime.executeLocalAction("set_brightness", mapOf("value" to pct))
    }

    fun setMediaVolume(pct: Int) {
        runtime.executeLocalAction("set_media_volume", mapOf("value" to pct))
    }

    fun setScreenTimeout(seconds: Int) {
        runtime.executeLocalAction("set_screen_timeout", mapOf("seconds" to seconds))
    }

    fun testChime() {
        runtime.executeLocalAction("play_chime", mapOf("tone" to "alert"))
    }

    fun testTts() {
        runtime.executeLocalAction("speak_tts", mapOf("message" to "DroidBridge audio check online"))
    }

    fun setLocalHttpEnabled(enabled: Boolean) {
        runtime.updateConfig { it.copy(localHttpEnabled = enabled) }
    }

    fun toggleExposedControl(controlKey: String, enabled: Boolean) {
        val current = runtime.config.value.exposedControls.toMutableSet()
        if (enabled) current.add(controlKey) else current.remove(controlKey)
        runtime.updateExposedControls(current)
    }

    fun applyExposedPreset(keys: Set<String>) {
        runtime.updateExposedControls(keys)
    }

    fun requestHaEntityCleanup() {
        runtime.requestHaEntityCleanup()
    }

    fun loadInstalledLauncherApps(): List<LaunchableApp> {
        val pm = getApplication<Application>().packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        return pm.queryIntentActivities(intent, 0)
            .mapNotNull { info ->
                val activityInfo = info.activityInfo ?: return@mapNotNull null
                val pkg = activityInfo.packageName ?: return@mapNotNull null
                val label = info.loadLabel(pm)?.toString()?.trim().orEmpty().ifEmpty { pkg }
                val isSystemApp = (activityInfo.applicationInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0
                LaunchableApp(label = label, packageName = pkg, isSystemApp = isSystemApp)
            }
            .distinctBy { it.packageName }
            .sortedBy { it.label.lowercase() }
    }

    fun saveSettings(updated: BridgeConfig) {
        runtime.updateConfig { updated }
    }

    fun applyPairingUri(rawUri: String): Boolean {
        val payload = ProtocolCodec.parsePairingUri(rawUri) ?: return false
        runtime.applyPairing(payload)
        return true
    }

    fun reconnectNow() {
        runtime.reconnectNow()
    }

    fun clearLogs() {
        runtime.clearLogs()
    }

    fun requestDeviceAdminIntent(): Intent {
        val admin = ComponentName(getApplication(), DroidBridgeAdminReceiver::class.java)
        return Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN).apply {
            putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN, admin)
            putExtra(
                DevicePolicyManager.EXTRA_ADD_EXPLANATION,
                "Allows Home Assistant automations to put this panel screen to sleep.",
            )
        }
    }

    fun openWriteSettingsIntent(): Intent {
        return Intent(
            Settings.ACTION_MANAGE_WRITE_SETTINGS,
            Uri.parse("package:${getApplication<Application>().packageName}"),
        )
    }

    fun openOverlaySettingsIntent(): Intent {
        return Intent(
            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
            Uri.parse("package:${getApplication<Application>().packageName}"),
        )
    }

    fun openDndSettingsIntent(): Intent {
        return Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)
    }

    fun openBatteryOptimizationIntent(): Intent {
        return Intent(
            Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
            Uri.parse("package:${getApplication<Application>().packageName}"),
        )
    }

    fun openNotificationSettingsIntent(): Intent {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                putExtra(Settings.EXTRA_APP_PACKAGE, getApplication<Application>().packageName)
            }
        } else {
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.parse("package:${getApplication<Application>().packageName}")
            }
        }
    }

    fun openUsageAccessIntent(): Intent {
        return Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)
    }
}

fun resolvePinnedAppLabel(context: Context, packageName: String): String {
    val pkg = packageName.trim()
    if (pkg.isEmpty()) return "Default Launcher"
    val pm = context.packageManager
    return runCatching {
        val info = pm.getApplicationInfo(pkg, 0)
        pm.getApplicationLabel(info).toString().trim().ifEmpty { pkg }
    }.getOrDefault(pkg)
}
