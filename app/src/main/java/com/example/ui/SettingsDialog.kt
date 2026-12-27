package com.example.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.game.sim.PlaceholderTuning
import com.example.ui.theme.AlertAmber
import com.example.ui.theme.MetalBorder
import com.example.ui.theme.PanelDark
import com.example.ui.theme.UnscOliveBright
import com.example.ui.theme.VoidSlate

/**
 * Build 1.0.25 (Item 1): Consumes all raw pointer events (taps, drags, pinches, multi-touch)
 * on an overlay backdrop sibling so zero touches leak through to BattlefieldCanvas or SpaceOverlayHud.
 */
internal fun Modifier.consumeBackgroundTouches(): Modifier = pointerInput(Unit) {
    awaitPointerEventScope {
        while (true) {
            val event = awaitPointerEvent(PointerEventPass.Main)
            event.changes.forEach { it.consume() }
        }
    }
}

@Composable
fun SettingsDialog(
    developerModeEnabled: Boolean,
    showWrapGrid: Boolean,
    showEventLog: Boolean,
    onSetDeveloperMode: (Boolean) -> Unit,
    onToggleWrapGrid: () -> Unit,
    onToggleEventLog: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xAA070A08))
            .testTag("settings_overlay"),
        contentAlignment = Alignment.Center,
    ) {
        Spacer(modifier = Modifier.fillMaxSize().consumeBackgroundTouches())
        Surface(
            color = PanelDark,
            shape = MaterialTheme.shapes.medium,
            modifier = Modifier
                .padding(horizontal = 24.dp, vertical = 16.dp)
                .widthIn(min = 300.dp, max = 440.dp)
                .border(1.5.dp, MetalBorder, MaterialTheme.shapes.medium)
                .testTag("settings_dialog"),
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text(
                            text = "SETTINGS · ${PlaceholderTuning.BUILD_VERSION.uppercase()}",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = UnscOliveBright,
                        )
                        Text(
                            text = "Full-screen sensorLandscape · edge-to-edge",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("settings_close_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "Close Settings",
                            tint = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }

                HorizontalDivider(color = MetalBorder)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                        Text(
                            text = "Developer Mode",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = if (developerModeEnabled) AlertAmber else MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "Default OFF. Enables coordinates, touch points, arena grid, FPS readout, and raw tags/timers in Event Log.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(
                        checked = developerModeEnabled,
                        onCheckedChange = onSetDeveloperMode,
                        modifier = Modifier.testTag("settings_developer_switch"),
                    )
                }

                if (developerModeEnabled) {
                    HorizontalDivider(color = MetalBorder.copy(alpha = 0.6f))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                            Text(
                                text = "Arena Grid",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = "Shows box arena boundary and 240u coordinate grid.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(
                            checked = showWrapGrid,
                            onCheckedChange = { onToggleWrapGrid() },
                            modifier = Modifier.testTag("settings_grid_switch"),
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                            Text(
                                text = "Diagnostic Event Log",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = "Event Log Drawer (Developer Mode adds raw tags & timers).",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(
                            checked = showEventLog,
                            onCheckedChange = { onToggleEventLog() },
                            modifier = Modifier.testTag("settings_event_log_switch"),
                        )
                    }
                }

                Spacer(modifier = Modifier.height(2.dp))

                Button(
                    onClick = onDismiss,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("settings_done_button"),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = UnscOliveBright,
                        contentColor = VoidSlate,
                    ),
                    shape = MaterialTheme.shapes.small,
                ) {
                    Text(
                        text = "DONE",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    )
                }
            }
        }
    }
}
