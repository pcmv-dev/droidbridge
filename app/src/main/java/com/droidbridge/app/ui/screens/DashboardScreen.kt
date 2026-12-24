package com.droidbridge.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.droidbridge.app.BuildConfig
import com.droidbridge.app.model.ExposedControl
import com.droidbridge.app.model.TransportMode
import com.droidbridge.app.ui.DroidBridgeUiState
import com.droidbridge.app.ui.components.DeviceHealthCard
import com.droidbridge.app.ui.components.TitaniumStatusBanner
import com.droidbridge.app.ui.components.TransportModeSegmentedPill
import com.droidbridge.app.ui.theme.DbColors

@Composable
fun DashboardScreen(
    state: DroidBridgeUiState,
    onSelectTransportMode: (TransportMode) -> Unit,
    onReconnect: () -> Unit,
    onRefreshStatus: () -> Unit,
    onFixPermissions: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scroll = rememberScrollState()
    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(scroll)
            .padding(horizontal = 18.dp, vertical = 8.dp),
    ) {
        val isWide = maxWidth >= 600.dp

        if (isWide) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    TitaniumStatusBanner(
                        connection = state.connection,
                        snapshot = state.snapshot,
                        isConfigured = state.config.isHaConfigured,
                    )
                    TransportModeSegmentedPill(
                        selected = state.config.transportMode,
                        onSelect = onSelectTransportMode,
                    )
                    BridgeActionsCard(
                        state = state,
                        onReconnect = onReconnect,
                        onRefreshStatus = onRefreshStatus,
                    )
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    DeviceHealthCard(
                        snapshot = state.snapshot,
                        onFixPermissions = onFixPermissions,
                    )
                    TelemetrySummaryCard(state = state)
                }
            }
        } else {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                TitaniumStatusBanner(
                    connection = state.connection,
                    snapshot = state.snapshot,
                    isConfigured = state.config.isHaConfigured,
                )
                TransportModeSegmentedPill(
                    selected = state.config.transportMode,
                    onSelect = onSelectTransportMode,
                )
                BridgeActionsCard(
                    state = state,
                    onReconnect = onReconnect,
                    onRefreshStatus = onRefreshStatus,
                )
                TelemetrySummaryCard(state = state)
                DeviceHealthCard(
                    snapshot = state.snapshot,
                    onFixPermissions = onFixPermissions,
                )
                Spacer(modifier = Modifier.height(6.dp))
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BridgeActionsCard(
    state: DroidBridgeUiState,
    onReconnect: () -> Unit,
    onRefreshStatus: () -> Unit,
) {
    val cfg = state.config
    val exposedCount = cfg.exposedControls.size
    val totalCount = ExposedControl.ALL_KEYS.size

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(DbColors.Surface)
            .border(1.dp, DbColors.Outline.copy(alpha = 0.45f), RoundedCornerShape(20.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Bridge Status",
                    color = DbColors.TextPrimary,
                    style = MaterialTheme.typography.titleMedium,
                )
                Text(
                    text = "$exposedCount of $totalCount controls exposed to HA · ${cfg.deviceId.ifBlank { "unpaired" }}",
                    color = DbColors.TextSecondary,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedButton(
                onClick = onReconnect,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = DbColors.TextPrimary),
            ) {
                Icon(Icons.Rounded.Sync, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Reconnect", style = MaterialTheme.typography.labelLarge)
            }
            OutlinedButton(
                onClick = onRefreshStatus,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = DbColors.TextPrimary),
            ) {
                Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Push State", style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
private fun TelemetrySummaryCard(state: DroidBridgeUiState) {
    val snap = state.snapshot
    val cfg = state.config

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(DbColors.Surface)
            .border(1.dp, DbColors.Outline.copy(alpha = 0.45f), RoundedCornerShape(20.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            text = "Reported Telemetry",
            color = DbColors.TextPrimary,
            style = MaterialTheme.typography.titleMedium,
        )

        TelemetryRow("Screen", if (snap.screenOn) "On" else "Off")
        TelemetryRow("Blackout", if (snap.blackout) "On" else "Off")
        TelemetryRow("Keep Awake", if (snap.keepAwake) "On" else "Off")
        TelemetryRow("Do Not Disturb", if (snap.dnd) "On" else "Off")
        TelemetryRow(
            "Brightness",
            "${snap.brightness}%${if (snap.autoBrightness) " (Auto)" else ""}",
        )
        TelemetryRow("Media Volume", "${snap.mediaVolume}%")
        TelemetryRow("Screen Timeout", "${snap.screenTimeoutS}s")
        TelemetryRow("Foreground App", snap.foregroundApp ?: "unknown", mono = true)
        TelemetryRow(
            "Local HTTP",
            if (cfg.localHttpEnabled) "Port ${cfg.localHttpPort}" else "Disabled",
        )
        TelemetryRow(
            "Last Command",
            state.logs.firstOrNull()?.let { "${it.action} (${if (it.ok) "ok" else "err"})" } ?: "none",
            mono = true,
        )
        TelemetryRow(
            "App Version",
            "v${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
            mono = true,
        )
    }
}

@Composable
private fun TelemetryRow(label: String, value: String, mono: Boolean = false) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            color = DbColors.TextSecondary,
            style = MaterialTheme.typography.bodySmall,
        )
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = value,
            color = DbColors.TextPrimary,
            style = MaterialTheme.typography.bodySmall.copy(
                fontFamily = if (mono) FontFamily.Monospace else FontFamily.Default,
                fontWeight = FontWeight.Medium,
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
