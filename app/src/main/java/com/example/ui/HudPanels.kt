package com.example.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.example.game.sim.BuildGhostState
import com.example.game.sim.BuildingType
import com.example.game.sim.ProducibleUnitSpec
import com.example.game.sim.SelectedBuildingInfo
import com.example.game.sim.SelectedTransportInfo
import com.example.game.sprites.SpriteAtlas
import com.example.game.sprites.UnitSpriteId
import com.example.ui.theme.AlertAmber
import com.example.ui.theme.AlertRed
import com.example.ui.theme.HudScrimStrong
import com.example.ui.theme.PanelBorder
import com.example.ui.theme.PanelDark
import com.example.ui.theme.PassiveBlue
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.UnscOliveBright
import com.example.ui.theme.VoidSlate
import kotlin.math.roundToInt

/**
 * Mindustry-style Build Menu listing all 9 UNSC base structures with crisp pixel icons & PLACEHOLDER costs.
 */
@Composable
fun BuildMenuStrip(
    supply: Int,
    credits: Int,
    onSelectBuilding: (BuildingType) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = HudScrimStrong,
        shape = MaterialTheme.shapes.small,
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, UnscOliveBright.copy(alpha = 0.65f), MaterialTheme.shapes.small)
            .testTag("build_menu_strip"),
    ) {
        Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "BUILD BASE [PLACEHOLDER] · Mine CR* [PH/PROPOSED]",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = UnscOliveBright,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = onClose, modifier = Modifier.testTag("build_menu_close")) {
                    Icon(Icons.Filled.Close, contentDescription = "Close build menu", tint = MaterialTheme.colorScheme.onSurface)
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                BuildingType.entries.forEach { bt ->
                    val affordable = supply >= bt.supplyCost && credits >= bt.creditCost
                    Surface(
                        color = if (affordable) Color(0xFF1F281F) else Color(0xFF231B1A),
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier
                            .widthIn(min = 96.dp)
                            .heightIn(min = 48.dp)
                            .border(
                                if (affordable) 1.dp else 1.5.dp,
                                if (affordable) PanelBorder else AlertRed.copy(alpha = 0.75f),
                                MaterialTheme.shapes.small,
                            )
                            .clickable(onClickLabel = "Place ${bt.displayName}") { onSelectBuilding(bt) }
                            .semantics(mergeDescendants = true) {
                                contentDescription = "${bt.displayName}, Supply ${bt.supplyCost}, Credits ${bt.creditCost}, ${if (affordable) "affordable" else "insufficient resources"}"
                            }
                            .padding(6.dp)
                            .testTag("build_opt_${bt.name.lowercase()}"),
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            PixelIconPreview(spriteId = bt.spriteId, sizeDp = 34)
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = (if (affordable) "" else "! ") + bt.displayName,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = if (affordable) MaterialTheme.colorScheme.onSurface else AlertRed,
                                maxLines = 1,
                            )
                            Text(
                                text = "S${bt.supplyCost}" + if (bt.creditCost > 0) " C${bt.creditCost}" else "",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (affordable) AlertAmber else AlertRed,
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Floating confirm / cancel bar shown while positioning a building ghost.
 */
@Composable
fun BuildGhostBar(
    ghost: BuildGhostState,
    onConfirm: () -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val accent = if (ghost.valid) SuccessGreen else AlertRed
    Surface(
        color = HudScrimStrong,
        shape = MaterialTheme.shapes.small,
        modifier = modifier
            .border(1.5.dp, accent, MaterialTheme.shapes.small)
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .testTag("build_ghost_bar"),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            PixelIconPreview(spriteId = ghost.buildingType.spriteId, sizeDp = 36)
            Column(modifier = Modifier.widthIn(max = 180.dp)) {
                Text(
                    text = "${ghost.buildingType.displayName} (S${ghost.buildingType.supplyCost}" +
                        (if (ghost.buildingType.creditCost > 0) " C${ghost.buildingType.creditCost}" else "") + ")",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = if (ghost.valid) "✓ VALID tile · Drag/tap" else ("✕ " + (ghost.reason ?: "INVALID TILE")),
                    style = MaterialTheme.typography.labelSmall,
                    color = accent,
                    maxLines = 1,
                )
            }
            Button(
                onClick = onConfirm,
                enabled = ghost.valid,
                colors = ButtonDefaults.buttonColors(containerColor = SuccessGreen, contentColor = VoidSlate),
                modifier = Modifier.height(48.dp).testTag("build_ghost_confirm"),
            ) {
                Icon(Icons.Filled.Check, contentDescription = null)
                Spacer(modifier = Modifier.width(4.dp))
                Text("PLACE", style = MaterialTheme.typography.labelMedium)
            }
            OutlinedButton(
                onClick = onCancel,
                modifier = Modifier.height(48.dp).testTag("build_ghost_cancel"),
            ) {
                Icon(Icons.Filled.Close, contentDescription = null)
                Spacer(modifier = Modifier.width(4.dp))
                Text("CANCEL", style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}

/**
 * Selected Building production queue + rally point + staff info panel.
 */
@Composable
fun SelectedBuildingPanel(
    info: SelectedBuildingInfo,
    supply: Int,
    credits: Int,
    isSettingRally: Boolean,
    onQueueUnit: (Int, ProducibleUnitSpec) -> Unit,
    onCancelQueueItem: (Int, Int) -> Unit,
    onSetRallyClick: (Int) -> Unit,
    onAutoStaff: () -> Unit,
    idleCivs: Int = 0,
    assignedCivs: Int = 0,
    onStaffPlus: (Int) -> Unit = { _ -> onAutoStaff() },
    onStaffMinus: (Int) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    Surface(
        color = HudScrimStrong,
        shape = MaterialTheme.shapes.small,
        modifier = modifier
            .widthIn(min = 230.dp, max = 360.dp)
            .border(1.dp, PanelBorder, MaterialTheme.shapes.small)
            .padding(8.dp)
            .testTag("selected_building_panel"),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = info.displayName.uppercase(),
                        style = MaterialTheme.typography.titleSmall,
                        color = UnscOliveBright,
                    )
                    Text(
                        text = "HP ${info.hp}/${info.maxHp} · Staff ${info.staffCount}/${info.maxStaff} · Pwr ${info.powerEfficiencyPercent}%",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (info.maxStaff > 0) {
                        val slotNote = when {
                            info.staffCount >= info.maxStaff -> "FULL · Civs ${idleCivs} idle / ${assignedCivs} work"
                            idleCivs == 0 && assignedCivs == 0 -> "NO CIVILIANS — train at HQ"
                            idleCivs == 0 -> "0 idle · + reassigns from base"
                            else -> "Civs: $idleCivs idle · $assignedCivs work"
                        }
                        Text(
                            text = slotNote,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (info.staffCount >= info.maxStaff) AlertAmber else UnscOliveBright,
                            maxLines = 1,
                        )
                    }
                }
                if (info.maxStaff > 0) {
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedButton(
                            onClick = { onStaffMinus(info.entityId) },
                            enabled = info.staffCount > 0,
                            modifier = Modifier.height(48.dp).testTag("building_staff_minus"),
                        ) {
                            Text("−", style = MaterialTheme.typography.titleSmall)
                        }
                        OutlinedButton(
                            onClick = { onStaffPlus(info.entityId) },
                            enabled = info.staffCount < info.maxStaff && (idleCivs + assignedCivs) > 0,
                            modifier = Modifier.height(48.dp).testTag("building_staff_plus"),
                        ) {
                            Text("+", style = MaterialTheme.typography.titleSmall)
                        }
                    }
                }
            }

            if (info.canProduce) {
                // Unit production buttons
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    info.options.forEach { spec ->
                        val ok = supply >= spec.supplyCost && credits >= spec.creditCost
                        Surface(
                            color = if (ok) Color(0xFF212B20) else Color(0xFF251B1A),
                            shape = MaterialTheme.shapes.extraSmall,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .widthIn(min = 60.dp)
                                .border(1.dp, if (ok) UnscOliveBright.copy(alpha = 0.65f) else AlertRed.copy(alpha = 0.65f), MaterialTheme.shapes.extraSmall)
                                .clickable(onClickLabel = "Queue ${spec.label}") { onQueueUnit(info.entityId, spec) }
                                .semantics(mergeDescendants = true) {
                                    contentDescription = "Queue ${spec.label}, Supply ${spec.supplyCost}, Credits ${spec.creditCost}, ${if (ok) "ready" else "insufficient resources"}"
                                }
                                .padding(horizontal = 6.dp, vertical = 4.dp)
                                .testTag("queue_btn_${spec.spriteId.name.lowercase()}"),
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                PixelIconPreview(spriteId = spec.spriteId, sizeDp = 28)
                                Text((if (ok) "" else "! ") + spec.label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurface, maxLines = 1)
                                Text(
                                    "S${spec.supplyCost}" + if (spec.creditCost > 0) " C${spec.creditCost}" else "",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (ok) AlertAmber else AlertRed,
                                )
                                if (spec.labelTag != null) {
                                    Text(
                                        spec.labelTag,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = PassiveBlue,
                                        maxLines = 1,
                                    )
                                }
                            }
                        }
                    }
                }

                // Active FIFO queue strip
                if (info.queue.isNotEmpty()) {
                    val head = info.queue.first()
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "Building: ${head.spec.label} (${(head.progressRatio * 100).toInt()}%)",
                                style = MaterialTheme.typography.labelSmall,
                                color = AlertAmber,
                            )
                            Text(
                                text = "Q:${info.queue.size}/5",
                                style = MaterialTheme.typography.labelSmall,
                                color = PassiveBlue,
                            )
                        }
                        LinearProgressIndicator(
                            progress = { head.progressRatio },
                            modifier = Modifier.fillMaxWidth().height(5.dp),
                            color = AlertAmber,
                            trackColor = PanelDark,
                        )
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            info.queue.forEach { item ->
                                Surface(
                                    color = PanelDark,
                                    shape = MaterialTheme.shapes.extraSmall,
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .widthIn(min = 48.dp)
                                        .border(1.dp, PanelBorder, MaterialTheme.shapes.extraSmall)
                                        .clickable(onClickLabel = "Cancel ${item.spec.label}") { onCancelQueueItem(info.entityId, item.id) }
                                        .padding(horizontal = 8.dp, vertical = 6.dp),
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text("${item.spec.label} ✕", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurface)
                                    }
                                }
                            }
                        }
                    }
                }

                OutlinedButton(
                    onClick = { onSetRallyClick(info.entityId) },
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("set_rally_button"),
                ) {
                    Icon(Icons.Filled.Flag, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        if (isSettingRally) "TAP MAP FOR RALLY..." else "SET RALLY POINT",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isSettingRally) AlertAmber else UnscOliveBright,
                    )
                }
            }
        }
    }
}

@Composable
private fun PixelIconPreview(spriteId: UnitSpriteId, sizeDp: Int) {
    val bmp = remember(spriteId) { SpriteAtlas.get(spriteId) }
    Box(
        modifier = Modifier
            .size(sizeDp.dp)
            .background(Color(0xFF141914))
            .semantics { contentDescription = "${spriteId.displayName} icon" },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.size(sizeDp.dp)) {
            val scale = minOf(size.width / bmp.width, size.height / bmp.height)
            val dw = (bmp.width * scale).roundToInt().coerceAtLeast(1)
            val dh = (bmp.height * scale).roundToInt().coerceAtLeast(1)
            val ox = ((size.width - dw) * 0.5f).roundToInt()
            val oy = ((size.height - dh) * 0.5f).roundToInt()
            drawImage(
                image = bmp,
                dstOffset = IntOffset(ox, oy),
                dstSize = IntSize(dw, dh),
                filterQuality = FilterQuality.None,
            )
        }
    }
}

/**
 * Sleek selected-unit panel shown when 1+ movable units are selected (Marine, civilian, or box group).
 */
@Composable
fun SelectedUnitPanel(
    summary: String,
    selectedCount: Int,
    spriteId: UnitSpriteId? = null,
    hpRatio: Float = 1f,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = HudScrimStrong,
        shape = MaterialTheme.shapes.small,
        modifier = modifier
            .widthIn(min = 220.dp, max = 350.dp)
            .border(1.dp, UnscOliveBright.copy(alpha = 0.72f), MaterialTheme.shapes.small)
            .padding(horizontal = 8.dp, vertical = 6.dp)
            .testTag("selected_unit_panel"),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (spriteId != null) {
                Box(
                    modifier = Modifier
                        .border(1.dp, UnscOliveBright.copy(alpha = 0.65f), MaterialTheme.shapes.extraSmall)
                        .padding(2.dp),
                ) {
                    PixelIconPreview(spriteId = spriteId, sizeDp = 42)
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(3.dp), modifier = Modifier.weight(1f)) {
                Text(
                    text = if (selectedCount > 1) "GROUP SELECTED ($selectedCount)" else "UNIT SELECTED",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = UnscOliveBright,
                )
                Text(
                    text = summary,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                LinearProgressIndicator(
                    progress = { hpRatio.coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth().height(4.dp),
                    color = UnscOliveBright,
                    trackColor = PanelDark,
                )
                Text(
                    text = "Tap: Move · Flood: Attack · Passive: Claim · Base: Staff",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/**
 * Bug 44: Dedicated Pelican/Transport cargo & Orbit panel (separate from Orbital Salvo!).
 */
@Composable
fun SelectedTransportPanel(
    info: SelectedTransportInfo,
    onToggleDock: () -> Unit,
    onLiftToOrbit: () -> Unit,
    onUnloadCargo: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = HudScrimStrong,
        shape = MaterialTheme.shapes.small,
        modifier = modifier
            .widthIn(min = 240.dp, max = 380.dp)
            .border(1.2.dp, PassiveBlue.copy(alpha = 0.85f), MaterialTheme.shapes.small)
            .padding(8.dp)
            .testTag("selected_transport_panel"),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${info.displayName.uppercase()} · ${if (info.isDocked) "DOCKED" else "HOVERING"}",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = PassiveBlue,
                        maxLines = 1,
                    )
                    Text(
                        text = "HP ${info.hp}/${info.maxHp} · Cargo ${info.usedSlots}/${info.capacity} slots [PH]",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                    )
                }
            }

            if (info.cargo.isEmpty()) {
                Text(
                    text = "Cargo empty. Select civs/infantry/vehicles & tap Embark.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                )
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    info.cargo.forEach { item ->
                        Surface(
                            color = PanelDark,
                            shape = MaterialTheme.shapes.extraSmall,
                            modifier = Modifier
                                .border(1.dp, PassiveBlue.copy(alpha = 0.55f), MaterialTheme.shapes.extraSmall)
                                .padding(horizontal = 6.dp, vertical = 4.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                PixelIconPreview(spriteId = item.spriteId, sizeDp = 22)
                                Text(
                                    text = "${item.displayName} (${item.weight})",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                OutlinedButton(
                    onClick = onToggleDock,
                    modifier = Modifier.weight(1f).height(48.dp).testTag("transport_dock_toggle"),
                ) {
                    Text(
                        text = if (info.isDocked) "Hover" else "Dock",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        maxLines = 1,
                    )
                }
                OutlinedButton(
                    onClick = onUnloadCargo,
                    enabled = info.canUnload,
                    modifier = Modifier.weight(1f).height(48.dp).testTag("transport_unload_button"),
                ) {
                    Text(
                        text = "Unload (${info.cargo.size})",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        maxLines = 1,
                    )
                }
                Button(
                    onClick = onLiftToOrbit,
                    enabled = info.canLiftToOrbit,
                    colors = ButtonDefaults.buttonColors(containerColor = PassiveBlue, contentColor = VoidSlate),
                    modifier = Modifier.weight(1.2f).height(48.dp).testTag("transport_lift_orbit_button"),
                ) {
                    Text(
                        text = "To Orbit",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

