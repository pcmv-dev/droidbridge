package com.droidbridge.app.control

import android.Manifest
import android.app.AppOpsManager
import android.app.KeyguardManager
import android.app.NotificationManager
import android.app.admin.DevicePolicyManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.media.AudioManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.wifi.WifiInfo
import android.net.wifi.WifiManager
import android.os.BatteryManager
import android.os.Build
import android.os.Process
import android.os.PowerManager
import android.os.SystemClock
import android.provider.Settings
import androidx.core.content.ContextCompat
import com.droidbridge.app.model.DeviceSnapshot
import com.droidbridge.app.model.PermissionStatus
import com.droidbridge.app.net.LocalHttpServer
import com.droidbridge.app.net.NetworkContext
import java.net.Inet4Address
import kotlin.math.roundToInt

class DeviceTelemetryCollector(
    private val context: Context,
    private val overlayController: BlackoutOverlayController,
) {
    private val powerManager = context.getSystemService(Context.POWER_SERVICE) as PowerManager
    private val keyguardManager = context.getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager
    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val notificationManager =
        context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    private val dpm = context.getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager
    private val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
    private val wifiManager =
        context.applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager

    fun collectNetworkContext(): NetworkContext {
        val active = cm.activeNetwork
        val caps = cm.getNetworkCapabilities(active)
        val isWifiOrEth = caps?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true ||
            caps?.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) == true
        val isCellular = caps?.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) == true
        val (ssid, _, ip) = readWifiAndIp(caps)
        val isPrivateIp = ip != null && isPrivateIpString(ip)
        return NetworkContext(
            isWifiOrEthernet = isWifiOrEth,
            isCellular = isCellular,
            currentSsid = ssid,
            isPrivateLanIp = isPrivateIp,
        )
    }

    fun collectSnapshot(): DeviceSnapshot {
        val batIntent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = batIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = batIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val batteryPct = if (level >= 0 && scale > 0) ((level * 100f) / scale).roundToInt() else 0
        val tempTenths = batIntent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) ?: 0
        val voltageMv = batIntent?.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0) ?: 0
        val plugged = batIntent?.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) ?: 0
        val status = batIntent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val charging = plugged != 0 || status == BatteryManager.BATTERY_STATUS_CHARGING
        val chargingState = when {
            (plugged and BatteryManager.BATTERY_PLUGGED_AC) != 0 -> "ac"
            (plugged and BatteryManager.BATTERY_PLUGGED_USB) != 0 -> "usb"
            (plugged and BatteryManager.BATTERY_PLUGGED_WIRELESS) != 0 -> "wireless"
            charging -> "ac"
            else -> "none"
        }

        val rawBrightness = Settings.System.getInt(
            context.contentResolver,
            Settings.System.SCREEN_BRIGHTNESS,
            128,
        )
        val brightnessPct = ((rawBrightness / 255.0) * 100.0).roundToInt().coerceIn(0, 100)
        val autoBrightness = Settings.System.getInt(
            context.contentResolver,
            Settings.System.SCREEN_BRIGHTNESS_MODE,
            Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL,
        ) == Settings.System.SCREEN_BRIGHTNESS_MODE_AUTOMATIC

        val maxVol = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val curVol = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
        val volPct = ((curVol.toDouble() / maxVol.toDouble()) * 100.0).roundToInt().coerceIn(0, 100)

        val timeoutMs = Settings.System.getInt(
            context.contentResolver,
            Settings.System.SCREEN_OFF_TIMEOUT,
            300_000,
        )
        val timeoutS = (timeoutMs / 1000).coerceAtLeast(15)

        val dnd = notificationManager.currentInterruptionFilter !=
            NotificationManager.INTERRUPTION_FILTER_ALL

        val activeCaps = cm.getNetworkCapabilities(cm.activeNetwork)
        val (ssid, rssi, ip) = readWifiAndIp(activeCaps)
        val permissions = collectPermissions()

        return DeviceSnapshot(
            screenOn = powerManager.isInteractive,
            deviceLocked = keyguardManager.isKeyguardLocked,
            blackout = overlayController.blackoutActive.value,
            keepAwake = overlayController.keepAwakeActive.value,
            brightness = brightnessPct,
            autoBrightness = autoBrightness,
            mediaVolume = volPct,
            screenTimeoutS = timeoutS,
            dnd = dnd,
            batteryLevel = batteryPct,
            batteryTempC = (tempTenths / 10.0),
            batteryVoltageV = (voltageMv / 1000.0),
            charging = charging,
            chargingState = chargingState,
            wifiSsid = ssid,
            wifiRssiDbm = rssi,
            ipAddress = ip,
            foregroundApp = if (permissions.usageStats) queryForegroundPackage() else null,
            uptimeS = SystemClock.elapsedRealtime() / 1000L,
            permissions = permissions,
        )
    }

    fun collectPermissions(): PermissionStatus {
        val adminComponent = ComponentName(context, DroidBridgeAdminReceiver::class.java)
        val notifGranted = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED

        val locationGranted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION,
        ) == PackageManager.PERMISSION_GRANTED

        return PermissionStatus(
            deviceAdmin = dpm.isAdminActive(adminComponent),
            writeSettings = Settings.System.canWrite(context),
            overlay = Settings.canDrawOverlays(context),
            dndPolicy = notificationManager.isNotificationPolicyAccessGranted,
            batteryUnrestricted = powerManager.isIgnoringBatteryOptimizations(context.packageName),
            notifications = notifGranted,
            usageStats = hasUsageStatsPermission(),
            location = locationGranted,
        )
    }

    private fun readWifiAndIp(caps: NetworkCapabilities?): Triple<String?, Int?, String?> {
        val transportWifi = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            caps?.transportInfo as? WifiInfo
        } else {
            null
        }
        @Suppress("DEPRECATION")
        val legacyWifi = runCatching { wifiManager.connectionInfo }.getOrNull()

        val transportSsid = cleanSsid(transportWifi?.ssid)
        val legacySsid = cleanSsid(legacyWifi?.ssid)
        val ssid = transportSsid ?: legacySsid

        val rssi = (transportWifi?.rssi?.takeIf { it > -127 && it < 0 })
            ?: legacyWifi?.rssi?.takeIf { it > -127 && it < 0 }

        val active = cm.activeNetwork
        val linkProps = cm.getLinkProperties(active)
        val ip = linkProps?.linkAddresses
            ?.map { it.address }
            ?.firstOrNull { it is Inet4Address && !it.isLoopbackAddress }
            ?.hostAddress

        return Triple(ssid, rssi, ip)
    }

    private fun cleanSsid(raw: String?): String? {
        val trimmed = raw?.removeSurrounding("\"")?.trim() ?: return null
        return trimmed.takeIf {
            it.isNotBlank() && !it.equals("<unknown ssid>", ignoreCase = true)
        }
    }

    private fun hasUsageStatsPermission(): Boolean {
        val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            appOps.unsafeCheckOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName,
            )
        } else {
            @Suppress("DEPRECATION")
            appOps.checkOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName,
            )
        }
        return mode == AppOpsManager.MODE_ALLOWED
    }

    private fun queryForegroundPackage(): String? {
        val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager ?: return null
        val end = System.currentTimeMillis()
        val start = end - (30 * 60 * 1000L)
        val events = runCatching { usm.queryEvents(start, end) }.getOrNull() ?: return null
        val event = UsageEvents.Event()
        var lastPkg: String? = null
        while (events.hasNextEvent()) {
            events.getNextEvent(event)
            if (event.eventType == UsageEvents.Event.ACTIVITY_RESUMED) {
                lastPkg = event.packageName
            }
        }
        return lastPkg
    }

    private fun isPrivateIpString(ip: String): Boolean {
        return runCatching {
            LocalHttpServer.isPrivateAddress(java.net.InetAddress.getByName(ip))
        }.getOrDefault(false)
    }
}
