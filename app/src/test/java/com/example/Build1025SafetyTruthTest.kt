package com.example

import com.example.game.AppScreen
import com.example.game.GameViewModel
import com.example.game.sim.BuildingType
import com.example.game.sim.EntityKind
import com.example.game.sim.Faction
import com.example.game.sim.GamePhase
import com.example.game.sim.GameSimulation
import com.example.game.sim.OrbitalOrderResult
import com.example.game.sim.OrderType
import com.example.game.sim.PlaceholderTuning
import com.example.game.sim.SafeSaveWriter
import com.example.game.sim.SpaceCatalog
import com.example.game.sim.StaffPriority
import com.example.game.sim.UnitCatalog
import kotlinx.coroutines.asCoroutineDispatcher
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
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicReference

/**
 * Build 1.0.25 — Safety Truth tests covering:
 * - Item 0: Version label truth (Build 1.0.25 / 1025 everywhere, live dynamic menu+HUD labels)
 * - Item 1: Pause blocks all player orders in sim & ViewModel; overlays consume touches
 * - Item 2: Pause Retry confirmation dialog (cancel returns Pause, confirm restarts)
 * - Item 3: Separate autosave file (new game + background cannot destroy manual save)
 * - Item 11: Safe atomic save write off main thread (no delete-then-rename gap, crash preserves prior save)
 * - Background recheck: onAppBackgrounded pauses & stays paused on onAppResumed with zero resource/time jump
 */
@RunWith(RobolectricTestRunner::class)
class Build1025SafetyTruthTest {

    @Test
    fun item0_versionLabelsAllSyncedTo1025AndOverlaysConsumeTouches() {
        assertEquals("Build 1.0.28", PlaceholderTuning.BUILD_VERSION)
        val rootDir = File("..").takeIf { File(it, "README.md").exists() } ?: File(".")
        val gradle = (File("build.gradle.kts").takeIf { it.exists() } ?: File("app/build.gradle.kts")).readText()
        val strings = (File("src/main/res/values/strings.xml").takeIf { it.exists() } ?: File("app/src/main/res/values/strings.xml")).readText()
        val readme = File(rootDir, "README.md").readText()
        val metadata = File(rootDir, "metadata.json").readText()
        val menu = (File("src/main/java/com/example/ui/MainMenuScreen.kt").takeIf { it.exists() } ?: File("app/src/main/java/com/example/ui/MainMenuScreen.kt")).readText()
        val hud = (File("src/main/java/com/example/ui/GameHudScreen.kt").takeIf { it.exists() } ?: File("app/src/main/java/com/example/ui/GameHudScreen.kt")).readText()
        val settings = (File("src/main/java/com/example/ui/SettingsDialog.kt").takeIf { it.exists() } ?: File("app/src/main/java/com/example/ui/SettingsDialog.kt")).readText()

        assertTrue(gradle.contains("""versionName = "1.0.28""""))
        assertTrue(gradle.contains("versionCode = 1028"))
        assertTrue(strings.contains("BUILD 1.0.28"))
        assertTrue(strings.contains("Build 1.0.28"))
        assertTrue(readme.contains("Build 1.0.28") && readme.contains("versionCode = 1028"))
        assertTrue(metadata.contains("Build 1.0.28"))

        // Zero stale 1.0.23/1.0.24/1.0.25 active labels
        listOf(gradle, strings, metadata).forEach { content ->
            assertFalse("Stale 1.0.23 found", content.contains("1.0.23") || content.contains("1023"))
            assertFalse("Stale 1.0.24 found", content.contains("1.0.24") || content.contains("1024"))
            assertFalse("Stale 1.0.25 found", content.contains("1.0.25") || content.contains("1025"))
        }

        // Dynamic live version rendering on menu, HUD, Pause, & Settings
        assertTrue(menu.contains("text = BuildInfo.displayVersion"))
        assertTrue(hud.contains("text = BuildInfo.displayVersion"))
        assertTrue(settings.contains("BuildInfo.uppercaseVersion"))

        // All blocking overlays consume background touches
        assertTrue(settings.contains("consumeBackgroundTouches()"))
        assertTrue(hud.contains("pause_overlay"))
        assertTrue(hud.contains("end_state_overlay"))
        assertTrue(hud.contains("travel_transition_overlay"))
        assertTrue(hud.contains("pause_retry_button"))
    }

    @Test
    fun item1_pausedSimulationRejectsAllPlayerOrdersWithZeroStateChange() {
        val sim = GameSimulation(seed = 102501)
        sim.startGame()
        val hq = sim.entities.first { it.alive && it.buildingType == BuildingType.HQ }
        val barracks = sim.placeBuilding(BuildingType.BARRACKS, hq.x + 192f, hq.y - 128f)!!
        val marine = sim.entities.first { it.alive && it.faction == Faction.UNSC && it.kind == EntityKind.MARINE_SQUAD }
        marine.selected = true
        sim.selectAllSpaceFleet()

        sim.pauseGame()
        assertEquals(GamePhase.PAUSED, sim.phase)

        val supplyBefore = sim.supply
        val creditsBefore = sim.credits
        val entitiesBefore = sim.entities.size
        val marineXBefore = marine.x
        val marineYBefore = marine.y
        val marineOrderBefore = marine.orderType
        val queueBefore = barracks.productionQueue.size
        val rallyXBefore = barracks.rallyX
        val rallyYBefore = barracks.rallyY
        val priorityBefore = barracks.staffPriority
        val spaceOrdersBefore = sim.spaceActors.map { it.id to it.orderType }
        val orbitalBefore = sim.snapshot().orbitalSupportCooldownSec

        // Wall placement, building, demolish, production, rally, staff
        assertNull(sim.placeBuilding(BuildingType.WALL, hq.x + 96f, hq.y + 96f))
        assertNull(sim.placeBuilding(BuildingType.MINE, hq.x - 192f, hq.y - 128f))
        assertFalse(sim.demolishBuilding(barracks.id).removed)
        assertFalse(sim.queueUnit(barracks.id, UnitCatalog.BARRACKS_UNITS.first()))
        sim.setRallyPoint(barracks.id, 100f, 100f)
        assertEquals(0, sim.setBuildingStaffPriority(barracks.id, StaffPriority.OFF).changed)
        assertEquals(0, sim.staffBuildingPlus(barracks.id).changed)
        assertEquals(0, sim.staffBuildingMinus(barracks.id).changed)
        assertEquals(0, sim.staffSelectedOrIdleWithResult().changed)

        // Move, attack, hold, patrol, escort, claim, orbital strike, embark
        sim.issueOrderAt(hq.x + 400f, hq.y - 400f)
        assertFalse(sim.orderSelectedAttackNest())
        assertFalse(sim.orderSelectedClaimNearest())
        sim.orderSelectedHold()
        assertFalse(sim.orderSelectedPatrol(900f, 900f))
        assertFalse(sim.orderSelectedEscort())
        assertTrue(sim.orderOrbitalSupportWithResult(800f, 800f) is OrbitalOrderResult.Invalid)
        assertTrue(sim.orderSelectedEmbark().contains("PAUSED"))

        // Space orders, fleet, convoy, strike, travel
        assertTrue(sim.orderSpaceMove(100f, 100f).contains("PAUSED"))
        assertFalse(sim.orderSpaceAttackNearest())
        assertFalse(sim.orderSpaceHold())
        assertFalse(sim.orderSpacePatrol(200f, 200f))
        assertFalse(sim.orderSpaceEscort())
        assertFalse(sim.orderSpaceDockAt(SpaceCatalog.ID_DESERT))
        assertFalse(sim.setSpaceRallyPoint(SpaceCatalog.ID_DESERT, 120f, 120f))
        assertFalse(sim.orderFleetToLocation(SpaceCatalog.ID_DESERT))
        assertFalse(sim.reinforceOrbitalDefense(SpaceCatalog.ID_JUNGLE))
        assertFalse(sim.sendTransportConvoyWithResult(SpaceCatalog.ID_DESERT).ok)
        assertFalse(sim.sendFleetStrikeWithResult(SpaceCatalog.ID_RING).ok)
        assertFalse(sim.travelToLocation(SpaceCatalog.ID_DESERT))

        // Assert zero state changed
        assertEquals(supplyBefore, sim.supply, 0.0001f)
        assertEquals(creditsBefore, sim.credits, 0.0001f)
        assertEquals(entitiesBefore, sim.entities.size)
        assertEquals(marineXBefore, marine.x, 0.0001f)
        assertEquals(marineYBefore, marine.y, 0.0001f)
        assertEquals(marineOrderBefore, marine.orderType)
        assertEquals(queueBefore, barracks.productionQueue.size)
        assertEquals(rallyXBefore, barracks.rallyX, 0.0001f)
        assertEquals(rallyYBefore, barracks.rallyY, 0.0001f)
        assertEquals(priorityBefore, barracks.staffPriority)
        assertEquals(spaceOrdersBefore, sim.spaceActors.map { it.id to it.orderType })
        assertEquals(orbitalBefore, sim.snapshot().orbitalSupportCooldownSec, 0.0001f)
    }

    @Test
    fun item2_pauseRetryOpensConfirm_cancelReturnsPause_confirmRestarts() {
        val vm = GameViewModel()
        vm.startSlice1()
        val initialSeed = vm.uiState.value.snapshot.worldSeed

        vm.togglePause()
        assertEquals(GamePhase.PAUSED, vm.uiState.value.snapshot.phase)

        vm.requestRetryMatch()
        assertTrue(vm.uiState.value.showRetryConfirmDialog)
        assertEquals(GamePhase.PAUSED, vm.uiState.value.snapshot.phase)

        // Back button cancels retry dialog back to Pause
        vm.navigateBack()
        assertFalse(vm.uiState.value.showRetryConfirmDialog)
        assertEquals(GamePhase.PAUSED, vm.uiState.value.snapshot.phase)
        assertEquals(initialSeed, vm.uiState.value.snapshot.worldSeed)

        // Explicit cancel also returns Pause unchanged
        vm.requestRetryMatch()
        vm.cancelRetryMatch()
        assertFalse(vm.uiState.value.showRetryConfirmDialog)
        assertEquals(GamePhase.PAUSED, vm.uiState.value.snapshot.phase)
        assertEquals(initialSeed, vm.uiState.value.snapshot.worldSeed)

        // Confirm restarts match in PLAYING
        vm.requestRetryMatch()
        vm.confirmRetryMatch()
        assertFalse(vm.uiState.value.showRetryConfirmDialog)
        assertEquals(AppScreen.GAME, vm.uiState.value.screen)
        assertEquals(GamePhase.PLAYING, vm.uiState.value.snapshot.phase)
    }

    @Test
    fun item3_separateAutosave_newGamePlusBackgroundNeverDestroysManualSave() = runBlocking {
        val saveDir = Files.createTempDirectory("vh_sep_save_test").toFile()
        try {
            val vm = GameViewModel()
            vm.attachSaveDirectory(saveDir)
            vm.startSlice1()
            val manualSeed = vm.uiState.value.snapshot.worldSeed

            assertTrue(vm.saveGame())
            vm.flushPendingSaves()

            val manualFile = File(saveDir, GameViewModel.MANUAL_SAVE_FILE_NAME)
            val autoFile = File(saveDir, GameViewModel.AUTOSAVE_FILE_NAME)
            assertTrue(manualFile.exists() && manualFile.length() > 0L)
            assertFalse("Manual save must not touch autosave file", autoFile.exists())
            val manualBytesBefore = manualFile.readText()

            // Start a NEW GAME (different seed) and switch app to background
            vm.startSlice1()
            val newGameSeed = vm.uiState.value.snapshot.worldSeed
            assertNotEquals("New game should roll fresh seed", manualSeed, newGameSeed)

            vm.onAppBackgrounded(triggerAutosave = true)
            vm.flushPendingSaves()

            assertEquals(GamePhase.PAUSED, vm.uiState.value.snapshot.phase)
            assertTrue("Autosave file must exist after backgrounding", autoFile.exists() && autoFile.length() > 0L)
            assertTrue(vm.uiState.value.hasSaveGame)
            assertTrue(vm.uiState.value.hasAutosave)
            assertEquals("Manual save bytes must be 100% untouched after New Game + app switch", manualBytesBefore, manualFile.readText())

            // Returning from background must stay PAUSED without auto-resuming
            vm.onAppResumed()
            assertEquals(GamePhase.PAUSED, vm.uiState.value.snapshot.phase)

            // Continue prioritizes untouched manual save
            vm.continueGame()
            assertEquals(manualSeed, vm.uiState.value.snapshot.worldSeed)
        } finally {
            saveDir.deleteRecursively()
        }
    }

    @Test
    fun item11_safeSaveWriter_atomicReplaceCrashSafe_andRunsOffMainThread() = runBlocking {
        val saveDir = Files.createTempDirectory("vh_atomic_save_test").toFile()
        val ioExecutor = Executors.newSingleThreadExecutor { r -> Thread(r, "vh-save-io-test") }
        try {
            val target = File(saveDir, "save.json")
            SafeSaveWriter.writeAtomic(target, """{"v":1,"state":"valid-old"}""")
            assertEquals("""{"v":1,"state":"valid-old"}""", target.readText())

            // Simulate crash right before atomic replace — previous valid save must remain intact
            var threw = false
            try {
                SafeSaveWriter.writeAtomic(target, """{"v":2,"state":"partial"}""") {
                    throw RuntimeException("simulated crash mid-save")
                }
            } catch (_: RuntimeException) {
                threw = true
            }
            assertTrue(threw)
            assertEquals("""{"v":1,"state":"valid-old"}""", target.readText())
            assertTrue(
                "No orphaned .tmp files may remain after crash",
                saveDir.listFiles()?.none { it.name.endsWith(".tmp") } == true,
            )

            // Successful atomic replace updates content cleanly with zero .tmp files left
            SafeSaveWriter.writeAtomic(target, """{"v":3,"state":"valid-new"}""")
            assertEquals("""{"v":3,"state":"valid-new"}""", target.readText())
            assertTrue(
                saveDir.listFiles()?.none { it.name.endsWith(".tmp") } == true,
            )

            // Verify GameViewModel dispatches save writes off the main thread
            val saveThreadName = AtomicReference<String>("")
            val baseDispatcher = ioExecutor.asCoroutineDispatcher()
            val trackingDispatcher = object : kotlinx.coroutines.CoroutineDispatcher() {
                override fun dispatch(context: kotlin.coroutines.CoroutineContext, block: Runnable) {
                    baseDispatcher.dispatch(context) {
                        saveThreadName.set(Thread.currentThread().name)
                        block.run()
                    }
                }
            }
            val vm = GameViewModel()
            vm.saveDispatcher = trackingDispatcher
            vm.attachSaveDirectory(saveDir)
            vm.startSlice1()
            assertTrue(vm.saveGame())
            vm.flushPendingSaves()

            assertEquals("Save write must run off the main thread", "vh-save-io-test", saveThreadName.get())
            assertNotEquals(Thread.currentThread().name, saveThreadName.get())
        } finally {
            ioExecutor.shutdownNow()
            saveDir.deleteRecursively()
        }
    }

    @Test
    fun backgroundRecheck_openingSettingsAlsoPausesAndBlocksOrders() {
        val vm = GameViewModel()
        vm.startSlice1()
        assertEquals(GamePhase.PLAYING, vm.uiState.value.snapshot.phase)

        vm.openSettingsDialog()
        assertTrue(vm.uiState.value.showSettingsDialog)
        assertEquals("Opening Settings during play must pause simulation", GamePhase.PAUSED, vm.uiState.value.snapshot.phase)

        val supplyBefore = vm.uiState.value.snapshot.supply
        vm.startBuildGhost(BuildingType.MINE)
        assertNull("Build ghost must not start while Settings is open", vm.uiState.value.buildGhost)
        assertEquals(supplyBefore, vm.uiState.value.snapshot.supply)

        vm.closeSettingsDialog()
        assertFalse(vm.uiState.value.showSettingsDialog)
        assertEquals("Closing Settings leaves match safely paused until Resume", GamePhase.PAUSED, vm.uiState.value.snapshot.phase)
    }
}
