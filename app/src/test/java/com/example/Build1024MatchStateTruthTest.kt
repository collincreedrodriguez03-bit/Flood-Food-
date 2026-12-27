package com.example

import com.example.game.AppScreen
import com.example.game.GameViewModel
import com.example.game.sim.EntityKind
import com.example.game.sim.Faction
import com.example.game.sim.GamePhase
import com.example.game.sim.GameSaveCodec
import com.example.game.sim.GameSimulation
import com.example.game.sim.SpaceActorKind
import com.example.game.sim.SpaceCatalog
import com.example.game.sim.SpaceOrderType
import com.example.game.sim.UnitCatalog
import com.example.game.sprites.UnitSpriteId
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File
import java.nio.file.Files

/**
 * Build 1.0.24 — Match State Truth tests for Claude audit items 1, 2, 5, 6, 7.
 */
@RunWith(RobolectricTestRunner::class)
class Build1024MatchStateTruthTest {

    @Test
    fun item1_backDuringRunningMatch_opensPauseNeverExits_andMenuRequiresConfirm() {
        val vm = GameViewModel()
        vm.startSlice1()
        assertEquals(AppScreen.GAME, vm.uiState.value.screen)
        assertEquals(GamePhase.PLAYING, vm.uiState.value.snapshot.phase)

        // Back during running match pauses and stays in match
        vm.navigateBack()
        assertEquals("Back must keep match open", AppScreen.GAME, vm.uiState.value.screen)
        assertEquals("Back must open Pause", GamePhase.PAUSED, vm.uiState.value.snapshot.phase)

        // Second Back while paused still must NOT dump player to menu
        vm.navigateBack()
        assertEquals(AppScreen.GAME, vm.uiState.value.screen)
        assertEquals(GamePhase.PAUSED, vm.uiState.value.snapshot.phase)

        // Menu from Pause shows unsaved progress confirm dialog
        vm.requestReturnToMenu()
        assertTrue(vm.uiState.value.showExitConfirmDialog)
        assertEquals(AppScreen.GAME, vm.uiState.value.screen)

        // Cancel returns to paused match
        vm.cancelReturnToMenu()
        assertFalse(vm.uiState.value.showExitConfirmDialog)
        assertEquals(AppScreen.GAME, vm.uiState.value.screen)
        assertEquals(GamePhase.PAUSED, vm.uiState.value.snapshot.phase)

        // Confirm exits cleanly to Menu
        vm.requestReturnToMenu()
        vm.confirmReturnToMenu()
        assertFalse(vm.uiState.value.showExitConfirmDialog)
        assertEquals(AppScreen.MENU, vm.uiState.value.screen)
    }

    @Test
    fun item2_backgroundStop_pausesImmediatelyAutosavesAndPreventsTimeResourceJump() {
        val saveDir = Files.createTempDirectory("vh_bg_test").toFile()
        try {
            val vm = GameViewModel()
            vm.attachSaveDirectory(saveDir)
            vm.startSlice1()

            val timeBefore = vm.uiState.value.snapshot.simTimeSec
            val supplyBefore = vm.uiState.value.snapshot.supply
            val creditsBefore = vm.uiState.value.snapshot.credits
            val civsBefore = vm.uiState.value.snapshot.unscCivilians

            // Simulate ON_STOP / app backgrounding
            vm.onAppBackgrounded()
            kotlinx.coroutines.runBlocking { vm.flushPendingSaves() }
            assertEquals("Backgrounding must pause immediately", GamePhase.PAUSED, vm.uiState.value.snapshot.phase)
            assertTrue("Backgrounding must write to separate autosave slot", vm.uiState.value.hasAutosave)
            val autosaveFile = File(saveDir, GameViewModel.AUTOSAVE_FILE_NAME)
            val manualSaveFile = File(saveDir, GameViewModel.MANUAL_SAVE_FILE_NAME)
            assertTrue("Autosave file must exist on disk", autosaveFile.exists() && autosaveFile.length() > 0L)
            assertFalse("Background autosave must not create/overwrite manual save slot", manualSaveFile.exists())

            // Advancing simulation while paused after stop must produce zero jump
            val simField = GameViewModel::class.java.getDeclaredField("sim").apply { isAccessible = true }
            val sim = simField.get(vm) as GameSimulation
            repeat(60) { sim.tick(0.05f) }

            val after = sim.snapshot()
            assertEquals("Sim time must not advance while paused after stop", timeBefore, after.simTimeSec, 0.0001f)
            assertEquals("Supply must not jump after stop", supplyBefore, after.supply)
            assertEquals("Credits must not jump after stop", creditsBefore, after.credits)
            assertEquals("Civilians must not jump after stop", civsBefore, after.unscCivilians)
        } finally {
            saveDir.deleteRecursively()
        }
    }

    @Test
    fun item5_paidConvoyDestinationLocked_fleetOrdersBlockRedirect_cargoArrivesDesertOnly() {
        val sim = GameSimulation(seed = 102405)
        sim.startGame()

        val pelican = sim.findTransport()
        assertNotNull(pelican)
        val marine = sim.entities.first { it.alive && it.faction == Faction.UNSC && it.kind == EntityKind.MARINE_SQUAD }
        marine.x = pelican!!.x
        marine.y = pelican.y
        marine.selected = true
        sim.orderSelectedEmbark(pelican.id)
        assertTrue(sim.liftTransportToOrbit(pelican.id))

        val transport = sim.spaceActors.first {
            it.alive && it.faction == Faction.UNSC && it.isPersistentShip &&
                it.kind == SpaceActorKind.UNSC_TRANSPORT &&
                it.cargoUnits.any { c -> c.id == marine.id }
        }
        val escort = sim.spaceActors.first {
            it.alive && it.faction == Faction.UNSC && it.isPersistentShip && it.kind == SpaceActorKind.UNSC_ESCORT
        }

        // Dispatch paid convoy to Desert
        val dispatch = sim.sendTransportConvoyWithResult(SpaceCatalog.ID_DESERT)
        assertTrue("Convoy dispatch to Desert must succeed: ${dispatch.reason}", dispatch.ok)
        assertTrue(transport.isConvoyDelivery)
        assertEquals(SpaceCatalog.ID_DESERT, transport.targetLocationId)

        // Select whole fleet (escort + locked convoy) and order Frozen
        sim.selectAllSpaceFleet()
        assertTrue("Non-convoy escort may still move to Frozen", sim.orderFleetToLocation(SpaceCatalog.ID_FROZEN))
        assertEquals("Escort must follow Frozen order", SpaceCatalog.ID_FROZEN, escort.targetLocationId)
        assertEquals("Locked convoy MUST remain locked to Desert", SpaceCatalog.ID_DESERT, transport.targetLocationId)

        // Select only convoy and try every redirect order
        sim.spaceActors.forEach { it.selected = (it.id == transport.id) }
        val moveMsg = sim.orderSpaceMove(100f, 100f)
        assertTrue("Move must report convoy lock: $moveMsg", moveMsg.contains("LOCKED") && moveMsg.contains("DESERT"))
        val tapMsg = sim.issueSpaceOrderAt(
            sim.strategicLocations.first { it.id == SpaceCatalog.ID_FROZEN }.x,
            sim.strategicLocations.first { it.id == SpaceCatalog.ID_FROZEN }.y,
        )
        assertNotNull(tapMsg)
        assertTrue("Tap redirect must report lock: $tapMsg", tapMsg!!.contains("LOCKED") && tapMsg.contains("DESERT"))
        assertFalse(sim.orderSpaceDockAt(SpaceCatalog.ID_FROZEN))
        assertFalse(sim.orderSpaceHold())
        assertFalse(sim.orderSpacePatrol(200f, 200f))
        assertFalse(sim.orderSpaceAttackNearest())
        assertFalse(sim.orderSpaceEscort(escort.id))
        assertFalse(sim.landSpaceTransportWithResult(transport.id).ok)
        assertEquals("Convoy target must still be Desert", SpaceCatalog.ID_DESERT, transport.targetLocationId)

        // Cannot double-charge/re-dispatch convoy while in flight
        val supBeforeRetry = sim.supply
        val redispatch = sim.sendTransportConvoyWithResult(SpaceCatalog.ID_FROZEN)
        assertFalse(redispatch.ok)
        assertEquals(supBeforeRetry, sim.supply, 0.001f)

        // Advance simulation until Desert arrival — cargo arrives on Desert ONLY
        repeat(600) {
            sim.tick(0.05f)
            if (!transport.isConvoyDelivery) return@repeat
        }
        assertFalse("Convoy lock clears after delivery", transport.isConvoyDelivery)
        assertTrue(sim.travelToLocation(SpaceCatalog.ID_DESERT))
        assertTrue("Desert must receive real delivered Rifle Squad", sim.entities.any { it.id == marine.id && it.alive })
        assertTrue(sim.travelToLocation(SpaceCatalog.ID_FROZEN, requireFleetAtDest = false))
        assertFalse("Frozen must NOT receive Desert cargo", sim.entities.any { it.id == marine.id })
    }

    @Test
    fun item6_fakeCivilianConvoyPathCompletelyRemoved() {
        val mainDir = File("src/main").takeIf { it.exists() } ?: File("app/src/main")
        val offenders = mutableListOf<String>()
        mainDir.walkTopDown().filter { it.isFile && it.extension == "kt" }.forEach { f ->
            val txt = f.readText()
            listOf("sendCivilianConvoy", "CIV_CONVOY_SUPPLY_COST", "CIV_CONVOY_CREDIT_COST", "SpaceActorKind.CIVILIAN_CONVOY").forEach { token ->
                if (txt.contains(token)) offenders.add("${f.path}: $token")
            }
        }
        assertTrue("Fake civilian convoy code must be fully removed: $offenders", offenders.isEmpty())

        // Also ensure legacy saves with CIVILIAN_CONVOY decode safely and drop the fake actor with zero bonus
        val sim = GameSimulation(seed = 102406)
        sim.startGame()
        val root = JSONObject(sim.saveToJson())
        val fakeConvoy = JSONObject().apply {
            put("id", 9999)
            put("kind", "CIVILIAN_CONVOY")
            put("faction", Faction.UNSC.name)
            put("label", "Civ Convoy -> Frozen Planet")
            put("x", 100.0)
            put("y", 100.0)
            put("originId", SpaceCatalog.ID_JUNGLE)
            put("targetId", SpaceCatalog.ID_FROZEN)
            put("progress", 0.5)
            put("strikePower", 0)
            put("selected", false)
            put("hp", 150.0)
            put("maxHp", 150.0)
            put("damage", 8.0)
            put("attackRange", 110.0)
            put("fireInterval", 0.85)
            put("attackCooldown", 0.0)
            put("orderType", SpaceOrderType.DOCK.name)
            put("targetX", 300.0)
            put("targetY", 300.0)
            put("patrolAnchorX", 100.0)
            put("patrolAnchorY", 100.0)
            put("patrolForward", true)
            put("speed", 92.0)
            put("radius", 24.0)
            put("isPersistentShip", false)
            put("angleDeg", 0.0)
            put("detectedByPlayer", true)
            put("cargoUnits", JSONArray())
            put("alive", true)
        }
        root.getJSONArray("spaceActors").put(fakeConvoy)
        val decoded = GameSaveCodec.decode(root.toString())
        assertFalse("Legacy fake CIVILIAN_CONVOY actor must be dropped safely", decoded.spaceActors.any { it.id == 9999 })
    }

    @Test
    fun item7_oldSaveNamesMappedToCurrentVoidHungerNamesOnLoad() {
        val sim = GameSimulation(seed = 102407)
        sim.startGame()
        val root = JSONObject(sim.saveToJson())

        // Inject legacy canon names across locations, actors, alerts, event log, and cargo preview
        val locs = root.getJSONArray("strategicLocations")
        for (i in 0 until locs.length()) {
            val l = locs.getJSONObject(i)
            if (l.getString("id") == SpaceCatalog.ID_RING) {
                l.put("name", "Ring Installation")
                l.put("alertText", "Flood outbreak detected on Ring — UNSCANNED!")
            }
        }
        root.put("fleetCargoPreview", "Empty Pelican")
        root.getJSONArray("eventLog").put(
            JSONObject().apply {
                put("id", 777)
                put("simTimeSec", 10.0)
                put("tag", "INIT")
                put("message", "Flood Food ready — The Flood hunting Marine, Warthog, and Spartan-II near Gravemind")
                put("isFlood", true)
                put("isAlert", false)
            },
        )
        root.getJSONArray("spaceActors").getJSONObject(0).apply {
            put("label", "Pelican (1)")
            put("cargoSummary", "1x Marine, UNSC Escort")
        }
        root.getJSONArray("spaceAlerts").put(
            JSONObject().apply {
                put("id", 888)
                put("locationId", SpaceCatalog.ID_RING)
                put("message", "UNSC scouted Ring Installation — Flood Mass rising from Infection Form & Combat Form!")
                put("isFlood", true)
            },
        )

        val loadedSim = GameSimulation()
        loadedSim.loadFromJson(root.toString())

        val ring = loadedSim.strategicLocations.first { it.id == SpaceCatalog.ID_RING }
        assertEquals("The Feeding Ring", ring.name)
        assertTrue("UNSCANNED must remain uncorrupted", ring.alertText!!.contains("UNSCANNED"))
        assertFalse(ring.alertText!!.contains("Flood"))
        assertTrue(ring.alertText!!.contains("Paratelevore outbreak"))

        val decoded = GameSaveCodec.decode(root.toString())
        assertEquals("Empty Dropship", decoded.fleetCargoPreview)

        val initEvent = loadedSim.eventLog.first { it.id == 777 }.message
        assertTrue(initEvent.contains("Paratelevore"))
        assertTrue(initEvent.contains("The Paratelevore"))
        assertTrue(initEvent.contains("Rifle Squad"))
        assertTrue(initEvent.contains("Gun Buggy"))
        assertTrue(initEvent.contains("Armored Trooper"))
        assertTrue(initEvent.contains("Hivemind"))
        listOf("Void Hunger", "Flood Food", "The Flood", "The Hunger", "Marine", "Warthog", "Spartan-II", "Gravemind").forEach { oldName ->
            assertFalse("Old name '$oldName' must not survive load: $initEvent", initEvent.contains(oldName))
        }

        val actor = loadedSim.spaceActors.first()
        assertEquals("Dropship (1)", actor.label)
        assertEquals("1x Rifle Squad, CDF Escort", actor.cargoSummary)

        val alertMsg = loadedSim.spaceAlerts.first { it.id == 888 }.message
        assertTrue(alertMsg.contains("CDF scouted The Feeding Ring"))
        assertTrue(alertMsg.contains("Paratelevore Mass"))
        assertTrue(alertMsg.contains("Parasite Pod"))
        assertTrue(alertMsg.contains("Infected Host"))
        listOf("Ring Installation", "The Hunger Ring", "Pelican", "Void Hunger", "Flood Food", "The Flood", "The Hunger", "Flood Mass", "Infection Form", "Combat Form").forEach { oldName ->
            assertFalse("Old name '$oldName' must not survive load: $alertMsg", alertMsg.contains(oldName))
        }
    }
}
