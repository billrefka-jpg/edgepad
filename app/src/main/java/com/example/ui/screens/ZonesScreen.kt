package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.local.EdgeZoneEntity
import com.example.data.local.PadWithSlots
import com.example.data.model.ScreenEdge
import com.example.ui.EdgePadUiState
import com.example.ui.theme.PadAccentOptions
import kotlin.math.roundToInt

@Composable
fun ZonesScreen(
    uiState: EdgePadUiState,
    onCreateZone: (String, ScreenEdge, Long, Long) -> Unit,
    onUpdateZone: (EdgeZoneEntity) -> Unit,
    onDeleteZone: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    var showAddDialog by remember { mutableStateOf(false) }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Edge Hotspots",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = "Place swipe zones where your thumb naturally rests",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Button(
                        onClick = { showAddDialog = true },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.testTag("add_zone_button")
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Add Zone")
                    }
                }
            }

            // Live Phone Wireframe Preview
            item {
                Card(
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(18.dp)
                    ) {
                        PhoneHotspotPreview(
                            zones = uiState.edgeZones,
                            modifier = Modifier
                                .width(104.dp)
                                .height(186.dp)
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "Live Edge Map",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "${uiState.edgeZones.count { it.enabled }} active trigger zones on screen borders.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "Changes update both the in-app edges and the system-wide overlay immediately.",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }

            items(uiState.edgeZones, key = { it.id }) { zone ->
                ZoneEditorCard(
                    zone = zone,
                    pads = uiState.padsWithSlots,
                    canDelete = uiState.edgeZones.size > 1,
                    onUpdate = onUpdateZone,
                    onDelete = { onDeleteZone(zone.id) }
                )
            }
        }
    }

    if (showAddDialog && uiState.padsWithSlots.isNotEmpty()) {
        AddZoneDialog(
            pads = uiState.padsWithSlots,
            onDismiss = { showAddDialog = false },
            onCreate = { label, edge, targetPadId, colorHex ->
                onCreateZone(label, edge, targetPadId, colorHex)
                showAddDialog = false
            }
        )
    }
}

@Composable
private fun PhoneHotspotPreview(
    zones: List<EdgeZoneEntity>,
    modifier: Modifier = Modifier
) {
    val outlineColor = MaterialTheme.colorScheme.outline
    val bgColor = MaterialTheme.colorScheme.background

    Canvas(modifier = modifier) {
        val corner = CornerRadius(18.dp.toPx(), 18.dp.toPx())
        drawRoundRect(
            color = bgColor,
            cornerRadius = corner
        )
        drawRoundRect(
            color = outlineColor,
            cornerRadius = corner,
            style = Stroke(width = 2.dp.toPx())
        )

        // Speaker pill
        drawRoundRect(
            color = outlineColor.copy(alpha = 0.6f),
            topLeft = Offset(size.width * 0.35f, 8.dp.toPx()),
            size = Size(size.width * 0.3f, 3.dp.toPx()),
            cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
        )

        zones.filter { it.enabled }.forEach { zone ->
            val zoneColor = Color(zone.colorHex)
            val thickness = (zone.thicknessDp.toFloat() / 3.5f).dp.toPx().coerceAtLeast(4.dp.toPx())
            when (zone.edge) {
                ScreenEdge.LEFT -> {
                    val h = size.height * zone.lengthPercent.coerceIn(0.12f, 0.6f)
                    val y = (size.height - h) * zone.positionPercent.coerceIn(0.05f, 0.95f)
                    drawRoundRect(
                        color = zoneColor,
                        topLeft = Offset(2.dp.toPx(), y),
                        size = Size(thickness, h),
                        cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                    )
                }
                ScreenEdge.RIGHT -> {
                    val h = size.height * zone.lengthPercent.coerceIn(0.12f, 0.6f)
                    val y = (size.height - h) * zone.positionPercent.coerceIn(0.05f, 0.95f)
                    drawRoundRect(
                        color = zoneColor,
                        topLeft = Offset(size.width - thickness - 2.dp.toPx(), y),
                        size = Size(thickness, h),
                        cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                    )
                }
                ScreenEdge.BOTTOM -> {
                    val w = size.width * zone.lengthPercent.coerceIn(0.15f, 0.7f)
                    val x = (size.width - w) * zone.positionPercent.coerceIn(0.05f, 0.95f)
                    drawRoundRect(
                        color = zoneColor,
                        topLeft = Offset(x, size.height - thickness - 2.dp.toPx()),
                        size = Size(w, thickness),
                        cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                    )
                }
            }
        }
    }
}

@Composable
private fun ZoneEditorCard(
    zone: EdgeZoneEntity,
    pads: List<PadWithSlots>,
    canDelete: Boolean,
    onUpdate: (EdgeZoneEntity) -> Unit,
    onDelete: () -> Unit
) {
    val zoneColor = Color(zone.colorHex)

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            1.dp,
            if (zone.enabled) zoneColor.copy(alpha = 0.55f) else MaterialTheme.colorScheme.outline
        )
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(12.dp)
                            .clip(CircleShape)
                            .background(zoneColor)
                    )
                    Column {
                        Text(
                            text = zone.label,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        val targetName = pads.firstOrNull { it.pad.id == zone.targetPadId }?.pad?.name ?: "Quick Pad"
                        Text(
                            text = "${zone.edge.displayName} → $targetName",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Switch(
                        checked = zone.enabled,
                        onCheckedChange = { onUpdate(zone.copy(enabled = it)) },
                        modifier = Modifier.testTag("zone_enabled_switch_${zone.id}")
                    )
                    if (canDelete) {
                        IconButton(
                            onClick = onDelete,
                            modifier = Modifier.testTag("delete_zone_${zone.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = "Delete hotspot",
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            }

            // Screen Edge selector
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ScreenEdge.entries.forEach { edge ->
                    FilterChip(
                        selected = zone.edge == edge,
                        onClick = { onUpdate(zone.copy(edge = edge)) },
                        label = { Text(edge.displayName.removeSuffix(" Edge")) }
                    )
                }
            }

            // Target Pad selector
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Opens Pad",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    pads.forEach { item ->
                        FilterChip(
                            selected = zone.targetPadId == item.pad.id,
                            onClick = { onUpdate(zone.copy(targetPadId = item.pad.id)) },
                            label = { Text(item.pad.name) }
                        )
                    }
                }
            }

            // Position & Length & Thickness Sliders
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Position along edge: ${(zone.positionPercent * 100).roundToInt()}%",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Slider(
                    value = zone.positionPercent,
                    onValueChange = { onUpdate(zone.copy(positionPercent = it)) },
                    valueRange = 0.08f..0.92f
                )

                Text(
                    text = "Hotspot length: ${(zone.lengthPercent * 100).roundToInt()}%",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Slider(
                    value = zone.lengthPercent,
                    onValueChange = { onUpdate(zone.copy(lengthPercent = it)) },
                    valueRange = 0.14f..0.55f
                )

                Text(
                    text = "Touch width: ${zone.thicknessDp} dp",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Slider(
                    value = zone.thicknessDp.toFloat().coerceIn(16f, 56f),
                    onValueChange = { onUpdate(zone.copy(thicknessDp = it.roundToInt())) },
                    valueRange = 16f..56f
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PadAccentOptions.forEach { hex ->
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .clip(CircleShape)
                                .background(Color(hex))
                                .border(
                                    width = if (zone.colorHex == hex) 2.5.dp else 0.dp,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    shape = CircleShape
                                )
                                .clickable { onUpdate(zone.copy(colorHex = hex)) }
                        )
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Handle Pill",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Switch(
                        checked = zone.showIndicator,
                        onCheckedChange = { onUpdate(zone.copy(showIndicator = it)) }
                    )
                }
            }
        }
    }
}

@Composable
private fun AddZoneDialog(
    pads: List<PadWithSlots>,
    onDismiss: () -> Unit,
    onCreate: (String, ScreenEdge, Long, Long) -> Unit
) {
    var label by remember { mutableStateOf("") }
    var edge by remember { mutableStateOf(ScreenEdge.RIGHT) }
    var targetPadId by remember { mutableLongStateOf(pads.first().pad.id) }
    var colorHex by remember { mutableLongStateOf(PadAccentOptions.first()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Edge Hotspot") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = label,
                    onValueChange = { label = it },
                    label = { Text("Hotspot Name") },
                    placeholder = { Text("e.g. Upper Right") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ScreenEdge.entries.forEach { item ->
                        FilterChip(
                            selected = edge == item,
                            onClick = { edge = item },
                            label = { Text(item.displayName.removeSuffix(" Edge")) }
                        )
                    }
                }
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    pads.forEach { item ->
                        FilterChip(
                            selected = targetPadId == item.pad.id,
                            onClick = { targetPadId = item.pad.id },
                            label = { Text(item.pad.name) }
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PadAccentOptions.forEach { hex ->
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .clip(CircleShape)
                                .background(Color(hex))
                                .border(
                                    width = if (colorHex == hex) 2.5.dp else 0.dp,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    shape = CircleShape
                                )
                                .clickable { colorHex = hex }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onCreate(
                        label.ifBlank { edge.displayName },
                        edge,
                        targetPadId,
                        colorHex
                    )
                },
                modifier = Modifier.testTag("confirm_add_zone_button")
            ) {
                Text("Add")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
