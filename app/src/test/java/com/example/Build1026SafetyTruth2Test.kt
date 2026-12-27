package com.example

import com.example.game.AppScreen
import com.example.game.GameViewModel
import com.example.game.sim.BuildInfo
import com.example.game.sim.BuildingType
import com.example.game.sim.EntityKind
import com.example.game.sim.Faction
import com.example.game.sim.GamePhase
import com.example.game.sim.GameSimulation
import com.example.game.sim.PlaceholderTuning
import com.example.game.sim.SpaceCatalog
import com.example.game.sim.StaffPriority
import com.example.game.sim.UnitCatalog
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File
import java.nio.file.Files

/**
 * Build 1.0.26 — Safety Truth 2 automated verification suite.
 * Uses existing JUnit + Robolectric test setup only (no extra UI/instrumentation dependencies).
 */
@RunWith(RobolectricTestRunner::class)
class Build1026SafetyTruth2Test {

    private data class DeterministicSimState(
        val phase: GamePhase,
        val supply: Int,
        val credits: Int,
        val powerProduced: Int,
        val powerUsed: Int,
        val civilians: Int,
        val idleCivs: Int,
        val workingCivs: Int,
        val simTimeSec: Float,
        val floodMass: Int,
        val localInfestPct: Int,
        val globalInfestPct: Int,
        val orbitalCooldownSec: Float,
        val selectedCount: Int,
        val selectedIds: List<Int>,
        val entityFingerprints: List<String>,
        val productionFingerprints: List<String>,
        val spaceFingerprints: List<String>,
        val activeLocationId: String,
    )

    private fun extractSim(vm: GameViewModel): GameSimulation {
        val f = GameViewModel::class.java.getDeclaredField("sim").apply { isAccessible = true }
        return f.get(vm) as GameSimulation
    }

    private fun captureState(vm: GameViewModel): DeterministicSimState {
        val sim = extractSim(vm)
        val snap = sim.snapshot()
        return DeterministicSimState(
            phase = snap.phase,
            supply = snap.supply,
            credits = snap.credits,
            powerProduced = snap.powerProduced,
            powerUsed = snap.powerUsed,
            civilians = snap.unscCivilians,
            idleCivs = snap.unscIdleCivilians,
            workingCivs = snap.unscAssignedCivilians,
            simTimeSec = snap.simTimeSec,
            floodMass = snap.floodMass,
            localInfestPct = snap.infestationPercent,
            globalInfestPct = snap.globalInfestationPercent,
            orbitalCooldownSec = snap.orbitalSupportCooldownSec,
            selectedCount = snap.selectedMovableCount,
            selectedIds = sim.entities.filter { it.selected }.map { it.id }.sorted(),
            entityFingerprints = sim.entities.sortedBy { it.id }.map {
                "${it.id}:${it.alive}:${it.selected}:${it.x}:${it.y}:${it.hp}:${it.orderType}:${it.targetX}:${it.targetY}:${it.staffPriority}:${it.controlGroup}"
            },
            productionFingerprints = sim.entities.sortedBy { it.id }
                .filter { it.productionQueue.isNotEmpty() }
                .map { b -> "${b.id}:" + b.productionQueue.joinToString(",") { "${it.id}:${it.progressSec}" } },
            spaceFingerprints = sim.spaceActors.sortedBy { it.id }.map {
                "${it.id}:${it.alive}:${it.selected}:${it.x}:${it.y}:${it.hp}:${it.orderType}:${it.targetLocationId}:${it.targetX}:${it.targetY}:${it.progress}:${it.controlGroup}"
            },
            activeLocationId = snap.activeLocationId,
        )
    }

    @Test
    fun versionConsistency_singleAuthoritativeBuildInfo_noStaleActiveLabels() {
        assertEquals(BuildConfig.VERSION_NAME, BuildInfo.versionName)
        assertEquals(BuildConfig.VERSION_CODE, BuildInfo.versionCode)
        assertEquals("1.0.27", BuildInfo.versionName)
        assertEquals(1027, BuildInfo.versionCode)
        assertEquals("Build 1.0.27", BuildInfo.displayVersion)
        assertEquals("BUILD 1.0.27", BuildInfo.badgeVersion)
        assertEquals("BUILD 1.0.27", BuildInfo.uppercaseVersion)
        assertEquals(BuildInfo.displayVersion, PlaceholderTuning.BUILD_VERSION)

        val rootDir = File("..").takeIf { File(it, "README.md").exists() } ?: File(".")
        val gradle = (File("build.gradle.kts").takeIf { it.exists() } ?: File("app/build.gradle.kts")).readText()
        val strings = (File("src/main/res/values/strings.xml").takeIf { it.exists() } ?: File("app/src/main/res/values/strings.xml")).readText()
        val readme = File(rootDir, "README.md").readText()
        val metadata = File(rootDir, "metadata.json").readText()
        val menu = (File("src/main/java/com/example/ui/MainMenuScreen.kt").takeIf { it.exists() } ?: File("app/src/main/java/com/example/ui/MainMenuScreen.kt")).readText()
        val hud = (File("src/main/java/com/example/ui/GameHudScreen.kt").takeIf { it.exists() } ?: File("app/src/main/java/com/example/ui/GameHudScreen.kt")).readText()
        val settings = (File("src/main/java/com/example/ui/SettingsDialog.kt").takeIf { it.exists() } ?: File("app/src/main/java/com/example/ui/SettingsDialog.kt")).readText()
        val refs = (File("src/main/java/com/example/ui/ReferenceScreens.kt").takeIf { it.exists() } ?: File("app/src/main/java/com/example/ui/ReferenceScreens.kt")).readText()

        assertTrue(gradle.contains("""versionName = "1.0.27""""))
        assertTrue(gradle.contains("versionCode = 1027"))
        assertTrue(strings.contains("BUILD 1.0.27"))
        assertTrue(strings.contains("Build 1.0.27"))
        assertTrue(readme.contains("Build 1.0.27") && readme.contains("versionCode = 1027"))
        assertTrue(metadata.contains("Build 1.0.27"))

        // All active UI screens derive from BuildInfo
        assertTrue(menu.contains("text = BuildInfo.displayVersion"))
        assertTrue(hud.contains("text = BuildInfo.displayVersion"))
        assertTrue(hud.contains("PAUSED · \${BuildInfo.uppercaseVersion}"))
        assertTrue(settings.contains("SETTINGS · \${BuildInfo.uppercaseVersion}"))
        assertTrue(refs.contains("HOW TO PLAY · \${BuildInfo.uppercaseVersion}"))

        // Zero stale hardcoded Build 1.0.x literals in active UI source or build/resource/metadata files
        val staleRegex = Regex("""1\.0\.(23|24|25)|1023|1024|1025""")
        listOf(gradle, strings, metadata).forEach { content ->
            assertFalse("Stale version found in active config/resource: $content", staleRegex.containsMatchIn(content))
        }
        val hardcodeBuildLiteral = Regex("""["'](?:Build|BUILD)\s+1\.0\.\d+["']""")
        listOf(menu, hud, settings, refs).forEach { src ->
            assertFalse("Independent hardcoded Build literal found in UI source", hardcodeBuildLiteral.containsMatchIn(src))
        }
    }

    @Test
    fun pauseInputSuppression_blocksSelectionCameraOrdersAndTicks_pauseControlsWork() {
        val vm = GameViewModel()
        vm.startSlice1()
        val sim = extractSim(vm)

        val hq = sim.entities.first { it.alive && it.buildingType == BuildingType.HQ }
        val barracks = sim.placeBuilding(BuildingType.BARRACKS, hq.x + 192f, hq.y - 128f)!!
        sim.clearSelection()
        val marines = sim.entities.filter { it.alive && it.faction == Faction.UNSC && it.kind == EntityKind.MARINE_SQUAD }.take(2)
        marines.forEach { it.selected = true }
        val expectedSelectedIds = marines.map { it.id }.sorted()
        assertEquals(2, expectedSelectedIds.size)

        // Pause in foreground
        vm.togglePause()
        assertEquals(GamePhase.PAUSED, vm.uiState.value.snapshot.phase)
        assertFalse("Foreground pause must stop sim loop", vm.isSimLoopActiveForTest())

        val stateBefore = captureState(vm)
        val cameraBefore = vm.uiState.value.camera
        val spaceCamBefore = vm.uiState.value.spaceCameraX to vm.uiState.value.spaceCameraY
        val viewLayerBefore = vm.uiState.value.viewLayer
        val modeBefore = vm.uiState.value.mode
        val speedBefore = vm.uiState.value.speedMultiplier

        // Attempt EVERY gameplay input while paused (ViewModel layer)
        vm.onMapTap(hq.x, hq.y)
        vm.onBoxSelect(0f, 0f, 3200f, 3200f)
        vm.selectAllArmy()
        vm.selectAllCivilians()
        vm.selectAllSpaceFleet()
        vm.clearCurrentSelection()
        vm.assignGroup(1)
        vm.selectGroup(1)
        vm.toggleBoxSelectMode()
        vm.toggleBuildMenu()
        vm.startBuildGhost(BuildingType.MINE)
        vm.moveBuildGhost(hq.x + 128f, hq.y + 128f)
        vm.confirmBuildGhost()
        vm.cancelBuildGhost()
        vm.queueUnit(barracks.id, UnitCatalog.BARRACKS_UNITS.first())
        vm.staffBuildingPlus(barracks.id)
        vm.staffBuildingMinus(barracks.id)
        vm.setBuildingStaffPriority(barracks.id, StaffPriority.OFF)
        vm.demolishBuilding(barracks.id)
        vm.orderAttackNest()
        vm.orderClaimNearest()
        vm.orderHold()
        vm.togglePatrolMode()
        vm.orderEscort()
        vm.toggleOrbitalSupportMode()
        vm.cancelOrbitalSupportMode()
        vm.orderEmbarkToTransport()
        vm.travelOrLandAtLocation(SpaceCatalog.ID_DESERT)
        vm.toggleSpaceView()
        vm.selectSpaceLocation(SpaceCatalog.ID_RING)
        vm.startSetSpaceRally()
        vm.onSpaceTap(200f, 200f)
        vm.onSpaceBoxSelect(0f, 0f, 1800f, 1080f)
        vm.panCamera(250f, -180f)
        vm.panSpaceCamera(300f, 200f)
        vm.zoomIn()
        vm.zoomOut()
        vm.zoomCamera(2.0f)
        vm.jumpToHq()
        vm.jumpToColony()
        vm.jumpToNest()
        vm.jumpCameraTo(1500f, 1500f)
        vm.resetZoom()
        vm.cycleSpeed()

        // Also hammer GameSimulation selection methods directly
        assertNull(sim.selectAt(hq.x, hq.y))
        assertEquals(0, sim.selectBox(0f, 0f, 3200f, 3200f))
        sim.selectAllArmy()
        sim.selectAllCivilians()
        sim.clearSelection()
        assertEquals(0, sim.assignControlGroup(1))
        assertEquals(0, sim.selectControlGroup(1))
        assertNull(sim.selectSpaceActorAt(100f, 100f))
        assertEquals(0, sim.selectSpaceBox(0f, 0f, 1800f, 1080f))
        assertEquals(0, sim.selectAllSpaceFleet())
        sim.clearSpaceSelection()
        assertEquals(0, sim.assignSpaceControlGroup(1))
        assertEquals(0, sim.selectSpaceGroup(1))
        sim.selectStrategicLocation(SpaceCatalog.ID_RING)

        // Advance deterministic clock while paused in foreground (Addendum #1)
        val t0 = 1_000_000_000L
        repeat(60) { i -> vm.stepFrame(t0 + i * 33_333_333L) }

        val stateAfter = captureState(vm)
        assertEquals("Exact simulation state must be unchanged while paused", stateBefore, stateAfter)
        assertEquals(expectedSelectedIds, stateAfter.selectedIds)
        assertEquals(cameraBefore, vm.uiState.value.camera)
        assertEquals(spaceCamBefore, vm.uiState.value.spaceCameraX to vm.uiState.value.spaceCameraY)
        assertEquals(viewLayerBefore, vm.uiState.value.viewLayer)
        assertEquals(modeBefore, vm.uiState.value.mode)
        assertEquals(speedBefore, vm.uiState.value.speedMultiplier)

        // Pause menu controls remain operational
        vm.openSettingsDialog()
        assertTrue(vm.uiState.value.showSettingsDialog)
        vm.closeSettingsDialog()
        assertFalse(vm.uiState.value.showSettingsDialog)
        assertEquals(GamePhase.PAUSED, vm.uiState.value.snapshot.phase)

        vm.requestReturnToMenu()
        assertTrue(vm.uiState.value.showExitConfirmDialog)
        vm.cancelReturnToMenu()
        assertFalse(vm.uiState.value.showExitConfirmDialog)

        vm.requestRetryMatch()
        assertTrue(vm.uiState.value.showRetryConfirmDialog)
        vm.cancelRetryMatch()
        assertFalse(vm.uiState.value.showRetryConfirmDialog)

        // Explicit Resume works
        vm.togglePause()
        assertEquals(GamePhase.PLAYING, vm.uiState.value.snapshot.phase)
        assertTrue(vm.isSimLoopActiveForTest())
    }

    @Test
    fun backgroundLifecycleFreeze_exactStateEqualityAcross10MinClockJump_separateAutosave_explicitResume() = runBlocking {
        val saveDir = Files.createTempDirectory("vh_1026_bg_test").toFile()
        try {
            val vm = GameViewModel()
            vm.attachSaveDirectory(saveDir)
            vm.startSlice1()
            val sim = extractSim(vm)

            // Queue a unit so production state is also captured in snapshot
            val hq = sim.entities.first { it.alive && it.buildingType == BuildingType.HQ }
            val barracks = sim.placeBuilding(BuildingType.BARRACKS, hq.x + 192f, hq.y - 128f)!!
            assertTrue(sim.queueUnit(barracks.id, UnitCatalog.BARRACKS_UNITS.first()))

            // Step deterministically while PLAYING so simTime > 0
            var clockNs = 10_000_000_000L
            repeat(20) {
                vm.stepFrame(clockNs)
                clockNs += 33_333_333L
            }
            assertTrue("Match must have advanced before backgrounding", sim.snapshot().simTimeSec > 0f)

            // Save manual slot first and confirm autosave never overwrites it
            assertTrue(vm.saveGame())
            vm.flushPendingSaves()
            val manualFile = File(saveDir, GameViewModel.MANUAL_SAVE_FILE_NAME)
            val autoFile = File(saveDir, GameViewModel.AUTOSAVE_FILE_NAME)
            val manualBytesBefore = manualFile.readText()
            assertTrue(manualFile.exists() && manualBytesBefore.isNotEmpty())
            assertFalse(autoFile.exists())

            val beforeBg = captureState(vm)

            // Background lifecycle transition
            vm.onAppBackgrounded(triggerAutosave = true)
            vm.flushPendingSaves()
            assertEquals(GamePhase.PAUSED, vm.uiState.value.snapshot.phase)
            assertFalse("Backgrounding must cancel sim loop", vm.isSimLoopActiveForTest())
            assertTrue("Autosave file must be written", autoFile.exists() && autoFile.length() > 0L)
            assertEquals("Manual save must remain untouched", manualBytesBefore, manualFile.readText())

            // Simulate 10 full minutes of wall-clock time passing while backgrounded
            val tenMinutesNs = 600L * 1_000_000_000L
            clockNs += tenMinutesNs
            repeat(30) {
                vm.stepFrame(clockNs)
                clockNs += 16_000_000L
            }

            // Return to app — must remain PAUSED with exact state equality (no catch-up!)
            vm.onAppResumed()
            assertEquals(GamePhase.PAUSED, vm.uiState.value.snapshot.phase)
            assertFalse("Returning from background must NOT restart sim loop automatically", vm.isSimLoopActiveForTest())
            val afterReturn = captureState(vm)
            assertEquals(
                "All simulation values must match exactly (excluding phase PLAYING->PAUSED)",
                beforeBg.copy(phase = GamePhase.PAUSED),
                afterReturn,
            )

            // Even advancing clock after resume before explicit Resume button produces zero ticks
            clockNs += 5_000_000_000L
            repeat(15) {
                vm.stepFrame(clockNs)
                clockNs += 33_333_333L
            }
            assertEquals(beforeBg.copy(phase = GamePhase.PAUSED), captureState(vm))

            // Explicit Resume starts simulation cleanly WITHOUT catching up the 10-minute gap
            val timeBeforeResume = sim.snapshot().simTimeSec
            vm.togglePause()
            assertEquals(GamePhase.PLAYING, vm.uiState.value.snapshot.phase)
            assertTrue(vm.isSimLoopActiveForTest())
            // First frame primes clock (0 dt), next frames advance normally
            vm.stepFrame(clockNs)
            clockNs += 33_333_333L
            vm.stepFrame(clockNs)
            clockNs += 33_333_333L
            vm.stepFrame(clockNs)
            val timeAfterResume = sim.snapshot().simTimeSec
            val delta = timeAfterResume - timeBeforeResume
            assertTrue("Simulation must resume advancing after explicit Resume (delta=$delta)", delta > 0f)
            assertTrue("Must have ZERO wall-clock catch-up jump after Resume (delta=$delta)", delta < 0.2f)
        } finally {
            saveDir.deleteRecursively()
        }
    }

    @Test
    fun retryConfirmation_preservesState_cancelAndBackSafe_doubleTapResetsOnceOnly() {
        val vm = GameViewModel()
        vm.startSlice1()
        val sim = extractSim(vm)
        val initialSeed = vm.uiState.value.snapshot.worldSeed

        // Advance simulation and select a unit so state is clearly non-initial
        var clockNs = 5_000_000_000L
        repeat(15) {
            vm.stepFrame(clockNs)
            clockNs += 33_333_333L
        }
        val marine = sim.entities.first { it.alive && it.faction == Faction.UNSC && it.kind == EntityKind.MARINE_SQUAD }
        marine.selected = true
        vm.togglePause()
        assertEquals(GamePhase.PAUSED, vm.uiState.value.snapshot.phase)

        val stateBeforeRetry = captureState(vm)

        // Direct confirm without opening dialog must do nothing
        vm.confirmRetryMatch()
        assertEquals(stateBeforeRetry, captureState(vm))
        assertEquals(initialSeed, vm.uiState.value.snapshot.worldSeed)

        // Step 1: Open Retry confirmation — match state untouched
        vm.requestRetryMatch()
        assertTrue(vm.uiState.value.showRetryConfirmDialog)
        assertEquals(GamePhase.PAUSED, vm.uiState.value.snapshot.phase)
        assertEquals(stateBeforeRetry, captureState(vm))

        // Cancel returns to Pause unchanged
        vm.cancelRetryMatch()
        assertFalse(vm.uiState.value.showRetryConfirmDialog)
        assertEquals(AppScreen.GAME, vm.uiState.value.screen)
        assertEquals(GamePhase.PAUSED, vm.uiState.value.snapshot.phase)
        assertEquals(stateBeforeRetry, captureState(vm))

        // Back dismisses Retry confirmation back to Pause without exiting or resetting
        vm.requestRetryMatch()
        assertTrue(vm.uiState.value.showRetryConfirmDialog)
        vm.navigateBack()
        assertFalse(vm.uiState.value.showRetryConfirmDialog)
        assertEquals(AppScreen.GAME, vm.uiState.value.screen)
        assertEquals(GamePhase.PAUSED, vm.uiState.value.snapshot.phase)
        assertEquals(stateBeforeRetry, captureState(vm))

        // Confirm resets once; repeated second tap is a no-op (double-tap guard)
        vm.requestRetryMatch()
        vm.confirmRetryMatch()
        val seedAfterFirstConfirm = vm.uiState.value.snapshot.worldSeed
        assertFalse(vm.uiState.value.showRetryConfirmDialog)
        assertEquals(AppScreen.GAME, vm.uiState.value.screen)
        assertEquals(GamePhase.PLAYING, vm.uiState.value.snapshot.phase)
        assertEquals(0f, vm.uiState.value.snapshot.simTimeSec, 0.0001f)
        assertNotEquals("Retry should initialize a fresh match seed", initialSeed, seedAfterFirstConfirm)

        vm.confirmRetryMatch()
        assertEquals("Second rapid confirm tap must NOT trigger a second reset", seedAfterFirstConfirm, vm.uiState.value.snapshot.worldSeed)
    }
}
