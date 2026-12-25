package com.example

import com.example.game.sim.BuildingType
import com.example.game.sim.EntityKind
import com.example.game.sim.Faction
import com.example.game.sim.FloodStage
import com.example.game.sim.GameSimulation
import com.example.game.sim.OrderType
import com.example.game.sim.PlaceholderTuning
import com.example.game.sim.SimEntity
import com.example.game.sim.SpaceActorKind
import com.example.game.sim.SpaceCatalog
import com.example.game.sprites.UnitSpriteId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File

/**
 * Build 1.0.15 — BUGS 10, 41, 27 regression suite:
 * - Bug 10: Civilian staffing (tap building, Staff +/- assign/reassign/unassign, selected-civ Staff button,
 *   full-building reason, new Mine staffing, and actual staff-driven output).
 * - Bug 41: Ring Local % slow pacing (no 71% chain-aggro jump), single source of truth for stage/meter/objective,
 *   no pre-discovery leak, Pure Forms & pods Hive+ only.
 * - Bug 27: Travel/Land gated on physical fleet presence (no teleport while fleet elsewhere), and cargo summary
 *   reflects actual embarked/manifest cargo without re-rolling.
 */
@RunWith(RobolectricTestRunner::class)
class Build1015BugfixTest {

    // ---------- BUG 10: CIVILIAN STAFFING ----------

    @Test
    fun bug10_staffSelectedCivsToNewMine_andTapBuildingEnforcesMaxStaff() {
        val sim = GameSimulation()
        sim.startGame()

        val hq = sim.entities.first { it.alive && it.buildingType == BuildingType.HQ }
        val newMine = sim.placeBuilding(BuildingType.MINE, hq.x + 220f, hq.y + 40f)
        assertNotNull("New Mine should place cleanly near HQ", newMine)
        newMine!!
        assertEquals(2, sim.maxStaffFor(newMine))
        assertEquals(0, sim.computeStaffCounts()[newMine.id] ?: 0)

        // Ensure 3 player civilians exist so we can test overflow capping at maxStaff = 2
        val civs = sim.entities.filter { it.alive && it.faction == Faction.UNSC && it.kind == EntityKind.CIVILIAN }.toMutableList()
        while (civs.size < 3) {
            val extra = SimEntity(
                id = 9000 + civs.size,
                faction = Faction.UNSC,
                kind = EntityKind.CIVILIAN,
                spriteId = UnitSpriteId.CIV_WORKER,
                x = newMine.x - 90f,
                y = newMine.y + civs.size * 24f,
                radius = 12f,
                hp = 45f,
                maxHp = 45f,
            )
            sim.entities.add(extra)
            civs.add(extra)
        }

        // Select 3 civilians and tap the new Mine -> only 2 may be assigned (maxStaff = 2)
        sim.entities.forEach { it.selected = false }
        civs.take(3).forEach { it.selected = true }
        val msg = sim.issueOrderAt(newMine.x, newMine.y)
        assertNotNull(msg)
        val staffedAfterTap = sim.computeStaffCounts()[newMine.id] ?: 0
        assertEquals("Tap building must cap Mine staff at maxStaff=2", 2, staffedAfterTap)

        // Tapping full Mine with a 3rd unassigned civilian must report FULL (2/2)
        sim.entities.forEach { it.selected = false }
        val thirdCiv = civs.first { it.assignedBuildingId != newMine.id }
        thirdCiv.selected = true
        val fullMsg = sim.issueOrderAt(newMine.x, newMine.y).orEmpty()
        assertTrue("Expected FULL reason when tapping full Mine, got: $fullMsg", fullMsg.contains("FULL"))
        assertEquals(2, sim.computeStaffCounts()[newMine.id] ?: 0)
    }

    @Test
    fun bug10_staffBuildingPlusAndMinus_assignReassignUnassign_andFullBuildingReason() {
        val sim = GameSimulation()
        sim.startGame()

        val hq = sim.entities.first { it.alive && it.buildingType == BuildingType.HQ }
        val mine = sim.entities.first { it.alive && it.buildingType == BuildingType.MINE }
        val newMine = sim.placeBuilding(BuildingType.MINE, hq.x - 220f, hq.y + 40f)!!

        // Clear all assignments so we have idle civilians
        val civs = sim.entities.filter { it.alive && it.faction == Faction.UNSC && it.kind == EntityKind.CIVILIAN }
        civs.forEach {
            it.assignedBuildingId = null
            it.orderType = OrderType.IDLE
        }

        // Assign 1st & 2nd workers to newMine via Staff +
        val plus1 = sim.staffBuildingPlus(newMine.id)
        assertEquals(1, plus1.changed)
        assertEquals(1, sim.computeStaffCounts()[newMine.id] ?: 0)

        val plus2 = sim.staffBuildingPlus(newMine.id)
        assertEquals(1, plus2.changed)
        assertEquals(2, sim.computeStaffCounts()[newMine.id] ?: 0)

        // Building is now full -> Staff + must return 0 with clear FULL reason
        val plusFull = sim.staffBuildingPlus(newMine.id)
        assertEquals(0, plusFull.changed)
        assertTrue("Expected FULL reason, got: ${plusFull.reason}", plusFull.reason.contains("FULL"))

        // If all civs are assigned to HQ/newMine and we hit Staff + on an empty Mine, it reassigns one!
        val allAssigned = sim.entities.filter { it.alive && it.faction == Faction.UNSC && it.kind == EntityKind.CIVILIAN }
        allAssigned.forEach {
            it.assignedBuildingId = hq.id
            it.orderType = OrderType.STAFF
        }
        val reassignRes = sim.staffBuildingPlus(mine.id)
        assertEquals("Staff + should reassign a worker when 0 idle civs exist", 1, reassignRes.changed)
        assertEquals(1, sim.computeStaffCounts()[mine.id] ?: 0)

        // Unassign via Staff - -> worker returns to IDLE (signed delta -1)
        val minusRes = sim.staffBuildingMinus(mine.id)
        assertEquals(-1, minusRes.changed)
        assertEquals(0, sim.computeStaffCounts()[mine.id] ?: 0)
        val idleAfterMinus = sim.entities.count {
            it.alive && it.faction == Faction.UNSC && it.kind == EntityKind.CIVILIAN &&
                it.assignedBuildingId == null && it.orderType == OrderType.IDLE
        }
        assertTrue("Unassigned worker must become IDLE", idleAfterMinus >= 1)
    }

    @Test
    fun bug10_staffButtonWithSelectedCivsNeverReturnsFalseNoSlots() {
        val sim = GameSimulation()
        sim.startGame()

        val hq = sim.entities.first { it.alive && it.buildingType == BuildingType.HQ }
        val mine = sim.entities.first { it.alive && it.buildingType == BuildingType.MINE }
        val civ = sim.entities.first { it.alive && it.faction == Faction.UNSC && it.kind == EntityKind.CIVILIAN }

        // Put civilian on HQ while Mine has open slots (0/2) — previously caused false "NO IDLE CIVS OR OPEN SLOTS"!
        sim.entities.filter { it.alive && it.faction == Faction.UNSC && it.kind == EntityKind.CIVILIAN }.forEach {
            it.assignedBuildingId = hq.id
            it.orderType = OrderType.STAFF
        }
        sim.entities.forEach { it.selected = false }
        civ.selected = true

        val res = sim.staffSelectedOrIdleWithResult()
        assertEquals("Selected civ must be assigned to open Mine slot", 1, res.changed)
        assertFalse("Reason must NOT falsely say NO SLOTS", res.reason.contains("NO IDLE CIVS OR OPEN SLOTS"))
        assertEquals(mine.id, civ.assignedBuildingId)
    }

    @Test
    fun bug10_mineOutputChangesWithActualStaffCount() {
        val simUnstaffed = GameSimulation()
        simUnstaffed.startGame()
        val simStaffed = GameSimulation()
        simStaffed.startGame()

        // Strip all staff on simUnstaffed and set AUTO OFF (per Build 1.0.19 manual unassign truth)
        simUnstaffed.entities
            .filter { it.alive && it.faction == Faction.UNSC && it.kind == EntityKind.CIVILIAN }
            .forEach {
                it.assignedBuildingId = null
                it.orderType = OrderType.IDLE
            }
        simUnstaffed.entities
            .filter { it.isAnyPlayerBuilding }
            .forEach { it.staffPriority = com.example.game.sim.StaffPriority.OFF }
        val unstaffedStartSupply = simUnstaffed.supply
        val unstaffedStartCredits = simUnstaffed.credits

        // Fully staff the Mine (2/2) on simStaffed and place workers right beside the Mine
        val mineStaffed = simStaffed.entities.first { it.alive && it.buildingType == BuildingType.MINE }
        val staffedCivs = simStaffed.entities.filter { it.alive && it.faction == Faction.UNSC && it.kind == EntityKind.CIVILIAN }
        staffedCivs.take(2).forEach { w ->
            w.x = mineStaffed.x + 10f
            w.y = mineStaffed.y + 10f
            assertTrue(simStaffed.assignWorkerToBuilding(w, mineStaffed))
        }
        val staffedStartSupply = simStaffed.supply
        val staffedStartCredits = simStaffed.credits

        // Advance 10 seconds of economy ticks (200 ticks @ 0.05s)
        repeat(200) {
            simUnstaffed.tick(0.05f)
            simStaffed.tick(0.05f)
        }

        val unstaffedGain = simUnstaffed.supply - unstaffedStartSupply
        val staffedGain = simStaffed.supply - staffedStartSupply
        val unstaffedCredGain = simUnstaffed.credits - unstaffedStartCredits
        val staffedCredGain = simStaffed.credits - staffedStartCredits

        assertTrue("Staffed Mine (2/2) must yield more supply ($staffedGain) than unstaffed ($unstaffedGain)", staffedGain > unstaffedGain)
        assertTrue("Staffed Mine (2/2) must yield more credits ($staffedCredGain) than unstaffed ($unstaffedCredGain)", staffedCredGain > unstaffedCredGain)
    }

    // ---------- BUG 41: RING PACING & SINGLE SOURCE OF TRUTH LABELS ----------

    @Test
    fun bug41_ringLocalPercentStaysLowAt60sAnd120s_noChainAggroJumpTo71() {
        val sim = GameSimulation()
        sim.startGame()

        // 60 seconds idle
        repeat(1200) { sim.tick(0.05f) }
        val snap60 = sim.snapshot()
        val ring60 = snap60.spaceState.locations.first { it.id == SpaceCatalog.ID_RING }
        assertTrue("At 60s Ring local % must stay well below 71% (expected < 30%), got ${ring60.infestationPercent}%", ring60.infestationPercent < 30)
        assertEquals(FloodStage.FERAL, snap60.ringFloodStage)

        // 120 seconds idle
        repeat(1200) { sim.tick(0.05f) }
        val snap120 = sim.snapshot()
        val ring120 = snap120.spaceState.locations.first { it.id == SpaceCatalog.ID_RING }
        assertTrue("At 120s Ring local % must NOT snowball to 71% (expected < 45%), got ${ring120.infestationPercent}%", ring120.infestationPercent < 45)
        assertFalse("Undiscovered Ring must not leak before scouting", snap120.floodDiscovered)
    }

    @Test
    fun bug41_stageLabelMeterAndObjectiveAgreeFromSingleSourceOfTruth() {
        val sim = GameSimulation()
        sim.startGame()

        val pre = sim.snapshot()
        assertEquals(FloodStage.FERAL, pre.effectiveFloodStage)
        assertEquals(pre.effectiveFloodStage, pre.spaceState.effectiveFloodStage)
        assertFalse(pre.objectiveAlert.orEmpty().lowercase().contains("ring"))
        assertFalse(pre.objectiveAlert.orEmpty().lowercase().contains("flood"))

        // Advance Ring to Hive and discover it
        sim.travelToLocation(SpaceCatalog.ID_RING)
        sim.addFloodMassFromEvent(
            amount = FloodStage.HIVE.massThreshold,
            reasonTag = "TEST_HIVE",
            hostsConsumed = FloodStage.HIVE.consumedThreshold,
        )
        assertEquals(FloodStage.HIVE, sim.floodStage)

        // Travel back to Jungle — Ring is discovered at Hive, so effectiveFloodStage must stay HIVE everywhere!
        sim.travelToLocation(SpaceCatalog.ID_JUNGLE)
        val snap = sim.snapshot()
        assertTrue(snap.floodDiscovered)
        assertEquals(FloodStage.HIVE, snap.effectiveFloodStage)
        assertEquals(snap.effectiveFloodStage, snap.spaceState.effectiveFloodStage)
        assertTrue(
            "Objective alert must use effectiveFloodStage label (${snap.effectiveFloodStage.label}): ${snap.objectiveAlert}",
            snap.objectiveAlert.orEmpty().contains(snap.effectiveFloodStage.label),
        )

        // Static UI check: GameHudScreen and SpaceOverlayHud both wire effectiveFloodStage into InfestationThirdsMeter
        val hud = (File("src/main/java/com/example/ui/GameHudScreen.kt").takeIf { it.exists() }
            ?: File("app/src/main/java/com/example/ui/GameHudScreen.kt")).readText()
        assertTrue("GameHudScreen must pass stage = snap.effectiveFloodStage", hud.contains("stage = snap.effectiveFloodStage"))
        val spaceHud = (File("src/main/java/com/example/ui/SpaceOverlayHud.kt").takeIf { it.exists() }
            ?: File("app/src/main/java/com/example/ui/SpaceOverlayHud.kt")).readText()
        assertTrue("SpaceOverlayHud must pass stage = space.effectiveFloodStage", spaceHud.contains("stage = space.effectiveFloodStage"))
    }

    @Test
    fun bug41_pureFormsAndPodsBlockedInFeral_allowedInHive() {
        val sim = GameSimulation()
        sim.startGame()
        sim.travelToLocation(SpaceCatalog.ID_RING)

        assertFalse(sim.canSpawnPureForm(FloodStage.FERAL))
        assertTrue(sim.canSpawnPureForm(FloodStage.HIVE))

        val podsStart = sim.spaceActors.count { it.faction == Faction.FLOOD && !it.isPersistentShip }
        sim.addFloodMassFromEvent(PlaceholderTuning.POD_LAUNCH_MASS_THRESHOLD + 50, "FERAL_ONLY", hostsConsumed = 0)
        assertEquals("Feral must not launch pods", podsStart, sim.spaceActors.count { it.faction == Faction.FLOOD && !it.isPersistentShip })
        assertEquals("Feral must have 0 Pure Forms", 0, sim.entities.count { it.kind == EntityKind.FLOOD_PURE_FORM })
    }

    // ---------- BUG 27: TRAVEL / FLEET PRESENCE & REAL CARGO ----------

    @Test
    fun bug27_travelBlockedWhenFleetElsewhere_ordersFleetToFlyThenAllowsLanding() {
        val sim = GameSimulation()
        sim.startGame()

        // Starting fleet orbits Jungle, NOT Desert
        assertTrue("Fleet starts at Jungle", sim.isFleetPresentAt(SpaceCatalog.ID_JUNGLE))
        assertFalse("Fleet must NOT start at Desert", sim.isFleetPresentAt(SpaceCatalog.ID_DESERT))

        // Attempting travel with requireFleetAtDest = true must be blocked!
        assertFalse(
            "Travel must be blocked when fleet is not physically at Desert",
            sim.travelToLocation(SpaceCatalog.ID_DESERT, requireFleetAtDest = true),
        )
        assertEquals("Active sector must stay Jungle", SpaceCatalog.ID_JUNGLE, sim.snapshot().spaceState.activeLocationId)

        // Ordering fleet to Desert physically moves ship(s) in Space (no teleport)
        assertTrue(sim.orderFleetToLocation(SpaceCatalog.ID_DESERT))
        assertFalse("Fleet has not teleported immediately after order", sim.isFleetPresentAt(SpaceCatalog.ID_DESERT))

        // Simulate flight time until ships arrive at Desert
        var ticks = 0
        while (!sim.isFleetPresentAt(SpaceCatalog.ID_DESERT) && ticks < 1000) {
            sim.tick(0.05f)
            ticks++
        }
        assertTrue("Fleet should physically arrive at Desert after flight ticks ($ticks)", sim.isFleetPresentAt(SpaceCatalog.ID_DESERT))

        // Now travel with requireFleetAtDest = true succeeds!
        assertTrue(sim.travelToLocation(SpaceCatalog.ID_DESERT, requireFleetAtDest = true))
        assertEquals(SpaceCatalog.ID_DESERT, sim.snapshot().spaceState.activeLocationId)
    }

    @Test
    fun bug27_cargoSummaryMatchesActualEmbarkedAndManifestCargo_neverReRolls() {
        val sim = GameSimulation()
        sim.startGame()

        val transport = sim.spaceActors.first {
            it.alive && it.faction == Faction.UNSC && it.isPersistentShip && it.kind == SpaceActorKind.UNSC_TRANSPORT
        }
        val cargoMarine = SimEntity(
            id = 9901,
            faction = Faction.UNSC,
            kind = EntityKind.MARINE_SQUAD,
            spriteId = UnitSpriteId.MARINE_SQUAD,
            x = 0f,
            y = 0f,
            radius = 12f,
            hp = 80f,
            maxHp = 80f,
        )
        val cargoHog = SimEntity(
            id = 9902,
            faction = Faction.UNSC,
            kind = EntityKind.PASSIVE_VEHICLE,
            spriteId = UnitSpriteId.CIV_SUPPLY_TRUCK,
            x = 0f,
            y = 0f,
            radius = 16f,
            hp = 120f,
            maxHp = 120f,
        )
        transport.cargoUnits = listOf(cargoMarine, cargoHog)

        val summary1 = sim.actualFleetCargoSummaryAt(SpaceCatalog.ID_JUNGLE)
        val summary2 = sim.actualFleetCargoSummaryAt(SpaceCatalog.ID_JUNGLE)
        assertEquals("Cargo summary must be deterministic and never re-roll", summary1, summary2)
        assertTrue("Summary must report actual embarked count: $summary1", summary1.contains("Embarked (2)"))
        assertTrue("Summary must include embarked Marine: $summary1", summary1.contains(cargoMarine.displayName))
        assertTrue("Summary must include embarked vehicle: $summary1", summary1.contains(cargoHog.displayName))

        val snap = sim.snapshot()
        val jungle = snap.spaceState.locations.first { it.id == SpaceCatalog.ID_JUNGLE }
        assertEquals(summary1, jungle.actualCargoSummary)
        assertTrue(jungle.hasFleetPresent)
    }
}
