package com.droidbridge.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.droidbridge.app.model.BridgeConfig
import com.droidbridge.app.net.ProtocolCodec
import com.droidbridge.app.ui.theme.DbColors

@Composable
fun SettingsDialog(
    initialConfig: BridgeConfig,
    installedApps: List<Pair<String, String>> = emptyList(),
    onDismiss: () -> Unit,
    onSave: (BridgeConfig) -> Unit,
) {
    var pairingUri by remember { mutableStateOf("") }
    var pairingFeedback by remember { mutableStateOf<String?>(null) }

    var localUrl by remember { mutableStateOf(initialConfig.localHaUrl) }
    var remoteUrl by remember { mutableStateOf(initialConfig.remoteHaUrl) }
    var deviceId by remember { mutableStateOf(initialConfig.deviceId) }
    var deviceName by remember { mutableStateOf(initialConfig.deviceName) }
    var token by remember { mutableStateOf(initialConfig.token) }
    var showToken by remember { mutableStateOf(false) }

    var allowedSsids by remember { mutableStateOf(initialConfig.allowedSsidsCsv) }
    var pinnedApp by remember { mutableStateOf(initialConfig.pinnedAppPackage) }
    var localHttpPort by remember { mutableStateOf(initialConfig.localHttpPort.toString()) }
    var localHttpToken by remember { mutableStateOf(initialConfig.localHttpToken) }
    var autoStart by remember { mutableStateOf(initialConfig.autoStartOnBoot) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Scaffold(
            containerColor = DbColors.Canvas,
            topBar = {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(DbColors.NavBar)
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close", tint = DbColors.TextPrimary)
                    }
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "DroidBridge Settings",
                        color = DbColors.TextPrimary,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f),
                    )
                    Button(
                        onClick = {
                            onSave(
                                initialConfig.copy(
                                    localHaUrl = localUrl.trim(),
                                    remoteHaUrl = remoteUrl.trim(),
                                    deviceId = deviceId.trim(),
                                    deviceName = deviceName.trim(),
                                    token = token.trim(),
                                    allowedSsidsCsv = allowedSsids.trim(),
                                    pinnedAppPackage = pinnedApp.trim(),
                                    localHttpPort = localHttpPort.toIntOrNull() ?: 8771,
                                    localHttpToken = localHttpToken.trim(),
                                    autoStartOnBoot = autoStart,
                                ),
                            )
                            onDismiss()
                        },
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = DbColors.PrimaryAccent,
                            contentColor = DbColors.OnAccent,
                        ),
                    ) {
                        Text("Save")
                    }
                }
            },
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .verticalScroll(rememberScrollState())
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // Quick pairing box
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(DbColors.Surface)
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text("Quick Pairing URI", color = DbColors.TextPrimary, fontWeight = FontWeight.Medium)
                    OutlinedTextField(
                        value = pairingUri,
                        onValueChange = { pairingUri = it },
                        placeholder = { Text("droidbridge://pair?device_id=...&token=...") },
                        singleLine = true,
                        colors = fieldColors(),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        OutlinedButton(
                            onClick = {
                                val parsed = ProtocolCodec.parsePairingUri(pairingUri)
                                if (parsed == null) {
                                    pairingFeedback = "Invalid pairing URI"
                                } else {
                                    deviceId = parsed.deviceId
                                    token = parsed.token
                                    parsed.localUrl?.let { localUrl = it }
                                    parsed.remoteUrl?.let { remoteUrl = it }
                                    pairingFeedback = "Applied pairing for ${parsed.deviceId}"
                                }
                            },
                            shape = RoundedCornerShape(14.dp),
                        ) {
                            Text("Apply Pairing URI", color = DbColors.TextPrimary)
                        }
                        pairingFeedback?.let { msg ->
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(msg, color = DbColors.StatusOk, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }

                SettingsField("Local Home Assistant URL", localUrl, { localUrl = it }, "http://10.1.1.25:8123")
                SettingsField("Remote Home Assistant URL (Optional)", remoteUrl, { remoteUrl = it }, "https://ha.example.com")
                SettingsField("Device ID (Matches HA Integration)", deviceId, { deviceId = it }, "tab_a9_plus")
                SettingsField("Device Name", deviceName, { deviceName = it }, "Galaxy Tab A9+")

                OutlinedTextField(
                    value = token,
                    onValueChange = { token = it },
                    label = { Text("HA Device Bearer Token") },
                    singleLine = true,
                    visualTransformation = if (showToken) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { showToken = !showToken }) {
                            Icon(
                                imageVector = if (showToken) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                contentDescription = "Toggle token visibility",
                                tint = DbColors.TextSecondary,
                            )
                        }
                    },
                    colors = fieldColors(),
                    modifier = Modifier.fillMaxWidth(),
                )

                SettingsField(
                    "Allowed Home SSIDs (Optional CSV; blank = any Wi-Fi)",
                    allowedSsids,
                    { allowedSsids = it },
                    "HomeWiFi,HomeWiFi5G",
                )
                SettingsField("Pinned Panel App Package", pinnedApp, { pinnedApp = it }, "net.oxog.phonebox.deskpanel")
                if (installedApps.isNotEmpty()) {
                    var appMenuExpanded by remember { mutableStateOf(false) }
                    Box {
                        OutlinedButton(
                            onClick = { appMenuExpanded = true },
                            shape = RoundedCornerShape(14.dp),
                        ) {
                            Text("Pick Installed App")
                        }
                        DropdownMenu(
                            expanded = appMenuExpanded,
                            onDismissRequest = { appMenuExpanded = false },
                        ) {
                            installedApps.forEach { (label, pkg) ->
                                DropdownMenuItem(
                                    text = { Text("$label ($pkg)") },
                                    onClick = {
                                        pinnedApp = pkg
                                        appMenuExpanded = false
                                    },
                                )
                            }
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = localHttpPort,
                        onValueChange = { localHttpPort = it.filter { ch -> ch.isDigit() } },
                        label = { Text("LAN HTTP Port") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        colors = fieldColors(),
                        modifier = Modifier.weight(0.4f),
                    )
                    OutlinedTextField(
                        value = localHttpToken,
                        onValueChange = { localHttpToken = it },
                        label = { Text("LAN HTTP Token") },
                        singleLine = true,
                        colors = fieldColors(),
                        modifier = Modifier.weight(0.6f),
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(DbColors.Surface)
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Start Automatically on Boot", color = DbColors.TextPrimary, style = MaterialTheme.typography.bodyMedium)
                        Text("Also restores connection via Direct Boot", color = DbColors.TextSecondary, style = MaterialTheme.typography.bodySmall)
                    }
                    Switch(
                        checked = autoStart,
                        onCheckedChange = { autoStart = it },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = DbColors.OnAccent,
                            checkedTrackColor = DbColors.PrimaryAccent,
                            uncheckedThumbColor = DbColors.TextSecondary,
                            uncheckedTrackColor = DbColors.InactiveTile,
                        ),
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun SettingsField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        placeholder = { Text(placeholder) },
        singleLine = true,
        colors = fieldColors(),
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun fieldColors() = OutlinedTextFieldDefaults.colors(
    focusedTextColor = DbColors.TextPrimary,
    unfocusedTextColor = DbColors.TextPrimary,
    focusedBorderColor = DbColors.PrimaryAccent,
    unfocusedBorderColor = DbColors.Outline,
    focusedLabelColor = DbColors.PrimaryAccent,
    unfocusedLabelColor = DbColors.TextSecondary,
    cursorColor = DbColors.PrimaryAccent,
)
