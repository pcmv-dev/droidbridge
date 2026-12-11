package com.droidbridge.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.droidbridge.app.model.ActiveTransport
import com.droidbridge.app.model.ConnectionStatus
import com.droidbridge.app.model.DeviceSnapshot
import com.droidbridge.app.model.TransportMode
import com.droidbridge.app.ui.theme.DbColors
import kotlin.math.roundToInt

@Composable
fun TitaniumStatusBanner(
    connection: ConnectionStatus,
    snapshot: DeviceSnapshot,
    isConfigured: Boolean,
    modifier: Modifier = Modifier,
) {
    val (bg, fg, icon) = when {
        !isConfigured -> Triple(DbColors.StatusBadBg, DbColors.StatusBad, Icons.Rounded.ErrorOutline)
        connection.activeTransport != ActiveTransport.OFFLINE ->
            Triple(DbColors.StatusBg, DbColors.StatusOk, Icons.Rounded.CheckCircle)
        connection.statusDetail.contains("401") || connection.statusDetail.contains("404") ->
            Triple(DbColors.StatusBadBg, DbColors.StatusBad, Icons.Rounded.ErrorOutline)
        else -> Triple(DbColors.StatusWarnBg, DbColors.StatusWarn, Icons.Rounded.Schedule)
    }

    val title = when {
        !isConfigured -> "Setup Required · Open Settings"
        connection.activeTransport != ActiveTransport.OFFLINE -> {
            val rttPart = connection.rttMs?.let { " · ${it}ms" }.orEmpty()
            "${connection.statusDetail}$rttPart"
        }
        else -> connection.statusDetail
    }

    val subtitle = buildString {
        if (connection.activeEndpointLabel.isNotBlank()) {
            append(connection.activeEndpointLabel)
        } else {
            append("No HA endpoint active")
        }
        snapshot.ipAddress?.let {
            append(" · ")
            append(it)
        }
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(bg)
            .padding(horizontal = 18.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = fg,
            modifier = Modifier.size(26.dp),
        )
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = DbColors.TextPrimary,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                color = DbColors.TextSecondary,
                style = MaterialTheme.typography.bodySmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
fun TransportModeSegmentedPill(
    selected: TransportMode,
    onSelect: (TransportMode) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(DbColors.Surface)
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        TransportMode.entries.forEach { mode ->
            val active = mode == selected
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(20.dp))
                    .background(if (active) DbColors.TonalActive else Color.Transparent)
                    .clickable { if (!active) onSelect(mode) }
                    .padding(vertical = 11.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = mode.label,
                    color = if (active) DbColors.OnTonalActive else DbColors.TextSecondary,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
fun QuickControlTile(
    title: String,
    icon: ImageVector,
    active: Boolean,
    tonalOnly: Boolean = false,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val bg = when {
        active && !tonalOnly -> DbColors.PrimaryAccent
        active && tonalOnly -> DbColors.TonalActive
        else -> DbColors.InactiveTile
    }
    val fg = when {
        active && !tonalOnly -> DbColors.OnAccent
        active && tonalOnly -> DbColors.OnTonalActive
        else -> DbColors.TextPrimary
    }

    Column(
        modifier = modifier
            .height(94.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(bg)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = title,
            tint = fg,
            modifier = Modifier.size(24.dp),
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = title,
            color = fg,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun PillSlider(
    label: String,
    icon: ImageVector,
    value: Int,
    onValueCommitted: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    var widthPx by remember { mutableFloatStateOf(1f) }
    var dragging by remember { mutableStateOf(false) }
    var dragPct by remember(value) { mutableFloatStateOf(value.coerceIn(0, 100) / 100f) }

    val displayedFraction = if (dragging) dragPct else (value.coerceIn(0, 100) / 100f)
    val displayedPct = (displayedFraction * 100f).roundToInt().coerceIn(0, 100)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(54.dp)
            .clip(RoundedCornerShape(27.dp))
            .background(DbColors.InactiveTile)
            .onSizeChanged { widthPx = it.width.toFloat().coerceAtLeast(1f) }
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    val pct = ((offset.x / widthPx) * 100f).roundToInt().coerceIn(0, 100)
                    dragPct = pct / 100f
                    onValueCommitted(pct)
                }
            }
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragStart = { offset ->
                        dragging = true
                        dragPct = (offset.x / widthPx).coerceIn(0f, 1f)
                    },
                    onHorizontalDrag = { change, _ ->
                        change.consume()
                        dragPct = (change.position.x / widthPx).coerceIn(0f, 1f)
                    },
                    onDragEnd = {
                        val finalPct = (dragPct * 100f).roundToInt().coerceIn(0, 100)
                        dragging = false
                        onValueCommitted(finalPct)
                    },
                    onDragCancel = {
                        dragging = false
                    },
                )
            },
    ) {
        // Unfilled layer (light text on dark background)
        PillSliderContentRow(
            label = label,
            icon = icon,
            pct = displayedPct,
            tint = DbColors.TextPrimary,
        )

        // Filled layer clipped cleanly to current progress
        Box(
            modifier = Modifier
                .fillMaxWidth(displayedFraction.coerceIn(0f, 1f))
                .fillMaxHeight()
                .background(DbColors.PrimaryAccent),
        )
        Box(
            modifier = Modifier
                .matchParentSize()
                .drawWithContent {
                    val splitX = size.width * displayedFraction.coerceIn(0f, 1f)
                    clipRect(left = 0f, top = 0f, right = splitX, bottom = size.height) {
                        this@drawWithContent.drawContent()
                    }
                },
        ) {
            PillSliderContentRow(
                label = label,
                icon = icon,
                pct = displayedPct,
                tint = DbColors.OnAccent,
            )
        }
    }
}

@Composable
private fun PillSliderContentRow(
    label: String,
    icon: ImageVector,
    pct: Int,
    tint: Color,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .fillMaxHeight()
            .padding(horizontal = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = tint,
            modifier = Modifier.size(20.dp),
        )
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = label,
            color = tint,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = "$pct%",
            color = tint,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
fun DeviceHealthCard(
    snapshot: DeviceSnapshot,
    onFixPermissions: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val perms = snapshot.permissions
    val missingCount = perms.requiredTotalCount - perms.requiredGrantedCount
    val chargeLabel = if (snapshot.charging) "Charging (${snapshot.chargingState.uppercase()})" else "On Battery"
    val tempLabel = String.format("%.1f°C", snapshot.batteryTempC)

    val badgeBg = if (!perms.hasProblem) DbColors.StatusBg else DbColors.StatusWarnBg
    val badgeFg = if (!perms.hasProblem) DbColors.StatusOk else DbColors.StatusWarn
    val badgeText = if (!perms.hasProblem) {
        "All ${perms.requiredTotalCount} permissions granted"
    } else {
        "$missingCount permission${if (missingCount == 1) "" else "s"} missing · Fix"
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(DbColors.Surface)
            .border(1.dp, DbColors.Outline.copy(alpha = 0.45f), RoundedCornerShape(24.dp))
            .padding(18.dp),
    ) {
        Text(
            text = "Device Health",
            color = DbColors.TextPrimary,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "${snapshot.batteryLevel}% · $tempLabel · $chargeLabel",
            color = DbColors.TextSecondary,
            style = MaterialTheme.typography.bodyMedium,
        )
        Spacer(modifier = Modifier.height(12.dp))
        Row(
            modifier = Modifier
                .clip(CircleShape)
                .background(badgeBg)
                .clickable(enabled = perms.hasProblem, onClick = onFixPermissions)
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = if (!perms.hasProblem) Icons.Rounded.CheckCircle else Icons.Rounded.ErrorOutline,
                contentDescription = null,
                tint = badgeFg,
                modifier = Modifier.size(15.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = badgeText,
                color = badgeFg,
                style = MaterialTheme.typography.labelMedium,
            )
        }
    }
}
