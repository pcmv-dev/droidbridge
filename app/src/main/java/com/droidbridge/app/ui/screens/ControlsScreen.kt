package com.droidbridge.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Launch
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.droidbridge.app.ui.DroidBridgeUiState
import com.droidbridge.app.ui.theme.DbColors

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ControlsScreen(
    state: DroidBridgeUiState,
    onWakeAndLaunch: () -> Unit,
    onSleepScreen: () -> Unit,
    onRelaunchPinned: () -> Unit,
    onTestChime: () -> Unit,
    onTestTts: () -> Unit,
    onAutoBrightnessToggle: (Boolean) -> Unit,
    onSelectScreenTimeout: (Int) -> Unit,
    onLocalHttpToggle: (Boolean) -> Unit,
    onGrantDeviceAdmin: () -> Unit,
    onGrantWriteSettings: () -> Unit,
    onGrantOverlay: () -> Unit,
    onGrantDndPolicy: () -> Unit,
    onGrantBatteryUnrestricted: () -> Unit,
    onGrantNotifications: () -> Unit,
    onGrantUsageStats: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scroll = rememberScrollState()
    val clipboard = LocalClipboardManager.current
    val perms = state.snapshot.permissions
    val cfg = state.config

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(scroll)
            .padding(horizontal = 18.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Panel Actions Card
        SectionCard(title = "Panel Actions") {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                ActionButton("Wake & Launch", Icons.Rounded.WbSunny, primary = true, onClick = onWakeAndLaunch)
                ActionButton("Sleep Screen", Icons.Rounded.Bedtime, primary = false, onClick = onSleepScreen)
                ActionButton("Relaunch App", Icons.Rounded.Launch, primary = false, onClick = onRelaunchPinned)
                ActionButton("Test Chime", Icons.Rounded.NotificationsActive, primary = false, onClick = onTestChime)
                ActionButton("Test TTS", Icons.Rounded.RecordVoiceOver, primary = false, onClick = onTestTts)
            }
        }

        // Display & Sleep Card
        SectionCard(title = "Display & Sleep") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Auto Brightness", color = DbColors.TextPrimary, style = MaterialTheme.typography.bodyMedium)
                    Text("Let Android adapt screen level", color = DbColors.TextSecondary, style = MaterialTheme.typography.bodySmall)
                }
                Switch(
                    checked = state.snapshot.autoBrightness,
                    onCheckedChange = onAutoBrightnessToggle,
                    colors = titaniumSwitchColors(),
                )
            }

            Spacer(modifier = Modifier.height(12.dp))
            Text("Screen Timeout", color = DbColors.TextSecondary, style = MaterialTheme.typography.bodySmall)
            Spacer(modifier = Modifier.height(8.dp))

            val presets = listOf(30 to "30s", 120 to "2m", 300 to "5m", 900 to "15m", 1800 to "30m")
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                presets.forEach { (secs, label) ->
                    val active = state.snapshot.screenTimeoutS == secs
                    Text(
                        text = label,
                        color = if (active) DbColors.OnAccent else DbColors.TextPrimary,
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(if (active) DbColors.PrimaryAccent else DbColors.InactiveTile)
                            .clickable { onSelectScreenTimeout(secs) }
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                    )
                }
            }
        }

        // Local LAN HTTP Hook Card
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

        // Permissions & Readiness Card
        SectionCard(title = "Permissions & Readiness") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                PermissionRow("Device Admin (Screen Sleep)", perms.deviceAdmin, onGrantDeviceAdmin)
                PermissionRow("Modify System Settings", perms.writeSettings, onGrantWriteSettings)
                PermissionRow("Display Over Apps (Blackout & Wake)", perms.overlay, onGrantOverlay)
                PermissionRow("Do Not Disturb Access", perms.dndPolicy, onGrantDndPolicy)
                PermissionRow("Battery Unrestricted (No Doze)", perms.batteryUnrestricted, onGrantBatteryUnrestricted)
                PermissionRow("Notifications", perms.notifications, onGrantNotifications)
                PermissionRow("Usage Access (Foreground App · Optional)", perms.usageStats, onGrantUsageStats)
            }
        }

        Spacer(modifier = Modifier.height(6.dp))
    }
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
