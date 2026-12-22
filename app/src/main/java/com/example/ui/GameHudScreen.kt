package com.example.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.padding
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
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Construction
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.MyLocation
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.game.GameUiState
import com.example.game.ViewLayer
import com.example.game.render.BattlefieldCanvas
import com.example.game.render.TacticalMinimap
import com.example.game.sim.BuildingType
import com.example.game.sim.GamePhase
import com.example.game.sim.InfestationThird
import com.example.game.sim.InteractionMode
import com.example.game.sim.PlaceholderTuning
import com.example.game.sim.ProducibleUnitSpec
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
    onOpenSettings: () -> Unit = {},
    onTogglePause: () -> Unit,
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
    onToggleWrapGrid: () -> Unit,
    onToggleEventLog: () -> Unit,
    onToggleObjectiveCard: () -> Unit = {},
    onToggleMinimap: () -> Unit = {},
    onToggleSpaceDestPanel: () -> Unit = {},
    onCloseSpaceDestPanel: () -> Unit = {},
    onTapWorld: (Float, Float) -> Unit,
    onTapSpaceWorld: (Float, Float) -> Unit = { _, _ -> },
    onBoxSelectWorld: (Float, Float, Float, Float) -> Unit,
    onBoxSelectSpace: (Float, Float, Float, Float) -> Unit = { _, _, _, _ -> },
    onPanWorld: (Float, Float) -> Unit,
    onPanSpace: (Float, Float) -> Unit = { _, _ -> },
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
    val infColor = when (snap.infestationThird) {
        InfestationThird.FERAL -> UnscOliveBright
        InfestationThird.HIVE_PODS -> AlertAmber
        InfestationThird.FLOOD_WORLD -> AlertRed
    }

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
                modifier = Modifier.fillMaxSize().testTag("battlefield_canvas"),
            )
        } else {
            SpaceOverlayHud(
                space = snap.spaceState,
                spaceCameraX = state.spaceCameraX,
                spaceCameraY = state.spaceCameraY,
                simTimeSec = snap.simTimeSec,
                mode = state.spaceMode,
                showInfoCard = state.showSpaceInfoCard,
                showDestPanel = state.showSpaceDestPanel,
                onToggleInfoCard = onToggleObjectiveCard,
                onToggleDestPanel = onToggleSpaceDestPanel,
                onCloseDestPanel = onCloseSpaceDestPanel,
                onSelectLocation = onSelectSpaceLocation,
                onTapSpaceWorld = onTapSpaceWorld,
                onBoxSelectSpace = onBoxSelectSpace,
                onPanSpace = onPanSpace,
                onTravelOrLand = onTravelOrLand,
                onFleetStrike = onFleetStrike,
                onSendConvoy = onSendConvoy,
                onReinforceDefense = onReinforceDefense,
                onStartSetRally = onStartSetSpaceRally,
                onRollCargo = onRollCargo,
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
                    .padding(horizontal = 4.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f),
                ) {
                    IconButton(onClick = onBackToMenu, modifier = Modifier.testTag("hud_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.cd_back), tint = MaterialTheme.colorScheme.onSurface)
                    }

                    Column(modifier = Modifier.padding(end = 8.dp)) {
                        Text(
                            text = "Flood Food",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                        )
                        Text(
                            text = PlaceholderTuning.BUILD_VERSION,
                            style = MaterialTheme.typography.labelSmall,
                            color = UnscOliveBright,
                            maxLines = 1,
                        )
                    }

                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        LogisticsPill("SUP", "${snap.supply}", AlertAmber)
                        LogisticsPill(
                            "PWR",
                            "${snap.powerUsed}/${snap.powerProduced}",
                            if (snap.powerUsed <= snap.powerProduced) PassiveBlue else AlertRed,
                        )
                        LogisticsPill("CIV", "${snap.unscCivilians}/${snap.civilianCap}", UnscOliveBright)
                        LogisticsPill("CR*", "${snap.credits}", AlertAmber)
                        LogisticsPill("INF", "${snap.globalInfestationPercent}%", infColor)
                        LogisticsPill(
                            if (inSpace) "FLEET" else "ARMY",
                            if (inSpace) "${snap.spaceState.playerSpaceVehicles}" else "${snap.unscArmyCount}",
                            UnscOliveBright,
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    FilterChip(
                        selected = inSpace,
                        onClick = onToggleSpaceView,
                        label = {
                            Text(
                                text = if (inSpace) "PLANET" else "SPACE",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = if (inSpace) Icons.Filled.Public else Icons.Filled.RocketLaunch,
                                contentDescription = null,
                                modifier = Modifier.width(15.dp).height(15.dp),
                            )
                        },
                        modifier = Modifier.testTag("hud_space_toggle"),
                    )
                    if (state.developerModeEnabled) {
                        IconButton(onClick = onToggleEventLog, modifier = Modifier.testTag("hud_events_button")) {
                            Icon(
                                Icons.Filled.List,
                                contentDescription = stringResource(R.string.cd_open_events),
                                tint = if (state.showEventLog) UnscOliveBright else MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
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

        // --- Floating Order Feedback Toast ---
        AnimatedVisibility(
            visible = state.orderToast != null,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .displayCutoutPadding()
                .padding(top = 56.dp),
        ) {
            Surface(
                color = HudScrimStrong,
                shape = MaterialTheme.shapes.small,
                modifier = Modifier.border(1.dp, UnscOliveBright.copy(alpha = 0.7f), MaterialTheme.shapes.small),
            ) {
                Text(
                    text = state.orderToast.orEmpty(),
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = UnscOliveBright,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                )
            }
        }

        // --- Planet Collapsible Corner Overlays (Objective & Minimap) ---
        if (!inSpace) {
            if (!(state.developerModeEnabled && state.showEventLog)) {
                Column(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .displayCutoutPadding()
                        .padding(top = 56.dp, start = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    FilterChip(
                        selected = state.showObjectiveCard,
                        onClick = onToggleObjectiveCard,
                        label = {
                            Text(
                                text = "${snap.activeSectorName} · ${snap.floodStage.label}",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = if (snap.objectiveAlert != null) AlertAmber else UnscOliveBright,
                            )
                        },
                        leadingIcon = {
                            Icon(Icons.Filled.Flag, contentDescription = null, modifier = Modifier.width(14.dp).height(14.dp))
                        },
                        modifier = Modifier.testTag("hud_objective_toggle"),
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
                                    val pacingObjective = when {
                                        snap.floodNests > 0 && snap.playerBuildings < 4 ->
                                            "Build base, claim colony & staff Mines."
                                        snap.floodNests > 0 && snap.unscArmyCount < 6 ->
                                            "Train army (6+) & prep turrets."
                                        snap.floodNests > 0 ->
                                            "Assault Nest & ready Airpad."
                                        snap.totalGlobalFloodNests > 0 ->
                                            "Switch to SPACE & purge Ring."
                                        else -> "Clear all Flood bodies & nests."
                                    }
                                    Text(
                                        text = pacingObjective,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 2,
                                    )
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
                                }
                            }
                            InfestationThirdsMeter(
                                percent = snap.globalInfestationPercent,
                                third = snap.infestationThird,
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
                    .padding(top = 56.dp, end = 8.dp),
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                FilterChip(
                    selected = state.showMinimap,
                    onClick = onToggleMinimap,
                    label = { Text("MAP", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold)) },
                    leadingIcon = { Icon(Icons.Filled.Map, contentDescription = null, modifier = Modifier.width(14.dp).height(14.dp)) },
                    modifier = Modifier.testTag("hud_minimap_toggle"),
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
                                Icon(Icons.Filled.MyLocation, contentDescription = "Jump to Flood Nest", tint = FloodToxic)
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
                            onSelectBuilding = onSelectBuildingToBuild,
                            onClose = onToggleBuildMenu,
                        )
                    }
                }

                // CONTEXTUAL COMMAND STRIP: Visible ONLY when units or ships are selected! (BUG 43)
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
                        FilterChip(
                            selected = false,
                            onClick = onOrderAttack,
                            label = { Text("Attack", style = MaterialTheme.typography.labelSmall) },
                            leadingIcon = { Icon(Icons.Filled.BugReport, contentDescription = null, modifier = Modifier.width(15.dp).height(15.dp)) },
                            modifier = Modifier.testTag("cmd_attack"),
                        )
                        FilterChip(
                            selected = false,
                            onClick = onOrderHold,
                            label = { Text("Hold", style = MaterialTheme.typography.labelSmall) },
                            modifier = Modifier.testTag("cmd_hold"),
                        )
                        FilterChip(
                            selected = activeMode == InteractionMode.PATROL,
                            onClick = onTogglePatrol,
                            label = { Text("Patrol", style = MaterialTheme.typography.labelSmall) },
                            leadingIcon = { Icon(Icons.Filled.Explore, contentDescription = null, modifier = Modifier.width(15.dp).height(15.dp)) },
                            modifier = Modifier.testTag("cmd_patrol"),
                        )
                        FilterChip(
                            selected = false,
                            onClick = onOrderEscort,
                            label = { Text("Escort", style = MaterialTheme.typography.labelSmall) },
                            leadingIcon = { Icon(Icons.Filled.Shield, contentDescription = null, modifier = Modifier.width(15.dp).height(15.dp)) },
                            modifier = Modifier.testTag("cmd_escort"),
                        )
                        FilterChip(
                            selected = false,
                            onClick = onOrderClaimOrDock,
                            label = { Text(if (inSpace) "Dock" else "Claim", style = MaterialTheme.typography.labelSmall) },
                            leadingIcon = { Icon(Icons.Filled.Flag, contentDescription = null, modifier = Modifier.width(15.dp).height(15.dp)) },
                            modifier = Modifier.testTag("cmd_claim_or_dock"),
                        )
                        if (!inSpace && snap.hasSpaceFleet) {
                            FilterChip(
                                selected = state.mode == InteractionMode.ORBITAL_SUPPORT,
                                enabled = snap.orbitalSupportReady || state.mode == InteractionMode.ORBITAL_SUPPORT,
                                onClick = onToggleOrbitalSupport,
                                label = {
                                    val txt = if (snap.orbitalSupportReady) "Orbital" else "Orb ${snap.orbitalSupportCooldownSec.toInt()}s"
                                    Text(txt, style = MaterialTheme.typography.labelSmall)
                                },
                                leadingIcon = { Icon(Icons.Filled.RocketLaunch, contentDescription = null, modifier = Modifier.width(15.dp).height(15.dp)) },
                                modifier = Modifier.testTag("cmd_orbital_support"),
                            )
                        }
                        FilterChip(
                            selected = false,
                            onClick = { onAssignGroup(1) },
                            label = { Text("+G1", style = MaterialTheme.typography.labelSmall) },
                            modifier = Modifier.testTag("cmd_assign_g1"),
                        )
                        FilterChip(
                            selected = false,
                            onClick = { onAssignGroup(2) },
                            label = { Text("+G2", style = MaterialTheme.typography.labelSmall) },
                            modifier = Modifier.testTag("cmd_assign_g2"),
                        )
                        IconButton(onClick = onClearSelection, modifier = Modifier.testTag("cmd_clear_selection")) {
                            Icon(Icons.Filled.Close, contentDescription = "Clear selection", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }

                // Slim Single-Row Primary Dock (Planet & Space share identical rhythm!)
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
                            FilterChip(
                                selected = state.showBuildMenu || state.mode == InteractionMode.BUILD_GHOST,
                                onClick = onToggleBuildMenu,
                                label = { Text("BUILD", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold)) },
                                leadingIcon = { Icon(Icons.Filled.Construction, contentDescription = null, modifier = Modifier.width(15.dp).height(15.dp)) },
                                modifier = Modifier.testTag("cmd_build_menu"),
                            )
                        } else {
                            FilterChip(
                                selected = state.showSpaceDestPanel,
                                onClick = onToggleSpaceDestPanel,
                                label = { Text("WORLDS", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold)) },
                                leadingIcon = { Icon(Icons.Filled.Public, contentDescription = null, modifier = Modifier.width(15.dp).height(15.dp)) },
                                modifier = Modifier.testTag("cmd_space_worlds"),
                            )
                        }
                        FilterChip(
                            selected = activeMode == InteractionMode.BOX_SELECT,
                            onClick = onToggleBoxSelect,
                            label = { Text("Box", style = MaterialTheme.typography.labelSmall) },
                            leadingIcon = { Icon(Icons.Filled.SelectAll, contentDescription = null, modifier = Modifier.width(15.dp).height(15.dp)) },
                            modifier = Modifier.testTag("cmd_box_select"),
                        )
                        if (!inSpace) {
                            FilterChip(
                                selected = false,
                                onClick = onSelectArmy,
                                label = { Text("Army (${snap.unscArmyCount})", style = MaterialTheme.typography.labelSmall) },
                                leadingIcon = { Icon(Icons.Filled.Shield, contentDescription = null, modifier = Modifier.width(15.dp).height(15.dp)) },
                                modifier = Modifier.testTag("cmd_select_army"),
                            )
                            FilterChip(
                                selected = false,
                                onClick = onSelectCivs,
                                label = { Text("Civs (${snap.unscCivilians})", style = MaterialTheme.typography.labelSmall) },
                                leadingIcon = { Icon(Icons.Filled.Groups, contentDescription = null, modifier = Modifier.width(15.dp).height(15.dp)) },
                                modifier = Modifier.testTag("cmd_select_civs"),
                            )
                            FilterChip(
                                selected = false,
                                onClick = onAutoStaff,
                                label = { Text("Staff", style = MaterialTheme.typography.labelSmall) },
                                leadingIcon = { Icon(Icons.Filled.Bolt, contentDescription = null, modifier = Modifier.width(15.dp).height(15.dp)) },
                                modifier = Modifier.testTag("cmd_auto_staff"),
                            )
                        } else {
                            FilterChip(
                                selected = false,
                                onClick = onSelectSpaceFleet,
                                label = { Text("Fleet (${snap.spaceState.playerSpaceVehicles})", style = MaterialTheme.typography.labelSmall) },
                                leadingIcon = { Icon(Icons.Filled.RocketLaunch, contentDescription = null, modifier = Modifier.width(15.dp).height(15.dp)) },
                                modifier = Modifier.testTag("cmd_select_fleet"),
                            )
                        }
                        val g1 = if (inSpace) snap.spaceState.group1Count else snap.group1Count
                        val g2 = if (inSpace) snap.spaceState.group2Count else snap.group2Count
                        FilterChip(
                            selected = false,
                            onClick = { onSelectGroup(1) },
                            label = { Text("G1 ($g1)", style = MaterialTheme.typography.labelSmall) },
                            modifier = Modifier.testTag("cmd_group_1"),
                        )
                        FilterChip(
                            selected = false,
                            onClick = { onSelectGroup(2) },
                            label = { Text("G2 ($g2)", style = MaterialTheme.typography.labelSmall) },
                            modifier = Modifier.testTag("cmd_group_2"),
                        )
                        if (state.developerModeEnabled && !inSpace) {
                            IconButton(onClick = onToggleWrapGrid, modifier = Modifier.testTag("cmd_toggle_grid")) {
                                Icon(
                                    Icons.Filled.GridOn,
                                    contentDescription = stringResource(R.string.cd_toggle_grid),
                                    tint = if (state.showWrapGrid) UnscOliveBright else MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        FilterChip(
                            selected = state.speedMultiplier > 1.5f,
                            onClick = onCycleSpeed,
                            label = { Text("${state.speedMultiplier.toInt()}x", style = MaterialTheme.typography.labelSmall) },
                            leadingIcon = { Icon(Icons.Filled.FastForward, contentDescription = null, modifier = Modifier.width(15.dp).height(15.dp)) },
                            modifier = Modifier.testTag("cmd_speed"),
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
                Text(
                    text = "DEV · cam $cx,$cy · tap $touchStr · ${state.currentFps}fps",
                    style = MaterialTheme.typography.labelSmall,
                    color = AlertAmber,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                )
            }
        }

        // --- Developer-Only Causal Event Log Drawer (OFF by default) ---
        AnimatedVisibility(
            visible = state.developerModeEnabled && state.showEventLog,
            modifier = Modifier
                .align(Alignment.TopStart)
                .displayCutoutPadding()
                .padding(top = 56.dp, start = 8.dp),
        ) {
            Surface(
                color = HudScrimStrong,
                shape = MaterialTheme.shapes.small,
                modifier = Modifier
                    .widthIn(min = 215.dp, max = 315.dp)
                    .height(175.dp)
                    .border(1.dp, MetalBorder, MaterialTheme.shapes.small),
            ) {
                Column(modifier = Modifier.padding(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            "CAUSAL EVENT LOG (NO TIMER)",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = UnscOliveBright,
                        )
                        Text("${snap.simTimeSec.toInt()}s", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        items(snap.events, key = { it.id }) { ev ->
                            val tagColor = when {
                                ev.isFlood -> FloodToxic
                                ev.isAlert -> AlertAmber
                                else -> PassiveBlue
                            }
                            Text(
                                text = "[${ev.tag}] ${ev.message}",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (ev.isAlert) tagColor else MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }
            }
        }

        // --- Pause Overlay ---
        if (snap.phase == GamePhase.PAUSED) {
            Box(
                modifier = Modifier.fillMaxSize().background(Color(0x990B0E0C)),
                contentAlignment = Alignment.Center,
            ) {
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
                        Text("PAUSED · ${PlaceholderTuning.BUILD_VERSION.uppercase()}", style = MaterialTheme.typography.titleMedium, color = AlertAmber)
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
                        OutlinedButton(onClick = onRetry, modifier = Modifier.fillMaxWidth().height(48.dp)) {
                            Text(stringResource(R.string.action_retry))
                        }
                        OutlinedButton(onClick = onBackToMenu, modifier = Modifier.fillMaxWidth().height(48.dp)) {
                            Text(stringResource(R.string.action_menu))
                        }
                    }
                }
            }
        }

        // --- Victory / Defeat Overlay ---
        if (snap.phase == GamePhase.VICTORY || snap.phase == GamePhase.DEFEAT) {
            val isWin = snap.phase == GamePhase.VICTORY
            val accent = if (isWin) UnscOliveBright else AlertRed
            Box(
                modifier = Modifier.fillMaxSize().background(Color(0xBB0A0D0B)),
                contentAlignment = Alignment.Center,
            ) {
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
                            if (isWin) "LOCKED WIN: ALL Flood bodies AND nests/locations destroyed."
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
                            EndStatRow("Global Flood Bodies", "${snap.totalGlobalFloodBodies}", if (snap.totalGlobalFloodBodies == 0) UnscOliveBright else FloodToxic)
                            EndStatRow("Global Flood Nests", "${snap.totalGlobalFloodNests}", if (snap.totalGlobalFloodNests == 0) UnscOliveBright else FloodToxic)
                            EndStatRow("Flood Stage", snap.floodStage.label, AlertAmber)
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

        // --- 2-Second Ship Travel / Landing Fade Transition Overlay (LOCKED rule) ---
        if (state.transitionAlpha > 0.01f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = state.transitionAlpha.coerceIn(0f, 1f))),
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
    }
}

@Composable
private fun LogisticsPill(label: String, value: String, color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = color, maxLines = 1)
    }
}

@Composable
private fun EndStatRow(label: String, value: String, color: Color) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = color)
    }
}
