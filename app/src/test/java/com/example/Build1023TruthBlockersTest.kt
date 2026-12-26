package com.example

import com.example.game.sim.EntityKind
import com.example.game.sim.Faction
import com.example.game.sim.GamePhase
import com.example.game.sim.GameSimulation
import com.example.game.sim.LocationOwner
import com.example.game.sim.PlaceholderTuning
import com.example.game.sim.SpaceActor
import com.example.game.sim.SpaceActorKind
import com.example.game.sim.SpaceCatalog
import com.example.game.sim.SpaceOrderType
import com.example.game.sprites.UnitSpriteId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * Build 1.0.23 — Truth Blockers Only:
 * 1. Pod impact grants ZERO Flood Mass / totalMassEarned on both loaded and unloaded planets.
 * 2. Pod infestation % clears on active planet and Ring when all surface Flood bodies & nests are removed (no bombardment needed).
 * 3. Convoy charges ONLY for a valid dispatch with real loaded cargo, reuses the exact transport ship, and delivers exact cargo on arrival.
 * 4. Regression checks: Space Flood alive blocks victory; embark/orbit/land creates no ghost/duplicate fleet; infection persists while Flood remains.
 */
@RunWith(RobolectricTestRunner::class)
class Build1023TruthBlockersTest {

    private fun spawnIncomingPod(
        sim: GameSimulation,
        id: Int,
        kind: SpaceActorKind,
        targetId: String,
    ) {
        val target = sim.strategicLocations.first { it.id == targetId }
        sim.spaceActors.add(
            SpaceActor(
                id = id,
                kind = kind,
                faction = Faction.FLOOD,
                label = "Test ${kind.label}",
                x = target.x + 8f,
                y = target.y,
                originId = SpaceCatalog.ID_RING,
                targetId = target.id,
                orderType = SpaceOrderType.DOCK,
                targetLocationId = target.id,
                targetX = target.x,
                targetY = target.y,
                speed = 200f,
                damage = 10f,
            ),
        )
    }

    @Test
    fun podImpact_loadedAndUnloadedPlanets_grantsZeroFloodMassAndZeroTotalMassEarned() {
        val sim = GameSimulation(seed = 102301)
        sim.startGame()
        assertEquals(0, sim.floodMass)
        assertEquals(0, sim.totalMassEarned)

        // Loaded (active) planet Jungle hit by Flood Pod
        spawnIncomingPod(sim, 9101, SpaceActorKind.FLOOD_POD, SpaceCatalog.ID_JUNGLE)
        sim.tick(0.05f)
        val jungleSnap = sim.snapshot()
        assertEquals("Active pod impact must still spawn real Flood nest", 1, jungleSnap.floodNests)
        assertEquals("Active pod impact must still spawn real Flood bodies", 2, jungleSnap.floodBodies)
        assertEquals("Active pod impact must raise pod infestation %", 25, jungleSnap.infestationPercent)
        assertEquals("Pod impact must grant ZERO floodMass on active planet", 0, sim.floodMass)
        assertEquals("Pod impact must grant ZERO totalMassEarned on active planet", 0, sim.totalMassEarned)

        // Unloaded (remote) planet Desert hit by Flood Carrier
        spawnIncomingPod(sim, 9102, SpaceActorKind.FLOOD_CARRIER, SpaceCatalog.ID_DESERT)
        sim.tick(0.05f)
        val desertLoc = sim.strategicLocations.first { it.id == SpaceCatalog.ID_DESERT }
        assertEquals("Remote pod impact must still spawn real Flood nest", 1, desertLoc.floodNests)
        assertEquals("Remote pod impact must still spawn real Flood bodies", 2, desertLoc.floodBodies)
        assertEquals("Remote pod impact must raise Desert infestation %", 45, desertLoc.infestationPercent)
        assertEquals("Remote pod impact must grant ZERO ringFloodMass", 0, desertLoc.ringFloodMass)

        assertTrue(sim.travelToLocation(SpaceCatalog.ID_DESERT))
        assertEquals("Desert floodMass must remain 0 after pod impact", 0, sim.floodMass)
        assertEquals("Desert totalMassEarned must remain 0 after pod impact", 0, sim.totalMassEarned)
    }

    @Test
    fun podInfestation_clearsOnActivePlanetAndRing_whenAllFloodAndNestsRemovedWithoutBombardment() {
        val sim = GameSimulation(seed = 102302)
        sim.startGame()

        // Hit active Jungle with a Flood Pod -> 25% pod infestation, 2 bodies, 1 nest
        spawnIncomingPod(sim, 9201, SpaceActorKind.FLOOD_POD, SpaceCatalog.ID_JUNGLE)
        sim.tick(0.05f)
        assertEquals(25, sim.snapshot().infestationPercent)

        // Wipe all surface Flood bodies + nests directly (no orbital bombardment)
        sim.entities.removeAll { it.isFloodBody || it.isFloodNest }
        val clearedJungleSnap = sim.snapshot()
        assertEquals(0, clearedJungleSnap.floodBodies)
        assertEquals(0, clearedJungleSnap.floodNests)
        assertEquals("Jungle pod infestation % must clear immediately when all Flood + nests are gone", 0, clearedJungleSnap.infestationPercent)
        sim.tick(0.05f)
        assertEquals(0, sim.strategicLocations.first { it.id == SpaceCatalog.ID_JUNGLE }.infestationPercent)

        // Repeat on Ring: hit Ring remotely, verify %, then wipe Ring while remote and tick from Jungle
        spawnIncomingPod(sim, 9202, SpaceActorKind.FLOOD_POD, SpaceCatalog.ID_RING)
        sim.tick(0.05f)
        val ringLoc = sim.strategicLocations.first { it.id == SpaceCatalog.ID_RING }
        assertTrue("Ring pod infestation % must be > 0 while Flood remains", ringLoc.infestationPercent >= 25)

        assertTrue(sim.travelToLocation(SpaceCatalog.ID_RING))
        sim.entities.removeAll { it.isFloodBody || it.isFloodNest }
        // Return to Jungle so Ring background sync also runs and clears stale pod %
        assertTrue(sim.travelToLocation(SpaceCatalog.ID_JUNGLE))
        sim.tick(0.05f)
        assertEquals("Ring pod infestation % must clear when all Ring Flood + nests are gone", 0, ringLoc.infestationPercent)
    }

    @Test
    fun convoy_invalidOrEmptyBay_chargesNothingAndShowsClearReason() {
        val sim = GameSimulation(seed = 102303)
        sim.startGame()
        val startSup = sim.supply
        val startCr = sim.credits
        val startFleet = sim.playerSpaceVehicles

        // 1. Same world blocked — no charge
        val sameWorld = sim.sendTransportConvoyWithResult(SpaceCatalog.ID_JUNGLE)
        assertFalse(sameWorld.ok)
        assertEquals(startSup, sim.supply, 0.001f)
        assertEquals(startCr, sim.credits, 0.001f)

        // 2. Empty bay at origin blocked — no charge
        val emptyBay = sim.sendTransportConvoyWithResult(SpaceCatalog.ID_FROZEN)
        assertFalse(emptyBay.ok)
        assertTrue("Expected empty bay reason, got: ${emptyBay.reason}", emptyBay.reason.contains("EMPTY BAY"))
        assertTrue("Must mention NO CHARGE, got: ${emptyBay.reason}", emptyBay.reason.contains("NO CHARGE"))
        assertEquals(startSup, sim.supply, 0.001f)
        assertEquals(startCr, sim.credits, 0.001f)
        assertEquals(startFleet, sim.playerSpaceVehicles)

        // 3. No transport at origin blocked — no charge
        val frozen = sim.strategicLocations.first { it.id == SpaceCatalog.ID_FROZEN }
        sim.spaceActors.filter { it.faction == Faction.UNSC && it.kind == SpaceActorKind.UNSC_TRANSPORT }.forEach {
            it.x = frozen.x
            it.y = frozen.y
        }
        val noTransport = sim.sendTransportConvoyWithResult(SpaceCatalog.ID_DESERT)
        assertFalse(noTransport.ok)
        assertTrue("Expected no transport reason, got: ${noTransport.reason}", noTransport.reason.contains("NO TRANSPORT"))
        assertEquals(startSup, sim.supply, 0.001f)
        assertEquals(startCr, sim.credits, 0.001f)

        // 4. Insufficient resources with loaded cargo blocked — no charge
        val pelican = sim.findTransport()!!
        val marine = sim.entities.first { it.alive && it.faction == Faction.UNSC && it.kind == EntityKind.MARINE_SQUAD }
        marine.x = pelican.x
        marine.y = pelican.y
        marine.selected = true
        sim.orderSelectedEmbark(pelican.id)
        assertTrue(sim.liftTransportToOrbit(pelican.id))

        val lowResObj = org.json.JSONObject(sim.saveToJson())
        lowResObj.put("supply", 10.0)
        lowResObj.put("credits", 5.0)
        sim.loadFromJson(lowResObj.toString())
        assertEquals(10f, sim.supply, 0.001f)
        assertEquals(5f, sim.credits, 0.001f)
        val broke = sim.sendTransportConvoyWithResult(SpaceCatalog.ID_FROZEN)
        assertFalse(broke.ok)
        assertTrue("Expected resource reason, got: ${broke.reason}", broke.reason.contains("NO CHARGE"))
        assertEquals(10f, sim.supply, 0.001f)
        assertEquals(5f, sim.credits, 0.001f)
    }

    @Test
    fun convoy_validLoadedCargo_deductsCostDeliversExactCargoNoDuplicateFleetOrFreeRewards() {
        val sim = GameSimulation(seed = 102304)
        sim.startGame()

        val pelican = sim.findTransport()
        assertNotNull(pelican)
        val marines = sim.entities
            .filter { it.alive && it.faction == Faction.UNSC && it.kind == EntityKind.MARINE_SQUAD }
            .take(2)
        assertEquals(2, marines.size)
        val carriedIds = marines.map { it.id }.toSet()
        marines.forEach {
            it.x = pelican!!.x
            it.y = pelican.y
            it.selected = true
        }
        sim.orderSelectedEmbark(pelican!!.id)
        assertTrue(sim.liftTransportToOrbit(pelican.id))

        // Verify origin cargo manifest accurately shows both Marines
        val originManifest = sim.actualFleetCargoSummaryAt(SpaceCatalog.ID_JUNGLE)
        assertTrue("Expected embarked count 2 in manifest, got: $originManifest", originManifest.contains("Embarked (2)"))

        val supBefore = sim.supply
        val crBefore = sim.credits
        val fleetBefore = sim.playerSpaceVehicles
        val actorCountBefore = sim.spaceActors.size

        val res = sim.sendTransportConvoyWithResult(SpaceCatalog.ID_FROZEN)
        assertTrue(res.reason, res.ok)
        assertTrue(res.reason.contains("Embarked (2)"))
        assertEquals(supBefore - PlaceholderTuning.CONVOY_SUPPLY_COST, sim.supply, 0.01f)
        assertEquals(crBefore - PlaceholderTuning.CONVOY_CREDIT_COST, sim.credits, 0.01f)
        assertEquals("Convoy must NEVER spawn a duplicate ship", fleetBefore, sim.playerSpaceVehicles)
        assertEquals("Convoy must reuse existing SpaceActor", actorCountBefore, sim.spaceActors.size)

        // Advance until arrival at Frozen Planet
        repeat(320) { sim.tick(0.05f) }

        val frozen = sim.strategicLocations.first { it.id == SpaceCatalog.ID_FROZEN }
        assertEquals(LocationOwner.PASSIVE, frozen.owner)
        assertFalse(frozen.hasPlayerBase)
        assertEquals(0f, frozen.orbitalDefenseHp, 0.01f)
        assertEquals("Empty bay", sim.actualFleetCargoSummaryAt(SpaceCatalog.ID_FROZEN))
        assertTrue(sim.spaceAlerts.any { it.message.contains("Convoy delivered to ${frozen.name}") && it.message.contains("Embarked (2)") })

        // Verify exact cargo IDs arrived on Frozen surface and are NOT duplicated on Jungle
        val jungleStillHas = sim.entities.any { it.id in carriedIds }
        assertFalse("Delivered cargo must not remain duplicated on Jungle", jungleStillHas)
        assertTrue(sim.travelToLocation(SpaceCatalog.ID_FROZEN))
        val deliveredOnFrozen = sim.entities.filter { it.id in carriedIds && it.alive }
        assertEquals("Exact 2 embarked Marines must be delivered to Frozen", 2, deliveredOnFrozen.size)
        assertEquals(null, sim.entities.firstOrNull { it.spriteId == UnitSpriteId.HORNET })
    }

    @Test
    fun regression_spaceFloodBlocksVictory_embarkOrbitLandNoGhostDuplicate_infectionPersistsWhileFloodRemains() {
        val sim = GameSimulation(seed = 102305)
        sim.startGame()

        // 1. Infection persists while Flood remains (and Flood Mass stays 0 from pod impact alone)
        spawnIncomingPod(sim, 9501, SpaceActorKind.FLOOD_POD, SpaceCatalog.ID_DESERT)
        sim.tick(0.05f)
        assertTrue(sim.travelToLocation(SpaceCatalog.ID_DESERT))
        val d1 = sim.snapshot()
        assertEquals(2, d1.floodBodies)
        assertEquals(1, d1.floodNests)
        assertEquals(25, d1.infestationPercent)
        assertEquals(0, d1.floodMass)
        assertTrue(sim.travelToLocation(SpaceCatalog.ID_JUNGLE))
        assertTrue(sim.travelToLocation(SpaceCatalog.ID_DESERT))
        val d2 = sim.snapshot()
        assertEquals(2, d2.floodBodies)
        assertEquals(1, d2.floodNests)
        assertEquals(25, d2.infestationPercent)
        assertEquals(0, d2.floodMass)

        // 2. Embark -> Orbit -> Land creates no ghost/duplicate fleet
        assertTrue(sim.travelToLocation(SpaceCatalog.ID_JUNGLE))
        val shipsBefore = sim.playerSpaceVehicles
        val pelican = sim.findTransport()!!
        val civ = sim.entities.first { it.alive && it.faction == Faction.UNSC && it.kind == EntityKind.CIVILIAN }
        val civId = civ.id
        civ.x = pelican.x
        civ.y = pelican.y
        sim.entities.forEach { it.selected = false }
        civ.selected = true
        sim.orderSelectedEmbark(pelican.id)
        assertTrue(sim.liftTransportToOrbit(pelican.id))
        assertEquals(shipsBefore + 1, sim.playerSpaceVehicles)
        val orbPelican = sim.spaceActors.first { it.faction == Faction.UNSC && it.spriteId == UnitSpriteId.PELICAN }
        assertTrue(sim.landSpaceTransportWithResult(orbPelican.id).ok)
        assertEquals(shipsBefore, sim.playerSpaceVehicles)
        val landedPelican = sim.findTransport()!!
        assertTrue("Landed Pelican must still hold exact embarked civilian before unload", landedPelican.embarkedCargo.any { it.id == civId })
        assertEquals(1, sim.unloadTransportCargo(landedPelican.id))
        assertEquals(1, sim.entities.count { it.id == civId && it.alive })
        assertTrue(sim.verifyStateInvariants().isEmpty())

        // 3. Space Flood alive blocks victory even with zero surface Flood
        sim.travelToLocation(SpaceCatalog.ID_RING)
        sim.entities.removeAll { it.isFloodBody || it.isFloodNest }
        sim.travelToLocation(SpaceCatalog.ID_DESERT)
        sim.entities.removeAll { it.isFloodBody || it.isFloodNest }
        sim.travelToLocation(SpaceCatalog.ID_JUNGLE)
        sim.entities.removeAll { it.isFloodBody || it.isFloodNest }
        sim.spaceActors.removeAll { it.faction == Faction.FLOOD }
        val pod = SpaceActor(
            id = 9502,
            kind = SpaceActorKind.FLOOD_POD,
            faction = Faction.FLOOD,
            label = "Straggler Pod",
            x = 900f,
            y = 540f,
            originId = SpaceCatalog.ID_RING,
            targetId = SpaceCatalog.ID_JUNGLE,
            orderType = SpaceOrderType.HOLD,
            hp = 120f,
            maxHp = 120f,
        )
        sim.spaceActors.add(pod)
        sim.tick(0.05f)
        assertEquals(GamePhase.PLAYING, sim.phase)
        pod.alive = false
        sim.tick(0.05f)
        assertEquals(GamePhase.VICTORY, sim.phase)
    }
}
