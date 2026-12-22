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
import androidx.compose.material.icons.filled.Construction
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.List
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
import com.example.game.sim.InteractionMode
import com.example.game.sim.PlaceholderTuning
import com.example.game.sim.ProducibleUnitSpec
import com.example.ui.theme.AlertAmber
import com.example.ui.theme.AlertRed
import com.example.ui.theme.FloodToxic
import com.example.ui.theme.HudScrim
import com.example.ui.theme.HudScrimStrong
import com.example.ui.theme.MetalBorder
import com.example.ui.theme.MetalInset
import com.example.ui.theme.PanelDark
import com.example.ui.theme.PassiveBlue
import com.example.ui.theme.UnscOliveBright
import com.example.ui.theme.VoidSlate

@Composable
fun GameHudScreen(
    state: GameUiState,
    onBackToMenu: () -> Unit,
    onOpenSpriteSheet: () -> Unit,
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
    onTapWorld: (Float, Float) -> Unit,
    onBoxSelectWorld: (Float, Float, Float, Float) -> Unit,
    onPanWorld: (Float, Float) -> Unit,
    onZoom: (Float) -> Unit,
    onZoomIn: () -> Unit,
    onZoomOut: () -> Unit,
    onJumpHq: () -> Unit,
    onJumpColony: () -> Unit,
    onJumpNest: () -> Unit,
    onJumpToWorld: (Float, Float) -> Unit,
    onResetZoom: () -> Unit,
    onSelectArmy: () -> Unit,
    onSelectCivs: () -> Unit,
    onOrderClaim: () -> Unit,
    onOrderAttackNest: () -> Unit,
    onOrderHold: () -> Unit,
    onToggleSpaceView: () -> Unit,
    onSelectSpaceLocation: (String) -> Unit,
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

    Box(modifier = modifier.fillMaxSize().background(VoidSlate)) {
        // --- Layer 0: Full-bleed Planet Battlefield OR 12-Location Strategic Space Map ---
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
                modifier = Modifier.fillMaxSize().testTag("battlefield_canvas"),
            )
        } else {
            SpaceOverlayHud(
                space = snap.spaceState,
                simTimeSec = snap.simTimeSec,
                onSelectLocation = onSelectSpaceLocation,
                onTravelOrLand = onTravelOrLand,
                onFleetStrike = onFleetStrike,
                onSendConvoy = onSendConvoy,
                onReinforceDefense = onReinforceDefense,
                onRollCargo = onRollCargo,
                onReturnToPlanet = onToggleSpaceView,
                modifier = Modifier.fillMaxSize(),
            )
        }

        // --- Slim Metallic Top Resource & Sector Bar (matching concept target) ---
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

                    // Compact brand/build emblem
                    Column(modifier = Modifier.padding(end = 10.dp)) {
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
                        LogisticsPill("CIV[PH]", "${snap.unscCivilians}/${snap.civilianCap}", UnscOliveBright)
                        LogisticsPill("CR*[PH]", "${snap.credits}", AlertAmber)
                        LogisticsPill("SITES", "${snap.spaceState.unscHeldCount}/4", PassiveBlue)
                        LogisticsPill("ARMY", "${snap.unscArmyCount}", UnscOliveBright)
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    // Always-available Space Layer switch (LOCKED rule!)
                    FilterChip(
                        selected = inSpace,
                        onClick = onToggleSpaceView,
                        label = {
                            Text(
                                text = if (inSpace) "PLANET" else "SPACE (4)",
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

                    Text(
                        text = if (inSpace) "Orbit · 4 Worlds" else snap.activeSectorName,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 4.dp),
                    )
                    IconButton(onClick = onOpenSpriteSheet, modifier = Modifier.testTag("hud_sprites_button")) {
                        Icon(Icons.Filled.GridView, contentDescription = stringResource(R.string.cd_open_sprites), tint = MaterialTheme.colorScheme.onSurface)
                    }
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

        // --- Planet-Only Overlays (Objective Card, Minimap + Zoom Widget, Bottom Command Bar) ---
        if (!inSpace) {
            // Top-Left Compact Objective Card (concept target layout — NO debug overlay!)
            if (!(state.developerModeEnabled && state.showEventLog)) {
                Column(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .displayCutoutPadding()
                        .padding(top = 56.dp, start = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Surface(
                        color = HudScrimStrong,
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier
                            .widthIn(min = 195.dp, max = 250.dp)
                            .border(1.dp, MetalBorder, MaterialTheme.shapes.small),
                    ) {
                        Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(
                                text = "OBJECTIVE",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = UnscOliveBright,
                            )
                            val pacingObjective = when {
                                snap.floodNests > 0 && snap.playerBuildings < 4 ->
                                    "1. Build base, claim colony & staff Mines [PH]."
                                snap.floodNests > 0 && snap.unscArmyCount < 6 ->
                                    "2. Train army (6+) & prep turrets before Nest."
                                snap.floodNests > 0 ->
                                    "3. Assault Nest stronghold & ready Airpad."
                                snap.totalGlobalFloodNests > 0 ->
                                    "4. Deploy fleet & purge Ring Flood site."
                                else -> "Defend colony. Destroy all Flood bodies & nests."
                            }
                            Text(
                                text = pacingObjective,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 2,
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = "Stage: ${snap.floodStage.label}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = FloodToxic,
                                )
                                Text(
                                    text = "INF ${snap.infestationPercent}%",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = FloodToxic,
                                )
                            }
                            LinearProgressIndicator(
                                progress = { (snap.floodMass.toFloat() / snap.waveMassThreshold.coerceAtLeast(1)).coerceIn(0f, 1f) },
                                modifier = Modifier.fillMaxWidth().height(4.dp),
                                color = AlertAmber,
                                trackColor = Color(0xFF283326),
                            )
                            Text(
                                text = "Mass ${snap.floodMass}/${snap.waveMassThreshold} · W${snap.wavesLaunched} (event only)",
                                style = MaterialTheme.typography.labelSmall,
                                color = AlertAmber,
                                maxLines = 1,
                            )
                            val alertLine = snap.objectiveAlert
                            if (alertLine != null) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Icon(Icons.Filled.Warning, contentDescription = null, tint = AlertRed, modifier = Modifier.width(12.dp).height(12.dp))
                                    Text(
                                        text = alertLine,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = AlertRed,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }

                    // Animated Global Infestation Thirds bar (0-33 Feral | 34-66 Hive/Pods | 67-100 Flood Planet)
                    InfestationThirdsMeter(
                        percent = snap.globalInfestationPercent,
                        third = snap.infestationThird,
                        modifier = Modifier.widthIn(min = 195.dp, max = 250.dp),
                    )

                    // Rebuild Path Warning Banner (PROPOSED lose rule guard)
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

            // Right Edge: Metallic Minimap + Sector Jump Row + Vertical Zoom Widget (+ / - / Reset)
            Column(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .displayCutoutPadding()
                    .padding(top = 56.dp, end = 8.dp),
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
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
                // Vertical metallic zoom stack echoing concept art right corner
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

            // Bottom Area: Build Ghost Bar OR Build Menu + Selected Panel + Command Dock
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                val ghost = state.buildGhost
                if (ghost != null && state.mode == InteractionMode.BUILD_GHOST) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .displayCutoutPadding(),
                        contentAlignment = Alignment.Center,
                    ) {
                        BuildGhostBar(
                            ghost = ghost,
                            onConfirm = onConfirmBuildGhost,
                            onCancel = onCancelBuildGhost,
                        )
                    }
                } else {
                    val bldgInfo = snap.selectedBuilding
                    val unitSummary = snap.selectedSummary
                    if (bldgInfo != null && !state.showBuildMenu) {
                        SelectedBuildingPanel(
                            info = bldgInfo,
                            supply = snap.supply,
                            credits = snap.credits,
                            isSettingRally = state.mode == InteractionMode.SET_RALLY,
                            onQueueUnit = onQueueUnit,
                            onCancelQueueItem = onCancelQueueItem,
                            onSetRallyClick = onStartSetRally,
                            onAutoStaff = onAutoStaff,
                            modifier = Modifier.displayCutoutPadding().padding(start = 8.dp),
                        )
                    } else if (unitSummary != null && snap.selectedMovableCount > 0 && !state.showBuildMenu) {
                        SelectedUnitPanel(
                            summary = unitSummary,
                            selectedCount = snap.selectedMovableCount,
                            spriteId = snap.selectedUnitSpriteId,
                            hpRatio = snap.selectedUnitHpRatio,
                            modifier = Modifier.displayCutoutPadding().padding(start = 8.dp),
                        )
                    }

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

                // Main Metallic Bottom Command Dock
                Surface(
                    color = HudScrim,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(0.75.dp, MetalBorder),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .displayCutoutPadding()
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            FilterChip(
                                selected = state.showBuildMenu || state.mode == InteractionMode.BUILD_GHOST,
                                onClick = onToggleBuildMenu,
                                label = { Text("BUILD", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold)) },
                                leadingIcon = { Icon(Icons.Filled.Construction, contentDescription = null, modifier = Modifier.width(16.dp).height(16.dp)) },
                                modifier = Modifier.testTag("cmd_build_menu"),
                            )
                            FilterChip(
                                selected = false,
                                onClick = onSelectArmy,
                                label = { Text("Army (${snap.unscArmyCount})", style = MaterialTheme.typography.labelSmall) },
                                leadingIcon = { Icon(Icons.Filled.Shield, contentDescription = null, modifier = Modifier.width(16.dp).height(16.dp)) },
                                modifier = Modifier.testTag("cmd_select_army"),
                            )
                            FilterChip(
                                selected = false,
                                onClick = onSelectCivs,
                                label = { Text("Civs (${snap.unscCivilians})", style = MaterialTheme.typography.labelSmall) },
                                leadingIcon = { Icon(Icons.Filled.Groups, contentDescription = null, modifier = Modifier.width(16.dp).height(16.dp)) },
                                modifier = Modifier.testTag("cmd_select_civs"),
                            )
                            FilterChip(
                                selected = false,
                                onClick = onAutoStaff,
                                label = { Text("Staff", style = MaterialTheme.typography.labelSmall) },
                                leadingIcon = { Icon(Icons.Filled.Bolt, contentDescription = null, modifier = Modifier.width(16.dp).height(16.dp)) },
                                modifier = Modifier.testTag("cmd_auto_staff"),
                            )
                            FilterChip(
                                selected = state.mode == InteractionMode.BOX_SELECT,
                                onClick = onToggleBoxSelect,
                                label = { Text("Box", style = MaterialTheme.typography.labelSmall) },
                                leadingIcon = { Icon(Icons.Filled.SelectAll, contentDescription = null, modifier = Modifier.width(16.dp).height(16.dp)) },
                                modifier = Modifier.testTag("cmd_box_select"),
                            )
                            FilterChip(
                                selected = false,
                                enabled = snap.selectedMovableCount > 0,
                                onClick = onOrderClaim,
                                label = { Text("Claim", style = MaterialTheme.typography.labelSmall) },
                                leadingIcon = { Icon(Icons.Filled.Flag, contentDescription = null, modifier = Modifier.width(16.dp).height(16.dp)) },
                                modifier = Modifier.testTag("cmd_claim_nearest"),
                            )
                            FilterChip(
                                selected = false,
                                enabled = snap.selectedMovableCount > 0,
                                onClick = onOrderAttackNest,
                                label = { Text("Attack", style = MaterialTheme.typography.labelSmall) },
                                leadingIcon = { Icon(Icons.Filled.BugReport, contentDescription = null, modifier = Modifier.width(16.dp).height(16.dp)) },
                                modifier = Modifier.testTag("cmd_attack_nest"),
                            )
                            FilterChip(
                                selected = false,
                                enabled = snap.selectedMovableCount > 0,
                                onClick = onOrderHold,
                                label = { Text("Hold", style = MaterialTheme.typography.labelSmall) },
                                modifier = Modifier.testTag("cmd_hold"),
                            )
                            if (state.developerModeEnabled) {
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
                                leadingIcon = { Icon(Icons.Filled.FastForward, contentDescription = null, modifier = Modifier.width(16.dp).height(16.dp)) },
                                modifier = Modifier.testTag("cmd_speed"),
                            )
                        }

                        // Right Faction Emblem Badge (echoing concept art)
                        Row(
                            modifier = Modifier
                                .padding(start = 6.dp)
                                .background(MetalInset, MaterialTheme.shapes.extraSmall)
                                .border(1.dp, MetalBorder, MaterialTheme.shapes.extraSmall)
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Icon(Icons.Filled.Shield, contentDescription = null, tint = UnscOliveBright, modifier = Modifier.width(16.dp).height(16.dp))
                            Column {
                                Text("UNSC", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = UnscOliveBright)
                                Text("Colony Defense", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }

        // --- Developer-Only Debug Strip (coordinates, touch point, FPS) — strictly OFF by default ---
        if (state.developerModeEnabled) {
            Surface(
                color = HudScrimStrong,
                shape = MaterialTheme.shapes.extraSmall,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .displayCutoutPadding()
                    .padding(bottom = 58.dp, end = 8.dp)
                    .border(1.dp, AlertAmber.copy(alpha = 0.7f), MaterialTheme.shapes.extraSmall)
                    .testTag("dev_debug_overlay"),
            ) {
                val touchStr = state.lastTouchWorld?.let { "${it.first.toInt()},${it.second.toInt()}" } ?: "--"
                Text(
                    text = "DEV · cam ${state.camera.x.toInt()},${state.camera.y.toInt()} · tap $touchStr · ${String.format("%.2f", state.camera.zoom)}x · ${state.currentFps}fps",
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
