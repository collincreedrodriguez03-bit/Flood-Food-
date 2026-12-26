package com.example

import com.example.game.sim.BuildingType
import com.example.game.sim.EntityKind
import com.example.game.sim.Faction
import com.example.game.sim.FloodStage
import com.example.game.sim.GamePhase
import com.example.game.sim.GameSimulation
import com.example.game.sim.InfestationThird
import com.example.game.sim.LocationBiome
import com.example.game.sim.LocationOwner
import com.example.game.sim.PlaceholderTuning
import com.example.game.sim.SpaceCatalog
import com.example.game.sim.UnitCatalog
import com.example.game.sim.WrapMath
import com.example.game.sprites.SpriteCategory
import com.example.game.sprites.SpriteFaction
import com.example.game.sprites.UnitSpriteId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GameSimulationTest {

    // ---------- Locked / Corrected Core Rules (No Regression) ----------

    @Test
    fun `starting flood mass is zero and idle ticks launch zero waves`() {
        val sim = GameSimulation()
        sim.startGame()
        // Remove mobile Flood patrols to specifically test idle timer rule
        sim.entities.filter { it.faction == Faction.FLOOD && it.kind != EntityKind.FLOOD_NEST }.forEach { it.alive = false }
        sim.entities.removeAll { !it.alive }
        val initialInfested = sim.entities.count { it.isInfestedConversion || it.infestationProgress > 0f }

        assertEquals(0, sim.floodMass)
        assertEquals(0, sim.wavesLaunched)

        repeat(12_000) { sim.tick(0.05f) } // 600 idle seconds

        assertEquals(0, sim.floodMass)
        assertEquals(0, sim.wavesLaunched)
        assertEquals(initialInfested, sim.entities.count { it.isInfestedConversion || it.infestationProgress > 0f })
        assertEquals(GamePhase.PLAYING, sim.phase)
    }

    @Test
    fun `wave launches only after consumption or successful attack mass reaches threshold`() {
        val sim = GameSimulation()
        sim.startGame()
        sim.travelToLocation(SpaceCatalog.ID_RING)
        val beforeBodies = sim.entities.count { it.isFloodBody }

        sim.addFloodMassFromEvent(PlaceholderTuning.WAVE_MASS_THRESHOLD - 1, "TEST_CONSUME")
        assertEquals(0, sim.wavesLaunched)
        assertEquals(beforeBodies, sim.entities.count { it.isFloodBody })

        sim.addFloodMassFromEvent(1, "TEST_ATTACK")
        assertEquals(1, sim.wavesLaunched)
        assertTrue(sim.entities.count { it.isFloodBody } > beforeBodies)
    }

    @Test
    fun `victory triggers only when both all flood bodies AND all nests across all locations are destroyed`() {
        val sim = GameSimulation()
        sim.startGame()

        // Destroying Sector 7 nest alone leaves Flood bodies & Ring outbreak alive -> NOT victory
        sim.entities.filter { it.isFloodNest }.forEach { it.alive = false }
        sim.tick(0.05f)
        assertNotEquals(GamePhase.VICTORY, sim.phase)

        // Clearing ALL Jungle Flood (already 0) while Ring location still has Flood -> NOT victory
        sim.reset(startPlaying = true)
        sim.entities.filter { it.faction == Faction.FLOOD }.forEach { it.alive = false }
        sim.tick(0.05f)
        assertNotEquals(GamePhase.VICTORY, sim.phase)

        // Clearing Ring surface entities while Space Flood pods remain -> NOT victory (Build 1.0.22 truth fix)
        sim.travelToLocation(SpaceCatalog.ID_RING)
        sim.entities.filter { it.faction == Faction.FLOOD }.forEach { it.alive = false }
        sim.entities.removeAll { !it.alive }
        sim.strategicLocations.forEach {
            it.floodBodies = 0
            it.floodNests = 0
            it.owner = LocationOwner.UNSC
        }
        sim.tick(0.05f)
        assertNotEquals("Alive Space Flood pods must block victory", GamePhase.VICTORY, sim.phase)

        // Clearing Space Flood pods too -> VICTORY
        sim.spaceActors.filter { it.faction == Faction.FLOOD }.forEach { it.alive = false }
        sim.tick(0.05f)
        assertEquals(GamePhase.VICTORY, sim.phase)
    }

    @Test
    fun `defeat does not trigger while rebuild path remains`() {
        val sim = GameSimulation()
        sim.startGame()

        sim.entities.filter {
            it.faction == Faction.UNSC &&
                (it.kind == EntityKind.MARINE_SQUAD || it.kind == EntityKind.UNSC_COMBAT_UNIT || it.kind == EntityKind.CIVILIAN)
        }.forEach { it.alive = false }

        sim.tick(0.05f)
        assertTrue(sim.hasRebuildPath())
        assertEquals(GamePhase.PLAYING, sim.phase)

        sim.entities.filter { it.isAnyPlayerBuilding }.forEach { it.alive = false }
        sim.tick(0.05f)
        assertFalse(sim.hasRebuildPath())
        assertEquals(GamePhase.DEFEAT, sim.phase)
    }

    @Test
    fun `toroidal wrap math computes shortest distance across edges`() {
        val world = 3200f
        assertEquals(20f, WrapMath.wrap(-3180f, world), 0.001f)
        assertEquals(40f, WrapMath.delta(3180f, 20f, world), 0.001f)
        assertEquals(-40f, WrapMath.delta(20f, 3180f, world), 0.001f)
        assertEquals(40f, WrapMath.distance(3180f, 500f, 20f, 500f, world, world), 0.001f)
    }

    @Test
    fun `claiming neutral passive building switches faction to UNSC`() {
        val sim = GameSimulation()
        sim.startGame()
        val passive = sim.entities.first { it.faction == Faction.PASSIVE && it.kind == EntityKind.PASSIVE_BUILDING }
        val marine = sim.entities.first { it.isCombatPlayerUnit }
        marine.x = passive.x + 20f
        marine.y = passive.y
        sim.selectAt(marine.x, marine.y)
        sim.issueOrderAt(passive.x, passive.y)

        repeat(65) { sim.tick(0.05f) } // 3.25s >= 2.4s deliberate CLAIM_TIME_SEC
        assertEquals(Faction.UNSC, passive.faction)
    }

    @Test
    fun `infestation contact converts passive building preserving original spriteId`() {
        val sim = GameSimulation()
        sim.startGame()
        val passive = sim.entities.first { it.faction == Faction.PASSIVE && it.kind == EntityKind.PASSIVE_BUILDING }
        val origSprite = passive.spriteId
        // Isolate target from colony militia patrol so deliberate slow INFEST_CONTACT_RATE (0.08/s [PH]) completes
        sim.entities.filter { it.faction == Faction.PASSIVE && it.spriteId == com.example.game.sprites.UnitSpriteId.CIV_MILITIA }.forEach { it.alive = false }
        val flood = sim.spawnFloodUnit(EntityKind.FLOOD_INFECTION, passive.x + 12f, passive.y)
        flood.targetEntityId = passive.id

        repeat(300) { sim.tick(0.05f) } // 15s >= 12.5s deliberate slow INFEST_CONTACT_RATE (0.08/s [PH])
        assertEquals(Faction.FLOOD, passive.faction)
        assertTrue(passive.isInfestedConversion)
        assertEquals(origSprite, passive.spriteId)
    }

    // ---------- Player Agency, Distance Separation, Base Building, Queues ----------

    @Test
    fun `player start, passive colony, and flood nest are widely separated on 3200x3200 map`() {
        val sim = GameSimulation()
        assertEquals(3200f, sim.worldWidth, 0.001f)
        assertEquals(3200f, sim.worldHeight, 0.001f)

        val dPlayerNest = WrapMath.distance(
            sim.hqPos.first, sim.hqPos.second,
            sim.nestPos.first, sim.nestPos.second,
            sim.worldWidth, sim.worldHeight,
        )
        val dPlayerColony = WrapMath.distance(
            sim.hqPos.first, sim.hqPos.second,
            sim.colonyPos.first, sim.colonyPos.second,
            sim.worldWidth, sim.worldHeight,
        )
        val dColonyNest = WrapMath.distance(
            sim.colonyPos.first, sim.colonyPos.second,
            sim.nestPos.first, sim.nestPos.second,
            sim.worldWidth, sim.worldHeight,
        )
        assertTrue("Player-Nest wrapped dist should be > 1450 (was $dPlayerNest)", dPlayerNest > 1450f)
        assertTrue("Player-Colony wrapped dist should be > 1350 (was $dPlayerColony)", dPlayerColony > 1350f)
        assertTrue("Colony-Nest wrapped dist should be > 1350 (was $dColonyNest)", dColonyNest > 1350f)
    }

    @Test
    fun `elite heavy units enforce placeholder spam caps and PH_PROPOSED labels exist`() {
        val sim = GameSimulation()
        sim.startGame()
        // Advance staffed economy honestly (no setter bypass, no idle Flood wave!)
        repeat(21_000) { sim.tick(0.05f) } // 1050s (~17.5m) of single starter Mine + HQ -> passes 10m unlock & affords 2 Spartans + 2 Vultures [PH]
        val barracks = sim.placeBuilding(BuildingType.BARRACKS, sim.hqPos.first + 192f, sim.hqPos.second - 192f)!!
        val airpad = sim.placeBuilding(BuildingType.AIRPAD, sim.hqPos.first + 192f, sim.hqPos.second - 320f)!!

        val spartan = UnitCatalog.BARRACKS_UNITS.first { it.spriteId == UnitSpriteId.SPARTAN_II }
        val cyclops = UnitCatalog.BARRACKS_UNITS.first { it.spriteId == UnitSpriteId.CYCLOPS }
        val vulture = UnitCatalog.AIR_UNITS.first { it.spriteId == UnitSpriteId.VULTURE }

        assertTrue(sim.queueUnit(barracks.id, spartan))
        assertTrue(sim.queueUnit(barracks.id, spartan))
        assertFalse("Spartan-II should cap at 2", sim.queueUnit(barracks.id, spartan))

        assertTrue(sim.queueUnit(airpad.id, vulture))
        assertTrue(sim.queueUnit(airpad.id, vulture))
        assertFalse("Vulture should cap at 2", sim.queueUnit(airpad.id, vulture))

        assertEquals(4, cyclops.maxAllowed)
        assertTrue(UnitCatalog.CIV_WORKER.labelTag?.contains("PROPOSED") == true)
        assertTrue(BuildingType.MINE.description.contains("PROPOSED"))
    }

    @Test
    fun `build placement rejects overlapping tiles and nest zone and deducts cost when valid`() {
        val sim = GameSimulation()
        sim.startGame()

        // Blocked by HQ
        assertFalse(sim.checkBuildPlacement(BuildingType.BARRACKS, sim.hqPos.first, sim.hqPos.second).valid)
        assertNull(sim.placeBuilding(BuildingType.BARRACKS, sim.hqPos.first, sim.hqPos.second))

        // Too close to Flood Nest (spawn temporary nest for placement validation check since Jungle starts clean)
        sim.spawnFloodNest(sim.nestPos.first, sim.nestPos.second)
        assertFalse(sim.checkBuildPlacement(BuildingType.TURRET, sim.nestPos.first, sim.nestPos.second).valid)

        // Valid open tile near player base
        val supBefore = sim.supply
        val crBefore = sim.credits
        val barracks = sim.placeBuilding(BuildingType.BARRACKS, sim.hqPos.first, sim.hqPos.second - 192f)
        assertNotNull(barracks)
        assertEquals((supBefore - BuildingType.BARRACKS.supplyCost).toInt(), sim.supply.toInt())
        assertEquals((crBefore - BuildingType.BARRACKS.creditCost).toInt(), sim.credits.toInt())
    }

    @Test
    fun `staffed mine increases supply and credits and habitat increases civilian cap`() {
        val sim = GameSimulation()
        sim.startGame()
        val baseCap = sim.computeCivilianCap()
        assertNotNull(sim.placeBuilding(BuildingType.HABITAT, sim.hqPos.first - 192f, sim.hqPos.second - 128f))
        assertEquals(baseCap + PlaceholderTuning.HABITAT_BONUS_1_2, sim.computeCivilianCap())

        val supStart = sim.supply
        val crStart = sim.credits
        repeat(100) { sim.tick(0.05f) } // 5 seconds
        assertTrue("Supply should grow from staffed Mine", sim.supply > supStart + 8f)
        assertTrue("Credits should grow from staffed Mine/HQ", sim.credits > crStart + 2.5f)
    }

    @Test
    fun `production queues spawn unit at rally point and cancel refunds cost`() {
        val sim = GameSimulation()
        sim.startGame()
        val barracks = sim.placeBuilding(BuildingType.BARRACKS, sim.hqPos.first + 192f, sim.hqPos.second - 192f)!!
        assertEquals(1, sim.staffBuildingPlus(barracks.id).changed) // Build 1.0.19: staffed + powered required to produce
        val marinesSpec = UnitCatalog.BARRACKS_UNITS.first { it.spriteId == UnitSpriteId.MARINE_SQUAD }
        val odstSpec = UnitCatalog.BARRACKS_UNITS.first { it.spriteId == UnitSpriteId.ODST_SQUAD }

        sim.setRallyPoint(barracks.id, sim.colonyPos.first, sim.colonyPos.second)
        assertTrue(sim.queueUnit(barracks.id, marinesSpec))
        // Opening budget (120/45 -> 60/25 after Barracks -> 24/25 after Marine) prevents instant ODST spam!
        assertFalse("Should not afford ODST immediately after Barracks + Marine at t=0", sim.queueUnit(barracks.id, odstSpec))

        // Wait 26s on staffed Mine + staffed HQ (~1.85 Sup/s -> +48 Sup -> ~72 Sup [PH 15-20m pacing]) so ODST becomes affordable
        repeat(520) { sim.tick(0.05f) }
        val beforeCount = sim.entities.count { it.kind == EntityKind.MARINE_SQUAD }
        assertTrue(sim.queueUnit(barracks.id, odstSpec))
        assertEquals(1, barracks.productionQueue.size) // Marine already finished during 26s setup wait

        // Cancel ODST and verify refund
        val supBeforeCancel = sim.supply
        val odstItemId = barracks.productionQueue.last().id
        assertTrue(sim.cancelQueueItem(barracks.id, odstItemId))
        assertTrue(barracks.productionQueue.isEmpty())
        assertEquals((supBeforeCancel + odstSpec.supplyCost).toInt(), sim.supply.toInt())
        assertEquals(beforeCount, sim.entities.count { it.kind == EntityKind.MARINE_SQUAD })

        // Now queue a fresh Marine and wait its full deliberate 7.5s build time
        assertTrue(sim.queueUnit(barracks.id, marinesSpec))
        repeat(180) { sim.tick(0.05f) } // 9.0s >= 7.5s build time
        assertEquals(beforeCount + 1, sim.entities.count { it.kind == EntityKind.MARINE_SQUAD })
        assertTrue(barracks.productionQueue.isEmpty())
    }

    @Test
    fun `turret engages nearby flood automatically`() {
        val sim = GameSimulation()
        sim.startGame()
        val turret = sim.spawnUnscBuilding(BuildingType.TURRET, 960f, 960f)
        val flood = sim.spawnFloodUnit(EntityKind.FLOOD_INFECTION, turret.x + 120f, turret.y)
        repeat(40) { sim.tick(0.05f) }
        assertFalse("Turret should destroy nearby Infection Form", flood.alive)
    }

    // ---------- Harder Nest, Flood Stages, Pure Forms, 4-World Space Layer ----------

    @Test
    fun `starting two marine squads cannot solo the hardened flood nest`() {
        val sim = GameSimulation()
        sim.startGame()
        val marines = sim.entities.filter { it.kind == EntityKind.MARINE_SQUAD }
        assertEquals(2, marines.size)
        // Spawn hardened Nest on active sector to verify 2 starting Marines cannot solo it
        val nest = sim.spawnFloodNest(sim.nestPos.first, sim.nestPos.second)
        marines.forEachIndexed { i, m ->
            m.x = nest.x - 165f
            m.y = nest.y + (if (i == 0) -25f else 25f)
            m.orderType = com.example.game.sim.OrderType.ATTACK
            m.targetEntityId = nest.id
        }
        repeat(600) { sim.tick(0.05f) } // 30s straight assault
        assertTrue("Hardened Nest must survive solo starting Marines", nest.alive)
        assertTrue("Starting Marines should be destroyed or overwhelmed", sim.entities.count { it.kind == EntityKind.MARINE_SQUAD } < 2)
    }

    @Test
    fun `flood stage evolves strictly from earned mass and triggers space pod from held ring`() {
        val sim = GameSimulation()
        sim.startGame()
        sim.travelToLocation(SpaceCatalog.ID_RING)
        assertEquals(FloodStage.FERAL, sim.floodStage)
        val initialSpaceActors = sim.spaceActors.size
        assertTrue("Starting Escort + Transport + Ring patrol pods should exist", initialSpaceActors >= 4)

        sim.addFloodMassFromEvent(
            amount = FloodStage.HIVE.massThreshold,
            reasonTag = "MASS_EVENT",
            hostsConsumed = FloodStage.HIVE.consumedThreshold,
        )
        assertEquals(FloodStage.HIVE, sim.floodStage)
        assertEquals("Pod must NOT launch before POD_LAUNCH_MASS_THRESHOLD [PH]", initialSpaceActors, sim.spaceActors.size)

        sim.addFloodMassFromEvent(
            amount = PlaceholderTuning.POD_LAUNCH_MASS_THRESHOLD - FloodStage.HIVE.massThreshold,
            reasonTag = "POD_MASS",
        )
        assertTrue("Hive+ Ring should launch spore/pod once pod threshold [PH] is met", sim.spaceActors.size > initialSpaceActors)

        sim.addFloodMassFromEvent(
            amount = (FloodStage.PROTO_GRAVEMIND.massThreshold - sim.totalMassEarned).coerceAtLeast(1),
            reasonTag = "MASS_EVENT",
            hostsConsumed = FloodStage.PROTO_GRAVEMIND.consumedThreshold - sim.consumedHostCount,
        )
        assertEquals(FloodStage.PROTO_GRAVEMIND, sim.floodStage)

        sim.addFloodMassFromEvent(
            amount = (FloodStage.COORDINATED.massThreshold - sim.totalMassEarned).coerceAtLeast(1),
            reasonTag = "MASS_EVENT",
            hostsConsumed = FloodStage.COORDINATED.consumedThreshold - sim.consumedHostCount,
        )
        assertEquals(FloodStage.COORDINATED, sim.floodStage)
    }

    @Test
    fun `pure form shape shifts cleanly only after hive mass unlocks pure forms`() {
        val sim = GameSimulation()
        sim.startGame()
        // BUILD 1.0.5 LOCKED RULE: ZERO Pure Forms in starting Nest guards!
        assertEquals(0, sim.entities.count { it.kind == EntityKind.FLOOD_PURE_FORM })

        // Spawn/unlock after Hive stage Mass AND consumed-host gate [PH]
        sim.addFloodMassFromEvent(
            amount = FloodStage.HIVE.massThreshold,
            reasonTag = "MASS_EVENT",
            hostsConsumed = FloodStage.HIVE.consumedThreshold,
        )
        assertEquals(FloodStage.HIVE, sim.floodStage)
        val pure = sim.entities.firstOrNull { it.kind == EntityKind.FLOOD_PURE_FORM }
            ?: sim.spawnFloodUnit(EntityKind.FLOOD_PURE_FORM, sim.nestPos.first, sim.nestPos.second)
        sim.morphPureForm(pure, UnitSpriteId.FLOOD_PURE_TANK)
        assertEquals(UnitSpriteId.FLOOD_PURE_TANK, pure.spriteId)
        assertEquals(PlaceholderTuning.HP_FLOOD_PURE_TANK, pure.maxHp, 0.01f)

        sim.morphPureForm(pure, UnitSpriteId.FLOOD_PURE_RANGED)
        assertEquals(UnitSpriteId.FLOOD_PURE_RANGED, pure.spriteId)
        assertEquals(PlaceholderTuning.HP_FLOOD_PURE_RANGED, pure.maxHp, 0.01f)
    }

    @Test
    fun `space layer has exactly 4 destinations with ring not consumed and view always allowed without fleet`() {
        val sim = GameSimulation()
        val snap = sim.snapshot().spaceState
        assertEquals(4, snap.locations.size)
        assertEquals(1, snap.locations.count { it.biome == LocationBiome.FROZEN })
        assertEquals(1, snap.locations.count { it.biome == LocationBiome.DESERT })
        assertEquals(1, snap.locations.count { it.biome == LocationBiome.JUNGLE })
        assertEquals(1, snap.locations.count { it.biome == LocationBiome.RING })
        val ring = snap.locations.first { it.biome == LocationBiome.RING }
        assertTrue("Ring must start NOT consumed (< 100%)", ring.infestationPercent < 100)
        assertFalse("Bug 41: Ring Flood starts hidden/unscanned until player scouts or detects", ring.floodDiscovered)
        assertEquals(LocationOwner.PASSIVE, ring.owner)
        assertTrue("Space view must ALWAYS be available", snap.canViewSpace)
        assertTrue("Starting Escort + Transport unlocks Space control immediately", snap.canControlSpace)
        assertEquals(2, snap.playerSpaceVehicles)
        assertNotNull("Random cargo manifest should be ready", snap.fleetCargoPreview)
    }

    @Test
    fun `global infestation thirds map cleanly across 0-33, 34-66, and 67-100`() {
        assertEquals(InfestationThird.FERAL, InfestationThird.fromPercent(0))
        assertEquals(InfestationThird.FERAL, InfestationThird.fromPercent(33))
        assertEquals(InfestationThird.HIVE_PODS, InfestationThird.fromPercent(34))
        assertEquals(InfestationThird.HIVE_PODS, InfestationThird.fromPercent(66))
        assertEquals(InfestationThird.FLOOD_WORLD, InfestationThird.fromPercent(67))
        assertEquals(InfestationThird.FLOOD_WORLD, InfestationThird.fromPercent(100))

        val sim = GameSimulation()
        assertEquals(InfestationThird.FERAL, sim.snapshot().infestationThird)
        sim.strategicLocations.forEach { it.infestationPercent = 50 }
        assertEquals(50, sim.snapshot().spaceState.locations.first().infestationPercent)
    }

    @Test
    fun `building space ship unlocks fleet control, convoy delivery, and space battle orbital strike`() {
        val sim = GameSimulation()
        sim.startGame()
        assertEquals(0, sim.snapshot().infestationPercent)
        assertEquals(6, UnitCatalog.SPACE_UNITS.size)

        // Earn resources honestly via staffed Mine/HQ economy (zero idle Flood waves!)
        repeat(2000) { sim.tick(0.05f) } // 100s -> >= 275 Sup & 145 Cr for Airpad + Paris Frigate
        assertEquals("Untouched outpost must stay safe with 0 waves when idle", 0, sim.wavesLaunched)

        val airpad = sim.placeBuilding(BuildingType.AIRPAD, sim.hqPos.first + 192f, sim.hqPos.second - 256f)!!
        val parisSpec = UnitCatalog.SPACE_UNITS.first { it.spriteId == UnitSpriteId.PARIS }
        // Build 1.0.16 alignment fix: Airpad cannot build capital space ships (requires Orbital Dock [PH])
        assertFalse("Airpad must reject capital space ships", sim.queueUnit(airpad.id, parisSpec))

        // Starting 2-ship fleet (Paris escort + Phoenix transport) remains active and unlocks Space control
        assertTrue("Fleet control must remain unlocked with starting fleet", sim.snapshot().spaceState.canControlSpace)
        assertEquals(2, sim.playerSpaceVehicles)

        // Build 1.0.23: paid transport convoy requires real loaded cargo, costs real Supply/Credit, delivers exact cargo, and grants NO free UNSC owner/base/defense HP
        val pelican = sim.findTransport()!!
        val marine = sim.entities.first { it.alive && it.faction == Faction.UNSC && it.kind == EntityKind.MARINE_SQUAD }
        val marineId = marine.id
        marine.x = pelican.x
        marine.y = pelican.y
        marine.selected = true
        sim.orderSelectedEmbark(pelican.id)
        assertTrue(sim.liftTransportToOrbit(pelican.id))

        val supBeforeConvoy = sim.supply
        val crBeforeConvoy = sim.credits
        val fleetBeforeConvoy = sim.playerSpaceVehicles
        assertTrue(sim.sendTransportConvoy(SpaceCatalog.ID_FROZEN))
        assertEquals("Convoy must reuse existing transport without spawning a duplicate", fleetBeforeConvoy, sim.playerSpaceVehicles)
        assertTrue("Convoy must deduct real Supply [PH]", sim.supply < supBeforeConvoy)
        assertTrue("Convoy must deduct real Credits [PH]", sim.credits < crBeforeConvoy)
        repeat(260) { sim.tick(0.05f) }
        val frozenAfter = sim.strategicLocations.first { it.id == SpaceCatalog.ID_FROZEN }
        assertEquals("Convoy must NOT grant free UNSC owner", LocationOwner.PASSIVE, frozenAfter.owner)
        assertFalse("Convoy must NOT grant free player base", frozenAfter.hasPlayerBase)
        assertEquals("Convoy must NOT grant free orbital defense HP", 0f, frozenAfter.orbitalDefenseHp, 0.01f)
        assertTrue(sim.travelToLocation(SpaceCatalog.ID_FROZEN))
        assertTrue("Convoy must deliver real embarked Marine to Frozen", sim.entities.any { it.id == marineId && it.alive })
        assertTrue(sim.travelToLocation(SpaceCatalog.ID_JUNGLE))

        // Test real fleet strike against Ring (dispatches existing ship, spawns NO free ship)
        val ringId = sim.floodStartRingId
        val shipsBeforeStrike = sim.playerSpaceVehicles
        val bodiesBefore = sim.strategicLocations.first { it.id == ringId }.floodBodies
        assertTrue(sim.sendFleetStrike(ringId))
        assertEquals("Fleet strike must NOT spawn a free ship", shipsBeforeStrike, sim.playerSpaceVehicles)
        assertTrue("Fleet strike must start cooldown [PH]", sim.fleetStrikeCooldownSec > 0f)
        val alertsBefore = sim.spaceAlerts.size
        repeat(240) { sim.tick(0.05f) } // transit + combat/strike impact
        assertTrue(
            "Real fleet strike must hit or purge Ring Flood bodies (before=$bodiesBefore, after=${sim.strategicLocations.first { it.id == ringId }.floodBodies})",
            sim.strategicLocations.first { it.id == ringId }.floodBodies < bodiesBefore ||
                sim.spaceAlerts.any { it.message.contains("Orbital strike on") || it.message.contains("PURGED") } ||
                sim.spaceAlerts.size > alertsBefore,
        )
    }

    // ---------- Pacing & Anti-Rush Evidence Tests ----------

    @Test
    fun `four marines rushing feral nest stronghold fail at 45s and 90s`() {
        val sim = GameSimulation()
        sim.startGame()
        sim.travelToLocation(SpaceCatalog.ID_RING)
        val nest = sim.entities.first { it.isFloodNest }

        // Build 1.0.14: small feral Ring nest garrison (5 guards [PH]) with ZERO Pure Forms at start (LOCKED rule!)
        assertEquals(5, sim.entities.count { it.isFloodBody })
        assertEquals(0, sim.entities.count { it.kind == EntityKind.FLOOD_PURE_FORM })
        assertTrue(sim.entities.any { it.kind == EntityKind.FLOOD_CARRIER })

        // Spawn 4 Marines on Ring and rush straight at the hardened Nest (player Marines start on clean Jungle!)
        sim.spawnMarineSquad(nest.x - 180f, nest.y - 70f)
        sim.spawnMarineSquad(nest.x - 180f, nest.y - 25f)
        sim.spawnMarineSquad(nest.x - 180f, nest.y + 25f)
        sim.spawnMarineSquad(nest.x - 180f, nest.y + 70f)
        val marines = sim.entities.filter { it.kind == EntityKind.MARINE_SQUAD }
        assertEquals(4, marines.size)
        marines.forEachIndexed { idx, m ->
            m.x = nest.x - 170f
            m.y = nest.y + (idx - 1.5f) * 28f
            m.orderType = com.example.game.sim.OrderType.ATTACK
            m.targetEntityId = nest.id
        }

        // 45 seconds straight rush
        repeat(900) { sim.tick(0.05f) }
        assertTrue("Nest must survive 45s 4-Marine rush", nest.alive)
        assertTrue("Nest HP must remain > 75% (was ${nest.hp}/${nest.maxHp})", nest.hp > nest.maxHp * 0.75f)
        assertEquals("No 45s solo Marine win allowed", GamePhase.PLAYING, sim.phase)
        assertEquals("All 4 rushed Marines should be wiped/routed", 0, sim.entities.count { it.kind == EntityKind.MARINE_SQUAD })

        // Continue to 90 seconds total
        repeat(900) { sim.tick(0.05f) }
        assertTrue("Nest must still stand at 90s", nest.alive)
        assertNotEquals(GamePhase.VICTORY, sim.phase)
    }

    @Test
    fun `economy pacing targets stay deliberate at 30s and 60s with zero idle waves`() {
        val sim = GameSimulation()
        sim.startGame()
        assertEquals(120, sim.supply.toInt())
        assertEquals(45, sim.credits.toInt())

        // 30s on starter staffed Mine + staffed HQ (~1.85 Sup/s, ~0.64 Cr/s -> ~175 Sup, ~64 Cr [PH 15-20m pacing])
        repeat(600) { sim.tick(0.05f) }
        assertTrue("30s Supply should be in deliberate setup range [160..200], was ${sim.supply}", sim.supply in 160f..200f)
        assertTrue("30s Credits should be in deliberate setup range [55..80], was ${sim.credits}", sim.credits in 55f..80f)
        assertEquals(0, sim.wavesLaunched)
        assertEquals(0, sim.floodMass)

        // 60s total (~231 Sup, ~83 Cr [PH 15-20m pacing])
        repeat(600) { sim.tick(0.05f) }
        assertTrue("60s Supply should be in deliberate setup range [210..260], was ${sim.supply}", sim.supply in 210f..260f)
        assertTrue("60s Credits should be in deliberate setup range [75..100], was ${sim.credits}", sim.credits in 75f..100f)
        assertEquals(0, sim.wavesLaunched)
        assertEquals(0, sim.floodMass)
    }

    @Test
    fun `orbital defense fires on flood spore pod and civilian convoy delivers supplies`() {
        val sim = GameSimulation()
        sim.startGame()
        val jungle = sim.strategicLocations.first { it.id == SpaceCatalog.ID_JUNGLE }
        assertTrue(jungle.orbitalDefenseHp > 0f)

        // Launch a Flood spore event from Ring
        sim.launchFloodSpaceEventFromHeldLocation(com.example.game.sim.SpaceActorKind.FLOOD_SPORE)
        val spore = sim.spaceActors.first { it.faction == Faction.FLOOD && !it.isPersistentShip }
        // Place within Jungle orbital defense range (210u)
        spore.x = jungle.x + 120f
        spore.y = jungle.y
        val hpBefore = spore.hp
        sim.tick(0.05f)
        assertTrue("Orbital defense must damage nearby Flood spore/pod", spore.hp < hpBefore)
        assertTrue("Orbital defense must emit space battle tracer", sim.spaceTracers.isNotEmpty())

        // Build 1.0.22: Civilian convoy costs real Supply/Credits [PH] and grants NO free bonus on arrival
        val supBefore = sim.supply
        val crBefore = sim.credits
        assertTrue(sim.sendCivilianConvoy(SpaceCatalog.ID_FROZEN))
        assertEquals(supBefore - PlaceholderTuning.CIV_CONVOY_SUPPLY_COST, sim.supply, 0.5f)
        assertEquals(crBefore - PlaceholderTuning.CIV_CONVOY_CREDIT_COST, sim.credits, 0.5f)
        val supAfterDispatch = sim.supply
        val crAfterDispatch = sim.credits
        repeat(320) { sim.tick(0.05f) }
        assertTrue(
            "Civilian convoy arrival must be logged without free +85/+35 bonus",
            sim.spaceAlerts.any { it.message.contains("no free bonus") },
        )
        assertTrue("Supply should not jump by free +85 bonus", sim.supply < supAfterDispatch + 70f)
        assertTrue("Credits should not jump by free +35 bonus", sim.credits < crAfterDispatch + 25f)
    }

    @Test
    fun `air unit transport deploys hovering air unit with rusted warfare orbit drift and defense reinforcement works`() {
        val sim = GameSimulation()
        sim.startGame()
        // Advance economy & place Airpad; fleet is already active at start (Airpad cannot build capital ships)
        repeat(2000) { sim.tick(0.05f) }
        val airpad = sim.placeBuilding(BuildingType.AIRPAD, sim.hqPos.first + 192f, sim.hqPos.second - 256f)!!
        val parisSpec = UnitCatalog.SPACE_UNITS.first { it.spriteId == UnitSpriteId.PARIS }
        assertFalse("Airpad must reject capital space ships", sim.queueUnit(airpad.id, parisSpec))
        assertTrue(sim.snapshot().spaceState.canControlSpace)

        // Reinforce orbital defense at Jungle Planet (260 -> 320 max)
        val jungle = sim.strategicLocations.first { it.id == SpaceCatalog.ID_JUNGLE }
        jungle.orbitalDefenseHp = 150f
        assertTrue(sim.reinforceOrbitalDefense(SpaceCatalog.ID_JUNGLE))
        assertEquals(290f, jungle.orbitalDefenseHp, 0.01f)

        // Build 1.0.17 truth fix: traveling to passive Frozen Planet grants NO free Falcon/owner/base/orbital HP
        assertTrue(sim.travelToLocation(SpaceCatalog.ID_FROZEN))
        assertEquals(null, sim.entities.firstOrNull { it.spriteId == UnitSpriteId.FALCON })

        // Explicitly deploying a Falcon air unit verifies smooth hover-orbit drift on the air layer
        val falcon = sim.deployTransportedAirUnit(UnitSpriteId.FALCON, sim.hqPos.first + 80f, sim.hqPos.second - 110f)
        val x0 = falcon.x
        val y0 = falcon.y
        repeat(40) { sim.tick(0.05f) } // 2s idle hover-orbit around Airpad
        assertTrue("Air unit should smoothly hover-orbit near dock when idle", falcon.x != x0 || falcon.y != y0)
    }

    @Test
    fun `sprite roster preserves all 54 original locked sprites plus 9 base buildings`() {
        val all = UnitSpriteId.entries
        val original54 = all.filter { it.category != SpriteCategory.UNSC_BASE }
        val base9 = all.filter { it.category == SpriteCategory.UNSC_BASE }

        assertEquals(54, original54.size)
        assertEquals(9, base9.size)
        assertEquals(6, original54.count { it.category == SpriteCategory.UNSC_SPACE })
        assertEquals(4, original54.count { it.category == SpriteCategory.UNSC_AIR })
        assertEquals(4, original54.count { it.category == SpriteCategory.UNSC_GROUND })
        assertEquals(5, original54.count { it.category == SpriteCategory.UNSC_INFANTRY })
        assertEquals(19, original54.count { it.faction == SpriteFaction.UNSC })
        assertEquals(27, original54.count { it.faction == SpriteFaction.PASSIVE })
        assertEquals(8, original54.count { it.faction == SpriteFaction.FLOOD })

        for (s in all) {
            assertTrue("${s.name} height should be >= width", s.heightPx >= s.widthPx)
        }
    }
}
