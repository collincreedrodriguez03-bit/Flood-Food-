package com.example

import com.example.game.sim.GameSimulation
import com.example.game.sim.LocationOwner
import com.example.game.sim.SpaceCatalog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File

/**
 * Build 1.0.18 — Truth Masking Tests:
 * 1. Undiscovered Flood masking: global %, popup, Space destination panel, objective leak zero Ring/Flood/purge/bodies/nests/Mass/stage.
 * 2. Owner / Defense truth: passive Desert/Frozen/Ring start PASSIVE with orbitalDefenseHp = 0f; passive arrival/docking does not grant UNSC/base/Def HP.
 * 3. Ring objective truth: after discovery on Flood-held Ring, objective says scout/defend/attack Flood — never claim colony/staff Mines.
 */
@RunWith(RobolectricTestRunner::class)
class Build1018TruthMaskingTest {

    @Test
    fun undiscoveredRingInfestation_neverLeaksIntoGlobalInfestationPercent() {
        val sim = GameSimulation(seed = 101801)
        sim.startGame()
        val ring = sim.strategicLocations.first { it.id == SpaceCatalog.ID_RING }
        assertFalse(ring.floodDiscovered)

        // Simulate hidden Ring growth while undiscovered
        ring.infestationPercent = 80
        val snapMasked = sim.snapshot()
        assertFalse(snapMasked.floodDiscovered)
        assertEquals("Undiscovered Ring % must NOT leak into globalInfestationPercent", 0, snapMasked.globalInfestationPercent)
        assertEquals(0, snapMasked.spaceState.globalInfestationPercent)

        // Once discovered, global % reflects the known Ring % (80 / 4 = 20%)
        sim.discoverRingFlood("Scouted Ring")
        val snapKnown = sim.snapshot()
        assertTrue(snapKnown.floodDiscovered)
        assertEquals(20, snapKnown.globalInfestationPercent)
        assertEquals(20, snapKnown.spaceState.globalInfestationPercent)
    }

    @Test
    fun passiveWorldsStartPassiveWithZeroOrbitalDefense_andLandingOrDockingGrantsNone() {
        val sim = GameSimulation(seed = 101802)
        sim.startGame()

        val frozen = sim.strategicLocations.first { it.id == SpaceCatalog.ID_FROZEN }
        val desert = sim.strategicLocations.first { it.id == SpaceCatalog.ID_DESERT }
        val ring = sim.strategicLocations.first { it.id == SpaceCatalog.ID_RING }
        val jungle = sim.strategicLocations.first { it.id == SpaceCatalog.ID_JUNGLE }

        assertEquals(LocationOwner.PASSIVE, frozen.owner)
        assertEquals(0f, frozen.orbitalDefenseHp, 0.001f)
        assertFalse(frozen.hasPlayerBase)

        assertEquals(LocationOwner.PASSIVE, desert.owner)
        assertEquals(0f, desert.orbitalDefenseHp, 0.001f)
        assertFalse(desert.hasPlayerBase)

        assertEquals(LocationOwner.PASSIVE, ring.owner)
        assertEquals(0f, ring.orbitalDefenseHp, 0.001f)
        assertFalse(ring.hasPlayerBase)

        assertEquals(LocationOwner.UNSC, jungle.owner)
        assertTrue(jungle.hasPlayerBase)
        assertTrue(jungle.orbitalDefenseHp > 0f)

        // Flying persistent transport to Desert and docking must keep Desert PASSIVE with Def 0 and no free base
        assertTrue(sim.orderFleetToLocation(SpaceCatalog.ID_DESERT))
        repeat(900) { sim.tick(0.05f) }
        assertEquals("Persistent transport docking must NOT grant UNSC owner", LocationOwner.PASSIVE, desert.owner)
        assertFalse("Persistent transport docking must NOT grant player base", desert.hasPlayerBase)
        assertEquals("Persistent transport docking must NOT grant orbital defense HP", 0f, desert.orbitalDefenseHp, 0.001f)

        assertTrue(sim.travelToLocation(SpaceCatalog.ID_DESERT))
        assertEquals(LocationOwner.PASSIVE, desert.owner)
        assertFalse(desert.hasPlayerBase)
        assertEquals(0f, desert.orbitalDefenseHp, 0.001f)
    }

    @Test
    fun ringObjectiveAfterDiscovery_saysScoutDefendAttackFlood_neverClaimColonyOrStaffMines() {
        val sim = GameSimulation(seed = 101803)
        sim.startGame()
        assertTrue(sim.travelToLocation(SpaceCatalog.ID_RING))

        val ring = sim.strategicLocations.first { it.id == SpaceCatalog.ID_RING }
        assertTrue("Traveling to Ring discovers outbreak", ring.floodDiscovered)
        val snap = sim.snapshot()
        val obj = snap.objectiveAlert.orEmpty().lowercase()

        assertTrue("Ring objective must mention scout/defend/attack Paratelevore: $obj", obj.contains("attack") && obj.contains("paratelevore"))
        assertFalse("Ring objective must NOT say claim colony: $obj", obj.contains("claim colony"))
        assertFalse("Ring objective must NOT say staff mines: $obj", obj.contains("staff mines"))
    }

    @Test
    fun uiMaskingGuardrails_hideUnscannedGlobalStageMassOwnerDefAndFixRingObjective() {
        val hud = (File("src/main/java/com/example/ui/GameHudScreen.kt").takeIf { it.exists() }
            ?: File("app/src/main/java/com/example/ui/GameHudScreen.kt")).readText()
        val topBar = (File("src/main/java/com/example/ui/HudTopBar.kt").takeIf { it.exists() }
            ?: File("app/src/main/java/com/example/ui/HudTopBar.kt")).readText()
        assertTrue("GLB pill must show ?% before discovery", topBar.contains("""if (snap.floodDiscovered) "${'$'}{snap.globalInfestationPercent}%" else "?%""""))
        assertTrue("Popup must mask Global % before discovery", hud.contains("?% (unscanned)"))
        assertTrue("Popup must mask Flood Mass before discovery", hud.contains("Masked (unscanned)"))
        assertTrue("Popup must mask Stage Third before discovery", hud.contains("? (Unscanned)"))
        assertTrue("Ring objective on HUD must prioritize scout/defend/attack Paratelevore", hud.contains("Scout, defend fleet, and attack Paratelevore nests & bodies."))

        val spaceHud = (File("src/main/java/com/example/ui/SpaceOverlayHud.kt").takeIf { it.exists() }
            ?: File("app/src/main/java/com/example/ui/SpaceOverlayHud.kt")).readText()
        assertTrue("Space panel must show UNSCANNED without owner/Def before discovery", spaceHud.contains(""""${'$'}{selected.biome.label} · UNSCANNED""""))
        assertTrue("InfestationThirdsMeter must mask global % before discovery", spaceHud.contains("GLOBAL ?% · ▸SCOUTING"))
        assertTrue("InfestationThirdsMeter must hide behavior note before discovery", spaceHud.contains("Unscanned sector telemetry"))

        val spaceCanvas = (File("src/main/java/com/example/game/render/SpaceMapCanvas.kt").takeIf { it.exists() }
            ?: File("app/src/main/java/com/example/game/render/SpaceMapCanvas.kt")).readText()
        assertTrue("SpaceMapCanvas must gate Flood aura on floodDiscovered", spaceCanvas.contains("loc.floodDiscovered && loc.owner == LocationOwner.FLOOD_HELD"))
        assertTrue("SpaceMapCanvas must gate orbital defense arc on floodDiscovered", spaceCanvas.contains("loc.floodDiscovered && loc.orbitalDefenseHp > 0f"))
    }
}
