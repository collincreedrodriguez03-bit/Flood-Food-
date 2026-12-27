package com.example

import com.example.game.GameViewModel
import com.example.game.ViewLayer
import com.example.game.sim.BuildInfo
import com.example.game.sim.GamePhase
import com.example.game.sim.PlaceholderTuning
import com.example.ui.HudBackAction
import com.example.ui.HudTokens
import com.example.ui.HudWindowClass
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

/**
 * BUILD 1.0.29 — MOBILE HUD PART 1 FIX ONLY.
 *
 * Covers the 6 owner-reported video faults using existing JUnit + Robolectric only:
 * 1. Status drawer exact values never clipped behind right zoom stack (hide right controls + right-aligned exact value column).
 * 2. Drawer width capped (never covers right half of map) and closes immediately on Ground <-> Space switch.
 * 3. PLANET / SPACE button callbacks fire immediately on first call from every non-paused state.
 * 4. Pause button callback fires immediately on first call (PLAYING <-> PAUSED).
 * 5. Back action closes open Status drawer first; otherwise delegates to GameViewModel.navigateBack().
 * 6. Ground <-> Space transition uses keyed swap + deterministic z-order + instant unmount (no AnimatedVisibility ghost layers).
 * Plus: version Build 1.0.29 / 1029 audit, expired toast intercepts nothing, and safety + space regressions.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Build1029HudFixTest {

    private fun resolveAppFile(relativeFromApp: String): File =
        File(relativeFromApp).takeIf { it.exists() } ?: File("app/$relativeFromApp")

    private fun resolveRootFile(relativeFromRoot: String): File {
        val rootDir = File("..").takeIf { File(it, "README.md").exists() } ?: File(".")
        return File(rootDir, relativeFromRoot)
    }

    @Test
    fun fault1And2_drawerWidthCappedAndExcludesRightSideControls() {
        val widths = listOf(640f, 740f, 844f, 915f, 1024f, 1280f)
        widths.forEach { usableW ->
            val drawerW = HudTokens.drawerMaxWidthDp(usableW)
            assertTrue("Drawer must be <= 316dp cap at $usableW (got $drawerW)", drawerW <= HudTokens.DRAWER_MAX_WIDTH_DP)
            assertTrue("Drawer must not cover half of map at $usableW (got $drawerW)", drawerW <= usableW * 0.50f)
            assertTrue("Drawer must fit inside usable width with margin at $usableW (got $drawerW)", drawerW <= usableW - 16f)
            if (usableW >= 640f) {
                val fractionMax = (usableW * HudTokens.DRAWER_MAX_WIDTH_FRACTION).coerceAtMost(HudTokens.DRAWER_MAX_WIDTH_DP)
                assertTrue("Drawer must respect 42% cap at $usableW (got $drawerW vs $fractionMax)", drawerW <= fractionMax + 0.01f)
            }
        }
        // Right-side zoom stack (Ground) and planet bar (Space) hide while drawer is open -> zero overlap
        assertFalse(HudTokens.shouldShowRightSideControls(isStatusDrawerOpen = true))
        assertTrue(HudTokens.shouldShowRightSideControls(isStatusDrawerOpen = false))
        // Drawer closes immediately on Ground <-> Space switch
        assertFalse(HudTokens.isDrawerOpenAfterViewSwitch())
    }

    @Test
    fun fault1_drawerExactValueLayoutAndNoAnimatedGhostHitAreas() {
        val topBar = resolveAppFile("src/main/java/com/example/ui/HudTopBar.kt").readText()
        val hud = resolveAppFile("src/main/java/com/example/ui/GameHudScreen.kt").readText()
        val spaceHud = resolveAppFile("src/main/java/com/example/ui/SpaceOverlayHud.kt").readText()

        // Exact-value rows, right-aligned without wrapping/truncation
        assertTrue("HudStatusDrawer must force exact numbers", topBar.contains("useCompact = false"))
        assertTrue("HudDrawerRow must right-align value", topBar.contains("textAlign = TextAlign.End"))
        assertTrue("HudDrawerRow must keep exact value unwrapped", topBar.contains("modifier = Modifier.wrapContentWidth()"))
        assertTrue("HudStatusDrawer must use bounded drawerMaxWidthDp", topBar.contains("HudTokens.drawerMaxWidthDp(usableWidthDp)"))
        assertTrue("Left metrics row must clipToBounds so labels never spill over top-bar buttons", topBar.contains(".clipToBounds()"))

        // Instant unmount for drawer, event log, space info card, and space dest panel (zero exit-animation ghost hit areas)
        assertFalse("HudTopBar must not wrap Status drawer in AnimatedVisibility", topBar.contains("AnimatedVisibility"))
        assertTrue("HudStatusDrawer must return immediately when closed", topBar.contains("if (!visible) return"))
        assertFalse("SpaceOverlayHud must not wrap panels in AnimatedVisibility", spaceHud.contains("AnimatedVisibility"))
        assertTrue("GameHudScreen must unmount event log immediately when closed", !hud.contains("AnimatedVisibility(visible = state.showEventLog)"))
        assertTrue("GameHudScreen must pass showRightPanel to SpaceOverlayHud", hud.contains("showRightPanel = showRightSideControls"))
        assertTrue("GameHudScreen must wrap world switch in key(inSpace)", hud.contains("key(inSpace)"))
        assertTrue("GameHudScreen must auto-close drawer on inSpace change", hud.contains("LaunchedEffect(inSpace)"))
    }

    @Test
    fun fault3And4_siblingBlockersAndMaterialSurfaceButtonsInTopBarAndAlerts() {
        val topBar = resolveAppFile("src/main/java/com/example/ui/HudTopBar.kt").readText()

        // Top bar, drawer, and all 3 alert cards must use sibling background scrim boxes behind interactive controls
        val blockMatches = Regex("""\.matchParentSize\(\)[\s\S]{0,220}\.blockHudPassThrough\(\)""").findAll(topBar).count()
        assertTrue(
            "Expected >= 5 sibling matchParentSize().blockHudPassThrough() backgrounds (TopBar, Drawer, Orbital, Crash, Toast), found $blockMatches",
            blockMatches >= 5,
        )
        assertFalse("No Surface should wrap buttons with blockHudPassThrough", topBar.contains(".border(HudTokens.BORDER_STRONG, HudTokens.BorderOrbital, shape)\n                    .blockHudPassThrough()"))
        assertFalse("No Surface should wrap crash OK button with blockHudPassThrough", topBar.contains(".border(HudTokens.BORDER_STRONG, HudTokens.BorderAlertRed, shape)\n                    .blockHudPassThrough()"))

        // Top bar clearance strictly exceeds 48dp target + vertical padding + divider
        listOf(HudWindowClass.COMPACT, HudWindowClass.MEDIUM, HudWindowClass.LARGE).forEach { wc ->
            val h = HudTokens.topBarHeightFor(wc)
            val c = HudTokens.topBarClearance(wc)
            assertTrue("Top bar height at $wc must be >= 58dp (got $h)", h.value >= 58f)
            assertTrue("Clearance at $wc must exceed height by >= 8dp (got $c vs $h)", c.value - h.value >= 8f)
        }
    }

    @Test
    fun fault6_deterministicZOrderStackPlacesTopBarAboveAllNonModalOverlays() {
        assertTrue(HudTokens.Z_WORLD < HudTokens.Z_CORNER_OVERLAYS)
        assertTrue(HudTokens.Z_CORNER_OVERLAYS < HudTokens.Z_BOTTOM_DOCK)
        assertTrue(HudTokens.Z_BOTTOM_DOCK < HudTokens.Z_EVENT_LOG)
        assertTrue(HudTokens.Z_EVENT_LOG < HudTokens.Z_ALERTS)
        assertTrue(HudTokens.Z_ALERTS < HudTokens.Z_STATUS_DRAWER)
        assertTrue(HudTokens.Z_STATUS_DRAWER < HudTokens.Z_TOP_BAR)
        assertTrue(HudTokens.Z_TOP_BAR < HudTokens.Z_MODAL_PAUSE)
        assertTrue(HudTokens.Z_MODAL_PAUSE < HudTokens.Z_MODAL_CONFIRM)
        assertTrue(HudTokens.Z_MODAL_CONFIRM < HudTokens.Z_TRANSITION)
        assertTrue(HudTokens.Z_TRANSITION < HudTokens.Z_MODAL_HELP)

        val hud = resolveAppFile("src/main/java/com/example/ui/GameHudScreen.kt").readText()
        assertTrue(hud.contains(".zIndex(HudTokens.Z_TOP_BAR)"))
        assertTrue(hud.contains(".zIndex(HudTokens.Z_STATUS_DRAWER)"))
        assertTrue(hud.contains(".zIndex(HudTokens.Z_ALERTS)"))
        assertTrue(hud.contains(".zIndex(HudTokens.Z_CORNER_OVERLAYS)"))
        assertTrue(hud.contains(".zIndex(HudTokens.Z_WORLD)"))
    }

    @Test
    fun fault345_realViewModelCallbacksFireOnFirstCallAndBackClosesDrawerFirst() {
        // Back routing priority: close drawer first, else delegate to ViewModel
        assertEquals(HudBackAction.CLOSE_DRAWER, HudTokens.resolveBackAction(isStatusDrawerOpen = true))
        assertEquals(HudBackAction.DELEGATE_VIEW_MODEL, HudTokens.resolveBackAction(isStatusDrawerOpen = false))

        val vm = GameViewModel()
        vm.startSlice1()
        assertEquals(GamePhase.PLAYING, vm.uiState.value.snapshot.phase)
        assertEquals(ViewLayer.PLANET, vm.uiState.value.viewLayer)

        // Single tap SPACE -> SPACE immediately
        vm.toggleSpaceView()
        assertEquals(ViewLayer.SPACE, vm.uiState.value.viewLayer)

        // Single tap PLANET -> PLANET immediately
        vm.toggleSpaceView()
        assertEquals(ViewLayer.PLANET, vm.uiState.value.viewLayer)

        // Single tap Pause -> PAUSED immediately; single tap Resume -> PLAYING immediately
        vm.togglePause()
        assertEquals(GamePhase.PAUSED, vm.uiState.value.snapshot.phase)
        vm.togglePause()
        assertEquals(GamePhase.PLAYING, vm.uiState.value.snapshot.phase)

        // Back in Space returns to Planet; Back in Ground opens Pause without exiting match
        vm.toggleSpaceView()
        assertEquals(ViewLayer.SPACE, vm.uiState.value.viewLayer)
        vm.navigateBack()
        assertEquals(ViewLayer.PLANET, vm.uiState.value.viewLayer)
        assertEquals(GamePhase.PLAYING, vm.uiState.value.snapshot.phase)

        vm.navigateBack()
        assertEquals(GamePhase.PAUSED, vm.uiState.value.snapshot.phase)
        assertEquals(ViewLayer.PLANET, vm.uiState.value.viewLayer)
    }

    @Test
    fun expiredToastAndClosedAlertsInterceptNothing() {
        val topBar = resolveAppFile("src/main/java/com/example/ui/HudTopBar.kt").readText()
        assertTrue("HudAlertStack must exit immediately when no alerts active", topBar.contains("if (!showOrbital && !showCrash && !showToast) return"))

        assertFalse(HudTokens.isToastVisible(orderToast = null, orderToastTick = 5, dismissedToastTick = -1))
        assertFalse(HudTokens.isToastVisible(orderToast = "", orderToastTick = 5, dismissedToastTick = -1))
        assertFalse(HudTokens.isToastVisible(orderToast = "Old alert", orderToastTick = 5, dismissedToastTick = 5))
        assertTrue(HudTokens.isToastVisible(orderToast = "New alert", orderToastTick = 6, dismissedToastTick = 5))
    }

    @Test
    fun versionConsistency_build1029AndNoActive1028References() {
        assertEquals(BuildConfig.VERSION_NAME, BuildInfo.versionName)
        assertEquals(BuildConfig.VERSION_CODE, BuildInfo.versionCode)
        assertEquals("1.0.29", BuildInfo.versionName)
        assertEquals(1029, BuildInfo.versionCode)
        assertEquals("Build 1.0.29", BuildInfo.displayVersion)
        assertEquals("BUILD 1.0.29", BuildInfo.badgeVersion)
        assertEquals("BUILD 1.0.29", BuildInfo.uppercaseVersion)
        assertEquals(BuildInfo.displayVersion, PlaceholderTuning.BUILD_VERSION)

        val gradle = resolveAppFile("build.gradle.kts").readText()
        val strings = resolveAppFile("src/main/res/values/strings.xml").readText()
        val metadata = resolveRootFile("metadata.json").readText()
        val readme = resolveRootFile("README.md").readText()
        val menu = resolveAppFile("src/main/java/com/example/ui/MainMenuScreen.kt").readText()

        listOf(gradle, strings, metadata, readme, menu).forEach { content ->
            assertFalse("Active file must not contain stale 1.0.28", content.contains("1.0.28"))
            assertFalse("Active file must not contain stale 1028", content.contains("1028"))
        }
        assertTrue(gradle.contains("""versionName = "1.0.29""""))
        assertTrue(gradle.contains("versionCode = 1029"))
        assertTrue(strings.contains("BUILD 1.0.29"))
        assertTrue(strings.contains("DEPLOY BUILD 1.0.29"))
        assertTrue(strings.contains("Build 1.0.29"))
        assertTrue(metadata.contains("Build 1.0.29"))
        assertTrue(metadata.contains("MAJOR_CAPABILITY_SERVER_SIDE_GEMINI_API"))
        assertTrue(readme.contains("Build 1.0.29") && readme.contains("versionCode = 1029"))
    }

    @Test
    fun safetyAndSpaceRegressions_remainIntact() {
        val vm = GameViewModel()
        vm.startSlice1()
        val startSupply = vm.uiState.value.snapshot.supply
        val startTime = vm.uiState.value.snapshot.simTimeSec

        // Background freeze requires explicit Resume
        vm.onAppBackgrounded(triggerAutosave = false)
        assertEquals(GamePhase.PAUSED, vm.uiState.value.snapshot.phase)
        vm.onAppResumed()
        assertEquals(GamePhase.PAUSED, vm.uiState.value.snapshot.phase)
        assertEquals(startSupply, vm.uiState.value.snapshot.supply)
        assertEquals(startTime, vm.uiState.value.snapshot.simTimeSec, 0.001f)

        // Pause blocks space view switch and gestures
        vm.toggleSpaceView()
        assertEquals(ViewLayer.PLANET, vm.uiState.value.viewLayer)

        // Retry/Menu confirmation dialogs preserve match on cancel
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

        // Explicit Resume restores Space switching + fleet pinch/selection
        vm.togglePause()
        assertEquals(GamePhase.PLAYING, vm.uiState.value.snapshot.phase)
        vm.toggleSpaceView()
        assertEquals(ViewLayer.SPACE, vm.uiState.value.viewLayer)
        vm.selectAllSpaceFleet()
        assertTrue(vm.uiState.value.snapshot.spaceState.selectedSpaceCount > 0)
        val zoomBefore = vm.uiState.value.spaceZoom
        vm.togglePause()
        vm.pinchPanSpaceCamera(100f, 100f, 220f, 180f, 1.8f, 1280f, 720f)
        assertEquals(zoomBefore, vm.uiState.value.spaceZoom, 0.001f)
    }
}
