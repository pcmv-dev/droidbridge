package com.droidbridge.app

import com.droidbridge.app.model.ActiveTransport
import com.droidbridge.app.model.BridgeConfig
import com.droidbridge.app.model.TransportMode
import com.droidbridge.app.net.EndpointSelector
import com.droidbridge.app.net.NetworkContext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EndpointSelectorTest {

    @Test
    fun `toWebSocketUrl normalizes http https trailing slashes and missing scheme`() {
        assertEquals(
            "ws://10.1.1.25:8123/api/droidbridge/ws/tab_a9",
            EndpointSelector.toWebSocketUrl("http://10.1.1.25:8123/", "tab_a9"),
        )
        assertEquals(
            "wss://ha.example.com/api/droidbridge/ws/s21_fe",
            EndpointSelector.toWebSocketUrl("https://ha.example.com///", "s21_fe"),
        )
        assertEquals(
            "ws://10.1.1.25:8123/api/droidbridge/ws/tab_a9",
            EndpointSelector.toWebSocketUrl("10.1.1.25:8123", "tab_a9"),
        )
        assertEquals(
            "wss://ha.example.com/api/droidbridge/ws/tab_a9",
            EndpointSelector.toWebSocketUrl("https://ha.example.com/api/droidbridge/ws/old", "tab_a9"),
        )
        assertNull(EndpointSelector.toWebSocketUrl("", "tab_a9"))
    }

    @Test
    fun `lan only blocks cellular and foreign ssids`() {
        val cfg = BridgeConfig(
            deviceId = "tab_a9",
            token = "tok_1234567890",
            localHaUrl = "http://10.1.1.25:8123",
            remoteHaUrl = "https://ha.example.com",
            transportMode = TransportMode.LAN_ONLY,
            allowedSsidsCsv = "HomeWiFi, HomeWiFi5G",
        )

        val cellular = NetworkContext(
            isWifiOrEthernet = false,
            isCellular = true,
            currentSsid = null,
            isPrivateLanIp = false,
        )
        assertTrue(EndpointSelector.selectCandidates(cfg, cellular).isEmpty())

        val foreignWifi = NetworkContext(
            isWifiOrEthernet = true,
            isCellular = false,
            currentSsid = "CoffeeShop",
            isPrivateLanIp = true,
        )
        assertTrue(EndpointSelector.selectCandidates(cfg, foreignWifi).isEmpty())

        val homeWifi = NetworkContext(
            isWifiOrEthernet = true,
            isCellular = false,
            currentSsid = "homewifi5g",
            isPrivateLanIp = true,
        )
        val candidates = EndpointSelector.selectCandidates(cfg, homeWifi)
        assertEquals(1, candidates.size)
        assertEquals(ActiveTransport.LAN, candidates[0].transport)
    }

    @Test
    fun `remote auto prefers lan on home wifi and falls back to remote`() {
        val cfg = BridgeConfig(
            deviceId = "s21_fe",
            token = "tok_1234567890",
            localHaUrl = "http://10.1.1.25:8123",
            remoteHaUrl = "https://ha.example.com",
            transportMode = TransportMode.REMOTE_AUTO,
            allowedSsidsCsv = "HomeWiFi",
        )

        val homeWifi = NetworkContext(
            isWifiOrEthernet = true,
            isCellular = false,
            currentSsid = "HomeWiFi",
            isPrivateLanIp = true,
        )
        val both = EndpointSelector.selectCandidates(cfg, homeWifi)
        assertEquals(listOf(ActiveTransport.LAN, ActiveTransport.REMOTE), both.map { it.transport })

        val awayCell = NetworkContext(
            isWifiOrEthernet = false,
            isCellular = true,
            currentSsid = null,
            isPrivateLanIp = false,
        )
        val remoteOnly = EndpointSelector.selectCandidates(cfg, awayCell)
        assertEquals(listOf(ActiveTransport.REMOTE), remoteOnly.map { it.transport })
    }
}
