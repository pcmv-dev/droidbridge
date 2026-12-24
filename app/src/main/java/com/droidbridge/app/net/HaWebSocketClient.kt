package com.droidbridge.app.net

import com.droidbridge.app.model.ActiveTransport
import com.droidbridge.app.model.BridgeConfig
import com.droidbridge.app.model.ConnectionStatus
import com.droidbridge.app.model.DeviceMeta
import com.droidbridge.app.model.DeviceSnapshot
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.selects.select
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import java.util.concurrent.TimeUnit

data class CommandExecutionResult(
    val ok: Boolean,
    val error: String? = null,
)

class HaWebSocketClient(
    private val scope: CoroutineScope,
    private val meta: DeviceMeta,
    private val configProvider: () -> BridgeConfig,
    private val networkProvider: () -> NetworkContext,
    private val snapshotProvider: () -> DeviceSnapshot,
    private val lastCommandProvider: () -> String?,
    private val onCommand: suspend (action: String, params: Map<String, Any?>) -> CommandExecutionResult,
    private val onEventLog: (direction: String, action: String, ok: Boolean, detail: String?) -> Unit,
) {
    private val client = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(0, TimeUnit.MILLISECONDS)
        .pingInterval(25, TimeUnit.SECONDS)
        .build()

    private val _status = MutableStateFlow(ConnectionStatus())
    val status: StateFlow<ConnectionStatus> = _status.asStateFlow()

    @Volatile
    private var activeSocket: WebSocket? = null

    @Volatile
    private var activeCandidate: CandidateEndpoint? = null

    @Volatile
    private var connectStartedMs: Long = 0L

    private var loopJob: Job? = null

    @Volatile
    private var attemptEpoch: Long = 0L

    private val wakeSignal = Channel<Unit>(Channel.CONFLATED)

    @Volatile
    private var lastLoggedFailureDetail: String? = null

    val isConnected: Boolean
        get() = activeSocket != null

    @Synchronized
    fun start() {
        if (loopJob?.isActive == true) return
        loopJob = scope.launch(Dispatchers.IO) {
            runLoop()
        }
    }

    @Synchronized
    fun reconnectNow() {
        attemptEpoch += 1
        lastLoggedFailureDetail = null
        closeCurrentSocket("Config or network changed")
        wakeSignal.trySend(Unit)
    }

    @Synchronized
    fun stop() {
        loopJob?.cancel()
        loopJob = null
        closeCurrentSocket("Client stopped")
        _status.value = ConnectionStatus(
            activeTransport = ActiveTransport.OFFLINE,
            statusDetail = "Stopped",
        )
    }

    fun pushState() {
        val sock = activeSocket ?: return
        val candidate = activeCandidate ?: return
        val cfg = configProvider()
        val snap = snapshotProvider()
        val payload = ProtocolCodec.encodeState(
            snapshot = snap,
            config = cfg,
            activeTransport = candidate.transport,
            lastCommand = lastCommandProvider(),
        )
        sock.send(payload)
    }

    fun sendCleanupEntities(exposedControls: Set<String>): Boolean {
        val sock = activeSocket ?: return false
        return sock.send(ProtocolCodec.encodeCleanupEntities(exposedControls))
    }

    private suspend fun runLoop() {
        var backoffMs = 2_000L
        var candidateIdx = 0

        while (scope.isActive) {
            val cfg = configProvider()
            if (!cfg.isHaConfigured) {
                closeCurrentSocket("Not configured")
                _status.value = ConnectionStatus(
                    activeTransport = ActiveTransport.OFFLINE,
                    statusDetail = "Configure HA URL & token",
                )
                // Sleep until config changes instead of polling.
                wakeSignal.receive()
                backoffMs = 2_000L
                continue
            }

            val network = networkProvider()
            val candidates = EndpointSelector.selectCandidates(cfg, network)
            if (candidates.isEmpty()) {
                closeCurrentSocket("No eligible network")
                _status.value = ConnectionStatus(
                    activeTransport = ActiveTransport.OFFLINE,
                    statusDetail = if (cfg.transportMode.wireValue == "lan_only") {
                        "Waiting for Home Wi-Fi"
                    } else {
                        "Network unavailable"
                    },
                )
                // Rely on ConnectivityManager callbacks / config updates; safety check every 60s.
                awaitWakeOrTimeout(60_000L)
                backoffMs = 2_000L
                continue
            }

            val candidate = candidates[candidateIdx % candidates.size]
            candidateIdx++

            val epochAtStart = attemptEpoch
            val connected = openAndHoldConnection(cfg, candidate, epochAtStart)
            if (connected) {
                backoffMs = 2_000L
                candidateIdx = 0
                lastLoggedFailureDetail = null
            } else {
                val jitter = (0..500).random()
                val wokenEarly = awaitWakeOrTimeout((backoffMs + jitter).coerceAtMost(300_000L))
                backoffMs = if (wokenEarly) {
                    2_000L
                } else {
                    (backoffMs * 2).coerceAtMost(300_000L)
                }
            }
        }
    }

    private suspend fun awaitWakeOrTimeout(durationMs: Long): Boolean =
        withTimeoutOrNull(durationMs) { wakeSignal.receive(); true } != null

    private suspend fun openAndHoldConnection(
        cfg: BridgeConfig,
        candidate: CandidateEndpoint,
        epochAtStart: Long,
    ): Boolean {
        val hold = HoldState()

        connectStartedMs = System.currentTimeMillis()
        _status.value = ConnectionStatus(
            activeTransport = ActiveTransport.OFFLINE,
            activeEndpointLabel = candidate.displayHost,
            statusDetail = "Connecting (${candidate.transport.label})…",
        )

        val request = Request.Builder()
            .url(candidate.wsUrl)
            .header("Authorization", "Bearer ${cfg.token}")
            .build()

        val ws = client.newWebSocket(
            request,
            object : WebSocketListener() {
                override fun onOpen(webSocket: WebSocket, response: Response) {
                    val rtt = (System.currentTimeMillis() - connectStartedMs).coerceAtLeast(1L)
                    activeSocket = webSocket
                    activeCandidate = candidate
                    hold.wasConnected = true
                    lastLoggedFailureDetail = null

                    val hello = ProtocolCodec.encodeHello(
                        config = cfg,
                        meta = meta,
                        activeTransport = candidate.transport,
                        capabilities = snapshotProvider().permissions.toCapabilitiesMap(),
                    )
                    webSocket.send(hello)

                    _status.value = ConnectionStatus(
                        activeTransport = candidate.transport,
                        activeEndpointLabel = candidate.displayHost,
                        rttMs = rtt,
                        statusDetail = "Connected · ${candidate.transport.label}",
                    )
                    onEventLog("→", "hello (${candidate.transport.wireValue})", true, "${rtt}ms")
                }

                override fun onMessage(webSocket: WebSocket, text: String) {
                    handleIncomingText(webSocket, candidate, text)
                }

                override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                    webSocket.close(1000, null)
                }

                override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                    if (activeSocket === webSocket) {
                        activeSocket = null
                        activeCandidate = null
                        _status.value = ConnectionStatus(
                            activeTransport = ActiveTransport.OFFLINE,
                            activeEndpointLabel = candidate.displayHost,
                            statusDetail = reason.ifBlank { "Disconnected" },
                        )
                    }
                    hold.done.complete(Unit)
                }

                override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                    val isCurrent = activeSocket === webSocket
                    if (isCurrent) {
                        activeSocket = null
                        activeCandidate = null
                    }
                    if (isCurrent || activeSocket == null) {
                        val detail = when {
                            response?.code == 401 -> "Auth rejected (401)"
                            response?.code == 404 -> "Unknown device_id (404)"
                            else -> t.message ?: "Connection failed"
                        }
                        _status.value = ConnectionStatus(
                            activeTransport = ActiveTransport.OFFLINE,
                            activeEndpointLabel = candidate.displayHost,
                            statusDetail = detail,
                        )
                        if (detail != lastLoggedFailureDetail) {
                            lastLoggedFailureDetail = detail
                            onEventLog("!", "ws_error", false, detail)
                        }
                    }
                    hold.done.complete(Unit)
                }
            },
        )

        // Suspend without polling until socket closes/fails or reconnect is requested.
        while (scope.isActive && !hold.done.isCompleted) {
            if (epochAtStart != attemptEpoch) {
                ws.close(1000, "Reconnect requested")
                return hold.wasConnected
            }
            select<Unit> {
                hold.done.onAwait {}
                wakeSignal.onReceive {}
            }
        }
        if (!hold.done.isCompleted) {
            ws.close(1000, "Scope cancelled")
        }
        return hold.wasConnected
    }

    private fun handleIncomingText(
        webSocket: WebSocket,
        candidate: CandidateEndpoint,
        text: String,
    ) {
        val frame = runCatching { ProtocolCodec.decodeIncoming(text) }.getOrNull() ?: return
        when (frame) {
            is IncomingFrame.HelloAck -> {
                pushState()
            }

            is IncomingFrame.Command -> {
                scope.launch(Dispatchers.IO) {
                    val res = runCatching { onCommand(frame.action, frame.params) }
                        .getOrElse { err -> CommandExecutionResult(false, err.message ?: "Command error") }
                    val ack = ProtocolCodec.encodeCmdAck(
                        id = frame.id,
                        action = frame.action,
                        ok = res.ok,
                        error = res.error,
                    )
                    webSocket.send(ack)
                    onEventLog("←", frame.action, res.ok, res.error)
                    if (activeSocket === webSocket) {
                        activeCandidate = candidate
                        pushState()
                    }
                }
            }

            is IncomingFrame.Pong, is IncomingFrame.Unknown -> Unit
        }
    }

    private fun closeCurrentSocket(reason: String) {
        val sock = activeSocket
        activeSocket = null
        activeCandidate = null
        sock?.close(1000, reason)
    }

    private class HoldState {
        @Volatile
        var wasConnected = false
        val done = CompletableDeferred<Unit>()
    }
}
