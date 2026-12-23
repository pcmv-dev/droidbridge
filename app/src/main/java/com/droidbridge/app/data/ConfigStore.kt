package com.droidbridge.app.data

import android.content.Context
import android.content.SharedPreferences
import android.os.Build
import android.os.UserManager
import com.droidbridge.app.model.BridgeConfig
import com.droidbridge.app.model.ExposedControl
import com.droidbridge.app.model.PairingPayload
import com.droidbridge.app.model.TransportMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.security.SecureRandom

class ConfigStore(context: Context) {

    private val storageContext: Context = context.createDeviceProtectedStorageContext().also { deviceProtected ->
        val unlocked = runCatching {
            context.getSystemService(UserManager::class.java)?.isUserUnlocked == true
        }.getOrDefault(false)
        if (unlocked) {
            runCatching { deviceProtected.moveSharedPreferencesFrom(context, PREFS_NAME) }
        }
    }

    private val prefs: SharedPreferences =
        storageContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _config = MutableStateFlow(load())
    val config: StateFlow<BridgeConfig> = _config.asStateFlow()

    val current: BridgeConfig
        get() = _config.value

    private fun load(): BridgeConfig {
        var httpToken = prefs.getString(KEY_LOCAL_HTTP_TOKEN, "").orEmpty()
        if (httpToken.isBlank()) {
            httpToken = generateRandomHex(16)
            prefs.edit().putString(KEY_LOCAL_HTTP_TOKEN, httpToken).apply()
        }

        val defaultId = normalizeDeviceId(Build.MODEL)
        val storedId = prefs.getString(KEY_DEVICE_ID, defaultId).orEmpty()
        val storedName = prefs.getString(KEY_DEVICE_NAME, Build.MODEL ?: "Android Panel").orEmpty()
        val storedExposed = if (prefs.contains(KEY_EXPOSED_CONTROLS)) {
            prefs.getStringSet(KEY_EXPOSED_CONTROLS, emptySet()).orEmpty().toSet()
        } else {
            ExposedControl.ALL_KEYS
        }

        return BridgeConfig(
            deviceId = storedId,
            deviceName = storedName,
            token = prefs.getString(KEY_TOKEN, "").orEmpty(),
            localHaUrl = prefs.getString(KEY_LOCAL_HA_URL, "http://10.1.1.25:8123").orEmpty(),
            remoteHaUrl = prefs.getString(KEY_REMOTE_HA_URL, "").orEmpty(),
            transportMode = TransportMode.fromWire(prefs.getString(KEY_TRANSPORT_MODE, TransportMode.LAN_ONLY.wireValue)),
            allowedSsidsCsv = prefs.getString(KEY_ALLOWED_SSIDS, "").orEmpty(),
            pinnedAppPackage = prefs.getString(KEY_PINNED_APP, "net.oxog.phonebox.deskpanel").orEmpty(),
            localHttpEnabled = prefs.getBoolean(KEY_LOCAL_HTTP_ENABLED, true),
            localHttpPort = prefs.getInt(KEY_LOCAL_HTTP_PORT, 8771),
            localHttpToken = httpToken,
            autoStartOnBoot = prefs.getBoolean(KEY_AUTO_START, true),
            exposedControls = storedExposed,
        )
    }

    fun update(transform: (BridgeConfig) -> BridgeConfig): BridgeConfig {
        val next = transform(_config.value).let { raw ->
            raw.copy(
                deviceId = normalizeDeviceId(raw.deviceId),
                localHttpPort = raw.localHttpPort.coerceIn(1024, 65535),
            )
        }
        prefs.edit()
            .putString(KEY_DEVICE_ID, next.deviceId)
            .putString(KEY_DEVICE_NAME, next.deviceName)
            .putString(KEY_TOKEN, next.token.trim())
            .putString(KEY_LOCAL_HA_URL, next.localHaUrl.trim())
            .putString(KEY_REMOTE_HA_URL, next.remoteHaUrl.trim())
            .putString(KEY_TRANSPORT_MODE, next.transportMode.wireValue)
            .putString(KEY_ALLOWED_SSIDS, next.allowedSsidsCsv.trim())
            .putString(KEY_PINNED_APP, next.pinnedAppPackage.trim())
            .putBoolean(KEY_LOCAL_HTTP_ENABLED, next.localHttpEnabled)
            .putInt(KEY_LOCAL_HTTP_PORT, next.localHttpPort)
            .putString(KEY_LOCAL_HTTP_TOKEN, next.localHttpToken.trim())
            .putBoolean(KEY_AUTO_START, next.autoStartOnBoot)
            .putStringSet(KEY_EXPOSED_CONTROLS, next.exposedControls.toSet())
            .apply()
        _config.value = next
        return next
    }

    fun applyPairing(payload: PairingPayload): BridgeConfig {
        return update { prev ->
            prev.copy(
                deviceId = payload.deviceId,
                token = payload.token,
                localHaUrl = payload.localUrl?.takeIf { it.isNotBlank() } ?: prev.localHaUrl,
                remoteHaUrl = payload.remoteUrl?.takeIf { it.isNotBlank() } ?: prev.remoteHaUrl,
            )
        }
    }

    companion object {
        private const val PREFS_NAME = "droidbridge_config"
        private const val KEY_DEVICE_ID = "device_id"
        private const val KEY_DEVICE_NAME = "device_name"
        private const val KEY_TOKEN = "token"
        private const val KEY_LOCAL_HA_URL = "local_ha_url"
        private const val KEY_REMOTE_HA_URL = "remote_ha_url"
        private const val KEY_TRANSPORT_MODE = "transport_mode"
        private const val KEY_ALLOWED_SSIDS = "allowed_ssids"
        private const val KEY_PINNED_APP = "pinned_app"
        private const val KEY_LOCAL_HTTP_ENABLED = "local_http_enabled"
        private const val KEY_LOCAL_HTTP_PORT = "local_http_port"
        private const val KEY_LOCAL_HTTP_TOKEN = "local_http_token"
        private const val KEY_AUTO_START = "auto_start"
        private const val KEY_EXPOSED_CONTROLS = "exposed_controls"

        fun normalizeDeviceId(raw: String?): String {
            return (raw ?: "")
                .trim()
                .lowercase()
                .replace(Regex("[^a-z0-9_]"), "_")
                .trim('_')
        }

        private fun generateRandomHex(byteCount: Int): String {
            val bytes = ByteArray(byteCount)
            SecureRandom().nextBytes(bytes)
            return bytes.joinToString("") { "%02x".format(it) }
        }
    }
}
