package com.example

import com.example.game.sim.BuildingType
import com.example.game.sim.BurstEffect
import com.example.game.sim.CorruptionPatch
import com.example.game.sim.EntityKind
import com.example.game.sim.Faction
import com.example.game.sim.GameSimulation
import com.example.game.sim.LocationBiome
import com.example.game.sim.OrderType
import com.example.game.sim.PlaceholderTuning
import com.example.game.sim.SpaceActorKind
import com.example.game.sim.SpaceBurstEffect
import com.example.game.sim.SpaceCatalog
import com.example.game.sim.SpaceTracerEffect
import com.example.game.sim.TracerEffect
import com.example.game.sim.UnitCatalog
import com.example.game.sprites.UnitSpriteId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * Build 1.0.16 — Code Fault Audit + Stability Tests:
 * - State integrity across Jungle <-> Ring <-> Jungle sector swaps (zero duplicates/losses)
 * - Embark -> lift to orbit -> land -> unload preserves cargo, HP, controlGroup, zero duplicates
 * - Staffing preserved across sector travel and return
 * - Versioned save/load JSON round-trip + bad schema rejection
 * - Fixed timestep constant & fresh random seed per new game
 * - List caps enforced across all 7 bounded collections
 * - Staff + explicitly names critical source building when stealing a worker
 * - Airpad rejects capital space ships (requires Orbital Dock [PH])
 * - Ring biome distinct from Jungle & travel cargo reflects real fleet (no random re-roll)
 */
@RunWith(RobolectricTestRunner::class)
class Build1016StabilityTest {

    @Test
    fun sectorSwap_jungleToRingToJungle_preservesUnitsStaffOrdersGroupsMassStageQueuesZeroDuplicates() {
        val sim = GameSimulation(seed = 424242)
        sim.startGame()

        val mine = sim.entities.first { it.isAnyPlayerBuilding && it.buildingType == BuildingType.MINE }
        val hq = sim.entities.first { it.isAnyPlayerBuilding && it.buildingType == BuildingType.HQ }
        val marine = sim.entities.first { it.kind == EntityKind.MARINE_SQUAD }
        marine.controlGroup = 2
        marine.orderType = OrderType.HOLD
        val civSpec = UnitCatalog.CIV_WORKER
        assertTrue(sim.queueUnit(hq.id, civSpec))

        val jungleIdsBefore = sim.entities.filter { it.alive }.map { it.id }.toSet()
        val mineStaffBefore = sim.computeStaffCounts()[mine.id] ?: 0
        val queueSizeBefore = hq.productionQueue.size
        val massBefore = sim.floodMass
        val stageBefore = sim.floodStage

        assertTrue(sim.travelToLocation(SpaceCatalog.ID_RING))
        assertEquals(SpaceCatalog.ID_RING, sim.activeLocationId)
        assertTrue("Invariants must hold on Ring: ${sim.verifyStateInvariants()}", sim.verifyStateInvariants().isEmpty())

        assertTrue(sim.travelToLocation(SpaceCatalog.ID_JUNGLE))
        assertEquals(SpaceCatalog.ID_JUNGLE, sim.activeLocationId)
        assertTrue("Invariants must hold back on Jungle: ${sim.verifyStateInvariants()}", sim.verifyStateInvariants().isEmpty())

        val jungleIdsAfter = sim.entities.filter { it.alive }.map { it.id }
        assertEquals("No duplicate entity IDs allowed", jungleIdsAfter.size, jungleIdsAfter.toSet().size)
        assertEquals("Jungle entity set must survive round-trip swap", jungleIdsBefore, jungleIdsAfter.toSet())
        assertEquals(mineStaffBefore, sim.computeStaffCounts()[mine.id] ?: 0)
        val restoredMarine = sim.entities.first { it.id == marine.id }
        assertEquals(2, restoredMarine.controlGroup)
        assertEquals(OrderType.HOLD, restoredMarine.orderType)
        val restoredHq = sim.entities.first { it.id == hq.id }
        assertEquals(queueSizeBefore, restoredHq.productionQueue.size)
        assertEquals(massBefore, sim.floodMass)
        assertEquals(stageBefore, sim.floodStage)
    }

    @Test
    fun embarkLiftOrbitLand_preservesCargoHpAndControlGroupZeroDuplicates() {
        val sim = GameSimulation(seed = 515151)
        sim.startGame()

        val pelicanSpec = UnitCatalog.specFor(UnitSpriteId.PELICAN)!!
        val pelican = sim.spawnCombatUnit(pelicanSpec, sim.hqPos.first + 80f, sim.hqPos.second, selected = false)
        pelican.cargoCapacity = PlaceholderTuning.PELICAN_CARGO_CAPACITY
        pelican.controlGroup = 1
        pelican.hp = pelican.maxHp * 0.65f

        val marine = sim.entities.first { it.kind == EntityKind.MARINE_SQUAD }
        marine.x = pelican.x + 10f
        marine.y = pelican.y + 8f
        marine.hp = marine.maxHp * 0.72f
        val expectedMarineId = marine.id
        val expectedMarineHp = marine.hp

        sim.entities.forEach { it.selected = (it.id == marine.id) }
        val msg = sim.orderSelectedEmbark(pelican.id)
        assertTrue("Embark message should confirm boarding: $msg", msg.contains("EMBARKED"))
        assertEquals(1, pelican.embarkedCargo.size)
        assertFalse("Boarded unit must not remain duplicated on ground", sim.entities.any { it.id == expectedMarineId })

        val fleetBefore = sim.playerSpaceVehicles
        assertTrue(sim.liftTransportToOrbit(pelican.id))
        assertEquals(fleetBefore + 1, sim.playerSpaceVehicles)

        val orbitingPelican = sim.spaceActors.first {
            it.alive && it.kind == SpaceActorKind.UNSC_TRANSPORT && it.spriteId == UnitSpriteId.PELICAN
        }
        assertEquals(1, orbitingPelican.cargoUnits.size)
        assertEquals(1, orbitingPelican.controlGroup)
        assertEquals(expectedMarineId, orbitingPelican.cargoUnits.first().id)

        assertTrue(sim.landSpaceTransport(orbitingPelican.id))
        assertEquals(fleetBefore, sim.playerSpaceVehicles)
        val landed = sim.entities.first { it.alive && it.selected && it.spriteId == UnitSpriteId.PELICAN }
        assertEquals(1, landed.controlGroup)
        assertEquals(1, landed.embarkedCargo.size)
        assertEquals(1, sim.unloadTransportCargo(landed.id))
        val restoredMarine = sim.entities.first { it.id == expectedMarineId }
        assertEquals(expectedMarineHp, restoredMarine.hp, 0.5f)
        assertTrue("Invariants must hold after full embark/orbit/land/unload", sim.verifyStateInvariants().isEmpty())
    }

    @Test
    fun staffMine_travelToRingAndReturn_preservesStaffAndOutput() {
        val sim = GameSimulation(seed = 626262)
        sim.startGame()

        val mine = sim.entities.first { it.isAnyPlayerBuilding && it.buildingType == BuildingType.MINE }
        val staffBefore = sim.computeStaffCounts()[mine.id] ?: 0
        assertTrue("Starter mine should have staff", staffBefore > 0)

        assertTrue(sim.travelToLocation(SpaceCatalog.ID_RING))
        assertTrue(sim.travelToLocation(SpaceCatalog.ID_JUNGLE))

        val staffAfter = sim.computeStaffCounts()[mine.id] ?: 0
        assertEquals("Mine staff count must survive travel round-trip", staffBefore, staffAfter)
        val supplyBefore = sim.supply
        repeat(60) { sim.tick(PlaceholderTuning.FIXED_TIMESTEP_SEC) }
        assertTrue("Staffed Mine must continue producing Supply after return", sim.supply > supplyBefore)
    }

    @Test
    fun saveLoadJson_roundTripPreservesMultiSectorStateCargoQueuesSeed_andRejectsBadSchema() {
        val sim = GameSimulation(seed = 737373)
        sim.startGame()
        // Earn resources honestly via staffed Mine/HQ economy before saving
        repeat(150) { sim.tick(PlaceholderTuning.FIXED_TIMESTEP_SEC) }
        val expectedSupply = sim.supply
        val expectedCredits = sim.credits

        val hq = sim.entities.first { it.buildingType == BuildingType.HQ }
        val civSpec = UnitCatalog.CIV_WORKER
        assertTrue(sim.queueUnit(hq.id, civSpec))
        val supplyAfterQueue = sim.supply
        val creditsAfterQueue = sim.credits
        val expectedMarineId = sim.entities.first { it.kind == EntityKind.MARINE_SQUAD }.id
        val json = sim.saveToJson()

        val loaded = GameSimulation(seed = 111111)
        loaded.loadFromJson(json)
        assertEquals(737373, loaded.worldSeed)
        assertEquals(supplyAfterQueue, loaded.supply, 0.01f)
        assertEquals(creditsAfterQueue, loaded.credits, 0.01f)
        assertTrue(expectedSupply >= supplyAfterQueue && expectedCredits >= creditsAfterQueue)
        assertEquals(SpaceCatalog.ID_JUNGLE, loaded.activeLocationId)
        assertTrue(loaded.entities.any { it.id == expectedMarineId })
        assertEquals(1, loaded.entities.first { it.id == hq.id }.productionQueue.size)
        assertTrue("Loaded sim must pass invariants: ${loaded.verifyStateInvariants()}", loaded.verifyStateInvariants().isEmpty())

        var threw = false
        try {
            loaded.loadFromJson("""{"schemaVersion":999}""")
        } catch (_: IllegalArgumentException) {
            threw = true
        }
        assertTrue("Unsupported save schemaVersion must throw IllegalArgumentException", threw)
    }

    @Test
    fun fixedTimestep_consistentSimTimeAndFreshSeedPerNewGame() {
        assertEquals(1f / 30f, PlaceholderTuning.FIXED_TIMESTEP_SEC, 0.0001f)
        assertTrue(PlaceholderTuning.MAX_SUBSTEPS_PER_FRAME in 1..6)

        val s1 = GameSimulation()
        val s2 = GameSimulation()
        assertNotEquals("Each new game should generate a fresh random seed", s1.worldSeed, s2.worldSeed)

        s1.startGame()
        repeat(30) { s1.tick(PlaceholderTuning.FIXED_TIMESTEP_SEC) }
        assertEquals(1.0f, s1.simTimeSec, 0.02f)
        assertTrue("Snapshot should expose worldSeed", s1.snapshot().worldSeed == s1.worldSeed)
    }

    @Test
    fun listCapsEnforcedAcrossAllSevenLists() {
        val sim = GameSimulation(seed = 848484)
        sim.startGame()

        repeat(PlaceholderTuning.MAX_EVENT_LOG + 25) { sim.logEvent("TEST", "Ev $it") }
        repeat(PlaceholderTuning.MAX_SPACE_ALERTS + 20) {
            sim.addSpaceAlert(SpaceCatalog.ID_JUNGLE, "Alert $it", isFlood = false)
        }
        repeat(PlaceholderTuning.MAX_CORRUPTION_PATCHES + 15) {
            sim.corruptionPatches.add(CorruptionPatch(100f + it, 100f, 18f, 0.5f, it))
        }
        repeat(PlaceholderTuning.MAX_TRACERS + 20) {
            sim.tracers.add(TracerEffect(0f, 0f, 10f, 10f, 0xFFFFFFFFL, 1f, 1f))
        }
        repeat(PlaceholderTuning.MAX_BURSTS + 20) {
            sim.bursts.add(BurstEffect(0f, 0f, 10f, 0xFFFFFFFFL, 1f, 1f))
        }
        repeat(PlaceholderTuning.MAX_SPACE_TRACERS + 20) {
            sim.spaceTracers.add(SpaceTracerEffect(0f, 0f, 10f, 10f, 0xFFFFFFFFL, 1f, 1f))
        }
        repeat(PlaceholderTuning.MAX_SPACE_BURSTS + 20) {
            sim.spaceBursts.add(SpaceBurstEffect(0f, 0f, 10f, 0xFFFFFFFFL, 1f, 1f))
        }

        sim.enforceListCaps()
        assertTrue(sim.eventLog.size <= PlaceholderTuning.MAX_EVENT_LOG)
        assertTrue(sim.spaceAlerts.size <= PlaceholderTuning.MAX_SPACE_ALERTS)
        assertTrue(sim.corruptionPatches.size <= PlaceholderTuning.MAX_CORRUPTION_PATCHES)
        assertTrue(sim.tracers.size <= PlaceholderTuning.MAX_TRACERS)
        assertTrue(sim.bursts.size <= PlaceholderTuning.MAX_BURSTS)
        assertTrue(sim.spaceTracers.size <= PlaceholderTuning.MAX_SPACE_TRACERS)
        assertTrue(sim.spaceBursts.size <= PlaceholderTuning.MAX_SPACE_BURSTS)
    }

    @Test
    fun staffBuildingPlus_explicitlyNamesCriticalSourceBuildingOnSteal() {
        val sim = GameSimulation(seed = 959595)
        sim.startGame()
        // Keep only 1 civilian assigned to the Mine so Staff+ on a new Reactor must steal from Mine
        val mine = sim.entities.first { it.isAnyPlayerBuilding && it.buildingType == BuildingType.MINE }
        val allCivs = sim.entities.filter { it.alive && it.faction == Faction.UNSC && it.kind == EntityKind.CIVILIAN }
        allCivs.drop(1).forEach { it.alive = false }
        sim.entities.removeAll { !it.alive }
        val soleCiv = allCivs.first()
        soleCiv.assignedBuildingId = mine.id
        // Keep Reactor/HQ OFF during earn wait so Build 1.0.21 deadlock rebalance does not move soleCiv off Mine early
        sim.entities.filter { it.isAnyPlayerBuilding && it.id != mine.id }.forEach { it.staffPriority = com.example.game.sim.StaffPriority.OFF }

        // Spawn second Mine directly to isolate staffBuildingPlus steal messaging from Build 1.0.21 power-cap placement gate
        val newMine = sim.spawnUnscBuilding(BuildingType.MINE, sim.hqPos.first + 192f, sim.hqPos.second - 192f)

        val res = sim.staffBuildingPlus(newMine.id)
        assertEquals(1, res.changed)
        assertTrue("Steal message must name source building: ${res.reason}", res.reason.contains("REASSIGNED FROM"))
        assertTrue("Steal message must flag critical supply: ${res.reason}", res.reason.contains("CRITICAL SUPPLY"))
    }

    @Test
    fun airpadCannotBuildCapitalSpaceShips_requiresOrbitalDock() {
        val airpadOptions = UnitCatalog.optionsFor(BuildingType.AIRPAD)
        assertFalse("Airpad catalog must not expose space ships", airpadOptions.any { it.isSpace })
        assertTrue(UnitCatalog.SPACE_UNITS.all { it.labelTag?.contains("ORBITAL DOCK") == true })

        val sim = GameSimulation(seed = 123456)
        sim.startGame()
        repeat(2000) { sim.tick(0.05f) }
        val airpad = sim.placeBuilding(BuildingType.AIRPAD, sim.hqPos.first + 192f, sim.hqPos.second - 256f)!!
        val paris = UnitCatalog.SPACE_UNITS.first { it.spriteId == UnitSpriteId.PARIS }
        assertFalse("queueUnit must reject capital ship at Airpad", sim.queueUnit(airpad.id, paris))
    }

    @Test
    fun ringBiomeNotJungleClone_andTravelCargoUsesActualFleet() {
        val sim = GameSimulation(seed = 314159)
        sim.startGame()
        val snapJungle = sim.snapshot()
        assertEquals(LocationBiome.JUNGLE, snapJungle.activeBiome)

        assertTrue(sim.travelToLocation(SpaceCatalog.ID_RING))
        val snapRing = sim.snapshot()
        assertEquals(LocationBiome.RING, snapRing.activeBiome)
        assertNotEquals("Ring biome must not share Jungle biome enum", snapJungle.activeBiome, snapRing.activeBiome)

        val transport = sim.spaceActors.firstOrNull { it.alive && it.faction == Faction.UNSC && it.isPersistentShip }
        assertNotNull("Starting fleet ship must exist", transport)
        val preview1 = sim.snapshot().spaceState.fleetCargoPreview
        val preview2 = sim.snapshot().spaceState.fleetCargoPreview
        assertEquals("Cargo summary should reflect actual fleet without random re-roll", preview1, preview2)
    }
}
