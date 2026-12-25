package com.example

import com.example.game.sim.BuildingType
import com.example.game.sim.EntityKind
import com.example.game.sim.Faction
import com.example.game.sim.GameSimulation
import com.example.game.sim.OrderType
import com.example.game.sim.PlaceholderTuning
import com.example.game.sim.StaffPriority
import com.example.game.sprites.UnitSpriteId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File

/**
 * Build 1.0.20 — Small Corrections verification suite:
 * 1. Paired diminishing Habitat cap + Next Habitat +X cap.
 * 2. Civilian spawn speed: 45s base, -3s per galaxy Habitat, floor 20s [PH].
 * 3. Elite unlock: Hive discovered OR 8:00 (480s) elapsed [PH].
 * 4. Auto-staff power-short priority (Reactor/HQ before Mine when negative/short; OFF never auto-staffed).
 * 5. Naming truth: Reactor only (no player-facing Power Plant).
 */
@RunWith(RobolectricTestRunner::class)
class Build1020CorrectionsTest {

    @Test
    fun nextHabitatBonus_andPairedTotalsMatchSpec() {
        assertEquals(7, PlaceholderTuning.nextHabitatCapBonus(0))
        assertEquals(7, PlaceholderTuning.nextHabitatCapBonus(1))
        assertEquals(6, PlaceholderTuning.nextHabitatCapBonus(2))
        assertEquals(6, PlaceholderTuning.nextHabitatCapBonus(3))
        assertEquals(5, PlaceholderTuning.nextHabitatCapBonus(4))
        assertEquals(5, PlaceholderTuning.nextHabitatCapBonus(5))
        assertEquals(4, PlaceholderTuning.nextHabitatCapBonus(6))
        assertEquals(4, PlaceholderTuning.nextHabitatCapBonus(7))

        val sim = GameSimulation()
        sim.startGame()
        assertEquals(7, sim.snapshot().nextHabitatCapBonus)

        val hq = sim.entities.first { it.alive && it.buildingType == BuildingType.HQ }
        sim.spawnUnscBuilding(BuildingType.HABITAT, hq.x + 120f, hq.y)
        sim.spawnUnscBuilding(BuildingType.HABITAT, hq.x + 200f, hq.y)
        assertEquals(20, sim.computeCivilianCap())
        assertEquals(6, sim.snapshot().nextHabitatCapBonus)
    }

    @Test
    fun civilianSpawnSpeed_reduces3sPerHabitatWith20sFloorPH() {
        assertEquals(45f, PlaceholderTuning.civilianSpawnIntervalSec(0), 0.001f)
        assertEquals(42f, PlaceholderTuning.civilianSpawnIntervalSec(1), 0.001f)
        assertEquals(39f, PlaceholderTuning.civilianSpawnIntervalSec(2), 0.001f)
        assertEquals(36f, PlaceholderTuning.civilianSpawnIntervalSec(3), 0.001f)
        assertEquals(21f, PlaceholderTuning.civilianSpawnIntervalSec(8), 0.001f)
        assertEquals(20f, PlaceholderTuning.civilianSpawnIntervalSec(9), 0.001f)
        assertEquals(20f, PlaceholderTuning.civilianSpawnIntervalSec(15), 0.001f)

        val sim = GameSimulation()
        sim.startGame()
        val hq = sim.entities.first { it.alive && it.buildingType == BuildingType.HQ }
        sim.spawnUnscBuilding(BuildingType.HABITAT, hq.x + 180f, hq.y) // 1 Habitat -> 42s [PH]
        assertEquals(42f, sim.snapshot().civSpawnIntervalSec, 0.001f)
        assertEquals(5, sim.computeTotalPlayerCivilians())

        // At 41s: still 5 civilians
        repeat(820) { sim.tick(0.05f) }
        assertEquals(5, sim.computeTotalPlayerCivilians())

        // At 43s total: 6th civilian spawns [PH 42s]
        repeat(40) { sim.tick(0.05f) }
        assertEquals(6, sim.computeTotalPlayerCivilians())
    }

    @Test
    fun eliteUnlock_lockedAt759_unlockedAt800PH() {
        val sim = GameSimulation()
        sim.startGame()
        assertEquals(480f, PlaceholderTuning.ELITE_UNLOCK_TIME_SEC, 0.001f)

        // 7:59 (479s) -> still locked
        repeat(9_580) { sim.tick(0.05f) }
        assertFalse("Elites must stay locked at 7:59 [PH]", sim.areElitesUnlocked())
        assertTrue(sim.eliteLockReason()!!.contains("0:01"))

        // +1.5s -> 8:00.5 -> unlocked
        repeat(30) { sim.tick(0.05f) }
        assertTrue("Elites must unlock at 8:00 [PH]", sim.areElitesUnlocked())
    }

    @Test
    fun autoStaff_prioritizesReactorWhenLocalPowerShort_thenMineOnceBalanced_andRespectsOff() {
        val sim = GameSimulation()
        sim.startGame()

        val mine = sim.entities.first { it.alive && it.buildingType == BuildingType.MINE }
        val reactor = sim.entities.first { it.alive && it.buildingType == BuildingType.REACTOR }
        val hq = sim.entities.first { it.alive && it.buildingType == BuildingType.HQ }

        // Strip all staff; leave only 1 idle civilian -> local power = 0 produced vs 6 used (SHORT!)
        val civs = sim.entities.filter { it.alive && it.faction == Faction.UNSC && it.kind == EntityKind.CIVILIAN }
        civs.forEach {
            it.assignedBuildingId = null
            it.orderType = OrderType.IDLE
        }
        civs.drop(1).forEach { it.alive = false }

        assertEquals(1, sim.autoAssignIdleStaffLocal())
        assertEquals("Reactor must be staffed BEFORE Mine when local Power is short", reactor.id, civs[0].assignedBuildingId)

        // With Reactor staffed (+30 vs 6 used), power is no longer short -> next idle civ staffs Mine BEFORE HQ!
        val civ2 = sim.spawnCivilian(UnitSpriteId.CIV_WORKER, Faction.UNSC, hq.x + 20f, hq.y + 20f)
        civ2.orderType = OrderType.IDLE
        assertEquals(1, sim.autoAssignIdleStaffLocal())
        assertEquals("Mine must be staffed BEFORE HQ when local Power is healthy", mine.id, civ2.assignedBuildingId)

        // If Reactor is set OFF while power is short, OFF must still NEVER be auto-staffed -> HQ power building gets staffed before Mine
        civs[0].assignedBuildingId = null
        civs[0].orderType = OrderType.IDLE
        civ2.assignedBuildingId = null
        civ2.orderType = OrderType.IDLE
        reactor.staffPriority = StaffPriority.OFF
        assertEquals(2, sim.autoAssignIdleStaffLocal())
        assertEquals("OFF Reactor must never be auto-staffed", 0, sim.computeStaffCounts()[reactor.id] ?: 0)
        assertTrue("HQ power building must take priority before Mine while power is short", (sim.computeStaffCounts()[hq.id] ?: 0) >= 1)
    }

    @Test
    fun namingTruth_reactorOnlyNoPowerPlantInPlayerFacingText() {
        assertEquals("Reactor", UnitSpriteId.BLDG_POWER_PLANT.displayName)
        val srcRoot = File("src/main/java/com/example").takeIf { it.exists() } ?: File("app/src/main/java/com/example")
        val playerFiles = listOf(
            File(srcRoot, "game/sprites/SpriteSpec.kt"),
            File(srcRoot, "game/sim/BuildingCatalog.kt"),
            File(srcRoot, "ui/HudPanels.kt"),
            File(srcRoot, "ui/GameHudScreen.kt"),
        )
        playerFiles.forEach { file ->
            assertFalse("${file.name} must not expose 'Power Plant' to players", file.readText().contains("Power Plant", ignoreCase = true))
        }
    }
}
