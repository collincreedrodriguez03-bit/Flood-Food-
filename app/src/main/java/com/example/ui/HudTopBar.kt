package com.example.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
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
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.AttachMoney
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.MilitaryTech
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.RocketLaunch
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.Waves
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.game.GameUiState
import com.example.game.sim.BuildInfo
import com.example.game.sim.FloodStage
import com.example.game.sim.GamePhase
import com.example.game.sim.InteractionMode
import kotlin.math.ceil

/**
 * Consumes unhandled Main-pass pointer events so taps/drags/pinches on top bar,
 * Status drawer, and alerts never bleed through to the battlefield or Space canvas.
 */
internal fun Modifier.blockHudPassThrough(): Modifier = this.pointerInput(Unit) {
    awaitPointerEventScope {
        while (true) {
            val event = awaitPointerEvent(PointerEventPass.Main)
            event.changes.forEach { it.consume() }
        }
    }
}

/**
 * BUILD 1.0.28 (Part 1 Completion Fix) — Single-row responsive top bar built strictly from [HudTokens].
 * - Always visible above all non-modal HUD layers (zIndex set by caller).
 * - Background touch blocker sits as a SIBLING behind buttons, never wrapping them.
 * - Metrics row is clipped so labels/clickables can never spill onto right-side buttons.
 * - Pause, Supply, Credits, Power, and Infestation are always visible/readable.
 * - Overflow metrics live in the single Status drawer toggled by [hud_status_drawer_toggle].
 */
@Composable
fun HudTopBar(
    state: GameUiState,
    inSpace: Boolean,
    plan: TopBarLayoutPlan,
    isStatusDrawerOpen: Boolean,
    onToggleStatusDrawer: () -> Unit,
    onBackClick: () -> Unit,
    onToggleEventLog: () -> Unit,
    onToggleSpaceView: () -> Unit,
    onCycleSpeed: () -> Unit,
    onOpenSettings: () -> Unit,
    onTogglePause: () -> Unit,
    onOpenInfestationHelp: () -> Unit,
    modifier: Modifier = Modifier,
    titleContent: (@Composable () -> Unit)? = null,
) {
    val snap = state.snapshot
    val barHeight = HudTokens.topBarHeightFor(plan.windowClass)
    val infColor = when {
        !snap.floodDiscovered -> HudTokens.TextInfestationSafe
        snap.effectiveFloodStage == FloodStage.FERAL -> HudTokens.TextInfestationSafe
        snap.effectiveFloodStage == FloodStage.HIVE -> HudTokens.TextInfestationHive
        else -> HudTokens.TextInfestationCritical
    }
    val powerOk = snap.powerUsed <= snap.powerProduced
    val isPaused = snap.phase == GamePhase.PAUSED
    val isFast = state.speedMultiplier > 1.5f
    val compact = plan.useCompactNumbers

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min),
    ) {
        // Sibling background scrim swallows unhandled map touches without wrapping button handlers.
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(HudTokens.SurfaceBar)
                .blockHudPassThrough(),
        )
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
                    .heightIn(min = barHeight)
                    .padding(horizontal = HudTokens.TOP_BAR_PADDING_H, vertical = HudTokens.TOP_BAR_PADDING_V),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                // --- Left / Center Group: Optional Back + Title + Priority Metrics ---
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = HudTokens.SPACE_XS),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(HudTokens.SPACE_XS),
                ) {
                    if (plan.showBackInBar) {
                        IconButton(
                            onClick = onBackClick,
                            modifier = Modifier
                                .size(HudTokens.MIN_TAP_TARGET)
                                .testTag("hud_back_button"),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = stringResource(R.string.cd_back),
                                tint = HudTokens.TextPrimary,
                                modifier = Modifier.size(HudTokens.ICON_MD),
                            )
                        }
                    }

                    if (plan.showTitle && titleContent != null) {
                        Box(modifier = Modifier.padding(end = HudTokens.SPACE_XXS)) {
                            titleContent()
                        }
                    }

                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .clipToBounds(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(HudTokens.SPACE_SM),
                    ) {
                        plan.visibleMetrics.forEach { metric ->
                            when (metric) {
                                TopBarMetric.SUPPLY -> HudMetricChip(
                                    icon = Icons.Filled.Inventory2,
                                    label = "SUP",
                                    value = HudTokens.formatCompactCount(snap.supply, compact),
                                    valueColor = HudTokens.TextSupply,
                                    a11yLabel = "Supply ${snap.supply}, builds structures and basic units",
                                    testTag = "hud_supply_pill",
                                )
                                TopBarMetric.CREDITS -> HudMetricChip(
                                    icon = Icons.Filled.AttachMoney,
                                    label = "CR*",
                                    value = HudTokens.formatCompactCount(snap.credits, compact),
                                    valueColor = HudTokens.TextCredits,
                                    a11yLabel = "Credits placeholder ${snap.credits}, elites and headquarters only",
                                    testTag = "hud_credits_pill",
                                )
                                TopBarMetric.POWER -> HudMetricChip(
                                    icon = if (powerOk) Icons.Filled.Bolt else Icons.Filled.Warning,
                                    label = "L.PWR",
                                    value = "${HudTokens.formatCompactCount(snap.powerUsed, compact)}/${HudTokens.formatCompactCount(snap.powerProduced, compact)}",
                                    valueColor = if (powerOk) HudTokens.TextPowerOk else HudTokens.TextPowerAlert,
                                    accentBorder = if (powerOk) null else HudTokens.BorderAlertRed,
                                    a11yLabel = "Local ${snap.activeSectorName} power used ${snap.powerUsed} of ${snap.powerProduced}" + if (powerOk) "" else ", over cap",
                                    testTag = "hud_power_pill",
                                )
                                TopBarMetric.INFESTATION -> HudMetricChip(
                                    icon = Icons.Filled.BugReport,
                                    label = "GLB",
                                    value = if (snap.floodDiscovered) "${snap.globalInfestationPercent}%" else "?%",
                                    valueColor = infColor,
                                    accentBorder = if (snap.floodDiscovered && snap.effectiveFloodStage != FloodStage.FERAL) infColor.copy(alpha = 0.7f) else null,
                                    a11yLabel = if (snap.floodDiscovered) {
                                        "Global infestation ${snap.globalInfestationPercent} percent, stage ${snap.effectiveFloodStage.label}. Tap to explain."
                                    } else {
                                        "Global infestation unscanned. Tap to explain."
                                    },
                                    onClick = onOpenInfestationHelp,
                                    testTag = "hud_global_inf_pill",
                                )
                                TopBarMetric.CIVILIANS -> HudMetricChip(
                                    icon = Icons.Filled.Groups,
                                    label = "CIV",
                                    value = "${HudTokens.formatCompactCount(snap.unscCivilians, compact)}/${HudTokens.formatCompactCount(snap.civilianCap, compact)}",
                                    valueColor = HudTokens.TextInfestationSafe,
                                    a11yLabel = "Galaxy civilians ${snap.unscCivilians} of ${snap.civilianCap}, ${snap.unscIdleCivilians} idle, ${snap.unscAssignedCivilians} working",
                                    testTag = "hud_civilians_pill",
                                )
                                TopBarMetric.WAVE -> HudMetricChip(
                                    icon = Icons.Filled.Waves,
                                    label = if (snap.floodDiscovered) "W${snap.wavesLaunched}" else "WAVE",
                                    value = if (snap.floodDiscovered) {
                                        "${HudTokens.formatCompactCount(snap.floodMass, compact)}/${HudTokens.formatCompactCount(snap.waveMassThreshold, compact)}"
                                    } else {
                                        "--"
                                    },
                                    valueColor = if (snap.floodDiscovered) HudTokens.TextSupply else HudTokens.TextSecondary,
                                    a11yLabel = if (snap.floodDiscovered) {
                                        "Paratelevore Mass ${snap.floodMass} of ${snap.waveMassThreshold}, waves launched ${snap.wavesLaunched}, event only"
                                    } else {
                                        "Wave telemetry unscanned"
                                    },
                                    onClick = onOpenInfestationHelp,
                                    testTag = "hud_wave_pill",
                                )
                                TopBarMetric.LOCAL_INF -> HudMetricChip(
                                    icon = Icons.Filled.Public,
                                    label = "LOC",
                                    value = "${snap.infestationPercent}%",
                                    valueColor = if (snap.infestationPercent > 0) HudTokens.TextLocalThreat else HudTokens.TextInfestationSafe,
                                    a11yLabel = "Local ${snap.activeSectorName} infestation ${snap.infestationPercent} percent. Tap to explain.",
                                    onClick = onOpenInfestationHelp,
                                    testTag = "hud_local_inf_pill",
                                )
                                TopBarMetric.ARMY_OR_FLEET -> HudMetricChip(
                                    icon = if (inSpace) Icons.Filled.RocketLaunch else Icons.Filled.MilitaryTech,
                                    label = if (inSpace) "FLT" else "ARM",
                                    value = HudTokens.formatCompactCount(
                                        if (inSpace) snap.spaceState.playerSpaceVehicles else snap.unscArmyCount,
                                        compact,
                                    ),
                                    valueColor = HudTokens.TextInfestationSafe,
                                    a11yLabel = if (inSpace) "Fleet ships ${snap.spaceState.playerSpaceVehicles}" else "Army units ${snap.unscArmyCount}",
                                    testTag = "hud_force_pill",
                                )
                                TopBarMetric.CIV_SPAWN -> HudMetricChip(
                                    icon = Icons.Filled.Schedule,
                                    label = "SPN*",
                                    value = "${snap.civSpawnIntervalSec.toInt()}s",
                                    valueColor = HudTokens.TextPowerOk,
                                    a11yLabel = "Civilian spawn interval ${snap.civSpawnIntervalSec.toInt()} seconds placeholder",
                                    testTag = "hud_spawn_pill",
                                )
                            }
                        }
                    }
                }

                // --- Right Group: Single Status Drawer + Log(if fits) + Space/Ground + Speed + Settings(if fits) + Pause ---
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(HudTokens.SPACE_XXS),
                ) {
                    val overflowCount = plan.overflowMetrics.size
                    val drawerBadge = if (overflowCount > 0) "+$overflowCount" else "ALL"
                    HudTopActionButton(
                        icon = if (isStatusDrawerOpen) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                        label = if (plan.windowClass == HudWindowClass.COMPACT) drawerBadge else "STAT",
                        selected = isStatusDrawerOpen,
                        accentColor = if (isStatusDrawerOpen || overflowCount > 0) HudTokens.BorderAccentTeal else HudTokens.TextSecondary,
                        contentDesc = if (isStatusDrawerOpen) {
                            "Close full status drawer"
                        } else {
                            "Open full status drawer ($overflowCount more metrics)"
                        },
                        onClick = onToggleStatusDrawer,
                        testTag = "hud_status_drawer_toggle",
                    )

                    if (plan.showLogInBar) {
                        HudTopActionButton(
                            icon = Icons.AutoMirrored.Filled.List,
                            label = "LOG",
                            selected = state.showEventLog,
                            accentColor = if (state.showEventLog) HudTokens.BorderAccentTeal else HudTokens.TextSecondary,
                            contentDesc = stringResource(R.string.cd_open_events),
                            onClick = onToggleEventLog,
                            testTag = "hud_events_button",
                        )
                    }

                    HudTopActionButton(
                        icon = if (inSpace) Icons.Filled.Public else Icons.Filled.RocketLaunch,
                        label = if (inSpace) "PLANET" else "SPACE",
                        selected = inSpace,
                        accentColor = if (inSpace) HudTokens.BorderAccentTeal else HudTokens.BorderOlive,
                        contentDesc = if (inSpace) "Switch to Planet surface" else "Switch to Space map",
                        onClick = onToggleSpaceView,
                        testTag = "hud_space_toggle",
                    )

                    if (plan.showSpeedInBar) {
                        HudTopActionButton(
                            icon = Icons.Filled.FastForward,
                            label = "${state.speedMultiplier.toInt()}x",
                            selected = isFast,
                            accentColor = if (isFast) HudTokens.BorderAlertAmber else HudTokens.TextPrimary,
                            contentDesc = "Simulation speed ${state.speedMultiplier.toInt()}x. Tap to cycle.",
                            onClick = onCycleSpeed,
                            testTag = "hud_top_speed_button",
                        )
                    }

                    if (plan.showSettingsInBar) {
                        IconButton(
                            onClick = onOpenSettings,
                            modifier = Modifier
                                .size(HudTokens.MIN_TAP_TARGET)
                                .testTag("hud_settings_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Settings,
                                contentDescription = stringResource(R.string.cd_open_settings),
                                tint = if (state.developerModeEnabled) HudTokens.BorderAlertAmber else HudTokens.TextPrimary,
                                modifier = Modifier.size(HudTokens.ICON_MD),
                            )
                        }
                    }

                    // Pause — ALWAYS visible, dedicated M3 Surface button with clear paused highlight
                    val pauseShape = RoundedCornerShape(HudTokens.CORNER_RADIUS_SM)
                    Surface(
                        onClick = onTogglePause,
                        color = if (isPaused) HudTokens.SurfacePausedChip else Color(0x660A1318),
                        shape = pauseShape,
                        modifier = Modifier
                            .size(HudTokens.MIN_TAP_TARGET)
                            .border(
                                width = if (isPaused) HudTokens.BORDER_STRONG else HudTokens.BORDER_THIN,
                                color = if (isPaused) HudTokens.BorderAlertAmber else HudTokens.BorderAccentTealDim,
                                shape = pauseShape,
                            )
                            .semantics {
                                contentDescription = if (isPaused) "Resume game" else "Pause game"
                                stateDescription = if (isPaused) "Paused" else "Running"
                            }
                            .testTag("hud_pause_button"),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (isPaused) Icons.Filled.PlayArrow else Icons.Filled.Pause,
                                contentDescription = null,
                                tint = if (isPaused) HudTokens.BorderAlertAmber else HudTokens.TextPrimary,
                                modifier = Modifier.size(HudTokens.ICON_MD),
                            )
                        }
                    }
                }
            }
            HorizontalDivider(thickness = 1.dp, color = HudTokens.BorderAccentTealDim)
        }
    }
}

@Composable
private fun HudMetricChip(
    icon: ImageVector,
    label: String,
    value: String,
    valueColor: Color,
    a11yLabel: String,
    accentBorder: Color? = null,
    onClick: (() -> Unit)? = null,
    testTag: String,
) {
    val shape = RoundedCornerShape(HudTokens.CORNER_RADIUS_SM)
    var mod: Modifier = Modifier
        .heightIn(min = HudTokens.MIN_TAP_TARGET)
        .semantics(mergeDescendants = true) {
            contentDescription = a11yLabel
        }
        .testTag(testTag)
    if (accentBorder != null) {
        mod = mod
            .border(HudTokens.BORDER_THIN, accentBorder, shape)
            .background(Color(0x660B1115), shape)
    }
    if (onClick != null) {
        mod = mod.clickable(onClickLabel = "Explain metric", onClick = onClick)
    }
    Row(
        modifier = mod.padding(horizontal = if (accentBorder != null || onClick != null) HudTokens.SPACE_XS else 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(HudTokens.SPACE_XXS),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = valueColor,
            modifier = Modifier.size(HudTokens.ICON_SM),
        )
        Column(
            horizontalAlignment = Alignment.Start,
            verticalArrangement = Arrangement.Center,
        ) {
            Text(
                text = label,
                fontSize = HudTokens.TEXT_MIN_SIZE,
                lineHeight = HudTokens.TEXT_MIN_SIZE,
                fontWeight = FontWeight.SemiBold,
                color = HudTokens.TextSecondary,
                maxLines = 1,
                softWrap = false,
            )
            Text(
                text = value,
                fontSize = HudTokens.TEXT_PRIMARY_SIZE,
                lineHeight = HudTokens.TEXT_PRIMARY_SIZE,
                fontWeight = FontWeight.Bold,
                color = valueColor,
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}

@Composable
private fun HudTopActionButton(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    accentColor: Color,
    contentDesc: String,
    onClick: () -> Unit,
    testTag: String,
) {
    val shape = RoundedCornerShape(HudTokens.CORNER_RADIUS_SM)
    Surface(
        onClick = onClick,
        color = if (selected) HudTokens.SurfacePillActive else Color(0x660A1318),
        shape = shape,
        modifier = Modifier
            .heightIn(min = HudTokens.MIN_TAP_TARGET)
            .widthIn(min = HudTokens.MIN_TAP_TARGET)
            .border(
                width = if (selected) HudTokens.BORDER_STRONG else HudTokens.BORDER_THIN,
                color = if (selected) accentColor else HudTokens.BorderDefault,
                shape = shape,
            )
            .semantics(mergeDescendants = true) {
                contentDescription = contentDesc
                this.selected = selected
                stateDescription = if (selected) "Active" else "Inactive"
            }
            .testTag(testTag),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = HudTokens.SPACE_SM),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(HudTokens.SPACE_XXS),
        ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (selected) accentColor else HudTokens.TextPrimary,
            modifier = Modifier.size(HudTokens.ICON_SM),
        )
        Text(
            text = label,
            fontSize = HudTokens.TEXT_SECONDARY_SIZE,
            fontWeight = FontWeight.Bold,
            color = if (selected) accentColor else HudTokens.TextPrimary,
            maxLines = 1,
            softWrap = false,
        )
        }
    }
}

/**
 * Single overflow & exact-value Status drawer.
 * - Safe-area aware and capped height with internal vertical scroll.
 * - Blocks pointer pass-through so taps/drags never leak to the map.
 * - ALWAYS renders exact integer values (never compact abbreviations).
 */
@Composable
fun HudStatusDrawer(
    visible: Boolean,
    state: GameUiState,
    inSpace: Boolean,
    plan: TopBarLayoutPlan,
    topBarClearance: Dp,
    usableWidthDp: Float,
    usableHeightDp: Float,
    onClose: () -> Unit,
    onToggleEventLog: () -> Unit,
    onOpenSettings: () -> Unit,
    onBackClick: () -> Unit,
    onOpenInfestationHelp: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // Immediate unmount when closed: zero exit-animation ghost hit area or overlapping frame.
    if (!visible) return

    val snap = state.snapshot
    val drawerWidth = HudTokens.drawerMaxWidthDp(usableWidthDp).dp
    val maxDrawerHeight = minOf(
        HudTokens.drawerMaxHeightFor(plan.windowClass),
        (usableHeightDp * 0.72f).coerceAtLeast(180f).dp,
    )
    val shape = RoundedCornerShape(HudTokens.CORNER_RADIUS_MD)
    Box(
        modifier = modifier
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
            .padding(top = topBarClearance, end = HudTokens.SPACE_SM)
            .width(drawerWidth)
            .heightIn(max = maxDrawerHeight)
            .clip(shape)
            .testTag("hud_status_drawer"),
    ) {
        // Sibling background touch-blocker prevents map pan/tap leak without wrapping drawer buttons.
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(HudTokens.SurfaceDrawer, shape)
                .border(HudTokens.BORDER_STRONG, HudTokens.BorderAccentTealDim, shape)
                .blockHudPassThrough(),
        )
        Column(modifier = Modifier.fillMaxWidth().padding(HudTokens.PANEL_PADDING)) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(HudTokens.SPACE_XS),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Info,
                            contentDescription = null,
                            tint = HudTokens.BorderAccentTeal,
                            modifier = Modifier.size(HudTokens.ICON_SM),
                        )
                        Text(
                            text = "PARATELEVORE · STATUS",
                            fontSize = HudTokens.TEXT_PRIMARY_SIZE,
                            fontWeight = FontWeight.Bold,
                            color = HudTokens.BorderAccentTeal,
                            maxLines = 1,
                        )
                    }
                    IconButton(
                        onClick = onClose,
                        modifier = Modifier
                            .size(HudTokens.MIN_TAP_TARGET)
                            .testTag("hud_status_drawer_close"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "Close status drawer",
                            tint = HudTokens.TextPrimary,
                            modifier = Modifier.size(HudTokens.ICON_MD),
                        )
                    }
                }

                HorizontalDivider(thickness = 1.dp, color = HudTokens.BorderDefault)
                Spacer(modifier = Modifier.height(HudTokens.SPACE_XS))

                // Clipped scrollable exact-metrics body: rows never bleed over header or duplicate on scroll.
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .clipToBounds()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(HudTokens.SPACE_XS),
                ) {
                    val powerOk = snap.powerUsed <= snap.powerProduced
                    val infColor = when {
                        !snap.floodDiscovered -> HudTokens.TextInfestationSafe
                        snap.effectiveFloodStage == FloodStage.FERAL -> HudTokens.TextInfestationSafe
                        snap.effectiveFloodStage == FloodStage.HIVE -> HudTokens.TextInfestationHive
                        else -> HudTokens.TextInfestationCritical
                    }

                    HudTokens.drawerRowSpecs(inSpace).forEach { rowSpec ->
                        key(rowSpec.key) {
                            when (rowSpec.key) {
                                "supply" -> HudDrawerRow(
                                    icon = Icons.Filled.Inventory2,
                                    label = rowSpec.label,
                                    value = HudTokens.formatCompactCount(snap.supply, useCompact = false),
                                    valueColor = HudTokens.TextSupply,
                                )
                                "credits" -> HudDrawerRow(
                                    icon = Icons.Filled.AttachMoney,
                                    label = rowSpec.label,
                                    value = HudTokens.formatCompactCount(snap.credits, useCompact = false),
                                    valueColor = HudTokens.TextCredits,
                                )
                                "power" -> HudDrawerRow(
                                    icon = if (powerOk) Icons.Filled.Bolt else Icons.Filled.Warning,
                                    label = "Power (${snap.activeSectorName})",
                                    value = "${HudTokens.formatCompactCount(snap.powerUsed, false)} / ${HudTokens.formatCompactCount(snap.powerProduced, false)}" + if (powerOk) "" else " OVER",
                                    valueColor = if (powerOk) HudTokens.TextPowerOk else HudTokens.TextPowerAlert,
                                )
                                "civilians" -> HudDrawerRow(
                                    icon = Icons.Filled.Groups,
                                    label = rowSpec.label,
                                    value = "${HudTokens.formatCompactCount(snap.unscCivilians, false)} / ${HudTokens.formatCompactCount(snap.civilianCap, false)}",
                                    detail = "${snap.unscIdleCivilians} idle · ${snap.unscAssignedCivilians} working",
                                    valueColor = HudTokens.TextInfestationSafe,
                                )
                                "civ_spawn" -> HudDrawerRow(
                                    icon = Icons.Filled.Schedule,
                                    label = rowSpec.label,
                                    value = "Every ${snap.civSpawnIntervalSec.toInt()}s",
                                    valueColor = HudTokens.TextPowerOk,
                                )
                                "global_inf" -> HudDrawerRow(
                                    icon = Icons.Filled.BugReport,
                                    label = rowSpec.label,
                                    value = if (snap.floodDiscovered) "${snap.globalInfestationPercent}% · ${snap.effectiveFloodStage.label}" else "Unscanned (?%)",
                                    valueColor = infColor,
                                    onClick = onOpenInfestationHelp,
                                )
                                "local_inf" -> HudDrawerRow(
                                    icon = Icons.Filled.Public,
                                    label = "Local (${snap.activeSectorName})",
                                    value = "${snap.infestationPercent}%",
                                    valueColor = if (snap.infestationPercent > 0) HudTokens.TextLocalThreat else HudTokens.TextInfestationSafe,
                                    onClick = onOpenInfestationHelp,
                                )
                                "mass_wave" -> HudDrawerRow(
                                    icon = Icons.Filled.Waves,
                                    label = rowSpec.label,
                                    value = if (snap.floodDiscovered) {
                                        "${HudTokens.formatCompactCount(snap.floodMass, false)} / ${HudTokens.formatCompactCount(snap.waveMassThreshold, false)} · W${snap.wavesLaunched}"
                                    } else {
                                        "Unscanned"
                                    },
                                    detail = if (snap.floodDiscovered) "Event-only waves (no idle timer)" else null,
                                    valueColor = if (snap.floodDiscovered) HudTokens.TextSupply else HudTokens.TextSecondary,
                                    onClick = onOpenInfestationHelp,
                                )
                                "force_fleet", "force_army" -> HudDrawerRow(
                                    icon = if (inSpace) Icons.Filled.RocketLaunch else Icons.Filled.MilitaryTech,
                                    label = rowSpec.label,
                                    value = HudTokens.formatCompactCount(
                                        if (inSpace) snap.spaceState.playerSpaceVehicles else snap.unscArmyCount,
                                        useCompact = false,
                                    ),
                                    valueColor = HudTokens.TextInfestationSafe,
                                )
                                "build_version" -> HudDrawerRow(
                                    icon = Icons.Filled.Info,
                                    label = rowSpec.label,
                                    value = BuildInfo.displayVersion,
                                    valueColor = HudTokens.BorderAccentTeal,
                                )
                            }
                        }
                    }

                    // Quick actions tucked here when hidden from compact top bar (no competing menus)
                    if (!plan.showLogInBar || !plan.showSettingsInBar || !plan.showBackInBar) {
                        Spacer(modifier = Modifier.height(HudTokens.SPACE_XXS))
                        HorizontalDivider(thickness = 1.dp, color = HudTokens.BorderDefault)
                        Spacer(modifier = Modifier.height(HudTokens.SPACE_XXS))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(HudTokens.SPACE_XS),
                        ) {
                            if (!plan.showLogInBar) {
                                OutlinedButton(
                                    onClick = {
                                        onClose()
                                        onToggleEventLog()
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = HudTokens.MIN_TAP_TARGET)
                                        .testTag("hud_events_button"),
                                ) {
                                    Icon(Icons.AutoMirrored.Filled.List, contentDescription = null, modifier = Modifier.size(HudTokens.ICON_SM))
                                    Spacer(modifier = Modifier.size(HudTokens.SPACE_XXS))
                                    Text("LOG", fontSize = HudTokens.TEXT_SECONDARY_SIZE, fontWeight = FontWeight.Bold, maxLines = 1)
                                }
                            }
                            if (!plan.showSettingsInBar) {
                                OutlinedButton(
                                    onClick = {
                                        onClose()
                                        onOpenSettings()
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = HudTokens.MIN_TAP_TARGET)
                                        .testTag("hud_settings_button"),
                                ) {
                                    Icon(Icons.Filled.Settings, contentDescription = null, modifier = Modifier.size(HudTokens.ICON_SM))
                                    Spacer(modifier = Modifier.size(HudTokens.SPACE_XXS))
                                    Text("SET", fontSize = HudTokens.TEXT_SECONDARY_SIZE, fontWeight = FontWeight.Bold, maxLines = 1)
                                }
                            }
                            if (!plan.showBackInBar) {
                                OutlinedButton(
                                    onClick = {
                                        onClose()
                                        onBackClick()
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = HudTokens.MIN_TAP_TARGET)
                                        .testTag("hud_back_button"),
                                ) {
                                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null, modifier = Modifier.size(HudTokens.ICON_SM))
                                    Spacer(modifier = Modifier.size(HudTokens.SPACE_XXS))
                                    Text("MENU", fontSize = HudTokens.TEXT_SECONDARY_SIZE, fontWeight = FontWeight.Bold, maxLines = 1)
                                }
                            }
                        }
                    }
                }
            }
        }
}

@Composable
private fun HudDrawerRow(
    icon: ImageVector,
    label: String,
    value: String,
    valueColor: Color,
    detail: String? = null,
    onClick: (() -> Unit)? = null,
) {
    val mod = if (onClick != null) {
        Modifier
            .fillMaxWidth()
            .heightIn(min = HudTokens.MIN_TAP_TARGET)
            .clickable(onClick = onClick)
            .padding(vertical = HudTokens.SPACE_XXS)
    } else {
        Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp)
    }
    Row(
        modifier = mod,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(HudTokens.SPACE_SM),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = valueColor,
            modifier = Modifier.size(HudTokens.ICON_SM),
        )
        Column(modifier = Modifier.weight(1f).padding(end = HudTokens.SPACE_XS)) {
            Text(
                text = label,
                fontSize = HudTokens.TEXT_SECONDARY_SIZE,
                color = HudTokens.TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (!detail.isNullOrBlank()) {
                Text(
                    text = detail,
                    fontSize = HudTokens.TEXT_MIN_SIZE,
                    color = HudTokens.TextSecondary.copy(alpha = 0.85f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Text(
            text = value,
            fontSize = HudTokens.TEXT_PRIMARY_SIZE,
            fontWeight = FontWeight.Bold,
            color = valueColor,
            textAlign = TextAlign.End,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.wrapContentWidth(),
        )
    }
}

/**
 * Single sequential alert stack positioned strictly BELOW the top bar inside safe insets.
 * Never covers the top bar or center battlefield; alerts never overlap each other.
 *
 * Reuses existing state/timing only:
 * - ORBITAL_SUPPORT banner
 * - crashRecoveryNotice banner
 * - single-slot orderToast (auto-expires via existing toastTtl = 1.9f; NO queue invented).
 *   Dismissible in UI-local state; expired/dismissed alerts intercept zero map taps.
 */
@Composable
fun HudAlertStack(
    state: GameUiState,
    inSpace: Boolean,
    topBarClearance: Dp,
    dismissedToastTick: Int,
    onDismissToast: (Int) -> Unit,
    onCancelOrbitalSupport: () -> Unit,
    onDismissCrashNotice: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val snap = state.snapshot
    val showOrbital = !inSpace && state.mode == InteractionMode.ORBITAL_SUPPORT
    val showCrash = state.crashRecoveryNotice != null
    val showToast = HudTokens.isToastVisible(state.orderToast, state.orderToastTick, dismissedToastTick)

    if (!showOrbital && !showCrash && !showToast) return

    Column(
        modifier = modifier
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
            .padding(top = topBarClearance)
            .widthIn(max = HudTokens.ALERT_MAX_WIDTH),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(HudTokens.ALERT_GAP),
    ) {
        if (showOrbital) {
            val secLeft = ceil(state.orbitalTargetingRemainingSec).toInt().coerceAtLeast(1)
            val shape = RoundedCornerShape(HudTokens.CORNER_RADIUS_SM)
            Box(
                modifier = Modifier
                    .height(IntrinsicSize.Min)
                    .testTag("orbital_targeting_banner"),
            ) {
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(HudTokens.SurfaceAlertOrbital, shape)
                        .border(HudTokens.BORDER_STRONG, HudTokens.BorderOrbital, shape)
                        .blockHudPassThrough(),
                )
                Row(
                    modifier = Modifier.padding(
                        start = HudTokens.ALERT_PADDING_H,
                        end = HudTokens.SPACE_XS,
                        top = HudTokens.ALERT_PADDING_V,
                        bottom = HudTokens.ALERT_PADDING_V,
                    ),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(HudTokens.SPACE_SM),
                ) {
                    Icon(
                        imageVector = Icons.Filled.RocketLaunch,
                        contentDescription = "Orbital salvo active",
                        tint = HudTokens.BorderOrbital,
                        modifier = Modifier.size(HudTokens.ICON_MD),
                    )
                    Column(modifier = Modifier.weight(1f, fill = false)) {
                        Text(
                            text = "ORBITAL SALVO · ${secLeft}s [PH]",
                            fontSize = HudTokens.TEXT_PRIMARY_SIZE,
                            fontWeight = FontWeight.Bold,
                            color = HudTokens.BorderOrbital,
                            maxLines = 1,
                        )
                        Text(
                            text = "Tap arena to fire · Radius ${snap.orbitalBlastRadius.toInt()}",
                            fontSize = HudTokens.TEXT_SECONDARY_SIZE,
                            color = HudTokens.TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    OutlinedButton(
                        onClick = onCancelOrbitalSupport,
                        modifier = Modifier
                            .heightIn(min = HudTokens.MIN_TAP_TARGET)
                            .testTag("orbital_cancel_button"),
                    ) {
                        Text("Cancel", fontSize = HudTokens.TEXT_SECONDARY_SIZE, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        if (showCrash) {
            val shape = RoundedCornerShape(HudTokens.CORNER_RADIUS_SM)
            Box(
                modifier = Modifier
                    .height(IntrinsicSize.Min)
                    .testTag("crash_recovery_banner"),
            ) {
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(HudTokens.SurfaceAlertDanger, shape)
                        .border(HudTokens.BORDER_STRONG, HudTokens.BorderAlertRed, shape)
                        .blockHudPassThrough(),
                )
                Row(
                    modifier = Modifier.padding(
                        start = HudTokens.ALERT_PADDING_H,
                        end = HudTokens.SPACE_XS,
                        top = HudTokens.ALERT_PADDING_V,
                        bottom = HudTokens.ALERT_PADDING_V,
                    ),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(HudTokens.SPACE_SM),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Warning,
                        contentDescription = "Recovery notice",
                        tint = HudTokens.BorderAlertRed,
                        modifier = Modifier.size(HudTokens.ICON_MD),
                    )
                    Text(
                        text = state.crashRecoveryNotice.orEmpty(),
                        fontSize = HudTokens.TEXT_SECONDARY_SIZE,
                        color = HudTokens.TextPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    OutlinedButton(
                        onClick = onDismissCrashNotice,
                        modifier = Modifier.heightIn(min = HudTokens.MIN_TAP_TARGET),
                    ) {
                        Text("OK", fontSize = HudTokens.TEXT_SECONDARY_SIZE, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        if (showToast) {
            val msg = state.orderToast.orEmpty()
            val lower = msg.lowercase()
            val isWarn = lower.contains("need") || lower.contains("block") || lower.contains("fail") ||
                lower.contains("cannot") || lower.contains("locked") || lower.contains("empty") ||
                lower.contains("warn") || lower.contains("error") || lower.contains("paused") ||
                lower.contains("no ") || lower.contains("alert") || lower.contains("hunger")
            val isOk = !isWarn && (lower.contains("saved") || lower.contains("claim") || lower.contains("ready") ||
                lower.contains("done") || lower.contains("complete") || lower.contains("built"))
            val accent = when {
                isWarn -> HudTokens.BorderAlertAmber
                isOk -> HudTokens.BorderOlive
                else -> HudTokens.BorderAccentTeal
            }
            val icon = when {
                isWarn -> Icons.Filled.Warning
                isOk -> Icons.Filled.CheckCircle
                else -> Icons.Filled.Info
            }
            val shape = RoundedCornerShape(HudTokens.CORNER_RADIUS_SM)
            Box(
                modifier = Modifier
                    .height(IntrinsicSize.Min)
                    .testTag("hud_order_toast"),
            ) {
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(HudTokens.SurfaceAlert, shape)
                        .border(HudTokens.BORDER_THIN, accent, shape)
                        .blockHudPassThrough(),
                )
                Row(
                    modifier = Modifier
                        .clickable { onDismissToast(state.orderToastTick) }
                        .padding(
                            start = HudTokens.ALERT_PADDING_H,
                            end = HudTokens.SPACE_XXS,
                            top = 2.dp,
                            bottom = 2.dp,
                        ),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(HudTokens.SPACE_XS),
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = if (isWarn) "Warning" else "Status",
                        tint = accent,
                        modifier = Modifier.size(HudTokens.ICON_SM),
                    )
                    Text(
                        text = msg,
                        fontSize = HudTokens.TEXT_SECONDARY_SIZE,
                        fontWeight = FontWeight.Bold,
                        color = HudTokens.TextPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    IconButton(
                        onClick = { onDismissToast(state.orderToastTick) },
                        modifier = Modifier
                            .size(HudTokens.MIN_TAP_TARGET)
                            .testTag("hud_order_toast_dismiss"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "Dismiss alert",
                            tint = HudTokens.TextSecondary,
                            modifier = Modifier.size(HudTokens.ICON_SM),
                        )
                    }
                }
            }
        }
    }
}
