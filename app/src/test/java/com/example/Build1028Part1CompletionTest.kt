package com.example

import com.example.game.GameViewModel
import com.example.game.ViewLayer
import com.example.game.render.SpaceControlsMath
import com.example.game.render.SpaceLabelCandidate
import com.example.game.render.SpaceLabelKind
import com.example.game.sim.BuildInfo
import com.example.game.sim.GamePhase
import com.example.game.sim.PlaceholderTuning
import com.example.game.sim.SpaceCatalog
import com.example.ui.HudTokens
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

/**
 * Build 1.0.28 — Mobile HUD Part 1 Completion Fix tests.
 * Verifies documented display rollback (1.0.28) with monotonic versionCode (1031),
 * Ground/Space transition exclusivity, Status drawer row uniqueness & scroll clipping,
 * Space destination panel vs zoom stack exclusion, TRAVEL single-tap valid/invalid feedback,
 * Space label priority/suppression across zoom bands, and safety regressions.
 *
 * NOTE: Visual overlap, ghost-frame feel, readability, and touch feel remain DEVICE-UNVERIFIED
 * until owner video/screenshot recording.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Build1028Part1CompletionTest {

    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun resolveAppFile(relative: String): File =
        File(relative).takeIf { it.exists() } ?: File("app/$relative")

    private fun resolveRootFile(relative: String): File {
        val candidate = File("..").resolve(relative)
        return if (candidate.exists()) candidate else File(relative)
    }

    @Test
    fun versionRollback_display1028_monotonicCode1031_historyPreservedInReadme() {
        assertEquals(BuildConfig.VERSION_NAME, BuildInfo.versionName)
        assertEquals(BuildConfig.VERSION_CODE, BuildInfo.versionCode)
        assertEquals("1.0.28", BuildInfo.versionName)
        assertEquals(1031, BuildInfo.versionCode)
        assertTrue("versionCode must strictly exceed interim 1.0.30 code (1030)", BuildInfo.versionCode > 1030)
        assertEquals("Build 1.0.28", BuildInfo.displayVersion)
        assertEquals("BUILD 1.0.28", BuildInfo.badgeVersion)
        assertEquals("BUILD 1.0.28", BuildInfo.uppercaseVersion)
        assertEquals("Build 1.0.28", PlaceholderTuning.BUILD_VERSION)

        val readme = resolveRootFile("README.md").readText()
        val expectedNote = "1.0.28 Part 1 originally shipped with HUD faults; interim 1.0.29/1.0.30 fix builds corrected errors; completion build returns display to 1.0.28 with monotonic versionCode. History preserved, not erased."
        assertTrue("README must contain required version-history note", readme.contains(expectedNote))
        assertTrue("README must document versionCode = 1031", readme.contains("versionCode = 1031"))

        val gradle = resolveAppFile("build.gradle.kts").readText()
        val strings = resolveAppFile("src/main/res/values/strings.xml").readText()
        val metadata = resolveRootFile("metadata.json").readText()
        assertTrue(gradle.contains("""versionName = "1.0.28"""") && gradle.contains("versionCode = 1031"))
        assertTrue(strings.contains("BUILD 1.0.28") && strings.contains("Build 1.0.28"))
        assertTrue(metadata.contains("Build 1.0.28") && metadata.contains(""""name": "Paratelevore""""))
        listOf(gradle, strings, metadata).forEach { content ->
            assertFalse("Active file must not show interim 1.0.29", content.contains("1.0.29"))
            assertFalse("Active file must not show interim 1.0.30", content.contains("1.0.30"))
        }
    }

    @Test
    fun transitionExclusivity_groundSpaceSwitchClearsOverlaysInstantly() {
        val vm = GameViewModel()
        vm.startSlice1()
        vm.toggleBuildMenu()
        assertTrue(vm.uiState.value.showBuildMenu)

        // Ground -> Space closes build menu and keeps destination panel collapsed
        vm.toggleSpaceView()
        assertEquals(ViewLayer.SPACE, vm.uiState.value.viewLayer)
        assertFalse(vm.uiState.value.showBuildMenu)
        assertFalse(vm.uiState.value.showSpaceDestPanel)

        // Open dest panel in Space, switch back to Ground -> dest panel closes immediately
        vm.toggleSpaceDestPanel()
        assertTrue(vm.uiState.value.showSpaceDestPanel)
        vm.toggleSpaceView()
        assertEquals(ViewLayer.PLANET, vm.uiState.value.viewLayer)
        assertFalse(vm.uiState.value.showSpaceDestPanel)

        assertFalse(HudTokens.isDrawerOpenAfterViewSwitch())
        assertFalse(HudTokens.isDestPanelOpenAfterViewSwitch())

        // Zero AnimatedVisibility transition ghosts left in GameHudScreen
        val hud = resolveAppFile("src/main/java/com/example/ui/GameHudScreen.kt").readText()
        assertFalse("GameHudScreen must unmount HUD layers instantly without AnimatedVisibility", hud.contains("AnimatedVisibility"))
        assertTrue("Drawer state must key synchronously on inSpace", hud.contains("rememberSaveable(inSpace)"))
    }

    @Test
    fun statusDrawer_uniqueCanonicalRowsAndClippedScrollBounds() {
        val groundRows = HudTokens.drawerRowSpecs(inSpace = false)
        val spaceRows = HudTokens.drawerRowSpecs(inSpace = true)

        assertEquals(groundRows.size, groundRows.map { it.key }.toSet().size)
        assertEquals(groundRows.size, groundRows.map { it.label }.toSet().size)
        assertEquals(spaceRows.size, spaceRows.map { it.key }.toSet().size)
        assertEquals(spaceRows.size, spaceRows.map { it.label }.toSet().size)
        assertTrue(groundRows.any { it.key == "force_army" })
        assertTrue(spaceRows.any { it.key == "force_fleet" })

        val topBar = resolveAppFile("src/main/java/com/example/ui/HudTopBar.kt").readText()
        assertTrue("Drawer outer container must clip to shape", topBar.contains(".clip(shape)"))
        assertTrue("Drawer scroll body must use clipToBounds", topBar.contains(".clipToBounds()"))
        assertTrue("Drawer scroll body must constrain height with weight(1f, fill = false)", topBar.contains(".weight(1f, fill = false)"))
        assertTrue("Drawer rows must iterate canonical unique keys", topBar.contains("HudTokens.drawerRowSpecs(inSpace)"))
    }

    @Test
    fun spaceDestPanelAndZoomStack_mutuallyExclusiveAndClearOfBarAndDock() {
        assertTrue(HudTokens.shouldShowSpaceZoomStack(isStatusDrawerOpen = false, isSpaceDestPanelOpen = false))
        assertFalse(HudTokens.shouldShowSpaceZoomStack(isStatusDrawerOpen = true, isSpaceDestPanelOpen = false))
        assertFalse(HudTokens.shouldShowSpaceZoomStack(isStatusDrawerOpen = false, isSpaceDestPanelOpen = true))
        assertFalse(HudTokens.shouldShowSpaceZoomStack(isStatusDrawerOpen = true, isSpaceDestPanelOpen = true))

        val topClearance = HudTokens.topBarClearance(HudTokens.classifyWindow(800f, 360f)).value
        val zoomTop = HudTokens.spaceZoomClearanceTopDp(topClearance)
        assertTrue("Zoom strip must sit strictly below 48dp collapsed planet bar", zoomTop >= topClearance + 48f)

        val panelMaxNoSel = HudTokens.spaceDestPanelMaxHeightDp(usableHeightDp = 360f, topBarClearanceDp = topClearance, hasSelection = false)
        val panelMaxWithSel = HudTokens.spaceDestPanelMaxHeightDp(usableHeightDp = 360f, topBarClearanceDp = topClearance, hasSelection = true)
        assertTrue("Panel height must stay capped at <= 228dp", panelMaxNoSel <= 228f && panelMaxWithSel <= 228f)
        assertTrue("Panel height must tighten when contextual selection bar is visible", panelMaxWithSel < panelMaxNoSel)
        assertTrue(
            "Panel bottom edge must stay clear of bottom dock",
            zoomTop + panelMaxNoSel + HudTokens.BOTTOM_DOCK_HEIGHT_DP <= 360f,
        )
    }

    @Test
    fun travelTap_validStartsImmediateFadeAndClosesPanel_invalidReportsHonestReason() {
        val vm = GameViewModel()
        vm.startSlice1()
        vm.toggleSpaceView()

        // Invalid destination ID produces honest toast, never silent
        vm.travelOrLandAtLocation("unknown_world_id")
        assertEquals("DESTINATION UNAVAILABLE", vm.uiState.value.orderToast)

        // Valid current-world LAND/TRAVEL opens fade synchronously on tap frame & closes panel
        val activeId = vm.uiState.value.snapshot.spaceState.activeLocationId
        vm.toggleSpaceDestPanel()
        assertTrue(vm.uiState.value.showSpaceDestPanel)
        vm.travelOrLandAtLocation(activeId)
        assertFalse("Destination panel must close immediately on travel", vm.uiState.value.showSpaceDestPanel)
        assertTrue("Transition fade must appear on tap frame", vm.uiState.value.transitionAlpha > 0f)

        // Second tap during active transition reports TRANSIT IN PROGRESS cleanly
        vm.travelOrLandAtLocation(activeId)
        assertEquals("TRANSIT IN PROGRESS", vm.uiState.value.orderToast)

        // Advance through transition so state resets cleanly
        testDispatcher.scheduler.advanceTimeBy(3000L)
        testDispatcher.scheduler.runCurrent()
        assertEquals(0f, vm.uiState.value.transitionAlpha, 0.001f)

        // Distant world with NO fleet present -> honest SEND FLEET or locked reason (never fake countdown)
        vm.toggleSpaceView()
        val remoteId = SpaceCatalog.ID_DESERT
        vm.travelOrLandAtLocation(remoteId)
        assertEquals(0f, vm.uiState.value.transitionAlpha, 0.001f)
        assertNotEquals("", vm.uiState.value.orderToast.orEmpty())
    }

    @Test
    fun spaceLabels_farMidClosePriorityAndDeduplication() {
        assertEquals(1.05f, SpaceControlsMath.SPACE_LABEL_FAR_MAX_ZOOM, 0.001f)
        assertEquals(1.35f, SpaceControlsMath.SPACE_LABEL_CLOSE_MIN_ZOOM, 0.001f)

        val candidates = listOf(
            SpaceLabelCandidate("eta", SpaceLabelKind.SELECTED_FLEET, "Desert · ETA 4s", null, 500f, 300f, 110f, 18f, 0xFFE6F4A8L, dedupKey = "eta"),
            SpaceLabelCandidate("planet_1", SpaceLabelKind.PLANET_NAME, "Jungle Planet", null, 500f, 300f, 96f, 18f, 0xFFB4CC82L, dedupKey = "planet:jungle"),
            SpaceLabelCandidate("planet_dup", SpaceLabelKind.PLANET_NAME, "Jungle Planet", null, 520f, 305f, 96f, 18f, 0xFFB4CC82L, dedupKey = "planet:jungle_2"),
            SpaceLabelCandidate("fleet_cnt", SpaceLabelKind.FLEET_COUNT, "Fleet 2", null, 500f, 322f, 60f, 16f, 0xFF9BC6E8L, dedupKey = "fc:jungle"),
            SpaceLabelCandidate("ship_sel", SpaceLabelKind.SHIP_NAME_CARGO, "Escort Frigate", null, 500f, 300f, 96f, 16f, 0xFFE6F4A8L, dedupKey = "ship:1", isSelected = true),
            SpaceLabelCandidate("ship_unsel", SpaceLabelKind.SHIP_NAME_CARGO, "Support Ship (2)", null, 500f, 300f, 108f, 16f, 0xFFD5E4E8L, dedupKey = "ship:2", isSelected = false),
        )

        // Default 1.00x (far zone <= 1.05f): planet + fleet count + ETA only; NO ship names
        val farIds = SpaceControlsMath.layoutSpaceLabels(1.00f, 1280f, 720f, candidates).map { it.candidate.id }.toSet()
        assertTrue("eta" in farIds)
        assertTrue("planet_1" in farIds)
        assertFalse("Duplicate planet name must be suppressed", "planet_dup" in farIds)
        assertTrue("fleet_cnt" in farIds)
        assertFalse("ship_sel" in farIds)
        assertFalse("ship_unsel" in farIds)

        // Mid zoom (1.20x): selected ship shown, unselected ship suppressed
        val midIds = SpaceControlsMath.layoutSpaceLabels(1.20f, 1280f, 720f, candidates).map { it.candidate.id }.toSet()
        assertTrue("ship_sel" in midIds)
        assertFalse("ship_unsel" in midIds)

        // Close zoom (1.50x): ship names ahead of planet; redundant fleet count suppressed; zero overlap
        val closePlaced = SpaceControlsMath.layoutSpaceLabels(1.50f, 1280f, 720f, candidates)
        val closeIds = closePlaced.map { it.candidate.id }.toSet()
        assertTrue("ship_sel" in closeIds)
        assertTrue("ship_unsel" in closeIds)
        assertFalse("Redundant FLEET_COUNT must be hidden at close zoom", "fleet_cnt" in closeIds)
        for (i in closePlaced.indices) {
            for (j in i + 1 until closePlaced.size) {
                val a = closePlaced[i]
                val b = closePlaced[j]
                val overlaps = a.left < b.left + b.width && a.left + a.width > b.left &&
                    a.top < b.top + b.height && a.top + a.height > b.top
                assertFalse("Labels ${a.candidate.id} and ${b.candidate.id} overlap", overlaps)
            }
        }
    }

    @Test
    fun safetyRegression_pauseBlocksTravelAndBackgroundFreezesMatch() {
        val vm = GameViewModel()
        vm.startSlice1()
        vm.toggleSpaceView()
        vm.togglePause()
        assertEquals(GamePhase.PAUSED, vm.uiState.value.snapshot.phase)

        vm.travelOrLandAtLocation(vm.uiState.value.snapshot.spaceState.activeLocationId)
        assertEquals(0f, vm.uiState.value.transitionAlpha, 0.001f)
        assertEquals(ViewLayer.SPACE, vm.uiState.value.viewLayer)

        vm.onAppBackgrounded(triggerAutosave = false)
        vm.onAppResumed()
        assertEquals(GamePhase.PAUSED, vm.uiState.value.snapshot.phase)
    }
}
