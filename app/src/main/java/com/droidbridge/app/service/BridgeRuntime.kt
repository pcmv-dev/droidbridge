package com.droidbridge.app.service

import android.content.Context
import android.os.Build
import com.droidbridge.app.BuildConfig
import com.droidbridge.app.control.BlackoutOverlayController
import com.droidbridge.app.control.DeviceController
import com.droidbridge.app.control.DeviceTelemetryCollector
import com.droidbridge.app.data.ConfigStore
import com.droidbridge.app.model.BridgeConfig
import com.droidbridge.app.model.CommandLogEntry
import com.droidbridge.app.model.ConnectionStatus
import com.droidbridge.app.model.DeviceMeta
import com.droidbridge.app.model.DeviceSnapshot
import com.droidbridge.app.model.PairingPayload
import com.droidbridge.app.net.CommandExecutionResult
import com.droidbridge.app.net.HaWebSocketClient
import com.droidbridge.app.net.LocalHttpServer
import com.droidbridge.app.net.ProtocolCodec
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.time.LocalTime
import java.time.format.DateTimeFormatter

class BridgeRuntime private constructor(context: Context) {

    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val timeFmt = DateTimeFormatter.ofPattern("HH:mm:ss")

    val configStore = ConfigStore(appContext)
    private val _snapshot = MutableStateFlow(DeviceSnapshot())
    val snapshot: StateFlow<DeviceSnapshot> = _snapshot.asStateFlow()

    private val _logs = MutableStateFlow<List<CommandLogEntry>>(emptyList())
    val logs: StateFlow<List<CommandLogEntry>> = _logs.asStateFlow()

    @Volatile
    private var lastCommandSummary: String? = null

    val overlayController: BlackoutOverlayController = BlackoutOverlayController(
        context = appContext,
        onStateChanged = { pushStateNow() },
    )

    val telemetryCollector = DeviceTelemetryCollector(appContext, overlayController)

    val controller: DeviceController = DeviceController(
        context = appContext,
        configStore = configStore,
        overlayController = overlayController,
        onReconnectRequested = { reconnectNow() },
        onStateRefreshRequested = { pushStateNow() },
    )

    private val meta = DeviceMeta(
        model = Build.MODEL ?: "Android",
        manufacturer = Build.MANUFACTURER ?: "Android",
        androidVersion = Build.VERSION.RELEASE ?: "",
        appVersion = BuildConfig.VERSION_NAME,
    )

    val wsClient: HaWebSocketClient = HaWebSocketClient(
        scope = scope,
        meta = meta,
        configProvider = { configStore.current },
        networkProvider = { telemetryCollector.collectNetworkContext() },
        snapshotProvider = {
            refreshSnapshot()
            _snapshot.value
        },
        lastCommandProvider = { lastCommandSummary },
        onCommand = { action, params ->
            val result = controller.execute(action, params)
            lastCommandSummary = if (result.ok) "$action: ok" else "$action: ${result.error ?: "err"}"
            refreshSnapshot()
            result
        },
        onEventLog = { dir, action, ok, detail ->
            appendLog(dir, action, ok, detail)
        },
    )

    val localHttpServer: LocalHttpServer = LocalHttpServer(
        scope = scope,
        tokenProvider = { configStore.current.localHttpToken },
        statusJsonProvider = {
            refreshSnapshot()
            ProtocolCodec.encodeState(
                snapshot = _snapshot.value,
                config = configStore.current,
                activeTransport = wsClient.status.value.activeTransport,
                lastCommand = lastCommandSummary,
            )
        },
        actionHandler = { action ->
            var out = CommandExecutionResult(false, "Timeout")
            kotlinx.coroutines.runBlocking {
                out = when (action) {
                    "blackout_on" -> controller.execute("set_blackout", mapOf("enabled" to true))
                    "blackout_off" -> controller.execute("set_blackout", mapOf("enabled" to false))
                    else -> controller.execute(action, emptyMap())
                }
            }
            lastCommandSummary = if (out.ok) "http.$action: ok" else "http.$action: ${out.error ?: "err"}"
            appendLog("LAN", "http.$action", out.ok, out.error)
            pushStateNow()
            out.ok to out.error
        },
    )

    val config: StateFlow<BridgeConfig> = configStore.config
    val connectionStatus: StateFlow<ConnectionStatus> = wsClient.status

    init {
        refreshSnapshot()
    }

    fun startServices() {
        wsClient.start()
        syncHttpServer()
    }

    fun syncHttpServer() {
        val cfg = configStore.current
        if (cfg.localHttpEnabled) {
            localHttpServer.start(cfg.localHttpPort)
        } else {
            localHttpServer.stop()
        }
    }

    fun refreshSnapshot(): DeviceSnapshot {
        val snap = telemetryCollector.collectSnapshot()
        _snapshot.value = snap
        return snap
    }

    fun pushStateNow() {
        scope.launch {
            refreshSnapshot()
            wsClient.pushState()
        }
    }

    fun reconnectNow() {
        syncHttpServer()
        wsClient.reconnectNow()
        pushStateNow()
    }

    fun updateConfig(transform: (BridgeConfig) -> BridgeConfig) {
        configStore.update(transform)
        reconnectNow()
    }

    fun updateExposedControls(nextControls: Set<String>) {
        val updated = configStore.update { it.copy(exposedControls = nextControls) }
        val sent = wsClient.sendCleanupEntities(updated.exposedControls)
        appendLog("•", "exposed_controls (${updated.exposedControls.size})", sent, if (sent) "synced to HA" else "offline")
    }

    fun requestHaEntityCleanup() {
        val exposed = configStore.current.exposedControls
        val sent = wsClient.sendCleanupEntities(exposed)
        appendLog("•", "cleanup_entities", sent, if (sent) "${exposed.size} exposed" else "offline")
    }

    fun applyPairing(payload: PairingPayload) {
        configStore.applyPairing(payload)
        appendLog("•", "paired (${payload.deviceId})", true, payload.localUrl ?: payload.remoteUrl)
        reconnectNow()
    }

    fun executeLocalAction(action: String, params: Map<String, Any?> = emptyMap()) {
        scope.launch {
            val res = controller.execute(action, params)
            lastCommandSummary = if (res.ok) "ui.$action: ok" else "ui.$action: ${res.error ?: "err"}"
            appendLog("•", action, res.ok, res.error)
            refreshSnapshot()
            wsClient.pushState()
        }
    }

    fun clearLogs() {
        _logs.value = emptyList()
    }

    private fun appendLog(direction: String, action: String, ok: Boolean, detail: String?) {
        val entry = CommandLogEntry(
            timestampLabel = LocalTime.now().format(timeFmt),
            direction = direction,
            action = action,
            ok = ok,
            detail = detail,
        )
        _logs.value = (listOf(entry) + _logs.value).take(100)
    }

    companion object {
        @Volatile
        private var instance: BridgeRuntime? = null

        fun init(context: Context): BridgeRuntime = get(context)

        fun get(context: Context): BridgeRuntime {
            return instance ?: synchronized(this) {
                instance ?: BridgeRuntime(context).also { instance = it }
            }
        }
    }
}
