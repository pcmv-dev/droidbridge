package com.droidbridge.app.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.droidbridge.app.BuildConfig
import com.droidbridge.app.model.BridgeConfig
import com.droidbridge.app.model.LaunchableApp
import com.droidbridge.app.net.ProtocolCodec
import com.droidbridge.app.ui.resolvePinnedAppLabel
import com.droidbridge.app.ui.theme.DbColors
import com.journeyapps.barcodescanner.ScanContract
import com.journeyapps.barcodescanner.ScanOptions

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsDialog(
    initialConfig: BridgeConfig,
    installedApps: List<LaunchableApp> = emptyList(),
    onDismiss: () -> Unit,
    onSave: (BridgeConfig) -> Unit,
) {
    val context = LocalContext.current
    var pairingUri by rememberSaveable { mutableStateOf("") }
    var pairingFeedback by rememberSaveable { mutableStateOf<String?>(null) }

    var localUrl by rememberSaveable { mutableStateOf(initialConfig.localHaUrl) }
    var remoteUrl by rememberSaveable { mutableStateOf(initialConfig.remoteHaUrl) }
    var deviceId by rememberSaveable { mutableStateOf(initialConfig.deviceId) }
    var deviceName by rememberSaveable { mutableStateOf(initialConfig.deviceName) }
    var token by rememberSaveable { mutableStateOf(initialConfig.token) }
    var showToken by rememberSaveable { mutableStateOf(false) }

    var pinnedApp by rememberSaveable { mutableStateOf(initialConfig.pinnedAppPackage) }
    var localHttpPort by rememberSaveable { mutableStateOf(initialConfig.localHttpPort.toString()) }
    var localHttpToken by rememberSaveable { mutableStateOf(initialConfig.localHttpToken) }
    var autoStart by rememberSaveable { mutableStateOf(initialConfig.autoStartOnBoot) }

    val qrLauncher = rememberLauncherForActivityResult(ScanContract()) { result ->
        val contents = result.contents ?: return@rememberLauncherForActivityResult
        pairingUri = contents
        val parsed = ProtocolCodec.parsePairingUri(contents)
        if (parsed == null) {
            pairingFeedback = "Invalid pairing QR code"
        } else {
            deviceId = parsed.deviceId
            token = parsed.token
            parsed.localUrl?.let { localUrl = it }
            parsed.remoteUrl?.let { remoteUrl = it }
            pairingFeedback = "Scanned pairing for ${parsed.deviceId}"
        }
    }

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
                        .statusBarsPadding()
                        .displayCutoutPadding()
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
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .navigationBarsPadding()
                    .displayCutoutPadding()
                    .imePadding(),
                contentAlignment = Alignment.TopCenter,
            ) {
                val isWide = maxWidth >= 600.dp
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(if (isWide) Modifier.widthIn(max = 760.dp) else Modifier)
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
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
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
                        OutlinedButton(
                            onClick = {
                                qrLauncher.launch(
                                    ScanOptions()
                                        .setDesiredBarcodeFormats(ScanOptions.QR_CODE)
                                        .setPrompt("Scan DroidBridge pairing QR code")
                                        .setBeepEnabled(false)
                                        .setOrientationLocked(false),
                                )
                            },
                            shape = RoundedCornerShape(14.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.QrCodeScanner,
                                contentDescription = null,
                                tint = DbColors.TextPrimary,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Scan QR", color = DbColors.TextPrimary)
                        }
                    }
                    pairingFeedback?.let { msg ->
                        Text(msg, color = DbColors.StatusOk, style = MaterialTheme.typography.bodySmall)
                    }
                }

                if (isWide) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        SettingsField(
                            "Local Home Assistant URL",
                            localUrl,
                            { localUrl = it },
                            "http://10.1.1.25:8123",
                            modifier = Modifier.weight(1f),
                        )
                        SettingsField(
                            "Remote Home Assistant URL (Optional)",
                            remoteUrl,
                            { remoteUrl = it },
                            "https://ha.example.com",
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        SettingsField(
                            "Device ID (Matches HA Integration)",
                            deviceId,
                            { deviceId = it },
                            "tab_a9_plus",
                            modifier = Modifier.weight(1f),
                        )
                        SettingsField(
                            "Device Name",
                            deviceName,
                            { deviceName = it },
                            "Galaxy Tab A9+",
                            modifier = Modifier.weight(1f),
                        )
                    }
                } else {
                    SettingsField("Local Home Assistant URL", localUrl, { localUrl = it }, "http://10.1.1.25:8123")
                    SettingsField("Remote Home Assistant URL (Optional)", remoteUrl, { remoteUrl = it }, "https://ha.example.com")
                    SettingsField("Device ID (Matches HA Integration)", deviceId, { deviceId = it }, "tab_a9_plus")
                    SettingsField("Device Name", deviceName, { deviceName = it }, "Galaxy Tab A9+")
                }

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

                var showAppPicker by remember { mutableStateOf(false) }
                val pinnedAppLabel = remember(pinnedApp, installedApps) {
                    installedApps.firstOrNull { it.packageName == pinnedApp.trim() }?.label
                        ?: resolvePinnedAppLabel(context, pinnedApp)
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(DbColors.Surface)
                        .clickable { showAppPicker = true }
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Pinned App",
                            color = DbColors.TextSecondary,
                            style = MaterialTheme.typography.bodySmall,
                        )
                        Text(
                            text = pinnedAppLabel,
                            color = DbColors.TextPrimary,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                    Text(
                        text = "Change",
                        color = DbColors.PrimaryAccent,
                        style = MaterialTheme.typography.labelLarge,
                    )
                }

                if (showAppPicker) {
                    PinnedAppPickerDialog(
                        selectedPackage = pinnedApp.trim(),
                        installedApps = installedApps,
                        onSelect = { pkg ->
                            pinnedApp = pkg
                            showAppPicker = false
                        },
                        onDismiss = { showAppPicker = false },
                    )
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

                Text(
                    text = "DroidBridge v${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
                    color = DbColors.TextSecondary,
                    style = MaterialTheme.typography.bodySmall,
                )

                Spacer(modifier = Modifier.height(16.dp))
                }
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
    modifier: Modifier = Modifier,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        placeholder = { Text(placeholder) },
        singleLine = true,
        colors = fieldColors(),
        modifier = modifier.fillMaxWidth(),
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

@Composable
private fun PinnedAppPickerDialog(
    selectedPackage: String,
    installedApps: List<LaunchableApp>,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var showSystemApps by rememberSaveable { mutableStateOf(false) }
    val visibleApps = remember(installedApps, showSystemApps) {
        if (showSystemApps) installedApps else installedApps.filter { !it.isSystemApp }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = DbColors.Surface,
        titleContentColor = DbColors.TextPrimary,
        textContentColor = DbColors.TextPrimary,
        title = {
            Text(
                text = "Pinned App",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 320.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    AppPickerRow(
                        label = "Default Launcher",
                        subtitle = "Use system home screen",
                        selected = selectedPackage.isEmpty(),
                        onClick = { onSelect("") },
                    )
                    HorizontalDivider(color = DbColors.Outline, modifier = Modifier.padding(vertical = 4.dp))
                    if (visibleApps.isEmpty()) {
                        Text(
                            text = "No user apps found",
                            color = DbColors.TextSecondary,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        )
                    } else {
                        visibleApps.forEach { app ->
                            AppPickerRow(
                                label = app.label,
                                subtitle = null,
                                selected = selectedPackage == app.packageName,
                                onClick = { onSelect(app.packageName) },
                            )
                        }
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { showSystemApps = !showSystemApps }
                        .padding(horizontal = 4.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Checkbox(
                        checked = showSystemApps,
                        onCheckedChange = { showSystemApps = it },
                        colors = CheckboxDefaults.colors(
                            checkedColor = DbColors.PrimaryAccent,
                            uncheckedColor = DbColors.TextSecondary,
                            checkmarkColor = DbColors.OnAccent,
                        ),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Show system apps",
                        color = DbColors.TextSecondary,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = DbColors.TextSecondary)
            }
        },
    )
}

@Composable
private fun AppPickerRow(
    label: String,
    subtitle: String?,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(if (selected) DbColors.TonalActive else DbColors.Surface)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                color = DbColors.TextPrimary,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    color = DbColors.TextSecondary,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
        if (selected) {
            Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = "Selected",
                tint = DbColors.PrimaryAccent,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}
