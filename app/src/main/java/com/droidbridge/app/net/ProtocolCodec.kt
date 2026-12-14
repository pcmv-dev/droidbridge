package com.droidbridge.app.net

import com.droidbridge.app.model.ActiveTransport
import com.droidbridge.app.model.BridgeConfig
import com.droidbridge.app.model.DeviceMeta
import com.droidbridge.app.model.DeviceSnapshot
import com.droidbridge.app.model.PairingPayload
import org.json.JSONArray
import org.json.JSONObject
import java.net.URI
import java.net.URLDecoder
import java.nio.charset.StandardCharsets
import java.time.Instant

sealed interface IncomingFrame {
    data class HelloAck(
        val protocol: Int,
        val serverTime: String,
        val heartbeatIntervalS: Int,
    ) : IncomingFrame

    data class Command(
        val id: String,
        val action: String,
        val params: Map<String, Any?>,
    ) : IncomingFrame

    data class Pong(val ts: String) : IncomingFrame

    data class Unknown(val type: String) : IncomingFrame
}

object ProtocolCodec {

    const val PROTOCOL_VERSION = 1

    fun encodeHello(
        config: BridgeConfig,
        meta: DeviceMeta,
        activeTransport: ActiveTransport,
        capabilities: Map<String, Boolean>,
    ): String {
        val obj = JSONObject()
        obj.put("type", "hello")
        obj.put("protocol", PROTOCOL_VERSION)
        obj.put("device_id", config.deviceId)
        obj.put("device_name", config.deviceName)
        obj.put("model", meta.model)
        obj.put("manufacturer", meta.manufacturer)
        obj.put("android_version", meta.androidVersion)
        obj.put("app_version", meta.appVersion)
        obj.put("transport", activeTransport.wireValue)
        obj.put("capabilities", JSONObject(capabilities))
        obj.put("exposed_controls", JSONArray(config.exposedControls.sorted()))
        return obj.toString()
    }

    fun encodeState(
        snapshot: DeviceSnapshot,
        config: BridgeConfig,
        activeTransport: ActiveTransport,
        lastCommand: String?,
        ts: String = Instant.now().toString(),
    ): String {
        val obj = JSONObject()
        obj.put("type", "state")
        obj.put("ts", ts)
        obj.put("transport", activeTransport.wireValue)
        obj.put("transport_mode", config.transportMode.wireValue)
        obj.put("screen_on", snapshot.screenOn)
        obj.put("device_locked", snapshot.deviceLocked)
        obj.put("blackout", snapshot.blackout)
        obj.put("keep_awake", snapshot.keepAwake)
        obj.put("brightness", snapshot.brightness)
        obj.put("auto_brightness", snapshot.autoBrightness)
        obj.put("media_volume", snapshot.mediaVolume)
        obj.put("screen_timeout_s", snapshot.screenTimeoutS)
        obj.put("dnd", snapshot.dnd)
        obj.put("battery_level", snapshot.batteryLevel)
        obj.put("battery_temp_c", snapshot.batteryTempC)
        obj.put("battery_voltage_v", snapshot.batteryVoltageV)
        obj.put("charging", snapshot.charging)
        obj.put("charging_state", snapshot.chargingState)
        obj.put("wifi_ssid", snapshot.wifiSsid ?: JSONObject.NULL)
        obj.put("wifi_rssi_dbm", snapshot.wifiRssiDbm ?: JSONObject.NULL)
        obj.put("ip_address", snapshot.ipAddress ?: JSONObject.NULL)
        obj.put("foreground_app", snapshot.foregroundApp ?: JSONObject.NULL)
        obj.put("pinned_app", config.pinnedAppPackage)
        obj.put("uptime_s", snapshot.uptimeS)
        obj.put("local_http_enabled", config.localHttpEnabled)
        obj.put("local_http_port", config.localHttpPort)
        obj.put("permissions", JSONObject(snapshot.permissions.toWireMap()))
        obj.put("permission_problem", snapshot.permissions.hasProblem)
        obj.put("last_command", lastCommand ?: JSONObject.NULL)
        obj.put("exposed_controls", JSONArray(config.exposedControls.sorted()))
        return obj.toString()
    }

    fun encodeCleanupEntities(exposedControls: Set<String>): String {
        val obj = JSONObject()
        obj.put("type", "cleanup_entities")
        obj.put("exposed_controls", JSONArray(exposedControls.sorted()))
        return obj.toString()
    }

    fun encodeCmdAck(
        id: String,
        action: String,
        ok: Boolean,
        error: String? = null,
    ): String {
        val obj = JSONObject()
        obj.put("type", "cmd_ack")
        obj.put("id", id)
        obj.put("action", action)
        obj.put("ok", ok)
        obj.put("error", error ?: JSONObject.NULL)
        return obj.toString()
    }

    fun encodePing(ts: String = Instant.now().toString()): String {
        return JSONObject()
            .put("type", "ping")
            .put("ts", ts)
            .toString()
    }

    fun decodeIncoming(raw: String): IncomingFrame {
        val obj = JSONObject(raw)
        val type = obj.optString("type", "")
        return when (type) {
            "hello_ack" -> IncomingFrame.HelloAck(
                protocol = obj.optInt("protocol", PROTOCOL_VERSION),
                serverTime = obj.optString("server_time", ""),
                heartbeatIntervalS = obj.optInt("heartbeat_interval_s", 30),
            )

            "cmd" -> IncomingFrame.Command(
                id = obj.getString("id"),
                action = obj.getString("action"),
                params = jsonObjectToMap(obj.optJSONObject("params")),
            )

            "pong" -> IncomingFrame.Pong(ts = obj.optString("ts", ""))

            else -> IncomingFrame.Unknown(type)
        }
    }

    fun parsePairingUri(rawUri: String): PairingPayload? {
        val trimmed = rawUri.trim()
        if (trimmed.isBlank()) return null
        val uri = runCatching { URI(trimmed) }.getOrNull() ?: return null
        if (!uri.scheme.equals("droidbridge", ignoreCase = true) ||
            !uri.host.equals("pair", ignoreCase = true)
        ) {
            return null
        }

        val params = parseQueryParams(uri.rawQuery ?: "")
        val deviceId = params["device_id"]
            ?.trim()
            ?.lowercase()
            ?.replace(Regex("[^a-z0-9_]"), "_")
            ?.trim('_')
            .orEmpty()
        val token = params["token"]?.trim().orEmpty()
        if (deviceId.isBlank() || token.isBlank()) {
            return null
        }

        return PairingPayload(
            deviceId = deviceId,
            token = token,
            localUrl = params["local_url"]?.trim()?.takeIf { it.isNotEmpty() },
            remoteUrl = params["remote_url"]?.trim()?.takeIf { it.isNotEmpty() },
        )
    }

    private fun parseQueryParams(rawQuery: String): Map<String, String> {
        if (rawQuery.isBlank()) return emptyMap()
        val out = linkedMapOf<String, String>()
        for (pair in rawQuery.split("&")) {
            val idx = pair.indexOf('=')
            if (idx <= 0) continue
            val key = URLDecoder.decode(pair.substring(0, idx), StandardCharsets.UTF_8.name())
            val value = URLDecoder.decode(pair.substring(idx + 1), StandardCharsets.UTF_8.name())
            out[key] = value
        }
        return out
    }

    private fun jsonObjectToMap(obj: JSONObject?): Map<String, Any?> {
        if (obj == null) return emptyMap()
        val map = linkedMapOf<String, Any?>()
        val keys = obj.keys()
        while (keys.hasNext()) {
            val key = keys.next()
            val value = obj.get(key)
            map[key] = when (value) {
                JSONObject.NULL -> null
                is JSONObject -> jsonObjectToMap(value)
                is JSONArray -> jsonArrayToList(value)
                else -> value
            }
        }
        return map
    }

    private fun jsonArrayToList(arr: JSONArray): List<Any?> {
        return List(arr.length()) { idx ->
            when (val value = arr.get(idx)) {
                JSONObject.NULL -> null
                is JSONObject -> jsonObjectToMap(value)
                is JSONArray -> jsonArrayToList(value)
                else -> value
            }
        }
    }
}
