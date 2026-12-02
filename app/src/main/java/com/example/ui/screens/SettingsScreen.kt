package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.model.GestureMode
import com.example.ui.EdgePadUiState
import kotlin.math.roundToInt

@Composable
fun SettingsScreen(
    uiState: EdgePadUiState,
    onToggleSystemOverlay: () -> Unit,
    onSelectGestureMode: (GestureMode) -> Unit,
    onChangeSwipeThreshold: (Float) -> Unit,
    onChangePadScale: (Float) -> Unit,
    onChangePadOpacity: (Float) -> Unit,
    onToggleShowLabels: (Boolean) -> Unit,
    onToggleHaptics: (Boolean) -> Unit,
    onToggleAggressiveCapture: (Boolean) -> Unit,
    onToggleDarkMode: (Boolean) -> Unit,
    onRefreshApps: () -> Unit,
    modifier: Modifier = Modifier
) {
    val settings = uiState.settings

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
                Column {
                    Text(
                        text = "Settings",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "Fine-tune swipe sensitivity, pad visuals, and overlay behavior",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            item {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Layers,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "System-Wide Overlay",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Text(
                            text = if (uiState.canDrawOverlays) {
                                "Overlay permission is granted. You can run EdgePad's background hotspot service across all apps."
                            } else {
                                "Grant 'Display over other apps' so edge hotspots stay reachable from any app or home screen."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Button(
                            onClick = onToggleSystemOverlay,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("settings_overlay_action_button")
                        ) {
                            Text(
                                text = when {
                                    settings.systemOverlayActive -> "Stop System-Wide Overlay"
                                    uiState.canDrawOverlays -> "Start System-Wide Overlay"
                                    else -> "Grant Overlay Permission"
                                }
                            )
                        }
                    }
                }
            }

            item {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Gesture Trigger Mode",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        GestureMode.entries.forEach { mode ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                RadioButton(
                                    selected = settings.gestureMode == mode,
                                    onClick = { onSelectGestureMode(mode) }
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = mode.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = mode.description,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }

            item {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Sensitivity & Appearance",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )

                        Text(
                            text = "Trigger swipe distance: ${settings.swipeThresholdDp.roundToInt()} dp",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Slider(
                            value = settings.swipeThresholdDp.coerceIn(4f, 36f),
                            onValueChange = onChangeSwipeThreshold,
                            valueRange = 4f..36f,
                            modifier = Modifier.testTag("swipe_threshold_slider")
                        )

                        Text(
                            text = "Pop-out pad size: ${(settings.padScale * 100).roundToInt()}%",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Slider(
                            value = settings.padScale,
                            onValueChange = onChangePadScale,
                            valueRange = 0.85f..1.55f,
                            modifier = Modifier.testTag("pad_size_slider")
                        )

                        Text(
                            text = "Pad background opacity: ${(settings.padOpacity * 100).roundToInt()}%",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Slider(
                            value = settings.padOpacity,
                            onValueChange = onChangePadOpacity,
                            valueRange = 0.65f..1.0f,
                            modifier = Modifier.testTag("pad_opacity_slider")
                        )

                        SettingsToggleRow(
                            title = "Show Tile Labels",
                            subtitle = "Display app and shortcut names under icons",
                            checked = settings.showLabels,
                            onCheckedChange = onToggleShowLabels,
                            tag = "toggle_show_labels"
                        )

                        SettingsToggleRow(
                            title = "Haptic Feedback",
                            subtitle = "Tactile pulse on edge trigger and tile hover",
                            checked = settings.hapticFeedback,
                            onCheckedChange = onToggleHaptics,
                            tag = "toggle_haptics"
                        )

                        SettingsToggleRow(
                            title = "Aggressive Back-Bypass",
                            subtitle = "Prioritize edge hotspots over Android's system Back gesture and widen inward touch capture",
                            checked = settings.aggressiveEdgeCapture,
                            onCheckedChange = onToggleAggressiveCapture,
                            tag = "toggle_aggressive_capture"
                        )

                        SettingsToggleRow(
                            title = "Dark Studio Theme",
                            subtitle = "High-contrast obsidian palette for EdgePad",
                            checked = settings.darkMode,
                            onCheckedChange = onToggleDarkMode,
                            tag = "toggle_dark_mode"
                        )
                    }
                }
            }

            item {
                OutlinedButton(
                    onClick = onRefreshApps,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("refresh_apps_button")
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Rescan Installed Apps (${uiState.installedApps.size} found)")
                }
            }
        }
    }
}

@Composable
private fun SettingsToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    tag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(tag)
        )
    }
}
