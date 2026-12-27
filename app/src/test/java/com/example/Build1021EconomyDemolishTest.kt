package com.example

import com.example.game.sim.BuildingType
import com.example.game.sim.EntityKind
import com.example.game.sim.Faction
import com.example.game.sim.GameSaveCodec
import com.example.game.sim.GameSimulation
import com.example.game.sim.OrderType
import com.example.game.sim.PlaceholderTuning
import com.example.game.sim.SpaceActorKind
import com.example.game.sim.SpaceCatalog
import com.example.game.sim.StaffPriority
import com.example.game.sim.UnitCatalog
import com.example.game.sprites.UnitSpriteId
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File

/**
 * Build 1.0.21 — Simple Economy, Demolish, Local Power Cap, Deadlock Rebalance,
 * Staff Button Truth, Help Text & Space Box-Select Regression Suite.
 */
@RunWith(RobolectricTestRunner::class)
class Build1021EconomyDemolishTest {

    @Test
    fun demolish_mineHabitatReactor_refunds50PercentSupply_releasesCivsIdle_dropsCaps() {
        val sim = GameSimulation()
        sim.startGame()

        val hq = sim.entities.first { it.alive && it.buildingType == BuildingType.HQ }
        val mine = sim.entities.first { it.alive && it.buildingType == BuildingType.MINE }
        val reactor = sim.entities.first { it.alive && it.buildingType == BuildingType.REACTOR }
        val hab = sim.spawnUnscBuilding(BuildingType.HABITAT, hq.x + 180f, hq.y)

        // Push civilians over base cap (6) using Habitat (cap 13 -> 8 civs)
        while (sim.computeTotalPlayerCivilians() < 8) {
            sim.spawnCivilian(UnitSpriteId.CIV_WORKER, Faction.UNSC, hq.x + 20f, hq.y + 30f)
        }
        val civsBefore = sim.computeTotalPlayerCivilians()
        assertEquals(13, sim.computeCivilianCap())

        // Staff Mine with 2 workers and verify demolish releases them idle (never deleted!)
        val workers = sim.entities.filter { it.alive && it.faction == Faction.UNSC && it.kind == EntityKind.CIVILIAN }.take(2)
        workers.forEach { assertTrue(sim.assignWorkerToBuilding(it, mine)) }

        val supBeforeMine = sim.supply
        val crBeforeMine = sim.credits
        val mineRes = sim.demolishBuilding(mine.id)
        assertTrue(mineRes.removed)
        assertEquals(20, mineRes.supplyRefund) // 50% of 40
        assertEquals(0, mineRes.creditRefund) // Mine costs 0 Cr
        assertEquals(supBeforeMine + 20f, sim.supply, 0.001f)
        assertEquals(crBeforeMine, sim.credits, 0.001f)
        assertEquals("Demolishing Mine must NEVER delete civilians", civsBefore, sim.computeTotalPlayerCivilians())
        assertTrue("Released workers must become idle local civilians", workers.all { it.alive && it.assignedBuildingId == null && it.orderType == OrderType.IDLE })

        // Demolish Habitat -> cap drops back to 6, all 8 civs stay alive, spawning pauses!
        val habRes = sim.demolishBuilding(hab.id)
        assertTrue(habRes.removed)
        assertEquals(17, habRes.supplyRefund) // 50% of 35 = 17 [PH]
        assertEquals(0, habRes.creditRefund)
        assertEquals(6, sim.computeCivilianCap())
        assertEquals("Over-cap civilians must stay alive after Habitat demolish", civsBefore, sim.computeTotalPlayerCivilians())
        repeat(1000) { sim.tick(0.05f) } // 50s
        assertEquals("Spawning must pause while over cap", civsBefore, sim.computeTotalPlayerCivilians())

        // Demolish Reactor -> drops local Power cap immediately!
        val pwrBefore = sim.computePowerStats().first
        val rxRes = sim.demolishBuilding(reactor.id)
        assertTrue(rxRes.removed)
        assertEquals(25, rxRes.supplyRefund) // 50% of 50
        assertEquals(0, rxRes.creditRefund)
        val pwrAfter = sim.computePowerStats().first
        assertTrue("Demolishing Reactor must reduce local Power cap ($pwrBefore -> $pwrAfter)", pwrAfter < pwrBefore)
    }

    @Test
    fun demolish_onlyHqBlocked_secondHqAllowedWithCreditRefund() {
        val sim = GameSimulation()
        sim.startGame()

        val hq1 = sim.entities.first { it.alive && it.buildingType == BuildingType.HQ }
        assertEquals(1, sim.countTotalGalaxyPlayerHqs())

        val blockedReason = sim.demolishBlockedReason(hq1)
        assertEquals("CANNOT DEMOLISH ONLY HQ", blockedReason)
        val blockedRes = sim.demolishBuilding(hq1.id)
        assertFalse(blockedRes.removed)
        assertEquals("CANNOT DEMOLISH ONLY HQ", blockedRes.reason)
        assertTrue(hq1.alive)

        // Add second HQ -> now either HQ can be demolished with 50% Supply (70) + 50% Credit (40) [PH]
        val hq2 = sim.spawnUnscBuilding(BuildingType.HQ, hq1.x + 260f, hq1.y)
        assertEquals(2, sim.countTotalGalaxyPlayerHqs())
        assertNull(sim.demolishBlockedReason(hq2))

        val supBefore = sim.supply
        val crBefore = sim.credits
        val res = sim.demolishBuilding(hq2.id)
        assertTrue(res.removed)
        assertEquals(70, res.supplyRefund) // 50% of 140
        assertEquals(40, res.creditRefund) // 50% of 80
        assertEquals(supBefore + 70f, sim.supply, 0.001f)
        assertEquals(crBefore + 40f, sim.credits, 0.001f)
        assertEquals(1, sim.countTotalGalaxyPlayerHqs())
        assertEquals("CANNOT DEMOLISH ONLY HQ", sim.demolishBlockedReason(hq1))
    }

    @Test
    fun localPowerCap_neverNegative_blocksPlacementNeedReactor_andPausesLowestPriorityOnly() {
        val sim = GameSimulation()
        sim.startGame()

        val hq = sim.entities.first { it.alive && it.buildingType == BuildingType.HQ }
        val reactor = sim.entities.first { it.alive && it.buildingType == BuildingType.REACTOR }
        // Make sure local power cap is exactly 45 (HQ +15 + Reactor +30)
        assertEquals(45, sim.computeLocalPowerState().produced)

        // Add Barracks (-8), VehFactory (-12), Airpad (-14), Mine (-6 starter) -> used = 6+8+12+14 = 40 / 45
        val barracks = sim.spawnUnscBuilding(BuildingType.BARRACKS, hq.x + 180f, hq.y)
        val vehFac = sim.spawnUnscBuilding(BuildingType.VEHICLE_FACTORY, hq.x + 270f, hq.y)
        val airpad = sim.spawnUnscBuilding(BuildingType.AIRPAD, hq.x + 360f, hq.y)
        val mine = sim.entities.first { it.alive && it.buildingType == BuildingType.MINE }

        // Trying to place another Barracks (-8 -> 48 > 45) must be blocked with NEED REACTOR +3!
        val check = sim.checkBuildPlacement(BuildingType.BARRACKS, hq.x + 180f, hq.y + 180f)
        assertFalse(check.valid)
        assertEquals("NEED REACTOR +3", check.reason)

        // Now lose the Reactor (unassign + OFF) so cap drops from 45 to 15 while used is 40!
        // Partial pause MUST turn off lowest-priority consumers ONLY (Airpad -> VehFac -> Barracks), keeping Mine (6 <= 15), HQ, Reactor, Habitat ON!
        sim.entities.filter { it.assignedBuildingId == reactor.id }.forEach {
            it.assignedBuildingId = null
            it.orderType = OrderType.IDLE
        }
        reactor.staffPriority = StaffPriority.OFF

        val pState = sim.computeLocalPowerState()
        assertEquals(15, pState.produced)
        assertEquals(40, pState.used)
        assertTrue("Local power cap must never be negative", pState.produced >= 0 && pState.used >= 0)
        assertTrue("Airpad must pause first when over cap", airpad.id in pState.pausedBuildingIds)
        assertTrue("Vehicle Factory must pause second when over cap", vehFac.id in pState.pausedBuildingIds)
        assertFalse("Barracks + Mine (14 <= 15) must stay powered once Airpad+VehFac pause", barracks.id in pState.pausedBuildingIds)
        assertFalse("Mine (6 <= 15) must stay powered when partial pause covers deficit", mine.id in pState.pausedBuildingIds)
        assertFalse("HQ must never be paused by over-cap", hq.id in pState.pausedBuildingIds)
        assertFalse("Reactor must never be paused by over-cap", reactor.id in pState.pausedBuildingIds)

        // Add a second Mine (-6 -> 46 > 15; pausing Airpad+VehFac leaves 20 > 15 -> Barracks now pauses, leaving 12 <= 15!)
        val mine2 = sim.spawnUnscBuilding(BuildingType.MINE, hq.x - 240f, hq.y)
        val pState2 = sim.computeLocalPowerState()
        assertTrue("Barracks must pause third once remaining load exceeds 15", barracks.id in pState2.pausedBuildingIds)
        assertFalse("Starter Mine must stay powered", mine.id in pState2.pausedBuildingIds)
        assertFalse("Second Mine must stay powered (6+6=12 <= 15)", mine2.id in pState2.pausedBuildingIds)

        // Verify Habitat stays on even when power cap is 0
        val hab = sim.spawnUnscBuilding(BuildingType.HABITAT, hq.x - 160f, hq.y)
        assertFalse("Habitat must never be paused by over-cap", hab.id in sim.computeLocalPowerState().pausedBuildingIds)
    }

    @Test
    fun powerDeadlockRebalance_movesOneMineWorkerToPower_andNeverStealsFromOffMine() {
        val sim = GameSimulation()
        sim.startGame()

        val mine = sim.entities.first { it.alive && it.buildingType == BuildingType.MINE }
        val reactor = sim.entities.first { it.alive && it.buildingType == BuildingType.REACTOR }
        val hq = sim.entities.first { it.alive && it.buildingType == BuildingType.HQ }

        // Keep exactly 2 workers, both assigned to Mine, leaving Reactor & HQ unstaffed -> Power = 0!
        val civs = sim.entities.filter { it.alive && it.faction == Faction.UNSC && it.kind == EntityKind.CIVILIAN }
        civs.drop(2).forEach { it.alive = false }
        val kept = civs.take(2)
        kept.forEach {
            it.assignedBuildingId = mine.id
            it.orderType = OrderType.STAFF
            it.manualHoldTimerSec = 0f
        }
        mine.staffPriority = StaffPriority.NORMAL
        reactor.staffPriority = StaffPriority.NORMAL
        hq.staffPriority = StaffPriority.NORMAL
        assertEquals(0, sim.computeLocalPowerState().produced)

        val rebalanced = sim.autoAssignIdleStaffLocal()
        assertEquals(1, rebalanced)
        assertEquals("One worker must move to Reactor to break power deadlock", 1, sim.computeStaffCounts()[reactor.id] ?: 0)
        assertEquals("Remaining worker stays on Mine", 1, sim.computeStaffCounts()[mine.id] ?: 0)

        // Reset: Mine is AUTO OFF with both workers -> auto-staff must NOT steal from OFF Mine!
        kept.forEach {
            it.assignedBuildingId = mine.id
            it.orderType = OrderType.STAFF
            it.manualHoldTimerSec = 0f
        }
        mine.staffPriority = StaffPriority.OFF
        val stolen = sim.autoAssignIdleStaffLocal()
        assertEquals("Must NEVER steal workers from AUTO OFF Mine", 0, stolen)
        assertEquals(2, sim.computeStaffCounts()[mine.id] ?: 0)
        assertEquals(0, sim.computeStaffCounts()[reactor.id] ?: 0)
    }

    @Test
    fun manualCivilianMove_sets30sHold_andAutoStaffRespectsHoldUntilExpiry() {
        val sim = GameSimulation()
        sim.startGame()

        val mine = sim.entities.first { it.alive && it.buildingType == BuildingType.MINE }
        val civ = sim.entities.first { it.alive && it.faction == Faction.UNSC && it.kind == EntityKind.CIVILIAN }
        sim.entities.forEach { it.selected = false }
        civ.selected = true

        val msg = sim.issueOrderAt(mine.x + 220f, mine.y + 180f)
        assertTrue(msg.orEmpty().contains("HOLD 30s"))
        assertEquals(PlaceholderTuning.CIVILIAN_MANUAL_HOLD_SEC, civ.manualHoldTimerSec, 0.01f)
        assertNull(civ.assignedBuildingId)

        // During 25s of HOLD, auto-staff must NOT grab the civilian back
        repeat(500) { sim.tick(0.05f) } // 25s
        assertTrue(civ.manualHoldTimerSec > 4f)
        assertNull("Auto-staff must not steal civilian during 30s HOLD [PH]", civ.assignedBuildingId)

        // After HOLD expires (> 30s), auto-staff may claim the idle civilian again
        repeat(200) { sim.tick(0.05f) } // +10s (35s total)
        assertEquals(0f, civ.manualHoldTimerSec, 0.001f)
        assertNotNull("After HOLD expires, idle civilian auto-staffs again", civ.assignedBuildingId)
    }

    @Test
    fun resourceRoles_basicUnitsZeroCredit_noHiddenHqTrickles() {
        val marine = UnitCatalog.BARRACKS_UNITS.first { it.spriteId == UnitSpriteId.MARINE_SQUAD }
        val warthog = UnitCatalog.VEHICLE_UNITS.first { it.spriteId == UnitSpriteId.WARTHOG }
        val hornet = UnitCatalog.AIR_UNITS.first { it.spriteId == UnitSpriteId.HORNET }
        assertEquals(0, marine.creditCost)
        assertEquals(0, warthog.creditCost)
        assertEquals(0, hornet.creditCost)
        assertEquals(80, BuildingType.HQ.creditCost)
        assertEquals(0, BuildingType.HABITAT.creditCost)
        assertEquals(0, BuildingType.MINE.creditCost)
        assertEquals(0, BuildingType.REACTOR.creditCost)
        assertEquals(0, BuildingType.BARRACKS.creditCost)
        assertEquals(0, BuildingType.VEHICLE_FACTORY.creditCost)
        assertEquals(0, BuildingType.AIRPAD.creditCost)
        assertEquals(0, BuildingType.TURRET.creditCost)
        assertEquals(0, BuildingType.WALL.creditCost)
        assertEquals(0f, PlaceholderTuning.HQ_SUPPLY_TRICKLE, 0.0001f)
        assertEquals(0f, PlaceholderTuning.HQ_CREDIT_TRICKLE, 0.0001f)
    }

    @Test
    fun staffMinusTap_keepsAutoOnWithHold_longPressSetsAutoOff_plusRestoresAutoOn() {
        val sim = GameSimulation()
        sim.startGame()

        val mine = sim.entities.first { it.alive && it.buildingType == BuildingType.MINE }
        val civs = sim.entities.filter { it.alive && it.faction == Faction.UNSC && it.kind == EntityKind.CIVILIAN }.take(2)
        civs.forEach { assertTrue(sim.assignWorkerToBuilding(it, mine)) }
        assertEquals(StaffPriority.NORMAL, mine.staffPriority)

        // Default Staff − tap keeps AUTO ON and applies 30s HOLD [PH]
        val tapMinus = sim.staffBuildingMinus(mine.id)
        assertEquals(-1, tapMinus.changed)
        assertEquals("Tap Staff − must keep AUTO ON", StaffPriority.NORMAL, mine.staffPriority)
        val released = civs.first { it.assignedBuildingId != mine.id }
        assertEquals(PlaceholderTuning.CIVILIAN_MANUAL_HOLD_SEC, released.manualHoldTimerSec, 0.01f)

        // Long-press Staff − (setAutoOff = true) sets AUTO OFF
        val holdMinus = sim.staffBuildingMinus(mine.id, setAutoOff = true)
        assertEquals(-1, holdMinus.changed)
        assertEquals("Long-press Staff − must set AUTO OFF", StaffPriority.OFF, mine.staffPriority)

        // Staff + restores AUTO ON
        val plus = sim.staffBuildingPlus(mine.id)
        assertEquals(1, plus.changed)
        assertEquals("Staff + must restore AUTO ON", StaffPriority.NORMAL, mine.staffPriority)
    }

    @Test
    fun helpTextAndHudOrder_updatedForBuild1021() {
        val ref = (File("src/main/java/com/example/ui/ReferenceScreens.kt").takeIf { it.exists() }
            ?: File("app/src/main/java/com/example/ui/ReferenceScreens.kt")).readText()
        assertFalse("Stale '+4 Civilian cap each' text must be removed", ref.contains("+4 Civilian cap each"))
        assertTrue(ref.contains("13, 20, 26, 32, 37, 42, 46, 50"))
        assertTrue(ref.contains("Demolish"))
        assertTrue(ref.contains("8:00"))
        assertTrue(ref.contains("45s base"))
        assertTrue(ref.contains("Rifle Squad, Gun Buggy, Attack VTOL = 0 Cr"))

        val topBar = (File("src/main/java/com/example/ui/HudTopBar.kt").takeIf { it.exists() }
            ?: File("app/src/main/java/com/example/ui/HudTopBar.kt")).readText()
        val tokens = (File("src/main/java/com/example/ui/HudTokens.kt").takeIf { it.exists() }
            ?: File("app/src/main/java/com/example/ui/HudTokens.kt")).readText()
        val supIdx = topBar.indexOf(""""SUP"""")
        val crIdx = topBar.indexOf(""""CR*"""")
        val lpwrIdx = topBar.indexOf(""""L.PWR"""")
        val civIdx = topBar.indexOf(""""CIV"""")
        val spnIdx = topBar.indexOf(""""SPN*"""")
        assertTrue("Top bar order must be SUP, CR*, L.PWR, CIV, SPN*", supIdx in 0 until crIdx && crIdx < lpwrIdx && lpwrIdx < civIdx && civIdx < spnIdx)
        assertTrue("HudTokens must preserve SUP, CR*, POWER, CIVILIANS, CIV_SPAWN order", tokens.contains("TopBarMetric.SUPPLY") && tokens.contains("TopBarMetric.CIV_SPAWN"))
    }

    @Test
    fun spaceBoxSelect_wideDragPreservesDirection_neverFlipsOpposite() {
        val sim = GameSimulation()
        sim.startGame()

        val escort = sim.spaceActors.first { it.alive && it.kind == SpaceActorKind.UNSC_ESCORT }
        val transport = sim.spaceActors.first { it.alive && it.kind == SpaceActorKind.UNSC_TRANSPORT }
        // Place ships far apart spanning > half of Space width (1800 / 2 = 900 -> span 1200!)
        escort.x = 300f; escort.y = 500f
        transport.x = 1500f; transport.y = 520f

        // Wide Left -> Right drag (300..1500, width 1200 > 900 half-world) MUST select both ships inside box!
        val countLR = sim.selectSpaceBox(250f, 450f, 1550f, 600f)
        assertEquals("Wide L->R Space box drag must select both ships inside box", 2, countLR)
        assertTrue(escort.selected && transport.selected)

        // Wide Right -> Left drag (1550..250) MUST also select both ships inside box!
        sim.clearSpaceSelection()
        val countRL = sim.selectSpaceBox(1550f, 600f, 250f, 450f)
        assertEquals("Wide R->L Space box drag must select both ships inside box", 2, countRL)
        assertTrue(escort.selected && transport.selected)

        // Narrow drag outside ships selects 0
        sim.clearSpaceSelection()
        assertEquals(0, sim.selectSpaceBox(800f, 450f, 1000f, 600f))

        // Verify SpaceMapCanvas passes unwrapped world coords into latestBoxSelect
        val canvas = (File("src/main/java/com/example/game/render/SpaceMapCanvas.kt").takeIf { it.exists() }
            ?: File("app/src/main/java/com/example/game/render/SpaceMapCanvas.kt")).readText()
        assertTrue(canvas.contains("val wx1 = latestCamX + (s.x - size.width * 0.5f) / vp.scaleX"))
        assertTrue(canvas.contains("val wx2 = latestCamX + (e.x - size.width * 0.5f) / vp.scaleX"))
    }

    @Test
    fun saveSchemaV2_migratesToV3_andRoundTripsManualHoldTimer() {
        val sim = GameSimulation()
        sim.startGame()
        val civ = sim.entities.first { it.alive && it.faction == Faction.UNSC && it.kind == EntityKind.CIVILIAN }
        civ.manualHoldTimerSec = 17.5f

        val v3Json = sim.saveToJson()
        val obj = JSONObject(v3Json)
        assertTrue(GameSaveCodec.SAVE_SCHEMA_VERSION >= 3)
        assertEquals(GameSaveCodec.SAVE_SCHEMA_VERSION, obj.getInt("schemaVersion"))

        val reloadedV3 = GameSimulation()
        reloadedV3.loadFromJson(v3Json)
        val reloadedCiv = reloadedV3.entities.first { it.id == civ.id }
        assertEquals(17.5f, reloadedCiv.manualHoldTimerSec, 0.01f)

        // Simulate legacy v2 save without manualHoldTimerSec
        obj.put("schemaVersion", 2)
        val ents = obj.getJSONArray("activeEntities")
        for (i in 0 until ents.length()) {
            ents.getJSONObject(i).remove("manualHoldTimerSec")
        }
        val reloadedV2 = GameSimulation()
        reloadedV2.loadFromJson(obj.toString())
        assertTrue(reloadedV2.entities.all { it.manualHoldTimerSec == 0f })
    }
}
