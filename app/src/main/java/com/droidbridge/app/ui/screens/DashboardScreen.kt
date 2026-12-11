package com.droidbridge.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BrightnessHigh
import androidx.compose.material.icons.rounded.DoNotDisturbOn
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Phonelink
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.droidbridge.app.model.TransportMode
import com.droidbridge.app.ui.DroidBridgeUiState
import com.droidbridge.app.ui.components.DeviceHealthCard
import com.droidbridge.app.ui.components.PillSlider
import com.droidbridge.app.ui.components.QuickControlTile
import com.droidbridge.app.ui.components.TitaniumStatusBanner
import com.droidbridge.app.ui.components.TransportModeSegmentedPill

@Composable
fun DashboardScreen(
    state: DroidBridgeUiState,
    onSelectTransportMode: (TransportMode) -> Unit,
    onToggleScreen: () -> Unit,
    onToggleBlackout: () -> Unit,
    onToggleKeepAwake: () -> Unit,
    onToggleDnd: () -> Unit,
    onBrightnessCommitted: (Int) -> Unit,
    onVolumeCommitted: (Int) -> Unit,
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
                modifier = Modifier.fillMaxWidth(),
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
                    DeviceHealthCard(
                        snapshot = state.snapshot,
                        onFixPermissions = onFixPermissions,
                    )
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    DashboardControlsBlock(
                        state = state,
                        onToggleScreen = onToggleScreen,
                        onToggleBlackout = onToggleBlackout,
                        onToggleKeepAwake = onToggleKeepAwake,
                        onToggleDnd = onToggleDnd,
                        onBrightnessCommitted = onBrightnessCommitted,
                        onVolumeCommitted = onVolumeCommitted,
                    )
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
                DashboardControlsBlock(
                    state = state,
                    onToggleScreen = onToggleScreen,
                    onToggleBlackout = onToggleBlackout,
                    onToggleKeepAwake = onToggleKeepAwake,
                    onToggleDnd = onToggleDnd,
                    onBrightnessCommitted = onBrightnessCommitted,
                    onVolumeCommitted = onVolumeCommitted,
                )
                DeviceHealthCard(
                    snapshot = state.snapshot,
                    onFixPermissions = onFixPermissions,
                )
                Spacer(modifier = Modifier.height(6.dp))
            }
        }
    }
}

@Composable
private fun DashboardControlsBlock(
    state: DroidBridgeUiState,
    onToggleScreen: () -> Unit,
    onToggleBlackout: () -> Unit,
    onToggleKeepAwake: () -> Unit,
    onToggleDnd: () -> Unit,
    onBrightnessCommitted: (Int) -> Unit,
    onVolumeCommitted: (Int) -> Unit,
) {
    val snap = state.snapshot
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            QuickControlTile(
                title = if (snap.screenOn) "Screen On" else "Screen Off",
                icon = Icons.Rounded.Phonelink,
                active = snap.screenOn,
                tonalOnly = false,
                onClick = onToggleScreen,
                modifier = Modifier.weight(1f),
            )
            QuickControlTile(
                title = "Blackout",
                icon = Icons.Rounded.VisibilityOff,
                active = snap.blackout,
                tonalOnly = false,
                onClick = onToggleBlackout,
                modifier = Modifier.weight(1f),
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            QuickControlTile(
                title = "Keep Awake",
                icon = Icons.Rounded.LockOpen,
                active = snap.keepAwake,
                tonalOnly = true,
                onClick = onToggleKeepAwake,
                modifier = Modifier.weight(1f),
            )
            QuickControlTile(
                title = "Do Not Disturb",
                icon = Icons.Rounded.DoNotDisturbOn,
                active = snap.dnd,
                tonalOnly = true,
                onClick = onToggleDnd,
                modifier = Modifier.weight(1f),
            )
        }

        Spacer(modifier = Modifier.height(2.dp))

        PillSlider(
            label = "Brightness",
            icon = Icons.Rounded.BrightnessHigh,
            value = snap.brightness,
            onValueCommitted = onBrightnessCommitted,
        )
        PillSlider(
            label = "Volume",
            icon = Icons.Rounded.VolumeUp,
            value = snap.mediaVolume,
            onValueCommitted = onVolumeCommitted,
        )
    }
}
