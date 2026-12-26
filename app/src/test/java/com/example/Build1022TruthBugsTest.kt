package com.example

import com.example.game.sim.EntityKind
import com.example.game.sim.Faction
import com.example.game.sim.FloodStage
import com.example.game.sim.GamePhase
import com.example.game.sim.GameSaveCodec
import com.example.game.sim.GameSimulation
import com.example.game.sim.LocationOwner
import com.example.game.sim.OrbitalOrderResult
import com.example.game.sim.PlaceholderTuning
import com.example.game.sim.SpaceActor
import com.example.game.sim.SpaceActorKind
import com.example.game.sim.SpaceCatalog
import com.example.game.sim.SpaceOrderType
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
 * Build 1.0.22 — Ignored Truth Bugs tests:
 * 1. Infection persistence (Jungle 3 bodies + 1 nest + 45% survives leave/return; remote Space pod hit writes to sectorStates).
 * 2. Victory truth (no victory while ANY Space Flood pod/carrier/infected ship/spore alive).
 * 3. Ghost fleet (dead player ships removed from fleet count, fleetSpriteIds, selection, Orbital Salvo).
 * 4. Teleport truth (Pelican land and Orbital Salvo blocked when fleet/transport too far from active sector).
 * 5. Free stuff removed (paid convoy with no free owner/base/defense HP/Hornet/bonus; real fleet strike w/ cooldown & no free ship;
 *    real escort bombardment kills real Flood body; cargo button/summary returns real local cargo "Empty bay", no random preview).
 * 6. Save schema v3 -> v4 migration defaults spacePodInfestationPct and fleetStrikeCooldownSec safely.
 */
@RunWith(RobolectricTestRunner::class)
class Build1022TruthBugsTest {

    @Test
    fun infectionPersistence_jungleThreeBodiesOneNest45Percent_survivesLeaveAndReturn() {
        val sim = GameSimulation(seed = 102201)
        sim.startGame()

        // Hit Jungle with a Carrier pod (+45% pod infestation, 1 nest + 2 real bodies) and add 1 more real body -> 3 bodies, 1 nest, 45%
        val jungle = sim.strategicLocations.first { it.id == SpaceCatalog.ID_JUNGLE }
        sim.spaceActors.add(
            SpaceActor(
                id = 9001,
                kind = SpaceActorKind.FLOOD_CARRIER,
                faction = Faction.FLOOD,
                label = "Test Carrier",
                x = jungle.x + 8f,
                y = jungle.y,
                originId = SpaceCatalog.ID_RING,
                targetId = jungle.id,
                orderType = SpaceOrderType.DOCK,
                targetLocationId = jungle.id,
                targetX = jungle.x,
                targetY = jungle.y,
                speed = 200f,
                damage = 10f,
            ),
        )
        sim.tick(0.05f)
        val nest = sim.entities.firstOrNull { it.isFloodNest }
        assertNotNull("Pod impact must spawn real Flood nest on Jungle", nest)
        sim.spawnFloodUnit(EntityKind.FLOOD_INFECTION, nest!!.x - 60f, nest.y + 40f)
        // Sync stats via snapshot & confirm Jungle has 3 bodies, 1 nest, 45%
        val beforeLeave = sim.snapshot()
        assertEquals(3, beforeLeave.floodBodies)
        assertEquals(1, beforeLeave.floodNests)
        assertEquals(45, beforeLeave.infestationPercent)

        // Leave to Frozen and return to Jungle
        assertTrue(sim.travelToLocation(SpaceCatalog.ID_FROZEN))
        assertEquals(SpaceCatalog.ID_FROZEN, sim.activeLocationId)
        assertTrue(sim.travelToLocation(SpaceCatalog.ID_JUNGLE))
        val afterReturn = sim.snapshot()

        assertEquals("Jungle Flood bodies must persist across leave/return", 3, afterReturn.floodBodies)
        assertEquals("Jungle Flood nest must persist across leave/return", 1, afterReturn.floodNests)
        assertEquals("Jungle 45% infestation must persist across leave/return", 45, afterReturn.infestationPercent)
        assertEquals("Jungle Flood Mass must remain 0 on pod impact alone (Build 1.0.23)", 0, afterReturn.floodMass)
    }

    @Test
    fun infectionPersistence_remoteSpacePodHitWritesIntoSectorState() {
        val sim = GameSimulation(seed = 102202)
        sim.startGame()

        // Active sector is Jungle; hit Desert with a Flood pod remotely
        val desert = sim.strategicLocations.first { it.id == SpaceCatalog.ID_DESERT }
        sim.spaceActors.add(
            SpaceActor(
                id = 9002,
                kind = SpaceActorKind.FLOOD_POD,
                faction = Faction.FLOOD,
                label = "Remote Pod",
                x = desert.x + 8f,
                y = desert.y,
                originId = SpaceCatalog.ID_RING,
                targetId = desert.id,
                orderType = SpaceOrderType.DOCK,
                targetLocationId = desert.id,
                targetX = desert.x,
                targetY = desert.y,
                speed = 200f,
                damage = 10f,
            ),
        )
        sim.tick(0.05f)
        assertEquals(2, desert.floodBodies)
        assertEquals(1, desert.floodNests)
        assertEquals(25, desert.infestationPercent)

        // Now travel to Desert and verify real entities, nest, and 25% are actually present
        assertTrue(sim.travelToLocation(SpaceCatalog.ID_DESERT))
        val snap = sim.snapshot()
        assertEquals("Remote pod bodies must exist inside Desert sector", 2, snap.floodBodies)
        assertEquals("Remote pod nest must exist inside Desert sector", 1, snap.floodNests)
        assertEquals("Remote pod infestation % must persist when landing", 25, snap.infestationPercent)
    }

    @Test
    fun victoryTruth_aliveSpaceFloodBlocksVictoryEvenWithZeroSurfaceFlood() {
        val sim = GameSimulation(seed = 102203)
        sim.startGame()

        // Clear all surface Flood on Ring & active Jungle, keep 1 alive Space Flood Carrier
        sim.travelToLocation(SpaceCatalog.ID_RING)
        sim.entities.removeAll { it.isFloodBody || it.isFloodNest }
        sim.travelToLocation(SpaceCatalog.ID_JUNGLE)
        sim.entities.removeAll { it.isFloodBody || it.isFloodNest }
        // Remove all existing Space Flood then add 1 specific alive Space Flood Carrier
        sim.spaceActors.removeAll { it.faction == Faction.FLOOD }
        val carrier = SpaceActor(
            id = 9003,
            kind = SpaceActorKind.FLOOD_CARRIER,
            faction = Faction.FLOOD,
            label = "Last Carrier",
            x = 900f,
            y = 540f,
            originId = SpaceCatalog.ID_RING,
            targetId = SpaceCatalog.ID_JUNGLE,
            orderType = SpaceOrderType.HOLD,
            hp = 500f,
            maxHp = 500f,
            isPersistentShip = true,
        )
        sim.spaceActors.add(carrier)

        sim.tick(0.05f)
        assertEquals("Must NOT declare victory while Space Flood Carrier is alive", GamePhase.PLAYING, sim.phase)
        assertFalse("Snapshot winConditionMet must be false", sim.snapshot().winConditionMet)
        assertEquals(1, sim.snapshot().totalGlobalSpaceFlood)

        // Destroy the last Space Flood actor -> victory triggers cleanly
        carrier.alive = false
        sim.tick(0.05f)
        assertEquals(0, sim.snapshot().totalGlobalSpaceFlood)
        assertEquals("Victory must trigger once surface AND Space Flood are gone", GamePhase.VICTORY, sim.phase)
        assertTrue(sim.snapshot().winConditionMet)
    }

    @Test
    fun ghostFleet_deadShipsRemovedFromCountSelectionAndOrbitalSalvo() {
        val sim = GameSimulation(seed = 102204)
        sim.startGame()

        sim.spaceActors.filter { it.faction == Faction.UNSC && it.isPersistentShip }.forEach {
            it.selected = true
            it.alive = false
        }
        sim.tick(0.05f)

        val snap = sim.snapshot()
        assertEquals("Dead ships must yield fleet count 0", 0, sim.playerSpaceVehicles)
        assertEquals("Dead ships must clear fleetSpriteIds", 0, sim.fleetSpriteIds.size)
        assertEquals("Dead ships must not stay selected", 0, snap.spaceState.selectedSpaceCount)
        assertFalse("canControlSpace must be false with 0 alive ships", snap.spaceState.canControlSpace)
        assertFalse("orbitalSupportReady must be false with 0 alive ships", snap.orbitalSupportReady)

        val salvo = sim.orderOrbitalSupportWithResult(500f, 500f)
        assertTrue(salvo is OrbitalOrderResult.Invalid)
        assertTrue(
            "Exact NO FLEET reason required, got: ${(salvo as OrbitalOrderResult.Invalid).reason}",
            salvo.reason.contains("NO FLEET"),
        )
    }

    @Test
    fun teleportTruth_farTransportCannotLand_andFleetAwayBlocksOrbitalSalvo() {
        val sim = GameSimulation(seed = 102205)
        sim.startGame()

        // Lift starter Pelican into orbit, then move ALL UNSC ships far away to Frozen Planet
        val pelican = sim.findTransport()
        assertNotNull(pelican)
        assertTrue(sim.liftTransportToOrbit(pelican!!.id))

        val frozen = sim.strategicLocations.first { it.id == SpaceCatalog.ID_FROZEN }
        sim.spaceActors.filter { it.faction == Faction.UNSC && it.isPersistentShip }.forEach {
            it.x = frozen.x
            it.y = frozen.y
            it.orderType = SpaceOrderType.HOLD
            it.selected = (it.spriteId == UnitSpriteId.PELICAN)
        }

        // Far Pelican cannot land on Jungle
        val landResult = sim.landSpaceTransportWithResult()
        assertFalse("Pelican far from Jungle must NOT teleport-land", landResult.ok)
        assertTrue(
            "Blocked reason must explain distance, got: ${landResult.reason}",
            landResult.reason.contains("TOO FAR"),
        )
        val snap = sim.snapshot()
        assertFalse("hasFleetAtActiveSector must be false when fleet is at Frozen", snap.hasFleetAtActiveSector)
        assertFalse("orbitalSupportReady must be false when fleet is away", snap.orbitalSupportReady)
        assertFalse("selectedSpaceCanLand must be false when transport is far", snap.spaceState.selectedSpaceCanLand)
        assertNotNull("selectedSpaceLandBlockedReason must be populated", snap.spaceState.selectedSpaceLandBlockedReason)

        // Orbital Salvo blocked when fleet is at Frozen
        val salvo = sim.orderOrbitalSupportWithResult(500f, 500f)
        assertTrue(salvo is OrbitalOrderResult.Invalid)
        assertTrue(
            "Blocked reason must state NO FLEET AT JUNGLE, got: ${(salvo as OrbitalOrderResult.Invalid).reason}",
            salvo.reason.contains("NO FLEET AT"),
        )

        // Move Pelican back into Jungle orbit -> landing succeeds!
        val jungle = sim.strategicLocations.first { it.id == SpaceCatalog.ID_JUNGLE }
        val orbitalPelican = sim.spaceActors.first { it.faction == Faction.UNSC && it.spriteId == UnitSpriteId.PELICAN }
        orbitalPelican.x = jungle.x + 20f
        orbitalPelican.y = jungle.y - 20f
        val okLand = sim.landSpaceTransportWithResult(orbitalPelican.id)
        assertTrue("Pelican inside Jungle orbit radius must land cleanly", okLand.ok)
    }

    @Test
    fun freeStuffRemoved_paidConvoyRealStrikeRealBombardmentAndHonestEmptyCargo() {
        val sim = GameSimulation(seed = 102206)
        sim.startGame()

        // 1. Cargo starts honest "Empty bay" with zero random preview
        assertEquals("Empty bay", sim.actualFleetCargoSummaryAt(SpaceCatalog.ID_JUNGLE))
        assertEquals("Empty bay", sim.prepareFleetCargoPreview())
        assertEquals("No transport at destination", sim.actualFleetCargoSummaryAt(SpaceCatalog.ID_FROZEN))

        // 2. Convoy requires real loaded cargo, costs real Supply/Credit, delivers exact cargo, and grants NO free owner/base/defense/Hornet
        val blockedEmpty = sim.sendTransportConvoyWithResult(SpaceCatalog.ID_FROZEN)
        assertFalse("Empty bay convoy must be blocked", blockedEmpty.ok)
        assertTrue(blockedEmpty.reason.contains("EMPTY BAY"))

        val pelican = sim.findTransport()!!
        val marine = sim.entities.first { it.alive && it.faction == Faction.UNSC && it.kind == EntityKind.MARINE_SQUAD }
        val marineId = marine.id
        marine.x = pelican.x
        marine.y = pelican.y
        marine.selected = true
        sim.orderSelectedEmbark(pelican.id)
        assertTrue(sim.liftTransportToOrbit(pelican.id))

        val supBefore = sim.supply
        val crBefore = sim.credits
        val fleetBeforeConvoy = sim.playerSpaceVehicles
        val convRes = sim.sendTransportConvoyWithResult(SpaceCatalog.ID_FROZEN)
        assertTrue(convRes.reason, convRes.ok)
        assertEquals("Convoy must reuse existing transport without spawning a duplicate", fleetBeforeConvoy, sim.playerSpaceVehicles)
        assertEquals(supBefore - PlaceholderTuning.CONVOY_SUPPLY_COST, sim.supply, 0.5f)
        assertEquals(crBefore - PlaceholderTuning.CONVOY_CREDIT_COST, sim.credits, 0.5f)
        repeat(260) { sim.tick(0.05f) }
        val frozen = sim.strategicLocations.first { it.id == SpaceCatalog.ID_FROZEN }
        assertEquals(LocationOwner.PASSIVE, frozen.owner)
        assertFalse(frozen.hasPlayerBase)
        assertEquals(0f, frozen.orbitalDefenseHp, 0.01f)
        assertEquals(null, sim.entities.firstOrNull { it.spriteId == UnitSpriteId.HORNET })
        assertTrue(sim.travelToLocation(SpaceCatalog.ID_FROZEN))
        assertTrue("Convoy must deliver real embarked Marine to Frozen", sim.entities.any { it.id == marineId && it.alive })
        assertTrue(sim.travelToLocation(SpaceCatalog.ID_JUNGLE))

        // 3. Fleet Strike dispatches existing real ship (no free ship spawned), enforces cooldown, and kills real Flood body
        val shipsBefore = sim.playerSpaceVehicles
        val ring = sim.strategicLocations.first { it.id == SpaceCatalog.ID_RING }
        val bodiesBefore = ring.floodBodies
        val strike1 = sim.sendFleetStrikeWithResult(SpaceCatalog.ID_RING)
        assertTrue(strike1.ok)
        assertEquals("Fleet Strike must NEVER spawn a free ship", shipsBefore, sim.playerSpaceVehicles)
        assertTrue("Fleet Strike must enter cooldown [PH]", sim.fleetStrikeCooldownSec > 0f)

        val strike2 = sim.sendFleetStrikeWithResult(SpaceCatalog.ID_RING)
        assertFalse("Second immediate Fleet Strike must be blocked by cooldown", strike2.ok)
        assertTrue(strike2.reason.contains("COOLDOWN"))

        // Let the real escort arrive and bombard Ring
        repeat(260) { sim.tick(0.05f) }
        assertTrue(
            "Escort bombardment must kill real Flood bodies on Ring (before=$bodiesBefore, after=${ring.floodBodies})",
            ring.floodBodies < bodiesBefore,
        )
    }

    @Test
    fun saveSchemaV4_migratesLegacyV3SaveWithSafeDefaults() {
        val sim = GameSimulation(seed = 102207)
        sim.startGame()
        val jsonV4 = sim.saveToJson()
        val obj = JSONObject(jsonV4)
        assertEquals(GameSaveCodec.SAVE_SCHEMA_VERSION, obj.getInt("schemaVersion"))

        // Simulate legacy v3 save without Build 1.0.22 fields
        obj.put("schemaVersion", 3)
        obj.remove("spacePodInfestationPct")
        obj.remove("fleetStrikeCooldownSec")
        val sectors = obj.getJSONArray("sectorStates")
        for (i in 0 until sectors.length()) {
            sectors.getJSONObject(i).remove("spacePodInfestationPct")
        }

        val loadedSim = GameSimulation(seed = 999)
        loadedSim.loadFromJson(obj.toString())
        assertEquals(0f, loadedSim.fleetStrikeCooldownSec, 0.001f)
        assertEquals(sim.worldSeed, loadedSim.worldSeed)
        assertTrue(loadedSim.verifyStateInvariants().isEmpty())
    }
}
