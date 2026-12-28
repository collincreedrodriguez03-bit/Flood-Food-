package com.example.ui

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
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.game.render.SpaceControlsMath
import com.example.game.render.SpaceMapCanvas
import com.example.game.sim.FloodStage
import com.example.game.sim.InfestationThird
import com.example.game.sim.InteractionMode
import com.example.game.sim.LocationOwner
import com.example.game.sim.PlaceholderTuning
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
 * Pure modifier consuming unhandled Main-pass pointer events so taps/drags/pinches
 * on HUD panels never bleed through to the SpaceMapCanvas underneath.
 */
private fun Modifier.blockMapPassThrough(): Modifier = this.pointerInput(Unit) {
    awaitPointerEventScope {
        while (true) {
            val event = awaitPointerEvent(PointerEventPass.Main)
            event.changes.forEach { it.consume() }
        }
    }
}

/**
 * BUILD 1.0.27 — Space Overlay:
 * - Collapsed-by-default planet bar showing Planet Name + Expand + Close (keeps destination selected/highlighted).
 * - Expanded planet panel capped in height with internal scroll and full pointer pass-through blocking.
 * - Single authoritative Cargo display (removed duplicate Ready cargo / CARGO button strings).
 * - Only valid action buttons enabled; invalid actions disabled with short honest reasons.
 */
@Composable
fun SpaceOverlayHud(
    space: SpaceSimSnapshot,
    spaceCameraX: Float,
    spaceCameraY: Float,
    spaceZoom: Float = SpaceControlsMath.SPACE_ZOOM_DEFAULT,
    simTimeSec: Float,
    supply: Int = 0,
    credits: Int = 0,
    mode: InteractionMode = InteractionMode.COMMAND,
    isInteractionAllowed: Boolean = true,
    showInfoCard: Boolean = false,
    showDestPanel: Boolean = false,
    showEventLog: Boolean = false,
    showRightPanel: Boolean = true,
    topBarClearance: Dp = HudTokens.topBarClearance(HudWindowClass.COMPACT),
    usableHeightDp: Float = 412f,
    hasSelection: Boolean = false,
    onToggleInfoCard: () -> Unit = {},
    onToggleDestPanel: () -> Unit = {},
    onCloseDestPanel: () -> Unit = {},
    onSelectLocation: (String) -> Unit,
    onTapSpaceWorld: (Float, Float) -> Unit = { _, _ -> },
    onTapSpaceScreen: ((Float, Float, Float, Float, Float) -> Unit)? = null,
    onBoxSelectSpace: (Float, Float, Float, Float) -> Unit = { _, _, _, _ -> },
    onPanSpace: (Float, Float) -> Unit = { _, _ -> },
    onPinchPanSpace: ((Float, Float, Float, Float, Float, Float, Float) -> Unit)? = null,
    onTravelOrLand: (String) -> Unit,
    onFleetStrike: (String) -> Unit,
    onSendConvoy: (String) -> Unit,
    onReinforceDefense: (String) -> Unit = {},
    onStartSetRally: () -> Unit = {},
    onRollCargo: () -> Unit = {},
    onOpenInfestationHelp: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val selected = space.locations.firstOrNull { it.id == space.selectedLocationId }
        ?: space.locations.firstOrNull { it.id == space.activeLocationId }
    // Dismissing the collapsed bar keeps selectedLocationId highlighted; tapping WORLDS or planet reopens it.
    var collapsedBarDismissed by remember(selected?.id) { mutableStateOf(false) }

    Box(modifier = modifier.fillMaxSize()) {
        SpaceMapCanvas(
            space = space,
            spaceCameraX = spaceCameraX,
            spaceCameraY = spaceCameraY,
            spaceZoom = spaceZoom,
            simTimeSec = simTimeSec,
            mode = mode,
            isInteractionAllowed = isInteractionAllowed,
            onSelectLocation = onSelectLocation,
            onTapSpaceWorld = onTapSpaceWorld,
            onTapSpaceScreen = onTapSpaceScreen,
            onBoxSelectSpace = onBoxSelectSpace,
            onPanSpace = onPanSpace,
            onPinchPanSpace = onPinchPanSpace,
            modifier = Modifier.fillMaxSize().testTag("space_map_canvas"),
        )

        // Top-Left: Collapsible Compact Fleet / Infestation Pill (hidden while Event Log drawer is open)
        if (!showEventLog) {
            Column(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
                    .padding(top = topBarClearance, start = 8.dp)
                    .blockMapPassThrough(),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                FilterChip(
                    selected = showInfoCard,
                    onClick = onToggleInfoCard,
                    label = {
                        val tag = when {
                            space.spaceBattleActive -> "FLEET (${space.playerSpaceVehicles}) · BATTLE"
                            !space.floodDiscovered -> "FLEET (${space.playerSpaceVehicles}) · SCOUT"
                            else -> "FLEET (${space.playerSpaceVehicles}) · ${space.floodHeldCount} PARATELEVORE"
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
                            modifier = Modifier.size(16.dp),
                        )
                    },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .semantics { stateDescription = if (showInfoCard) "Expanded" else "Collapsed" }
                        .testTag("space_info_toggle"),
                )

                if (showInfoCard) {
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
                                                    Icon(Icons.Filled.Warning, contentDescription = null, tint = FloodToxic, modifier = Modifier.size(12.dp))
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

        // Top-Right: Collapsed Planet Bar (hidden while Status drawer open to eliminate overlap)
        if (showRightPanel) {
        Column(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
                .padding(top = topBarClearance, end = 8.dp)
                .blockMapPassThrough(),
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            if (collapsedBarDismissed && !showDestPanel) {
                FilterChip(
                    selected = false,
                    onClick = {
                        collapsedBarDismissed = false
                    },
                    label = {
                        Text(
                            text = selected?.name ?: "WORLDS",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            maxLines = 1,
                        )
                    },
                    leadingIcon = {
                        Icon(Icons.Filled.Public, contentDescription = null, modifier = Modifier.size(16.dp))
                    },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .semantics { stateDescription = "Collapsed" }
                        .testTag("space_worlds_toggle"),
                )
            } else {
                Surface(
                    color = HudScrimStrong,
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier
                        .widthIn(min = 215.dp, max = 265.dp)
                        .border(1.dp, if (showDestPanel) UnscOliveBright else MetalBorder, MaterialTheme.shapes.small)
                        .testTag("space_planet_bar"),
                ) {
                    Row(
                        modifier = Modifier.padding(start = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            Icons.Filled.Public,
                            contentDescription = null,
                            tint = if (selected != null && selected.floodDiscovered && selected.owner == LocationOwner.FLOOD_HELD) FloodToxic else UnscOliveBright,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = selected?.name ?: "WORLDS (${space.locations.size})",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        IconButton(
                            onClick = {
                                collapsedBarDismissed = false
                                onToggleDestPanel()
                            },
                            modifier = Modifier
                                .semantics { stateDescription = if (showDestPanel) "Expanded" else "Collapsed" }
                                .testTag("space_worlds_toggle"),
                        ) {
                            Icon(
                                imageVector = if (showDestPanel) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                                contentDescription = if (showDestPanel) "Collapse planet panel" else "Expand planet panel",
                                tint = UnscOliveBright,
                            )
                        }
                        IconButton(
                            onClick = {
                                if (showDestPanel) {
                                    onCloseDestPanel()
                                } else {
                                    onCloseDestPanel()
                                    collapsedBarDismissed = true
                                }
                            },
                            modifier = Modifier.testTag("space_worlds_close"),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = "Close planet panel",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            if (showDestPanel && selected != null) {
                val dynamicMaxPanelH = HudTokens.spaceDestPanelMaxHeightDp(
                    usableHeightDp = usableHeightDp,
                    topBarClearanceDp = topBarClearance.value,
                    hasSelection = hasSelection,
                ).dp
                Surface(
                    color = HudScrimStrong,
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier
                        .widthIn(min = 215.dp, max = 265.dp)
                        .heightIn(max = 228.dp)
                        .heightIn(max = dynamicMaxPanelH)
                        .border(1.dp, MetalBorder, MaterialTheme.shapes.small)
                        .testTag("space_selected_card"),
                ) {
                        Column(
                            modifier = Modifier
                                .verticalScroll(rememberScrollState())
                                .padding(8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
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

                            // Single authoritative cargo line (zero duplicates)
                            val actualCargo = selected.actualCargoSummary ?: "No transport at destination"
                            Text(
                                text = "Cargo: $actualCargo",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (actualCargo.startsWith("Embarked")) UnscOliveBright else MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                modifier = Modifier.testTag("space_panel_cargo_text"),
                            )

                            val isCurrent = selected.id == space.activeLocationId
                            val fleetAtSelected = selected.hasFleetPresent
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Button(
                                    onClick = { onTravelOrLand(selected.id) },
                                    enabled = isCurrent || space.canControlSpace,
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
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
                                    Text(label, style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), maxLines = 1, softWrap = false)
                                }
                                OutlinedButton(
                                    onClick = onStartSetRally,
                                    enabled = space.canControlSpace,
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                    modifier = Modifier.height(48.dp).testTag("space_rally_button"),
                                ) {
                                    Icon(Icons.Filled.Flag, contentDescription = "Set orbit rally")
                                }
                            }
                            if (!isCurrent && !space.canControlSpace) {
                                Text(
                                    text = "Cannot travel: no free fleet available.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = AlertAmber,
                                    modifier = Modifier.testTag("space_travel_reason_text"),
                                )
                            } else if (!isCurrent && !fleetAtSelected && space.canControlSpace) {
                                Text(
                                    text = "Orders fleet to fly here first (no teleport).",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.testTag("space_travel_reason_text"),
                                )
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
                                        maxLines = 1,
                                    )
                                }
                            }
                            if (space.canControlSpace && !isCurrent) {
                                val originCargo = space.locations.firstOrNull { it.id == space.activeLocationId }?.actualCargoSummary
                                val hasOriginCargo = originCargo != null && originCargo.startsWith("Embarked")
                                val canAffordConvoy = supply >= PlaceholderTuning.CONVOY_SUPPLY_COST.toInt() &&
                                    credits >= PlaceholderTuning.CONVOY_CREDIT_COST.toInt()
                                val convoyEnabled = hasOriginCargo && canAffordConvoy
                                val convoyLabel = when {
                                    !hasOriginCargo -> "CONVOY (EMPTY BAY)"
                                    !canAffordConvoy -> "CONVOY (60S/20C [PH])"
                                    else -> "CONVOY (60S/20C [PH])"
                                }
                                OutlinedButton(
                                    onClick = { onSendConvoy(selected.id) },
                                    enabled = convoyEnabled,
                                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("space_convoy_button"),
                                ) {
                                    Icon(Icons.Filled.LocalShipping, contentDescription = null)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(convoyLabel, style = MaterialTheme.typography.labelSmall, maxLines = 1)
                                }
                            }
                            if (space.canControlSpace && selected.owner != LocationOwner.FLOOD_HELD && selected.orbitalDefenseHp < selected.orbitalDefenseMaxHp) {
                                val canAffordDef = supply >= 55 && credits >= 25
                                OutlinedButton(
                                    onClick = { onReinforceDefense(selected.id) },
                                    enabled = canAffordDef,
                                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("space_reinforce_def_button"),
                                ) {
                                    Text(
                                        text = if (canAffordDef) "REINFORCE DEF (55/25 [PH])" else "REINFORCE (NEED 55/25)",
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
                            modifier = Modifier.size(13.dp),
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
