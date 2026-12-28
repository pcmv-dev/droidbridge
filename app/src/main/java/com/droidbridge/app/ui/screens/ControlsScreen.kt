package com.droidbridge.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.droidbridge.app.model.ExposedControl
import com.droidbridge.app.ui.DroidBridgeUiState
import com.droidbridge.app.ui.resolvePinnedAppLabel
import com.droidbridge.app.ui.theme.DbColors

private data class ControlSpec(
    val key: String,
    val title: String,
    val statusText: String,
    val permissionOk: Boolean = true,
    val permissionLabel: String? = null,
    val onGrantPermission: (() -> Unit)? = null,
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ControlsScreen(
    state: DroidBridgeUiState,
    onToggleExposedControl: (String, Boolean) -> Unit,
    onApplyPreset: (Set<String>) -> Unit,
    onCleanupHaEntities: () -> Unit,
    onTestChime: () -> Unit,
    onTestTts: () -> Unit,
    onLocalHttpToggle: (Boolean) -> Unit,
    onGrantDeviceAdmin: () -> Unit,
    onGrantWriteSettings: () -> Unit,
    onGrantOverlay: () -> Unit,
    onGrantDndPolicy: () -> Unit,
    onGrantBatteryUnrestricted: () -> Unit,
    onGrantNotifications: () -> Unit,
    onGrantUsageStats: () -> Unit,
    onGrantLocation: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scroll = rememberScrollState()
    val clipboard = LocalClipboardManager.current
    val perms = state.snapshot.permissions
    val snap = state.snapshot
    val cfg = state.config

    val controls = listOf(
        ControlSpec(
            key = ExposedControl.SCREEN,
            title = "Screen Power (Wake & Sleep)",
            statusText = if (snap.screenOn) "Screen On" else "Screen Off",
            permissionOk = perms.deviceAdmin,
            permissionLabel = "Device Admin",
            onGrantPermission = onGrantDeviceAdmin,
        ),
        ControlSpec(
            key = ExposedControl.BLACKOUT,
            title = "Blackout Overlay",
            statusText = if (snap.blackout) "Active" else "Off",
            permissionOk = perms.overlay,
            permissionLabel = "Overlay",
            onGrantPermission = onGrantOverlay,
        ),
        ControlSpec(
            key = ExposedControl.KEEP_AWAKE,
            title = "Keep Awake",
            statusText = if (snap.keepAwake) "Active" else "Off",
            permissionOk = perms.overlay,
            permissionLabel = "Overlay",
            onGrantPermission = onGrantOverlay,
        ),
        ControlSpec(
            key = ExposedControl.DND,
            title = "Do Not Disturb",
            statusText = if (snap.dnd) "On" else "Off",
            permissionOk = perms.dndPolicy,
            permissionLabel = "DND Access",
            onGrantPermission = onGrantDndPolicy,
        ),
        ControlSpec(
            key = ExposedControl.BRIGHTNESS,
            title = "Brightness",
            statusText = "${snap.brightness}%",
            permissionOk = perms.writeSettings,
            permissionLabel = "Write Settings",
            onGrantPermission = onGrantWriteSettings,
        ),
        ControlSpec(
            key = ExposedControl.AUTO_BRIGHTNESS,
            title = "Auto Brightness",
            statusText = if (snap.autoBrightness) "On" else "Off",
            permissionOk = perms.writeSettings,
            permissionLabel = "Write Settings",
            onGrantPermission = onGrantWriteSettings,
        ),
        ControlSpec(
            key = ExposedControl.MEDIA_VOLUME,
            title = "Media Volume",
            statusText = "${snap.mediaVolume}%",
        ),
        ControlSpec(
            key = ExposedControl.SCREEN_TIMEOUT,
            title = "Screen Timeout",
            statusText = "${snap.screenTimeoutS}s",
            permissionOk = perms.writeSettings,
            permissionLabel = "Write Settings",
            onGrantPermission = onGrantWriteSettings,
        ),
        ControlSpec(
            key = ExposedControl.APP_LAUNCH,
            title = "Pinned App Launch",
            statusText = resolvePinnedAppLabel(LocalContext.current, cfg.pinnedAppPackage),
        ),
        ControlSpec(
            key = ExposedControl.TRANSPORT_MODE,
            title = "Transport Mode",
            statusText = cfg.transportMode.label,
        ),
    )

    val exposedControlsCard: @Composable () -> Unit = {
        SectionCard(title = "Exposed to Home Assistant") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "${cfg.exposedControls.size} of ${ExposedControl.ALL_KEYS.size} controls active",
                    color = DbColors.TextSecondary,
                    style = MaterialTheme.typography.bodySmall,
                )
                ActionButton(
                    label = "Cleanup HA",
                    icon = Icons.Rounded.CleaningServices,
                    primary = false,
                    onClick = onCleanupHaEntities,
                )
            }

            Spacer(modifier = Modifier.height(10.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                PresetChip(
                    label = "All",
                    active = cfg.exposedControls == ExposedControl.ALL_KEYS,
                    onClick = { onApplyPreset(ExposedControl.ALL_KEYS) },
                )
                PresetChip(
                    label = "Wall Panel",
                    active = cfg.exposedControls == ExposedControl.WALL_PANEL_KEYS,
                    onClick = { onApplyPreset(ExposedControl.WALL_PANEL_KEYS) },
                )
                PresetChip(
                    label = "Minimal",
                    active = cfg.exposedControls == ExposedControl.MINIMAL_KEYS,
                    onClick = { onApplyPreset(ExposedControl.MINIMAL_KEYS) },
                )
            }

            Spacer(modifier = Modifier.height(12.dp))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                controls.forEachIndexed { idx, item ->
                    val exposed = item.key in cfg.exposedControls
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = item.title,
                                color = DbColors.TextPrimary,
                                style = MaterialTheme.typography.bodyMedium,
                            )
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = item.statusText,
                                    color = DbColors.TextSecondary,
                                    style = MaterialTheme.typography.bodySmall,
                                )
                                if (!item.permissionOk && item.permissionLabel != null && item.onGrantPermission != null) {
                                    Text(
                                        text = "Needs ${item.permissionLabel}",
                                        color = DbColors.OnAccent,
                                        style = MaterialTheme.typography.labelSmall,
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .background(DbColors.PrimaryAccent)
                                            .clickable(onClick = item.onGrantPermission)
                                            .padding(horizontal = 8.dp, vertical = 2.dp),
                                    )
                                }
                            }
                        }
                        Switch(
                            checked = exposed,
                            onCheckedChange = { onToggleExposedControl(item.key, it) },
                            colors = titaniumSwitchColors(),
                        )
                    }
                    if (idx < controls.lastIndex) {
                        HorizontalDivider(color = DbColors.Outline.copy(alpha = 0.25f))
                    }
                }
            }
        }
    }

    val diagnosticsCard: @Composable () -> Unit = {
        SectionCard(title = "Audio & Alert Diagnostics") {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                ActionButton("Test Chime", Icons.Rounded.NotificationsActive, primary = false, onClick = onTestChime)
                ActionButton("Test TTS", Icons.Rounded.RecordVoiceOver, primary = false, onClick = onTestTts)
            }
        }
    }

    val localHttpCard: @Composable () -> Unit = {
        SectionCard(title = "Local LAN HTTP Hook") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "Direct LAN Endpoints (:${cfg.localHttpPort})",
                        color = DbColors.TextPrimary,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Text(
                        "Allow workstation scripts to call /screen/wake & /screen/sleep",
                        color = DbColors.TextSecondary,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                Switch(
                    checked = cfg.localHttpEnabled,
                    onCheckedChange = onLocalHttpToggle,
                    colors = titaniumSwitchColors(),
                )
            }
            if (cfg.localHttpEnabled) {
                val ip = state.snapshot.ipAddress ?: "<device-ip>"
                val curlSample = "curl -X POST -H \"Authorization: Bearer ${cfg.localHttpToken}\" http://$ip:${cfg.localHttpPort}/screen/wake"
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(DbColors.InactiveTile)
                        .clickable { clipboard.setText(AnnotatedString(curlSample)) }
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "http://$ip:${cfg.localHttpPort}  ·  Tap to copy curl",
                        color = DbColors.TextSecondary,
                        fontFamily = FontFamily.Monospace,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.weight(1f),
                    )
                    Icon(
                        imageVector = Icons.Rounded.ContentCopy,
                        contentDescription = "Copy curl",
                        tint = DbColors.TextPrimary,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }
    }

    val permissionsCard: @Composable () -> Unit = {
        SectionCard(title = "Permissions & Readiness") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                PermissionRow("Device Admin (Screen Sleep)", perms.deviceAdmin, onGrantDeviceAdmin)
                PermissionRow("Modify System Settings", perms.writeSettings, onGrantWriteSettings)
                PermissionRow("Display Over Apps (Blackout & Wake)", perms.overlay, onGrantOverlay)
                PermissionRow("Do Not Disturb Access", perms.dndPolicy, onGrantDndPolicy)
                PermissionRow("Battery Unrestricted (No Doze)", perms.batteryUnrestricted, onGrantBatteryUnrestricted)
                PermissionRow("Notifications", perms.notifications, onGrantNotifications)
                PermissionRow("Location (Wi-Fi SSID)", perms.location, onGrantLocation)
                PermissionRow("Usage Access (Foreground App · Optional)", perms.usageStats, onGrantUsageStats)
            }
        }
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(scroll)
            .padding(horizontal = 18.dp, vertical = 8.dp),
    ) {
        if (maxWidth >= 600.dp) {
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
                    exposedControlsCard()
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    permissionsCard()
                    localHttpCard()
                    diagnosticsCard()
                }
            }
        } else {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                exposedControlsCard()
                diagnosticsCard()
                localHttpCard()
                permissionsCard()
                Spacer(modifier = Modifier.height(6.dp))
            }
        }
    }
}

@Composable
private fun PresetChip(
    label: String,
    active: Boolean,
    onClick: () -> Unit,
) {
    Text(
        text = label,
        color = if (active) DbColors.OnAccent else DbColors.TextPrimary,
        style = MaterialTheme.typography.labelMedium,
        modifier = Modifier
            .clip(CircleShape)
            .background(if (active) DbColors.PrimaryAccent else DbColors.InactiveTile)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
    )
}

@Composable
private fun SectionCard(
    title: String,
    content: @Composable () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(DbColors.Surface)
            .border(1.dp, DbColors.Outline.copy(alpha = 0.45f), RoundedCornerShape(24.dp))
            .padding(18.dp),
    ) {
        Text(
            text = title,
            color = DbColors.TextPrimary,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
        )
        Spacer(modifier = Modifier.height(12.dp))
        content()
    }
}

@Composable
private fun ActionButton(
    label: String,
    icon: ImageVector,
    primary: Boolean,
    onClick: () -> Unit,
) {
    if (primary) {
        Button(
            onClick = onClick,
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = DbColors.PrimaryAccent,
                contentColor = DbColors.OnAccent,
            ),
        ) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text(label)
        }
    } else {
        OutlinedButton(
            onClick = onClick,
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.outlinedButtonColors(
                containerColor = DbColors.InactiveTile,
                contentColor = DbColors.TextPrimary,
            ),
        ) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text(label)
        }
    }
}

@Composable
private fun PermissionRow(
    title: String,
    granted: Boolean,
    onGrant: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            color = DbColors.TextPrimary,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(1f),
        )
        if (granted) {
            Row(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(DbColors.StatusBg)
                    .padding(horizontal = 10.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = null,
                    tint = DbColors.StatusOk,
                    modifier = Modifier.size(14.dp),
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text("Granted", color = DbColors.StatusOk, style = MaterialTheme.typography.labelMedium)
            }
        } else {
            Text(
                text = "Grant",
                color = DbColors.OnAccent,
                style = MaterialTheme.typography.labelMedium,
                modifier = Modifier
                    .clip(CircleShape)
                    .background(DbColors.PrimaryAccent)
                    .clickable(onClick = onGrant)
                    .padding(horizontal = 12.dp, vertical = 5.dp),
            )
        }
    }
}

@Composable
private fun titaniumSwitchColors() = SwitchDefaults.colors(
    checkedThumbColor = DbColors.OnAccent,
    checkedTrackColor = DbColors.PrimaryAccent,
    uncheckedThumbColor = DbColors.TextSecondary,
    uncheckedTrackColor = DbColors.InactiveTile,
    uncheckedBorderColor = DbColors.Outline,
)
