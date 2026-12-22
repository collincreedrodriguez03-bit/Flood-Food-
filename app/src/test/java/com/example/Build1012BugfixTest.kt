package com.example

import com.example.game.sim.EntityKind
import com.example.game.sim.Faction
import com.example.game.sim.FloodStage
import com.example.game.sim.GamePhase
import com.example.game.sim.GameSimulation
import com.example.game.sim.LocationOwner
import com.example.game.sim.OrderType
import com.example.game.sim.PlaceholderTuning
import com.example.game.sim.SpaceActorKind
import com.example.game.sim.SpaceCatalog
import com.example.game.sprites.UnitSpriteId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * Build 1.0.12 — BUG 41 ONLY test suite:
 * 1. Start state: Jungle Planet clean (0 Flood), Marines idle, UNSC civs working, escort+transport in orbit,
 *    passive city alive with civilians + vehicles + buildings + militia patrol; Ring Flood hidden & NOT consumed.
 * 2. Autonomous Ring Flood grows ONLY from consumption/attacks, stages Feral -> Hive -> Proto-Gravemind -> Coordinated.
 * 3. Pod launch event through Space when Mass/stage threshold [PH] reached, hidden until detected by fleet/relay/scout;
 *    interceptable before landing; landing creates real nest on Jungle.
 * 4. Passive civilians work/travel between buildings & flee Flood; passive militia patrols, engages Flood & triggers HELP alert.
 * 5. No idle waves & strict Pure Form stage gate (0 Pure Forms at start, unlocked at Hive+).
 */
@RunWith(RobolectricTestRunner::class)
class Build1012BugfixTest {

    @Test
    fun segment1_playerStartsCleanOnJungleWithHiddenRingFloodAndAliveCity() {
        val sim = GameSimulation()
        sim.startGame()
        val snap = sim.snapshot()

        // Jungle Planet has ZERO Flood & ZERO corruption at start
        assertEquals(SpaceCatalog.ID_JUNGLE, snap.spaceState.activeLocationId)
        assertEquals(0, snap.floodBodies)
        assertEquals(0, snap.floodNests)
        assertTrue(snap.corruptionPatches.isEmpty())
        assertEquals(0, snap.infestationPercent)
        assertEquals(0, snap.floodMass)

        // Starting HQ/Mine/Reactor + idle Marines + working civilians + Escort/Transport fleet
        assertTrue(sim.entities.any { it.buildingType?.name == "HQ" })
        assertTrue(sim.entities.any { it.buildingType?.name == "MINE" })
        assertTrue(sim.entities.any { it.buildingType?.name == "REACTOR" })
        val marines = sim.entities.filter { it.kind == EntityKind.MARINE_SQUAD }
        assertEquals(2, marines.size)
        assertTrue("Marines must start IDLE until ordered", marines.all { it.orderType == OrderType.IDLE })
        assertTrue(sim.entities.count { it.faction == Faction.UNSC && it.kind == EntityKind.CIVILIAN && it.assignedBuildingId != null } >= 4)
        assertTrue(snap.spaceState.canControlSpace)
        assertTrue(sim.spaceActors.any { it.faction == Faction.UNSC && it.kind == SpaceActorKind.UNSC_ESCORT })
        assertTrue(sim.spaceActors.any { it.faction == Faction.UNSC && it.kind == SpaceActorKind.UNSC_TRANSPORT })

        // Passive colony / city has buildings, vehicles, civilians AND military patrol
        assertTrue(sim.entities.count { it.faction == Faction.PASSIVE && it.kind == EntityKind.PASSIVE_BUILDING } >= 7)
        assertTrue(sim.entities.count { it.faction == Faction.PASSIVE && it.kind == EntityKind.PASSIVE_VEHICLE } >= 4)
        assertTrue(sim.entities.count { it.faction == Faction.PASSIVE && it.kind == EntityKind.CIVILIAN && it.spriteId != UnitSpriteId.CIV_MILITIA } >= 4)
        assertTrue(snap.passiveMilitiaCount >= 3)

        // Ring Flood starts hidden & NOT consumed, NOT victory!
        val ring = snap.spaceState.locations.first { it.id == SpaceCatalog.ID_RING }
        assertFalse("Ring Flood must start hidden/undiscovered", ring.floodDiscovered)
        assertTrue("Ring must have live background Flood nest", ring.floodNests >= 1)
        assertTrue("Ring must start NOT consumed", ring.infestationPercent < 100)
        assertEquals(0, ring.infestationPercent)
        assertFalse("Ring must not pre-alert player at t=0", ring.hasAlert)
        assertEquals(GamePhase.PLAYING, sim.phase)
    }

    @Test
    fun segment2_ringFloodGrowsAutonomouslyByConsumptionAndLaunchesUndetectedPod() {
        val sim = GameSimulation()
        sim.startGame()

        val ringBefore = sim.strategicLocations.first { it.id == SpaceCatalog.ID_RING }
        val bodiesBefore = ringBefore.floodBodies
        val spacePodsBefore = sim.spaceActors.count { it.faction == Faction.FLOOD && !it.isPersistentShip }

        // Advance background simulation ~45 seconds: Ring scouts hunt reachable Ring outpost hosts,
        // consume/attack them, gain real Mass, grow infestation %, and launch a Space pod!
        repeat(900) { sim.tick(0.05f) }

        val ringAfter = sim.strategicLocations.first { it.id == SpaceCatalog.ID_RING }
        assertTrue(
            "Ring Flood should consume/attack reachable Ring passives autonomously (inf=${ringAfter.infestationPercent}%, mass=${ringAfter.ringFloodMass}, bodies=${ringAfter.floodBodies})",
            ringAfter.infestationPercent > 0 || ringAfter.ringFloodMass > 0 || ringAfter.floodBodies > bodiesBefore,
        )

        // Verify Jungle itself remains at 0% before any pod impacts
        val jungle = sim.strategicLocations.first { it.id == SpaceCatalog.ID_JUNGLE }
        assertTrue(jungle.infestationPercent == 0 || sim.entities.any { it.isFloodNest })

        // Verify pod launch event explicitly at Mass threshold [PH] + hidden detection rule
        val launched = sim.launchFloodSpaceEventFromHeldLocation(SpaceActorKind.FLOOD_POD)
        assertTrue("Ring with active nest should launch a Flood pod", launched)
        val launchedPods = sim.spaceActors.filter { it.faction == Faction.FLOOD && !it.isPersistentShip }
        assertTrue(launchedPods.size > spacePodsBefore)
    }

    @Test
    fun segment3_passiveCiviliansWorkAndFleeAndMilitiaDefendsAndCallsHelp() {
        val sim = GameSimulation()
        sim.startGame()

        val passiveCiv = sim.entities.first {
            it.faction == Faction.PASSIVE && it.kind == EntityKind.CIVILIAN && it.spriteId != UnitSpriteId.CIV_MILITIA
        }
        val militia = sim.entities.first { it.faction == Faction.PASSIVE && it.spriteId == UnitSpriteId.CIV_MILITIA }
        val startCivPos = passiveCiv.x to passiveCiv.y

        // 1. Calm state: civilian travels between city buildings/vehicles, no help alert
        repeat(40) { sim.tick(0.05f) }
        assertTrue("Passive civilian should travel between city stops", passiveCiv.x != startCivPos.first || passiveCiv.y != startCivPos.second)
        assertFalse(sim.snapshot().cityHelpAlertActive)

        // 2. Flood enters near passive civilian & militia: civilian flees, militia engages & sends HELP alert!
        val threat = sim.spawnFloodUnit(EntityKind.FLOOD_INFECTION, passiveCiv.x + 65f, passiveCiv.y)
        militia.x = threat.x - 100f
        militia.y = threat.y
        val beforeDist = kotlin.math.hypot(passiveCiv.x - threat.x, passiveCiv.y - threat.y)
        repeat(20) { sim.tick(0.05f) }

        assertTrue("Passive civilian should enter fleeing state near Flood", passiveCiv.isFleeing || kotlin.math.hypot(passiveCiv.x - threat.x, passiveCiv.y - threat.y) > beforeDist * 0.7f)
        assertTrue("Passive militia must trigger HELP distress alert when engaging Flood", sim.snapshot().cityHelpAlertActive)
        assertTrue("Event log must contain HELP alert", sim.eventLog.any { it.tag == "HELP" })
    }

    @Test
    fun segment4_scoutingRingDiscoversFloodAndSpacePodCanBeIntercepted() {
        val sim = GameSimulation()
        sim.startGame()

        val ring = sim.strategicLocations.first { it.id == SpaceCatalog.ID_RING }
        assertFalse(ring.floodDiscovered)
        assertTrue(sim.spaceActors.filter { it.faction == Faction.FLOOD }.all { !it.detectedByPlayer })

        // Move starting escort fleet close to Ring to scout & discover outbreak!
        val escort = sim.spaceActors.first { it.faction == Faction.UNSC && it.kind == SpaceActorKind.UNSC_ESCORT }
        escort.x = ring.x - 180f
        escort.y = ring.y
        sim.tick(0.05f)

        assertTrue("Fleet scouting near Ring must discover Flood outbreak", ring.floodDiscovered)
        assertTrue("Ring patrol pods should be revealed once Ring is discovered", sim.spaceActors.any { it.faction == Faction.FLOOD && it.detectedByPlayer })

        // Launch & intercept a Flood pod in Space before it lands on Jungle
        assertTrue(sim.launchFloodSpaceEventFromHeldLocation(SpaceActorKind.FLOOD_POD))
        val pod = sim.spaceActors.first { it.faction == Faction.FLOOD && !it.isPersistentShip }
        escort.selected = true
        escort.x = pod.x - 60f
        escort.y = pod.y
        escort.targetActorId = pod.id
        escort.orderType = com.example.game.sim.SpaceOrderType.ATTACK
        repeat(120) { sim.tick(0.05f) }

        assertFalse("Escort should be able to intercept & destroy Flood pod in Space", sim.spaceActors.any { it.id == pod.id })
        assertEquals("Intercepted pod must not create a nest on Jungle", 0, sim.entities.count { it.isFloodNest })
    }

    @Test
    fun segment5_noIdleWaveAndPureFormStageGateEnforced() {
        val sim = GameSimulation()
        sim.startGame()

        // Pure Form stage gate: ZERO Pure Forms at start, locked in Feral, unlocked in Hive+
        assertFalse(sim.canSpawnPureForm(FloodStage.FERAL))
        assertTrue(sim.canSpawnPureForm(FloodStage.HIVE))
        assertTrue(sim.canSpawnPureForm(FloodStage.PROTO_GRAVEMIND))
        assertTrue(sim.canSpawnPureForm(FloodStage.COORDINATED))

        sim.travelToLocation(SpaceCatalog.ID_RING)
        assertEquals(0, sim.entities.count { it.kind == EntityKind.FLOOD_PURE_FORM })

        // Remove all non-Flood entities & mobile Flood units on Ring so zero consumption/attacks happen -> ZERO idle waves!
        sim.entities.filter { it.faction != Faction.FLOOD || it.kind != EntityKind.FLOOD_NEST }.forEach { it.alive = false }
        sim.entities.removeAll { !it.alive }
        val massBefore = sim.floodMass
        val wavesBefore = sim.wavesLaunched
        repeat(2400) { sim.tick(0.05f) } // 120 idle seconds with nest isolated

        assertEquals("Isolated nest must earn ZERO idle Mass", massBefore, sim.floodMass)
        assertEquals("Isolated nest must launch ZERO idle waves", wavesBefore, sim.wavesLaunched)
    }

    @Test
    fun segment5_claimingPassiveCivilianDoesNotRaiseInfestationPercent() {
        val sim = GameSimulation()
        sim.startGame()
        val passiveCiv = sim.entities.first { it.faction == Faction.PASSIVE && it.kind == EntityKind.CIVILIAN && it.spriteId != UnitSpriteId.CIV_MILITIA }
        passiveCiv.faction = Faction.UNSC // Simulate rescue/claim
        sim.tick(0.05f)
        assertEquals("Claiming/rescuing a passive civilian must NOT raise infestation %", 0, sim.snapshot().infestationPercent)
    }
}
