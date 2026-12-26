package com.example.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.RocketLaunch
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.game.render.SpaceMapCanvas
import com.example.game.sim.FloodStage
import com.example.game.sim.InfestationThird
import com.example.game.sim.InteractionMode
import com.example.game.sim.LocationOwner
import com.example.game.sim.SpaceSimSnapshot
import com.example.ui.theme.AlertAmber
import com.example.ui.theme.AlertRed
import com.example.ui.theme.FloodToxic
import com.example.ui.theme.HudScrimStrong
import com.example.ui.theme.MetalBorder
import com.example.ui.theme.PanelDark
import com.example.ui.theme.PassiveBlue
import com.example.ui.theme.UnscOliveBright
import com.example.ui.theme.VoidSlate

/**
 * BUILD 1.0.9 — BUG 42 & 43 Space Overlay:
 * Battlefield/starfield-first collapsible layout matching Planet HUD.
 * Destination inspector starts collapsed so ships & battles remain wide open.
 */
@Composable
fun SpaceOverlayHud(
    space: SpaceSimSnapshot,
    spaceCameraX: Float,
    spaceCameraY: Float,
    simTimeSec: Float,
    mode: InteractionMode = InteractionMode.COMMAND,
    showInfoCard: Boolean = false,
    showDestPanel: Boolean = false,
    showEventLog: Boolean = false,
    onToggleInfoCard: () -> Unit = {},
    onToggleDestPanel: () -> Unit = {},
    onCloseDestPanel: () -> Unit = {},
    onSelectLocation: (String) -> Unit,
    onTapSpaceWorld: (Float, Float) -> Unit = { _, _ -> },
    onBoxSelectSpace: (Float, Float, Float, Float) -> Unit = { _, _, _, _ -> },
    onPanSpace: (Float, Float) -> Unit = { _, _ -> },
    onTravelOrLand: (String) -> Unit,
    onFleetStrike: (String) -> Unit,
    onSendConvoy: (String) -> Unit,
    onReinforceDefense: (String) -> Unit = {},
    onStartSetRally: () -> Unit = {},
    onRollCargo: () -> Unit,
    onOpenInfestationHelp: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val selected = space.locations.firstOrNull { it.id == space.selectedLocationId }
        ?: space.locations.firstOrNull { it.id == space.activeLocationId }

    Box(modifier = modifier.fillMaxSize()) {
        SpaceMapCanvas(
            space = space,
            spaceCameraX = spaceCameraX,
            spaceCameraY = spaceCameraY,
            simTimeSec = simTimeSec,
            mode = mode,
            onSelectLocation = onSelectLocation,
            onTapSpaceWorld = onTapSpaceWorld,
            onBoxSelectSpace = onBoxSelectSpace,
            onPanSpace = onPanSpace,
            modifier = Modifier.fillMaxSize().testTag("space_map_canvas"),
        )

        // Top-Left: Collapsible Compact Fleet / Infestation Pill (hidden while Event Log drawer is open)
        if (!showEventLog) {
            Column(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .displayCutoutPadding()
                    .padding(top = 60.dp, start = 8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                FilterChip(
                    selected = showInfoCard,
                    onClick = onToggleInfoCard,
                    label = {
                        val tag = when {
                            space.spaceBattleActive -> "FLEET (${space.playerSpaceVehicles}) · BATTLE"
                            !space.floodDiscovered -> "FLEET (${space.playerSpaceVehicles}) · SCOUT"
                            else -> "FLEET (${space.playerSpaceVehicles}) · ${space.floodHeldCount} HUNGER"
                        }
                        Text(
                            text = tag,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = if (space.spaceBattleActive) AlertRed else UnscOliveBright,
                            maxLines = 1,
                        )
                    },
                    leadingIcon = {
                        Icon(
                            if (showInfoCard) Icons.Filled.Check else Icons.Filled.RocketLaunch,
                            contentDescription = null,
                            modifier = Modifier.width(16.dp).height(16.dp),
                        )
                    },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .semantics { stateDescription = if (showInfoCard) "Expanded" else "Collapsed" }
                        .testTag("space_info_toggle"),
                )

            AnimatedVisibility(visible = showInfoCard) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    InfestationThirdsMeter(
                        percent = space.globalInfestationPercent,
                        third = space.infestationThird,
                        stage = space.effectiveFloodStage,
                        floodDiscovered = space.floodDiscovered,
                        onClick = onOpenInfestationHelp,
                        modifier = Modifier.widthIn(min = 210.dp, max = 265.dp),
                    )
                    if (space.alerts.isNotEmpty()) {
                        Surface(
                            color = HudScrimStrong,
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier
                                .widthIn(min = 210.dp, max = 265.dp)
                                .heightIn(max = 110.dp)
                                .border(1.dp, MetalBorder, MaterialTheme.shapes.small),
                        ) {
                            Column(modifier = Modifier.padding(8.dp)) {
                                Text(
                                    "ORBITAL ALERTS",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = AlertAmber,
                                )
                                Spacer(modifier = Modifier.height(3.dp))
                                LazyColumn(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    items(space.alerts.take(5), key = { it.id }) { alert ->
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        ) {
                                            if (alert.isFlood) {
                                                Icon(Icons.Filled.Warning, contentDescription = null, tint = FloodToxic, modifier = Modifier.width(12.dp).height(12.dp))
                                            }
                                            Text(
                                                text = alert.message,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (alert.isFlood) FloodToxic else MaterialTheme.colorScheme.onSurface,
                                                maxLines = 2,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        }

        // Top-Right: Collapsible Worlds Toggle & Slim Destination Inspector Card
        Column(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .displayCutoutPadding()
                .padding(top = 60.dp, end = 8.dp),
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            FilterChip(
                selected = showDestPanel,
                onClick = onToggleDestPanel,
                label = {
                    Text(
                        text = selected?.name ?: "WORLDS (4)",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        maxLines = 1,
                    )
                },
                leadingIcon = {
                    Icon(
                        if (showDestPanel) Icons.Filled.Check else Icons.Filled.Public,
                        contentDescription = null,
                        modifier = Modifier.width(16.dp).height(16.dp),
                    )
                },
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .semantics { stateDescription = if (showDestPanel) "Expanded" else "Collapsed" }
                    .testTag("space_worlds_toggle"),
            )

            AnimatedVisibility(visible = showDestPanel && selected != null) {
                if (selected != null) {
                    Surface(
                        color = HudScrimStrong,
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier
                            .widthIn(min = 215.dp, max = 265.dp)
                            .heightIn(max = 260.dp)
                            .border(1.dp, MetalBorder, MaterialTheme.shapes.small)
                            .testTag("space_selected_card"),
                    ) {
                        Column(
                            modifier = Modifier
                                .verticalScroll(rememberScrollState())
                                .padding(8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = selected.name.uppercase(),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = if (!selected.floodDiscovered) {
                                        PassiveBlue
                                    } else {
                                        when (selected.owner) {
                                            LocationOwner.FLOOD_HELD -> FloodToxic
                                            LocationOwner.CONTESTED -> AlertAmber
                                            LocationOwner.UNSC -> UnscOliveBright
                                            LocationOwner.PASSIVE -> PassiveBlue
                                        }
                                    },
                                    modifier = Modifier.weight(1f),
                                )
                                IconButton(onClick = onCloseDestPanel) {
                                    Icon(Icons.Filled.Close, contentDescription = "Close world panel", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                            Text(
                                text = if (!selected.floodDiscovered) {
                                    "${selected.biome.label} · UNSCANNED"
                                } else {
                                    "${selected.biome.label} · ${selected.owner.label} · Def ${selected.orbitalDefenseHp.toInt()}/${selected.orbitalDefenseMaxHp.toInt()}"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            if (!selected.floodDiscovered) {
                                Text(
                                    text = "Telemetry: UNSCANNED — Scout with Fleet or Travel to inspect.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            } else {
                                Text(
                                    text = "World Inf ${selected.infestationPercent}% (Global ${space.globalInfestationPercent}%) · Bodies ${selected.floodBodies} · Nests ${selected.floodNests}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (selected.infestationPercent > 0) FloodToxic else MaterialTheme.colorScheme.onSurface,
                                )
                                LinearProgressIndicator(
                                    progress = { (selected.infestationPercent / 100f).coerceIn(0f, 1f) },
                                    modifier = Modifier.fillMaxWidth().height(4.dp),
                                    color = FloodToxic,
                                    trackColor = PanelDark,
                                )
                            }
                            val isCurrent = selected.id == space.activeLocationId
                            val fleetAtSelected = selected.hasFleetPresent
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Button(
                                    onClick = { onTravelOrLand(selected.id) },
                                    enabled = isCurrent || space.canControlSpace,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = when {
                                            isCurrent -> UnscOliveBright
                                            fleetAtSelected -> PassiveBlue
                                            else -> AlertAmber
                                        },
                                        contentColor = VoidSlate,
                                    ),
                                    modifier = Modifier.weight(1f).height(48.dp).testTag("space_land_button"),
                                ) {
                                    val label = when {
                                        isCurrent -> "LAND (2s)"
                                        fleetAtSelected -> "TRAVEL (2s)"
                                        space.canControlSpace -> "SEND FLEET"
                                        else -> "NO FLEET"
                                    }
                                    Text(label, style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold))
                                }
                                OutlinedButton(
                                    onClick = onStartSetRally,
                                    modifier = Modifier.height(48.dp).testTag("space_rally_button"),
                                ) {
                                    Icon(Icons.Filled.Flag, contentDescription = "Set orbit rally")
                                }
                            }
                            if (space.canControlSpace && selected.floodDiscovered && (selected.floodBodies > 0 || selected.floodNests > 0)) {
                                val strikeCd = kotlin.math.ceil(space.fleetStrikeCooldownSec).toInt().coerceAtLeast(0)
                                Button(
                                    onClick = { onFleetStrike(selected.id) },
                                    enabled = strikeCd == 0,
                                    colors = ButtonDefaults.buttonColors(containerColor = AlertRed, contentColor = Color.White),
                                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("space_strike_button"),
                                ) {
                                    Icon(Icons.Filled.RocketLaunch, contentDescription = null)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = if (strikeCd > 0) "STRIKE CD ${strikeCd}s [PH]" else "FLEET STRIKE (REAL SHIP)",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    )
                                }
                            }
                            if (space.canControlSpace && !isCurrent) {
                                val originCargo = space.locations.firstOrNull { it.id == space.activeLocationId }?.actualCargoSummary
                                    ?: "No transport at origin"
                                Text(
                                    text = "Ready cargo: $originCargo",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (originCargo.startsWith("Embarked")) UnscOliveBright else MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                )
                                OutlinedButton(
                                    onClick = { onSendConvoy(selected.id) },
                                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("space_convoy_button"),
                                ) {
                                    Icon(Icons.Filled.LocalShipping, contentDescription = null)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("CONVOY (60S/20C [PH])", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                            if (space.canControlSpace && selected.owner != LocationOwner.FLOOD_HELD && selected.orbitalDefenseHp < selected.orbitalDefenseMaxHp) {
                                OutlinedButton(
                                    onClick = { onReinforceDefense(selected.id) },
                                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("space_reinforce_def_button"),
                                ) {
                                    Text("REINFORCE DEF (55/25 [PH])", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                            if (space.canControlSpace) {
                                val actualCargo = selected.actualCargoSummary ?: "No transport at destination"
                                Text(
                                    text = "Cargo: $actualCargo",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 2,
                                )
                                OutlinedButton(
                                    onClick = onRollCargo,
                                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("space_cargo_button"),
                                ) {
                                    Text(
                                        text = "CARGO: $actualCargo",
                                        style = MaterialTheme.typography.labelSmall,
                                        maxLines = 1,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Shared animated Global Infestation % Thirds bar (0-33 Feral | 34-66 Hive/Pods | 67-100 Flood Planet).
 * Pulse speed & accent extension shift dynamically by active third.
 */
@Composable
fun InfestationThirdsMeter(
    percent: Int,
    third: InfestationThird,
    modifier: Modifier = Modifier,
    stage: FloodStage? = null,
    floodDiscovered: Boolean = true,
    onClick: (() -> Unit)? = null,
) {
    val stageLabel = when {
        !floodDiscovered -> "SCOUTING"
        stage != null -> stage.label.uppercase()
        else -> third.label.uppercase()
    }
    val infTransition = rememberInfiniteTransition(label = "inf_third_pulse")
    val pulseAlpha by infTransition.animateFloat(
        initialValue = 0.55f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = when (third) {
                    InfestationThird.FERAL -> 1400
                    InfestationThird.HIVE_PODS -> 850
                    InfestationThird.FLOOD_WORLD -> 500
                },
            ),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "inf_third_alpha",
    )
    val accent = when {
        !floodDiscovered -> UnscOliveBright
        stage == FloodStage.FERAL -> UnscOliveBright
        stage == FloodStage.HIVE -> AlertAmber
        stage != null -> AlertRed
        third == InfestationThird.FERAL -> UnscOliveBright
        third == InfestationThird.HIVE_PODS -> AlertAmber
        else -> AlertRed
    }
    val clickMod = if (onClick != null) {
        Modifier
            .heightIn(min = 48.dp)
            .clickable(onClickLabel = "Explain infestation metrics", onClick = onClick)
    } else Modifier

    Surface(
        color = HudScrimStrong,
        shape = MaterialTheme.shapes.extraSmall,
        modifier = modifier
            .then(clickMod)
            .border(1.5.dp, accent.copy(alpha = pulseAlpha), MaterialTheme.shapes.extraSmall)
            .semantics(mergeDescendants = true) {
                stateDescription = if (floodDiscovered) {
                    "Global infestation $percent percent, stage $stageLabel, third ${third.rangeLabel}"
                } else {
                    "Global infestation unscanned"
                }
            }
            .testTag("global_infestation_thirds_meter"),
    ) {
        Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = if (floodDiscovered) "GLOBAL $percent% · ▸$stageLabel" else "GLOBAL ?% · ▸SCOUTING",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = accent,
                    maxLines = 1,
                )
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = if (floodDiscovered) third.rangeLabel else "?%",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (onClick != null) {
                        Icon(
                            Icons.Filled.Info,
                            contentDescription = "Explain infestation metrics",
                            tint = accent,
                            modifier = Modifier.width(13.dp).height(13.dp),
                        )
                    }
                }
            }
            Row(modifier = Modifier.fillMaxWidth().height(6.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                val p = if (floodDiscovered) percent.coerceIn(0, 100) else 0
                val seg1 = (p / 33f).coerceIn(0f, 1f)
                val seg2 = ((p - 33) / 33f).coerceIn(0f, 1f)
                val seg3 = ((p - 66) / 34f).coerceIn(0f, 1f)
                ThirdSegment(seg1, UnscOliveBright.copy(alpha = if (floodDiscovered && third == InfestationThird.FERAL) pulseAlpha else 0.85f), Modifier.weight(1f))
                ThirdSegment(seg2, AlertAmber.copy(alpha = if (floodDiscovered && third == InfestationThird.HIVE_PODS) pulseAlpha else 0.85f), Modifier.weight(1f))
                ThirdSegment(seg3, FloodToxic.copy(alpha = if (floodDiscovered && third == InfestationThird.FLOOD_WORLD) pulseAlpha else 0.85f), Modifier.weight(1f))
            }
            Text(
                text = (if (floodDiscovered) third.behaviorNote else "Unscanned sector telemetry") + if (onClick != null) " · Tap for info" else "",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun ThirdSegment(fill: Float, color: Color, modifier: Modifier = Modifier) {
    Box(modifier = modifier.height(6.dp).background(Color(0xFF1F2721))) {
        if (fill > 0f) {
            Box(modifier = Modifier.fillMaxWidth(fill).height(6.dp).background(color))
        }
    }
}
