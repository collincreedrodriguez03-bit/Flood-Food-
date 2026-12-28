package com.example.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.AlertAmber
import com.example.ui.theme.AlertRed
import com.example.ui.theme.FloodToxic
import com.example.ui.theme.HudScrimStrong
import com.example.ui.theme.MenuTealBright
import com.example.ui.theme.MenuTealDim
import com.example.ui.theme.MenuTextWhite
import com.example.ui.theme.MetalBorder
import com.example.ui.theme.PassiveBlue
import com.example.ui.theme.UnscOliveBright
import java.util.Locale
import kotlin.math.abs

/**
 * Responsive HUD window size class computed from USABLE window dimensions
 * after safe system insets (status bar, cutout, navigation/gesture bars).
 *
 * Landscape phones are wide but short: height is checked alongside width so
 * a landscape phone never classifies as LARGE.
 */
enum class HudWindowClass {
    COMPACT,
    MEDIUM,
    LARGE,
}

/**
 * Ordered top-bar metric keys used by the single priority/overflow planner.
 * Priority invariant: SUPPLY, CREDITS, POWER, and INFESTATION remain visible
 * at every window class alongside Pause.
 */
enum class TopBarMetric {
    SUPPLY,
    CREDITS,
    POWER,
    INFESTATION,
    CIVILIANS,
    WAVE,
    ARMY_OR_FLEET,
    LOCAL_INF,
    CIV_SPAWN,
}

/**
 * Computed top-bar layout plan derived from usable window dimensions.
 * Single source of truth for which metrics appear directly in the top bar
 * versus inside the single Status drawer.
 */
data class TopBarLayoutPlan(
    val windowClass: HudWindowClass,
    val visibleMetrics: List<TopBarMetric>,
    val overflowMetrics: List<TopBarMetric>,
    val showTitle: Boolean,
    val showSpeedInBar: Boolean,
    val showLogInBar: Boolean,
    val showSettingsInBar: Boolean,
    val showBackInBar: Boolean,
    val useCompactNumbers: Boolean,
)

/**
 * Pure Back-button resolution result inside GameHudScreen.
 * Closing an open Status drawer always takes priority over pausing behind it.
 */
enum class HudBackAction {
    CLOSE_DRAWER,
    DELEGATE_VIEW_MODEL,
}

/**
 * Pure UI-only state for the single Status overflow drawer.
 * Toggling or closing never touches simulation state, selection, fleet, or Pause.
 */
data class StatusDrawerState(
    val isOpen: Boolean = false,
) {
    fun open(): StatusDrawerState = copy(isOpen = true)
    fun close(): StatusDrawerState = copy(isOpen = false)
    fun toggle(): StatusDrawerState = copy(isOpen = !isOpen)
}

/**
 * Pure row descriptor for the single Status drawer so every row has a stable unique key
 * and duplicate metric rows are structurally impossible during scrolling or view switches.
 */
data class StatusDrawerRowSpec(
    val key: String,
    val label: String,
)

/**
 * BUILD 1.0.28 (Part 1 Completion Fix) — Single authoritative token source for Paratelevore
 * HUD foundation, top bar, status drawer, alerts, and Space panel/zoom exclusion.
 *
 * All breakpoints marked [PH] are playtest-tunable values.
 */
object HudTokens {
    // --- Deterministic z-order stack (prevents any overlay from stealing top-bar taps) ---
    const val Z_WORLD = 0f
    const val Z_CORNER_OVERLAYS = 10f
    const val Z_BOTTOM_DOCK = 12f
    const val Z_EVENT_LOG = 14f
    const val Z_ALERTS = 15f
    const val Z_STATUS_DRAWER = 18f
    const val Z_TOP_BAR = 20f
    const val Z_MODAL_PAUSE = 30f
    const val Z_MODAL_CONFIRM = 35f
    const val Z_TRANSITION = 40f
    const val Z_MODAL_HELP = 45f

    // --- Accessibility & typography floors (strictly enforced; never shrink below) ---
    const val MIN_TAP_TARGET_DP = 48f
    const val TEXT_PRIMARY_SP = 14f
    const val TEXT_SECONDARY_SP = 12f
    const val TEXT_MIN_SP = 11f

    val MIN_TAP_TARGET: Dp = MIN_TAP_TARGET_DP.dp
    val TEXT_PRIMARY_SIZE = TEXT_PRIMARY_SP.sp
    val TEXT_SECONDARY_SIZE = TEXT_SECONDARY_SP.sp
    val TEXT_MIN_SIZE = TEXT_MIN_SP.sp

    // --- [PH] Responsive breakpoints on usable window size after safe insets ---
    const val COMPACT_MAX_WIDTH_DP = 760f
    const val COMPACT_MAX_HEIGHT_DP = 520f
    const val MEDIUM_MAX_WIDTH_DP = 1024f
    const val MEDIUM_MAX_HEIGHT_DP = 720f

    // Tight-width thresholds inside COMPACT / MEDIUM for single-row crowding protection [PH]
    const val ULTRA_TIGHT_WIDTH_DP = 680f
    const val COMPACT_BACK_MIN_WIDTH_DP = 740f
    const val COMPACT_SETTINGS_MIN_WIDTH_DP = 780f
    const val COMPACT_CIV_MIN_WIDTH_DP = 820f
    const val MEDIUM_TITLE_MIN_WIDTH_DP = 900f

    // --- Shared spacing & density (8dp base grid with compact steps) ---
    val SPACE_XXS: Dp = 4.dp
    val SPACE_XS: Dp = 6.dp
    val SPACE_SM: Dp = 8.dp
    val SPACE_MD: Dp = 12.dp
    val SPACE_LG: Dp = 16.dp

    val TOP_BAR_PADDING_H: Dp = 10.dp
    val TOP_BAR_PADDING_V: Dp = 4.dp
    val PANEL_PADDING: Dp = 12.dp

    val CORNER_RADIUS_SM: Dp = 6.dp
    val CORNER_RADIUS_MD: Dp = 8.dp
    val BORDER_THIN: Dp = 1.dp
    val BORDER_STRONG: Dp = 1.5.dp

    val ICON_SM: Dp = 18.dp
    val ICON_MD: Dp = 22.dp

    // --- Top bar heights [PH] (ensures clean clearance below 48dp targets + padding + divider) ---
    val TOP_BAR_HEIGHT_COMPACT: Dp = 58.dp
    val TOP_BAR_HEIGHT_MEDIUM: Dp = 60.dp
    val TOP_BAR_HEIGHT_LARGE: Dp = 64.dp

    // --- Alert & toast dimensions [PH] ---
    val ALERT_GAP: Dp = 8.dp
    val ALERT_MAX_WIDTH: Dp = 380.dp
    val ALERT_PADDING_H: Dp = 12.dp
    val ALERT_PADDING_V: Dp = 6.dp

    // --- Status drawer dimensions [PH] (capped so center battlefield stays unobstructed) ---
    const val DRAWER_MIN_WIDTH_DP = 248f
    const val DRAWER_MAX_WIDTH_DP = 316f
    const val DRAWER_MAX_WIDTH_FRACTION = 0.42f
    val DRAWER_MIN_WIDTH: Dp = DRAWER_MIN_WIDTH_DP.dp
    val DRAWER_MAX_WIDTH: Dp = DRAWER_MAX_WIDTH_DP.dp
    val DRAWER_MAX_HEIGHT_COMPACT: Dp = 260.dp
    val DRAWER_MAX_HEIGHT_EXPANDED: Dp = 400.dp

    // --- Space destination panel / zoom clearance constants [PH] ---
    const val SPACE_COLLAPSED_BAR_RESERVE_DP = 56f
    const val SPACE_DEST_PANEL_MAX_HEIGHT_DP = 228f
    const val BOTTOM_DOCK_HEIGHT_DP = 58f
    const val CONTEXTUAL_BAR_HEIGHT_DP = 54f

    // --- Paratelevore pixel/teal + tactical slate palette (reuses Color.kt) ---
    val SurfaceBar: Color = HudScrimStrong
    val SurfaceDrawer: Color = Color(0xF50B1115)
    val SurfaceAlert: Color = Color(0xF20D1419)
    val SurfaceAlertOrbital: Color = Color(0xF20E1A22)
    val SurfaceAlertDanger: Color = Color(0xF22B1614)
    val SurfacePillActive: Color = Color(0xCC112A30)
    val SurfacePausedChip: Color = Color(0xCC3A2A0A)

    val BorderDefault: Color = MetalBorder
    val BorderAccentTeal: Color = MenuTealBright
    val BorderAccentTealDim: Color = MenuTealDim
    val BorderAlertAmber: Color = AlertAmber
    val BorderAlertRed: Color = AlertRed
    val BorderOrbital: Color = PassiveBlue
    val BorderOlive: Color = UnscOliveBright

    val TextPrimary: Color = MenuTextWhite
    val TextSecondary: Color = Color(0xFFB7C6CE)
    val TextSupply: Color = AlertAmber
    val TextCredits: Color = AlertAmber
    val TextPowerOk: Color = PassiveBlue
    val TextPowerAlert: Color = AlertRed
    val TextInfestationSafe: Color = UnscOliveBright
    val TextInfestationHive: Color = AlertAmber
    val TextInfestationCritical: Color = AlertRed
    val TextLocalThreat: Color = FloodToxic

    /** Metrics guaranteed to remain visible directly on the top bar at every class. */
    val CORE_METRICS: List<TopBarMetric> = listOf(
        TopBarMetric.SUPPLY,
        TopBarMetric.CREDITS,
        TopBarMetric.POWER,
        TopBarMetric.INFESTATION,
    )

    val ALL_METRICS: List<TopBarMetric> = listOf(
        TopBarMetric.SUPPLY,
        TopBarMetric.CREDITS,
        TopBarMetric.POWER,
        TopBarMetric.INFESTATION,
        TopBarMetric.CIVILIANS,
        TopBarMetric.WAVE,
        TopBarMetric.ARMY_OR_FLEET,
        TopBarMetric.LOCAL_INF,
        TopBarMetric.CIV_SPAWN,
    )

    /** Single canonical ordered row list for the Status drawer (strictly unique keys). */
    fun drawerRowSpecs(inSpace: Boolean): List<StatusDrawerRowSpec> = listOf(
        StatusDrawerRowSpec("supply", "Supply"),
        StatusDrawerRowSpec("credits", "Credits [PH]"),
        StatusDrawerRowSpec("power", "Power"),
        StatusDrawerRowSpec("civilians", "Civilians (Galaxy)"),
        StatusDrawerRowSpec("civ_spawn", "Civilian Spawn [PH]"),
        StatusDrawerRowSpec("global_inf", "Global Infestation"),
        StatusDrawerRowSpec("local_inf", "Local Infestation"),
        StatusDrawerRowSpec("mass_wave", "Paratelevore Mass / Wave [PH]"),
        StatusDrawerRowSpec(
            key = if (inSpace) "force_fleet" else "force_army",
            label = if (inSpace) "Fleet Ships" else "Army Units",
        ),
        StatusDrawerRowSpec("build_version", "Build Version"),
    )

    fun topBarHeightFor(windowClass: HudWindowClass): Dp = when (windowClass) {
        HudWindowClass.COMPACT -> TOP_BAR_HEIGHT_COMPACT
        HudWindowClass.MEDIUM -> TOP_BAR_HEIGHT_MEDIUM
        HudWindowClass.LARGE -> TOP_BAR_HEIGHT_LARGE
    }

    fun topBarClearance(windowClass: HudWindowClass): Dp = topBarHeightFor(windowClass) + ALERT_GAP

    fun drawerMaxHeightFor(windowClass: HudWindowClass): Dp = when (windowClass) {
        HudWindowClass.COMPACT -> DRAWER_MAX_HEIGHT_COMPACT
        HudWindowClass.MEDIUM, HudWindowClass.LARGE -> DRAWER_MAX_HEIGHT_EXPANDED
    }

    /**
     * Computes a bounded drawer width that keeps exact numeric values fully readable
     * without covering the center of the battlefield on landscape phones.
     */
    fun drawerMaxWidthDp(usableWidthDp: Float): Float {
        val maxAllowed = (usableWidthDp - 16f).coerceAtLeast(200f)
        val fractionCap = (usableWidthDp * DRAWER_MAX_WIDTH_FRACTION).coerceAtMost(DRAWER_MAX_WIDTH_DP)
        return fractionCap.coerceAtLeast(minOf(DRAWER_MIN_WIDTH_DP, maxAllowed)).coerceAtMost(maxAllowed)
    }

    /** Right-side zoom stack & Space planet bar hide while Status drawer is open to eliminate overlap. */
    fun shouldShowRightSideControls(isStatusDrawerOpen: Boolean): Boolean = !isStatusDrawerOpen

    /** Space zoom controls hide while Status drawer OR expanded destination panel is open. */
    fun shouldShowSpaceZoomStack(
        isStatusDrawerOpen: Boolean,
        isSpaceDestPanelOpen: Boolean,
    ): Boolean = !isStatusDrawerOpen && !isSpaceDestPanelOpen

    /** Vertical start offset for the Space zoom strip directly beneath the collapsed planet bar. */
    fun spaceZoomClearanceTopDp(topBarClearanceDp: Float): Float =
        topBarClearanceDp + SPACE_COLLAPSED_BAR_RESERVE_DP

    /** Dynamic max height cap for the expanded Space destination panel so it clears top bar & bottom dock. */
    fun spaceDestPanelMaxHeightDp(
        usableHeightDp: Float,
        topBarClearanceDp: Float,
        hasSelection: Boolean,
    ): Float {
        val bottomReserve = BOTTOM_DOCK_HEIGHT_DP + if (hasSelection) CONTEXTUAL_BAR_HEIGHT_DP else 0f
        val available = usableHeightDp - topBarClearanceDp - SPACE_COLLAPSED_BAR_RESERVE_DP - bottomReserve - 8f
        return available.coerceIn(112f, SPACE_DEST_PANEL_MAX_HEIGHT_DP)
    }

    /** Switching between Ground and Space always closes the Status drawer immediately. */
    fun isDrawerOpenAfterViewSwitch(): Boolean = false

    /** Switching between Ground and Space always collapses the destination panel immediately. */
    fun isDestPanelOpenAfterViewSwitch(): Boolean = false

    /** Top-bar Back closes an open Status drawer before delegating to GameViewModel.navigateBack(). */
    fun resolveBackAction(isStatusDrawerOpen: Boolean): HudBackAction =
        if (isStatusDrawerOpen) HudBackAction.CLOSE_DRAWER else HudBackAction.DELEGATE_VIEW_MODEL

    /**
     * Subtracts safe system insets from full window dimensions so classification
     * and layout budgets reflect real usable display space.
     */
    fun usableWindowDp(
        totalWidthDp: Float,
        totalHeightDp: Float,
        leftInsetDp: Float = 0f,
        rightInsetDp: Float = 0f,
        topInsetDp: Float = 0f,
        bottomInsetDp: Float = 0f,
    ): Pair<Float, Float> {
        val usableW = (totalWidthDp - leftInsetDp.coerceAtLeast(0f) - rightInsetDp.coerceAtLeast(0f))
            .coerceAtLeast(0f)
        val usableH = (totalHeightDp - topInsetDp.coerceAtLeast(0f) - bottomInsetDp.coerceAtLeast(0f))
            .coerceAtLeast(0f)
        return usableW to usableH
    }

    /**
     * Classifies responsive HUD tier from BOTH usable width AND usable height.
     * Wide-but-short landscape phones always return COMPACT.
     */
    fun classifyWindow(usableWidthDp: Float, usableHeightDp: Float): HudWindowClass = when {
        usableWidthDp < COMPACT_MAX_WIDTH_DP || usableHeightDp < COMPACT_MAX_HEIGHT_DP ->
            HudWindowClass.COMPACT
        usableWidthDp < MEDIUM_MAX_WIDTH_DP || usableHeightDp < MEDIUM_MAX_HEIGHT_DP ->
            HudWindowClass.MEDIUM
        else -> HudWindowClass.LARGE
    }

    /**
     * Single priority/overflow planner for the one-row top bar.
     * Pause, Ground/Space toggle, and CORE_METRICS (Supply, Credits, Power, Infestation)
     * are always visible. Overflow metrics go into the single Status drawer.
     */
    fun planTopBar(usableWidthDp: Float, usableHeightDp: Float): TopBarLayoutPlan {
        val windowClass = classifyWindow(usableWidthDp, usableHeightDp)
        return when (windowClass) {
            HudWindowClass.COMPACT -> {
                val visible = buildList {
                    addAll(CORE_METRICS)
                    if (usableWidthDp >= COMPACT_CIV_MIN_WIDTH_DP) {
                        add(TopBarMetric.CIVILIANS)
                    }
                }
                val overflow = ALL_METRICS.filterNot { it in visible }
                TopBarLayoutPlan(
                    windowClass = windowClass,
                    visibleMetrics = visible,
                    overflowMetrics = overflow,
                    showTitle = false,
                    showSpeedInBar = true,
                    showLogInBar = false,
                    showSettingsInBar = usableWidthDp >= COMPACT_SETTINGS_MIN_WIDTH_DP,
                    showBackInBar = usableWidthDp >= COMPACT_BACK_MIN_WIDTH_DP,
                    useCompactNumbers = usableWidthDp < COMPACT_CIV_MIN_WIDTH_DP,
                )
            }
            HudWindowClass.MEDIUM -> {
                val visible = listOf(
                    TopBarMetric.SUPPLY,
                    TopBarMetric.CREDITS,
                    TopBarMetric.POWER,
                    TopBarMetric.INFESTATION,
                    TopBarMetric.CIVILIANS,
                    TopBarMetric.WAVE,
                )
                val overflow = ALL_METRICS.filterNot { it in visible }
                TopBarLayoutPlan(
                    windowClass = windowClass,
                    visibleMetrics = visible,
                    overflowMetrics = overflow,
                    showTitle = usableWidthDp >= MEDIUM_TITLE_MIN_WIDTH_DP,
                    showSpeedInBar = true,
                    showLogInBar = true,
                    showSettingsInBar = true,
                    showBackInBar = true,
                    useCompactNumbers = usableWidthDp < MEDIUM_TITLE_MIN_WIDTH_DP,
                )
            }
            HudWindowClass.LARGE -> TopBarLayoutPlan(
                windowClass = windowClass,
                visibleMetrics = ALL_METRICS,
                overflowMetrics = emptyList(),
                showTitle = true,
                showSpeedInBar = true,
                showLogInBar = true,
                showSettingsInBar = true,
                showBackInBar = true,
                useCompactNumbers = false,
            )
        }
    }

    /**
     * Pure display-only number formatter. Never mutates underlying game state.
     * - When [useCompact] is false (always true in Status drawer): exact integer string.
     * - When [useCompact] is true and |value| >= 1000: compact notation (1K, 1.2K, 1.5M).
     */
    fun formatCompactCount(value: Int, useCompact: Boolean): String {
        if (!useCompact) return value.toString()
        val longVal = value.toLong()
        val absVal = abs(longVal)
        if (absVal < 1_000L) return longVal.toString()
        val sign = if (longVal < 0L) "-" else ""
        return if (absVal < 1_000_000L) {
            val formatted = String.format(Locale.US, "%.1f", absVal / 1_000.0).removeSuffix(".0")
            "${sign}${formatted}K"
        } else {
            val formatted = String.format(Locale.US, "%.1f", absVal / 1_000_000.0).removeSuffix(".0")
            "${sign}${formatted}M"
        }
    }

    /**
     * Pure visibility check for single-slot order toast alerts.
     * Dismissing sets a local tick sentinel; any newer orderToastTick shows immediately.
     */
    fun isToastVisible(
        orderToast: String?,
        orderToastTick: Int,
        dismissedToastTick: Int,
    ): Boolean = !orderToast.isNullOrBlank() && dismissedToastTick != orderToastTick
}
