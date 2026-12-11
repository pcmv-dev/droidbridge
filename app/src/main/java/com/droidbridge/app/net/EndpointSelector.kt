package com.droidbridge.app.net

import com.droidbridge.app.model.ActiveTransport
import com.droidbridge.app.model.BridgeConfig
import com.droidbridge.app.model.TransportMode
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

data class NetworkContext(
    val isWifiOrEthernet: Boolean,
    val isCellular: Boolean,
    val currentSsid: String?,
    val isPrivateLanIp: Boolean,
)

data class CandidateEndpoint(
    val transport: ActiveTransport,
    val wsUrl: String,
    val displayHost: String,
)

object EndpointSelector {

    fun toWebSocketUrl(baseUrl: String, deviceId: String): String? {
        val cleanBase = baseUrl.trim()
        val cleanId = deviceId.trim()
        if (cleanBase.isEmpty() || cleanId.isEmpty()) return null

        val withScheme = when {
            cleanBase.startsWith("https://", ignoreCase = true) ->
                "wss://" + cleanBase.substring("https://".length)

            cleanBase.startsWith("http://", ignoreCase = true) ->
                "ws://" + cleanBase.substring("http://".length)

            cleanBase.startsWith("wss://", ignoreCase = true) ||
                cleanBase.startsWith("ws://", ignoreCase = true) -> cleanBase

            else -> "ws://$cleanBase"
        }

        val trimmed = withScheme
            .trimEnd('/')
            .replace(Regex("/api/droidbridge/ws(?:/[^/]*)?$"), "")
        val encodedId = URLEncoder.encode(cleanId, StandardCharsets.UTF_8.name())
        return "$trimmed/api/droidbridge/ws/$encodedId"
    }

    fun extractDisplayHost(baseUrl: String): String {
        return baseUrl.trim()
            .removePrefix("https://")
            .removePrefix("http://")
            .removePrefix("wss://")
            .removePrefix("ws://")
            .trimEnd('/')
    }

    fun selectCandidates(
        config: BridgeConfig,
        network: NetworkContext,
    ): List<CandidateEndpoint> {
        if (config.deviceId.isBlank() || config.token.isBlank()) {
            return emptyList()
        }

        val localWs = toWebSocketUrl(config.localHaUrl, config.deviceId)
        val remoteWs = toWebSocketUrl(config.remoteHaUrl, config.deviceId)

        val allowedSsids = config.allowedSsids
        val ssidAllowed = allowedSsids.isEmpty() ||
            (network.currentSsid != null && allowedSsids.any { it.equals(network.currentSsid, ignoreCase = true) })

        val lanEligible = network.isWifiOrEthernet && !network.isCellular && ssidAllowed

        return when (config.transportMode) {
            TransportMode.LAN_ONLY -> {
                if (lanEligible && localWs != null) {
                    listOf(
                        CandidateEndpoint(
                            transport = ActiveTransport.LAN,
                            wsUrl = localWs,
                            displayHost = extractDisplayHost(config.localHaUrl),
                        )
                    )
                } else {
                    emptyList()
                }
            }

            TransportMode.REMOTE_AUTO -> {
                buildList {
                    if (lanEligible && localWs != null) {
                        add(
                            CandidateEndpoint(
                                transport = ActiveTransport.LAN,
                                wsUrl = localWs,
                                displayHost = extractDisplayHost(config.localHaUrl),
                            )
                        )
                    }
                    if (remoteWs != null && (network.isWifiOrEthernet || network.isCellular)) {
                        add(
                            CandidateEndpoint(
                                transport = ActiveTransport.REMOTE,
                                wsUrl = remoteWs,
                                displayHost = extractDisplayHost(config.remoteHaUrl),
                            )
                        )
                    }
                }
            }
        }
    }
}
