package com.droidbridge.app

import com.droidbridge.app.model.ActiveTransport
import com.droidbridge.app.model.BridgeConfig
import com.droidbridge.app.model.DeviceMeta
import com.droidbridge.app.model.DeviceSnapshot
import com.droidbridge.app.model.PermissionStatus
import com.droidbridge.app.model.TransportMode
import com.droidbridge.app.net.IncomingFrame
import com.droidbridge.app.net.ProtocolCodec
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ProtocolCodecTest {

    @Test
    fun `encodeHello and encodeState produce expected schema fields`() {
        val cfg = BridgeConfig(
            deviceId = "tab_a9_plus",
            deviceName = "Galaxy Tab A9+",
            token = "secret",
            transportMode = TransportMode.LAN_ONLY,
            pinnedAppPackage = "net.oxog.phonebox.deskpanel",
            localHttpEnabled = true,
            localHttpPort = 8771,
        )
        val meta = DeviceMeta("SM-X210", "samsung", "15", "0.1.0")
        val perms = PermissionStatus(
            deviceAdmin = true,
            writeSettings = true,
            overlay = true,
            dndPolicy = true,
            batteryUnrestricted = true,
            notifications = true,
        )

        val helloJson = JSONObject(
            ProtocolCodec.encodeHello(cfg, meta, ActiveTransport.LAN, perms.toCapabilitiesMap()),
        )
        assertEquals("hello", helloJson.getString("type"))
        assertEquals(1, helloJson.getInt("protocol"))
        assertEquals("tab_a9_plus", helloJson.getString("device_id"))
        assertEquals("SM-X210", helloJson.getString("model"))
        assertTrue(helloJson.getJSONObject("capabilities").getBoolean("screen_sleep"))
        assertTrue(helloJson.getJSONObject("capabilities").getBoolean("keep_awake"))

        val snap = DeviceSnapshot(
            screenOn = true,
            blackout = false,
            keepAwake = true,
            brightness = 65,
            mediaVolume = 40,
            batteryLevel = 84,
            batteryTempC = 31.2,
            charging = true,
            chargingState = "ac",
            wifiSsid = "HomeWiFi",
            ipAddress = "10.1.1.205",
            permissions = perms,
        )
        val stateJson = JSONObject(
            ProtocolCodec.encodeState(snap, cfg, ActiveTransport.LAN, "screen_wake: ok", "2026-12-09T07:50:00Z"),
        )
        assertEquals("state", stateJson.getString("type"))
        assertEquals("lan_only", stateJson.getString("transport_mode"))
        assertEquals(84, stateJson.getInt("battery_level"))
        assertEquals(65, stateJson.getInt("brightness"))
        assertFalse(stateJson.getBoolean("permission_problem"))
    }

    @Test
    fun `keep_awake capability tracks overlay permission`() {
        assertFalse(PermissionStatus(overlay = false).toCapabilitiesMap()["keep_awake"] ?: true)
        assertTrue(PermissionStatus(overlay = true).toCapabilitiesMap()["keep_awake"] ?: false)
    }

    @Test
    fun `decodeIncoming parses hello_ack cmd and pong`() {
        val ack = ProtocolCodec.decodeIncoming(
            """{"type":"hello_ack","protocol":1,"server_time":"2026-12-09T07:50:00Z","heartbeat_interval_s":30}""",
        ) as IncomingFrame.HelloAck
        assertEquals(30, ack.heartbeatIntervalS)

        val cmd = ProtocolCodec.decodeIncoming(
            """{"type":"cmd","id":"cmd_abc","action":"set_brightness","params":{"value":70}}""",
        ) as IncomingFrame.Command
        assertEquals("cmd_abc", cmd.id)
        assertEquals("set_brightness", cmd.action)
        assertEquals(70, (cmd.params["value"] as Number).toInt())

        val pong = ProtocolCodec.decodeIncoming("""{"type":"pong","ts":"123"}""") as IncomingFrame.Pong
        assertEquals("123", pong.ts)
    }

    @Test
    fun `encodeCmdAck serializes error and ok`() {
        val json = JSONObject(ProtocolCodec.encodeCmdAck("cmd_1", "screen_sleep", false, "No admin"))
        assertEquals("cmd_ack", json.getString("type"))
        assertFalse(json.getBoolean("ok"))
        assertEquals("No admin", json.getString("error"))
    }

    @Test
    fun `parsePairingUri parses valid URIs and rejects malformed`() {
        val valid = ProtocolCodec.parsePairingUri(
            "droidbridge://pair?device_id=Tab-A9%2B&token=tok_xyz123&local_url=http%3A%2F%2F10.1.1.25%3A8123&remote_url=https%3A%2F%2Fha.example.com",
        )
        assertNotNull(valid)
        assertEquals("tab_a9", valid!!.deviceId)
        assertEquals("tok_xyz123", valid.token)
        assertEquals("http://10.1.1.25:8123", valid.localUrl)
        assertEquals("https://ha.example.com", valid.remoteUrl)

        assertNull(ProtocolCodec.parsePairingUri("https://example.com/pair?device_id=a&token=b"))
        assertNull(ProtocolCodec.parsePairingUri("droidbridge://pair?device_id=a"))
    }
}
