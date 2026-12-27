package com.example.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Construction
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.Filter1
import androidx.compose.material.icons.filled.Filter2
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.PanTool
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.RocketLaunch
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.outlined.CenterFocusWeak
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.game.GameUiState
import com.example.game.ViewLayer
import com.example.game.render.BattlefieldCanvas
import com.example.game.render.TacticalMinimap
import com.example.game.sim.BuildInfo
import com.example.game.sim.BuildingType
import com.example.game.sim.Faction
import com.example.game.sim.FloodStage
import com.example.game.sim.GamePhase
import com.example.game.sim.InfestationThird
import com.example.game.sim.InteractionMode
import com.example.game.sim.LocationBiome
import com.example.game.sim.LocationOwner
import com.example.game.sim.PlaceholderTuning
import com.example.game.sim.ProducibleUnitSpec
import com.example.game.sim.StaffPriority
import com.example.ui.theme.AlertAmber
import com.example.ui.theme.AlertRed
import com.example.ui.theme.FloodToxic
import com.example.ui.theme.HudScrim
import com.example.ui.theme.HudScrimStrong
import com.example.ui.theme.MetalBorder
import com.example.ui.theme.PanelDark
import com.example.ui.theme.PassiveBlue
import com.example.ui.theme.UnscOliveBright
import com.example.ui.theme.VoidSlate

@Composable
fun GameHudScreen(
    state: GameUiState,
    onBackToMenu: () -> Unit,
    onBackClick: () -> Unit = onBackToMenu,
    onConfirmReturnToMenu: () -> Unit = onBackToMenu,
    onCancelReturnToMenu: () -> Unit = {},
    onRequestRetry: () -> Unit = {},
    onConfirmRetry: () -> Unit = {},
    onCancelRetry: () -> Unit = {},
    onOpenSettings: () -> Unit = {},
    onTogglePause: () -> Unit,
    onSaveGame: () -> Unit = {},
    onCycleSpeed: () -> Unit,
    onToggleBoxSelect: () -> Unit,
    onToggleBuildMenu: () -> Unit,
    onSelectBuildingToBuild: (BuildingType) -> Unit,
    onMoveGhostWorld: (Float, Float) -> Unit,
    onConfirmBuildGhost: () -> Unit,
    onCancelBuildGhost: () -> Unit,
    onQueueUnit: (Int, ProducibleUnitSpec) -> Unit,
    onCancelQueueItem: (Int, Int) -> Unit,
    onStartSetRally: (Int) -> Unit,
    onAutoStaff: () -> Unit,
    onStaffPlus: (Int) -> Unit = {},
    onStaffMinus: (Int, Boolean) -> Unit = { _, _ -> },
    onStaffPriority: (Int, StaffPriority) -> Unit = { _, _ -> },
    onDemolishBuilding: (Int) -> Unit = {},
    onToggleWrapGrid: () -> Unit,
    onToggleEventLog: () -> Unit,
    onToggleObjectiveCard: () -> Unit = {},
    onToggleMinimap: () -> Unit = {},
    onToggleSpaceDestPanel: () -> Unit = {},
    onCloseSpaceDestPanel: () -> Unit = {},
    onTapWorld: (Float, Float) -> Unit,
    onTapSpaceWorld: (Float, Float) -> Unit = { _, _ -> },
    onTapSpaceScreen: ((Float, Float, Float, Float, Float) -> Unit)? = null,
    onBoxSelectWorld: (Float, Float, Float, Float) -> Unit,
    onBoxSelectSpace: (Float, Float, Float, Float) -> Unit = { _, _, _, _ -> },
    onPanWorld: (Float, Float) -> Unit,
    onPanSpace: (Float, Float) -> Unit = { _, _ -> },
    onPinchPanSpace: ((Float, Float, Float, Float, Float, Float, Float) -> Unit)? = null,
    onViewportSizeChanged: (Float, Float) -> Unit = { _, _ -> },
    onZoom: (Float) -> Unit,
    onZoomIn: () -> Unit,
    onZoomOut: () -> Unit,
    onJumpHq: () -> Unit,
    onJumpColony: () -> Unit,
    onJumpNest: () -> Unit,
    onJumpToWorld: (Float, Float) -> Unit,
    onResetZoom: () -> Unit,
    onSelectArmy: () -> Unit,
    onSelectSpaceFleet: () -> Unit = {},
    onSelectCivs: () -> Unit,
    onSelectGroup: (Int) -> Unit = {},
    onAssignGroup: (Int) -> Unit = {},
    onClearSelection: () -> Unit = {},
    onOrderClaimOrDock: () -> Unit,
    onOrderAttack: () -> Unit,
    onOrderHold: () -> Unit,
    onTogglePatrol: () -> Unit = {},
    onOrderEscort: () -> Unit = {},
    onToggleOrbitalSupport: () -> Unit = {},
    onCancelOrbitalSupport: () -> Unit = {},
    onOrderEmbark: () -> Unit = {},
    onUnloadTransport: () -> Unit = {},
    onLiftTransportToOrbit: () -> Unit = {},
    onLandTransport: () -> Unit = {},
    onToggleAirDock: () -> Unit = {},
    onDismissCrashNotice: () -> Unit = {},
    onToggleSpaceView: () -> Unit,
    onSelectSpaceLocation: (String) -> Unit,
    onStartSetSpaceRally: () -> Unit = {},
    onTravelOrLand: (String) -> Unit,
    onFleetStrike: (String) -> Unit,
    onSendConvoy: (String) -> Unit,
    onReinforceDefense: (String) -> Unit = {},
    onRollCargo: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val snap = state.snapshot
    val inSpace = state.viewLayer == ViewLayer.SPACE
    val activeMode = if (inSpace) state.spaceMode else state.mode
    val hasUnitOrShipSelection = if (inSpace) snap.spaceState.selectedSpaceCount > 0 else snap.selectedMovableCount > 0
    val infColor = when {
        !snap.floodDiscovered -> UnscOliveBright
        snap.effectiveFloodStage == FloodStage.FERAL -> UnscOliveBright
        snap.effectiveFloodStage == FloodStage.HIVE -> AlertAmber
        else -> AlertRed
    }
    var showInfestationHelp by remember { mutableStateOf(false) }

    Box(modifier = modifier.fillMaxSize().background(VoidSlate)) {
        // --- Layer 0: Full-bleed Planet Box Arena OR Wrapped 4-World Space Map ---
        if (!inSpace) {
            BattlefieldCanvas(
                snapshot = snap,
                camera = state.camera,
                mode = state.mode,
                buildGhost = state.buildGhost,
                showWrapGrid = state.developerModeEnabled && state.showWrapGrid,
                onTapWorld = onTapWorld,
                onMoveGhostWorld = onMoveGhostWorld,
                onBoxSelectWorld = onBoxSelectWorld,
                onPanWorld = onPanWorld,
                onZoom = onZoom,
                onViewportSizeChanged = onViewportSizeChanged,
                orbitalPreviewWorld = state.orbitalPreviewWorld,
                modifier = Modifier.fillMaxSize().testTag("battlefield_canvas"),
            )
        } else {
            SpaceOverlayHud(
                space = snap.spaceState,
                spaceCameraX = state.spaceCameraX,
                spaceCameraY = state.spaceCameraY,
                spaceZoom = state.spaceZoom,
                simTimeSec = snap.simTimeSec,
                supply = snap.supply,
                credits = snap.credits,
                mode = state.spaceMode,
                isInteractionAllowed = snap.phase == GamePhase.PLAYING,
                showInfoCard = state.showSpaceInfoCard,
                showDestPanel = state.showSpaceDestPanel,
                showEventLog = state.showEventLog,
                onToggleInfoCard = onToggleObjectiveCard,
                onToggleDestPanel = onToggleSpaceDestPanel,
                onCloseDestPanel = onCloseSpaceDestPanel,
                onSelectLocation = onSelectSpaceLocation,
                onTapSpaceWorld = onTapSpaceWorld,
                onTapSpaceScreen = onTapSpaceScreen,
                onBoxSelectSpace = onBoxSelectSpace,
                onPanSpace = onPanSpace,
                onPinchPanSpace = onPinchPanSpace,
                onTravelOrLand = onTravelOrLand,
                onFleetStrike = onFleetStrike,
                onSendConvoy = onSendConvoy,
                onReinforceDefense = onReinforceDefense,
                onStartSetRally = onStartSetSpaceRally,
                onRollCargo = onRollCargo,
                onOpenInfestationHelp = { showInfestationHelp = true },
                modifier = Modifier.fillMaxSize(),
            )
        }

        // --- Shared Slim Top Resource & Infestation Bar (Planet + Space identical!) ---
        Surface(
            color = HudScrim,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .border(0.75.dp, MetalBorder),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .displayCutoutPadding()
                    .heightIn(min = 50.dp)
                    .padding(horizontal = 6.dp, vertical = 1.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f).padding(end = 6.dp),
                ) {
                    IconButton(onClick = onBackClick, modifier = Modifier.testTag("hud_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.cd_back), tint = MaterialTheme.colorScheme.onSurface)
                    }

                    Column(modifier = Modifier.padding(end = 10.dp)) {
                        Text(
                            text = "Void Hunger",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            softWrap = false,
                        )
                        Text(
                            text = BuildInfo.displayVersion,
                            style = MaterialTheme.typography.labelSmall,
                            color = UnscOliveBright,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }

                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        LogisticsPill("SUP", "${snap.supply}", AlertAmber, a11yLabel = "Supply ${snap.supply}, builds structures and basic units")
                        LogisticsPill("CR*", "${snap.credits}", AlertAmber, a11yLabel = "Credits placeholder ${snap.credits}, elites and headquarters only")
                        LogisticsPill(
                            "L.PWR",
                            "${snap.powerUsed}/${snap.powerProduced}",
                            if (snap.powerUsed <= snap.powerProduced) PassiveBlue else AlertRed,
                            a11yLabel = "Local ${snap.activeSectorName} power cap used ${snap.powerUsed} of ${snap.powerProduced}",
                        )
                        LogisticsPill(
                            "CIV",
                            "${snap.unscCivilians}/${snap.civilianCap} • ${snap.unscIdleCivilians} idle • ${snap.unscAssignedCivilians} work",
                            UnscOliveBright,
                            a11yLabel = "Galaxy civilians ${snap.unscCivilians} of ${snap.civilianCap}, ${snap.unscIdleCivilians} idle, ${snap.unscAssignedCivilians} working, spawn every ${snap.civSpawnIntervalSec.toInt()} seconds placeholder",
                        )
                        LogisticsPill(
                            "SPN*",
                            "${snap.civSpawnIntervalSec.toInt()}s",
                            PassiveBlue,
                            a11yLabel = "Civilian spawn interval ${snap.civSpawnIntervalSec.toInt()} seconds placeholder, 45 minus 3 per Habitat minimum 20",
                        )
                        LogisticsPill(
                            "GLB",
                            if (snap.floodDiscovered) "${snap.globalInfestationPercent}%" else "?%",
                            infColor,
                            onClick = { showInfestationHelp = true },
                            a11yLabel = if (snap.floodDiscovered) {
                                "Global infestation ${snap.globalInfestationPercent} percent, stage ${snap.effectiveFloodStage.label}. Tap to explain."
                            } else {
                                "Global infestation unscanned. Tap to explain."
                            },
                            testTag = "hud_global_inf_pill",
                        )
                        LogisticsPill(
                            "LOC",
                            "${snap.infestationPercent}%",
                            if (snap.infestationPercent > 0) FloodToxic else UnscOliveBright,
                            onClick = { showInfestationHelp = true },
                            a11yLabel = "Local ${snap.activeSectorName} infestation ${snap.infestationPercent} percent. Tap to explain.",
                            testTag = "hud_local_inf_pill",
                        )
                        LogisticsPill(
                            if (inSpace) "FLEET" else "ARMY",
                            if (inSpace) "${snap.spaceState.playerSpaceVehicles}" else "${snap.unscArmyCount}",
                            UnscOliveBright,
                            a11yLabel = if (inSpace) "Fleet ships ${snap.spaceState.playerSpaceVehicles}" else "Army units ${snap.unscArmyCount}",
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    DockActionChip(
                        label = "LOG",
                        icon = Icons.Filled.List,
                        selected = state.showEventLog,
                        onClick = onToggleEventLog,
                        testTag = "hud_events_button",
                    )
                    DockActionChip(
                        label = if (inSpace) "PLANET" else "SPACE",
                        icon = if (inSpace) Icons.Filled.Public else Icons.Filled.RocketLaunch,
                        selected = inSpace,
                        onClick = onToggleSpaceView,
                        testTag = "hud_space_toggle",
                    )
                    IconButton(onClick = onOpenSettings, modifier = Modifier.testTag("hud_settings_button")) {
                        Icon(
                            Icons.Filled.Settings,
                            contentDescription = stringResource(R.string.cd_open_settings),
                            tint = if (state.developerModeEnabled) AlertAmber else MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    IconButton(onClick = onTogglePause, modifier = Modifier.testTag("hud_pause_button")) {
                        Icon(
                            if (snap.phase == GamePhase.PAUSED) Icons.Filled.PlayArrow else Icons.Filled.Pause,
                            contentDescription = stringResource(R.string.cd_toggle_pause),
                            tint = if (snap.phase == GamePhase.PAUSED) AlertAmber else MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
        }

        // --- Floating Order Feedback Toast (bounded so it never covers corner panels) ---
        AnimatedVisibility(
            visible = state.orderToast != null,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .displayCutoutPadding()
                .padding(top = if (!inSpace && state.mode == InteractionMode.ORBITAL_SUPPORT) 114.dp else 60.dp),
        ) {
            Surface(
                color = HudScrimStrong,
                shape = MaterialTheme.shapes.small,
                modifier = Modifier
                    .widthIn(max = 310.dp)
                    .border(1.dp, UnscOliveBright.copy(alpha = 0.7f), MaterialTheme.shapes.small),
            ) {
                Text(
                    text = state.orderToast.orEmpty(),
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = UnscOliveBright,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                )
            }
        }

        // --- Bug 44: Dedicated Orbital Salvo Targeting Banner (distinct from Embark!) ---
        AnimatedVisibility(
            visible = !inSpace && state.mode == InteractionMode.ORBITAL_SUPPORT,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .displayCutoutPadding()
                .padding(top = 58.dp),
        ) {
            val secLeft = kotlin.math.ceil(state.orbitalTargetingRemainingSec).toInt().coerceAtLeast(1)
            Surface(
                color = Color(0xEE0E1A22),
                shape = MaterialTheme.shapes.small,
                modifier = Modifier
                    .border(1.5.dp, PassiveBlue, MaterialTheme.shapes.small)
                    .testTag("orbital_targeting_banner"),
            ) {
                Row(
                    modifier = Modifier.padding(start = 12.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(Icons.Filled.RocketLaunch, contentDescription = null, tint = PassiveBlue, modifier = Modifier.size(18.dp))
                    Column {
                        Text(
                            text = "ORBITAL SALVO · ${secLeft}s [PH]",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = PassiveBlue,
                            maxLines = 1,
                        )
                        Text(
                            text = "Tap inside arena to fire · Radius ${snap.orbitalBlastRadius.toInt()}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                        )
                    }
                    OutlinedButton(
                        onClick = onCancelOrbitalSupport,
                        modifier = Modifier.height(48.dp).testTag("orbital_cancel_button"),
                    ) {
                        Text("Cancel", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold))
                    }
                }
            }
        }

        // --- Bug 44: Crash Guard Recovery Banner ---
        AnimatedVisibility(
            visible = state.crashRecoveryNotice != null,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .displayCutoutPadding()
                .padding(top = 112.dp),
        ) {
            Surface(
                color = Color(0xEE2B1614),
                shape = MaterialTheme.shapes.small,
                modifier = Modifier
                    .border(1.5.dp, AlertRed, MaterialTheme.shapes.small)
                    .testTag("crash_recovery_banner"),
            ) {
                Row(
                    modifier = Modifier.padding(start = 12.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(Icons.Filled.Warning, contentDescription = null, tint = AlertRed, modifier = Modifier.size(18.dp))
                    Text(
                        text = state.crashRecoveryNotice.orEmpty(),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                    )
                    OutlinedButton(onClick = onDismissCrashNotice, modifier = Modifier.height(48.dp)) {
                        Text("OK", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }

        // --- Planet Collapsible Corner Overlays (Objective & Minimap) ---
        if (!inSpace) {
            if (!state.showEventLog) {
                Column(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .displayCutoutPadding()
                        .padding(top = 60.dp, start = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    FilterChip(
                        selected = state.showObjectiveCard,
                        onClick = onToggleObjectiveCard,
                        label = {
                            val biomeSuffix = if (snap.activeBiome == LocationBiome.FROZEN || snap.activeBiome == LocationBiome.DESERT) " · [PH BIOME]" else ""
                            Text(
                                text = if (snap.floodDiscovered) {
                                    "${snap.activeSectorName} · ${snap.effectiveFloodStage.label}$biomeSuffix"
                                } else {
                                    "${snap.activeSectorName} · Scout$biomeSuffix"
                                },
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = if (snap.floodDiscovered && snap.objectiveAlert != null) AlertAmber else UnscOliveBright,
                                maxLines = 1,
                            )
                        },
                        leadingIcon = {
                            Icon(
                                if (state.showObjectiveCard) Icons.Filled.Check else Icons.Filled.Flag,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                        },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .semantics { stateDescription = if (state.showObjectiveCard) "Expanded" else "Collapsed" }
                            .testTag("hud_objective_toggle"),
                    )

                    AnimatedVisibility(visible = state.showObjectiveCard) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Surface(
                                color = HudScrimStrong,
                                shape = MaterialTheme.shapes.small,
                                modifier = Modifier
                                    .widthIn(min = 188.dp, max = 235.dp)
                                    .border(1.dp, MetalBorder, MaterialTheme.shapes.small),
                            ) {
                                Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    val activeWorld = snap.spaceState.locations.firstOrNull { it.id == snap.spaceState.activeLocationId }
                                    val onFloodHeldOrRingThreat = snap.floodDiscovered && (
                                        activeWorld?.owner == LocationOwner.FLOOD_HELD ||
                                            (snap.activeBiome == LocationBiome.RING && (snap.floodNests > 0 || snap.floodBodies > 0))
                                        )
                                    val pacingObjective = when {
                                        !snap.floodDiscovered ->
                                            "Build base, protect civilians, scout space."
                                        snap.spaceState.actors.any { it.alive && it.faction == Faction.FLOOD && it.detectedByPlayer && !it.isPersistentShip } ->
                                            "Intercept incoming pods & defend city."
                                        onFloodHeldOrRingThreat ->
                                            "Scout, defend fleet, and attack Hunger nests & bodies."
                                        snap.floodNests > 0 && snap.playerBuildings < 4 ->
                                            "Build base, claim colony & staff Mines."
                                        snap.floodNests > 0 && snap.unscArmyCount < 6 ->
                                            "Train army (6+) & prep turrets."
                                        snap.floodNests > 0 ->
                                            "Defend city & assault Nest."
                                        snap.totalGlobalFloodNests > 0 ->
                                            "Switch to SPACE — intercept pods / assault The Hunger Ring."
                                        else -> "Clear all Hunger bodies & nests."
                                    }
                                    Text(
                                        text = pacingObjective,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 2,
                                    )
                                    if (snap.floodDiscovered) {
                                        LinearProgressIndicator(
                                            progress = { (snap.floodMass.toFloat() / snap.waveMassThreshold.coerceAtLeast(1)).coerceIn(0f, 1f) },
                                            modifier = Modifier.fillMaxWidth().height(4.dp),
                                            color = AlertAmber,
                                            trackColor = Color(0xFF283326),
                                        )
                                        Text(
                                            text = "Mass ${snap.floodMass}/${snap.waveMassThreshold} · W${snap.wavesLaunched} (events only)",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = AlertAmber,
                                            maxLines = 1,
                                        )
                                    } else {
                                        Text(
                                            text = "Telemetry: No local threat detected",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                        )
                                    }
                                    Text(
                                        text = "Local ${snap.activeSectorName}: ${snap.infestationPercent}%",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (snap.infestationPercent > 0) FloodToxic else MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                    )
                                }
                            }
                            InfestationThirdsMeter(
                                percent = snap.globalInfestationPercent,
                                third = snap.infestationThird,
                                stage = snap.effectiveFloodStage,
                                floodDiscovered = snap.floodDiscovered,
                                onClick = { showInfestationHelp = true },
                                modifier = Modifier.widthIn(min = 188.dp, max = 235.dp),
                            )
                        }
                    }

                    if (snap.phase == GamePhase.PLAYING && (snap.unscArmyCount == 0 || snap.unscCivilians == 0)) {
                        Surface(
                            color = AlertAmber.copy(alpha = 0.94f),
                            shape = MaterialTheme.shapes.small,
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(Icons.Filled.Warning, contentDescription = null, tint = VoidSlate, modifier = Modifier.width(14.dp).height(14.dp))
                                Text(
                                    text = snap.defeatCheckNote,
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = VoidSlate,
                                )
                            }
                        }
                    }
                }
            }

            // Top-Right: Collapsible Minimap + Zoom Stack
            Column(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .displayCutoutPadding()
                    .padding(top = 60.dp, end = 8.dp),
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                FilterChip(
                    selected = state.showMinimap,
                    onClick = onToggleMinimap,
                    label = { Text("MAP", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), maxLines = 1) },
                    leadingIcon = {
                        Icon(
                            if (state.showMinimap) Icons.Filled.Check else Icons.Filled.Map,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                    },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .semantics { stateDescription = if (state.showMinimap) "Expanded" else "Collapsed" }
                        .testTag("hud_minimap_toggle"),
                )

                AnimatedVisibility(visible = state.showMinimap) {
                    Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        TacticalMinimap(
                            snapshot = snap,
                            camera = state.camera,
                            onJumpToWorld = onJumpToWorld,
                            modifier = Modifier.testTag("tactical_minimap"),
                        )
                        Row(
                            modifier = Modifier
                                .background(HudScrim, MaterialTheme.shapes.small)
                                .border(1.dp, MetalBorder, MaterialTheme.shapes.small),
                        ) {
                            IconButton(onClick = onJumpHq, modifier = Modifier.testTag("cmd_jump_hq")) {
                                Icon(Icons.Filled.Home, contentDescription = "Jump to Player HQ", tint = UnscOliveBright)
                            }
                            IconButton(onClick = onJumpColony, modifier = Modifier.testTag("cmd_jump_colony")) {
                                Icon(Icons.Filled.Public, contentDescription = "Jump to Passive Colony", tint = PassiveBlue)
                            }
                            IconButton(onClick = onJumpNest, modifier = Modifier.testTag("cmd_jump_nest")) {
                                Icon(Icons.Filled.MyLocation, contentDescription = "Jump to Hunger Nest", tint = FloodToxic)
                            }
                        }
                    }
                }

                Column(
                    modifier = Modifier
                        .background(HudScrim, MaterialTheme.shapes.small)
                        .border(1.dp, MetalBorder, MaterialTheme.shapes.small)
                        .padding(horizontal = 2.dp, vertical = 2.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    IconButton(onClick = onZoomIn, modifier = Modifier.testTag("cmd_zoom_in")) {
                        Icon(Icons.Filled.Add, contentDescription = "Zoom In", tint = MaterialTheme.colorScheme.onSurface)
                    }
                    Text(
                        text = "${String.format("%.2f", state.camera.zoom)}x",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = UnscOliveBright,
                    )
                    IconButton(onClick = onZoomOut, modifier = Modifier.testTag("cmd_zoom_out")) {
                        Icon(Icons.Filled.Remove, contentDescription = "Zoom Out", tint = MaterialTheme.colorScheme.onSurface)
                    }
                    IconButton(onClick = onResetZoom, modifier = Modifier.testTag("cmd_reset_zoom_side")) {
                        Icon(Icons.Outlined.CenterFocusWeak, contentDescription = stringResource(R.string.cd_reset_zoom), tint = UnscOliveBright)
                    }
                }
            }
        } else {
            // Space Zoom In / Zoom Out / Reset stack (48dp targets, clear of top-right planet panel)
            Column(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .displayCutoutPadding()
                    .padding(end = 8.dp, top = 48.dp)
                    .background(HudScrim, MaterialTheme.shapes.small)
                    .border(1.dp, MetalBorder, MaterialTheme.shapes.small)
                    .padding(horizontal = 2.dp, vertical = 2.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                IconButton(onClick = onZoomIn, modifier = Modifier.testTag("cmd_zoom_in")) {
                    Icon(Icons.Filled.Add, contentDescription = "Zoom In Space", tint = MaterialTheme.colorScheme.onSurface)
                }
                Text(
                    text = "${String.format("%.2f", state.spaceZoom)}x",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = UnscOliveBright,
                )
                IconButton(onClick = onZoomOut, modifier = Modifier.testTag("cmd_zoom_out")) {
                    Icon(Icons.Filled.Remove, contentDescription = "Zoom Out Space", tint = MaterialTheme.colorScheme.onSurface)
                }
                IconButton(onClick = onResetZoom, modifier = Modifier.testTag("cmd_reset_zoom_side")) {
                    Icon(Icons.Outlined.CenterFocusWeak, contentDescription = stringResource(R.string.cd_reset_zoom), tint = UnscOliveBright)
                }
            }
        }

        // --- UNIFIED BATTLEFIELD-FIRST BOTTOM DOCK (Shared Planet + Space!) ---
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            if (!inSpace && state.buildGhost != null && state.mode == InteractionMode.BUILD_GHOST) {
                Box(
                    modifier = Modifier.fillMaxWidth().displayCutoutPadding(),
                    contentAlignment = Alignment.Center,
                ) {
                    BuildGhostBar(
                        ghost = state.buildGhost,
                        onConfirm = onConfirmBuildGhost,
                        onCancel = onCancelBuildGhost,
                    )
                }
            } else {
                // Bug 44: Dedicated Pelican/Transport cargo & Orbit panel when a transport is selected
                if (!inSpace && snap.selectedTransport != null && !state.showBuildMenu) {
                    SelectedTransportPanel(
                        info = snap.selectedTransport,
                        onToggleDock = onToggleAirDock,
                        onLiftToOrbit = onLiftTransportToOrbit,
                        onUnloadCargo = onUnloadTransport,
                        modifier = Modifier.displayCutoutPadding().padding(start = 8.dp),
                    )
                }

                // Building panel on Planet when building is selected
                if (!inSpace && snap.selectedBuilding != null && !state.showBuildMenu) {
                    SelectedBuildingPanel(
                        info = snap.selectedBuilding,
                        supply = snap.supply,
                        credits = snap.credits,
                        isSettingRally = state.mode == InteractionMode.SET_RALLY,
                        onQueueUnit = onQueueUnit,
                        onCancelQueueItem = onCancelQueueItem,
                        onSetRallyClick = onStartSetRally,
                        onAutoStaff = onAutoStaff,
                        idleCivs = snap.unscIdleCivilians,
                        assignedCivs = snap.unscAssignedCivilians,
                        onStaffPlus = onStaffPlus,
                        onStaffMinus = onStaffMinus,
                        onStaffPriority = onStaffPriority,
                        onDemolishBuilding = onDemolishBuilding,
                        modifier = Modifier.displayCutoutPadding().padding(start = 8.dp),
                    )
                }

                // Collapsible Build Drawer (Planet only)
                if (!inSpace) {
                    AnimatedVisibility(
                        visible = state.showBuildMenu,
                        modifier = Modifier.displayCutoutPadding().padding(horizontal = 8.dp),
                    ) {
                        BuildMenuStrip(
                            supply = snap.supply,
                            credits = snap.credits,
                            nextHabitatCapBonus = snap.nextHabitatCapBonus,
                            onSelectBuilding = onSelectBuildingToBuild,
                            onClose = onToggleBuildMenu,
                        )
                    }
                }

                // CONTEXTUAL COMMAND STRIP: Visible ONLY when units or ships are selected! (BUG 43 + BUG 19)
                AnimatedVisibility(visible = hasUnitOrShipSelection && !state.showBuildMenu) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(HudScrimStrong)
                            .border(0.75.dp, UnscOliveBright.copy(alpha = 0.55f))
                            .displayCutoutPadding()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 8.dp, vertical = 2.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        val summary = if (inSpace) snap.spaceState.selectedSpaceSummary else snap.selectedSummary
                        if (summary != null) {
                            Text(
                                text = summary,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = UnscOliveBright,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(end = 4.dp),
                            )
                        }
                        val spaceState = snap.spaceState
                        val canIssueSpaceOrder = !inSpace || spaceState.selectedSpaceHasUnlockedShip
                        DockActionChip(
                            label = when {
                                inSpace && !canIssueSpaceOrder -> "Attack (Locked)"
                                inSpace && !spaceState.hasSpaceHostileTarget -> "Attack (None)"
                                else -> "Attack"
                            },
                            icon = Icons.Filled.BugReport,
                            selected = false,
                            enabled = !inSpace || (canIssueSpaceOrder && spaceState.hasSpaceHostileTarget),
                            onClick = onOrderAttack,
                            testTag = "cmd_attack",
                        )
                        DockActionChip(
                            label = if (inSpace && !canIssueSpaceOrder) "Hold (Locked)" else "Hold",
                            icon = Icons.Filled.PanTool,
                            selected = false,
                            enabled = canIssueSpaceOrder,
                            onClick = onOrderHold,
                            testTag = "cmd_hold",
                        )
                        DockActionChip(
                            label = if (inSpace && !canIssueSpaceOrder) "Patrol (Locked)" else "Patrol",
                            icon = Icons.Filled.Explore,
                            selected = activeMode == InteractionMode.PATROL,
                            enabled = canIssueSpaceOrder,
                            onClick = onTogglePatrol,
                            testTag = "cmd_patrol",
                        )
                        DockActionChip(
                            label = when {
                                inSpace && !canIssueSpaceOrder -> "Escort (Locked)"
                                inSpace && !spaceState.hasOtherFriendlyShipToEscort -> "Escort (Solo)"
                                else -> "Escort"
                            },
                            icon = Icons.Filled.Shield,
                            selected = false,
                            enabled = !inSpace || (canIssueSpaceOrder && spaceState.hasOtherFriendlyShipToEscort),
                            onClick = onOrderEscort,
                            testTag = "cmd_escort",
                        )
                        DockActionChip(
                            label = if (inSpace) (if (!canIssueSpaceOrder) "Dock (Locked)" else "Dock") else "Claim",
                            icon = Icons.Filled.Flag,
                            selected = false,
                            enabled = canIssueSpaceOrder,
                            onClick = onOrderClaimOrDock,
                            testTag = "cmd_claim_or_dock",
                        )
                        // Bug 44: Separate Embark order on Planet (distinct from Orbital Salvo!)
                        if (!inSpace && snap.hasPlanetTransport && snap.selectedTransport == null) {
                            DockActionChip(
                                label = "Embark",
                                icon = Icons.Filled.LocalShipping,
                                selected = false,
                                onClick = onOrderEmbark,
                                testTag = "cmd_embark",
                            )
                        }
                        // Build 1.0.27: Space Land appears when ANY selected ship is an eligible transport;
                        // disabled with short reason when out of physical orbit range; hidden when only escorts selected.
                        if (inSpace && spaceState.selectedSpaceEligibleTransportCount > 0) {
                            val landLabel = when {
                                !spaceState.selectedSpaceCanLand -> "Land (Far)"
                                spaceState.selectedSpaceCargoCount > 0 -> "Land (${spaceState.selectedSpaceCargoCount})"
                                else -> "Land"
                            }
                            DockActionChip(
                                label = landLabel,
                                icon = Icons.Filled.Public,
                                selected = false,
                                enabled = spaceState.selectedSpaceCanLand,
                                onClick = onLandTransport,
                                testTag = "space_land_transport_button",
                            )
                        }
                        DockActionChip(label = "+G1", icon = Icons.Filled.Filter1, selected = false, onClick = { onAssignGroup(1) }, testTag = "cmd_assign_g1")
                        DockActionChip(label = "+G2", icon = Icons.Filled.Filter2, selected = false, onClick = { onAssignGroup(2) }, testTag = "cmd_assign_g2")
                        DockActionChip(label = "Clear", icon = Icons.Filled.Close, selected = false, onClick = onClearSelection, testTag = "cmd_clear_selection")
                    }
                }

                // Slim Single-Row Primary Dock (Planet & Space share identical 48dp labeled icon rhythm — BUG 19!)
                Surface(
                    color = HudScrim,
                    modifier = Modifier.fillMaxWidth().border(0.75.dp, MetalBorder),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .displayCutoutPadding()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        if (!inSpace) {
                            DockActionChip(
                                label = "BUILD",
                                icon = Icons.Filled.Construction,
                                selected = state.showBuildMenu || state.mode == InteractionMode.BUILD_GHOST,
                                onClick = onToggleBuildMenu,
                                testTag = "cmd_build_menu",
                            )
                        } else {
                            DockActionChip(
                                label = "WORLDS",
                                icon = Icons.Filled.Public,
                                selected = state.showSpaceDestPanel,
                                onClick = onToggleSpaceDestPanel,
                                testTag = "cmd_space_worlds",
                            )
                        }
                        DockActionChip(
                            label = "Box",
                            icon = Icons.Filled.SelectAll,
                            selected = activeMode == InteractionMode.BOX_SELECT,
                            onClick = onToggleBoxSelect,
                            testTag = "cmd_box_select",
                        )
                        if (!inSpace) {
                            // Bug 44: Persistent Orbital Salvo button works with ANY or NO unit selected!
                            val orbLabel = when {
                                state.mode == InteractionMode.ORBITAL_SUPPORT -> "Cancel Orb"
                                !snap.hasSpaceFleet -> "No Fleet"
                                !snap.hasFleetAtActiveSector -> "Fleet Away"
                                snap.orbitalSupportReady -> "Orbital"
                                else -> "Orb ${kotlin.math.ceil(snap.orbitalSupportCooldownSec).toInt().coerceAtLeast(1)}s"
                            }
                            DockActionChip(
                                label = orbLabel,
                                icon = Icons.Filled.RocketLaunch,
                                selected = state.mode == InteractionMode.ORBITAL_SUPPORT,
                                onClick = onToggleOrbitalSupport,
                                testTag = "cmd_orbital_support",
                            )
                            DockActionChip(label = "Army (${snap.unscArmyCount})", icon = Icons.Filled.Shield, selected = false, onClick = onSelectArmy, testTag = "cmd_select_army")
                            DockActionChip(label = "Civs (${snap.unscIdleCivilians}i/${snap.unscCivilians})", icon = Icons.Filled.Groups, selected = false, onClick = onSelectCivs, testTag = "cmd_select_civs")
                            DockActionChip(label = "Staff", icon = Icons.Filled.Bolt, selected = false, onClick = onAutoStaff, testTag = "cmd_auto_staff")
                        } else {
                            DockActionChip(label = "Fleet (${snap.spaceState.playerSpaceVehicles})", icon = Icons.Filled.RocketLaunch, selected = false, onClick = onSelectSpaceFleet, testTag = "cmd_select_fleet")
                        }
                        val g1 = if (inSpace) snap.spaceState.group1Count else snap.group1Count
                        val g2 = if (inSpace) snap.spaceState.group2Count else snap.group2Count
                        DockActionChip(label = "G1 ($g1)", icon = Icons.Filled.Filter1, selected = false, onClick = { onSelectGroup(1) }, testTag = "cmd_group_1")
                        DockActionChip(label = "G2 ($g2)", icon = Icons.Filled.Filter2, selected = false, onClick = { onSelectGroup(2) }, testTag = "cmd_group_2")
                        if (state.developerModeEnabled && !inSpace) {
                            DockActionChip(label = "Grid", icon = Icons.Filled.GridOn, selected = state.showWrapGrid, onClick = onToggleWrapGrid, testTag = "cmd_toggle_grid")
                        }
                        DockActionChip(
                            label = "${state.speedMultiplier.toInt()}x",
                            icon = Icons.Filled.FastForward,
                            selected = state.speedMultiplier > 1.5f,
                            onClick = onCycleSpeed,
                            testTag = "cmd_speed",
                        )
                    }
                }
            }
        }

        // --- Developer-Only Debug Strip (strictly OFF by default — Bug 2 preserved) ---
        if (state.developerModeEnabled) {
            Surface(
                color = HudScrimStrong,
                shape = MaterialTheme.shapes.extraSmall,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .displayCutoutPadding()
                    .padding(bottom = if (hasUnitOrShipSelection) 108.dp else 56.dp, end = 8.dp)
                    .border(1.dp, AlertAmber.copy(alpha = 0.7f), MaterialTheme.shapes.extraSmall)
                    .testTag("dev_debug_overlay"),
            ) {
                val touchStr = state.lastTouchWorld?.let { "${it.first.toInt()},${it.second.toInt()}" } ?: "--"
                val cx = if (inSpace) state.spaceCameraX.toInt() else state.camera.x.toInt()
                val cy = if (inSpace) state.spaceCameraY.toInt() else state.camera.y.toInt()
                val tickMs = String.format("%.2f", snap.lastTickTimeMs)
                Text(
                    text = "DEV · S${snap.worldSeed} · E${snap.totalTrackedEntityCount} · ${tickMs}ms · cam $cx,$cy · tap $touchStr · ${state.currentFps}fps",
                    style = MaterialTheme.typography.labelSmall,
                    color = AlertAmber,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                )
            }
        }

        // --- Collapsible Event Log Drawer (BUG 16: closed by default; raw tags/timers Developer-only per Bug 2) ---
        AnimatedVisibility(
            visible = state.showEventLog,
            modifier = Modifier
                .align(Alignment.TopStart)
                .displayCutoutPadding()
                .padding(top = 60.dp, start = 8.dp),
        ) {
            Surface(
                color = HudScrimStrong,
                shape = MaterialTheme.shapes.small,
                modifier = Modifier
                    .widthIn(min = 235.dp, max = 330.dp)
                    .height(210.dp)
                    .border(1.dp, MetalBorder, MaterialTheme.shapes.small)
                    .testTag("event_log_drawer"),
            ) {
                Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "EVENT LOG",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = UnscOliveBright,
                            )
                            Text(
                                text = if (state.developerModeEnabled) "Diagnostic tags on · ${snap.simTimeSec.toInt()}s" else "Recent colony & fleet updates",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                            )
                        }
                        IconButton(onClick = onToggleEventLog, modifier = Modifier.testTag("event_log_close")) {
                            Icon(Icons.Filled.Close, contentDescription = "Close Event Log", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    if (snap.events.isEmpty()) {
                        Text(
                            text = "No events yet.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            items(snap.events, key = { it.id }) { ev ->
                                val tagColor = when {
                                    ev.isFlood -> FloodToxic
                                    ev.isAlert -> AlertAmber
                                    else -> PassiveBlue
                                }
                                Text(
                                    text = if (state.developerModeEnabled) "[${ev.tag}] ${ev.message}" else ev.message,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (ev.isAlert || ev.isFlood) tagColor else MaterialTheme.colorScheme.onSurface,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
        }

        // --- Pause Overlay (Build 1.0.25: consumes all touches so nothing leaks to canvas/HUD) ---
        if (snap.phase == GamePhase.PAUSED) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0x990B0E0C))
                    .testTag("pause_overlay"),
                contentAlignment = Alignment.Center,
            ) {
                Spacer(modifier = Modifier.fillMaxSize().consumeBackgroundTouches())
                Surface(
                    color = PanelDark,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.widthIn(min = 260.dp, max = 340.dp).border(1.dp, MetalBorder, MaterialTheme.shapes.medium),
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text("PAUSED · ${BuildInfo.uppercaseVersion}", style = MaterialTheme.typography.titleMedium, color = AlertAmber)
                        Text(
                            "No idle wave timer runs while paused or playing.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Button(
                            onClick = onTogglePause,
                            modifier = Modifier.fillMaxWidth().height(48.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = UnscOliveBright, contentColor = VoidSlate),
                        ) { Text(stringResource(R.string.action_resume)) }
                        OutlinedButton(
                            onClick = onSaveGame,
                            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("pause_save_game_button"),
                        ) { Text(stringResource(R.string.action_save_game)) }
                        OutlinedButton(
                            onClick = onOpenSettings,
                            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("pause_settings_button"),
                        ) { Text(stringResource(R.string.action_settings)) }
                        OutlinedButton(
                            onClick = onRequestRetry,
                            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("pause_retry_button"),
                        ) {
                            Text(stringResource(R.string.action_retry))
                        }
                        OutlinedButton(
                            onClick = onBackToMenu,
                            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("pause_menu_button"),
                        ) {
                            Text(stringResource(R.string.action_menu))
                        }
                    }
                }
            }
        }

        // --- Build 1.0.24: Confirm Exit to Menu (Unsaved Progress Warning) ---
        if (state.showExitConfirmDialog) {
            ConfirmActionDialog(
                title = "LEAVE MATCH?",
                message = "Unsaved progress will be lost if you return to the main menu.",
                confirmLabel = "EXIT",
                overlayTag = "exit_confirm_overlay",
                dialogTag = "exit_confirm_dialog",
                cancelTag = "exit_confirm_cancel_button",
                confirmTag = "exit_confirm_ok_button",
                onCancel = onCancelReturnToMenu,
                onConfirm = onConfirmReturnToMenu,
            )
        }

        // --- Build 1.0.25 (Item 2): Confirm Retry from Pause (same unsaved-progress warning as Menu) ---
        if (state.showRetryConfirmDialog) {
            ConfirmActionDialog(
                title = "RESTART MATCH?",
                message = "Unsaved progress will be lost if you restart this match.",
                confirmLabel = "RETRY",
                overlayTag = "retry_confirm_overlay",
                dialogTag = "retry_confirm_dialog",
                cancelTag = "retry_confirm_cancel_button",
                confirmTag = "retry_confirm_ok_button",
                onCancel = onCancelRetry,
                onConfirm = onConfirmRetry,
            )
        }

        // --- Victory / Defeat Overlay (Build 1.0.25: consumes all touches) ---
        if (snap.phase == GamePhase.VICTORY || snap.phase == GamePhase.DEFEAT) {
            val isWin = snap.phase == GamePhase.VICTORY
            val accent = if (isWin) UnscOliveBright else AlertRed
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xBB0A0D0B))
                    .testTag("end_state_overlay"),
                contentAlignment = Alignment.Center,
            ) {
                Spacer(modifier = Modifier.fillMaxSize().consumeBackgroundTouches())
                Surface(
                    color = PanelDark,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier
                        .padding(20.dp)
                        .widthIn(min = 290.dp, max = 420.dp)
                        .border(1.5.dp, accent, MaterialTheme.shapes.medium)
                        .testTag("end_state_dialog"),
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(if (isWin) "VICTORY" else "DEFEAT", style = MaterialTheme.typography.headlineSmall, color = accent)
                        Text(
                            if (isWin) "LOCKED WIN: ALL Hunger bodies AND nests/locations destroyed."
                            else "PROPOSED LOSE: No HQ/location or rebuild path left.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(VoidSlate, MaterialTheme.shapes.small)
                                .border(1.dp, MetalBorder, MaterialTheme.shapes.small)
                                .padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            EndStatRow("Global Hunger Bodies", "${snap.totalGlobalFloodBodies}", if (snap.totalGlobalFloodBodies == 0) UnscOliveBright else FloodToxic)
                            EndStatRow("Global Hunger Nests", "${snap.totalGlobalFloodNests}", if (snap.totalGlobalFloodNests == 0) UnscOliveBright else FloodToxic)
                            EndStatRow("Hunger Stage", snap.effectiveFloodStage.label, AlertAmber)
                            EndStatRow("Waves (Event Only)", "${snap.wavesLaunched}", AlertAmber)
                            EndStatRow("Infested Conversions", "${snap.infestedEntities}", FloodToxic)
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = onRetry,
                                modifier = Modifier.weight(1f).height(48.dp).testTag("end_retry_button"),
                                colors = ButtonDefaults.buttonColors(containerColor = UnscOliveBright, contentColor = VoidSlate),
                            ) { Text(stringResource(R.string.action_retry)) }
                            OutlinedButton(
                                onClick = onBackToMenu,
                                modifier = Modifier.weight(1f).height(48.dp).testTag("end_menu_button"),
                            ) { Text(stringResource(R.string.action_menu)) }
                        }
                    }
                }
            }
        }

        // --- 2-Second Ship Travel / Landing Fade Transition Overlay (LOCKED rule; Build 1.0.25 consumes all touches) ---
        if (state.transitionAlpha > 0.01f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = state.transitionAlpha.coerceIn(0f, 1f)))
                    .consumeBackgroundTouches()
                    .testTag("travel_transition_overlay"),
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = state.transitionTitle ?: "TRANSIT",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = UnscOliveBright.copy(alpha = state.transitionAlpha.coerceIn(0f, 1f)),
                    )
                    if (state.transitionSubtitle != null) {
                        Text(
                            text = state.transitionSubtitle,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = state.transitionAlpha.coerceIn(0f, 1f)),
                        )
                    }
                }
            }
        }
        // --- Infestation Metrics Breakdown Dialog (BUG 8) ---
        if (showInfestationHelp) {
            InfestationHelpDialog(
                snapshot = snap,
                onDismiss = { showInfestationHelp = false },
            )
        }
    }
}

const val DOCK_MIN_TOUCH_DP = 48

@Composable
private fun InfestationHelpDialog(
    snapshot: com.example.game.sim.SimSnapshot,
    onDismiss: () -> Unit,
) {
    val worldBreakdown = snapshot.spaceState.locations.joinToString(" · ") {
        val label = it.name.substringBefore(" ")
        if (it.floodDiscovered) "$label ${it.infestationPercent}%" else "$label ?%"
    }
    val selectedWorld = snapshot.spaceState.locations.firstOrNull { it.id == snapshot.spaceState.selectedLocationId }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xAA070A08))
            .clickable(onClickLabel = "Close infestation info", onClick = onDismiss)
            .consumeBackgroundTouches()
            .testTag("infestation_help_overlay"),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            color = PanelDark,
            shape = MaterialTheme.shapes.medium,
            modifier = Modifier
                .padding(horizontal = 24.dp, vertical = 16.dp)
                .widthIn(min = 290.dp, max = 460.dp)
                .border(1.5.dp, MetalBorder, MaterialTheme.shapes.medium)
                .clickable(enabled = false) {}
                .testTag("infestation_help_dialog"),
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Filled.Info, contentDescription = null, tint = UnscOliveBright)
                        Text(
                            text = "INFESTATION METRICS",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = UnscOliveBright,
                        )
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.testTag("infestation_help_close")) {
                        Icon(Icons.Filled.Close, contentDescription = "Close infestation info", tint = MaterialTheme.colorScheme.onSurface)
                    }
                }
                EndStatRow(
                    "Global % (4-world avg)",
                    if (snapshot.floodDiscovered) "${snapshot.globalInfestationPercent}%" else "?% (unscanned)",
                    UnscOliveBright,
                )
                Text(worldBreakdown, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                EndStatRow("Local % (${snapshot.activeSectorName})", "${snapshot.infestationPercent}%", if (snapshot.infestationPercent > 0) FloodToxic else PassiveBlue)
                if (selectedWorld != null && selectedWorld.id != snapshot.spaceState.activeLocationId) {
                    val selValue = if (selectedWorld.floodDiscovered) "${selectedWorld.infestationPercent}%" else "?% (Unscanned)"
                    val selColor = if (selectedWorld.floodDiscovered && selectedWorld.infestationPercent > 0) FloodToxic else MaterialTheme.colorScheme.onSurfaceVariant
                    EndStatRow("Selected World (${selectedWorld.name})", selValue, selColor)
                }
                if (snapshot.floodDiscovered) {
                    EndStatRow("Active Threat Stage", snapshot.effectiveFloodStage.label, AlertAmber)
                    EndStatRow("Hunger Mass (next wave)", "${snapshot.floodMass}/${snapshot.waveMassThreshold} (W${snapshot.wavesLaunched})", AlertAmber)
                    EndStatRow("Stage Third (Global %)", "${snapshot.infestationThird.label} (${snapshot.infestationThird.rangeLabel})", AlertAmber)
                } else {
                    EndStatRow("Active Threat Stage", "Unscanned", MaterialTheme.colorScheme.onSurfaceVariant)
                    EndStatRow("Hunger Mass (next wave)", "Masked (unscanned)", MaterialTheme.colorScheme.onSurfaceVariant)
                    EndStatRow("Stage Third (Global %)", "? (Unscanned)", MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Text(
                    text = "• Global % averages all 4 worlds.\n• Local % counts converted assets in the active sector only.\n• Hunger Mass grows ONLY from consumption & successful attacks — never from time.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Button(
                    onClick = onDismiss,
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("infestation_help_done"),
                    colors = ButtonDefaults.buttonColors(containerColor = UnscOliveBright, contentColor = VoidSlate),
                ) {
                    Text("GOT IT", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold))
                }
            }
        }
    }
}

@Composable
private fun DockActionChip(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String,
    enabled: Boolean = true,
) {
    FilterChip(
        selected = selected,
        enabled = enabled,
        onClick = onClick,
        label = {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                maxLines = 1,
                softWrap = false,
            )
        },
        leadingIcon = {
            Icon(
                imageVector = if (selected) Icons.Filled.Check else icon,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
            )
        },
        border = if (selected) {
            androidx.compose.material3.FilterChipDefaults.filterChipBorder(
                enabled = enabled,
                selected = true,
                selectedBorderColor = UnscOliveBright,
                selectedBorderWidth = 2.dp,
            )
        } else {
            androidx.compose.material3.FilterChipDefaults.filterChipBorder(
                enabled = enabled,
                selected = false,
            )
        },
        modifier = Modifier
            .heightIn(min = DOCK_MIN_TOUCH_DP.dp)
            .widthIn(min = 56.dp)
            .semantics {
                this.selected = selected
                stateDescription = if (selected) "Selected" else "Not selected"
            }
            .testTag(testTag),
    )
}

@Composable
private fun LogisticsPill(
    label: String,
    value: String,
    color: Color,
    onClick: (() -> Unit)? = null,
    a11yLabel: String = "$label $value",
    testTag: String? = null,
) {
    var mod: Modifier = Modifier.semantics(mergeDescendants = true) {
        contentDescription = a11yLabel
    }
    if (testTag != null) mod = mod.testTag(testTag)
    if (onClick != null) {
        mod = mod
            .heightIn(min = DOCK_MIN_TOUCH_DP.dp)
            .clickable(onClickLabel = "Explain infestation metrics", onClick = onClick)
            .padding(horizontal = 4.dp)
    }
    Column(
        modifier = mod,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, softWrap = false)
        Text(value, style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = color, maxLines = 1, softWrap = false)
    }
}

@Composable
private fun ConfirmActionDialog(
    title: String,
    message: String,
    confirmLabel: String,
    overlayTag: String,
    dialogTag: String,
    cancelTag: String,
    confirmTag: String,
    onCancel: () -> Unit,
    onConfirm: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xBB070A08))
            .testTag(overlayTag),
        contentAlignment = Alignment.Center,
    ) {
        Spacer(
            modifier = Modifier
                .fillMaxSize()
                .consumeBackgroundTouches(),
        )
        Surface(
            color = PanelDark,
            shape = MaterialTheme.shapes.medium,
            modifier = Modifier
                .padding(20.dp)
                .widthIn(min = 280.dp, max = 380.dp)
                .border(1.5.dp, AlertAmber, MaterialTheme.shapes.medium)
                .testTag(dialogTag),
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = AlertAmber,
                )
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButton(
                        onClick = onCancel,
                        modifier = Modifier.weight(1f).height(48.dp).testTag(cancelTag),
                    ) {
                        Text("CANCEL")
                    }
                    Button(
                        onClick = onConfirm,
                        modifier = Modifier.weight(1f).height(48.dp).testTag(confirmTag),
                        colors = ButtonDefaults.buttonColors(containerColor = AlertRed, contentColor = Color.White),
                    ) {
                        Text(confirmLabel)
                    }
                }
            }
        }
    }
}

@Composable
private fun EndStatRow(label: String, value: String, color: Color) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = color)
    }
}
