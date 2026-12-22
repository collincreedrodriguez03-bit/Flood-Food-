package com.example

import com.example.game.sim.EntityKind
import com.example.game.sim.Faction
import com.example.game.sim.FloodStage
import com.example.game.sim.GameSimulation
import com.example.game.sim.PlaceholderTuning
import com.example.game.sim.SpaceCatalog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File

/**
 * Build 1.0.14 — BUG 41 PACING + OBJECTIVE LEAK regression suite:
 * 1. 60s idle: Ring stays Feral, Local < 100%, Global low, 0 pods launched, 0 Pure Forms, undiscovered.
 * 2. Mass gains ONLY from consumption/attacks (isolated nest earns 0 Mass & launches 0 waves/pods).
 * 3. Stage gates require BOTH earned Mass AND consumed hosts/buildings/vehicles [PH]; Pure Forms Hive+ only.
 * 4. Objective / HUD / Init log leak ZERO "Ring" / "Flood" / "purge" / undiscovered % before discovery; updates after.
 * 5. Space pod launch requires Hive+ stage AND POD_LAUNCH_MASS_THRESHOLD [PH].
 */
@RunWith(RobolectricTestRunner::class)
class Build1014BugfixTest {

    @Test
    fun sixtySecondsIdle_ringStaysFeral_lowPercent_no100_noPod_noPureForms() {
        val sim = GameSimulation()
        sim.startGame()
        val initialSpacePods = sim.spaceActors.count { it.faction == Faction.FLOOD && !it.isPersistentShip }

        // 60 full seconds of player idle on Jungle Planet (1200 ticks @ 0.05s)
        repeat(1200) { sim.tick(0.05f) }

        val snap = sim.snapshot()
        val ring = snap.spaceState.locations.first { it.id == SpaceCatalog.ID_RING }
        val podsAfter = sim.spaceActors.count { it.faction == Faction.FLOOD && !it.isPersistentShip }

        assertFalse("Ring must remain undiscovered after 60s idle without scouting", ring.floodDiscovered)
        assertEquals("Ring stage must remain Feral after 60s idle", FloodStage.FERAL, snap.ringFloodStage)
        assertTrue("Ring local % must stay low (< 35%) after 60s idle, got ${ring.infestationPercent}%", ring.infestationPercent < 35)
        assertTrue("Global % must stay low (< 10%) after 60s idle, got ${snap.globalInfestationPercent}%", snap.globalInfestationPercent < 10)
        assertEquals("Zero Flood Space pods may launch during 60s idle Feral phase", initialSpacePods, podsAfter)
        assertEquals("Jungle must remain clean (0 Flood) after 60s idle", 0, snap.floodBodies)
        assertEquals("Jungle must remain clean (0 Nests) after 60s idle", 0, snap.floodNests)

        // Inspect Ring directly — verify ZERO Pure Forms during Feral
        sim.travelToLocation(SpaceCatalog.ID_RING)
        assertEquals("Zero Pure Forms allowed while Ring is Feral", 0, sim.entities.count { it.kind == EntityKind.FLOOD_PURE_FORM })
    }

    @Test
    fun massGainsOnlyFromConsumptionOrAttacks_isolatedNestEarnsZero() {
        val sim = GameSimulation()
        sim.startGame()
        sim.travelToLocation(SpaceCatalog.ID_RING)

        // Remove all non-nest entities so zero consumption or attacks occur
        sim.entities.filter { it.kind != EntityKind.FLOOD_NEST }.forEach { it.alive = false }
        sim.entities.removeAll { !it.alive }

        val startMass = sim.totalMassEarned
        val startPodMass = sim.podLaunchMass
        val startWaves = sim.wavesLaunched
        repeat(1200) { sim.tick(0.05f) } // 60s idle

        assertEquals("Isolated nest must earn 0 Mass", startMass, sim.totalMassEarned)
        assertEquals("Isolated nest must earn 0 pod Mass", startPodMass, sim.podLaunchMass)
        assertEquals("Isolated nest must launch 0 waves", startWaves, sim.wavesLaunched)
        assertEquals("Isolated nest must stay Feral", FloodStage.FERAL, sim.floodStage)
    }

    @Test
    fun stageGatesRequireBothMassAndConsumedAssets_andPureFormsHivePlusOnly() {
        val sim = GameSimulation()
        sim.startGame()
        sim.travelToLocation(SpaceCatalog.ID_RING)

        assertFalse("Pure Forms blocked in Feral", sim.canSpawnPureForm(FloodStage.FERAL))
        assertTrue("Pure Forms allowed in Hive", sim.canSpawnPureForm(FloodStage.HIVE))

        // Huge Mass WITHOUT consumed hosts must NOT advance past Feral!
        sim.addFloodMassFromEvent(amount = 250, reasonTag = "MASS_ONLY", hostsConsumed = 0)
        assertEquals("Mass alone without consumed hosts must stay Feral", FloodStage.FERAL, sim.floodStage)

        // Consuming 2 hosts still below Hive gate (3 [PH]) -> stays Feral
        sim.recordConsumedHost(2)
        assertEquals("2 consumed hosts (< 3 [PH]) must stay Feral", FloodStage.FERAL, sim.floodStage)

        // 3rd consumed host unlocks Hive (and Pure Forms)
        sim.recordConsumedHost(1)
        assertEquals(FloodStage.HIVE, sim.floodStage)

        // 6 consumed hosts unlocks Proto-Gravemind (since totalMassEarned >= 140)
        sim.recordConsumedHost(3)
        assertEquals(FloodStage.PROTO_GRAVEMIND, sim.floodStage)

        // 9 consumed hosts unlocks Coordinated (since totalMassEarned >= 240)
        sim.recordConsumedHost(3)
        assertEquals(FloodStage.COORDINATED, sim.floodStage)
    }

    @Test
    fun podLaunchRequiresThresholdAndHiveStage() {
        val sim = GameSimulation()
        sim.startGame()
        sim.travelToLocation(SpaceCatalog.ID_RING)
        val podsBefore = sim.spaceActors.count { it.faction == Faction.FLOOD && !it.isPersistentShip }

        // Exceed podLaunchMass while still Feral (0 consumed hosts) -> NO pod launch!
        sim.addFloodMassFromEvent(
            amount = PlaceholderTuning.POD_LAUNCH_MASS_THRESHOLD + 20,
            reasonTag = "FERAL_MASS",
            hostsConsumed = 0,
        )
        assertEquals(FloodStage.FERAL, sim.floodStage)
        val podsWhileFeral = sim.spaceActors.count { it.faction == Faction.FLOOD && !it.isPersistentShip }
        assertEquals("Pod must NOT launch in Feral even if Mass >= threshold", podsBefore, podsWhileFeral)

        // Unlock Hive (3 consumed hosts) + add full pod threshold -> pod launches!
        sim.addFloodMassFromEvent(
            amount = PlaceholderTuning.POD_LAUNCH_MASS_THRESHOLD,
            reasonTag = "HIVE_CONSUME",
            hostsConsumed = FloodStage.HIVE.consumedThreshold,
        )
        assertEquals(FloodStage.HIVE, sim.floodStage)
        val podsAfterHive = sim.spaceActors.count { it.faction == Faction.FLOOD && !it.isPersistentShip }
        assertTrue("Hive+ with >= POD_LAUNCH_MASS_THRESHOLD [PH] must launch pod", podsAfterHive > podsBefore)
    }

    @Test
    fun objectiveAndHud_noRingFloodPurgeLeakBeforeDiscovery_updatesAfterDiscovery() {
        val sim = GameSimulation()
        sim.startGame()
        val snapBefore = sim.snapshot()
        assertFalse(snapBefore.floodDiscovered)

        val preObj = snapBefore.objectiveAlert.orEmpty().lowercase()
        assertFalse("Pre-discovery objective must not leak 'ring': $preObj", preObj.contains("ring"))
        assertFalse("Pre-discovery objective must not leak 'flood': $preObj", preObj.contains("flood"))
        assertFalse("Pre-discovery objective must not leak 'purge': $preObj", preObj.contains("purge"))
        assertTrue("Pre-discovery objective should guide build/protect/scout", preObj.contains("build") && preObj.contains("scout"))

        val initMsg = sim.eventLog.firstOrNull { it.tag == "INIT" }?.message.orEmpty().lowercase()
        assertFalse("Init log must not leak 'ring': $initMsg", initMsg.contains("ring"))

        // Static HUD guardrails: confirm GameHudScreen gates objective, Mass bar, and selectedWorld % behind floodDiscovered
        val hud = (File("src/main/java/com/example/ui/GameHudScreen.kt").takeIf { it.exists() }
            ?: File("app/src/main/java/com/example/ui/GameHudScreen.kt")).readText()
        assertTrue("GameHudScreen must gate objective on !snap.floodDiscovered", hud.contains("!snap.floodDiscovered"))
        assertTrue("GameHudScreen must mask unscanned selected world as ?%", hud.contains("?% (Unscanned)"))
        assertFalse("GameHudScreen must not hardcode pre-discovery purge Ring text", hud.contains("purge Ring"))

        val spaceHud = (File("src/main/java/com/example/ui/SpaceOverlayHud.kt").takeIf { it.exists() }
            ?: File("app/src/main/java/com/example/ui/SpaceOverlayHud.kt")).readText()
        assertTrue("SpaceOverlayHud must hide Flood count before discovery", spaceHud.contains("!space.floodDiscovered"))

        // Discover Ring -> objective updates cleanly to reference Ring / intercept / assault
        sim.discoverRingFlood("Scouted Ring")
        val snapAfter = sim.snapshot()
        assertTrue(snapAfter.floodDiscovered)
        val postObj = snapAfter.objectiveAlert.orEmpty().lowercase()
        assertTrue("Post-discovery objective should update to intercept/assault Ring: $postObj", postObj.contains("ring") || postObj.contains("intercept"))
    }
}
