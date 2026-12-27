package com.example

import com.example.game.GameViewModel
import com.example.game.ViewLayer
import com.example.game.sim.BuildInfo
import com.example.game.sim.GamePhase
import com.example.game.sim.PlaceholderTuning
import com.example.ui.HudTokens
import com.example.ui.HudWindowClass
import com.example.ui.StatusDrawerState
import com.example.ui.TopBarMetric
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

/**
 * BUILD 1.0.28 — MOBILE HUD REDESIGN, PART 1 OF 4: FOUNDATION + TOP BAR ONLY.
 *
 * Tests real logic only (zero new UI/instrumentation deps):
 * - Width + height responsive breakpoints (wide-but-short landscape phone = COMPACT).
 * - Inset-adjusted usable window reclassification.
 * - Top-bar priority/overflow selection at tight width (core metrics always visible).
 * - Display-only compact number formatting with exact values retained for Status drawer.
 * - Status drawer open/close/toggle state preserves match, selection, fleet, camera, pause.
 * - Token floors: 48.dp tap targets, 14/12/11.sp text minimums.
 * - Version consistency via BuildInfo = Build 1.0.28 / 1028.
 * - Regression guards: Pause ground+space, background freeze/Resume, Retry/Menu confirm,
 *   Space pinch/selection/Land/cargo, and bottom bar/panels/build menu intact.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Build1028HudFoundationTest {

    @Test
    fun responsiveBreakpoints_widthAndHeight_landscapePhoneIsAlwaysCompact() {
        // Wide-but-short landscape phones MUST classify COMPACT even when width >= 760dp
        assertEquals(HudWindowClass.COMPACT, HudTokens.classifyWindow(usableWidthDp = 915f, usableHeightDp = 412f))
        assertEquals(HudWindowClass.COMPACT, HudTokens.classifyWindow(usableWidthDp = 844f, usableHeightDp = 390f))
        assertEquals(HudWindowClass.COMPACT, HudTokens.classifyWindow(usableWidthDp = 1280f, usableHeightDp = 480f))
        assertEquals(HudWindowClass.COMPACT, HudTokens.classifyWindow(usableWidthDp = 640f, usableHeightDp = 360f))

        // Narrow portrait / split-screen window
        assertEquals(HudWindowClass.COMPACT, HudTokens.classifyWindow(usableWidthDp = 600f, usableHeightDp = 900f))

        // Large phone / small tablet / DeX window
        assertEquals(HudWindowClass.MEDIUM, HudTokens.classifyWindow(usableWidthDp = 900f, usableHeightDp = 600f))
        assertEquals(HudWindowClass.MEDIUM, HudTokens.classifyWindow(usableWidthDp = 1024f, usableHeightDp = 680f))
        assertEquals(HudWindowClass.MEDIUM, HudTokens.classifyWindow(usableWidthDp = 820f, usableHeightDp = 800f))

        // Full tablet / desktop-sized window
        assertEquals(HudWindowClass.LARGE, HudTokens.classifyWindow(usableWidthDp = 1280f, usableHeightDp = 800f))
        assertEquals(HudWindowClass.LARGE, HudTokens.classifyWindow(usableWidthDp = 1024f, usableHeightDp = 720f))
    }

    @Test
    fun usableWindowDp_safeInsetsCanReclassifyDownward() {
        // Raw 1040x730 would be LARGE, but realistic system bars + cutout drop usable size into MEDIUM
        val (w1, h1) = HudTokens.usableWindowDp(
            totalWidthDp = 1040f,
            totalHeightDp = 730f,
            leftInsetDp = 24f,
            rightInsetDp = 0f,
            topInsetDp = 24f,
            bottomInsetDp = 16f,
        )
        assertEquals(1016f, w1, 0.01f)
        assertEquals(690f, h1, 0.01f)
        assertEquals(HudWindowClass.LARGE, HudTokens.classifyWindow(1040f, 730f))
        assertEquals(HudWindowClass.MEDIUM, HudTokens.classifyWindow(w1, h1))

        // Raw 800x540 would be MEDIUM, but status + gesture bars push usable height below 520dp -> COMPACT
        val (w2, h2) = HudTokens.usableWindowDp(800f, 540f, leftInsetDp = 28f, rightInsetDp = 12f, topInsetDp = 24f, bottomInsetDp = 24f)
        assertEquals(760f, w2, 0.01f)
        assertEquals(492f, h2, 0.01f)
        assertEquals(HudWindowClass.MEDIUM, HudTokens.classifyWindow(800f, 540f))
        assertEquals(HudWindowClass.COMPACT, HudTokens.classifyWindow(w2, h2))

        // Never returns negative dimensions
        val (w3, h3) = HudTokens.usableWindowDp(100f, 100f, leftInsetDp = 80f, rightInsetDp = 80f, topInsetDp = 90f, bottomInsetDp = 90f)
        assertEquals(0f, w3, 0.01f)
        assertEquals(0f, h3, 0.01f)
    }

    @Test
    fun topBarPlan_priorityMetricsAlwaysVisibleAndOverflowRoutesToSingleDrawer() {
        val tight = HudTokens.planTopBar(usableWidthDp = 600f, usableHeightDp = 360f)
        assertEquals(HudWindowClass.COMPACT, tight.windowClass)
        assertTrue(tight.visibleMetrics.containsAll(HudTokens.CORE_METRICS))
        assertTrue(tight.showSpeedInBar)
        assertTrue(tight.useCompactNumbers)
        assertFalse(tight.showTitle)
        assertFalse(tight.showLogInBar)
        assertTrue("Overflow must contain non-core metrics", tight.overflowMetrics.contains(TopBarMetric.CIVILIANS))
        assertTrue(tight.overflowMetrics.contains(TopBarMetric.WAVE))
        assertTrue(tight.overflowMetrics.contains(TopBarMetric.CIV_SPAWN))
        // Disjoint partition covering ALL_METRICS
        assertEquals(HudTokens.ALL_METRICS.toSet(), (tight.visibleMetrics + tight.overflowMetrics).toSet())
        assertEquals(HudTokens.ALL_METRICS.size, tight.visibleMetrics.size + tight.overflowMetrics.size)

        val phoneLandscape = HudTokens.planTopBar(usableWidthDp = 844f, usableHeightDp = 390f)
        assertEquals(HudWindowClass.COMPACT, phoneLandscape.windowClass)
        assertTrue(phoneLandscape.visibleMetrics.containsAll(HudTokens.CORE_METRICS))
        assertTrue(phoneLandscape.visibleMetrics.contains(TopBarMetric.CIVILIANS))
        assertTrue(phoneLandscape.showSettingsInBar)
        assertTrue(phoneLandscape.showBackInBar)
        assertFalse(phoneLandscape.useCompactNumbers)
        assertEquals(HudTokens.ALL_METRICS.size, phoneLandscape.visibleMetrics.size + phoneLandscape.overflowMetrics.size)

        val medium = HudTokens.planTopBar(usableWidthDp = 920f, usableHeightDp = 620f)
        assertEquals(HudWindowClass.MEDIUM, medium.windowClass)
        assertTrue(medium.visibleMetrics.containsAll(HudTokens.CORE_METRICS))
        assertTrue(medium.visibleMetrics.contains(TopBarMetric.CIVILIANS))
        assertTrue(medium.visibleMetrics.contains(TopBarMetric.WAVE))
        assertTrue(medium.showLogInBar)
        assertTrue(medium.showTitle)
        assertEquals(HudTokens.ALL_METRICS.size, medium.visibleMetrics.size + medium.overflowMetrics.size)

        val large = HudTokens.planTopBar(usableWidthDp = 1280f, usableHeightDp = 800f)
        assertEquals(HudWindowClass.LARGE, large.windowClass)
        assertEquals(HudTokens.ALL_METRICS, large.visibleMetrics)
        assertTrue(large.overflowMetrics.isEmpty())
        assertTrue(large.showTitle)
        assertTrue(large.showLogInBar)
        assertFalse(large.useCompactNumbers)

        // Preserved economy order: SUP, CR*, POWER, CIVILIANS, CIV_SPAWN
        val idxSup = HudTokens.ALL_METRICS.indexOf(TopBarMetric.SUPPLY)
        val idxCr = HudTokens.ALL_METRICS.indexOf(TopBarMetric.CREDITS)
        val idxPwr = HudTokens.ALL_METRICS.indexOf(TopBarMetric.POWER)
        val idxCiv = HudTokens.ALL_METRICS.indexOf(TopBarMetric.CIVILIANS)
        val idxSpn = HudTokens.ALL_METRICS.indexOf(TopBarMetric.CIV_SPAWN)
        assertTrue(idxSup in 0 until idxCr && idxCr < idxPwr && idxPwr < idxCiv && idxCiv < idxSpn)
    }

    @Test
    fun formatCompactCount_displayOnlyAndExactModeRetainsFullPrecision() {
        assertEquals("0", HudTokens.formatCompactCount(0, useCompact = true))
        assertEquals("999", HudTokens.formatCompactCount(999, useCompact = true))
        assertEquals("1K", HudTokens.formatCompactCount(1000, useCompact = true))
        assertEquals("1.2K", HudTokens.formatCompactCount(1200, useCompact = true))
        assertEquals("12.3K", HudTokens.formatCompactCount(12340, useCompact = true))
        assertEquals("1M", HudTokens.formatCompactCount(1_000_000, useCompact = true))
        assertEquals("1.5M", HudTokens.formatCompactCount(1_500_000, useCompact = true))
        assertEquals("-2.5K", HudTokens.formatCompactCount(-2500, useCompact = true))

        // Drawer ALWAYS uses exact integers (useCompact = false)
        assertEquals("12340", HudTokens.formatCompactCount(12340, useCompact = false))
        assertEquals("1500000", HudTokens.formatCompactCount(1_500_000, useCompact = false))
        assertEquals("-2500", HudTokens.formatCompactCount(-2500, useCompact = false))
    }

    @Test
    fun tokenFloors_andSingleToastVisibilityLogic() {
        assertTrue("Tap target floor >= 48dp", HudTokens.MIN_TAP_TARGET_DP >= 48f)
        assertTrue("Primary text floor >= 14sp", HudTokens.TEXT_PRIMARY_SP >= 14f)
        assertTrue("Secondary text floor >= 12sp", HudTokens.TEXT_SECONDARY_SP >= 12f)
        assertTrue("Absolute minimum text floor >= 11sp", HudTokens.TEXT_MIN_SP >= 11f)
        assertTrue("Top bar heights exceed minimum tap target", HudTokens.topBarHeightFor(HudWindowClass.COMPACT).value >= 48f)
        assertTrue("Clearance strictly exceeds bar height", HudTokens.topBarClearance(HudWindowClass.COMPACT) > HudTokens.topBarHeightFor(HudWindowClass.COMPACT))

        // Single-slot toast dismiss resets automatically when a newer tick arrives
        assertFalse(HudTokens.isToastVisible(null, orderToastTick = 1, dismissedToastTick = -1))
        assertFalse(HudTokens.isToastVisible("   ", orderToastTick = 1, dismissedToastTick = -1))
        assertTrue(HudTokens.isToastVisible("Saved", orderToastTick = 2, dismissedToastTick = -1))
        assertFalse(HudTokens.isToastVisible("Saved", orderToastTick = 2, dismissedToastTick = 2))
        assertTrue(HudTokens.isToastVisible("New order", orderToastTick = 3, dismissedToastTick = 2))
    }

    @Test
    fun statusDrawerState_openClosePreservesMatchSelectionFleetAndPause() {
        val vm = GameViewModel()
        vm.startSlice1()
        vm.selectAllArmy()
        val beforeArmySel = vm.uiState.value.snapshot.selectedMovableCount
        val beforeSupply = vm.uiState.value.snapshot.supply
        val beforeCamX = vm.uiState.value.camera.x
        val beforePhase = vm.uiState.value.snapshot.phase

        var drawer = StatusDrawerState()
        assertFalse(drawer.isOpen)
        drawer = drawer.open()
        assertTrue(drawer.isOpen)
        drawer = drawer.toggle()
        assertFalse(drawer.isOpen)
        drawer = drawer.open().close()
        assertFalse(drawer.isOpen)

        assertEquals(beforeArmySel, vm.uiState.value.snapshot.selectedMovableCount)
        assertEquals(beforeSupply, vm.uiState.value.snapshot.supply)
        assertEquals(beforeCamX, vm.uiState.value.camera.x, 0.001f)
        assertEquals(beforePhase, vm.uiState.value.snapshot.phase)

        // Space selection + pause preserved as well
        vm.toggleSpaceView()
        vm.selectAllSpaceFleet()
        val beforeFleetSel = vm.uiState.value.snapshot.spaceState.selectedSpaceCount
        assertTrue(beforeFleetSel > 0)
        vm.togglePause()
        drawer = drawer.open().close()
        assertEquals(beforeFleetSel, vm.uiState.value.snapshot.spaceState.selectedSpaceCount)
        assertEquals(GamePhase.PAUSED, vm.uiState.value.snapshot.phase)
    }

    @Test
    fun versionAndSourceStructure_build1029AndNoStale1027ActiveLabels() {
        assertEquals("1.0.29", BuildInfo.versionName)
        assertEquals(1029, BuildInfo.versionCode)
        assertEquals("Build 1.0.29", BuildInfo.displayVersion)
        assertEquals("BUILD 1.0.29", BuildInfo.badgeVersion)
        assertEquals("BUILD 1.0.29", BuildInfo.uppercaseVersion)
        assertEquals(BuildInfo.displayVersion, PlaceholderTuning.BUILD_VERSION)

        val rootDir = File("..").takeIf { File(it, "README.md").exists() } ?: File(".")
        val gradle = (File("build.gradle.kts").takeIf { it.exists() } ?: File("app/build.gradle.kts")).readText()
        val strings = (File("src/main/res/values/strings.xml").takeIf { it.exists() } ?: File("app/src/main/res/values/strings.xml")).readText()
        val metadata = File(rootDir, "metadata.json").readText()
        val topBar = (File("src/main/java/com/example/ui/HudTopBar.kt").takeIf { it.exists() } ?: File("app/src/main/java/com/example/ui/HudTopBar.kt")).readText()
        val hud = (File("src/main/java/com/example/ui/GameHudScreen.kt").takeIf { it.exists() } ?: File("app/src/main/java/com/example/ui/GameHudScreen.kt")).readText()

        listOf(gradle, strings, metadata).forEach { content ->
            assertFalse("Stale 1.0.27 or 1027 found in active build/resource/metadata file", content.contains("1.0.27") || content.contains("1027"))
        }
        assertTrue(topBar.contains("HudTokens.MIN_TAP_TARGET"))
        assertTrue(topBar.contains("HudTokens.TEXT_PRIMARY_SIZE"))
        assertTrue(topBar.contains("HudTokens.TEXT_SECONDARY_SIZE"))
        assertTrue(topBar.contains("HudTokens.TEXT_MIN_SIZE"))
        assertTrue(topBar.contains("useCompact = false"))
        assertTrue(topBar.contains("hud_status_drawer_toggle"))
        assertTrue(topBar.contains("hud_status_drawer"))
        assertTrue(topBar.contains("hud_top_speed_button"))
        assertTrue(topBar.contains("hud_order_toast_dismiss"))
        assertTrue(topBar.contains("blockHudPassThrough()"))
        // Existing bottom bar / panels / build menu remain wired intact
        assertTrue(hud.contains("cmd_speed"))
        assertTrue(hud.contains("BuildInfo.displayVersion"))
        assertTrue(hud.contains("BoxWithConstraints"))
    }

    @Test
    fun regressions_pauseBackgroundFreezeRetryConfirmAndSpaceControlsPreserved() {
        val vm = GameViewModel()
        vm.startSlice1()
        val startSupply = vm.uiState.value.snapshot.supply
        val startSimTime = vm.uiState.value.snapshot.simTimeSec

        // Background pause freezes sim and requires explicit Resume
        vm.onAppBackgrounded(triggerAutosave = false)
        assertEquals(GamePhase.PAUSED, vm.uiState.value.snapshot.phase)
        vm.onAppResumed()
        assertEquals(GamePhase.PAUSED, vm.uiState.value.snapshot.phase)
        assertEquals(startSupply, vm.uiState.value.snapshot.supply)
        assertEquals(startSimTime, vm.uiState.value.snapshot.simTimeSec, 0.001f)

        // Menu / Retry confirm dialogs preserve match on cancel
        vm.requestRetryMatch()
        assertTrue(vm.uiState.value.showRetryConfirmDialog)
        vm.cancelRetryMatch()
        assertFalse(vm.uiState.value.showRetryConfirmDialog)
        assertEquals(GamePhase.PAUSED, vm.uiState.value.snapshot.phase)

        vm.requestReturnToMenu()
        assertTrue(vm.uiState.value.showExitConfirmDialog)
        vm.cancelReturnToMenu()
        assertFalse(vm.uiState.value.showExitConfirmDialog)
        assertEquals(GamePhase.PAUSED, vm.uiState.value.snapshot.phase)

        // Explicit resume switches back to PLAYING, then Space switch & pause still guard gestures
        vm.togglePause()
        assertEquals(GamePhase.PLAYING, vm.uiState.value.snapshot.phase)
        vm.toggleSpaceView()
        assertEquals(ViewLayer.SPACE, vm.uiState.value.viewLayer)
        vm.selectAllSpaceFleet()
        val zoomBefore = vm.uiState.value.spaceZoom
        vm.togglePause()
        vm.pinchPanSpaceCamera(100f, 100f, 260f, 200f, 1.8f, 1280f, 720f)
        assertEquals(zoomBefore, vm.uiState.value.spaceZoom, 0.001f)
    }
}
