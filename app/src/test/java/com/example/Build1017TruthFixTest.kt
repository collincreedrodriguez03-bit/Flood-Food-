package com.example

import com.example.game.sim.EntityKind
import com.example.game.sim.Faction
import com.example.game.sim.GameSimulation
import com.example.game.sim.LocationOwner
import com.example.game.sim.SimEntity
import com.example.game.sim.SpaceActorKind
import com.example.game.sim.SpaceCatalog
import com.example.game.sprites.UnitSpriteId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * Build 1.0.17 — Part 2 Truth Fix Tests:
 * 1. travelToLocation must NOT grant free UNSC owner, player base, orbital HP, or Falcon.
 * 2. actualFleetCargoSummaryAt uses local transport only:
 *    - No local transport -> "No transport at destination"
 *    - Empty local transport -> "Empty bay" (never falls back to another transport, fleetCargoPreview, or cargoSummary)
 *    - Embarked units on local transport -> reports actual embarked units
 */
@RunWith(RobolectricTestRunner::class)
class Build1017TruthFixTest {

    @Test
    fun travelToPassiveWorld_grantsNoFreeOwnerBaseOrbitalHpOrFalcon() {
        val sim = GameSimulation(seed = 101701)
        sim.startGame()

        val frozen = sim.strategicLocations.first { it.id == SpaceCatalog.ID_FROZEN }
        val ownerBefore = frozen.owner
        val baseBefore = frozen.hasPlayerBase
        val orbitalBefore = frozen.orbitalDefenseHp
        val alertsBefore = sim.spaceAlerts.size

        assertEquals(LocationOwner.PASSIVE, ownerBefore)
        assertFalse(baseBefore)
        assertTrue(sim.playerSpaceVehicles > 0)

        assertTrue(sim.travelToLocation(SpaceCatalog.ID_FROZEN))

        assertEquals("travelToLocation must not grant free UNSC owner", ownerBefore, frozen.owner)
        assertEquals("travelToLocation must not grant free hasPlayerBase", baseBefore, frozen.hasPlayerBase)
        assertEquals("travelToLocation must not grant free orbitalDefenseHp", orbitalBefore, frozen.orbitalDefenseHp, 0.001f)
        assertNull("travelToLocation must not spawn a free Falcon", sim.entities.firstOrNull { it.spriteId == UnitSpriteId.FALCON })
        assertFalse(
            "travelToLocation must not log free Falcon landing alert",
            sim.spaceAlerts.dropLast(alertsBefore).any { it.message.contains("Falcon air unit docked") },
        )
    }

    @Test
    fun actualFleetCargoSummaryAt_noLocalTransportReturnsExactMessage_evenWhenTransportExistsElsewhere() {
        val sim = GameSimulation(seed = 101702)
        sim.startGame()

        val transport = sim.spaceActors.first {
            it.alive && it.faction == Faction.UNSC && it.isPersistentShip && it.kind == SpaceActorKind.UNSC_TRANSPORT
        }
        // Give the remote Jungle transport real cargo + misleading cargoSummary text
        transport.cargoUnits = listOf(
            SimEntity(
                id = 8801,
                faction = Faction.UNSC,
                kind = EntityKind.MARINE_SQUAD,
                spriteId = UnitSpriteId.MARINE_SQUAD,
                x = 0f,
                y = 0f,
                radius = 12f,
                hp = 100f,
                maxHp = 100f,
            ),
        )
        val idx = sim.spaceActors.indexOfFirst { it.id == transport.id }
        sim.spaceActors[idx] = transport.copy(cargoSummary = "Fake preview manifest")

        assertEquals(
            "Remote transport must not leak cargo summary to Frozen",
            "No transport at destination",
            sim.actualFleetCargoSummaryAt(SpaceCatalog.ID_FROZEN),
        )
        assertEquals(
            "Unknown location must return exact no-transport message",
            "No transport at destination",
            sim.actualFleetCargoSummaryAt("unknown_sector"),
        )
    }

    @Test
    fun actualFleetCargoSummaryAt_emptyLocalTransportReturnsEmptyBay_ignoringCargoSummaryAndPreview() {
        val sim = GameSimulation(seed = 101703)
        sim.startGame()

        val transport = sim.spaceActors.first {
            it.alive && it.faction == Faction.UNSC && it.isPersistentShip && it.kind == SpaceActorKind.UNSC_TRANSPORT
        }
        transport.cargoUnits = emptyList()
        val idx = sim.spaceActors.indexOfFirst { it.id == transport.id }
        sim.spaceActors[idx] = transport.copy(cargoSummary = "Stale random preview: 3x Marines")

        assertEquals(
            "Empty local transport must report 'Empty bay' without cargoSummary/fleetCargoPreview fallback",
            "Empty bay",
            sim.actualFleetCargoSummaryAt(SpaceCatalog.ID_JUNGLE),
        )
    }

    @Test
    fun actualFleetCargoSummaryAt_reportsRealEmbarkedUnitsAtDestinationOnly() {
        val sim = GameSimulation(seed = 101704)
        sim.startGame()

        val transport = sim.spaceActors.first {
            it.alive && it.faction == Faction.UNSC && it.isPersistentShip && it.kind == SpaceActorKind.UNSC_TRANSPORT
        }
        val marine = SimEntity(
            id = 8802,
            faction = Faction.UNSC,
            kind = EntityKind.MARINE_SQUAD,
            spriteId = UnitSpriteId.MARINE_SQUAD,
            x = 0f,
            y = 0f,
            radius = 12f,
            hp = 100f,
            maxHp = 100f,
        )
        transport.cargoUnits = listOf(marine)

        val summary = sim.actualFleetCargoSummaryAt(SpaceCatalog.ID_JUNGLE)
        assertTrue("Expected real embarked summary, got: $summary", summary.contains("Embarked (1)"))
        assertTrue("Expected Marine display name, got: $summary", summary.contains(marine.displayName))
        assertEquals("Desert has no local transport", "No transport at destination", sim.actualFleetCargoSummaryAt(SpaceCatalog.ID_DESERT))
    }
}
