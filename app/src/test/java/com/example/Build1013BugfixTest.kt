package com.example

import com.example.game.GameViewModel
import com.example.game.sim.BuildingType
import com.example.game.sim.EntityKind
import com.example.game.sim.Faction
import com.example.game.sim.GameSimulation
import com.example.game.sim.InteractionMode
import com.example.game.sim.OrbitalOrderResult
import com.example.game.sim.OrderType
import com.example.game.sim.PlaceholderTuning
import com.example.game.sim.SpaceActorKind
import com.example.game.sim.SpaceCatalog
import com.example.game.sim.UnitCatalog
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
 * Build 1.0.13 — BUG 44 ONLY regression suite:
 * - Orbital Salvo separate from Embark/Orbit; works with ANY or NO unit selected.
 * - Orbital invalid-tap feedback (OOB, NaN, cooldown, no fleet), Cancel, Back, and timeout.
 * - Embark civilians/infantry/vehicles to Pelican with PH capacity enforcement.
 * - Lift to Orbit carries real cargo to Space; Land + Unload restores exact units with zero dupes/loss.
 * - Air unit dock vs hover behavior.
 * - Freeze/crash safety stress test across rapid Orbital/Embark/Selection/Travel/Production/NaN inputs.
 */
@RunWith(RobolectricTestRunner::class)
class Build1013BugfixTest {

    @Test
    fun orbitalSalvo_separateFromEmbark_andWorksWithZeroSelectedUnits() {
        val sim = GameSimulation()
        sim.startGame()
        sim.clearSelection()
        assertEquals(0, sim.entities.count { it.selected })

        val flood = sim.spawnFloodUnit(EntityKind.FLOOD_COMBAT, 1200f, 1200f)
        val hpBefore = flood.hp
        val result = sim.orderOrbitalSupportWithResult(1200f, 1200f)
        assertTrue("Orbital Salvo must fire with zero units selected", result is OrbitalOrderResult.Fired)
        val fired = result as OrbitalOrderResult.Fired
        assertTrue("Orbital Salvo should hit Flood inside blast radius", fired.hits >= 1)
        assertTrue("Flood HP must decrease after Orbital Salvo", flood.hp < hpBefore)
        assertFalse("Orbital should enter cooldown after firing", sim.snapshot().orbitalSupportReady)
        assertTrue("Cooldown must be positive [PH]", sim.snapshot().orbitalSupportCooldownSec > 0f)

        // Confirm separate HUD/order design in source
        val hud = (File("src/main/java/com/example/ui/GameHudScreen.kt").takeIf { it.exists() }
            ?: File("app/src/main/java/com/example/ui/GameHudScreen.kt")).readText()
        val topBar = (File("src/main/java/com/example/ui/HudTopBar.kt").takeIf { it.exists() }
            ?: File("app/src/main/java/com/example/ui/HudTopBar.kt")).readText()
        assertTrue("Orbital button must live in primary dock with testTag", hud.contains("""testTag = "cmd_orbital_support""""))
        assertTrue("Separate Embark button must exist", hud.contains("""testTag = "cmd_embark""""))
        assertTrue("Orbital targeting banner must have explicit Cancel button", topBar.contains("""testTag("orbital_cancel_button")"""))
        assertTrue("OrderType.EMBARK must exist separately", OrderType.entries.contains(OrderType.EMBARK))
    }

    @Test
    fun orbitalSalvo_invalidTapFeedback_cancel_andViewModelBack() {
        val sim = GameSimulation()
        sim.startGame()

        // 1. Out of bounds rejected before clamping
        val oobLow = sim.orderOrbitalSupportWithResult(-120f, 500f)
        assertTrue(oobLow is OrbitalOrderResult.Invalid)
        assertTrue((oobLow as OrbitalOrderResult.Invalid).reason.contains("OUTSIDE ARENA"))

        val oobHigh = sim.orderOrbitalSupportWithResult(sim.worldWidth + 50f, 500f)
        assertTrue(oobHigh is OrbitalOrderResult.Invalid)
        assertTrue((oobHigh as OrbitalOrderResult.Invalid).reason.contains("OUTSIDE ARENA"))

        // 2. Non-finite coordinates rejected safely
        assertTrue(sim.orderOrbitalSupportWithResult(Float.NaN, 100f) is OrbitalOrderResult.Invalid)
        assertTrue(sim.orderOrbitalSupportWithResult(100f, Float.POSITIVE_INFINITY) is OrbitalOrderResult.Invalid)

        // 3. Cooldown rejected explicitly
        assertTrue(sim.orderOrbitalSupportWithResult(800f, 800f) is OrbitalOrderResult.Fired)
        val cd = sim.orderOrbitalSupportWithResult(800f, 800f)
        assertTrue(cd is OrbitalOrderResult.Invalid)
        assertTrue((cd as OrbitalOrderResult.Invalid).reason.contains("COOLDOWN"))

        // 4. ViewModel targeting mode with zero units selected, invalid tap keeps mode, Cancel/Back exits
        val vm = GameViewModel()
        vm.startSlice1()
        vm.clearCurrentSelection()
        vm.toggleOrbitalSupportMode()
        assertEquals(InteractionMode.ORBITAL_SUPPORT, vm.uiState.value.mode)
        assertTrue(vm.uiState.value.orbitalTargetingRemainingSec > 0f)
        assertNotNull(vm.uiState.value.orbitalPreviewWorld)

        vm.onMapTap(-100f, 100f)
        assertEquals("Invalid OOB tap should keep targeting active", InteractionMode.ORBITAL_SUPPORT, vm.uiState.value.mode)
        assertTrue(vm.uiState.value.orderToast.orEmpty().contains("OUTSIDE ARENA"))

        vm.navigateBack()
        assertEquals("Back must cancel ORBITAL_SUPPORT", InteractionMode.COMMAND, vm.uiState.value.mode)
        assertEquals(0f, vm.uiState.value.orbitalTargetingRemainingSec, 0.001f)

        vm.toggleOrbitalSupportMode()
        assertEquals(InteractionMode.ORBITAL_SUPPORT, vm.uiState.value.mode)
        vm.cancelOrbitalSupportMode()
        assertEquals(InteractionMode.COMMAND, vm.uiState.value.mode)

        // 5. No-fleet case gives explicit reason
        val noFleetSim = GameSimulation()
        noFleetSim.startGame()
        noFleetSim.spaceActors.removeAll { it.faction == Faction.UNSC }
        val fleetField = noFleetSim.javaClass.getDeclaredField("playerSpaceVehicles")
        fleetField.isAccessible = true
        fleetField.setInt(noFleetSim, 0)
        val nf = noFleetSim.orderOrbitalSupportWithResult(500f, 500f)
        assertTrue(nf is OrbitalOrderResult.Invalid)
        assertTrue((nf as OrbitalOrderResult.Invalid).reason.contains("NO FLEET"))
    }

    @Test
    fun embark_enforcesCapacityPH_forCivsInfantryAndVehicles() {
        val sim = GameSimulation()
        sim.startGame()

        val pelican = sim.findTransport()
        assertNotNull("Starter docked Pelican should exist for Embark/Orbit testing [PH]", pelican)
        pelican!!
        assertEquals(PlaceholderTuning.PELICAN_CARGO_CAPACITY, pelican.cargoCapacity)

        // Place 2 Marines (1+1) + 3 Civilians (1+1+1) right next to Pelican -> 5 weight vs 4 cap
        val marines = sim.entities.filter { it.kind == EntityKind.MARINE_SQUAD }
        val civs = sim.entities.filter { it.faction == Faction.UNSC && it.kind == EntityKind.CIVILIAN }.take(3)
        sim.clearSelection()
        (marines + civs).forEach {
            it.x = pelican.x + 12f
            it.y = pelican.y + 12f
            it.selected = true
        }
        val msg = sim.orderSelectedEmbark(pelican.id)
        assertTrue("Feedback must report boarded count: $msg", msg.contains("EMBARKED"))
        assertEquals("Capacity PH (4 slots) must be strictly enforced", 4, pelican.cargoUsedSlots)
        assertEquals(4, pelican.embarkedCargo.size)
        // Attempting to embark the remaining civilian when full must report full
        val fullMsg = sim.orderSelectedEmbark(pelican.id)
        assertTrue("Full transport must return explicit feedback: $fullMsg", fullMsg.contains("FULL"))
    }

    @Test
    fun embark_liftToOrbit_land_andUnload_preservesExactCargo() {
        val sim = GameSimulation()
        sim.startGame()

        val pelican = sim.findTransport()!!
        val marine = sim.entities.first { it.kind == EntityKind.MARINE_SQUAD }
        val civ = sim.entities.first { it.faction == Faction.UNSC && it.kind == EntityKind.CIVILIAN }
        val truck = sim.spawnVehicle(UnitSpriteId.CIV_SUPPLY_TRUCK, Faction.UNSC, pelican.x + 10f, pelican.y + 10f)
        val expectedIds = setOf(marine.id, civ.id, truck.id)

        sim.clearSelection()
        listOf(marine, civ, truck).forEach {
            it.x = pelican.x + 10f
            it.y = pelican.y + 10f
            it.selected = true
        }
        sim.orderSelectedEmbark(pelican.id)
        assertEquals("1 Marine + 1 Civ + 1 Vehicle (2 slots) = 4/4 slots", 4, pelican.cargoUsedSlots)
        assertEquals(3, pelican.embarkedCargo.size)

        val fleetBefore = sim.playerSpaceVehicles
        assertTrue("Lift to orbit must succeed", sim.liftTransportToOrbit(pelican.id))
        assertEquals("Planet Pelican should move into Space", null, sim.findTransport(pelican.id))
        assertEquals("Fleet count must increment after lifting Pelican", fleetBefore + 1, sim.playerSpaceVehicles)

        val orbitalPelican = sim.spaceActors.firstOrNull {
            it.faction == Faction.UNSC && it.kind == SpaceActorKind.UNSC_TRANSPORT && it.spriteId == UnitSpriteId.PELICAN
        }
        assertNotNull("Lifted Pelican must exist in Space actors", orbitalPelican)
        assertEquals("Cargo must survive lift to orbit", expectedIds, orbitalPelican!!.cargoUnits.map { it.id }.toSet())

        // Travel to Frozen Planet: Build 1.0.22 blocks landing until Pelican physically arrives in Frozen orbit
        assertTrue(sim.travelToLocation(SpaceCatalog.ID_FROZEN))
        assertFalse("Pelican still in Jungle orbit must NOT teleport-land on Frozen", sim.landSpaceTransport(orbitalPelican.id))
        val frozenLoc = sim.strategicLocations.first { it.id == SpaceCatalog.ID_FROZEN }
        orbitalPelican.x = frozenLoc.x + 20f
        orbitalPelican.y = frozenLoc.y - 20f
        assertTrue("Landing orbital Pelican inside Frozen orbit must succeed", sim.landSpaceTransport(orbitalPelican.id))
        assertEquals("Fleet count must return to baseline after landing", fleetBefore, sim.playerSpaceVehicles)

        val landed = sim.findTransport()
        assertNotNull("Landed Pelican must appear on target planet", landed)
        assertEquals("Cargo must survive Space landing", expectedIds, landed!!.embarkedCargo.map { it.id }.toSet())

        val unloadedCount = sim.unloadTransportCargo(landed.id)
        assertEquals(3, unloadedCount)
        assertTrue("Cargo hold must be empty after unload", landed.embarkedCargo.isEmpty())
        expectedIds.forEach { id ->
            val restored = sim.entities.firstOrNull { it.id == id && it.alive }
            assertNotNull("Unloaded unit id=$id must exist alive on planet", restored)
            assertTrue("Unloaded X must stay inside arena", restored!!.x in 0f..sim.worldWidth)
            assertTrue("Unloaded Y must stay inside arena", restored.y in 0f..sim.worldHeight)
        }
    }

    @Test
    fun airDockAndHover_togglesSmoothly() {
        val sim = GameSimulation()
        sim.startGame()
        val pelican = sim.findTransport()!!
        assertTrue("Starter Pelican starts docked", pelican.isAirDocked)
        pelican.velocityX = 80f
        pelican.velocityY = -40f
        repeat(15) { sim.tick(0.05f) }
        val dockedSpeed = kotlin.math.hypot(pelican.velocityX, pelican.velocityY)
        assertTrue("Docked air unit velocity should damp down (was $dockedSpeed)", dockedSpeed < 30f)

        assertTrue(sim.toggleAirDock(pelican.id))
        assertFalse("Toggle should switch Pelican to hovering air layer", pelican.isAirDocked)
        repeat(20) { sim.tick(0.05f) }
        assertTrue(pelican.x.isFinite() && pelican.y.isFinite())
        assertTrue(pelican.x in 0f..sim.worldWidth && pelican.y in 0f..sim.worldHeight)
    }

    @Test
    fun freezeCrashSafety_rapidOrbitalEmbarkSelectTravelProductionStress() {
        val vm = GameViewModel()
        vm.startSlice1()
        val sim = GameSimulation()
        sim.startGame()

        // Rapid mixed actions + NaN/OOB inputs + production + Space transitions
        vm.toggleOrbitalSupportMode()
        vm.onMapTap(Float.NaN, Float.NEGATIVE_INFINITY)
        vm.onMapTap(-999f, 9999f)
        vm.cancelOrbitalSupportMode()
        vm.selectAllArmy()
        vm.orderEmbarkToTransport()
        vm.selectAllCivilians()
        vm.orderEmbarkToTransport()
        vm.liftSelectedTransportToOrbit()
        vm.toggleSpaceView()
        vm.selectAllSpaceFleet()
        vm.landTransportFromSpace()
        vm.unloadSelectedTransport()
        vm.toggleAirDockSelected()
        vm.toggleSpaceView()

        // Headless sim stress across production, travel, orbital, embark, unload, and ticks
        val barracks = sim.spawnUnscBuilding(BuildingType.BARRACKS, 512f, 2320f)
        sim.queueUnit(barracks.id, UnitCatalog.BARRACKS_UNITS.first())
        sim.orderOrbitalSupportWithResult(Float.NaN, 100f)
        sim.orderOrbitalSupportWithResult(800f, 800f)
        repeat(200) { idx ->
            sim.tick(0.05f)
            if (idx == 60) {
                sim.findTransport()?.let { tp ->
                    sim.selectAllArmy()
                    sim.orderSelectedEmbark(tp.id)
                    sim.liftTransportToOrbit(tp.id)
                }
            }
            if (idx == 100) {
                sim.travelToLocation(SpaceCatalog.ID_DESERT)
                sim.landSpaceTransport()
            }
            if (idx == 140) {
                sim.findTransport()?.let { sim.unloadTransportCargo(it.id) }
            }
        }

        // Invariants: zero NaNs, zero out-of-bounds entities, clean UI state
        assertTrue(sim.entities.all { it.x.isFinite() && it.y.isFinite() && it.x in 0f..sim.worldWidth && it.y in 0f..sim.worldHeight })
        assertTrue(sim.spaceActors.all { it.x.isFinite() && it.y.isFinite() })
        assertEquals(0f, vm.uiState.value.transitionAlpha, 0.001f)
        assertEquals(InteractionMode.COMMAND, vm.uiState.value.mode)
    }
}
