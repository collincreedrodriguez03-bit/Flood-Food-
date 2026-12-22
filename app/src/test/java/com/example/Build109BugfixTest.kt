package com.example

import com.example.game.GameUiState
import com.example.game.sim.EntityKind
import com.example.game.sim.Faction
import com.example.game.sim.GameSimulation
import com.example.game.sim.OrderType
import com.example.game.sim.PlaceholderTuning
import com.example.game.sim.SpaceActorKind
import com.example.game.sim.SpaceCatalog
import com.example.game.sim.SpaceOrderType
import com.example.game.sim.WrapMath
import com.example.game.sprites.UnitSpriteId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Build 1.0.9 Bugfix Tests — strictly covering Bugs 42 and 43:
 * - BUG 42: Unified Planet & Space RTS controls (starting Escort+Transport fleet, tap/box select,
 *   Move, Attack, Hold, Patrol, Escort, Dock/Claim, Rally, Control Groups 1/2, Orbital Support)
 *   plus non-static autonomous world movement with ZERO idle Flood Mass / wave timers.
 * - BUG 43: Battlefield-first collapsible HUD defaults (Space Destination panel & Alerts collapsed,
 *   Developer Mode OFF, contextual command bar hidden when nothing selected).
 */
class Build109BugfixTest {

    @Test
    fun bug42_startingSpaceFleetHasEscortAndTransportReadyToControl() {
        assertTrue("BUILD_VERSION should be set", PlaceholderTuning.BUILD_VERSION.startsWith("Build 1.0."))
        val sim = GameSimulation()
        val space = sim.snapshot().spaceState
        assertTrue("Space control must be unlocked immediately via starting fleet", space.canControlSpace)
        assertEquals(2, space.playerSpaceVehicles)
        assertTrue(space.actors.any { it.faction == Faction.UNSC && it.kind == SpaceActorKind.UNSC_ESCORT && it.spriteId == UnitSpriteId.PARIS })
        assertTrue(space.actors.any { it.faction == Faction.UNSC && it.kind == SpaceActorKind.UNSC_TRANSPORT && it.spriteId == UnitSpriteId.PHOENIX })
        assertTrue("Ring patrol Flood pods present for Space combat testing", space.actors.count { it.faction == Faction.FLOOD } >= 2)
    }

    @Test
    fun bug42_spaceUnifiedOrdersWorkForSelectBoxMoveAttackHoldPatrolEscortDockRallyAndGroups() {
        val sim = GameSimulation()
        sim.startGame()

        val escort = sim.spaceActors.first { it.faction == Faction.UNSC && it.kind == SpaceActorKind.UNSC_ESCORT }
        val transport = sim.spaceActors.first { it.faction == Faction.UNSC && it.kind == SpaceActorKind.UNSC_TRANSPORT }

        // Direct tap select escort
        val hit = sim.selectSpaceActorAt(escort.x, escort.y)
        assertNotNull(hit)
        assertEquals(escort.id, hit!!.id)
        assertEquals(1, sim.snapshot().spaceState.selectedSpaceCount)

        // Box select both ships
        val boxCount = sim.selectSpaceBox(
            minOf(escort.x, transport.x) - 30f,
            minOf(escort.y, transport.y) - 30f,
            maxOf(escort.x, transport.x) + 30f,
            maxOf(escort.y, transport.y) + 30f,
        )
        assertEquals(2, boxCount)

        // Control Group assign & recall
        assertEquals(2, sim.assignSpaceControlGroup(2))
        sim.clearSpaceSelection()
        assertEquals(0, sim.snapshot().spaceState.selectedSpaceCount)
        assertEquals(2, sim.selectSpaceGroup(2))

        // Move order
        val startX = escort.x
        sim.orderSpaceMove(escort.x + 180f, escort.y)
        repeat(20) { sim.tick(0.05f) }
        assertTrue("Escort should steer along Move order", WrapMath.distance(startX, escort.y, escort.x, escort.y, SpaceCatalog.SPACE_WIDTH, SpaceCatalog.SPACE_HEIGHT) > 30f)

        // Patrol order reverses back/forth
        sim.selectSpaceActorAt(escort.x, escort.y)
        assertTrue(sim.orderSpacePatrol(escort.x + 90f, escort.y))
        assertEquals(SpaceOrderType.PATROL, escort.orderType)
        repeat(20) { sim.tick(0.05f) } // 1.0s: reached endpoint (80u / 104 u/s = 0.77s)
        assertFalse("Patrol should toggle back after reaching endpoint", escort.patrolForward)
        repeat(20) { sim.tick(0.05f) } // 2.0s: returned to anchor and flipped forward again
        assertTrue("Patrol should toggle forward again after returning to anchor", escort.patrolForward)

        // Escort tracks transport
        assertTrue(sim.orderSpaceEscort(transport.id))
        assertEquals(SpaceOrderType.ESCORT, escort.orderType)
        assertEquals(transport.id, escort.escortTargetId)

        // Hold stops ship
        assertTrue(sim.orderSpaceHold())
        assertEquals(SpaceOrderType.HOLD, escort.orderType)

        // Dock moves toward Frozen Planet
        assertTrue(sim.orderSpaceDockAt(SpaceCatalog.ID_FROZEN))
        assertEquals(SpaceOrderType.DOCK, escort.orderType)

        // Rally pin updates world coordinates
        assertTrue(sim.setSpaceRallyPoint(SpaceCatalog.ID_JUNGLE, 740f, 700f))
        val jungle = sim.strategicLocations.first { it.id == SpaceCatalog.ID_JUNGLE }
        assertEquals(740f, jungle.rallyX, 0.01f)
        assertEquals(700f, jungle.rallyY, 0.01f)

        // Attack engages and destroys Flood pod in orbit
        val pod = sim.spaceActors.first { it.faction == Faction.FLOOD }
        escort.x = pod.x - 140f
        escort.y = pod.y
        sim.selectSpaceActorAt(escort.x, escort.y)
        assertTrue(sim.orderSpaceAttackNearest())
        assertEquals(SpaceOrderType.ATTACK, escort.orderType)
        repeat(100) { sim.tick(0.05f) }
        assertFalse("Escort should destroy engaged Flood Spore Pod", pod.alive)
    }

    @Test
    fun bug42_planetUnifiedPatrolEscortGroupsAndOrbitalSupportWork() {
        val sim = GameSimulation()
        sim.startGame()

        val marines = sim.entities.filter { it.kind == EntityKind.MARINE_SQUAD }
        assertEquals(2, marines.size)
        val m1 = marines[0]
        val m2 = marines[1]

        // Control Group 2 assign & recall
        sim.selectAt(m1.x, m1.y)
        assertEquals(1, sim.assignControlGroup(2))
        sim.clearSelection()
        assertEquals(1, sim.selectControlGroup(2))
        assertTrue(m1.selected)

        // Patrol order
        assertTrue(sim.orderSelectedPatrol(m1.x + 80f, m1.y))
        assertEquals(OrderType.PATROL, m1.orderType)

        // Escort order
        assertTrue(sim.orderSelectedEscort(m2.id))
        assertEquals(OrderType.ESCORT, m1.orderType)
        assertEquals(m2.id, m1.escortTargetId)

        // Orbital Support strikes planet Flood & triggers cooldown
        assertTrue(sim.snapshot().orbitalSupportReady)
        val targetFlood = sim.spawnFloodUnit(EntityKind.FLOOD_INFECTION, sim.hqPos.first + 200f, sim.hqPos.second - 200f)
        val hpBefore = targetFlood.hp
        assertTrue(sim.orderOrbitalSupportAt(targetFlood.x, targetFlood.y))
        assertFalse("Orbital support should enter cooldown after firing", sim.snapshot().orbitalSupportReady)
        assertTrue("Orbital salvo must damage Flood units in blast radius", targetFlood.hp < hpBefore || !targetFlood.alive)
    }

    @Test
    fun bug42_worldIsNotStaticWhileFloodMassAndWavesRemainZero() {
        val sim = GameSimulation()
        sim.startGame()

        val m1 = sim.entities.first { it.kind == EntityKind.MARINE_SQUAD }
        val civ = sim.entities.first { it.faction == Faction.UNSC && it.kind == EntityKind.CIVILIAN }
        val passiveCiv = sim.entities.first { it.faction == Faction.PASSIVE && it.kind == EntityKind.CIVILIAN && it.spriteId != com.example.game.sprites.UnitSpriteId.CIV_MILITIA }
        val passiveMilitia = sim.entities.first { it.faction == Faction.PASSIVE && it.spriteId == com.example.game.sprites.UnitSpriteId.CIV_MILITIA }
        val ship = sim.spaceActors.first { it.faction == Faction.UNSC && it.kind == SpaceActorKind.UNSC_TRANSPORT }

        val m0 = m1.x to m1.y
        val c0 = civ.x to civ.y
        val p0 = passiveCiv.x to passiveCiv.y
        val pm0 = passiveMilitia.x to passiveMilitia.y
        val s0 = ship.x to ship.y

        repeat(60) { sim.tick(0.05f) } // 3 seconds autonomous play (before Ring scouts reach outpost)

        assertEquals("Bug 41: Starting Marines remain IDLE unless ordered", m0, m1.x to m1.y)
        assertTrue("Staffed UNSC civilian should pace autonomously", civ.x != c0.first || civ.y != c0.second)
        assertTrue("Passive colony civilian should travel between buildings/vehicles", passiveCiv.x != p0.first || passiveCiv.y != p0.second)
        assertTrue("Passive city militia should patrol perimeter", passiveMilitia.x != pm0.first || passiveMilitia.y != pm0.second)
        assertTrue("Space transport should patrol Jungle orbit", ship.x != s0.first || ship.y != s0.second)

        // LOCKED rule preserved: zero idle Flood Mass or timer waves!
        assertEquals(0, sim.floodMass)
        assertEquals(0, sim.wavesLaunched)
    }

    @Test
    fun bug43_battlefieldFirstUiDefaultsCollapseSecondaryPanelsAndHideDebug() {
        val sim = GameSimulation()
        val state = GameUiState(snapshot = sim.snapshot())
        assertFalse("Space destination panel starts collapsed so starfield stays clean", state.showSpaceDestPanel)
        assertFalse("Space info/alerts card starts collapsed", state.showSpaceInfoCard)
        assertFalse("Developer debug overlay remains OFF by default", state.developerModeEnabled)
        assertEquals("No ships selected at start -> contextual Space bar hidden initially", 0, state.snapshot.spaceState.selectedSpaceCount)
        assertTrue("Objective panel is toggleable", state.showObjectiveCard)
        assertTrue("Minimap is toggleable", state.showMinimap)
    }
}
