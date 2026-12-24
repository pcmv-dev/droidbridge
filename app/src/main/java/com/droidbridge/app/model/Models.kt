package com.droidbridge.app.model

enum class TransportMode(val wireValue: String, val label: String) {
    LAN_ONLY("lan_only", "LAN Only"),
    REMOTE_AUTO("remote_auto", "Remote Auto");

    companion object {
        fun fromWire(value: String?): TransportMode {
            return entries.firstOrNull { it.wireValue == value } ?: LAN_ONLY
        }
    }
}

enum class ActiveTransport(val wireValue: String, val label: String) {
    LAN("lan", "Home Wi-Fi"),
    REMOTE("remote", "Remote"),
    OFFLINE("offline", "Offline");
}

data class DeviceMeta(
    val model: String,
    val manufacturer: String,
    val androidVersion: String,
    val appVersion: String,
)

object ExposedControl {
    const val SCREEN = "screen"
    const val BLACKOUT = "blackout"
    const val KEEP_AWAKE = "keep_awake"
    const val AUTO_BRIGHTNESS = "auto_brightness"
    const val DND = "dnd"
    const val BRIGHTNESS = "brightness"
    const val MEDIA_VOLUME = "media_volume"
    const val SCREEN_TIMEOUT = "screen_timeout"
    const val APP_LAUNCH = "app_launch"
    const val TRANSPORT_MODE = "transport_mode"

    val ALL_KEYS: Set<String> = linkedSetOf(
        SCREEN,
        BLACKOUT,
        KEEP_AWAKE,
        AUTO_BRIGHTNESS,
        DND,
        BRIGHTNESS,
        MEDIA_VOLUME,
        SCREEN_TIMEOUT,
        APP_LAUNCH,
        TRANSPORT_MODE,
    )

    val WALL_PANEL_KEYS: Set<String> = linkedSetOf(
        SCREEN,
        BLACKOUT,
        KEEP_AWAKE,
        AUTO_BRIGHTNESS,
        BRIGHTNESS,
        SCREEN_TIMEOUT,
        APP_LAUNCH,
        TRANSPORT_MODE,
    )

    val MINIMAL_KEYS: Set<String> = linkedSetOf(
        SCREEN,
        TRANSPORT_MODE,
    )
}

data class BridgeConfig(
    val deviceId: String = "",
    val deviceName: String = "",
    val token: String = "",
    val localHaUrl: String = "http://10.1.1.25:8123",
    val remoteHaUrl: String = "",
    val transportMode: TransportMode = TransportMode.LAN_ONLY,
    val allowedSsidsCsv: String = "",
    val pinnedAppPackage: String = "net.oxog.phonebox.deskpanel",
    val localHttpEnabled: Boolean = true,
    val localHttpPort: Int = 8771,
    val localHttpToken: String = "",
    val autoStartOnBoot: Boolean = true,
    val exposedControls: Set<String> = ExposedControl.ALL_KEYS,
) {
    val allowedSsids: List<String>
        get() = allowedSsidsCsv
            .split(",")
            .map { it.trim() }
            .filter { it.isNotEmpty() }

    val isHaConfigured: Boolean
        get() = deviceId.isNotBlank() &&
            token.isNotBlank() &&
            (localHaUrl.isNotBlank() || remoteHaUrl.isNotBlank())
}

data class PermissionStatus(
    val deviceAdmin: Boolean = false,
    val writeSettings: Boolean = false,
    val overlay: Boolean = false,
    val dndPolicy: Boolean = false,
    val batteryUnrestricted: Boolean = false,
    val notifications: Boolean = false,
    val usageStats: Boolean = false,
    val location: Boolean = false,
) {
    val requiredGrantedCount: Int
        get() = listOf(
            deviceAdmin,
            writeSettings,
            overlay,
            dndPolicy,
            batteryUnrestricted,
            notifications,
        ).count { it }

    val requiredTotalCount: Int = 6

    val hasProblem: Boolean
        get() = requiredGrantedCount < requiredTotalCount

    fun toCapabilitiesMap(): Map<String, Boolean> = mapOf(
        "screen_wake" to true,
        "screen_sleep" to deviceAdmin,
        "blackout" to overlay,
        "keep_awake" to overlay,
        "brightness" to writeSettings,
        "media_volume" to true,
        "dnd" to dndPolicy,
        "launch_app" to true,
        "tts" to true,
        "chime" to true,
        "routine_trigger" to notifications,
    )

    fun toWireMap(): Map<String, Boolean> = mapOf(
        "device_admin" to deviceAdmin,
        "write_settings" to writeSettings,
        "overlay" to overlay,
        "dnd_policy" to dndPolicy,
        "battery_unrestricted" to batteryUnrestricted,
        "notifications" to notifications,
        "usage_stats" to usageStats,
        "location" to location,
    )
}

data class DeviceSnapshot(
    val screenOn: Boolean = true,
    val deviceLocked: Boolean = false,
    val blackout: Boolean = false,
    val keepAwake: Boolean = false,
    val brightness: Int = 50,
    val autoBrightness: Boolean = false,
    val mediaVolume: Int = 40,
    val screenTimeoutS: Int = 300,
    val dnd: Boolean = false,
    val batteryLevel: Int = 100,
    val batteryTempC: Double = 28.0,
    val batteryVoltageV: Double = 4.1,
    val charging: Boolean = false,
    val chargingState: String = "none",
    val wifiSsid: String? = null,
    val wifiRssiDbm: Int? = null,
    val ipAddress: String? = null,
    val foregroundApp: String? = null,
    val uptimeS: Long = 0L,
    val permissions: PermissionStatus = PermissionStatus(),
)

data class CommandLogEntry(
    val timestampLabel: String,
    val direction: String,
    val action: String,
    val ok: Boolean,
    val detail: String? = null,
)

data class PairingPayload(
    val deviceId: String,
    val token: String,
    val localUrl: String?,
    val remoteUrl: String?,
)

data class ConnectionStatus(
    val activeTransport: ActiveTransport = ActiveTransport.OFFLINE,
    val activeEndpointLabel: String = "",
    val rttMs: Long? = null,
    val statusDetail: String = "Disconnected",
)
