package com.example

import com.example.game.sim.BuildingType
import com.example.game.sim.EntityKind
import com.example.game.sim.Faction
import com.example.game.sim.FloodStage
import com.example.game.sim.GameSaveCodec
import com.example.game.sim.GameSimulation
import com.example.game.sim.OrderType
import com.example.game.sim.PlaceholderTuning
import com.example.game.sim.SpaceCatalog
import com.example.game.sim.StaffPriority
import com.example.game.sim.UnitCatalog
import com.example.game.sprites.UnitSpriteId
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * Build 1.0.19 — Staffing, Habitat cap, Economy & Elite Lock truth tests.
 */
@RunWith(RobolectricTestRunner::class)
class Build1019EconomyTruthTest {

    @Test
    fun habitatCap_diminishingGalaxyWide_andLossStopsSpawningWithoutKillingCivs() {
        val sim = GameSimulation()
        sim.startGame()

        val base = PlaceholderTuning.BASE_CIVILIAN_CAP
        assertEquals(6, base)
        assertEquals(6, sim.computeCivilianCap())
        assertEquals(0, sim.computeTotalGalaxyHabitats())

        // Pure curve verification: 1..8 Habitats -> totals 13, 20, 26, 32, 37, 42, 46, 50
        val expectedTotals = listOf(13, 20, 26, 32, 37, 42, 46, 50)
        expectedTotals.forEachIndexed { idx, expected ->
            val count = idx + 1
            assertEquals("Habitat $count cap mismatch", expected, base + PlaceholderTuning.habitatCapBonusForCount(count))
        }

        // Habitats 1, 2, 3 on Jungle -> 13, 20, 26
        val h1 = sim.spawnUnscBuilding(BuildingType.HABITAT, sim.hqPos.first + 180f, sim.hqPos.second - 120f)
        assertEquals(13, sim.computeCivilianCap())
        val h2 = sim.spawnUnscBuilding(BuildingType.HABITAT, sim.hqPos.first + 260f, sim.hqPos.second - 120f)
        assertEquals(20, sim.computeCivilianCap())
        sim.spawnUnscBuilding(BuildingType.HABITAT, sim.hqPos.first + 340f, sim.hqPos.second - 120f)
        assertEquals(26, sim.computeCivilianCap())

        // Habitats 4, 5 on Desert -> 32, 37
        val desert = sim.strategicLocations.first { it.id == SpaceCatalog.ID_DESERT }
        sim.spaceActors.first { it.kind == com.example.game.sim.SpaceActorKind.UNSC_TRANSPORT }.apply {
            x = desert.x
            y = desert.y
        }
        assertTrue(sim.travelToLocation(SpaceCatalog.ID_DESERT))
        sim.spawnUnscBuilding(BuildingType.HABITAT, 600f, 2400f)
        assertEquals(32, sim.computeCivilianCap())
        sim.spawnUnscBuilding(BuildingType.HABITAT, 680f, 2400f)
        assertEquals(37, sim.computeCivilianCap())

        // Habitats 6, 7, 8 on Frozen -> 42, 46, 50
        val frozen = sim.strategicLocations.first { it.id == SpaceCatalog.ID_FROZEN }
        sim.spaceActors.first { it.kind == com.example.game.sim.SpaceActorKind.UNSC_TRANSPORT }.apply {
            x = frozen.x
            y = frozen.y
        }
        assertTrue(sim.travelToLocation(SpaceCatalog.ID_FROZEN))
        sim.spawnUnscBuilding(BuildingType.HABITAT, 600f, 2400f)
        assertEquals(42, sim.computeCivilianCap())
        sim.spawnUnscBuilding(BuildingType.HABITAT, 680f, 2400f)
        assertEquals(46, sim.computeCivilianCap())
        sim.spawnUnscBuilding(BuildingType.HABITAT, 760f, 2400f)
        assertEquals(50, sim.computeCivilianCap())

        // Return to Jungle -> galaxy total remains 8 Habitats / cap 50
        val jungle = sim.strategicLocations.first { it.id == SpaceCatalog.ID_JUNGLE }
        sim.spaceActors.first { it.kind == com.example.game.sim.SpaceActorKind.UNSC_TRANSPORT }.apply {
            x = jungle.x
            y = jungle.y
        }
        assertTrue(sim.travelToLocation(SpaceCatalog.ID_JUNGLE))
        assertEquals(8, sim.computeTotalGalaxyHabitats())
        assertEquals(50, sim.computeCivilianCap())

        // Destroy all 3 Jungle Habitats -> 5 Habitats left -> cap drops from 50 to 37
        h1.hp = 0f; h1.alive = false
        h2.hp = 0f; h2.alive = false
        sim.entities.filter { it.buildingType == BuildingType.HABITAT }.forEach {
            it.hp = 0f
            it.alive = false
        }
        sim.tick(0.05f)
        assertEquals(5, sim.computeTotalGalaxyHabitats())
        assertEquals(37, sim.computeCivilianCap())

        // Push civilian count above post-loss cap (39 > 37) -> must NOT kill civilians, must stop spawning!
        while (sim.computeTotalPlayerCivilians() < 39) {
            sim.spawnCivilian(UnitSpriteId.CIV_WORKER, Faction.UNSC, sim.hqPos.first + 50f, sim.hqPos.second + 50f)
        }
        val overCapCivs = sim.computeTotalPlayerCivilians()
        assertEquals(39, overCapCivs)
        assertTrue(overCapCivs > sim.computeCivilianCap())

        repeat(1200) { sim.tick(0.05f) } // 60 seconds
        assertEquals("Over-cap civilians must NOT be killed", overCapCivs, sim.computeTotalPlayerCivilians())
        assertEquals(0f, sim.civilianSpawnTimerSec, 0.001f)
    }

    @Test
    fun slowCivilianSpawn_45sPH_respectsCapAndExcludesPassiveCivilians() {
        val sim = GameSimulation()
        sim.startGame()

        // Passive civilians on Jungle must NOT count toward player cap!
        val passiveCount = sim.entities.count { it.alive && it.faction == Faction.PASSIVE && it.kind == EntityKind.CIVILIAN }
        assertTrue("Expected passive city civilians to exist", passiveCount >= 4)
        assertEquals(5, sim.computeTotalPlayerCivilians())
        assertEquals(6, sim.computeCivilianCap())

        // After 44s: still 5 civilians
        repeat(880) { sim.tick(0.05f) }
        assertEquals(5, sim.computeTotalPlayerCivilians())

        // After 46s total: 6th civilian spawns [PH 45s]
        repeat(40) { sim.tick(0.05f) }
        assertEquals(6, sim.computeTotalPlayerCivilians())

        // After another 60s at cap (6/6): stays at 6 (does NOT spawn above cap)
        repeat(1200) { sim.tick(0.05f) }
        assertEquals(6, sim.computeTotalPlayerCivilians())
    }

    @Test
    fun autoStaffing_priorityOrder_highNormalOff_andManualUnassignDoesNotFightAutoStaff() {
        val sim = GameSimulation()
        sim.startGame()

        // Strip starter staff and add fresh buildings
        sim.entities.filter { it.alive && it.faction == Faction.UNSC && it.kind == EntityKind.CIVILIAN }.forEach {
            it.assignedBuildingId = null
            it.orderType = OrderType.IDLE
        }
        val mine = sim.entities.first { it.alive && it.buildingType == BuildingType.MINE }
        val reactor = sim.entities.first { it.alive && it.buildingType == BuildingType.REACTOR }
        val hq = sim.entities.first { it.alive && it.buildingType == BuildingType.HQ }
        val barracks = sim.spawnUnscBuilding(BuildingType.BARRACKS, hq.x + 180f, hq.y)
        val vehFac = sim.spawnUnscBuilding(BuildingType.VEHICLE_FACTORY, hq.x + 260f, hq.y)
        val airpad = sim.spawnUnscBuilding(BuildingType.AIRPAD, hq.x + 340f, hq.y)

        // Local power used = 6+8+12+14 = 40. Reactor (+30) leaves 10 deficit -> HQ (+15) staffs next (45>=40), then Mine (2) -> Barracks (1)!
        val assigned = sim.autoAssignIdleStaffLocal()
        assertEquals(5, assigned)
        val counts = sim.computeStaffCounts()
        assertEquals(1, counts[reactor.id] ?: 0)
        assertEquals(1, counts[hq.id] ?: 0)
        assertEquals(2, counts[mine.id] ?: 0)
        assertEquals(1, counts[barracks.id] ?: 0)
        assertEquals(0, counts[vehFac.id] ?: 0)
        assertEquals(0, counts[airpad.id] ?: 0)

        // Explicit AUTO OFF unassign (long-press Staff −) sets OFF and prevents auto-staff from grabbing worker back!
        val minus = sim.staffBuildingMinus(mine.id, setAutoOff = true)
        assertEquals(-1, minus.changed)
        assertEquals(StaffPriority.OFF, mine.staffPriority)
        repeat(60) { sim.tick(0.05f) } // 3s -> auto-staff runs multiple times
        assertEquals("Manual unassign (AUTO OFF) must NOT re-staff Mine", 1, sim.computeStaffCounts()[mine.id] ?: 0)

        // Setting Airpad to HIGH causes an idle civ to staff Airpad ahead of Normal buildings
        sim.entities.filter { it.alive && it.faction == Faction.UNSC && it.kind == EntityKind.CIVILIAN }.forEach {
            it.assignedBuildingId = null
            it.orderType = OrderType.IDLE
        }
        sim.setBuildingStaffPriority(airpad.id, StaffPriority.HIGH)
        assertEquals(1, sim.computeStaffCounts()[airpad.id] ?: 0)
    }

    @Test
    fun localPowerTruth_jungleReactorDoesNotPowerDesert() {
        val sim = GameSimulation()
        sim.startGame()

        // Jungle has staffed HQ (+15) + Reactor (+30) = 45 local Power
        val (jProd, jUsed, jEff) = sim.computePowerStats()
        assertEquals(45, jProd)
        assertEquals(6, jUsed)
        assertEquals(1f, jEff, 0.001f)

        // Travel to Desert (no local Reactor/HQ)
        val desert = sim.strategicLocations.first { it.id == SpaceCatalog.ID_DESERT }
        sim.spaceActors.first { it.kind == com.example.game.sim.SpaceActorKind.UNSC_TRANSPORT }.apply {
            x = desert.x
            y = desert.y
        }
        assertTrue(sim.travelToLocation(SpaceCatalog.ID_DESERT))

        val mine = sim.spawnUnscBuilding(BuildingType.MINE, 600f, 2400f)
        val (dProd, dUsed, dEff) = sim.computePowerStats()
        assertEquals("Desert must NOT receive Jungle Power", 0, dProd)
        assertEquals(6, dUsed)
        assertEquals(0f, dEff, 0.001f)
        assertEquals("NEED STAFF", sim.buildingInactiveReason(mine, 0, isGridPowered = false))
        assertEquals("NEED POWER", sim.buildingInactiveReason(mine, 1, isGridPowered = false))
    }

    @Test
    fun unstaffedOrUnpoweredBuildingsProduceZeroOutputAndZeroProductionProgress() {
        val sim = GameSimulation()
        sim.startGame()

        val mine = sim.entities.first { it.alive && it.buildingType == BuildingType.MINE }
        val reactor = sim.entities.first { it.alive && it.buildingType == BuildingType.REACTOR }
        val hq = sim.entities.first { it.alive && it.buildingType == BuildingType.HQ }
        val barracks = sim.spawnUnscBuilding(BuildingType.BARRACKS, hq.x + 190f, hq.y)

        // Strip all staff + AUTO OFF on every building -> 0 Power, 0 Supply, 0 Credits, 0 queue progress
        sim.entities.filter { it.alive && it.faction == Faction.UNSC && it.kind == EntityKind.CIVILIAN }.forEach {
            it.assignedBuildingId = null
            it.orderType = OrderType.IDLE
        }
        listOf(mine, reactor, hq, barracks).forEach { it.staffPriority = StaffPriority.OFF }

        val marineSpec = UnitCatalog.BARRACKS_UNITS.first { it.spriteId == UnitSpriteId.MARINE_SQUAD }
        assertTrue(sim.queueUnit(barracks.id, marineSpec))
        val supAfterQueue = sim.supply
        val crAfterQueue = sim.credits

        val (prod, _, eff) = sim.computePowerStats()
        assertEquals("Unstaffed HQ + Reactor must produce 0 Power", 0, prod)
        assertEquals(0f, eff, 0.001f)

        repeat(200) { sim.tick(0.05f) } // 10 seconds
        assertEquals("Unstaffed HQ + Mine must yield 0 Supply", supAfterQueue, sim.supply, 0.001f)
        assertEquals("Unstaffed HQ + Mine must yield 0 Credits", crAfterQueue, sim.credits, 0.001f)
        assertEquals("Unstaffed/unpowered Barracks must make 0 production progress", 0f, barracks.productionQueue.first().progressSec, 0.001f)

        // Staff Mine + Barracks ONLY (leave HQ & Reactor OFF -> Power = 0 -> NEED POWER!)
        val civs = sim.entities.filter { it.alive && it.faction == Faction.UNSC && it.kind == EntityKind.CIVILIAN }
        sim.assignWorkerToBuilding(civs[0], mine)
        sim.assignWorkerToBuilding(civs[1], barracks)
        assertEquals("NEED POWER", sim.buildingInactiveReason(mine, 1, isGridPowered = false))
        assertEquals("NEED POWER", sim.buildingInactiveReason(barracks, 1, isGridPowered = false))

        repeat(200) { sim.tick(0.05f) } // 10 seconds unpowered
        assertEquals("Unpowered staffed Mine must yield 0 Supply", supAfterQueue, sim.supply, 0.001f)
        assertEquals("Unpowered staffed Mine must yield 0 Credits", crAfterQueue, sim.credits, 0.001f)
        assertEquals("Unpowered staffed Barracks must make 0 production progress", 0f, barracks.productionQueue.first().progressSec, 0.001f)

        // Now staff Reactor (+30 Power) -> Mine & Barracks become active!
        sim.assignWorkerToBuilding(civs[2], reactor)
        repeat(40) { sim.tick(0.05f) } // 2 seconds powered
        assertTrue("Powered staffed Mine must yield Supply", sim.supply > supAfterQueue)
        assertTrue("Powered staffed Mine must yield Credits", sim.credits > crAfterQueue)
        assertTrue("Powered staffed Barracks must progress queue", barracks.productionQueue.first().progressSec > 0f)
    }

    @Test
    fun eliteUnitsLockedEarly_unlockedByHiveDiscoveredOrTenMinutesPH() {
        val sim = GameSimulation()
        sim.startGame()

        val hq = sim.entities.first { it.alive && it.buildingType == BuildingType.HQ }
        val barracks = sim.spawnUnscBuilding(BuildingType.BARRACKS, hq.x + 190f, hq.y)
        val airpad = sim.spawnUnscBuilding(BuildingType.AIRPAD, hq.x + 280f, hq.y)
        val spartan = UnitCatalog.BARRACKS_UNITS.first { it.spriteId == UnitSpriteId.SPARTAN_II }
        val cyclops = UnitCatalog.BARRACKS_UNITS.first { it.spriteId == UnitSpriteId.CYCLOPS }
        val vulture = UnitCatalog.AIR_UNITS.first { it.spriteId == UnitSpriteId.VULTURE }

        // Even with plenty of time short of 10m & zero discovery, elites stay locked
        assertFalse(sim.areElitesUnlocked())
        assertNotNull(sim.eliteLockReason())
        assertFalse(sim.queueUnit(barracks.id, spartan))
        assertFalse(sim.queueUnit(barracks.id, cyclops))
        assertFalse(sim.queueUnit(airpad.id, vulture))

        val snapEarly = sim.snapshot()
        assertFalse(snapEarly.elitesUnlocked)
        sim.entities.forEach { it.selected = false }
        barracks.selected = true
        val lockedMap = sim.snapshot().selectedBuilding!!.lockedReasonBySprite
        assertTrue(lockedMap.containsKey(UnitSpriteId.SPARTAN_II))
        assertTrue(lockedMap.containsKey(UnitSpriteId.CYCLOPS))

        // Discovering Ring at HIVE+ unlocks elites immediately
        val ring = sim.strategicLocations.first { it.id == SpaceCatalog.ID_RING }
        sim.spaceActors.first { it.kind == com.example.game.sim.SpaceActorKind.UNSC_TRANSPORT }.apply {
            x = ring.x
            y = ring.y
        }
        assertTrue(sim.travelToLocation(SpaceCatalog.ID_RING))
        assertFalse("Feral Ring discovery must NOT unlock elites", sim.areElitesUnlocked())
        sim.addFloodMassFromEvent(PlaceholderTuning.POD_LAUNCH_MASS_THRESHOLD + 40, "TEST", hostsConsumed = 4)
        assertTrue("Expected Ring stage >= HIVE, got ${sim.floodStage}", sim.floodStage.ordinal >= FloodStage.HIVE.ordinal)
        assertTrue("Hive stage discovered must unlock elites", sim.areElitesUnlocked())

        // Separate fresh sim: 8:00 elapsed [PH] unlocks elites even without discovery
        val simTime = GameSimulation()
        simTime.startGame()
        repeat(9_605) { simTime.tick(0.05f) } // 480.25s
        assertTrue("8:00 elapsed [PH] must unlock elites", simTime.areElitesUnlocked())
    }

    @Test
    fun saveSchemaV1MigratesCleanlyToV2WithDefaults() {
        val sim = GameSimulation()
        sim.startGame()
        val v2Json = sim.saveToJson()
        val obj = JSONObject(v2Json)
        assertEquals(GameSaveCodec.SAVE_SCHEMA_VERSION, obj.getInt("schemaVersion"))

        // Downgrade JSON to simulate legacy schemaVersion = 1 without new fields
        obj.put("schemaVersion", 1)
        obj.remove("civilianSpawnTimerSec")
        val ents = obj.getJSONArray("activeEntities")
        for (i in 0 until ents.length()) {
            ents.getJSONObject(i).remove("staffPriority")
        }

        val loaded = GameSimulation()
        loaded.loadFromJson(obj.toString())
        assertEquals(0f, loaded.civilianSpawnTimerSec, 0.001f)
        assertTrue(loaded.entities.all { it.staffPriority == StaffPriority.NORMAL })
    }
}
