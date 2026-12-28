package com.example.game.sim

import com.example.game.sprites.UnitSpriteId
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.round
import kotlin.math.sin
import kotlin.random.Random

/**
 * Pure Kotlin headless RTS simulation for Paratelevore (Build 1.0.28 — Part 1 Completion Fix).
 *
 * Preserves ALL locked/corrected rules:
 * 1. Starting Flood Mass is 0.
 * 2. Flood waves launch ONLY from Mass gained by consumption & successful Flood attacks.
 *    NO wave-number term, NO fixed/max-wait timer.
 * 3. NO idle-timer Flood spread (unattended state advances strictly via events/contact).
 * 4. Victory ONLY when ALL Flood bodies AND ALL Flood nests globally are destroyed.
 * 5. Defeat (PROPOSED) does NOT trigger while a valid rebuild path remains.
 *
 * World & player agency:
 * - 3200x3200 non-wrapping Planet/Ring Box Arena with wide separation between Player SW, Passive Center, Flood NE.
 * - Wrapped 4-destination Space layer (Frozen, Desert, Jungle planets + Ring) with unified fleet RTS controls.
 * - 9 buildable UNSC structures (HQ, Habitat, Mine, Reactor, Barracks, VehFactory, Airpad, Turret, Wall).
 * - Civilian staffing -> Mine (Supply+Credits), Reactor (Power), Habitat (+Civ cap), Logistics HUD.
 * - Real FIFO production queues + rally points (Barracks=infantry, VehFactory=ground, Airpad=air/space, HQ=Civ).
 */
class GameSimulation(
    val worldWidth: Float = PlaceholderTuning.WORLD_WIDTH,
    val worldHeight: Float = PlaceholderTuning.WORLD_HEIGHT,
    seed: Int = Random.nextInt(100_000, 999_999),
) {
    var worldSeed: Int = seed
        private set
    private var rng = Random(seed)
    var lastTickTimeMs: Float = 0f
        private set
    private var nextEntityId = 1
    private var nextEventId = 1
    private var nextQueueId = 1

    var phase: GamePhase = GamePhase.MENU
        private set
    var simTimeSec: Float = 0f
        private set
    var floodMass: Int = PlaceholderTuning.INITIAL_FLOOD_MASS
        private set
    var totalMassEarned: Int = 0
        private set
    var floodStage: FloodStage = FloodStage.FERAL
        private set
    var podLaunchMass: Int = 0
        private set
    var consumedHostCount: Int = 0
        private set
    var wavesLaunched: Int = 0
        private set
    var supply: Float = PlaceholderTuning.INITIAL_SUPPLY
        private set
    var credits: Float = PlaceholderTuning.INITIAL_CREDITS
        private set

    val entities = mutableListOf<SimEntity>()
    val tracers = mutableListOf<TracerEffect>()
    val bursts = mutableListOf<BurstEffect>()
    val eventLog = mutableListOf<SimEventLog>()
    val corruptionPatches = mutableListOf<CorruptionPatch>()

    // 4-destination wrapped strategic Space layer (Frozen, Desert, Jungle + Ring; always viewable)
    val strategicLocations = mutableListOf<StrategicLocation>()
    val spaceActors = mutableListOf<SpaceActor>()
    val spaceTracers = mutableListOf<SpaceTracerEffect>()
    val spaceBursts = mutableListOf<SpaceBurstEffect>()
    val spaceAlerts = mutableListOf<SpaceAlert>()
    var activeLocationId: String = SpaceCatalog.ID_JUNGLE
        private set
    var selectedLocationId: String? = null
    var floodStartRingId: String = SpaceCatalog.ID_RING
        private set
    var playerSpaceVehicles: Int = 0
        private set
    val fleetSpriteIds = mutableListOf<UnitSpriteId>()
    private var nextSpaceActorId = 1
    private var nextSpaceAlertId = 1
    private var fleetCargoPreview: String? = null
    private var orbitalSupportCooldownSec: Float = 0f
    var fleetStrikeCooldownSec: Float = 0f
        private set
    private var spacePodInfestationPct: Int = 0
    var civilianSpawnTimerSec: Float = 0f
        private set
    private var autoStaffCooldownSec: Float = 0f

    var hqPos: Pair<Float, Float> = 512f to 2560f
        private set
    var colonyPos: Pair<Float, Float> = 1600f to 1600f
        private set
    var nestPos: Pair<Float, Float> = 2688f to 512f
        private set

    private data class SurfaceSectorState(
        val entities: MutableList<SimEntity> = mutableListOf(),
        val corruptionPatches: MutableList<CorruptionPatch> = mutableListOf(),
        var totalInitialPassives: Int = 1,
        var consumedPassiveAssets: Int = 0,
        var consumedHostCount: Int = 0,
        var floodMass: Int = PlaceholderTuning.INITIAL_FLOOD_MASS,
        var podLaunchMass: Int = 0,
        var totalMassEarned: Int = 0,
        var floodStage: FloodStage = FloodStage.FERAL,
        var wavesLaunched: Int = 0,
        var hqPos: Pair<Float, Float> = 512f to 2560f,
        var colonyPos: Pair<Float, Float> = 1600f to 1600f,
        var nestPos: Pair<Float, Float> = 2688f to 512f,
        var spacePodInfestationPct: Int = 0,
    )

    private val sectorStates = mutableMapOf<String, SurfaceSectorState>()
    private var suppressHiddenLogs = false
    private var isBackgroundTick = false
    private var cityHelpAlertCooldownSec = 0f
    private var cityHelpAlertActive = false

    private var totalInitialPassives = 1
    private var consumedPassiveAssets = 0

    init {
        reset(startPlaying = false)
    }

    fun reset(startPlaying: Boolean = true, newSeed: Int? = null) {
        if (newSeed != null) {
            worldSeed = newSeed
            rng = Random(newSeed)
        } else {
            rng = Random(worldSeed)
        }
        lastTickTimeMs = 0f
        nextEntityId = 1
        nextEventId = 1
        nextQueueId = 1
        simTimeSec = 0f
        consumedPassiveAssets = 0
        consumedHostCount = 0
        floodMass = PlaceholderTuning.INITIAL_FLOOD_MASS
        podLaunchMass = 0
        totalMassEarned = 0
        floodStage = FloodStage.FERAL
        wavesLaunched = 0
        supply = PlaceholderTuning.INITIAL_SUPPLY
        credits = PlaceholderTuning.INITIAL_CREDITS
        civilianSpawnTimerSec = 0f
        autoStaffCooldownSec = 0f
        entities.clear()
        tracers.clear()
        bursts.clear()
        eventLog.clear()
        corruptionPatches.clear()
        strategicLocations.clear()
        spaceActors.clear()
        spaceTracers.clear()
        spaceBursts.clear()
        spaceAlerts.clear()
        sectorStates.clear()
        suppressHiddenLogs = false
        isBackgroundTick = false
        cityHelpAlertCooldownSec = 0f
        cityHelpAlertActive = false
        nextSpaceActorId = 1
        nextSpaceAlertId = 1
        orbitalSupportCooldownSec = 0f
        fleetStrikeCooldownSec = 0f
        spacePodInfestationPct = 0
        playerSpaceVehicles = 0
        fleetSpriteIds.clear()
        fleetCargoPreview = null
        activeLocationId = SpaceCatalog.ID_JUNGLE
        val (locs, ringId) = SpaceCatalog.generate4Destinations(activeLocationId)
        strategicLocations.addAll(locs)
        floodStartRingId = ringId
        selectedLocationId = activeLocationId
        // Spawn starting UNSC Escort + Transport fleet orbiting Jungle Planet so Space controls are immediately testable
        spawnStartingSpaceFleet()
        // Bug 41: NO Ring outbreak alert at t=0 — Ring Flood stays hidden until detected by scouting/relay!
        addSpaceAlert(activeLocationId, "Starting Escort + Transport fleet online in Jungle orbit", isFlood = false)
        phase = if (startPlaying) GamePhase.PLAYING else GamePhase.MENU

        // 1. Player UNSC Start Pocket on Jungle Planet — SW (CLEAN, ZERO Flood on player planet!)
        hqPos = 512f to 2560f
        val hq = spawnUnscBuilding(BuildingType.HQ, hqPos.first, hqPos.second)
        val mine = spawnUnscBuilding(BuildingType.MINE, 384f, 2560f)
        val reactor = spawnUnscBuilding(BuildingType.REACTOR, 640f, 2560f)

        // Starting mobile force: 2 Marine squads selected by default + Group 1, IDLE until player orders patrol/move!
        val m1 = spawnCombatUnit(UnitCatalog.specFor(UnitSpriteId.MARINE_SQUAD)!!, 464f, 2440f, selected = true)
        val m2 = spawnCombatUnit(UnitCatalog.specFor(UnitSpriteId.MARINE_SQUAD)!!, 560f, 2440f, selected = true)
        m1.controlGroup = 1
        m2.controlGroup = 1
        m1.orderType = OrderType.IDLE
        m2.orderType = OrderType.IDLE

        // Bug 44 [PH]: 1 starter landed Pelican transport docked near HQ so Embark/Orbit/Unload is immediately testable
        UnitCatalog.specFor(UnitSpriteId.PELICAN)?.let { pelicanSpec ->
            val pelican = spawnCombatUnit(pelicanSpec, hqPos.first - 68f, hqPos.second - 96f, selected = false)
            pelican.orderType = OrderType.IDLE
            pelican.isAirDocked = true
            pelican.cargoCapacity = PlaceholderTuning.PELICAN_CARGO_CAPACITY
        }

        // 5 civilian workers visibly staffing Mine, Reactor & HQ (Group 2)
        val c1 = spawnCivilian(UnitSpriteId.CIV_WORKER, Faction.UNSC, 384f, 2624f)
        val c2 = spawnCivilian(UnitSpriteId.CIV_ENGINEER, Faction.UNSC, 424f, 2608f)
        val c3 = spawnCivilian(UnitSpriteId.CIV_SCIENTIST, Faction.UNSC, 640f, 2624f)
        val c4 = spawnCivilian(UnitSpriteId.CIV_MEDIC, Faction.UNSC, 488f, 2636f)
        val c5 = spawnCivilian(UnitSpriteId.CIV_MILITIA, Faction.UNSC, 575f, 2500f)
        listOf(c1, c2, c3, c4, c5).forEach { it.controlGroup = 2 }
        assignWorkerToBuilding(c1, mine)
        assignWorkerToBuilding(c2, mine)
        assignWorkerToBuilding(c3, reactor)
        assignWorkerToBuilding(c4, hq)
        assignWorkerToBuilding(c5, hq)

        // 2. Neutral Passive Colony / City — Center (alive, bustling, defended by autonomous passive military patrol!)
        colonyPos = 1600f to 1600f
        spawnPassiveBuilding(UnitSpriteId.BLDG_HOME, Faction.PASSIVE, 1520f, 1520f)
        spawnPassiveBuilding(UnitSpriteId.BLDG_FARM, Faction.PASSIVE, 1680f, 1500f)
        spawnPassiveBuilding(UnitSpriteId.BLDG_WAREHOUSE, Faction.PASSIVE, 1495f, 1685f)
        spawnPassiveBuilding(UnitSpriteId.BLDG_CLINIC, Faction.PASSIVE, 1675f, 1670f)
        spawnPassiveBuilding(UnitSpriteId.BLDG_DEPOT, Faction.PASSIVE, 1400f, 1590f)
        spawnPassiveBuilding(UnitSpriteId.BLDG_HANGAR, Faction.PASSIVE, 1800f, 1600f)
        spawnPassiveBuilding(UnitSpriteId.BLDG_DOCK, Faction.PASSIVE, 1600f, 1800f)

        spawnVehicle(UnitSpriteId.CIV_SUPPLY_TRUCK, Faction.PASSIVE, 1455f, 1715f)
        spawnVehicle(UnitSpriteId.CIV_COLONY_HAULER, Faction.PASSIVE, 1755f, 1700f)
        spawnVehicle(UnitSpriteId.CIV_AMBULANCE, Faction.PASSIVE, 1720f, 1615f)
        spawnVehicle(UnitSpriteId.CIV_ENG_VEHICLE, Faction.PASSIVE, 1595f, 1445f)

        // Passive civilians work & travel between city buildings/vehicles, flee Flood, can be rescued/claimed or infected
        listOf(
            spawnCivilian(UnitSpriteId.CIV_WORKER, Faction.PASSIVE, 1565f, 1575f) to 0,
            spawnCivilian(UnitSpriteId.CIV_ENGINEER, Faction.PASSIVE, 1640f, 1555f) to 2,
            spawnCivilian(UnitSpriteId.CIV_SCIENTIST, Faction.PASSIVE, 1645f, 1615f) to 4,
            spawnCivilian(UnitSpriteId.CIV_MEDIC, Faction.PASSIVE, 1525f, 1640f) to 6,
        ).forEach { (pw, wp) ->
            pw.orderType = OrderType.WORK
            pw.patrolWaypointIndex = wp
        }
        // Passive city outpost near NE clearing (safe at start until a Flood pod lands!)
        spawnCivilian(UnitSpriteId.CIV_WORKER, Faction.PASSIVE, 2260f, 940f).also {
            it.orderType = OrderType.WORK
            it.patrolWaypointIndex = 1
        }
        spawnPassiveBuilding(UnitSpriteId.BLDG_HOME, Faction.PASSIVE, 2280f, 980f)

        // Passive military patrols defending the city perimeter (react to Flood & call HELP distress alert!)
        listOf(
            Triple(1470f to 1470f, 1730f to 1470f, 0),
            Triple(1760f to 1760f, 1440f to 1760f, 1),
            Triple(1840f to 1560f, 1840f to 1720f, 2),
        ).forEach { (a, b, _) ->
            val guard = spawnCivilian(UnitSpriteId.CIV_MILITIA, Faction.PASSIVE, a.first, a.second)
            guard.orderType = OrderType.PATROL
            guard.patrolAnchorX = a.first
            guard.patrolAnchorY = a.second
            guard.targetX = b.first
            guard.targetY = b.second
        }

        // Bug 41: ZERO Flood bodies, ZERO Flood nests, ZERO corruption on Jungle Planet at start!
        nestPos = 2688f to 512f

        totalInitialPassives = entities.count {
            it.kind == EntityKind.PASSIVE_BUILDING || it.kind == EntityKind.PASSIVE_VEHICLE ||
                (it.kind == EntityKind.CIVILIAN && it.faction == Faction.PASSIVE)
        }.coerceAtLeast(1)

        // Build hidden autonomous Ring ecosystem in sectorStates[ID_RING] (NOT consumed, starts at 0% & Mass 0!)
        initHiddenRingSector()
        syncActiveLocationStats()
        syncRingLocationStats()

        logEvent("INIT", "${PlaceholderTuning.BUILD_VERSION} ready · Seed $worldSeed · Jungle clean · Passive city patrolling · Scout space! [Mass=0]")
    }

    private fun initHiddenRingSector() {
        val ringState = SurfaceSectorState(
            hqPos = 512f to 2560f,
            colonyPos = 1960f to 1140f,
            nestPos = 2688f to 512f,
        )
        runInSectorState(ringState, suppressLogs = true, background = true) {
            // Ring passive outpost hosts (12 assets total [PH]):
            // Forward scavenger pocket NE of Nest so fleeing workers move away from the main outpost (no snowball!)
            val fwdWorker = spawnCivilian(UnitSpriteId.CIV_WORKER, Faction.PASSIVE, 2860f, 540f)
            fwdWorker.orderType = OrderType.HOLD
            spawnVehicle(UnitSpriteId.CIV_SUPPLY_TRUCK, Faction.PASSIVE, 2825f, 605f)

            // Main Ring outpost safely separated (~740u SW from forward edge) so Flood CANNOT chain-aggro snowball!
            spawnPassiveBuilding(UnitSpriteId.BLDG_HOME, Faction.PASSIVE, 1740f, 1340f)
            spawnPassiveBuilding(UnitSpriteId.BLDG_DEPOT, Faction.PASSIVE, 1660f, 1440f)
            spawnPassiveBuilding(UnitSpriteId.BLDG_CLINIC, Faction.PASSIVE, 1840f, 1430f)
            spawnPassiveBuilding(UnitSpriteId.BLDG_POWER_PLANT, Faction.PASSIVE, 1730f, 1520f)
            spawnVehicle(UnitSpriteId.CIV_SUPPLY_TRUCK, Faction.PASSIVE, 1780f, 1400f)
            spawnVehicle(UnitSpriteId.CIV_COLONY_HAULER, Faction.PASSIVE, 1690f, 1350f)
            listOf(1760f to 1350f, 1810f to 1390f).forEachIndexed { idx, (cx, cy) ->
                val rc = spawnCivilian(UnitSpriteId.CIV_WORKER, Faction.PASSIVE, cx, cy)
                rc.orderType = OrderType.WORK
                rc.patrolWaypointIndex = idx
            }
            listOf(
                (1840f to 1320f) to (1910f to 1380f),
                (1800f to 1420f) to (1720f to 1470f),
            ).forEach { (a, b) ->
                val rGuard = spawnCivilian(UnitSpriteId.CIV_MILITIA, Faction.PASSIVE, a.first, a.second)
                rGuard.orderType = OrderType.PATROL
                rGuard.patrolAnchorX = a.first
                rGuard.patrolAnchorY = a.second
                rGuard.targetX = b.first
                rGuard.targetY = b.second
            }

            // Small feral Ring Flood Nest — ZERO Pure Forms at start (unlock ONLY at Hive+!)
            spawnFloodNest(nestPos.first, nestPos.second)
            val guards = listOf(
                spawnFloodUnit(EntityKind.FLOOD_INFECTION, 2600f, 575f),
                spawnFloodUnit(EntityKind.FLOOD_INFECTION, 2645f, 610f),
                spawnFloodUnit(EntityKind.FLOOD_COMBAT, 2585f, 520f),
                spawnFloodUnit(EntityKind.FLOOD_COMBAT, 2745f, 540f),
                spawnFloodUnit(EntityKind.FLOOD_CARRIER, 2635f, 455f),
            )
            guards.forEachIndexed { idx, g ->
                val a = idx * 1.15f
                g.orderType = OrderType.PATROL
                g.patrolAnchorX = g.x
                g.patrolAnchorY = g.y
                g.targetX = ArenaMath.clampAxis(nestPos.first + cos(a) * 115f, worldWidth, g.radius + 16f)
                g.targetY = ArenaMath.clampAxis(nestPos.second + sin(a) * 115f, worldHeight, g.radius + 16f)
            }
            // Tight starting corruption strictly around the small nest (grows organically from consumed hosts)
            corruptionPatches.add(CorruptionPatch(nestPos.first, nestPos.second, 185f, 0.78f, 101))
            corruptionPatches.add(CorruptionPatch(nestPos.first - 95f, nestPos.second + 78f, 115f, 0.56f, 202))
            totalInitialPassives = entities.count {
                it.kind == EntityKind.PASSIVE_BUILDING || it.kind == EntityKind.PASSIVE_VEHICLE ||
                    (it.kind == EntityKind.CIVILIAN && it.faction == Faction.PASSIVE)
            }.coerceAtLeast(1)
        }
        sectorStates[SpaceCatalog.ID_RING] = ringState
    }

    private fun saveCurrentSectorState() {
        sectorStates[activeLocationId] = SurfaceSectorState(
            entities = entities.toMutableList(),
            corruptionPatches = corruptionPatches.toMutableList(),
            totalInitialPassives = totalInitialPassives,
            consumedPassiveAssets = consumedPassiveAssets,
            consumedHostCount = consumedHostCount,
            floodMass = floodMass,
            podLaunchMass = podLaunchMass,
            totalMassEarned = totalMassEarned,
            floodStage = floodStage,
            wavesLaunched = wavesLaunched,
            hqPos = hqPos,
            colonyPos = colonyPos,
            nestPos = nestPos,
            spacePodInfestationPct = spacePodInfestationPct,
        )
    }

    private fun loadSectorState(state: SurfaceSectorState) {
        entities.clear()
        entities.addAll(state.entities)
        corruptionPatches.clear()
        corruptionPatches.addAll(state.corruptionPatches)
        totalInitialPassives = state.totalInitialPassives
        consumedPassiveAssets = state.consumedPassiveAssets
        consumedHostCount = state.consumedHostCount
        floodMass = state.floodMass
        podLaunchMass = state.podLaunchMass
        totalMassEarned = state.totalMassEarned
        floodStage = state.floodStage
        wavesLaunched = state.wavesLaunched
        hqPos = state.hqPos
        colonyPos = state.colonyPos
        nestPos = state.nestPos
        spacePodInfestationPct = state.spacePodInfestationPct
    }

    private inline fun runInSectorState(
        state: SurfaceSectorState,
        suppressLogs: Boolean,
        background: Boolean,
        block: () -> Unit,
    ) {
        val prevState = SurfaceSectorState(
            entities = entities.toMutableList(),
            corruptionPatches = corruptionPatches.toMutableList(),
            totalInitialPassives = totalInitialPassives,
            consumedPassiveAssets = consumedPassiveAssets,
            consumedHostCount = consumedHostCount,
            floodMass = floodMass,
            podLaunchMass = podLaunchMass,
            totalMassEarned = totalMassEarned,
            floodStage = floodStage,
            wavesLaunched = wavesLaunched,
            hqPos = hqPos,
            colonyPos = colonyPos,
            nestPos = nestPos,
            spacePodInfestationPct = spacePodInfestationPct,
        )
        val prevSuppress = suppressHiddenLogs
        val prevBackground = isBackgroundTick
        loadSectorState(state)
        suppressHiddenLogs = suppressLogs
        isBackgroundTick = background
        try {
            block()
            state.entities.clear()
            state.entities.addAll(entities)
            state.corruptionPatches.clear()
            state.corruptionPatches.addAll(corruptionPatches)
            state.totalInitialPassives = totalInitialPassives
            state.consumedPassiveAssets = consumedPassiveAssets
            state.consumedHostCount = consumedHostCount
            state.floodMass = floodMass
            state.podLaunchMass = podLaunchMass
            state.totalMassEarned = totalMassEarned
            state.floodStage = floodStage
            state.wavesLaunched = wavesLaunched
            state.hqPos = hqPos
            state.colonyPos = colonyPos
            state.nestPos = nestPos
            state.spacePodInfestationPct = spacePodInfestationPct
        } finally {
            loadSectorState(prevState)
            suppressHiddenLogs = prevSuppress
            isBackgroundTick = prevBackground
        }
    }

    fun startGame() {
        if (phase == GamePhase.MENU) phase = GamePhase.PLAYING
    }

    fun pauseGame() {
        if (phase == GamePhase.PLAYING) phase = GamePhase.PAUSED
    }

    /** Build 1.0.25 (Item 1): Simulation rejects player orders unless actively PLAYING. */
    private fun canAcceptPlayerOrder(): Boolean = phase == GamePhase.PLAYING

    private fun orderBlockedReason(): String = when (phase) {
        GamePhase.PAUSED -> "PAUSED — ORDER IGNORED"
        GamePhase.MENU -> "MATCH NOT STARTED"
        GamePhase.VICTORY, GamePhase.DEFEAT -> "MATCH ENDED"
        GamePhase.PLAYING -> ""
    }

    fun togglePause() {
        phase = when (phase) {
            GamePhase.PLAYING -> GamePhase.PAUSED
            GamePhase.PAUSED -> GamePhase.PLAYING
            else -> phase
        }
    }

    // ---------- Spawners ----------

    fun spawnUnscBuilding(type: BuildingType, x: Float, y: Float): SimEntity {
        val margin = type.radius + 16f
        val wx = ArenaMath.clampAxis(x, worldWidth, margin)
        val wy = ArenaMath.clampAxis(y, worldHeight, margin)
        val e = SimEntity(
            id = nextEntityId++,
            faction = Faction.UNSC,
            kind = EntityKind.UNSC_BUILDING,
            spriteId = type.spriteId,
            x = wx,
            y = wy,
            radius = type.radius,
            hp = type.maxHp,
            maxHp = type.maxHp,
            buildingType = type,
            rallyX = ArenaMath.clampAxis(wx, worldWidth, 24f),
            rallyY = ArenaMath.clampAxis(wy - type.radius - 58f, worldHeight, 24f),
        )
        entities.add(e)
        return e
    }

    fun spawnCombatUnit(spec: ProducibleUnitSpec, x: Float, y: Float, selected: Boolean = false): SimEntity {
        val kind = if (spec.spriteId == UnitSpriteId.MARINE_SQUAD) EntityKind.MARINE_SQUAD else EntityKind.UNSC_COMBAT_UNIT
        val e = SimEntity(
            id = nextEntityId++,
            faction = Faction.UNSC,
            kind = kind,
            spriteId = spec.spriteId,
            x = ArenaMath.clampAxis(x, worldWidth, spec.radius + 8f),
            y = ArenaMath.clampAxis(y, worldHeight, spec.radius + 8f),
            radius = spec.radius,
            hp = spec.maxHp,
            maxHp = spec.maxHp,
            selected = selected,
            cargoCapacity = if (spec.spriteId == UnitSpriteId.PELICAN || spec.spriteId == UnitSpriteId.CIV_MEDEVAC_PELICAN) {
                PlaceholderTuning.PELICAN_CARGO_CAPACITY
            } else 0,
        )
        entities.add(e)
        return e
    }

    fun spawnMarineSquad(x: Float, y: Float, selected: Boolean = false): SimEntity =
        spawnCombatUnit(UnitCatalog.specFor(UnitSpriteId.MARINE_SQUAD)!!, x, y, selected)

    fun spawnCivilian(variant: UnitSpriteId, faction: Faction, x: Float, y: Float): SimEntity {
        val e = SimEntity(
            id = nextEntityId++,
            faction = faction,
            kind = EntityKind.CIVILIAN,
            spriteId = variant,
            x = ArenaMath.clampAxis(x, worldWidth, 20f),
            y = ArenaMath.clampAxis(y, worldHeight, 20f),
            radius = 12f,
            hp = PlaceholderTuning.HP_CIVILIAN,
            maxHp = PlaceholderTuning.HP_CIVILIAN,
        )
        entities.add(e)
        return e
    }

    fun spawnPassiveBuilding(spriteId: UnitSpriteId, faction: Faction, x: Float, y: Float): SimEntity {
        val e = SimEntity(
            id = nextEntityId++,
            faction = faction,
            kind = EntityKind.PASSIVE_BUILDING,
            spriteId = spriteId,
            x = ArenaMath.clampAxis(x, worldWidth, 48f),
            y = ArenaMath.clampAxis(y, worldHeight, 48f),
            radius = 32f,
            hp = PlaceholderTuning.HP_PASSIVE_BUILDING,
            maxHp = PlaceholderTuning.HP_PASSIVE_BUILDING,
        )
        entities.add(e)
        return e
    }

    fun spawnVehicle(spriteId: UnitSpriteId, faction: Faction, x: Float, y: Float): SimEntity {
        val e = SimEntity(
            id = nextEntityId++,
            faction = faction,
            kind = EntityKind.PASSIVE_VEHICLE,
            spriteId = spriteId,
            x = ArenaMath.clampAxis(x, worldWidth, 30f),
            y = ArenaMath.clampAxis(y, worldHeight, 30f),
            radius = 22f,
            hp = PlaceholderTuning.HP_PASSIVE_VEHICLE,
            maxHp = PlaceholderTuning.HP_PASSIVE_VEHICLE,
        )
        entities.add(e)
        return e
    }

    fun spawnFloodNest(x: Float, y: Float): SimEntity {
        val e = SimEntity(
            id = nextEntityId++,
            faction = Faction.FLOOD,
            kind = EntityKind.FLOOD_NEST,
            spriteId = UnitSpriteId.FLOOD_NEST,
            x = ArenaMath.clampAxis(x, worldWidth, 60f),
            y = ArenaMath.clampAxis(y, worldHeight, 60f),
            radius = 44f,
            hp = PlaceholderTuning.HP_FLOOD_NEST,
            maxHp = PlaceholderTuning.HP_FLOOD_NEST,
        )
        entities.add(e)
        return e
    }

    fun spawnFloodUnit(kind: EntityKind, x: Float, y: Float, spriteOverride: UnitSpriteId? = null): SimEntity {
        val (sprite, hp, radius) = when (kind) {
            EntityKind.FLOOD_INFECTION -> Triple(UnitSpriteId.FLOOD_INFECTION, PlaceholderTuning.HP_FLOOD_INFECTION, 11f)
            EntityKind.FLOOD_COMBAT -> Triple(UnitSpriteId.FLOOD_COMBAT, PlaceholderTuning.HP_FLOOD_COMBAT, 18f)
            EntityKind.FLOOD_CARRIER -> Triple(UnitSpriteId.FLOOD_CARRIER, PlaceholderTuning.HP_FLOOD_CARRIER, 20f)
            EntityKind.FLOOD_PURE_FORM -> {
                val chosen = spriteOverride ?: UnitSpriteId.FLOOD_PURE_STALKER
                val php = when (chosen) {
                    UnitSpriteId.FLOOD_PURE_TANK -> PlaceholderTuning.HP_FLOOD_PURE_TANK
                    UnitSpriteId.FLOOD_PURE_RANGED -> PlaceholderTuning.HP_FLOOD_PURE_RANGED
                    else -> PlaceholderTuning.HP_FLOOD_PURE_STALKER
                }
                Triple(chosen, php, if (chosen == UnitSpriteId.FLOOD_PURE_TANK) 22f else 18f)
            }
            EntityKind.FLOOD_JUGGERNAUT -> Triple(UnitSpriteId.FLOOD_JUGGERNAUT, PlaceholderTuning.HP_FLOOD_JUGGERNAUT, 30f)
            else -> Triple(UnitSpriteId.FLOOD_INFECTION, PlaceholderTuning.HP_FLOOD_INFECTION, 11f)
        }
        val e = SimEntity(
            id = nextEntityId++,
            faction = Faction.FLOOD,
            kind = kind,
            spriteId = sprite,
            x = ArenaMath.clampAxis(x, worldWidth, radius + 8f),
            y = ArenaMath.clampAxis(y, worldHeight, radius + 8f),
            radius = radius,
            hp = hp,
            maxHp = hp,
        )
        entities.add(e)
        return e
    }

    // ---------- Mindustry-Style Base Building ----------

    fun snapBuildCoord(type: BuildingType, rawCoord: Float, maxAxis: Float): Float {
        val step = if (type == BuildingType.WALL || type == BuildingType.TURRET) {
            PlaceholderTuning.BUILD_GRID_SMALL
        } else {
            PlaceholderTuning.BUILD_GRID_LARGE
        }
        val margin = type.radius + 16f
        return ArenaMath.clampAxis(round(rawCoord / step) * step, maxAxis, margin)
    }

    fun checkBuildPlacement(type: BuildingType, rawX: Float, rawY: Float): BuildPlacementCheck {
        val margin = type.radius + 16f
        if (rawX < margin || rawX > worldWidth - margin || rawY < margin || rawY > worldHeight - margin) {
            return BuildPlacementCheck(false, "Outside arena boundary")
        }
        val x = snapBuildCoord(type, rawX, worldWidth)
        val y = snapBuildCoord(type, rawY, worldHeight)
        if (supply < type.supplyCost) return BuildPlacementCheck(false, "Need ${type.supplyCost} Supply")
        if (credits < type.creditCost) return BuildPlacementCheck(false, "Need ${type.creditCost} Credits")
        if (type.powerDelta < 0) {
            val ps = computeLocalPowerState()
            val projectedUsed = ps.used + (-type.powerDelta)
            if (projectedUsed > ps.produced) {
                val deficit = projectedUsed - ps.produced
                return BuildPlacementCheck(false, "NEED REACTOR +$deficit")
            }
        }

        for (other in entities) {
            if (!other.alive) continue
            val isBlocking = other.kind == EntityKind.UNSC_BUILDING ||
                other.kind == EntityKind.PASSIVE_BUILDING ||
                other.kind == EntityKind.FLOOD_NEST
            if (!isBlocking) continue
            val minDist = when {
                other.kind == EntityKind.FLOOD_NEST -> type.gridFootprint + other.radius + 70f
                type == BuildingType.WALL && other.buildingType == BuildingType.WALL -> 28f
                else -> type.gridFootprint + other.radius + 4f
            }
            if (ArenaMath.distance(x, y, other.x, other.y) < minDist) {
                return if (other.kind == EntityKind.FLOOD_NEST) {
                    BuildPlacementCheck(false, "Too close to Paratelevore Nest")
                } else {
                    BuildPlacementCheck(false, "Blocked by ${other.displayName}")
                }
            }
        }
        return BuildPlacementCheck(true)
    }

    fun placeBuilding(type: BuildingType, rawX: Float, rawY: Float): SimEntity? {
        if (!canAcceptPlayerOrder()) return null
        val check = checkBuildPlacement(type, rawX, rawY)
        if (!check.valid) return null
        val x = snapBuildCoord(type, rawX, worldWidth)
        val y = snapBuildCoord(type, rawY, worldHeight)
        supply -= type.supplyCost
        credits -= type.creditCost
        val bldg = spawnUnscBuilding(type, x, y)
        // Auto-select newly placed production/utility building for instant queue access
        entities.forEach { it.selected = false }
        bldg.selected = true
        bursts.add(BurstEffect(x, y, type.radius + 20f, 0xFFB4CC82L, 0.45f, 0.45f))
        logEvent("BUILD", "Built ${type.displayName} (-${type.supplyCost} Sup${if (type.creditCost > 0) ", -${type.creditCost} Cr" else ""})")
        return bldg
    }

    /** Count all alive player HQ buildings across the galaxy (current + background sectors). */
    fun countTotalGalaxyPlayerHqs(): Int {
        var total = entities.count { it.alive && it.faction == Faction.UNSC && it.buildingType == BuildingType.HQ }
        for ((secId, st) in sectorStates) {
            if (secId == activeLocationId) continue
            total += st.entities.count { it.alive && it.faction == Faction.UNSC && it.buildingType == BuildingType.HQ }
        }
        return total
    }

    fun demolishBlockedReason(bldg: SimEntity): String? = when {
        !bldg.alive || !bldg.isAnyPlayerBuilding -> "NOT A PLAYER BUILDING"
        bldg.buildingType == BuildingType.HQ && countTotalGalaxyPlayerHqs() <= 1 -> "CANNOT DEMOLISH ONLY HQ"
        else -> null
    }

    /**
     * Build 1.0.21: Demolish a player building with explicit refunds [PH]:
     * - 50% Supply refund (and 50% Credit ONLY if the building cost Credit).
     * - Pending queue items refunded at 100% so no queued resources vanish.
     * - Staffed civilians become idle local civilians (never deleted).
     * - Cannot demolish HQ while it is the only HQ.
     */
    fun demolishBuilding(buildingId: Int): DemolishResult {
        if (!canAcceptPlayerOrder()) return DemolishResult(false, 0, 0, 0, orderBlockedReason())
        val bldg = entities.firstOrNull { it.id == buildingId && it.isAnyPlayerBuilding }
            ?: return DemolishResult(false, 0, 0, 0, "BUILDING NOT FOUND")
        val blocked = demolishBlockedReason(bldg)
        if (blocked != null) {
            logEvent("DEMOLISH", blocked, isAlert = true)
            return DemolishResult(false, 0, 0, 0, blocked)
        }

        val bt = bldg.buildingType
        val bldgSupRefund = if (bt != null) (bt.supplyCost * PlaceholderTuning.DEMOLISH_REFUND_RATE).toInt() else 0
        val bldgCrRefund = if (bt != null && bt.creditCost > 0) (bt.creditCost * PlaceholderTuning.DEMOLISH_REFUND_RATE).toInt() else 0
        var queueSupRefund = 0
        var queueCrRefund = 0
        bldg.productionQueue.forEach { item ->
            queueSupRefund += item.spec.supplyCost
            queueCrRefund += item.spec.creditCost
        }
        bldg.productionQueue = emptyList()

        // Release all staffed workers as idle local civilians (never deleted!)
        var released = 0
        for (civ in entities) {
            if (civ.alive && civ.faction == Faction.UNSC && civ.kind == EntityKind.CIVILIAN && civ.assignedBuildingId == bldg.id) {
                civ.assignedBuildingId = null
                civ.targetEntityId = null
                civ.orderType = OrderType.IDLE
                civ.manualHoldTimerSec = 0f
                civ.targetX = ArenaMath.clampAxis(civ.x, worldWidth, civ.radius + 12f)
                civ.targetY = ArenaMath.clampAxis(civ.y, worldHeight, civ.radius + 12f)
                released++
            }
        }

        supply += (bldgSupRefund + queueSupRefund)
        credits += (bldgCrRefund + queueCrRefund)
        val bldgName = bldg.displayName
        val bx = bldg.x
        val by = bldg.y
        val br = bldg.radius
        bldg.selected = false
        bldg.alive = false
        entities.removeAll { it.id == bldg.id }

        if (bt == BuildingType.HQ) {
            entities.firstOrNull { it.alive && it.faction == Faction.UNSC && it.buildingType == BuildingType.HQ }?.let {
                hqPos = it.x to it.y
            }
        }
        syncActiveLocationStats()
        bursts.add(BurstEffect(bx, by, br + 16f, 0xFFF2B63DL, 0.42f, 0.42f))
        val refundParts = buildList {
            if (bldgSupRefund + queueSupRefund > 0) add("+${bldgSupRefund + queueSupRefund} Sup")
            if (bldgCrRefund + queueCrRefund > 0) add("+${bldgCrRefund + queueCrRefund} Cr")
        }
        val refundLabel = if (refundParts.isNotEmpty()) refundParts.joinToString(", ") else "no cost refund"
        val workerLabel = if (released > 0) " · $released worker(s) idle" else ""
        val msg = "DEMOLISHED ${bldgName.uppercase()} ($refundLabel [PH])$workerLabel"
        logEvent("DEMOLISH", msg)
        return DemolishResult(true, bldgSupRefund + queueSupRefund, bldgCrRefund + queueCrRefund, released, msg)
    }

    // ---------- Production Queues & Rally Points ----------

    fun countAliveAndQueued(spriteId: UnitSpriteId): Int {
        val aliveGround = entities.count { it.alive && it.faction == Faction.UNSC && it.spriteId == spriteId }
        val aliveSpace = fleetSpriteIds.count { it == spriteId }
        val queued = entities.filter { it.isProducer }.sumOf { b -> b.productionQueue.count { it.spec.spriteId == spriteId } }
        return aliveGround + aliveSpace + queued
    }

    fun queueUnit(buildingId: Int, spec: ProducibleUnitSpec): Boolean {
        if (!canAcceptPlayerOrder()) return false
        val bldg = entities.firstOrNull { it.id == buildingId && it.isProducer } ?: return false
        if (spec.isSpace && bldg.buildingType == BuildingType.AIRPAD) {
            logEvent("LOCKED", "${spec.label} requires Orbital Dock [LOCKED/PH] — Airpad builds Air units only!", isAlert = true)
            return false
        }
        if (bldg.buildingType != spec.producer) return false
        if (isEliteUnit(spec.spriteId) && !areElitesUnlocked()) {
            val reason = eliteLockReason() ?: "LOCKED: Hive stage discovered or 8:00 elapsed [PH]"
            logEvent("LOCKED", "${spec.label} $reason", isAlert = true)
            return false
        }
        if (bldg.productionQueue.size >= PlaceholderTuning.MAX_PRODUCTION_QUEUE) return false
        val cap = spec.maxAllowed
        if (cap != null && countAliveAndQueued(spec.spriteId) >= cap) {
            logEvent("CAP", "${spec.label} limit reached ($cap max) [PLACEHOLDER]", isAlert = true)
            return false
        }
        if (spec.isCivilian) {
            if (computeTotalPlayerCivilians() + computeTotalQueuedCivilians() >= computeCivilianCap()) {
                logEvent("CAP", "Build Habitat for more galaxy Civilian cap (+7/+7/+6/+6/+5/+5/+4+)! [PH]", isAlert = true)
                return false
            }
        }
        if (supply < spec.supplyCost || credits < spec.creditCost) return false
        supply -= spec.supplyCost
        credits -= spec.creditCost
        bldg.productionQueue = bldg.productionQueue + ProductionItem(nextQueueId++, spec)
        logEvent("QUEUE", "${bldg.displayName}: queued ${spec.label}")
        return true
    }

    fun cancelQueueItem(buildingId: Int, queueItemId: Int): Boolean {
        if (!canAcceptPlayerOrder()) return false
        val bldg = entities.firstOrNull { it.id == buildingId && it.isProducer } ?: return false
        val item = bldg.productionQueue.firstOrNull { it.id == queueItemId } ?: return false
        bldg.productionQueue = bldg.productionQueue.filterNot { it.id == queueItemId }
        supply += item.spec.supplyCost
        credits += item.spec.creditCost
        logEvent("CANCEL", "Refunded ${item.spec.label}")
        return true
    }

    fun setRallyPoint(buildingId: Int, wx: Float, wy: Float) {
        if (!canAcceptPlayerOrder()) return
        val bldg = entities.firstOrNull { it.id == buildingId && it.isProducer } ?: return
        bldg.rallyX = ArenaMath.clampAxis(wx, worldWidth, 24f)
        bldg.rallyY = ArenaMath.clampAxis(wy, worldHeight, 24f)
        bursts.add(BurstEffect(bldg.rallyX, bldg.rallyY, 24f, 0xFFF2B63DL, 0.45f, 0.45f))
        logEvent("RALLY", "${bldg.displayName} rally point set")
    }

    // ---------- Staffing & Logistics (Bug 10) ----------

    fun maxStaffFor(building: SimEntity): Int =
        building.buildingType?.maxStaff ?: if (building.kind == EntityKind.PASSIVE_BUILDING) 1 else 0

    fun assignWorkerToBuilding(worker: SimEntity, building: SimEntity): Boolean {
        val max = maxStaffFor(building)
        if (max <= 0) return false
        val current = computeStaffCounts()[building.id] ?: 0
        if (worker.assignedBuildingId != building.id && current >= max) return false
        worker.assignedBuildingId = building.id
        worker.orderType = OrderType.STAFF
        worker.targetEntityId = building.id
        worker.escortTargetId = null
        worker.manualHoldTimerSec = 0f
        worker.targetX = building.x
        worker.targetY = building.y
        return true
    }

    private fun buildingStaffTier(bt: BuildingType?): Int = when (bt) {
        BuildingType.MINE -> 0
        BuildingType.REACTOR -> 1
        BuildingType.BARRACKS -> 2
        BuildingType.VEHICLE_FACTORY -> 3
        BuildingType.AIRPAD -> 4
        BuildingType.HQ -> 5
        else -> 6
    }

    /** Build 1.0.19: Player can set building auto-staff priority High / Normal / Off. */
    fun setBuildingStaffPriority(buildingId: Int, priority: StaffPriority): StaffActionResult {
        if (!canAcceptPlayerOrder()) return StaffActionResult(0, orderBlockedReason())
        val bldg = entities.firstOrNull { it.id == buildingId && it.isAnyPlayerBuilding }
            ?: return StaffActionResult(0, "BUILDING NOT FOUND")
        if (maxStaffFor(bldg) <= 0) {
            return StaffActionResult(0, "${bldg.displayName.uppercase()} NEEDS NO STAFF")
        }
        bldg.staffPriority = priority
        val msg = "${bldg.displayName.uppercase()} STAFF PRIORITY: ${priority.label.uppercase()}"
        logEvent("STAFF", msg)
        if (priority != StaffPriority.OFF) {
            autoAssignIdleStaffLocal()
        }
        return StaffActionResult(1, msg)
    }

    private fun isLocalPowerShort(staffCounts: Map<Int, Int>): Boolean {
        var produced = 0
        var used = 0
        for (e in entities) {
            if (!e.alive || e.faction != Faction.UNSC) continue
            when (e.kind) {
                EntityKind.UNSC_BUILDING -> {
                    val bt = e.buildingType ?: continue
                    val sCount = staffCounts[e.id] ?: 0
                    if (bt.powerDelta > 0) {
                        if (sCount > 0) produced += bt.powerDelta
                    } else if (bt.powerDelta < 0) {
                        used += -bt.powerDelta
                    }
                }
                EntityKind.PASSIVE_BUILDING -> {
                    if (e.spriteId == UnitSpriteId.BLDG_POWER_PLANT && (staffCounts[e.id] ?: 0) > 0) {
                        produced += 18
                    }
                }
                else -> Unit
            }
        }
        return used > produced
    }

    private fun autoStaffOrderRank(bldg: SimEntity, powerShort: Boolean): Int {
        if (powerShort) {
            return when {
                bldg.buildingType == BuildingType.REACTOR || bldg.spriteId == UnitSpriteId.BLDG_POWER_PLANT -> 0
                bldg.buildingType == BuildingType.HQ -> 1
                else -> 2 + buildingStaffTier(bldg.buildingType)
            }
        }
        return buildingStaffTier(bldg.buildingType)
    }

    /**
     * Build 1.0.21: Local-only automatic staffing of idle UNSC civilians + Power deadlock rebalance.
     * - Skips civilians under manual 30s HOLD [PH].
     * - Priority: HIGH before NORMAL (OFF never auto-staffed and workers never stolen from OFF).
     * - When local Power is 0/short, Reactor/HQ power buildings staff before Mine.
     * - Otherwise Mine > Reactor > Barracks > Vehicle Factory > Airpad > HQ.
     * - Deadlock rebalance: if local Power is 0/short with an unstaffed non-OFF Reactor/HQ and no idle civs,
     *   moves ONE Mine worker (from a non-OFF Mine, not in HOLD) to that power building.
     */
    fun autoAssignIdleStaffLocal(): Int {
        val staffCounts = computeStaffCounts().toMutableMap()
        val aliveBuildingIds = entities.filter { it.isAnyPlayerBuilding }.map { it.id }.toHashSet()
        val idleCivs = entities.filter {
            it.alive && it.faction == Faction.UNSC && it.kind == EntityKind.CIVILIAN &&
                (it.assignedBuildingId == null || it.assignedBuildingId !in aliveBuildingIds) &&
                it.orderType == OrderType.IDLE &&
                it.manualHoldTimerSec <= 0f
        }.toMutableList()

        var assigned = 0
        while (idleCivs.isNotEmpty()) {
            val powerShort = isLocalPowerShort(staffCounts)
            val target = entities
                .filter { it.isAnyPlayerBuilding && maxStaffFor(it) > 0 && it.staffPriority != StaffPriority.OFF }
                .filter { (staffCounts[it.id] ?: 0) < maxStaffFor(it) }
                .minWithOrNull(
                    compareBy<SimEntity>(
                        { if (it.staffPriority == StaffPriority.HIGH) 0 else 1 },
                        { autoStaffOrderRank(it, powerShort) },
                        { it.id },
                    ),
                ) ?: break
            val nearest = idleCivs.minByOrNull { ArenaMath.distance(it.x, it.y, target.x, target.y) } ?: break
            idleCivs.remove(nearest)
            if (assignWorkerToBuilding(nearest, target)) {
                staffCounts[target.id] = (staffCounts[target.id] ?: 0) + 1
                assigned++
            }
        }

        // Build 1.0.21: Power deadlock rebalance (move ONE Mine worker -> Reactor/HQ when local Power is 0/short)
        val psNow = computeLocalPowerState(staffCounts)
        if (psNow.produced <= 0 || psNow.used > psNow.produced) {
            val unstaffedPowerBldg = entities
                .filter {
                    it.isAnyPlayerBuilding &&
                        it.staffPriority != StaffPriority.OFF &&
                        maxStaffFor(it) > 0 &&
                        (staffCounts[it.id] ?: 0) == 0 &&
                        (it.buildingType == BuildingType.REACTOR ||
                            it.buildingType == BuildingType.HQ ||
                            it.spriteId == UnitSpriteId.BLDG_POWER_PLANT)
                }
                .minWithOrNull(
                    compareBy<SimEntity>(
                        { if (it.staffPriority == StaffPriority.HIGH) 0 else 1 },
                        { if (it.buildingType == BuildingType.REACTOR || it.spriteId == UnitSpriteId.BLDG_POWER_PLANT) 0 else 1 },
                        { it.id },
                    ),
                )
            if (unstaffedPowerBldg != null) {
                val nonOffMines = entities
                    .filter {
                        it.isAnyPlayerBuilding &&
                            it.buildingType == BuildingType.MINE &&
                            it.staffPriority != StaffPriority.OFF &&
                            (staffCounts[it.id] ?: 0) > 0
                    }
                    .associateBy { it.id }
                val mineWorker = entities
                    .filter {
                        it.alive && it.faction == Faction.UNSC && it.kind == EntityKind.CIVILIAN &&
                            it.manualHoldTimerSec <= 0f &&
                            it.assignedBuildingId != null &&
                            it.assignedBuildingId in nonOffMines.keys
                    }
                    .minWithOrNull(
                        compareBy<SimEntity>(
                            { -(staffCounts[it.assignedBuildingId] ?: 0) }, // Prefer Mine with >1 worker first
                            { ArenaMath.distance(it.x, it.y, unstaffedPowerBldg.x, unstaffedPowerBldg.y) },
                        ),
                    )
                if (mineWorker != null) {
                    val fromId = mineWorker.assignedBuildingId
                    if (assignWorkerToBuilding(mineWorker, unstaffedPowerBldg)) {
                        if (fromId != null) staffCounts[fromId] = ((staffCounts[fromId] ?: 1) - 1).coerceAtLeast(0)
                        staffCounts[unstaffedPowerBldg.id] = (staffCounts[unstaffedPowerBldg.id] ?: 0) + 1
                        assigned++
                        logEvent("STAFF", "Rebalanced Mine worker -> ${unstaffedPowerBldg.displayName} (low Power)")
                    }
                }
            }
        }
        return assigned
    }

    fun staffSelectedOrIdleWithResult(): StaffActionResult {
        if (!canAcceptPlayerOrder()) return StaffActionResult(0, orderBlockedReason())
        val staffCounts = computeStaffCounts().toMutableMap()
        val priorityBuildings = entities
            .filter { it.isAnyPlayerBuilding && maxStaffFor(it) > 0 }
            .sortedWith(
                compareBy<SimEntity>(
                    {
                        when (it.staffPriority) {
                            StaffPriority.HIGH -> 0
                            StaffPriority.NORMAL -> 1
                            StaffPriority.OFF -> 2
                        }
                    },
                    { buildingStaffTier(it.buildingType) },
                    { it.id },
                ),
            )
        val selectedCivs = entities.filter {
            it.selected && it.alive && it.faction == Faction.UNSC && it.kind == EntityKind.CIVILIAN
        }
        val totalCivs = entities.count { it.alive && it.faction == Faction.UNSC && it.kind == EntityKind.CIVILIAN }
        if (totalCivs == 0) {
            return StaffActionResult(0, "NO CIVILIANS — TRAIN AT HQ")
        }
        val hasOpenSlot = priorityBuildings.any { (staffCounts[it.id] ?: 0) < maxStaffFor(it) }
        if (!hasOpenSlot) {
            return StaffActionResult(0, "ALL STAFF SLOTS FULL")
        }

        // Bug 10: If civilians are selected, assign SELECTED civilians first (even if reassigning from another building!)
        val candidates = if (selectedCivs.isNotEmpty()) {
            selectedCivs
        } else {
            entities.filter {
                it.alive && it.faction == Faction.UNSC && it.kind == EntityKind.CIVILIAN &&
                    (it.assignedBuildingId == null || entities.none { b -> b.id == it.assignedBuildingId && b.isAnyPlayerBuilding })
            }
        }
        if (candidates.isEmpty()) {
            return StaffActionResult(0, "NO IDLE CIVS — SELECT A CIV OR USE BUILDING STAFF +")
        }

        var assigned = 0
        for (civ in candidates) {
            val prevId = civ.assignedBuildingId
            val powerShort = isLocalPowerShort(staffCounts)
            val target = priorityBuildings
                .filter { it.id != prevId && (staffCounts[it.id] ?: 0) < maxStaffFor(it) }
                .minByOrNull { b ->
                    val prioTier = when (b.staffPriority) {
                        StaffPriority.HIGH -> 0
                        StaffPriority.NORMAL -> 1
                        StaffPriority.OFF -> 2
                    }
                    prioTier * 100000f + autoStaffOrderRank(b, powerShort) * 10000f + ArenaMath.distance(civ.x, civ.y, b.x, b.y)
                } ?: continue
            if (prevId != null) {
                staffCounts[prevId] = ((staffCounts[prevId] ?: 1) - 1).coerceAtLeast(0)
            }
            if (assignWorkerToBuilding(civ, target)) {
                staffCounts[target.id] = (staffCounts[target.id] ?: 0) + 1
                assigned++
            }
        }
        return if (assigned > 0) {
            val msg = "STAFFED $assigned CIVILIAN(S)"
            logEvent("STAFF", msg)
            StaffActionResult(assigned, msg)
        } else {
            StaffActionResult(0, "SELECTED CIVS ALREADY ASSIGNED — TAP A BUILDING")
        }
    }

    fun autoAssignIdleStaff(): Int = staffSelectedOrIdleWithResult().changed

    /** Bug 10: Building Staff + — assigns nearest idle civilian, or reassigns from another building if none idle. */
    fun staffBuildingPlus(buildingId: Int): StaffActionResult {
        if (!canAcceptPlayerOrder()) return StaffActionResult(0, orderBlockedReason())
        val bldg = entities.firstOrNull { it.id == buildingId && it.isAnyPlayerBuilding }
            ?: return StaffActionResult(0, "BUILDING NOT FOUND")
        val max = maxStaffFor(bldg)
        if (max <= 0) return StaffActionResult(0, "${bldg.displayName.uppercase()} NEEDS NO STAFF")
        val counts = computeStaffCounts()
        val current = counts[bldg.id] ?: 0
        if (current >= max) return StaffActionResult(0, "${bldg.displayName.uppercase()} FULL ($current/$max)")

        val allCivs = entities.filter { it.alive && it.faction == Faction.UNSC && it.kind == EntityKind.CIVILIAN }
        if (allCivs.isEmpty()) return StaffActionResult(0, "NO CIVILIANS — TRAIN AT HQ")

        val idle = allCivs.filter { c ->
            c.assignedBuildingId == null || entities.none { b -> b.id == c.assignedBuildingId && b.isAnyPlayerBuilding }
        }.minByOrNull { ArenaMath.distance(it.x, it.y, bldg.x, bldg.y) }

        val chosen = idle ?: allCivs
            .filter { it.assignedBuildingId != bldg.id }
            .minByOrNull { c ->
                val fromType = entities.firstOrNull { it.id == c.assignedBuildingId }?.buildingType
                val penalty = when (fromType) {
                    BuildingType.MINE -> 8000f
                    BuildingType.REACTOR -> 6000f
                    else -> 0f
                }
                penalty + ArenaMath.distance(c.x, c.y, bldg.x, bldg.y)
            }
            ?: return StaffActionResult(0, "NO OTHER CIVILIANS TO ASSIGN")

        val reassigned = idle == null
        val sourceBldg = if (reassigned) entities.firstOrNull { it.id == chosen.assignedBuildingId } else null
        val restoredAuto = bldg.staffPriority == StaffPriority.OFF
        if (restoredAuto) bldg.staffPriority = StaffPriority.NORMAL
        assignWorkerToBuilding(chosen, bldg)
        val after = (counts[bldg.id] ?: 0) + 1
        val autoTag = if (restoredAuto) " · AUTO ON" else ""
        val msg = if (reassigned && sourceBldg != null) {
            val criticalTag = when (sourceBldg.buildingType) {
                BuildingType.MINE -> " (CRITICAL SUPPLY!)"
                BuildingType.REACTOR -> " (CRITICAL POWER!)"
                BuildingType.HQ -> " (BASE HQ)"
                else -> ""
            }
            "REASSIGNED FROM ${sourceBldg.displayName.uppercase()}$criticalTag -> ${bldg.displayName.uppercase()} ($after/$max)$autoTag"
        } else {
            "ASSIGNED ${chosen.displayName.uppercase()} -> ${bldg.displayName.uppercase()} ($after/$max)$autoTag"
        }
        logEvent("STAFF", msg, isAlert = sourceBldg?.buildingType == BuildingType.MINE || sourceBldg?.buildingType == BuildingType.REACTOR)
        return StaffActionResult(1, msg)
    }

    /**
     * Build 1.0.21: Staff - removes one worker to IDLE (30s HOLD [PH]).
     * Sets AUTO OFF ONLY when setAutoOff == true (long-press Staff - or explicit AUTO OFF toggle).
     */
    fun staffBuildingMinus(buildingId: Int, setAutoOff: Boolean = false): StaffActionResult {
        if (!canAcceptPlayerOrder()) return StaffActionResult(0, orderBlockedReason())
        val bldg = entities.firstOrNull { it.id == buildingId && it.isAnyPlayerBuilding }
            ?: return StaffActionResult(0, "BUILDING NOT FOUND")
        val max = maxStaffFor(bldg)
        val worker = entities.firstOrNull {
            it.alive && it.faction == Faction.UNSC && it.kind == EntityKind.CIVILIAN && it.assignedBuildingId == bldg.id
        } ?: return StaffActionResult(0, "${bldg.displayName.uppercase()} HAS 0 STAFF")

        worker.assignedBuildingId = null
        worker.orderType = OrderType.IDLE
        worker.targetEntityId = null
        worker.manualHoldTimerSec = PlaceholderTuning.CIVILIAN_MANUAL_HOLD_SEC
        worker.targetX = ArenaMath.clampAxis(bldg.x, worldWidth, worker.radius + 12f)
        worker.targetY = ArenaMath.clampAxis(bldg.y + bldg.radius + 24f, worldHeight, worker.radius + 12f)
        if (setAutoOff) {
            bldg.staffPriority = StaffPriority.OFF
        }
        val after = ((computeStaffCounts()[bldg.id]) ?: 0)
        val autoTag = if (bldg.staffPriority == StaffPriority.OFF) " · AUTO OFF" else " · AUTO ON (HOLD 30s)"
        val msg = "UNASSIGNED ${worker.displayName.uppercase()} FROM ${bldg.displayName.uppercase()} ($after/$max)$autoTag"
        logEvent("STAFF", msg)
        return StaffActionResult(-1, msg)
    }

    fun computeStaffCounts(): Map<Int, Int> {
        val aliveBuildings = entities.filter { it.isAnyPlayerBuilding }.map { it.id }.toHashSet()
        val counts = HashMap<Int, Int>()
        for (e in entities) {
            if (!e.alive || e.faction != Faction.UNSC || e.kind != EntityKind.CIVILIAN) continue
            val bid = e.assignedBuildingId ?: continue
            if (bid !in aliveBuildings) continue
            counts[bid] = (counts[bid] ?: 0) + 1
        }
        return counts
    }

    /** Build 1.0.19: Galaxy-wide alive player Habitat count (Frozen, Desert, Jungle, Ring). */
    fun computeTotalGalaxyHabitats(): Int {
        var count = entities.count { it.alive && it.faction == Faction.UNSC && it.buildingType == BuildingType.HABITAT }
        for ((secId, st) in sectorStates) {
            if (secId == activeLocationId) continue
            count += st.entities.count { it.alive && it.faction == Faction.UNSC && it.buildingType == BuildingType.HABITAT }
        }
        return count
    }

    /** Build 1.0.19: Paired diminishing galaxy-wide Habitat cap: Base 6 +7/+7/+6/+6/+5/+5/+4+ (13, 20, 26, 32, 37, 42, 46, 50). */
    fun computeCivilianCap(): Int =
        PlaceholderTuning.BASE_CIVILIAN_CAP + PlaceholderTuning.habitatCapBonusForCount(computeTotalGalaxyHabitats())

    /** Build 1.0.19: Galaxy-wide player civilian count (excludes passive civilians!). */
    fun computeTotalPlayerCivilians(): Int {
        fun isUnscCiv(e: SimEntity): Boolean = e.alive && e.faction == Faction.UNSC && e.kind == EntityKind.CIVILIAN
        var total = 0
        for (e in entities) {
            if (isUnscCiv(e)) total++
            if (e.alive) total += e.embarkedCargo.count(::isUnscCiv)
        }
        for ((secId, st) in sectorStates) {
            if (secId == activeLocationId) continue
            for (e in st.entities) {
                if (isUnscCiv(e)) total++
                if (e.alive) total += e.embarkedCargo.count(::isUnscCiv)
            }
        }
        for (actor in spaceActors) {
            if (actor.alive) total += actor.cargoUnits.count(::isUnscCiv)
        }
        return total
    }

    fun computeTotalQueuedCivilians(): Int {
        var queued = entities.filter { it.isProducer }.sumOf { b -> b.productionQueue.count { it.spec.isCivilian } }
        for ((secId, st) in sectorStates) {
            if (secId == activeLocationId) continue
            queued += st.entities.filter { it.isProducer }.sumOf { b -> b.productionQueue.count { it.spec.isCivilian } }
        }
        return queued
    }

    private fun tickCivilianSpawn(dt: Float) {
        val spawner = entities.firstOrNull {
            it.alive && it.faction == Faction.UNSC &&
                (it.buildingType == BuildingType.HQ || it.buildingType == BuildingType.HABITAT)
        }
        val cap = computeCivilianCap()
        val current = computeTotalPlayerCivilians()
        if (spawner == null || current >= cap) {
            civilianSpawnTimerSec = 0f
            return
        }
        val intervalSec = PlaceholderTuning.civilianSpawnIntervalSec(computeTotalGalaxyHabitats())
        civilianSpawnTimerSec += dt
        if (civilianSpawnTimerSec >= intervalSec) {
            civilianSpawnTimerSec = 0f
            val sx = ArenaMath.clampAxis(spawner.x + (rng.nextFloat() - 0.5f) * 28f, worldWidth, 24f)
            val sy = ArenaMath.clampAxis(spawner.y + spawner.radius + 22f, worldHeight, 24f)
            val civ = spawnCivilian(UnitSpriteId.CIV_WORKER, Faction.UNSC, sx, sy)
            civ.orderType = OrderType.IDLE
            logEvent("POP", "New Civilian arrived at ${spawner.displayName} (${current + 1}/$cap) [PH ${intervalSec.toInt()}s]")
            autoAssignIdleStaffLocal()
        }
    }

    private fun powerPauseRank(bt: BuildingType?): Int = when (bt) {
        BuildingType.AIRPAD -> 0
        BuildingType.VEHICLE_FACTORY -> 1
        BuildingType.BARRACKS -> 2
        BuildingType.MINE -> 3
        BuildingType.TURRET -> 4
        else -> 99 // HQ, Reactor, Habitat stay on
    }

    /**
     * Build 1.0.21: Local-only Power cap state (Used / Cap, never negative).
     * If Used > Cap, pauses ONLY lowest priority consumers: Airpad > Vehicle Factory > Barracks > Mine (then Turret).
     * HQ, Reactor, and Habitat ALWAYS stay on.
     */
    fun computeLocalPowerState(staffCounts: Map<Int, Int> = computeStaffCounts()): LocalPowerState {
        var produced = 0
        var used = 0
        val consumers = mutableListOf<SimEntity>()
        for (e in entities) {
            if (!e.alive || e.faction != Faction.UNSC) continue
            when (e.kind) {
                EntityKind.UNSC_BUILDING -> {
                    val bt = e.buildingType ?: continue
                    val sCount = staffCounts[e.id] ?: 0
                    if (bt.powerDelta > 0) {
                        if (sCount > 0) produced += bt.powerDelta
                    } else if (bt.powerDelta < 0) {
                        used += -bt.powerDelta
                        consumers.add(e)
                    }
                }
                EntityKind.PASSIVE_BUILDING -> {
                    if (e.spriteId == UnitSpriteId.BLDG_POWER_PLANT && (staffCounts[e.id] ?: 0) > 0) {
                        produced += 18
                    }
                }
                else -> Unit
            }
        }
        if (used <= produced) {
            return LocalPowerState(produced = produced, used = used, pausedBuildingIds = emptySet())
        }
        var remainingExcess = used - produced
        val paused = HashSet<Int>()
        val pauseOrder = consumers
            .filter { powerPauseRank(it.buildingType) < 99 }
            .sortedWith(compareBy<SimEntity>({ powerPauseRank(it.buildingType) }, { -it.id }))
        for (b in pauseOrder) {
            if (remainingExcess <= 0) break
            val draw = -(b.buildingType?.powerDelta ?: 0)
            if (draw > 0) {
                paused.add(b.id)
                remainingExcess -= draw
            }
        }
        return LocalPowerState(produced = produced, used = used, pausedBuildingIds = paused)
    }

    /**
     * Build 1.0.21: STRICTLY per-location Power calculation (Used / Cap, never negative).
     * Unstaffed Reactor / HQ produces ZERO Power.
     * Efficiency reflects share of local demand covered (0..1f), while individual pauses use pausedBuildingIds.
     */
    fun computePowerStats(): Triple<Int, Int, Float> {
        val ps = computeLocalPowerState()
        val efficiency = if (ps.used <= 0 || ps.produced >= ps.used) 1f
        else (ps.produced.toFloat() / ps.used.toFloat()).coerceIn(0f, 1f)
        return Triple(ps.produced, ps.used, efficiency)
    }

    fun buildingInactiveReason(bldg: SimEntity, staffCount: Int, isGridPowered: Boolean): String? {
        val maxStaff = maxStaffFor(bldg)
        if (maxStaff > 0 && staffCount <= 0) return "NEED STAFF"
        val bt = bldg.buildingType
        if (bt != null && bt.powerDelta < 0 && !isGridPowered) return "NEED POWER"
        return null
    }

    // ---------- Build 1.0.19 Elite Unit Locks [PH] ----------

    private fun isEliteUnit(spriteId: UnitSpriteId): Boolean =
        spriteId == UnitSpriteId.SPARTAN_II ||
            spriteId == UnitSpriteId.CYCLOPS ||
            spriteId == UnitSpriteId.VULTURE

    private fun computeEffectiveFloodStage(): Pair<Boolean, FloodStage> {
        val ringLoc = strategicLocations.firstOrNull { it.id == SpaceCatalog.ID_RING }
        val ringState = sectorStates[SpaceCatalog.ID_RING]
        val anyFloodDiscovered = strategicLocations.any { it.floodDiscovered && (it.floodBodies > 0 || it.floodNests > 0) } ||
            entities.any { it.isFloodBody || it.isFloodNest }
        val stage = when {
            !anyFloodDiscovered -> FloodStage.FERAL
            activeLocationId == SpaceCatalog.ID_RING -> floodStage
            ringLoc?.floodDiscovered == true -> maxOf(floodStage, ringState?.floodStage ?: FloodStage.FERAL, compareBy { it.ordinal })
            else -> floodStage
        }
        return anyFloodDiscovered to stage
    }

    fun areElitesUnlocked(): Boolean {
        if (simTimeSec >= PlaceholderTuning.ELITE_UNLOCK_TIME_SEC) return true
        val (discovered, stage) = computeEffectiveFloodStage()
        return discovered && stage.ordinal >= FloodStage.HIVE.ordinal
    }

    fun eliteLockReason(): String? {
        if (areElitesUnlocked()) return null
        val remSec = (PlaceholderTuning.ELITE_UNLOCK_TIME_SEC - simTimeSec).coerceAtLeast(0f).toInt()
        val mm = remSec / 60
        val ss = remSec % 60
        return "LOCKED: Hive discovered or %d:%02d [PH]".format(mm, ss)
    }

    fun eliteLockShortReason(): String? {
        if (areElitesUnlocked()) return null
        val remSec = (PlaceholderTuning.ELITE_UNLOCK_TIME_SEC - simTimeSec).coerceAtLeast(0f).toInt()
        val mm = remSec / 60
        val ss = remSec % 60
        return "Hive or %d:%02d [PH]".format(mm, ss)
    }

    // ---------- Event-Driven Flood Mass & Wave Launcher (LOCKED RULE) ----------

    fun canSpawnPureForm(stage: FloodStage = floodStage): Boolean =
        stage.ordinal >= FloodStage.HIVE.ordinal

    fun recordConsumedHost(count: Int = 1) {
        if (count <= 0) return
        consumedHostCount += count
        updateFloodStageFromMass()
    }

    fun addFloodMassFromEvent(amount: Int, reasonTag: String, hostsConsumed: Int = 0) {
        if (amount <= 0) return
        if (hostsConsumed > 0) consumedHostCount += hostsConsumed
        floodMass += amount
        podLaunchMass += amount
        totalMassEarned += amount
        updateFloodStageFromMass()
        logEvent(reasonTag, "+$amount Paratelevore Mass (wave $floodMass/${PlaceholderTuning.WAVE_MASS_THRESHOLD}, hosts $consumedHostCount)", isFlood = true)
        while (floodMass >= PlaceholderTuning.WAVE_MASS_THRESHOLD) {
            val nest = entities.firstOrNull { it.isFloodNest } ?: break
            floodMass -= PlaceholderTuning.WAVE_MASS_THRESHOLD
            wavesLaunched++
            launchWaveFromNest(nest)
        }
        // Build 1.0.14 [PH]: Space pods launch ONLY at Hive+ stage AND podLaunchMass >= POD_LAUNCH_MASS_THRESHOLD!
        while (floodStage.ordinal >= FloodStage.HIVE.ordinal &&
            podLaunchMass >= PlaceholderTuning.POD_LAUNCH_MASS_THRESHOLD
        ) {
            if (!entities.any { it.isFloodNest }) break
            podLaunchMass -= PlaceholderTuning.POD_LAUNCH_MASS_THRESHOLD
            if (isBackgroundTick || activeLocationId == SpaceCatalog.ID_RING || strategicLocations.any { it.owner == LocationOwner.FLOOD_HELD }) {
                launchFloodSpaceEventFromHeldLocation()
            }
        }
    }

    private fun updateFloodStageFromMass() {
        val next = when {
            totalMassEarned >= FloodStage.COORDINATED.massThreshold &&
                consumedHostCount >= FloodStage.COORDINATED.consumedThreshold -> FloodStage.COORDINATED
            totalMassEarned >= FloodStage.PROTO_GRAVEMIND.massThreshold &&
                consumedHostCount >= FloodStage.PROTO_GRAVEMIND.consumedThreshold -> FloodStage.PROTO_GRAVEMIND
            totalMassEarned >= FloodStage.HIVE.massThreshold &&
                consumedHostCount >= FloodStage.HIVE.consumedThreshold -> FloodStage.HIVE
            else -> FloodStage.FERAL
        }
        if (next != floodStage) {
            floodStage = next
            logEvent("STAGE", "The Paratelevore evolved to ${next.label.uppercase()} (Mass: $totalMassEarned, hosts: $consumedHostCount)", isFlood = true, isAlert = true)
        }
    }

    private fun launchWaveFromNest(nest: SimEntity) {
        val baseAngle = rng.nextFloat() * 360f
        val spawns = when (floodStage) {
            FloodStage.FERAL -> listOf(
                EntityKind.FLOOD_INFECTION,
                EntityKind.FLOOD_INFECTION,
                EntityKind.FLOOD_COMBAT,
                EntityKind.FLOOD_CARRIER,
            )
            FloodStage.HIVE -> listOf(
                EntityKind.FLOOD_INFECTION,
                EntityKind.FLOOD_COMBAT,
                EntityKind.FLOOD_PURE_FORM,
                EntityKind.FLOOD_CARRIER,
            )
            FloodStage.PROTO_GRAVEMIND -> listOf(
                EntityKind.FLOOD_COMBAT,
                EntityKind.FLOOD_PURE_FORM,
                EntityKind.FLOOD_PURE_FORM,
                EntityKind.FLOOD_CARRIER,
            )
            FloodStage.COORDINATED -> listOf(
                EntityKind.FLOOD_PURE_FORM,
                EntityKind.FLOOD_PURE_FORM,
                EntityKind.FLOOD_CARRIER,
                EntityKind.FLOOD_JUGGERNAUT,
            )
        }
        spawns.forEachIndexed { idx, kind ->
            val a = Math.toRadians((baseAngle + idx * 55f).toDouble())
            val sx = nest.x + cos(a).toFloat() * (nest.radius + 22f)
            val sy = nest.y + sin(a).toFloat() * (nest.radius + 22f)
            val unit = spawnFloodUnit(kind, sx, sy)
            val waveSeekRange = if (floodStage == FloodStage.FERAL) PlaceholderTuning.FLOOD_HUNT_RANGE else worldWidth
            val target = findNearestTargetForFlood(unit, maxRange = waveSeekRange)
            if (target != null) {
                unit.orderType = OrderType.ATTACK
                unit.targetEntityId = target.id
                unit.targetX = target.x
                unit.targetY = target.y
            }
        }
        // Creep corruption patch outward slightly on each wave event (NO idle timer!)
        val cAng = Math.toRadians(baseAngle.toDouble())
        corruptionPatches.add(
            CorruptionPatch(
                x = ArenaMath.clampAxis(nest.x + cos(cAng).toFloat() * (140f + wavesLaunched * 28f), worldWidth, 64f),
                y = ArenaMath.clampAxis(nest.y + sin(cAng).toFloat() * (140f + wavesLaunched * 28f), worldHeight, 64f),
                radius = 120f + rng.nextFloat() * 65f,
                intensity = 0.65f,
                seed = 700 + wavesLaunched * 31,
            ),
        )
        if (corruptionPatches.size > 28) corruptionPatches.removeAt(4)
        bursts.add(BurstEffect(nest.x, nest.y, 92f, 0xFF7BE83AL, 0.58f, 0.58f))
        logEvent("WAVE", "Wave #$wavesLaunched (${floodStage.label}) launched from consumption/attack Mass!", isFlood = true, isAlert = true)
    }

    // ---------- Space Strategic Layer (4 Wrapped Destinations + Full Unified RTS Space Controls) ----------

    private fun spawnStartingSpaceFleet() {
        val jungle = strategicLocations.firstOrNull { it.id == activeLocationId } ?: return
        val ring = strategicLocations.firstOrNull { it.id == floodStartRingId }
        fleetCargoPreview = null

        // Starting UNSC Transport (Phoenix) gently patrolling Jungle Planet orbit — honest empty bay
        val transport = SpaceActor(
            id = nextSpaceActorId++,
            kind = SpaceActorKind.UNSC_TRANSPORT,
            faction = Faction.UNSC,
            label = "CDF Transport",
            x = WrapMath.wrap(jungle.x - 95f, SpaceCatalog.SPACE_WIDTH),
            y = WrapMath.wrap(jungle.y - 55f, SpaceCatalog.SPACE_HEIGHT),
            originId = jungle.id,
            targetId = jungle.id,
            spriteId = UnitSpriteId.PHOENIX,
            cargoSummary = "Empty bay",
            hp = 290f,
            maxHp = 290f,
            damage = 16f,
            attackRange = 160f,
            fireInterval = 0.9f,
            orderType = SpaceOrderType.PATROL,
            patrolAnchorX = WrapMath.wrap(jungle.x - 95f, SpaceCatalog.SPACE_WIDTH),
            patrolAnchorY = WrapMath.wrap(jungle.y - 55f, SpaceCatalog.SPACE_HEIGHT),
            targetX = WrapMath.wrap(jungle.x + 85f, SpaceCatalog.SPACE_WIDTH),
            targetY = WrapMath.wrap(jungle.y + 65f, SpaceCatalog.SPACE_HEIGHT),
            controlGroup = 1,
            speed = 76f,
            radius = 28f,
            isPersistentShip = true,
        )
        // Starting UNSC Escort (Paris Frigate) actively escorting the Transport
        val escort = SpaceActor(
            id = nextSpaceActorId++,
            kind = SpaceActorKind.UNSC_ESCORT,
            faction = Faction.UNSC,
            label = "CDF Escort",
            x = WrapMath.wrap(jungle.x - 30f, SpaceCatalog.SPACE_WIDTH),
            y = WrapMath.wrap(jungle.y - 105f, SpaceCatalog.SPACE_HEIGHT),
            originId = jungle.id,
            targetId = jungle.id,
            spriteId = UnitSpriteId.PARIS,
            strikePower = 4,
            hp = 320f,
            maxHp = 320f,
            damage = 34f,
            attackRange = 200f,
            fireInterval = 0.65f,
            orderType = SpaceOrderType.ESCORT,
            escortTargetId = transport.id,
            controlGroup = 1,
            speed = 104f,
            radius = 28f,
            isPersistentShip = true,
        )
        spaceActors.add(transport)
        spaceActors.add(escort)
        fleetSpriteIds.add(UnitSpriteId.PARIS)
        fleetSpriteIds.add(UnitSpriteId.PHOENIX)
        playerSpaceVehicles = fleetSpriteIds.size

        // Two feral Flood Spore Pods patrolling hidden near Ring Installation (undetected until player scouts!)
        if (ring != null) {
            listOf(-120f to -30f, 115f to 45f).forEachIndexed { idx, (ox, oy) ->
                val ax = WrapMath.wrap(ring.x + ox, SpaceCatalog.SPACE_WIDTH)
                val ay = WrapMath.wrap(ring.y + oy, SpaceCatalog.SPACE_HEIGHT)
                spaceActors.add(
                    SpaceActor(
                        id = nextSpaceActorId++,
                        kind = SpaceActorKind.FLOOD_POD,
                        faction = Faction.FLOOD,
                        label = "Feeding Ring Spore Pod ${idx + 1}",
                        x = ax,
                        y = ay,
                        originId = ring.id,
                        targetId = ring.id,
                        spriteId = UnitSpriteId.FLOOD_INFECTION,
                        hp = 105f,
                        maxHp = 105f,
                        damage = 12f,
                        attackRange = 135f,
                        fireInterval = 0.95f,
                        orderType = SpaceOrderType.PATROL,
                        patrolAnchorX = ax,
                        patrolAnchorY = ay,
                        targetX = WrapMath.wrap(ring.x - ox * 0.85f, SpaceCatalog.SPACE_WIDTH),
                        targetY = WrapMath.wrap(ring.y - oy * 0.85f, SpaceCatalog.SPACE_HEIGHT),
                        speed = 54f,
                        radius = 24f,
                        isPersistentShip = true,
                        detectedByPlayer = false,
                    ),
                )
            }
        }
    }

    fun selectSpaceActorAt(wx: Float, wy: Float, extraTapTolerance: Float = 30f): SpaceActor? {
        if (!canAcceptPlayerOrder()) return null
        val hit = spaceActors
            .filter { it.alive && it.faction == Faction.UNSC }
            .minByOrNull { WrapMath.distance(wx, wy, it.x, it.y, SpaceCatalog.SPACE_WIDTH, SpaceCatalog.SPACE_HEIGHT) }
            ?.takeIf { WrapMath.distance(wx, wy, it.x, it.y, SpaceCatalog.SPACE_WIDTH, SpaceCatalog.SPACE_HEIGHT) <= it.radius + extraTapTolerance }
        spaceActors.forEach { it.selected = false }
        if (hit != null) hit.selected = true
        return hit
    }

    /** Build 1.0.27: Selects an exact alive UNSC ship resolved by screen-space hit-testing. */
    fun selectSpaceActorById(actorId: Int): SpaceActor? {
        if (!canAcceptPlayerOrder()) return null
        val hit = spaceActors.firstOrNull { it.id == actorId && it.alive && it.faction == Faction.UNSC }
        spaceActors.forEach { it.selected = false }
        if (hit != null) hit.selected = true
        return hit
    }

    /**
     * Build 1.0.27: Authoritative eligibility rule for landing a space transport on a planet.
     * Escorts, dead ships, non-persistent actors, and active locked convoys are NEVER eligible.
     */
    fun isTransportEligibleToLand(actor: SpaceActor): Boolean =
        actor.alive &&
            actor.faction == Faction.UNSC &&
            actor.isPersistentShip &&
            actor.kind == SpaceActorKind.UNSC_TRANSPORT &&
            !actor.isConvoyDelivery

    /**
     * Build 1.0.21: Preserves exact dragged direction & span in Space.
     * Wide boxes (> half Space width/height) NEVER flip to wrap the opposite direction.
     */
    fun selectSpaceBox(wx1: Float, wy1: Float, wx2: Float, wy2: Float): Int {
        if (!canAcceptPlayerOrder()) return 0
        val w = SpaceCatalog.SPACE_WIDTH
        val h = SpaceCatalog.SPACE_HEIGHT
        val minX = min(wx1, wx2) - 22f
        val maxX = max(wx1, wx2) + 22f
        val minY = min(wy1, wy2) - 22f
        val maxY = max(wy1, wy2) + 22f
        val widthSpan = maxX - minX
        val heightSpan = maxY - minY
        var count = 0
        spaceActors.forEach { a ->
            val insideX = widthSpan >= w || WrapMath.wrap(a.x - minX, w) <= widthSpan
            val insideY = heightSpan >= h || WrapMath.wrap(a.y - minY, h) <= heightSpan
            val inside = a.alive && a.faction == Faction.UNSC && insideX && insideY
            a.selected = inside
            if (inside) count++
        }
        return count
    }

    fun selectAllSpaceFleet(): Int {
        if (!canAcceptPlayerOrder()) return 0
        var count = 0
        spaceActors.forEach { a ->
            val sel = a.alive && a.faction == Faction.UNSC
            a.selected = sel
            if (sel) count++
        }
        return count
    }

    fun clearSpaceSelection() {
        if (!canAcceptPlayerOrder()) return
        spaceActors.forEach { it.selected = false }
    }

    fun assignSpaceControlGroup(group: Int): Int {
        if (!canAcceptPlayerOrder()) return 0
        if (group !in 1..2) return 0
        val selected = spaceActors.filter { it.alive && it.faction == Faction.UNSC && it.selected }
        if (selected.isEmpty()) return 0
        spaceActors.filter { it.controlGroup == group }.forEach { it.controlGroup = null }
        selected.forEach { it.controlGroup = group }
        return selected.size
    }

    fun selectSpaceGroup(group: Int): Int {
        if (!canAcceptPlayerOrder()) return 0
        var count = 0
        spaceActors.forEach { a ->
            val match = a.alive && a.faction == Faction.UNSC && a.controlGroup == group
            a.selected = match
            if (match) count++
        }
        return count
    }

    /** Build 1.0.24: Clear lock message for an active paid convoy ship. */
    fun convoyLockReason(actor: SpaceActor): String {
        val destName = strategicLocations.firstOrNull { it.id == actor.targetLocationId }?.name
            ?: strategicLocations.firstOrNull { it.id == actor.targetId }?.name
            ?: "paid destination"
        return "CONVOY LOCKED TO ${destName.uppercase()} — REDIRECT BLOCKED"
    }

    /** Build 1.0.24: Returns lock message if any currently selected ship is a locked paid convoy. */
    fun lockedConvoyReasonForSelected(): String? =
        spaceActors.firstOrNull { it.alive && it.faction == Faction.UNSC && it.selected && it.isConvoyDelivery }
            ?.let(::convoyLockReason)

    /** Build 1.0.27: Issues ATTACK against an exact enemy resolved by screen-space hit-testing. */
    fun issueSpaceOrderAtEnemy(enemyActorId: Int): String? {
        if (!canAcceptPlayerOrder()) return orderBlockedReason()
        val rawSelected = spaceActors.filter { it.alive && it.faction == Faction.UNSC && it.selected }
        if (rawSelected.isEmpty()) return null
        val lockedMsg = rawSelected.firstOrNull { it.isConvoyDelivery }?.let(::convoyLockReason)
        val selected = rawSelected.filterNot { it.isConvoyDelivery }
        if (selected.isEmpty()) {
            val locked = rawSelected.first()
            addSpaceAlert(locked.targetLocationId ?: locked.targetId, lockedMsg ?: "Convoy destination locked", isFlood = false)
            return lockedMsg
        }
        val enemy = spaceActors.firstOrNull { it.id == enemyActorId && it.alive && it.faction == Faction.FLOOD && it.detectedByPlayer }
            ?: return null
        selected.forEach { s ->
            s.orderType = SpaceOrderType.ATTACK
            s.targetActorId = enemy.id
            s.targetLocationId = null
            s.escortTargetId = null
            s.targetX = enemy.x
            s.targetY = enemy.y
        }
        spaceBursts.add(SpaceBurstEffect(enemy.x, enemy.y, 34f, 0xFFE05246L, 0.4f, 0.4f))
        return "FLEET: ATTACK ${enemy.kind.label.uppercase()}" + (lockedMsg?.let { " ($it)" } ?: "")
    }

    fun issueSpaceOrderAt(wx: Float, wy: Float, extraTapTolerance: Float = 32f): String? {
        if (!canAcceptPlayerOrder()) return orderBlockedReason()
        val rawSelected = spaceActors.filter { it.alive && it.faction == Faction.UNSC && it.selected }
        if (rawSelected.isEmpty()) return null
        val lockedMsg = rawSelected.firstOrNull { it.isConvoyDelivery }?.let(::convoyLockReason)
        val selected = rawSelected.filterNot { it.isConvoyDelivery }
        if (selected.isEmpty()) {
            val locked = rawSelected.first()
            addSpaceAlert(locked.targetLocationId ?: locked.targetId, lockedMsg ?: "Convoy destination locked", isFlood = false)
            return lockedMsg
        }
        val tx = WrapMath.wrap(wx, SpaceCatalog.SPACE_WIDTH)
        val ty = WrapMath.wrap(wy, SpaceCatalog.SPACE_HEIGHT)

        val tappedEnemy = spaceActors
            .filter { it.alive && it.faction == Faction.FLOOD }
            .minByOrNull { WrapMath.distance(tx, ty, it.x, it.y, SpaceCatalog.SPACE_WIDTH, SpaceCatalog.SPACE_HEIGHT) }
            ?.takeIf { WrapMath.distance(tx, ty, it.x, it.y, SpaceCatalog.SPACE_WIDTH, SpaceCatalog.SPACE_HEIGHT) <= it.radius + extraTapTolerance }

        if (tappedEnemy != null) {
            selected.forEach { s ->
                s.orderType = SpaceOrderType.ATTACK
                s.targetActorId = tappedEnemy.id
                s.targetLocationId = null
                s.escortTargetId = null
                s.targetX = tappedEnemy.x
                s.targetY = tappedEnemy.y
            }
            spaceBursts.add(SpaceBurstEffect(tappedEnemy.x, tappedEnemy.y, 34f, 0xFFE05246L, 0.4f, 0.4f))
            return "FLEET: ATTACK ${tappedEnemy.kind.label.uppercase()}" + (lockedMsg?.let { " ($it)" } ?: "")
        }

        val tappedWorld = strategicLocations
            .minByOrNull { WrapMath.distance(tx, ty, it.x, it.y, SpaceCatalog.SPACE_WIDTH, SpaceCatalog.SPACE_HEIGHT) }
            ?.takeIf { WrapMath.distance(tx, ty, it.x, it.y, SpaceCatalog.SPACE_WIDTH, SpaceCatalog.SPACE_HEIGHT) <= 68f }

        if (tappedWorld != null) {
            val isHostile = tappedWorld.owner == LocationOwner.FLOOD_HELD || (tappedWorld.floodBodies > 0 && tappedWorld.id != activeLocationId)
            selected.forEach { s ->
                s.orderType = if (isHostile && s.kind == SpaceActorKind.UNSC_ESCORT) SpaceOrderType.ATTACK else SpaceOrderType.DOCK
                s.targetActorId = null
                s.escortTargetId = null
                s.targetLocationId = tappedWorld.id
                s.targetX = tappedWorld.x
                s.targetY = tappedWorld.y
            }
            selectedLocationId = tappedWorld.id
            spaceBursts.add(SpaceBurstEffect(tappedWorld.x, tappedWorld.y, 44f, if (isHostile) 0xFFE05246L else 0xFF5FA8D3L, 0.45f, 0.45f))
            val base = if (isHostile) "FLEET: ENGAGE ${tappedWorld.name.uppercase()}" else "FLEET: DOCK AT ${tappedWorld.name.uppercase()}"
            return base + (lockedMsg?.let { " ($it)" } ?: "")
        }

        return orderSpaceMove(tx, ty)
    }

    fun orderSpaceMove(wx: Float, wy: Float): String {
        if (!canAcceptPlayerOrder()) return orderBlockedReason()
        val rawSelected = spaceActors.filter { it.alive && it.faction == Faction.UNSC && it.selected }
        if (rawSelected.isEmpty()) return "NO SHIPS SELECTED"
        val lockedMsg = rawSelected.firstOrNull { it.isConvoyDelivery }?.let(::convoyLockReason)
        val selected = rawSelected.filterNot { it.isConvoyDelivery }
        if (selected.isEmpty()) return lockedMsg ?: "CONVOY LOCKED — REDIRECT BLOCKED"
        val tx = WrapMath.wrap(wx, SpaceCatalog.SPACE_WIDTH)
        val ty = WrapMath.wrap(wy, SpaceCatalog.SPACE_HEIGHT)
        selected.forEachIndexed { idx, s ->
            val ox = if (selected.size > 1) ((idx % 3) - 1f) * 44f else 0f
            val oy = if (selected.size > 1) (idx / 3) * 44f else 0f
            s.orderType = SpaceOrderType.MOVE
            s.targetActorId = null
            s.targetLocationId = null
            s.escortTargetId = null
            s.targetX = WrapMath.wrap(tx + ox, SpaceCatalog.SPACE_WIDTH)
            s.targetY = WrapMath.wrap(ty + oy, SpaceCatalog.SPACE_HEIGHT)
        }
        spaceBursts.add(SpaceBurstEffect(tx, ty, 32f, 0xFFB4CC82L, 0.4f, 0.4f))
        return "FLEET: MOVE" + (lockedMsg?.let { " ($it)" } ?: "")
    }

    fun orderSpaceAttackNearest(): Boolean {
        if (!canAcceptPlayerOrder()) return false
        val selected = spaceActors.filter { it.alive && it.faction == Faction.UNSC && it.selected && !it.isConvoyDelivery }
        if (selected.isEmpty()) return false
        val first = selected.first()
        val enemy = spaceActors
            .filter { it.alive && it.faction == Faction.FLOOD }
            .minByOrNull { WrapMath.distance(first.x, first.y, it.x, it.y, SpaceCatalog.SPACE_WIDTH, SpaceCatalog.SPACE_HEIGHT) }
        if (enemy != null) {
            selected.forEach { s ->
                s.orderType = SpaceOrderType.ATTACK
                s.targetActorId = enemy.id
                s.targetLocationId = null
                s.escortTargetId = null
                s.targetX = enemy.x
                s.targetY = enemy.y
            }
            addSpaceAlert(enemy.targetId, "Fleet engaging ${enemy.kind.label}!", isFlood = false)
            return true
        }
        val hostileWorld = strategicLocations.firstOrNull { it.floodBodies > 0 || it.floodNests > 0 } ?: return false
        selected.forEach { s ->
            s.orderType = SpaceOrderType.ATTACK
            s.targetActorId = null
            s.targetLocationId = hostileWorld.id
            s.escortTargetId = null
            s.targetX = hostileWorld.x
            s.targetY = hostileWorld.y
        }
        return true
    }

    fun orderSpaceHold(): Boolean {
        if (!canAcceptPlayerOrder()) return false
        val selected = spaceActors.filter { it.alive && it.faction == Faction.UNSC && it.selected && !it.isConvoyDelivery }
        if (selected.isEmpty()) return false
        selected.forEach { s ->
            s.orderType = SpaceOrderType.HOLD
            s.targetActorId = null
            s.targetLocationId = null
            s.escortTargetId = null
            s.targetX = s.x
            s.targetY = s.y
        }
        return true
    }

    fun orderSpacePatrol(wx: Float, wy: Float): Boolean {
        if (!canAcceptPlayerOrder()) return false
        val selected = spaceActors.filter { it.alive && it.faction == Faction.UNSC && it.selected && !it.isConvoyDelivery }
        if (selected.isEmpty()) return false
        val tx = WrapMath.wrap(wx, SpaceCatalog.SPACE_WIDTH)
        val ty = WrapMath.wrap(wy, SpaceCatalog.SPACE_HEIGHT)
        selected.forEachIndexed { idx, s ->
            val off = if (selected.size > 1) idx * 28f - 14f else 0f
            s.orderType = SpaceOrderType.PATROL
            s.patrolAnchorX = s.x
            s.patrolAnchorY = s.y
            s.patrolForward = true
            s.targetActorId = null
            s.targetLocationId = null
            s.escortTargetId = null
            s.targetX = WrapMath.wrap(tx + off, SpaceCatalog.SPACE_WIDTH)
            s.targetY = WrapMath.wrap(ty + off * 0.5f, SpaceCatalog.SPACE_HEIGHT)
        }
        spaceBursts.add(SpaceBurstEffect(tx, ty, 30f, 0xFF7BE8F8L, 0.4f, 0.4f))
        return true
    }

    fun orderSpaceEscort(targetActorId: Int? = null): Boolean {
        if (!canAcceptPlayerOrder()) return false
        val selected = spaceActors.filter { it.alive && it.faction == Faction.UNSC && it.selected && !it.isConvoyDelivery }
        if (selected.isEmpty()) return false
        val selectedIds = selected.map { it.id }.toSet()
        val escortTarget = if (targetActorId != null) {
            spaceActors.firstOrNull { it.id == targetActorId && it.alive && it.faction == Faction.UNSC }
        } else {
            spaceActors.firstOrNull { it.alive && it.faction == Faction.UNSC && it.id !in selectedIds && it.kind == SpaceActorKind.UNSC_TRANSPORT }
                ?: spaceActors.firstOrNull { it.alive && it.faction == Faction.UNSC && it.id !in selectedIds }
        } ?: return false
        selected.forEach { s ->
            if (s.id != escortTarget.id) {
                s.orderType = SpaceOrderType.ESCORT
                s.escortTargetId = escortTarget.id
                s.targetActorId = null
                s.targetLocationId = null
            }
        }
        return true
    }

    fun orderSpaceDockAt(locationId: String): Boolean {
        if (!canAcceptPlayerOrder()) return false
        val selected = spaceActors.filter { it.alive && it.faction == Faction.UNSC && it.selected && !it.isConvoyDelivery }
        val loc = strategicLocations.firstOrNull { it.id == locationId } ?: return false
        if (selected.isEmpty()) return false
        selected.forEach { s ->
            s.orderType = SpaceOrderType.DOCK
            s.targetLocationId = loc.id
            s.targetActorId = null
            s.escortTargetId = null
            s.targetX = loc.x
            s.targetY = loc.y
        }
        return true
    }

    fun setSpaceRallyPoint(locationId: String, wx: Float, wy: Float): Boolean {
        if (!canAcceptPlayerOrder()) return false
        val loc = strategicLocations.firstOrNull { it.id == locationId } ?: return false
        loc.rallyX = WrapMath.wrap(wx, SpaceCatalog.SPACE_WIDTH)
        loc.rallyY = WrapMath.wrap(wy, SpaceCatalog.SPACE_HEIGHT)
        spaceBursts.add(SpaceBurstEffect(loc.rallyX, loc.rallyY, 28f, 0xFFF2B63DL, 0.45f, 0.45f))
        return true
    }

    fun launchFloodSpaceEventFromHeldLocation(forceKind: SpaceActorKind? = null): Boolean {
        val held = strategicLocations.filter { it.owner == LocationOwner.FLOOD_HELD }
        val origin = held.randomOrNull(rng)
            ?: strategicLocations.firstOrNull { it.id == SpaceCatalog.ID_RING && it.floodNests > 0 }
            ?: strategicLocations.firstOrNull { it.floodNests > 0 }
            ?: return false
        val target = strategicLocations
            .filter { it.id != origin.id && it.owner != LocationOwner.FLOOD_HELD }
            .minByOrNull {
                if (it.id == SpaceCatalog.ID_JUNGLE) 0f
                else WrapMath.distance(origin.x, origin.y, it.x, it.y, SpaceCatalog.SPACE_WIDTH, SpaceCatalog.SPACE_HEIGHT)
            }
            ?: return false
        val kind = forceKind ?: when (floodStage) {
            FloodStage.COORDINATED -> if (rng.nextBoolean()) SpaceActorKind.FLOOD_CARRIER else SpaceActorKind.FLOOD_SPORE
            FloodStage.PROTO_GRAVEMIND -> if (rng.nextBoolean()) SpaceActorKind.FLOOD_INFECTED_SHIP else SpaceActorKind.FLOOD_SPORE
            else -> if (rng.nextBoolean()) SpaceActorKind.FLOOD_POD else SpaceActorKind.FLOOD_SPORE
        }
        val (hp, dmg, range) = when (kind) {
            SpaceActorKind.FLOOD_CARRIER -> Triple(280f, 30f, 175f)
            SpaceActorKind.FLOOD_INFECTED_SHIP -> Triple(210f, 24f, 165f)
            SpaceActorKind.FLOOD_SPORE -> Triple(120f, 14f, 130f)
            else -> Triple(95f, 12f, 120f)
        }
        val startDetected = origin.floodDiscovered
        val actor = SpaceActor(
            id = nextSpaceActorId++,
            kind = kind,
            faction = Faction.FLOOD,
            label = "${kind.label} -> ${target.name}",
            x = origin.x,
            y = origin.y,
            originId = origin.id,
            targetId = target.id,
            progress = 0f,
            spriteId = if (kind == SpaceActorKind.FLOOD_POD || kind == SpaceActorKind.FLOOD_SPORE) UnitSpriteId.FLOOD_INFECTION else UnitSpriteId.CIV_FREIGHTER,
            hp = hp,
            maxHp = hp,
            damage = dmg,
            attackRange = range,
            orderType = SpaceOrderType.DOCK,
            targetLocationId = target.id,
            targetX = target.x,
            targetY = target.y,
            speed = when (kind) {
                SpaceActorKind.FLOOD_POD -> 90f
                SpaceActorKind.FLOOD_INFECTED_SHIP -> 72f
                SpaceActorKind.FLOOD_SPORE -> 62f
                else -> 54f
            },
            detectedByPlayer = startDetected,
        )
        spaceActors.add(actor)
        // Bug 41: Alert ONLY when already discovered or when detected later by relay/fleet vision!
        if (startDetected) {
            addSpaceAlert(target.id, "${origin.name} launched ${kind.label} toward ${target.name}", isFlood = true)
            target.hasAlert = true
            target.alertText = "Incoming ${kind.label}!"
        }
        return true
    }

    fun selectStrategicLocation(locationId: String?) {
        if (!canAcceptPlayerOrder()) return
        selectedLocationId = locationId
    }

    fun isFleetPresentAt(locationId: String): Boolean {
        val dest = strategicLocations.firstOrNull { it.id == locationId } ?: return false
        return spaceActors.any { a ->
            a.alive && a.faction == Faction.UNSC && a.isPersistentShip &&
                (a.kind == SpaceActorKind.UNSC_ESCORT || a.kind == SpaceActorKind.UNSC_TRANSPORT) &&
                WrapMath.distance(a.x, a.y, dest.x, dest.y, SpaceCatalog.SPACE_WIDTH, SpaceCatalog.SPACE_HEIGHT) <= PlaceholderTuning.FLEET_ARRIVAL_RADIUS
        }
    }

    /** Bug 27 / Build 1.0.24: Order unlocked escort/transport fleet to fly to destination (locked convoys excluded). */
    fun orderFleetToLocation(locationId: String): Boolean {
        if (!canAcceptPlayerOrder()) return false
        val dest = strategicLocations.firstOrNull { it.id == locationId } ?: return false
        val eligibleShips = spaceActors.filter {
            it.alive && it.faction == Faction.UNSC && it.isPersistentShip &&
                (it.kind == SpaceActorKind.UNSC_ESCORT || it.kind == SpaceActorKind.UNSC_TRANSPORT)
        }
        val ships = eligibleShips.filterNot { it.isConvoyDelivery }
        if (ships.isEmpty()) {
            eligibleShips.firstOrNull { it.isConvoyDelivery }?.let { locked ->
                addSpaceAlert(dest.id, convoyLockReason(locked), isFlood = false)
            }
            return false
        }
        ships.forEach { s ->
            s.orderType = SpaceOrderType.DOCK
            s.targetLocationId = dest.id
            s.targetActorId = null
            s.escortTargetId = null
            s.targetX = dest.x
            s.targetY = dest.y
        }
        selectedLocationId = dest.id
        spaceBursts.add(SpaceBurstEffect(dest.x, dest.y, 44f, 0xFF5FA8D3L, 0.45f, 0.45f))
        val lockedNote = eligibleShips.firstOrNull { it.isConvoyDelivery }?.let { " (${convoyLockReason(it)})" }.orEmpty()
        addSpaceAlert(dest.id, "Fleet en route to ${dest.name} — wait for arrival to land$lockedNote", isFlood = false)
        return true
    }

    private fun formatCargoManifest(units: List<SimEntity>): String {
        if (units.isEmpty()) return "Empty bay"
        val names = units.groupBy { it.displayName }.entries.joinToString(", ") { (k, v) ->
            if (v.size > 1) "${v.size}× $k" else k
        }
        return "Embarked (${units.size}): $names"
    }

    private fun deliverCargoToLocation(loc: StrategicLocation, cargo: List<SimEntity>) {
        if (cargo.isEmpty()) return
        val dropFn: () -> Unit = {
            val dropBaseX = hqPos.first - 68f
            val dropBaseY = hqPos.second - 96f
            cargo.forEachIndexed { idx, u ->
                val dx = dropBaseX + (idx % 3) * 38f
                val dy = dropBaseY - (idx / 3) * 38f
                val cx = ArenaMath.clampAxis(dx, worldWidth, u.radius + 16f)
                val cy = ArenaMath.clampAxis(dy, worldHeight, u.radius + 16f)
                entities.add(
                    u.copy(
                        x = cx,
                        y = cy,
                        alive = true,
                        selected = false,
                        orderType = OrderType.IDLE,
                        targetEntityId = null,
                        escortTargetId = null,
                        assignedBuildingId = null,
                    ),
                )
            }
            if (loc.id == activeLocationId) {
                bursts.add(BurstEffect(dropBaseX, dropBaseY, 64f, 0xFF7BE8F8L, 0.5f, 0.5f))
                logEvent("CONVOY", "Delivered ${cargo.size} unit(s) to ${loc.name}: ${formatCargoManifest(cargo)}")
            }
        }
        if (loc.id == activeLocationId) {
            dropFn()
            syncActiveLocationStats()
        } else {
            val targetState = sectorStates.getOrPut(loc.id) { createInitialColonySectorState(loc) }
            runInSectorState(targetState, suppressLogs = true, background = true) {
                dropFn()
            }
            loc.passiveCivilians = targetState.entities.count { it.alive && it.kind == EntityKind.CIVILIAN }
        }
    }

    /** Bug 27 / Build 1.0.17 / 1.0.23: Honest cargo summary from local UNSC transport at destination only (preferring loaded bay, no remote fallbacks). */
    fun actualFleetCargoSummaryAt(locationId: String): String {
        val dest = strategicLocations.firstOrNull { it.id == locationId } ?: return "No transport at destination"
        val localTransports = spaceActors.filter {
            it.alive && it.faction == Faction.UNSC && it.isPersistentShip &&
                it.kind == SpaceActorKind.UNSC_TRANSPORT &&
                WrapMath.distance(it.x, it.y, dest.x, dest.y, SpaceCatalog.SPACE_WIDTH, SpaceCatalog.SPACE_HEIGHT) <= PlaceholderTuning.FLEET_ARRIVAL_RADIUS
        }
        if (localTransports.isEmpty()) return "No transport at destination"
        val chosen = localTransports.firstOrNull { it.cargoUnits.isNotEmpty() } ?: localTransports.first()
        return formatCargoManifest(chosen.cargoUnits)
    }

    fun travelToLocation(locationId: String, requireFleetAtDest: Boolean = false): Boolean {
        if (!canAcceptPlayerOrder()) return false
        val dest = strategicLocations.firstOrNull { it.id == locationId } ?: return false
        if (dest.id == activeLocationId) return true
        if (requireFleetAtDest && !isFleetPresentAt(locationId)) {
            return false
        }
        syncActiveLocationStats()
        saveCurrentSectorState()
        activeLocationId = dest.id
        selectedLocationId = dest.id
        val nextState = sectorStates.getOrPut(dest.id) { createInitialColonySectorState(dest) }
        loadSectorState(nextState)

        // Bug 41: Scouting / landing at Ring discovers the hidden Flood outbreak!
        if (dest.isRingHiddenSource && !dest.floodDiscovered) {
            discoverRingFlood("CDF scouted ${dest.name} — Paratelevore outbreak discovered!")
        }

        syncActiveLocationStats()
        return true
    }

    private fun createInitialColonySectorState(loc: StrategicLocation): SurfaceSectorState {
        val st = SurfaceSectorState()
        runInSectorState(st, suppressLogs = true, background = true) {
            hqPos = 512f to 2560f
            colonyPos = 1600f to 1600f
            spawnPassiveBuilding(UnitSpriteId.BLDG_HOME, Faction.PASSIVE, 1520f, 1520f)
            spawnPassiveBuilding(UnitSpriteId.BLDG_WAREHOUSE, Faction.PASSIVE, 1680f, 1580f)
            spawnVehicle(UnitSpriteId.CIV_SUPPLY_TRUCK, Faction.PASSIVE, 1590f, 1680f)
            spawnCivilian(UnitSpriteId.CIV_WORKER, Faction.PASSIVE, 1560f, 1580f).also { it.orderType = OrderType.WORK }
            val militia = spawnCivilian(UnitSpriteId.CIV_MILITIA, Faction.PASSIVE, 1480f, 1490f)
            militia.orderType = OrderType.PATROL
            militia.patrolAnchorX = 1480f; militia.patrolAnchorY = 1490f
            militia.targetX = 1720f; militia.targetY = 1490f
            totalInitialPassives = entities.count {
                it.kind == EntityKind.PASSIVE_BUILDING || it.kind == EntityKind.PASSIVE_VEHICLE ||
                    (it.kind == EntityKind.CIVILIAN && it.faction == Faction.PASSIVE)
            }.coerceAtLeast(1)
        }
        return st
    }

    fun discoverRingFlood(reason: String) {
        val ring = strategicLocations.firstOrNull { it.id == SpaceCatalog.ID_RING } ?: return
        if (ring.floodDiscovered) return
        ring.floodDiscovered = true
        ring.hasAlert = true
        ring.alertText = "Paratelevore outbreak discovered on The Feeding Ring!"
        ring.owner = if (ring.infestationPercent >= 100) LocationOwner.FLOOD_HELD else LocationOwner.CONTESTED
        // Reveal patrolling Flood pods orbiting Ring
        spaceActors.filter { it.faction == Faction.FLOOD && it.originId == ring.id }.forEach {
            it.detectedByPlayer = true
        }
        addSpaceAlert(ring.id, reason, isFlood = true)
        logEvent("DISCOVERY", reason, isFlood = true, isAlert = true)
    }

    fun deployTransportedAirUnit(spriteId: UnitSpriteId, x: Float, y: Float): SimEntity {
        val spec = UnitCatalog.specFor(spriteId) ?: UnitCatalog.AIR_UNITS.first()
        val air = spawnCombatUnit(spec, x, y, selected = false)
        air.orderType = OrderType.IDLE
        logEvent("AIRDROP", "Transport dropped ${spec.label} (hovering air layer)")
        return air
    }



    fun reinforceOrbitalDefense(targetLocationId: String): Boolean {
        if (!canAcceptPlayerOrder()) return false
        syncPlayerFleetFromActors()
        if (playerSpaceVehicles <= 0) return false
        val loc = strategicLocations.firstOrNull { it.id == targetLocationId } ?: return false
        if (loc.owner == LocationOwner.FLOOD_HELD) return false
        if (loc.orbitalDefenseHp >= loc.orbitalDefenseMaxHp) return false
        if (supply < 55f || credits < 25f) return false
        supply -= 55f
        credits -= 25f
        loc.orbitalDefenseHp = (loc.orbitalDefenseHp + 140f).coerceAtMost(loc.orbitalDefenseMaxHp)
        spaceBursts.add(SpaceBurstEffect(loc.x, loc.y, 40f, 0xFF7BE8F8L, 0.45f, 0.45f))
        addSpaceAlert(loc.id, "${loc.name} Orbital Defense reinforced (${loc.orbitalDefenseHp.toInt()}/${loc.orbitalDefenseMaxHp.toInt()})", isFlood = false)
        return true
    }

    fun prepareFleetCargoPreview(): String =
        actualFleetCargoSummaryAt(selectedLocationId ?: activeLocationId)

    fun sendTransportConvoyWithResult(targetLocationId: String): FleetActionResult {
        if (!canAcceptPlayerOrder()) return FleetActionResult(false, orderBlockedReason())
        syncPlayerFleetFromActors()
        if (playerSpaceVehicles <= 0 || fleetSpriteIds.isEmpty()) {
            return FleetActionResult(false, "NO FLEET IN ORBIT — 0 SHIPS ALIVE [PH]")
        }
        val origin = strategicLocations.firstOrNull { it.id == activeLocationId }
            ?: return FleetActionResult(false, "NO ACTIVE ORIGIN WORLD")
        val target = strategicLocations.firstOrNull { it.id == targetLocationId }
            ?: return FleetActionResult(false, "UNKNOWN DESTINATION")
        if (origin.id == target.id) {
            return FleetActionResult(false, "CONVOY REQUIRES ANOTHER WORLD")
        }
        val transportsAtOrigin = spaceActors.filter {
            it.alive && it.faction == Faction.UNSC && it.isPersistentShip &&
                it.kind == SpaceActorKind.UNSC_TRANSPORT &&
                !it.isConvoyDelivery &&
                WrapMath.distance(it.x, it.y, origin.x, origin.y, SpaceCatalog.SPACE_WIDTH, SpaceCatalog.SPACE_HEIGHT) <= PlaceholderTuning.FLEET_ARRIVAL_RADIUS
        }
        if (transportsAtOrigin.isEmpty()) {
            val lockedConvoy = spaceActors.firstOrNull {
                it.alive && it.faction == Faction.UNSC && it.isPersistentShip &&
                    it.kind == SpaceActorKind.UNSC_TRANSPORT && it.isConvoyDelivery
            }
            if (lockedConvoy != null) {
                return FleetActionResult(false, "${convoyLockReason(lockedConvoy)} — NO CHARGE")
            }
            return FleetActionResult(false, "NO TRANSPORT AT ${origin.name.uppercase()} — NO CHARGE")
        }
        val carrier = transportsAtOrigin.firstOrNull { it.cargoUnits.isNotEmpty() }
            ?: return FleetActionResult(false, "CONVOY BLOCKED: EMPTY BAY — EMBARK CARGO FIRST (NO CHARGE)")
        val supCost = PlaceholderTuning.CONVOY_SUPPLY_COST
        val crCost = PlaceholderTuning.CONVOY_CREDIT_COST
        if (supply < supCost || credits < crCost) {
            return FleetActionResult(false, "NEED ${supCost.toInt()} SUP / ${crCost.toInt()} CR [PH] — NO CHARGE")
        }
        supply -= supCost
        credits -= crCost
        val manifest = formatCargoManifest(carrier.cargoUnits)
        carrier.isConvoyDelivery = true
        carrier.cargoSummary = manifest
        carrier.orderType = SpaceOrderType.DOCK
        carrier.targetActorId = null
        carrier.escortTargetId = null
        carrier.targetLocationId = target.id
        carrier.targetX = target.x
        carrier.targetY = target.y
        addSpaceAlert(target.id, "Convoy dispatched to ${target.name}: $manifest (-${supCost.toInt()}S/-${crCost.toInt()}C [PH])", isFlood = false)
        return FleetActionResult(true, "CONVOY SENT: $manifest (-${supCost.toInt()}S/-${crCost.toInt()}C [PH])")
    }

    fun sendTransportConvoy(targetLocationId: String): Boolean =
        sendTransportConvoyWithResult(targetLocationId).ok

    fun sendFleetStrikeWithResult(targetLocationId: String): FleetActionResult {
        if (!canAcceptPlayerOrder()) return FleetActionResult(false, orderBlockedReason())
        syncPlayerFleetFromActors()
        val allAliveShips = spaceActors.filter {
            it.alive && it.faction == Faction.UNSC && it.isPersistentShip &&
                (it.kind == SpaceActorKind.UNSC_ESCORT || it.kind == SpaceActorKind.UNSC_TRANSPORT)
        }
        if (allAliveShips.isEmpty()) {
            return FleetActionResult(false, "NO FLEET IN ORBIT — 0 SHIPS ALIVE [PH]")
        }
        val aliveShips = allAliveShips.filterNot { it.isConvoyDelivery }
        if (aliveShips.isEmpty()) {
            return FleetActionResult(false, convoyLockReason(allAliveShips.first()))
        }
        if (fleetStrikeCooldownSec > 0f) {
            val sec = kotlin.math.ceil(fleetStrikeCooldownSec).toInt().coerceAtLeast(1)
            return FleetActionResult(false, "FLEET STRIKE COOLDOWN ${sec}s [PH]")
        }
        val target = strategicLocations.firstOrNull { it.id == targetLocationId }
            ?: return FleetActionResult(false, "UNKNOWN TARGET WORLD")
        if (target.id == activeLocationId && target.floodBodies == 0 && target.floodNests == 0) {
            return FleetActionResult(false, "NO PARATELEVORE TARGETS ON ${target.name.uppercase()}")
        }
        // Build 1.0.22/1.0.24: Dispatch an EXISTING real unlocked fleet ship — NEVER spawn a free ship or redirect a paid convoy!
        val ship = aliveShips.firstOrNull { it.kind == SpaceActorKind.UNSC_ESCORT } ?: aliveShips.first()
        ship.orderType = SpaceOrderType.ATTACK
        ship.targetActorId = null
        ship.escortTargetId = null
        ship.targetLocationId = target.id
        ship.targetX = target.x
        ship.targetY = target.y
        fleetStrikeCooldownSec = PlaceholderTuning.FLEET_STRIKE_COOLDOWN_SEC
        addSpaceAlert(target.id, "${ship.label} ordered to strike ${target.name} (CD ${PlaceholderTuning.FLEET_STRIKE_COOLDOWN_SEC.toInt()}s [PH])", isFlood = false)
        logEvent("FLEET", "Ordered real ship ${ship.label} to strike ${target.name}", isAlert = true)
        return FleetActionResult(true, "${ship.label.uppercase()} DISPATCHED TO ${target.name.uppercase()}")
    }

    fun sendFleetStrike(targetLocationId: String): Boolean =
        sendFleetStrikeWithResult(targetLocationId).ok

    fun addSpaceAlert(locationId: String, message: String, isFlood: Boolean) {
        spaceAlerts.add(0, SpaceAlert(nextSpaceAlertId++, locationId, message, isFlood))
        while (spaceAlerts.size > PlaceholderTuning.MAX_SPACE_ALERTS) spaceAlerts.removeAt(spaceAlerts.lastIndex)
    }

    private fun tickSpaceActors(dt: Float) {
        spaceTracers.forEach { it.ttl -= dt }
        spaceTracers.removeAll { it.ttl <= 0f }
        spaceBursts.forEach { it.ttl -= dt }
        spaceBursts.removeAll { it.ttl <= 0f }

        // 0. Bug 41 Space Detection & Discovery (relay / fleet vision ONLY — zero psychic alerts!)
        tickSpaceDetection()

        // 1. Orbital Defense platforms auto-engage approaching Flood Space actors!
        // Skip local feral patrol pods belonging to the same Ring so they orbit calmly until engaged.
        for (loc in strategicLocations) {
            if (loc.orbitalAttackCooldown > 0f) loc.orbitalAttackCooldown = max(0f, loc.orbitalAttackCooldown - dt)
            if (loc.orbitalDefenseHp <= 0f || loc.owner == LocationOwner.FLOOD_HELD) continue
            if (loc.orbitalAttackCooldown <= 0f) {
                val threat = spaceActors
                    .filter { it.alive && it.faction == Faction.FLOOD && !(it.originId == loc.id && it.orderType == SpaceOrderType.PATROL) }
                    .minByOrNull { WrapMath.distance(loc.x, loc.y, it.x, it.y, SpaceCatalog.SPACE_WIDTH, SpaceCatalog.SPACE_HEIGHT) }
                    ?.takeIf { WrapMath.distance(loc.x, loc.y, it.x, it.y, SpaceCatalog.SPACE_WIDTH, SpaceCatalog.SPACE_HEIGHT) <= 210f }
                if (threat != null) {
                    loc.orbitalAttackCooldown = 1.0f
                    threat.hp -= 24f
                    spaceTracers.add(SpaceTracerEffect(loc.x, loc.y, threat.x, threat.y, 0xFF7BE8F8L, 0.22f, 0.22f))
                    if (threat.hp <= 0f) {
                        threat.alive = false
                        spaceBursts.add(SpaceBurstEffect(threat.x, threat.y, 34f, 0xFF9BFF5AL, 0.45f, 0.45f))
                        addSpaceAlert(loc.id, "${loc.name} Orbital Defense destroyed ${threat.kind.label}!", isFlood = false)
                    }
                }
            }
        }

        // 2. Space ship-to-ship & pod combat (auto-fires in range, respects focused ATTACK target)
        val living = spaceActors.filter { it.alive }
        for (actor in living) {
            if (actor.attackCooldown > 0f) actor.attackCooldown = max(0f, actor.attackCooldown - dt)
            if (actor.attackCooldown > 0f) continue
            val focused = actor.targetActorId?.let { tid -> living.firstOrNull { it.id == tid && it.alive && it.faction != actor.faction } }
            val enemy = focused?.takeIf {
                WrapMath.distance(actor.x, actor.y, it.x, it.y, SpaceCatalog.SPACE_WIDTH, SpaceCatalog.SPACE_HEIGHT) <= actor.attackRange
            } ?: living
                .filter { it.alive && it.faction != actor.faction }
                .minByOrNull { WrapMath.distance(actor.x, actor.y, it.x, it.y, SpaceCatalog.SPACE_WIDTH, SpaceCatalog.SPACE_HEIGHT) }
                ?.takeIf { WrapMath.distance(actor.x, actor.y, it.x, it.y, SpaceCatalog.SPACE_WIDTH, SpaceCatalog.SPACE_HEIGHT) <= actor.attackRange }
            if (enemy != null) {
                actor.attackCooldown = actor.fireInterval
                enemy.hp -= actor.damage
                val dx = WrapMath.delta(actor.x, enemy.x, SpaceCatalog.SPACE_WIDTH)
                val dy = WrapMath.delta(actor.y, enemy.y, SpaceCatalog.SPACE_HEIGHT)
                actor.angleDeg = WrapMath.angleDegUp(dx, dy)
                val tracerCol = if (actor.faction == Faction.FLOOD) 0xFF7BE83AL else 0xFFFFE082L
                spaceTracers.add(SpaceTracerEffect(actor.x, actor.y, enemy.x, enemy.y, tracerCol, 0.20f, 0.20f))
                if (enemy.hp <= 0f) {
                    enemy.alive = false
                    spaceBursts.add(SpaceBurstEffect(enemy.x, enemy.y, 40f, if (enemy.faction == Faction.FLOOD) 0xFF7BE83AL else 0xFFE05246L, 0.5f, 0.5f))
                    addSpaceAlert(actor.targetLocationId ?: actor.targetId, "${actor.label} destroyed ${enemy.kind.label} in orbit!", isFlood = actor.faction == Faction.FLOOD)
                    if (actor.targetActorId == enemy.id) {
                        actor.targetActorId = null
                        if (actor.orderType == SpaceOrderType.ATTACK && actor.targetLocationId == null) actor.orderType = SpaceOrderType.HOLD
                    }
                }
            }
        }

        // 3. Free-steering wrapped Space navigation for ALL Space actors (Move, Attack, Hold, Patrol, Escort, Dock)
        val finished = mutableListOf<SpaceActor>()
        for (actor in spaceActors.toList()) {
            if (!actor.alive) {
                finished.add(actor)
                continue
            }
            when (actor.orderType) {
                SpaceOrderType.HOLD, SpaceOrderType.IDLE -> Unit
                SpaceOrderType.MOVE -> {
                    if (steerSpaceActorTowards(actor, actor.targetX, actor.targetY, dt, stopDist = 8f)) {
                        actor.orderType = SpaceOrderType.HOLD
                    }
                }
                SpaceOrderType.PATROL -> {
                    val destX = if (actor.patrolForward) actor.targetX else actor.patrolAnchorX
                    val destY = if (actor.patrolForward) actor.targetY else actor.patrolAnchorY
                    if (steerSpaceActorTowards(actor, destX, destY, dt, stopDist = 10f)) {
                        actor.patrolForward = !actor.patrolForward
                    }
                }
                SpaceOrderType.ESCORT -> {
                    val ally = spaceActors.firstOrNull { it.id == actor.escortTargetId && it.alive }
                    if (ally == null) {
                        actor.escortTargetId = null
                        actor.orderType = SpaceOrderType.HOLD
                    } else {
                        val ox = WrapMath.wrap(ally.x + cos(simTimeSec * 0.7f + actor.id) * 56f, SpaceCatalog.SPACE_WIDTH)
                        val oy = WrapMath.wrap(ally.y + sin(simTimeSec * 0.7f + actor.id) * 56f, SpaceCatalog.SPACE_HEIGHT)
                        steerSpaceActorTowards(actor, ox, oy, dt, stopDist = 12f)
                    }
                }
                SpaceOrderType.ATTACK -> {
                    val enemy = actor.targetActorId?.let { tid -> spaceActors.firstOrNull { it.id == tid && it.alive && it.faction != actor.faction } }
                    if (enemy != null) {
                        actor.targetX = enemy.x
                        actor.targetY = enemy.y
                        val dist = WrapMath.distance(actor.x, actor.y, enemy.x, enemy.y, SpaceCatalog.SPACE_WIDTH, SpaceCatalog.SPACE_HEIGHT)
                        if (dist > actor.attackRange * 0.85f) {
                            steerSpaceActorTowards(actor, enemy.x, enemy.y, dt, stopDist = actor.attackRange * 0.8f)
                        }
                    } else {
                        val loc = actor.targetLocationId?.let { lid -> strategicLocations.firstOrNull { it.id == lid } }
                        if (loc != null) {
                            actor.targetX = loc.x
                            actor.targetY = loc.y
                            if (steerSpaceActorTowards(actor, loc.x, loc.y, dt, stopDist = 28f)) {
                                resolveSpaceArrival(actor, loc, finished)
                            }
                        } else {
                            actor.targetActorId = null
                            actor.orderType = SpaceOrderType.HOLD
                        }
                    }
                }
                SpaceOrderType.DOCK -> {
                    val loc = (actor.targetLocationId ?: actor.targetId).let { lid -> strategicLocations.firstOrNull { it.id == lid } }
                    if (loc == null) {
                        actor.orderType = SpaceOrderType.HOLD
                    } else {
                        actor.targetX = loc.x
                        actor.targetY = loc.y
                        if (steerSpaceActorTowards(actor, loc.x, loc.y, dt, stopDist = 24f)) {
                            resolveSpaceArrival(actor, loc, finished)
                        }
                    }
                }
            }
        }
        spaceActors.removeAll(finished)
        syncPlayerFleetFromActors()
    }

    /** Build 1.0.22: Single source of truth for alive persistent UNSC Space fleet — eliminates ghost ships. */
    fun syncPlayerFleetFromActors() {
        spaceActors.forEach { if (!it.alive) it.selected = false }
        val aliveShips = spaceActors.filter {
            it.alive && it.faction == Faction.UNSC && it.isPersistentShip &&
                (it.kind == SpaceActorKind.UNSC_ESCORT || it.kind == SpaceActorKind.UNSC_TRANSPORT)
        }
        fleetSpriteIds.clear()
        aliveShips.mapNotNull { it.spriteId }.forEach { fleetSpriteIds.add(it) }
        playerSpaceVehicles = aliveShips.size
    }

    /** Build 1.0.22: Count all alive Flood Space actors (pods, carriers, infected ships, spores). */
    fun countAliveSpaceFlood(): Int =
        spaceActors.count { it.alive && it.faction == Faction.FLOOD }

    private fun steerSpaceActorTowards(actor: SpaceActor, tx: Float, ty: Float, dt: Float, stopDist: Float): Boolean {
        val dx = WrapMath.delta(actor.x, tx, SpaceCatalog.SPACE_WIDTH)
        val dy = WrapMath.delta(actor.y, ty, SpaceCatalog.SPACE_HEIGHT)
        val dist = hypot(dx, dy)
        if (dist <= stopDist) return true
        actor.angleDeg = WrapMath.moveAngleTowards(actor.angleDeg, WrapMath.angleDegUp(dx, dy), 260f * dt)
        val step = min(dist, actor.speed * dt)
        actor.x = WrapMath.wrap(actor.x + (dx / dist) * step, SpaceCatalog.SPACE_WIDTH)
        actor.y = WrapMath.wrap(actor.y + (dy / dist) * step, SpaceCatalog.SPACE_HEIGHT)
        return false
    }

    private fun tickSpaceDetection() {
        val unscShips = spaceActors.filter { it.alive && it.faction == Faction.UNSC }
        val relayWorlds = strategicLocations.filter { it.owner != LocationOwner.FLOOD_HELD && (it.hasPlayerBase || it.orbitalDefenseHp > 0f) }

        val ring = strategicLocations.firstOrNull { it.isRingHiddenSource && !it.floodDiscovered }
        if (ring != null) {
            val scouted = unscShips.any {
                WrapMath.distance(it.x, it.y, ring.x, ring.y, SpaceCatalog.SPACE_WIDTH, SpaceCatalog.SPACE_HEIGHT) <= PlaceholderTuning.FLEET_VISION_RANGE
            }
            if (scouted) {
                discoverRingFlood("Fleet sensors detected Paratelevore outbreak on ${ring.name}!")
            }
        }

        for (actor in spaceActors) {
            if (!actor.alive || actor.faction != Faction.FLOOD || actor.detectedByPlayer) continue
            val seenByFleet = unscShips.any {
                WrapMath.distance(it.x, it.y, actor.x, actor.y, SpaceCatalog.SPACE_WIDTH, SpaceCatalog.SPACE_HEIGHT) <= PlaceholderTuning.FLEET_VISION_RANGE
            }
            val seenByRelay = relayWorlds.any {
                // Skip Ring's own passive orbital sensor detecting its own hidden local patrol pods
                !(actor.originId == it.id && actor.orderType == SpaceOrderType.PATROL && !it.floodDiscovered) &&
                    WrapMath.distance(it.x, it.y, actor.x, actor.y, SpaceCatalog.SPACE_WIDTH, SpaceCatalog.SPACE_HEIGHT) <= PlaceholderTuning.RELAY_DETECT_RANGE
            }
            if (seenByFleet || seenByRelay) {
                actor.detectedByPlayer = true
                val dest = strategicLocations.firstOrNull { it.id == actor.targetId }
                val source = if (seenByFleet) "Fleet radar" else "Orbital relay"
                val msg = "$source detected ${actor.kind.label}${dest?.let { " near ${it.name}" } ?: ""}!"
                addSpaceAlert(actor.targetId, msg, isFlood = true)
                logEvent("DETECT", msg, isFlood = true, isAlert = true)
                if (dest != null && !actor.isPersistentShip) {
                    dest.hasAlert = true
                    dest.alertText = "Incoming ${actor.kind.label}!"
                }
            }
        }
    }

    private fun applyOrbitalBombardmentToLocation(actor: SpaceActor, t: StrategicLocation) {
        val power = actor.strikePower.coerceAtLeast(1)
        val dmg = power * 45f
        if (t.id == activeLocationId) {
            val targets = entities.filter { it.isFloodBody || it.isFloodNest }.take(2)
            if (targets.isEmpty()) {
                addSpaceAlert(t.id, "${actor.label}: no Paratelevore targets remaining on ${t.name}", isFlood = false)
                return
            }
            spaceBursts.add(SpaceBurstEffect(t.x, t.y, 48f, 0xFFFFE082L, 0.55f, 0.55f))
            var kills = 0
            targets.forEach { targetEnt ->
                targetEnt.hp -= dmg
                targetEnt.hitFlashTimer = 0.2f
                bursts.add(BurstEffect(targetEnt.x, targetEnt.y, targetEnt.radius + 26f, 0xFFFFE082L, 0.5f, 0.5f))
                if (targetEnt.hp <= 0f) {
                    targetEnt.alive = false
                    kills++
                }
            }
            entities.removeAll { !it.alive }
            if (entities.none { it.isFloodBody } && entities.none { it.isFloodNest }) {
                spacePodInfestationPct = 0
            } else if (kills > 0) {
                spacePodInfestationPct = (spacePodInfestationPct - 25).coerceAtLeast(0)
            }
            syncActiveLocationStats()
            logEvent("ORBITAL", "${actor.label} hit ${targets.size} Paratelevore ($kills destroyed) on ${t.name}!", isAlert = true)
            addSpaceAlert(t.id, "Orbital bombardment on ${t.name}: ${targets.size} hit, $kills destroyed", isFlood = false)
            return
        }

        val remoteState = sectorStates[t.id]
        if (remoteState == null || remoteState.entities.none { it.isFloodBody || it.isFloodNest }) {
            t.floodBodies = 0
            t.floodNests = 0
            t.infestationPercent = 0
            addSpaceAlert(t.id, "${actor.label}: no Paratelevore targets remaining on ${t.name}", isFlood = false)
            return
        }
        spaceBursts.add(SpaceBurstEffect(t.x, t.y, 48f, 0xFFFFE082L, 0.55f, 0.55f))
        val bodyTargets = remoteState.entities.filter { it.isFloodBody }.take(power)
        var kills = 0
        bodyTargets.forEach { ent ->
            ent.hp -= dmg
            if (ent.hp <= 0f) {
                ent.alive = false
                kills++
            }
        }
        remoteState.entities.removeAll { !it.alive }
        if (remoteState.entities.none { it.isFloodBody }) {
            val nestTargets = remoteState.entities.filter { it.isFloodNest }.take(1)
            nestTargets.forEach { n ->
                n.hp -= dmg
                if (n.hp <= 0f) {
                    n.alive = false
                    kills++
                }
            }
            remoteState.entities.removeAll { !it.alive }
        }
        val remBodies = remoteState.entities.count { it.isFloodBody }
        val remNests = remoteState.entities.count { it.isFloodNest }
        if (remBodies == 0 && remNests == 0) {
            remoteState.spacePodInfestationPct = 0
        } else if (kills > 0) {
            remoteState.spacePodInfestationPct = (remoteState.spacePodInfestationPct - 25).coerceAtLeast(0)
        }
        t.floodBodies = remBodies
        t.floodNests = remNests
        val infSum = remoteState.entities
            .filter { it.alive && (it.kind == EntityKind.PASSIVE_BUILDING || it.kind == EntityKind.PASSIVE_VEHICLE) }
            .sumOf { if (it.isInfestedConversion) 1.0 else it.infestationProgress.toDouble() }
        val assetPct = (((infSum + remoteState.consumedPassiveAssets) / remoteState.totalInitialPassives.coerceAtLeast(1)) * 100.0).toInt().coerceIn(0, 100)
        t.infestationPercent = maxOf(assetPct, remoteState.spacePodInfestationPct).coerceIn(0, 100)
        if (remBodies == 0 && remNests == 0) {
            t.owner = if (remoteState.entities.any { it.isAnyPlayerBuilding }) LocationOwner.UNSC else LocationOwner.PASSIVE
            t.hasAlert = false
            t.alertText = null
            addSpaceAlert(t.id, "${t.name} PURGED by ${actor.label} ($kills destroyed)!", isFlood = false)
        } else {
            addSpaceAlert(t.id, "Orbital strike on ${t.name}: $kills destroyed, $remBodies bodies / $remNests nest left", isFlood = false)
        }
    }

    private fun resolveSpaceArrival(actor: SpaceActor, t: StrategicLocation, finished: MutableList<SpaceActor>) {
        if (actor.isPersistentShip) {
            if (actor.isConvoyDelivery &&
                actor.faction == Faction.UNSC &&
                actor.kind == SpaceActorKind.UNSC_TRANSPORT
            ) {
                val delivered = actor.cargoUnits.toList()
                val manifest = formatCargoManifest(delivered)
                actor.cargoUnits = emptyList()
                actor.cargoSummary = "Empty bay"
                actor.isConvoyDelivery = false
                if (delivered.isNotEmpty()) {
                    deliverCargoToLocation(t, delivered)
                    addSpaceAlert(t.id, "Convoy delivered to ${t.name}: $manifest", isFlood = false)
                } else {
                    addSpaceAlert(t.id, "Convoy arrived at ${t.name} with empty bay", isFlood = false)
                }
            } else if (actor.faction == Faction.UNSC &&
                (actor.kind == SpaceActorKind.UNSC_ESCORT || actor.kind == SpaceActorKind.UNSC_TRANSPORT) &&
                actor.orderType == SpaceOrderType.ATTACK &&
                (t.floodBodies > 0 || t.floodNests > 0)
            ) {
                applyOrbitalBombardmentToLocation(actor, t)
            } else if (actor.faction == Faction.UNSC && actor.kind == SpaceActorKind.UNSC_TRANSPORT && t.owner == LocationOwner.PASSIVE) {
                addSpaceAlert(t.id, "${actor.label} arrived in ${t.name} orbit", isFlood = false)
            }
            actor.orderType = SpaceOrderType.HOLD
            actor.targetLocationId = null
            return
        }

        finished.add(actor)
        if (actor.faction == Faction.FLOOD) {
            if (t.orbitalDefenseHp > 0f) {
                t.orbitalDefenseHp = (t.orbitalDefenseHp - actor.damage * 2.5f).coerceAtLeast(0f)
                spaceBursts.add(SpaceBurstEffect(t.x, t.y, 44f, 0xFF7BE83AL, 0.5f, 0.5f))
            }
            val infGain = when (actor.kind) {
                SpaceActorKind.FLOOD_CARRIER -> 45
                SpaceActorKind.FLOOD_INFECTED_SHIP -> 35
                else -> 25
            }
            // Build 1.0.23: Persist real Flood entities, nest, corruption, and pod infestation % on active OR remote sector.
            // LOCKED: Pod impact grants ZERO Flood Mass — Mass comes ONLY from eating and successful attacks.
            if (t.id == activeLocationId) {
                var n = entities.firstOrNull { it.isFloodNest }
                if (n == null) {
                    val lx = 2688f
                    val ly = 512f
                    n = spawnFloodNest(lx, ly)
                    nestPos = lx to ly
                    corruptionPatches.add(CorruptionPatch(lx, ly, 240f, 0.85f, 900 + nextEntityId))
                    logEvent("BREACH", "${actor.kind.label} established a Paratelevore Nest on ${t.name}!", isFlood = true, isAlert = true)
                }
                spawnFloodUnit(EntityKind.FLOOD_INFECTION, n.x - 45f, n.y + 45f)
                spawnFloodUnit(EntityKind.FLOOD_COMBAT, n.x - 25f, n.y + 65f)
                spacePodInfestationPct = (spacePodInfestationPct + infGain).coerceIn(0, 100)
                t.floodDiscovered = true
                syncActiveLocationStats()
            } else {
                val targetState = sectorStates.getOrPut(t.id) { createInitialColonySectorState(t) }
                runInSectorState(targetState, suppressLogs = true, background = true) {
                    var n = entities.firstOrNull { it.isFloodNest }
                    if (n == null) {
                        val lx = 2688f
                        val ly = 512f
                        n = spawnFloodNest(lx, ly)
                        nestPos = lx to ly
                        corruptionPatches.add(CorruptionPatch(lx, ly, 240f, 0.85f, 900 + nextEntityId))
                    }
                    spawnFloodUnit(EntityKind.FLOOD_INFECTION, n.x - 45f, n.y + 45f)
                    spawnFloodUnit(EntityKind.FLOOD_COMBAT, n.x - 25f, n.y + 65f)
                    spacePodInfestationPct = (spacePodInfestationPct + infGain).coerceIn(0, 100)
                }
                t.floodBodies = targetState.entities.count { it.isFloodBody }
                t.floodNests = targetState.entities.count { it.isFloodNest }
                t.ringFloodMass = targetState.floodMass
                val infSum = targetState.entities
                    .filter { it.alive && (it.kind == EntityKind.PASSIVE_BUILDING || it.kind == EntityKind.PASSIVE_VEHICLE) }
                    .sumOf { if (it.isInfestedConversion) 1.0 else it.infestationProgress.toDouble() }
                val assetPct = (((infSum + targetState.consumedPassiveAssets) / targetState.totalInitialPassives.coerceAtLeast(1)) * 100.0).toInt().coerceIn(0, 100)
                t.infestationPercent = maxOf(assetPct, targetState.spacePodInfestationPct).coerceIn(0, 100)
                t.floodDiscovered = true
                t.owner = if (t.infestationPercent >= 100) LocationOwner.FLOOD_HELD else LocationOwner.CONTESTED
            }
            t.hasAlert = true
            t.alertText = if (t.owner == LocationOwner.FLOOD_HELD) "Paratelevore World! Launching carriers/spores!" else "${actor.kind.label} impact! +$infGain% Infest (0 Mass)"
            addSpaceAlert(t.id, "${t.name}: ${t.alertText}", isFlood = true)
        } else if (actor.kind == SpaceActorKind.UNSC_TRANSPORT) {
            // Build 1.0.23: Non-persistent transport grants NO free base, owner, defense HP, Hornet, Supply, or Credits!
            actor.isConvoyDelivery = false
            addSpaceAlert(t.id, "Convoy arrived at ${t.name} (no free base, owner, defense HP, or ship)", isFlood = false)
        } else if (actor.faction == Faction.UNSC && actor.kind == SpaceActorKind.UNSC_ESCORT) {
            applyOrbitalBombardmentToLocation(actor, t)
        }
    }

    // ---------- Selection & Orders (Generous Touch Targets) ----------

    fun selectAt(worldX: Float, worldY: Float, extraTapTolerance: Float = 24f): SimEntity? {
        if (!canAcceptPlayerOrder()) return null
        val wx = ArenaMath.clampAxis(worldX, worldWidth, 0f)
        val wy = ArenaMath.clampAxis(worldY, worldHeight, 0f)
        val hit = entities
            .filter { it.canPlayerSelect }
            .minByOrNull { ArenaMath.distance(wx, wy, it.x, it.y) }
            ?.takeIf { ArenaMath.distance(wx, wy, it.x, it.y) <= it.radius + extraTapTolerance }
        entities.forEach { it.selected = false }
        if (hit != null) hit.selected = true
        return hit
    }

    fun selectBox(wx1: Float, wy1: Float, wx2: Float, wy2: Float): Int {
        if (!canAcceptPlayerOrder()) return 0
        val minX = ArenaMath.clampAxis(min(wx1, wx2), worldWidth, 0f) - 16f
        val maxX = ArenaMath.clampAxis(maxOf(wx1, wx2), worldWidth, 0f) + 16f
        val minY = ArenaMath.clampAxis(min(wy1, wy2), worldHeight, 0f) - 16f
        val maxY = ArenaMath.clampAxis(maxOf(wy1, wy2), worldHeight, 0f) + 16f
        var count = 0
        entities.forEach { e ->
            val inside = e.isMovablePlayerUnit &&
                e.x in minX..maxX &&
                e.y in minY..maxY
            e.selected = inside
            if (inside) count++
        }
        return count
    }

    fun selectAllArmy() {
        if (!canAcceptPlayerOrder()) return
        entities.forEach { e ->
            e.selected = e.isCombatPlayerUnit || (e.alive && e.faction == Faction.UNSC && e.kind == EntityKind.PASSIVE_VEHICLE)
        }
    }

    fun selectAllCivilians() {
        if (!canAcceptPlayerOrder()) return
        entities.forEach { e ->
            e.selected = e.alive && e.faction == Faction.UNSC && e.kind == EntityKind.CIVILIAN
        }
    }

    fun clearSelection() {
        if (!canAcceptPlayerOrder()) return
        entities.forEach { it.selected = false }
    }

    fun issueOrderAt(worldX: Float, worldY: Float, extraTapTolerance: Float = 26f): String? {
        if (!canAcceptPlayerOrder()) return orderBlockedReason()
        val selectedUnits = entities.filter { it.selected && it.isMovablePlayerUnit }
        if (selectedUnits.isEmpty()) return null

        val clampedX = ArenaMath.clampAxis(worldX, worldWidth, 16f)
        val clampedY = ArenaMath.clampAxis(worldY, worldHeight, 16f)
        val tappedEntity = entities
            .filter { it.alive }
            .minByOrNull { ArenaMath.distance(clampedX, clampedY, it.x, it.y) }
            ?.takeIf { ArenaMath.distance(clampedX, clampedY, it.x, it.y) <= it.radius + extraTapTolerance }

        var feedbackLabel = "ORDER: MOVE"
        var markerColor = 0xFFB4CC82L

        selectedUnits.forEachIndexed { idx, unit ->
            when {
                tappedEntity != null && tappedEntity.faction == Faction.FLOOD -> {
                    unit.orderType = OrderType.ATTACK
                    unit.targetEntityId = tappedEntity.id
                    unit.targetX = tappedEntity.x
                    unit.targetY = tappedEntity.y
                    unit.assignedBuildingId = null
                    feedbackLabel = "ORDER: ATTACK ${tappedEntity.displayName.uppercase()}"
                    markerColor = 0xFFE05246L
                }
                tappedEntity != null && tappedEntity.faction == Faction.PASSIVE -> {
                    unit.orderType = OrderType.CLAIM
                    unit.targetEntityId = tappedEntity.id
                    unit.targetX = tappedEntity.x
                    unit.targetY = tappedEntity.y
                    unit.assignedBuildingId = null
                    feedbackLabel = "ORDER: CLAIM ${tappedEntity.displayName.uppercase()}"
                    markerColor = 0xFF5FA8D3L
                }
                tappedEntity != null && tappedEntity.isAnyPlayerBuilding && unit.kind == EntityKind.CIVILIAN -> {
                    val maxSlots = maxStaffFor(tappedEntity)
                    val curSlots = computeStaffCounts()[tappedEntity.id] ?: 0
                    if (maxSlots <= 0) {
                        feedbackLabel = "${tappedEntity.displayName.uppercase()} NEEDS NO STAFF"
                        markerColor = 0xFFE05246L
                    } else if (unit.assignedBuildingId != tappedEntity.id && curSlots >= maxSlots) {
                        feedbackLabel = "${tappedEntity.displayName.uppercase()} FULL ($curSlots/$maxSlots)"
                        markerColor = 0xFFF2B63DL
                    } else {
                        assignWorkerToBuilding(unit, tappedEntity)
                        val newSlots = computeStaffCounts()[tappedEntity.id] ?: 0
                        feedbackLabel = "ORDER: STAFF ${tappedEntity.displayName.uppercase()} ($newSlots/$maxSlots)"
                        markerColor = 0xFFF2B63DL
                    }
                }
                else -> {
                    val col = (idx % 4) - 1.5f
                    val row = (idx / 4)
                    val ox = if (selectedUnits.size > 1) col * 30f else 0f
                    val oy = if (selectedUnits.size > 1) row * 30f else 0f
                    val margin = unit.radius + 8f
                    unit.orderType = OrderType.MOVE
                    unit.targetEntityId = null
                    unit.assignedBuildingId = null
                    if (unit.kind == EntityKind.CIVILIAN) {
                        unit.manualHoldTimerSec = PlaceholderTuning.CIVILIAN_MANUAL_HOLD_SEC
                        feedbackLabel = "ORDER: MOVE (HOLD 30s [PH])"
                    }
                    unit.targetX = ArenaMath.clampAxis(clampedX + ox, worldWidth, margin)
                    unit.targetY = ArenaMath.clampAxis(clampedY + oy, worldHeight, margin)
                }
            }
        }
        bursts.add(BurstEffect(clampedX, clampedY, 26f, markerColor, 0.42f, 0.42f))
        return feedbackLabel
    }

    fun orderSelectedClaimNearest(): Boolean {
        if (!canAcceptPlayerOrder()) return false
        val selected = entities.filter { it.selected && it.isMovablePlayerUnit }
        if (selected.isEmpty()) return false
        val first = selected.first()
        val passive = entities
            .filter { it.alive && it.faction == Faction.PASSIVE &&
                (it.kind == EntityKind.PASSIVE_BUILDING || it.kind == EntityKind.PASSIVE_VEHICLE) }
            .minByOrNull { ArenaMath.distance(first.x, first.y, it.x, it.y) }
            ?: return false
        selected.forEach {
            it.orderType = OrderType.CLAIM
            it.targetEntityId = passive.id
            it.targetX = passive.x
            it.targetY = passive.y
            it.assignedBuildingId = null
        }
        logEvent("ORDER", "Claiming ${passive.displayName}")
        return true
    }

    fun orderSelectedAttackNest(): Boolean {
        if (!canAcceptPlayerOrder()) return false
        val selected = entities.filter { it.selected && it.isMovablePlayerUnit }
        val nest = entities.firstOrNull { it.isFloodNest }
            ?: entities.firstOrNull { it.isFloodBody }
            ?: return false
        if (selected.isEmpty()) return false
        selected.forEach {
            it.orderType = OrderType.ATTACK
            it.targetEntityId = nest.id
            it.targetX = nest.x
            it.targetY = nest.y
            it.assignedBuildingId = null
        }
        logEvent("ORDER", "Engaging ${nest.displayName}")
        return true
    }

    fun orderSelectedHold() {
        if (!canAcceptPlayerOrder()) return
        entities.filter { it.selected && it.isMovablePlayerUnit }.forEach {
            it.orderType = OrderType.HOLD
            it.targetEntityId = null
            it.escortTargetId = null
            it.assignedBuildingId = null
        }
    }

    fun orderSelectedPatrol(wx: Float, wy: Float): Boolean {
        if (!canAcceptPlayerOrder()) return false
        val selected = entities.filter { it.selected && it.isMovablePlayerUnit }
        if (selected.isEmpty()) return false
        val cx = ArenaMath.clampAxis(wx, worldWidth, 24f)
        val cy = ArenaMath.clampAxis(wy, worldHeight, 24f)
        selected.forEachIndexed { idx, u ->
            val off = if (selected.size > 1) (idx - selected.size * 0.5f) * 26f else 0f
            u.orderType = OrderType.PATROL
            u.patrolAnchorX = u.x
            u.patrolAnchorY = u.y
            u.patrolForward = true
            u.targetEntityId = null
            u.escortTargetId = null
            u.assignedBuildingId = null
            u.targetX = ArenaMath.clampAxis(cx + off, worldWidth, u.radius + 8f)
            u.targetY = ArenaMath.clampAxis(cy, worldHeight, u.radius + 8f)
        }
        bursts.add(BurstEffect(cx, cy, 26f, 0xFF7BE8F8L, 0.42f, 0.42f))
        logEvent("ORDER", "Patrol route set for ${selected.size} unit(s)")
        return true
    }

    fun orderSelectedEscort(targetId: Int? = null): Boolean {
        if (!canAcceptPlayerOrder()) return false
        val selected = entities.filter { it.selected && it.isMovablePlayerUnit }
        if (selected.isEmpty()) return false
        val selectedIds = selected.map { it.id }.toSet()
        val ally = if (targetId != null) {
            entities.firstOrNull { it.id == targetId && it.alive && it.faction == Faction.UNSC }
        } else {
            val first = selected.first()
            entities
                .filter { it.alive && it.faction == Faction.UNSC && it.id !in selectedIds && it.isMovablePlayerUnit }
                .minByOrNull { ArenaMath.distance(first.x, first.y, it.x, it.y) }
        } ?: return false
        selected.forEach { u ->
            if (u.id != ally.id) {
                u.orderType = OrderType.ESCORT
                u.escortTargetId = ally.id
                u.targetEntityId = null
                u.assignedBuildingId = null
            }
        }
        logEvent("ORDER", "Escorting ${ally.displayName}")
        return true
    }

    fun assignControlGroup(group: Int): Int {
        if (!canAcceptPlayerOrder()) return 0
        if (group !in 1..2) return 0
        val selected = entities.filter { it.selected && it.isMovablePlayerUnit }
        if (selected.isEmpty()) return 0
        entities.filter { it.controlGroup == group }.forEach { it.controlGroup = null }
        selected.forEach { it.controlGroup = group }
        return selected.size
    }

    fun selectControlGroup(group: Int): Int {
        if (!canAcceptPlayerOrder()) return 0
        var count = 0
        entities.forEach { e ->
            val match = e.isMovablePlayerUnit && e.controlGroup == group
            e.selected = match
            if (match) count++
        }
        return count
    }

    /**
     * Bug 44: Strict Orbital Salvo validation — rejects non-finite, out-of-bounds, cooldown,
     * and no-fleet taps with explicit feedback. Works with ANY or NO unit selected.
     */
    fun orderOrbitalSupportWithResult(wx: Float, wy: Float): OrbitalOrderResult {
        if (!canAcceptPlayerOrder()) return OrbitalOrderResult.Invalid(orderBlockedReason())
        if (!wx.isFinite() || !wy.isFinite()) {
            return OrbitalOrderResult.Invalid("INVALID TARGET COORDINATES")
        }
        syncPlayerFleetFromActors()
        if (playerSpaceVehicles <= 0) {
            return OrbitalOrderResult.Invalid("NO FLEET IN ORBIT — 0 SHIPS ALIVE [PH]")
        }
        if (!isFleetPresentAt(activeLocationId)) {
            val activeName = strategicLocations.firstOrNull { it.id == activeLocationId }?.name ?: "SECTOR"
            return OrbitalOrderResult.Invalid("NO FLEET AT ${activeName.uppercase()} — FLY FLEET TO ORBIT FIRST")
        }
        if (orbitalSupportCooldownSec > 0f) {
            val sec = kotlin.math.ceil(orbitalSupportCooldownSec).toInt().coerceAtLeast(1)
            return OrbitalOrderResult.Invalid("ORBITAL COOLDOWN ${sec}s [PH]")
        }
        if (wx < 0f || wx > worldWidth || wy < 0f || wy > worldHeight) {
            return OrbitalOrderResult.Invalid("INVALID TARGET: OUTSIDE ARENA")
        }
        val tx = ArenaMath.clampAxis(wx, worldWidth, 24f)
        val ty = ArenaMath.clampAxis(wy, worldHeight, 24f)
        orbitalSupportCooldownSec = PlaceholderTuning.ORBITAL_SUPPORT_COOLDOWN_SEC
        val blastRadius = PlaceholderTuning.ORBITAL_BLAST_RADIUS
        var hits = 0
        entities.toList().filter { it.alive && it.faction == Faction.FLOOD }.forEach { f ->
            if (ArenaMath.distance(tx, ty, f.x, f.y) <= blastRadius + f.radius) {
                f.hp -= PlaceholderTuning.ORBITAL_SALVO_DAMAGE
                f.hitFlashTimer = 0.25f
                hits++
                if (f.hp <= 0f) f.alive = false
            }
        }
        bursts.add(BurstEffect(tx, ty, blastRadius, 0xFF7BE8F8L, 0.72f, 0.72f))
        bursts.add(BurstEffect(tx, ty, blastRadius * 0.55f, 0xFFFFE082L, 0.55f, 0.55f))
        logEvent("ORBITAL", "Orbital fleet salvo struck (${tx.toInt()},${ty.toInt()}) — $hits hit(s)!", isAlert = true)
        return OrbitalOrderResult.Fired(tx, ty, hits)
    }

    fun orderOrbitalSupportAt(wx: Float, wy: Float): Boolean =
        orderOrbitalSupportWithResult(wx, wy) is OrbitalOrderResult.Fired

    // ---------- Bug 44: Separate Embark / Unload / Lift-to-Orbit / Land / Air Dock ----------

    fun findTransport(transportId: Int? = null): SimEntity? {
        if (transportId != null) {
            return entities.firstOrNull { it.id == transportId && it.alive && it.faction == Faction.UNSC && it.isTransport }
        }
        val selectedUnits = entities.filter { it.selected && it.canEmbarkInTransport }
        val refX = selectedUnits.firstOrNull()?.x ?: hqPos.first
        val refY = selectedUnits.firstOrNull()?.y ?: hqPos.second
        return entities
            .filter { it.alive && it.faction == Faction.UNSC && it.isTransport }
            .minByOrNull { ArenaMath.distance(refX, refY, it.x, it.y) }
    }

    fun orderSelectedEmbark(transportId: Int? = null): String {
        if (!canAcceptPlayerOrder()) return orderBlockedReason()
        val transport = findTransport(transportId)
            ?: return "NO DROPSHIP TRANSPORT ON PLANET"
        val cap = transport.cargoCapacity.takeIf { it > 0 } ?: PlaceholderTuning.PELICAN_CARGO_CAPACITY
        val remainingBefore = (cap - transport.cargoUsedSlots).coerceAtLeast(0)
        if (remainingBefore <= 0) {
            return "TRANSPORT FULL (${transport.cargoUsedSlots}/$cap) [PH]"
        }
        val candidates = entities.toList().filter { it.selected && it.canEmbarkInTransport && it.id != transport.id }
        if (candidates.isEmpty()) {
            return "SELECT CIVS, INFANTRY, OR VEHICLES FIRST"
        }
        var boardedNow = 0
        var enRoute = 0
        var skippedFull = 0
        var projectedUsed = transport.cargoUsedSlots
        for (unit in candidates) {
            val weight = unit.cargoWeight
            if (projectedUsed + weight > cap) {
                skippedFull++
                continue
            }
            projectedUsed += weight
            val dist = ArenaMath.distance(unit.x, unit.y, transport.x, transport.y)
            if (dist <= PlaceholderTuning.EMBARK_RADIUS + transport.radius) {
                if (boardUnitIntoTransport(unit, transport)) boardedNow++
            } else {
                unit.orderType = OrderType.EMBARK
                unit.targetEntityId = transport.id
                unit.targetX = transport.x
                unit.targetY = transport.y
                unit.assignedBuildingId = null
                unit.escortTargetId = null
                enRoute++
            }
        }
        return when {
            boardedNow == 0 && enRoute == 0 && skippedFull > 0 ->
                "NO ROOM IN ${transport.displayName.uppercase()} (${transport.cargoUsedSlots}/$cap) [PH]"
            boardedNow > 0 && enRoute > 0 ->
                "EMBARKED $boardedNow · $enRoute EN ROUTE (${transport.cargoUsedSlots}/$cap)"
            boardedNow > 0 ->
                "EMBARKED $boardedNow (${transport.cargoUsedSlots}/$cap) [PH]"
            else ->
                "$enRoute UNIT(S) MOVING TO EMBARK [PH]"
        }
    }

    private fun boardUnitIntoTransport(unit: SimEntity, transport: SimEntity): Boolean {
        if (!unit.alive || !transport.alive || !unit.canEmbarkInTransport) return false
        val cap = transport.cargoCapacity.takeIf { it > 0 } ?: PlaceholderTuning.PELICAN_CARGO_CAPACITY
        if (transport.cargoUsedSlots + unit.cargoWeight > cap) return false
        val stored = unit.copy(
            selected = false,
            assignedBuildingId = null,
            targetEntityId = null,
            escortTargetId = null,
            orderType = OrderType.IDLE,
            alive = true,
        )
        transport.embarkedCargo = transport.embarkedCargo + stored
        unit.selected = false
        unit.assignedBuildingId = null
        unit.alive = false
        entities.removeAll { it.id == unit.id }
        bursts.add(BurstEffect(transport.x, transport.y, transport.radius + 14f, 0xFF5FA8D3L, 0.35f, 0.35f))
        logEvent("EMBARK", "${unit.displayName} boarded ${transport.displayName} (${transport.cargoUsedSlots}/$cap)")
        return true
    }

    fun unloadTransportCargo(transportId: Int): Int {
        if (!canAcceptPlayerOrder()) return 0
        val transport = findTransport(transportId) ?: return 0
        if (transport.embarkedCargo.isEmpty()) return 0
        val cargoList = transport.embarkedCargo.toList()
        transport.embarkedCargo = emptyList()
        cargoList.forEachIndexed { idx, stored ->
            val angle = idx * (2f * Math.PI.toFloat() / cargoList.size.coerceAtLeast(1))
            val spread = 38f + (idx / 6) * 20f
            val ux = ArenaMath.clampAxis(transport.x + cos(angle) * spread, worldWidth, stored.radius + 12f)
            val uy = ArenaMath.clampAxis(transport.y + sin(angle) * spread, worldHeight, stored.radius + 12f)
            val restored = stored.copy(
                x = ux,
                y = uy,
                targetX = ux,
                targetY = uy,
                orderType = OrderType.IDLE,
                targetEntityId = null,
                assignedBuildingId = null,
                selected = false,
                alive = true,
            )
            entities.add(restored)
        }
        bursts.add(BurstEffect(transport.x, transport.y, 44f, 0xFFB4CC82L, 0.45f, 0.45f))
        logEvent("UNLOAD", "${transport.displayName} unloaded ${cargoList.size} unit(s)")
        return cargoList.size
    }

    fun liftTransportToOrbit(transportId: Int): Boolean {
        if (!canAcceptPlayerOrder()) return false
        val transport = findTransport(transportId) ?: return false
        val activeLoc = strategicLocations.firstOrNull { it.id == activeLocationId } ?: return false
        val cargoSnapshot = transport.embarkedCargo.toList()
        val cargoSummaryText = if (cargoSnapshot.isEmpty()) {
            "Empty Dropship"
        } else {
            "${cargoSnapshot.size} unit(s): " + cargoSnapshot.joinToString(", ") { it.displayName }
        }
        val orbitX = WrapMath.wrap(activeLoc.x + 54f, SpaceCatalog.SPACE_WIDTH)
        val orbitY = WrapMath.wrap(activeLoc.y - 72f, SpaceCatalog.SPACE_HEIGHT)
        val spaceShip = SpaceActor(
            id = nextSpaceActorId++,
            kind = SpaceActorKind.UNSC_TRANSPORT,
            faction = Faction.UNSC,
            label = "Dropship (${cargoSnapshot.size})",
            x = orbitX,
            y = orbitY,
            originId = activeLoc.id,
            targetId = activeLoc.id,
            spriteId = transport.spriteId,
            cargoSummary = cargoSummaryText,
            selected = true,
            hp = transport.hp,
            maxHp = transport.maxHp,
            damage = 16f,
            attackRange = 155f,
            fireInterval = 0.85f,
            orderType = SpaceOrderType.HOLD,
            controlGroup = transport.controlGroup ?: 1,
            speed = 96f,
            radius = 26f,
            isPersistentShip = true,
            cargoUnits = cargoSnapshot,
        )
        spaceActors.forEach { it.selected = false }
        spaceActors.add(spaceShip)
        syncPlayerFleetFromActors()
        transport.embarkedCargo = emptyList()
        transport.alive = false
        entities.removeAll { it.id == transport.id }
        addSpaceAlert(activeLoc.id, "${transport.displayName} lifted to orbit (${cargoSnapshot.size} onboard)", isFlood = false)
        logEvent("ORBIT", "${transport.displayName} lifted to orbit with ${cargoSnapshot.size} unit(s)", isAlert = true)
        return true
    }

    fun landSpaceTransportWithResult(spaceActorId: Int? = null): FleetActionResult {
        if (!canAcceptPlayerOrder()) return FleetActionResult(false, orderBlockedReason())
        syncPlayerFleetFromActors()
        val activeLoc = strategicLocations.firstOrNull { it.id == activeLocationId }
            ?: return FleetActionResult(false, "NO ACTIVE PLANET")
        val selectedShips = spaceActors.filter { it.alive && it.faction == Faction.UNSC && it.selected }
        val candidate: SpaceActor = if (spaceActorId != null) {
            spaceActors.firstOrNull {
                it.id == spaceActorId && it.alive && it.faction == Faction.UNSC &&
                    it.kind == SpaceActorKind.UNSC_TRANSPORT && it.isPersistentShip
            } ?: return FleetActionResult(false, "NO ORBITAL TRANSPORT READY TO LAND")
        } else if (selectedShips.isNotEmpty()) {
            // Build 1.0.27: Consider ANY selected eligible transport (never just primary/first ship);
            // escorts are never given a Land order. Prefer closest eligible transport to active planet.
            val eligibleSelected = selectedShips.filter(::isTransportEligibleToLand)
            if (eligibleSelected.isNotEmpty()) {
                eligibleSelected.minByOrNull {
                    WrapMath.distance(it.x, it.y, activeLoc.x, activeLoc.y, SpaceCatalog.SPACE_WIDTH, SpaceCatalog.SPACE_HEIGHT)
                } ?: return FleetActionResult(false, "NO ORBITAL TRANSPORT READY TO LAND")
            } else {
                val lockedConvoy = selectedShips.firstOrNull {
                    it.kind == SpaceActorKind.UNSC_TRANSPORT && it.isPersistentShip && it.isConvoyDelivery
                }
                if (lockedConvoy != null) {
                    return FleetActionResult(false, convoyLockReason(lockedConvoy))
                }
                return FleetActionResult(false, "NO ELIGIBLE TRANSPORT SELECTED")
            }
        } else {
            spaceActors.filter(::isTransportEligibleToLand).minByOrNull {
                WrapMath.distance(it.x, it.y, activeLoc.x, activeLoc.y, SpaceCatalog.SPACE_WIDTH, SpaceCatalog.SPACE_HEIGHT)
            } ?: return FleetActionResult(false, "NO ORBITAL TRANSPORT READY TO LAND")
        }

        if (candidate.isConvoyDelivery) {
            return FleetActionResult(false, convoyLockReason(candidate))
        }
        val dist = WrapMath.distance(candidate.x, candidate.y, activeLoc.x, activeLoc.y, SpaceCatalog.SPACE_WIDTH, SpaceCatalog.SPACE_HEIGHT)
        if (dist > PlaceholderTuning.FLEET_ARRIVAL_RADIUS) {
            return FleetActionResult(
                false,
                "TRANSPORT TOO FAR FROM ${activeLoc.name.uppercase()} (${dist.toInt()}u > ${PlaceholderTuning.FLEET_ARRIVAL_RADIUS.toInt()}u) — FLY TO ORBIT FIRST",
            )
        }

        val spec = UnitCatalog.specFor(UnitSpriteId.PELICAN)
            ?: return FleetActionResult(false, "DROPSHIP SPEC UNAVAILABLE")
        val dropX = ArenaMath.clampAxis(hqPos.first - 68f, worldWidth, 40f)
        val dropY = ArenaMath.clampAxis(hqPos.second - 96f, worldHeight, 40f)
        val landed = spawnCombatUnit(spec, dropX, dropY, selected = true)
        landed.hp = candidate.hp.coerceIn(1f, landed.maxHp)
        landed.isAirDocked = true
        landed.cargoCapacity = PlaceholderTuning.PELICAN_CARGO_CAPACITY
        landed.embarkedCargo = candidate.cargoUnits.toList()
        landed.controlGroup = candidate.controlGroup
        landed.orderType = OrderType.IDLE
        entities.forEach { if (it.id != landed.id) it.selected = false }

        candidate.cargoUnits = emptyList()
        candidate.alive = false
        spaceActors.removeAll { it.id == candidate.id }
        syncPlayerFleetFromActors()
        bursts.add(BurstEffect(dropX, dropY, 44f, 0xFF7BE8F8L, 0.45f, 0.45f))
        logEvent("LAND", "Dropship landed with ${landed.embarkedCargo.size} unit(s) onboard!", isAlert = true)
        addSpaceAlert(activeLocationId, "Dropship landed on ${activeLoc.name}", isFlood = false)
        return FleetActionResult(true, "DROPSHIP LANDED NEAR HQ")
    }

    fun landSpaceTransport(spaceActorId: Int? = null): Boolean =
        landSpaceTransportWithResult(spaceActorId).ok

    fun toggleAirDock(entityId: Int): Boolean {
        if (!canAcceptPlayerOrder()) return false
        val air = entities.firstOrNull { it.id == entityId && it.alive && it.faction == Faction.UNSC && it.isAirUnit() }
            ?: return false
        air.isAirDocked = !air.isAirDocked
        if (air.isAirDocked) {
            val dock = entities.firstOrNull { it.alive && it.buildingType == BuildingType.AIRPAD }
                ?: entities.firstOrNull { it.alive && it.buildingType == BuildingType.HQ }
            if (dock != null) {
                air.targetX = ArenaMath.clampAxis(dock.x - 68f, worldWidth, air.radius + 12f)
                air.targetY = ArenaMath.clampAxis(dock.y - 76f, worldHeight, air.radius + 12f)
            }
            air.orderType = OrderType.IDLE
        } else {
            air.orderType = OrderType.IDLE
        }
        logEvent("AIR", "${air.displayName}: ${if (air.isAirDocked) "DOCKING" else "HOVERING"}")
        return true
    }

    // ---------- Tick Step ----------

    fun tick(rawDt: Float) {
        if (phase != GamePhase.PLAYING) return
        val dt = rawDt.coerceIn(0f, 0.05f)
        if (dt <= 0f) return
        val startNs = System.nanoTime()
        simTimeSec += dt
        if (orbitalSupportCooldownSec > 0f) orbitalSupportCooldownSec = max(0f, orbitalSupportCooldownSec - dt)
        if (fleetStrikeCooldownSec > 0f) fleetStrikeCooldownSec = max(0f, fleetStrikeCooldownSec - dt)
        if (cityHelpAlertCooldownSec > 0f) cityHelpAlertCooldownSec = max(0f, cityHelpAlertCooldownSec - dt)

        tracers.forEach { it.ttl -= dt }
        tracers.removeAll { it.ttl <= 0f }
        bursts.forEach { it.ttl -= dt }
        bursts.removeAll { it.ttl <= 0f }

        tickEntitiesPass(dt)
        // Release surviving cargo if a transport is destroyed on the surface
        val dyingTransports = entities.filter { !it.alive && it.embarkedCargo.isNotEmpty() }
        for (dtp in dyingTransports) {
            val survivors = dtp.embarkedCargo.toList()
            dtp.embarkedCargo = emptyList()
            survivors.forEachIndexed { idx, stored ->
                val sx = ArenaMath.clampAxis(dtp.x + (idx % 2) * 20f - 10f, worldWidth, stored.radius + 8f)
                val sy = ArenaMath.clampAxis(dtp.y + (idx / 2) * 20f - 10f, worldHeight, stored.radius + 8f)
                entities.add(stored.copy(x = sx, y = sy, orderType = OrderType.IDLE, selected = false, alive = true))
            }
            logEvent("EVAC", "${dtp.displayName} destroyed — ${survivors.size} occupant(s) escaped", isAlert = true)
        }

        entities.removeAll { !it.alive }

        // Build 1.0.20: Local-only auto-staffing + slow galaxy-wide civilian auto-spawn [PH 45s - 3s/Hab, min 20s]
        autoStaffCooldownSec -= dt
        if (autoStaffCooldownSec <= 0f) {
            autoStaffCooldownSec = 0.5f
            autoAssignIdleStaffLocal()
        }
        tickCivilianSpawn(dt)
        syncActiveLocationStats()

        // Bug 41 / Build 1.0.23: Run Ring's real autonomous Flood & passive outpost ecosystem in the background,
        // and sync stats even when Ring is cleared if stale pod infestation % remains.
        if (activeLocationId != SpaceCatalog.ID_RING) {
            val ringState = sectorStates[SpaceCatalog.ID_RING]
            val ringLoc = strategicLocations.firstOrNull { it.id == SpaceCatalog.ID_RING }
            val hasRingFlood = ringState != null && ringState.entities.any { it.isFloodBody || it.isFloodNest }
            if (ringState != null && ringLoc != null && (hasRingFlood || ringState.spacePodInfestationPct > 0)) {
                if (hasRingFlood) {
                    runInSectorState(ringState, suppressLogs = !ringLoc.floodDiscovered, background = true) {
                        tickEntitiesPass(dt)
                        entities.removeAll { !it.alive }
                    }
                }
                syncRingLocationStats()
            }
        }

        tickSpaceActors(dt)
        enforceListCaps()
        evaluateEndConditions()
        lastTickTimeMs = (System.nanoTime() - startNs) / 1_000_000f
    }

    fun enforceListCaps() {
        while (eventLog.size > PlaceholderTuning.MAX_EVENT_LOG) eventLog.removeAt(eventLog.lastIndex)
        while (spaceAlerts.size > PlaceholderTuning.MAX_SPACE_ALERTS) spaceAlerts.removeAt(spaceAlerts.lastIndex)
        while (corruptionPatches.size > PlaceholderTuning.MAX_CORRUPTION_PATCHES) corruptionPatches.removeAt(0)
        while (tracers.size > PlaceholderTuning.MAX_TRACERS) tracers.removeAt(0)
        while (bursts.size > PlaceholderTuning.MAX_BURSTS) bursts.removeAt(0)
        while (spaceTracers.size > PlaceholderTuning.MAX_SPACE_TRACERS) spaceTracers.removeAt(0)
        while (spaceBursts.size > PlaceholderTuning.MAX_SPACE_BURSTS) spaceBursts.removeAt(0)
        sectorStates.values.forEach { st ->
            while (st.corruptionPatches.size > PlaceholderTuning.MAX_CORRUPTION_PATCHES) {
                st.corruptionPatches.removeAt(0)
            }
        }
    }

    fun saveToJson(): String {
        saveCurrentSectorState()
        val persistedSectors = sectorStates.entries.map { (id, st) ->
            GameSaveCodec.PersistedSectorData(
                id = id,
                entities = st.entities.toList(),
                corruptionPatches = st.corruptionPatches.toList(),
                totalInitialPassives = st.totalInitialPassives,
                consumedPassiveAssets = st.consumedPassiveAssets,
                consumedHostCount = st.consumedHostCount,
                floodMass = st.floodMass,
                podLaunchMass = st.podLaunchMass,
                totalMassEarned = st.totalMassEarned,
                floodStage = st.floodStage,
                wavesLaunched = st.wavesLaunched,
                hqPos = st.hqPos,
                colonyPos = st.colonyPos,
                nestPos = st.nestPos,
                spacePodInfestationPct = st.spacePodInfestationPct,
            )
        }
        return GameSaveCodec.encode(
            GameSaveCodec.PersistedGameState(
                schemaVersion = GameSaveCodec.SAVE_SCHEMA_VERSION,
                buildVersion = PlaceholderTuning.BUILD_VERSION,
                worldSeed = worldSeed,
                phase = phase,
                simTimeSec = simTimeSec,
                activeLocationId = activeLocationId,
                selectedLocationId = selectedLocationId,
                floodStartRingId = floodStartRingId,
                nextEntityId = nextEntityId,
                nextEventId = nextEventId,
                nextQueueId = nextQueueId,
                nextSpaceActorId = nextSpaceActorId,
                nextSpaceAlertId = nextSpaceAlertId,
                supply = supply,
                credits = credits,
                floodMass = floodMass,
                podLaunchMass = podLaunchMass,
                totalMassEarned = totalMassEarned,
                floodStage = floodStage,
                consumedHostCount = consumedHostCount,
                wavesLaunched = wavesLaunched,
                totalInitialPassives = totalInitialPassives,
                consumedPassiveAssets = consumedPassiveAssets,
                orbitalSupportCooldownSec = orbitalSupportCooldownSec,
                cityHelpAlertCooldownSec = cityHelpAlertCooldownSec,
                cityHelpAlertActive = cityHelpAlertActive,
                fleetCargoPreview = fleetCargoPreview,
                civilianSpawnTimerSec = civilianSpawnTimerSec,
                playerSpaceVehicles = playerSpaceVehicles,
                fleetSpriteIds = fleetSpriteIds.toList(),
                hqPos = hqPos,
                colonyPos = colonyPos,
                nestPos = nestPos,
                activeEntities = entities.toList(),
                activeCorruption = corruptionPatches.toList(),
                eventLog = eventLog.toList(),
                strategicLocations = strategicLocations.toList(),
                spaceActors = spaceActors.toList(),
                spaceAlerts = spaceAlerts.toList(),
                sectorStates = persistedSectors,
                spacePodInfestationPct = spacePodInfestationPct,
                fleetStrikeCooldownSec = fleetStrikeCooldownSec,
            ),
        )
    }

    fun loadFromJson(json: String) {
        val loaded = GameSaveCodec.decode(json)
        worldSeed = loaded.worldSeed
        rng = Random(loaded.worldSeed)
        phase = loaded.phase
        simTimeSec = loaded.simTimeSec
        activeLocationId = loaded.activeLocationId
        selectedLocationId = loaded.selectedLocationId
        floodStartRingId = loaded.floodStartRingId
        nextEntityId = loaded.nextEntityId
        nextEventId = loaded.nextEventId
        nextQueueId = loaded.nextQueueId
        nextSpaceActorId = loaded.nextSpaceActorId
        nextSpaceAlertId = loaded.nextSpaceAlertId
        supply = loaded.supply
        credits = loaded.credits
        floodMass = loaded.floodMass
        podLaunchMass = loaded.podLaunchMass
        totalMassEarned = loaded.totalMassEarned
        floodStage = loaded.floodStage
        consumedHostCount = loaded.consumedHostCount
        wavesLaunched = loaded.wavesLaunched
        totalInitialPassives = loaded.totalInitialPassives
        consumedPassiveAssets = loaded.consumedPassiveAssets
        orbitalSupportCooldownSec = loaded.orbitalSupportCooldownSec
        fleetStrikeCooldownSec = loaded.fleetStrikeCooldownSec
        spacePodInfestationPct = loaded.spacePodInfestationPct
        cityHelpAlertCooldownSec = loaded.cityHelpAlertCooldownSec
        cityHelpAlertActive = loaded.cityHelpAlertActive
        fleetCargoPreview = loaded.fleetCargoPreview
        civilianSpawnTimerSec = loaded.civilianSpawnTimerSec
        autoStaffCooldownSec = 0f
        playerSpaceVehicles = loaded.playerSpaceVehicles
        fleetSpriteIds.clear()
        fleetSpriteIds.addAll(loaded.fleetSpriteIds)
        hqPos = loaded.hqPos
        colonyPos = loaded.colonyPos
        nestPos = loaded.nestPos
        entities.clear()
        entities.addAll(loaded.activeEntities)
        corruptionPatches.clear()
        corruptionPatches.addAll(loaded.activeCorruption)
        eventLog.clear()
        eventLog.addAll(loaded.eventLog)
        strategicLocations.clear()
        strategicLocations.addAll(loaded.strategicLocations)
        spaceActors.clear()
        spaceActors.addAll(loaded.spaceActors)
        spaceAlerts.clear()
        spaceAlerts.addAll(loaded.spaceAlerts)
        tracers.clear()
        bursts.clear()
        spaceTracers.clear()
        spaceBursts.clear()
        sectorStates.clear()
        loaded.sectorStates.forEach { sec ->
            sectorStates[sec.id] = SurfaceSectorState(
                entities = sec.entities.toMutableList(),
                corruptionPatches = sec.corruptionPatches.toMutableList(),
                totalInitialPassives = sec.totalInitialPassives,
                consumedPassiveAssets = sec.consumedPassiveAssets,
                consumedHostCount = sec.consumedHostCount,
                floodMass = sec.floodMass,
                podLaunchMass = sec.podLaunchMass,
                totalMassEarned = sec.totalMassEarned,
                floodStage = sec.floodStage,
                wavesLaunched = sec.wavesLaunched,
                hqPos = sec.hqPos,
                colonyPos = sec.colonyPos,
                nestPos = sec.nestPos,
                spacePodInfestationPct = sec.spacePodInfestationPct,
            )
        }
        syncPlayerFleetFromActors()
        enforceListCaps()
        syncActiveLocationStats()
        syncRingLocationStats()
    }

    /** Build 1.0.16 invariant audit helper: returns list of violations (empty == clean). */
    fun verifyStateInvariants(): List<String> {
        val issues = mutableListOf<String>()
        val seenIds = HashSet<Int>()
        for (e in entities) {
            if (!seenIds.add(e.id)) issues.add("Duplicate active entity id=${e.id}")
            for (c in e.embarkedCargo) {
                if (!seenIds.add(c.id)) issues.add("Duplicate embarked entity id=${c.id}")
            }
        }
        for (actor in spaceActors) {
            for (c in actor.cargoUnits) {
                if (!seenIds.add(c.id)) issues.add("Duplicate space cargo entity id=${c.id}")
            }
        }
        for ((secId, st) in sectorStates) {
            if (secId == activeLocationId) continue
            for (e in st.entities) {
                if (!seenIds.add(e.id)) issues.add("Duplicate entity id=${e.id} in sector $secId")
            }
        }
        if (eventLog.size > PlaceholderTuning.MAX_EVENT_LOG) issues.add("eventLog exceeded cap")
        if (spaceAlerts.size > PlaceholderTuning.MAX_SPACE_ALERTS) issues.add("spaceAlerts exceeded cap")
        if (corruptionPatches.size > PlaceholderTuning.MAX_CORRUPTION_PATCHES) issues.add("corruptionPatches exceeded cap")
        return issues
    }

    private fun tickEntitiesPass(dt: Float) {
        val staffCounts = computeStaffCounts()
        val powerState = computeLocalPowerState(staffCounts)

        val current = entities.toList()
        for (e in current) {
            if (!e.alive) continue
            if (e.hitFlashTimer > 0f) e.hitFlashTimer = max(0f, e.hitFlashTimer - dt)
            if (e.muzzleFlashTimer > 0f) e.muzzleFlashTimer = max(0f, e.muzzleFlashTimer - dt)
            if (e.attackCooldown > 0f) e.attackCooldown = max(0f, e.attackCooldown - dt)
            if (e.shapeShiftCooldown > 0f) e.shapeShiftCooldown = max(0f, e.shapeShiftCooldown - dt)
            if (e.manualHoldTimerSec > 0f) e.manualHoldTimerSec = max(0f, e.manualHoldTimerSec - dt)

            when (e.faction) {
                Faction.UNSC -> tickUnscEntity(e, dt, staffCounts[e.id] ?: 0, e.id !in powerState.pausedBuildingIds)
                Faction.FLOOD -> tickFloodEntity(e, dt)
                Faction.PASSIVE -> tickPassiveEntity(e, dt)
            }
        }
    }

    private fun tickUnscEntity(e: SimEntity, dt: Float, staffCount: Int, isBuildingPowered: Boolean) {
        when (e.kind) {
            EntityKind.UNSC_BUILDING -> tickUnscBuilding(e, dt, staffCount, isBuildingPowered)
            EntityKind.MARINE_SQUAD, EntityKind.UNSC_COMBAT_UNIT -> {
                val spec = UnitCatalog.specFor(e.spriteId)
                val range = spec?.range ?: PlaceholderTuning.MARINE_RANGE
                val dmg = spec?.damage ?: PlaceholderTuning.MARINE_DAMAGE
                val fireInt = spec?.fireInterval ?: PlaceholderTuning.MARINE_FIRE_INTERVAL
                val speed = spec?.speed ?: PlaceholderTuning.SPEED_MARINE_SQUAD
                val enemy = findTargetEntity(e.targetEntityId)?.takeIf { it.faction == Faction.FLOOD }
                    ?: findNearestFlood(e, range)
                if (e.orderType == OrderType.ATTACK && enemy != null) {
                    val dist = ArenaMath.distance(e.x, e.y, enemy.x, enemy.y)
                    if (dist <= range) {
                        faceEntity(e, enemy, dt)
                        tryFireAt(e, enemy, dmg, fireInt, tracerColorFor(e.spriteId))
                    } else {
                        moveTowards(e, enemy.x, enemy.y, speed, dt)
                    }
                } else {
                    when (e.orderType) {
                        OrderType.MOVE -> if (moveTowards(e, e.targetX, e.targetY, speed, dt)) e.orderType = OrderType.IDLE
                        OrderType.CLAIM -> tickClaimOrder(e, speed, dt)
                        OrderType.PATROL -> {
                            val px = if (e.patrolForward) e.targetX else e.patrolAnchorX
                            val py = if (e.patrolForward) e.targetY else e.patrolAnchorY
                            if (moveTowards(e, px, py, speed * 0.58f, dt)) e.patrolForward = !e.patrolForward
                        }
                        OrderType.ESCORT -> {
                            val ally = findTargetEntity(e.escortTargetId)
                            if (ally == null || !ally.alive) {
                                e.escortTargetId = null
                                e.orderType = OrderType.IDLE
                            } else {
                                val dist = ArenaMath.distance(e.x, e.y, ally.x, ally.y)
                                if (dist > ally.radius + 46f) {
                                    moveTowards(e, ally.x, ally.y, speed, dt)
                                }
                            }
                        }
                        OrderType.EMBARK -> {
                            val transport = findTransport(e.targetEntityId)
                            if (transport == null) {
                                e.targetEntityId = null
                                e.orderType = OrderType.IDLE
                            } else if (ArenaMath.distance(e.x, e.y, transport.x, transport.y) <= PlaceholderTuning.EMBARK_RADIUS + transport.radius) {
                                if (!boardUnitIntoTransport(e, transport)) {
                                    e.targetEntityId = null
                                    e.orderType = OrderType.IDLE
                                }
                            } else {
                                moveTowards(e, transport.x, transport.y, speed, dt)
                            }
                        }
                        OrderType.IDLE -> if (e.isAirUnit()) {
                            if (e.isAirDocked) {
                                // Docked air unit settles gently with damped momentum so Embark/Lift is steady
                                e.velocityX *= (1f - 5f * dt).coerceIn(0f, 1f)
                                e.velocityY *= (1f - 5f * dt).coerceIn(0f, 1f)
                            } else {
                                // Rusted-Warfare style smooth hover-orbit / airpad dock drift when idle
                                val dock = entities.firstOrNull { it.alive && it.buildingType == BuildingType.AIRPAD }
                                val ax = dock?.x ?: e.targetX
                                val ay = dock?.y ?: e.targetY
                                val orbitAng = simTimeSec * 0.9f + e.id * 1.4f
                                val ox = ArenaMath.clampAxis(ax + cos(orbitAng) * 44f, worldWidth, e.radius + 8f)
                                val oy = ArenaMath.clampAxis(ay + sin(orbitAng) * 44f, worldHeight, e.radius + 8f)
                                moveTowards(e, ox, oy, speed * 0.48f, dt)
                            }
                        }
                        else -> Unit
                    }
                    if (enemy != null && ArenaMath.distance(e.x, e.y, enemy.x, enemy.y) <= range) {
                        faceEntity(e, enemy, dt)
                        tryFireAt(e, enemy, dmg, fireInt, tracerColorFor(e.spriteId))
                    }
                }
            }
            EntityKind.CIVILIAN -> {
                when (e.orderType) {
                    OrderType.MOVE -> if (moveTowards(e, e.targetX, e.targetY, PlaceholderTuning.SPEED_CIVILIAN, dt)) e.orderType = OrderType.IDLE
                    OrderType.CLAIM -> tickClaimOrder(e, PlaceholderTuning.SPEED_CIVILIAN, dt)
                    OrderType.PATROL -> {
                        val px = if (e.patrolForward) e.targetX else e.patrolAnchorX
                        val py = if (e.patrolForward) e.targetY else e.patrolAnchorY
                        if (moveTowards(e, px, py, PlaceholderTuning.SPEED_CIVILIAN * 0.55f, dt)) e.patrolForward = !e.patrolForward
                    }
                    OrderType.ESCORT -> {
                        val ally = findTargetEntity(e.escortTargetId)
                        if (ally == null || !ally.alive) {
                            e.escortTargetId = null
                            e.orderType = OrderType.IDLE
                        } else if (ArenaMath.distance(e.x, e.y, ally.x, ally.y) > ally.radius + 42f) {
                            moveTowards(e, ally.x, ally.y, PlaceholderTuning.SPEED_CIVILIAN, dt)
                        }
                    }
                    OrderType.STAFF -> {
                        val bldg = findTargetEntity(e.assignedBuildingId)
                        if (bldg == null || !bldg.isAnyPlayerBuilding) {
                            e.assignedBuildingId = null
                            e.orderType = OrderType.IDLE
                        } else {
                            val dist = ArenaMath.distance(e.x, e.y, bldg.x, bldg.y)
                            if (dist > bldg.radius + 36f) {
                                moveTowards(e, bldg.x, bldg.y, PlaceholderTuning.SPEED_CIVILIAN, dt)
                            } else {
                                if (bldg.kind == EntityKind.PASSIVE_BUILDING) {
                                    supply += PlaceholderTuning.CLAIMED_PASSIVE_SUPPLY_PER_STAFF * dt
                                }
                                // Autonomous gentle work loop around assigned building so base feels alive
                                val workAng = simTimeSec * 0.55f + e.id * 1.35f
                                val wx = ArenaMath.clampAxis(bldg.x + cos(workAng) * (bldg.radius + 18f), worldWidth, e.radius + 8f)
                                val wy = ArenaMath.clampAxis(bldg.y + sin(workAng) * (bldg.radius + 18f), worldHeight, e.radius + 8f)
                                moveTowards(e, wx, wy, PlaceholderTuning.SPEED_CIVILIAN * 0.34f, dt)
                            }
                        }
                    }
                    OrderType.EMBARK -> {
                        val transport = findTransport(e.targetEntityId)
                        if (transport == null) {
                            e.targetEntityId = null
                            e.orderType = OrderType.IDLE
                        } else if (ArenaMath.distance(e.x, e.y, transport.x, transport.y) <= PlaceholderTuning.EMBARK_RADIUS + transport.radius) {
                            if (!boardUnitIntoTransport(e, transport)) {
                                e.targetEntityId = null
                                e.orderType = OrderType.IDLE
                            }
                        } else {
                            moveTowards(e, transport.x, transport.y, PlaceholderTuning.SPEED_CIVILIAN, dt)
                        }
                    }
                    else -> {
                        if (e.spriteId == UnitSpriteId.CIV_MILITIA) {
                            val enemy = findNearestFlood(e, PlaceholderTuning.MILITIA_RANGE)
                            if (enemy != null) {
                                tryFireAt(e, enemy, PlaceholderTuning.MILITIA_DAMAGE, PlaceholderTuning.MILITIA_FIRE_INTERVAL, 0xFFB8E2F8L)
                            }
                        }
                    }
                }
            }
            EntityKind.PASSIVE_VEHICLE -> {
                when (e.orderType) {
                    OrderType.MOVE -> if (moveTowards(e, e.targetX, e.targetY, PlaceholderTuning.SPEED_VEHICLE, dt)) e.orderType = OrderType.IDLE
                    OrderType.CLAIM -> tickClaimOrder(e, PlaceholderTuning.SPEED_VEHICLE, dt)
                    OrderType.PATROL -> {
                        val px = if (e.patrolForward) e.targetX else e.patrolAnchorX
                        val py = if (e.patrolForward) e.targetY else e.patrolAnchorY
                        if (moveTowards(e, px, py, PlaceholderTuning.SPEED_VEHICLE * 0.65f, dt)) e.patrolForward = !e.patrolForward
                    }
                    OrderType.ESCORT -> {
                        val ally = findTargetEntity(e.escortTargetId)
                        if (ally == null || !ally.alive) {
                            e.escortTargetId = null
                            e.orderType = OrderType.IDLE
                        } else if (ArenaMath.distance(e.x, e.y, ally.x, ally.y) > ally.radius + 54f) {
                            moveTowards(e, ally.x, ally.y, PlaceholderTuning.SPEED_VEHICLE, dt)
                        }
                    }
                    OrderType.EMBARK -> {
                        val transport = findTransport(e.targetEntityId)
                        if (transport == null) {
                            e.targetEntityId = null
                            e.orderType = OrderType.IDLE
                        } else if (ArenaMath.distance(e.x, e.y, transport.x, transport.y) <= PlaceholderTuning.EMBARK_RADIUS + transport.radius) {
                            if (!boardUnitIntoTransport(e, transport)) {
                                e.targetEntityId = null
                                e.orderType = OrderType.IDLE
                            }
                        } else {
                            moveTowards(e, transport.x, transport.y, PlaceholderTuning.SPEED_VEHICLE, dt)
                        }
                    }
                    else -> Unit
                }
            }
            else -> Unit
        }
    }

    private fun tickPassiveEntity(e: SimEntity, dt: Float) {
        if (e.kind != EntityKind.CIVILIAN) return

        // Bug 41: Passive military militia patrols city, reacts to Flood, defends civilians/buildings & calls HELP!
        if (e.spriteId == UnitSpriteId.CIV_MILITIA) {
            val threat = findNearestFlood(e, PlaceholderTuning.MILITIA_DETECT_RANGE)
            if (threat != null) {
                if (!isBackgroundTick) {
                    cityHelpAlertActive = true
                    if (cityHelpAlertCooldownSec <= 0f) {
                        cityHelpAlertCooldownSec = PlaceholderTuning.MILITIA_HELP_COOLDOWN_SEC
                        logEvent("HELP", "Passive colony militia under Paratelevore attack — requesting CDF help!", isFlood = true, isAlert = true)
                        addSpaceAlert(activeLocationId, "Colony distress call: The Paratelevore attacking civilians!", isFlood = true)
                    }
                }
                val dist = ArenaMath.distance(e.x, e.y, threat.x, threat.y)
                if (dist <= PlaceholderTuning.MILITIA_RANGE) {
                    faceEntity(e, threat, dt)
                    tryFireAt(e, threat, PlaceholderTuning.MILITIA_DAMAGE, PlaceholderTuning.MILITIA_FIRE_INTERVAL, 0xFFB8E2F8L)
                } else {
                    moveTowards(e, threat.x, threat.y, PlaceholderTuning.SPEED_CIVILIAN * 0.85f, dt)
                }
                return
            }
            if (e.orderType == OrderType.PATROL) {
                val px = if (e.patrolForward) e.targetX else e.patrolAnchorX
                val py = if (e.patrolForward) e.targetY else e.patrolAnchorY
                if (moveTowards(e, px, py, PlaceholderTuning.SPEED_CIVILIAN * 0.55f, dt)) {
                    e.patrolForward = !e.patrolForward
                }
            }
            return
        }

        // Bug 41: Passive civilians flee Flood; otherwise travel between city buildings & vehicles!
        val danger = findNearestFlood(e, PlaceholderTuning.CIVILIAN_FLEE_RANGE)
        if (danger != null) {
            e.isFleeing = true
            val dx = ArenaMath.delta(danger.x, e.x)
            val dy = ArenaMath.delta(danger.y, e.y)
            val dist = hypot(dx, dy).coerceAtLeast(1f)
            val fleeX = ArenaMath.clampAxis(e.x + (dx / dist) * 180f, worldWidth, e.radius + 12f)
            val fleeY = ArenaMath.clampAxis(e.y + (dy / dist) * 180f, worldHeight, e.radius + 12f)
            moveTowards(e, fleeX, fleeY, PlaceholderTuning.SPEED_CIVILIAN * 1.05f, dt)
            return
        }
        e.isFleeing = false

        when (e.orderType) {
            OrderType.WORK -> {
                val allStops = entities.filter {
                    it.alive && it.faction == Faction.PASSIVE &&
                        (it.kind == EntityKind.PASSIVE_BUILDING || it.kind == EntityKind.PASSIVE_VEHICLE)
                }
                val localStops = allStops.filter {
                    ArenaMath.distance(it.x, it.y, e.patrolAnchorX, e.patrolAnchorY) <= 360f
                }
                val stops = localStops.ifEmpty { allStops }
                if (stops.isNotEmpty()) {
                    val dest = stops[e.patrolWaypointIndex % stops.size]
                    if (moveTowards(e, dest.x, dest.y, PlaceholderTuning.SPEED_CIVILIAN * 0.42f, dt) ||
                        ArenaMath.distance(e.x, e.y, dest.x, dest.y) <= dest.radius + 22f
                    ) {
                        e.patrolWaypointIndex = (e.patrolWaypointIndex + 1) % stops.size
                    }
                }
            }
            OrderType.PATROL -> {
                val px = if (e.patrolForward) e.targetX else e.patrolAnchorX
                val py = if (e.patrolForward) e.targetY else e.patrolAnchorY
                if (moveTowards(e, px, py, PlaceholderTuning.SPEED_CIVILIAN * 0.35f, dt)) {
                    e.patrolForward = !e.patrolForward
                }
            }
            else -> Unit
        }
    }

    private fun tickUnscBuilding(e: SimEntity, dt: Float, staffCount: Int, isBuildingPowered: Boolean) {
        val bt = e.buildingType
        val isConsumerPowered = bt == null || bt.powerDelta >= 0 || isBuildingPowered
        val isStaffed = maxStaffFor(e) == 0 || staffCount > 0

        when (bt) {
            BuildingType.HQ -> {
                // Build 1.0.21: hidden HQ Supply/Credit trickles removed.
            }
            BuildingType.MINE -> {
                if (staffCount > 0 && isConsumerPowered) {
                    supply += PlaceholderTuning.MINE_SUPPLY_PER_STAFF_PER_SEC * staffCount * dt
                    credits += PlaceholderTuning.MINE_CREDIT_PER_STAFF_PER_SEC * staffCount * dt
                }
            }
            BuildingType.TURRET -> {
                if (isConsumerPowered) {
                    val enemy = findNearestFlood(e, PlaceholderTuning.TURRET_RANGE)
                    if (enemy != null) {
                        faceEntity(e, enemy, dt)
                        tryFireAt(e, enemy, PlaceholderTuning.TURRET_DAMAGE, PlaceholderTuning.TURRET_FIRE_INTERVAL, 0xFF9BE7FFL)
                    }
                }
            }
            else -> Unit
        }

        // Build 1.0.19/1.0.21: Production progresses ONLY when building is staffed AND not power-paused
        if (e.isProducer && e.productionQueue.isNotEmpty() && isStaffed && isConsumerPowered) {
            val head = e.productionQueue.first()
            val updatedProgress = head.progressSec + dt
            if (updatedProgress >= head.spec.buildTimeSec) {
                e.productionQueue = e.productionQueue.drop(1)
                val sx = ArenaMath.clampAxis(e.x + (rng.nextFloat() - 0.5f) * 26f, worldWidth, 24f)
                val sy = ArenaMath.clampAxis(e.y - e.radius - 26f, worldHeight, 24f)
                if (head.spec.isSpace) {
                    // Deploy newly commissioned canonical UNSC Space ship directly into orbital fleet at rally point!
                    fleetSpriteIds.add(head.spec.spriteId)
                    playerSpaceVehicles = fleetSpriteIds.size
                    val activeLoc = strategicLocations.firstOrNull { it.id == activeLocationId }
                    val isTransport = head.spec.spriteId == UnitSpriteId.PHOENIX
                    val sxOrbit = activeLoc?.let { WrapMath.wrap(it.x + 65f, SpaceCatalog.SPACE_WIDTH) } ?: 660f
                    val syOrbit = activeLoc?.let { WrapMath.wrap(it.y - 55f, SpaceCatalog.SPACE_HEIGHT) } ?: 760f
                    val rallyX = activeLoc?.rallyX ?: sxOrbit
                    val rallyY = activeLoc?.rallyY ?: syOrbit
                    spaceActors.add(
                        SpaceActor(
                            id = nextSpaceActorId++,
                            kind = if (isTransport) SpaceActorKind.UNSC_TRANSPORT else SpaceActorKind.UNSC_ESCORT,
                            faction = Faction.UNSC,
                            label = head.spec.label,
                            x = sxOrbit,
                            y = syOrbit,
                            originId = activeLocationId,
                            targetId = activeLocationId,
                            spriteId = head.spec.spriteId,
                            strikePower = ((head.spec.damage) / 18f).toInt().coerceAtLeast(3),
                            hp = head.spec.maxHp * 0.45f,
                            maxHp = head.spec.maxHp * 0.45f,
                            damage = head.spec.damage * 0.55f,
                            attackRange = 195f,
                            fireInterval = 0.72f,
                            orderType = SpaceOrderType.MOVE,
                            targetX = rallyX,
                            targetY = rallyY,
                            speed = if (isTransport) 82f else 112f,
                            radius = 28f,
                            isPersistentShip = true,
                        ),
                    )
                    addSpaceAlert(activeLocationId, "${head.spec.label} deployed to orbit! Fleet size: $playerSpaceVehicles", isFlood = false)
                    logEvent("ORBIT", "${head.spec.label} launched! Fleet size: $playerSpaceVehicles", isAlert = true)
                } else if (head.spec.isCivilian) {
                    val civ = spawnCivilian(UnitSpriteId.CIV_WORKER, Faction.UNSC, sx, sy)
                    civ.orderType = OrderType.MOVE
                    civ.targetX = e.rallyX
                    civ.targetY = e.rallyY
                    logEvent("READY", "${head.spec.label} deployed from ${e.displayName}")
                } else {
                    val unit = spawnCombatUnit(head.spec, sx, sy)
                    unit.orderType = OrderType.MOVE
                    unit.targetX = e.rallyX
                    unit.targetY = e.rallyY
                    logEvent("READY", "${head.spec.label} deployed from ${e.displayName}")
                }
                bursts.add(BurstEffect(sx, sy, 22f, 0xFFB4CC82L, 0.35f, 0.35f))
            } else {
                val newHead = head.copy(progressSec = updatedProgress)
                e.productionQueue = listOf(newHead) + e.productionQueue.drop(1)
            }
        }
    }

    private fun tickClaimOrder(e: SimEntity, speed: Float, dt: Float) {
        val target = findTargetEntity(e.targetEntityId)
        if (target == null || target.faction != Faction.PASSIVE) {
            e.orderType = OrderType.IDLE
            return
        }
        val dist = ArenaMath.distance(e.x, e.y, target.x, target.y)
        if (dist <= PlaceholderTuning.CLAIM_RADIUS + target.radius * 0.5f) {
            faceEntity(e, target, dt)
            advanceClaim(target, dt)
        } else {
            moveTowards(e, target.x, target.y, speed, dt)
        }
    }

    private fun tickFloodEntity(e: SimEntity, dt: Float) {
        if (e.isInfestedConversion) return

        // Harder Flood Nest: defends itself with toxic spine volleys!
        if (e.kind == EntityKind.FLOOD_NEST) {
            val target = findNearestTargetForFlood(e, PlaceholderTuning.FLOOD_NEST_SPINE_RANGE)
            if (target != null && e.attackCooldown <= 0f) {
                e.attackCooldown = PlaceholderTuning.FLOOD_NEST_SPINE_INTERVAL
                applyFloodDamageAndEvents(e, target, PlaceholderTuning.FLOOD_NEST_SPINE_DMG)
            }
            return
        }

        val speed = when {
            e.kind == EntityKind.FLOOD_INFECTION -> PlaceholderTuning.SPEED_FLOOD_INFECTION
            e.kind == EntityKind.FLOOD_COMBAT -> PlaceholderTuning.SPEED_FLOOD_COMBAT
            e.kind == EntityKind.FLOOD_CARRIER -> PlaceholderTuning.SPEED_FLOOD_CARRIER
            e.kind == EntityKind.FLOOD_JUGGERNAUT -> PlaceholderTuning.SPEED_FLOOD_JUGGERNAUT
            e.spriteId == UnitSpriteId.FLOOD_PURE_STALKER -> PlaceholderTuning.SPEED_FLOOD_PURE_STALKER
            e.spriteId == UnitSpriteId.FLOOD_PURE_TANK -> PlaceholderTuning.SPEED_FLOOD_PURE_TANK
            e.spriteId == UnitSpriteId.FLOOD_PURE_RANGED -> PlaceholderTuning.SPEED_FLOOD_PURE_RANGED
            else -> PlaceholderTuning.SPEED_FLOOD_COMBAT
        }

        // Wall blocking: if an enemy UNSC Wall is in front of a moving Flood unit, engage it first
        val nearWall = entities
            .filter { it.alive && it.buildingType == BuildingType.WALL }
            .minByOrNull { ArenaMath.distance(e.x, e.y, it.x, it.y) }
            ?.takeIf { ArenaMath.distance(e.x, e.y, it.x, it.y) <= it.radius + e.radius + 14f }

        val seekRange = if (isBackgroundTick || activeLocationId == SpaceCatalog.ID_RING) {
            PlaceholderTuning.FLOOD_HUNT_RANGE
        } else {
            PlaceholderTuning.FLOOD_AGGRO_RANGE
        }
        val target = nearWall
            ?: findTargetEntity(e.targetEntityId)?.takeIf {
                it.faction != Faction.FLOOD &&
                    (floodStage != FloodStage.FERAL || ArenaMath.distance(e.x, e.y, it.x, it.y) <= seekRange * 1.35f)
            }
            ?: findNearestTargetForFlood(e, seekRange)
        if (target == null) {
            // Local Nest-perimeter patrol ONLY (zero idle spread, zero Mass gain, zero timer waves!)
            if (e.orderType == OrderType.PATROL) {
                val px = if (e.patrolForward) e.targetX else e.patrolAnchorX
                val py = if (e.patrolForward) e.targetY else e.patrolAnchorY
                if (moveTowards(e, px, py, speed * 0.34f, dt)) e.patrolForward = !e.patrolForward
            }
            return
        }

        e.targetEntityId = target.id
        val dist = ArenaMath.distance(e.x, e.y, target.x, target.y)

        // Pure Form shape-shifting based on real combat situation (distance / HP)
        if (e.kind == EntityKind.FLOOD_PURE_FORM && e.shapeShiftCooldown <= 0f) {
            val desired = when {
                e.hp < e.maxHp * 0.45f && dist < 110f -> UnitSpriteId.FLOOD_PURE_TANK
                dist > 135f -> UnitSpriteId.FLOOD_PURE_RANGED
                else -> UnitSpriteId.FLOOD_PURE_STALKER
            }
            if (desired != e.spriteId) {
                morphPureForm(e, desired)
            }
        }

        val reach = if (e.spriteId == UnitSpriteId.FLOOD_PURE_RANGED) {
            PlaceholderTuning.FLOOD_PURE_RANGED_RANGE
        } else {
            PlaceholderTuning.FLOOD_ATTACK_RANGE + target.radius * 0.6f
        }

        if (dist > reach) {
            moveTowards(e, target.x, target.y, speed, dt)
            return
        }

        faceEntity(e, target, dt)

        if (e.kind == EntityKind.FLOOD_CARRIER) {
            applyFloodDamageAndEvents(e, target, PlaceholderTuning.FLOOD_CARRIER_BURST_DMG)
            bursts.add(BurstEffect(e.x, e.y, 44f, 0xFF7BE83AL, 0.45f, 0.45f))
            repeat(2) {
                spawnFloodUnit(
                    EntityKind.FLOOD_INFECTION,
                    e.x + (rng.nextFloat() - 0.5f) * 20f,
                    e.y + (rng.nextFloat() - 0.5f) * 20f,
                )
            }
            e.alive = false
            logEvent("BURST", "Spore Carrier burst into 2 Parasite Pods", isFlood = true)
            return
        }

        if ((target.kind == EntityKind.PASSIVE_BUILDING || target.kind == EntityKind.PASSIVE_VEHICLE) &&
            target.faction != Faction.FLOOD
        ) {
            target.infestationProgress = min(1f, target.infestationProgress + PlaceholderTuning.INFEST_CONTACT_RATE * dt)
            if (target.infestationProgress >= 1f) {
                convertToInfestedFlood(target)
                return
            }
        }

        if (e.attackCooldown <= 0f) {
            val dmg = when {
                e.kind == EntityKind.FLOOD_INFECTION -> PlaceholderTuning.FLOOD_INFECTION_DMG
                e.kind == EntityKind.FLOOD_JUGGERNAUT -> PlaceholderTuning.FLOOD_JUGGERNAUT_DMG
                e.spriteId == UnitSpriteId.FLOOD_PURE_STALKER -> PlaceholderTuning.FLOOD_PURE_STALKER_DMG
                e.spriteId == UnitSpriteId.FLOOD_PURE_TANK -> PlaceholderTuning.FLOOD_PURE_TANK_DMG
                e.spriteId == UnitSpriteId.FLOOD_PURE_RANGED -> PlaceholderTuning.FLOOD_PURE_RANGED_DMG
                else -> PlaceholderTuning.FLOOD_COMBAT_DMG
            }
            e.attackCooldown = PlaceholderTuning.FLOOD_ATTACK_INTERVAL
            applyFloodDamageAndEvents(e, target, dmg)
        }
    }

    fun morphPureForm(entity: SimEntity, targetForm: UnitSpriteId) {
        if (entity.kind != EntityKind.FLOOD_PURE_FORM) return
        val hpRatio = (entity.hp / entity.maxHp.coerceAtLeast(1f)).coerceIn(0.25f, 1f)
        val newMaxHp = when (targetForm) {
            UnitSpriteId.FLOOD_PURE_TANK -> PlaceholderTuning.HP_FLOOD_PURE_TANK
            UnitSpriteId.FLOOD_PURE_RANGED -> PlaceholderTuning.HP_FLOOD_PURE_RANGED
            else -> PlaceholderTuning.HP_FLOOD_PURE_STALKER
        }
        entity.spriteId = targetForm
        entity.maxHp = newMaxHp
        entity.hp = newMaxHp * hpRatio
        entity.shapeShiftCooldown = 4.5f
        bursts.add(BurstEffect(entity.x, entity.y, 28f, 0xFF9B4B8AL, 0.35f, 0.35f))
        logEvent("MORPH", "Evolved Form shifted -> ${targetForm.displayName}", isFlood = true)
    }

    private fun applyFloodDamageAndEvents(attacker: SimEntity, target: SimEntity, damage: Float) {
        if (!target.alive) return
        target.hp -= damage
        target.hitFlashTimer = 0.14f
        tracers.add(TracerEffect(attacker.x, attacker.y, target.x, target.y, 0xFF7BE83AL, 0.12f, 0.12f))

        if (target.faction == Faction.UNSC && target.hp > 0f) {
            addFloodMassFromEvent(PlaceholderTuning.MASS_GAIN_ON_ATTACK_HIT, "ATTACK")
        }

        if (target.hp <= 0f) {
            target.alive = false
            bursts.add(BurstEffect(target.x, target.y, target.radius + 10f, 0xFF7BE83AL, 0.35f, 0.35f))
            val consumeMass = when (target.kind) {
                EntityKind.CIVILIAN -> PlaceholderTuning.MASS_GAIN_CONSUME_CIVILIAN
                EntityKind.MARINE_SQUAD, EntityKind.UNSC_COMBAT_UNIT -> PlaceholderTuning.MASS_GAIN_CONSUME_MARINE
                EntityKind.PASSIVE_VEHICLE -> PlaceholderTuning.MASS_GAIN_CONSUME_VEHICLE
                EntityKind.PASSIVE_BUILDING, EntityKind.UNSC_BUILDING -> PlaceholderTuning.MASS_GAIN_CONSUME_BUILDING
                else -> 0
            }
            if (target.kind == EntityKind.CIVILIAN || target.kind == EntityKind.MARINE_SQUAD || target.kind == EntityKind.UNSC_COMBAT_UNIT) {
                spawnFloodUnit(EntityKind.FLOOD_COMBAT, target.x, target.y)
                logEvent("CONVERT", "${target.displayName} converted into Infected Host!", isFlood = true, isAlert = true)
            }
            if (target.kind == EntityKind.PASSIVE_BUILDING || target.kind == EntityKind.PASSIVE_VEHICLE ||
                (target.kind == EntityKind.CIVILIAN && target.faction == Faction.PASSIVE)
            ) {
                consumedPassiveAssets++
            }
            addFloodMassFromEvent(consumeMass, "CONSUME", hostsConsumed = if (consumeMass > 0) 1 else 0)
        }
    }

    private fun convertToInfestedFlood(target: SimEntity) {
        target.faction = Faction.FLOOD
        target.isInfestedConversion = true
        target.infestationProgress = 1f
        target.selected = false
        target.orderType = OrderType.IDLE
        target.hp = target.maxHp * 0.75f
        corruptionPatches.add(CorruptionPatch(target.x, target.y, 130f, 0.85f, target.id * 41))
        bursts.add(BurstEffect(target.x, target.y, target.radius + 18f, 0xFF7BE83AL, 0.5f, 0.5f))
        spawnFloodUnit(EntityKind.FLOOD_INFECTION, target.x + 22f, target.y + 18f)
        logEvent("INFEST", "${target.spriteId.displayName} infested (silhouette preserved)!", isFlood = true, isAlert = true)
        addFloodMassFromEvent(PlaceholderTuning.MASS_GAIN_CONSUME_VEHICLE, "INFEST", hostsConsumed = 1)
    }

    private fun advanceClaim(target: SimEntity, dt: Float) {
        target.claimProgress = min(1f, target.claimProgress + dt / PlaceholderTuning.CLAIM_TIME_SEC)
        if (target.claimProgress >= 1f) {
            target.faction = Faction.UNSC
            target.claimProgress = 0f
            supply += if (target.kind == EntityKind.PASSIVE_BUILDING) 25f else 15f
            credits += if (target.kind == EntityKind.PASSIVE_BUILDING) 12f else 6f
            bursts.add(BurstEffect(target.x, target.y, target.radius + 14f, 0xFFB4CC82L, 0.4f, 0.4f))
            logEvent("CLAIM", "Claimed ${target.spriteId.displayName}! (+Supply/Credits)")
        }
    }

    private fun tryFireAt(attacker: SimEntity, target: SimEntity, damage: Float, interval: Float, colorHex: Long) {
        if (attacker.attackCooldown > 0f || !target.alive) return
        attacker.attackCooldown = interval
        attacker.muzzleFlashTimer = 0.08f
        target.hp -= damage
        target.hitFlashTimer = 0.11f
        tracers.add(TracerEffect(attacker.x, attacker.y, target.x, target.y, colorHex, 0.12f, 0.12f))
        if (target.hp <= 0f) {
            target.alive = false
            bursts.add(BurstEffect(target.x, target.y, target.radius + 14f, 0xFFF2B63DL, 0.38f, 0.38f))
            if (target.kind == EntityKind.FLOOD_NEST) {
                logEvent("DESTROY", "Biomass Nest destroyed! Clear remaining Paratelevore bodies to win.", isAlert = true)
            } else {
                logEvent("KILL", "Destroyed ${target.displayName}")
            }
        }
    }

    private fun tracerColorFor(spriteId: UnitSpriteId): Long = when (spriteId) {
        UnitSpriteId.HELLBRINGER_SQUAD -> 0xFFFF8833L
        UnitSpriteId.COBRA -> 0xFF62C8FFL
        UnitSpriteId.SCORPION -> 0xFFFFD54FL
        UnitSpriteId.WOLVERINE -> 0xFFFFAB40L
        UnitSpriteId.SPARTAN_II -> 0xFFC5F0FFL
        UnitSpriteId.VULTURE -> 0xFFFFA726L
        else -> 0xFFFFE082L
    }

    private fun moveTowards(e: SimEntity, rawTx: Float, rawTy: Float, speed: Float, dt: Float): Boolean {
        if (!rawTx.isFinite() || !rawTy.isFinite() || !e.x.isFinite() || !e.y.isFinite() || !dt.isFinite()) return true
        val margin = e.radius + 8f
        val tx = ArenaMath.clampAxis(rawTx, worldWidth, margin)
        val ty = ArenaMath.clampAxis(rawTy, worldHeight, margin)
        val dx = ArenaMath.delta(e.x, tx)
        val dy = ArenaMath.delta(e.y, ty)
        val dist = hypot(dx, dy)
        if (!dist.isFinite()) return true
        if (e.isAirUnit()) {
            // Rusted-Warfare style smooth banked air momentum & deceleration clamped inside BOX ARENA
            if (dist <= 10f) {
                e.velocityX *= (1f - 3.5f * dt).coerceIn(0f, 1f)
                e.velocityY *= (1f - 3.5f * dt).coerceIn(0f, 1f)
                val nx = e.x + e.velocityX * dt
                val ny = e.y + e.velocityY * dt
                e.x = ArenaMath.clampAxis(nx, worldWidth, margin)
                e.y = ArenaMath.clampAxis(ny, worldHeight, margin)
                if (e.x != nx) e.velocityX = 0f
                if (e.y != ny) e.velocityY = 0f
                return true
            }
            val desiredVx = (dx / dist) * speed
            val desiredVy = (dy / dist) * speed
            val accel = (4.2f * dt).coerceIn(0f, 1f)
            e.velocityX += (desiredVx - e.velocityX) * accel
            e.velocityY += (desiredVy - e.velocityY) * accel
            e.angleDeg = ArenaMath.moveAngleTowards(e.angleDeg, ArenaMath.angleDegUp(e.velocityX, e.velocityY), 240f * dt)
            val nx = e.x + e.velocityX * dt
            val ny = e.y + e.velocityY * dt
            e.x = ArenaMath.clampAxis(nx, worldWidth, margin)
            e.y = ArenaMath.clampAxis(ny, worldHeight, margin)
            if (e.x != nx) e.velocityX = 0f
            if (e.y != ny) e.velocityY = 0f
            return false
        }
        if (dist <= 6f) return true
        e.angleDeg = ArenaMath.moveAngleTowards(e.angleDeg, ArenaMath.angleDegUp(dx, dy), 360f * dt)
        val step = min(dist, speed * dt)
        val nx = e.x + dx / dist * step
        val ny = e.y + dy / dist * step
        e.x = ArenaMath.clampAxis(nx, worldWidth, margin)
        e.y = ArenaMath.clampAxis(ny, worldHeight, margin)
        return false
    }

    private fun faceEntity(e: SimEntity, target: SimEntity, dt: Float) {
        val dx = ArenaMath.delta(e.x, target.x)
        val dy = ArenaMath.delta(e.y, target.y)
        e.angleDeg = ArenaMath.moveAngleTowards(e.angleDeg, ArenaMath.angleDegUp(dx, dy), 420f * dt)
    }

    private fun findTargetEntity(id: Int?): SimEntity? =
        if (id == null) null else entities.firstOrNull { it.id == id && it.alive }

    private fun findNearestFlood(from: SimEntity, maxRange: Float): SimEntity? {
        val maxSq = maxRange * maxRange
        var best: SimEntity? = null
        var bestSq = maxSq + 0.0001f
        for (e in entities) {
            if (!e.alive || e.faction != Faction.FLOOD) continue
            val dx = e.x - from.x
            if (abs(dx) > maxRange) continue
            val dy = e.y - from.y
            if (abs(dy) > maxRange) continue
            val dSq = dx * dx + dy * dy
            if (dSq <= maxSq && dSq < bestSq) {
                bestSq = dSq
                best = e
            }
        }
        return best
    }

    private fun findNearestTargetForFlood(from: SimEntity, maxRange: Float): SimEntity? {
        val maxSq = maxRange * maxRange
        var best: SimEntity? = null
        var bestSq = maxSq + 0.0001f
        for (e in entities) {
            if (!e.alive || e.faction == Faction.FLOOD) continue
            val dx = e.x - from.x
            if (abs(dx) > maxRange) continue
            val dy = e.y - from.y
            if (abs(dy) > maxRange) continue
            val dSq = dx * dx + dy * dy
            if (dSq <= maxSq && dSq < bestSq) {
                bestSq = dSq
                best = e
            }
        }
        return best
    }

    // ---------- Locked Win & Proposed Lose Evaluation ----------

    private fun syncActiveLocationStats() {
        val loc = strategicLocations.firstOrNull { it.id == activeLocationId } ?: return
        val localBodies = entities.count { it.isFloodBody }
        val localNests = entities.count { it.isFloodNest }
        if (localBodies == 0 && localNests == 0) {
            spacePodInfestationPct = 0
        }
        loc.floodBodies = localBodies
        loc.floodNests = localNests
        loc.passiveCivilians = entities.count { it.alive && it.kind == EntityKind.CIVILIAN }
        loc.hasPlayerBase = entities.any { it.isAnyPlayerBuilding }
        val infSum = entities
            .filter { it.alive && (it.kind == EntityKind.PASSIVE_BUILDING || it.kind == EntityKind.PASSIVE_VEHICLE) }
            .sumOf { if (it.isInfestedConversion) 1.0 else it.infestationProgress.toDouble() }
        val assetPct = (((infSum + consumedPassiveAssets) / totalInitialPassives.coerceAtLeast(1)) * 100.0).toInt().coerceIn(0, 100)
        // Infestation % reflects ACTUAL Flood consumption/infestation progress OR saved Space pod impact (never claiming or timers!)
        loc.infestationPercent = maxOf(assetPct, spacePodInfestationPct).coerceIn(0, 100)
        loc.ringFloodMass = floodMass
        loc.owner = when {
            localBodies == 0 && localNests == 0 && loc.hasPlayerBase -> LocationOwner.UNSC
            localBodies == 0 && localNests == 0 -> loc.owner.takeUnless { it == LocationOwner.FLOOD_HELD } ?: LocationOwner.PASSIVE
            loc.infestationPercent >= 100 || (!loc.hasPlayerBase && localBodies > 0 && loc.floodDiscovered) -> LocationOwner.FLOOD_HELD
            loc.floodDiscovered -> LocationOwner.CONTESTED
            else -> LocationOwner.PASSIVE
        }
    }

    private fun syncRingLocationStats() {
        val ringState = sectorStates[SpaceCatalog.ID_RING] ?: return
        val loc = strategicLocations.firstOrNull { it.id == SpaceCatalog.ID_RING } ?: return
        val localBodies = ringState.entities.count { it.isFloodBody }
        val localNests = ringState.entities.count { it.isFloodNest }
        if (localBodies == 0 && localNests == 0) {
            ringState.spacePodInfestationPct = 0
        }
        loc.floodBodies = localBodies
        loc.floodNests = localNests
        loc.passiveCivilians = ringState.entities.count { it.alive && it.kind == EntityKind.CIVILIAN }
        loc.ringFloodMass = ringState.floodMass
        val infSum = ringState.entities
            .filter { it.alive && (it.kind == EntityKind.PASSIVE_BUILDING || it.kind == EntityKind.PASSIVE_VEHICLE) }
            .sumOf { if (it.isInfestedConversion) 1.0 else it.infestationProgress.toDouble() }
        val assetPct = (((infSum + ringState.consumedPassiveAssets) / ringState.totalInitialPassives.coerceAtLeast(1)) * 100.0).toInt().coerceIn(0, 100)
        loc.infestationPercent = maxOf(assetPct, ringState.spacePodInfestationPct).coerceIn(0, 100)
        loc.owner = when {
            localBodies == 0 && localNests == 0 && loc.hasPlayerBase -> LocationOwner.UNSC
            localBodies == 0 && localNests == 0 -> loc.owner.takeUnless { it == LocationOwner.FLOOD_HELD } ?: LocationOwner.PASSIVE
            loc.infestationPercent >= 100 -> LocationOwner.FLOOD_HELD
            loc.floodDiscovered -> LocationOwner.CONTESTED
            else -> LocationOwner.PASSIVE
        }
    }

    private fun evaluateEndConditions() {
        val activeLoc = strategicLocations.firstOrNull { it.id == activeLocationId }
        val totalBodies = strategicLocations.sumOf { it.floodBodies } +
            entities.count { it.isFloodBody } - (activeLoc?.floodBodies ?: 0)
        val totalNests = strategicLocations.sumOf { it.floodNests } +
            entities.count { it.isFloodNest } - (activeLoc?.floodNests ?: 0)
        val spaceFlood = countAliveSpaceFlood()
        val rebuild = hasRebuildPath()

        if (totalBodies <= 0 && totalNests <= 0 && spaceFlood <= 0) {
            phase = GamePhase.VICTORY
            logEvent("VICTORY", "ALL Paratelevore surface bodies, nests, AND Space Paratelevore destroyed!", isAlert = true)
        } else if (!rebuild) {
            phase = GamePhase.DEFEAT
            logEvent("DEFEAT", "No HQ/location or rebuild path remains (PROPOSED rule).", isFlood = true, isAlert = true)
        }
    }

    fun hasRebuildPath(): Boolean {
        val localRebuild = sectorHasRebuildPath(entities)
        if (localRebuild) return true
        return sectorStates.any { (locId, st) ->
            locId != activeLocationId && sectorHasRebuildPath(st.entities)
        }
    }

    private fun sectorHasRebuildPath(list: List<SimEntity>): Boolean {
        val buildings = list.count { it.isAnyPlayerBuilding && it.buildingType != BuildingType.WALL }
        val civilians = list.count { it.alive && it.faction == Faction.UNSC && it.kind == EntityKind.CIVILIAN }
        val army = list.count { it.isCombatPlayerUnit }
        val vehicles = list.count { it.alive && it.faction == Faction.UNSC && it.kind == EntityKind.PASSIVE_VEHICLE }
        return buildings > 0 || civilians > 0 || (army > 0 && vehicles > 0)
    }

    fun logEvent(tag: String, message: String, isFlood: Boolean = false, isAlert: Boolean = false) {
        if (suppressHiddenLogs) return
        eventLog.add(0, SimEventLog(nextEventId++, simTimeSec, tag, message, isFlood, isAlert))
        while (eventLog.size > PlaceholderTuning.MAX_EVENT_LOG) eventLog.removeAt(eventLog.lastIndex)
    }

    fun snapshot(): SimSnapshot {
        val staffCounts = computeStaffCounts()
        val powerState = computeLocalPowerState(staffCounts)
        val powerProd = powerState.produced
        val powerUsed = powerState.used
        val powerEff = if (powerUsed <= 0 || powerProd >= powerUsed) 1f
        else (powerProd.toFloat() / powerUsed.toFloat()).coerceIn(0f, 1f)
        val totalHabitats = computeTotalGalaxyHabitats()
        val civCap = computeCivilianCap()
        val galaxyUnscCivilians = computeTotalPlayerCivilians()
        val elitesUnlocked = areElitesUnlocked()
        val eliteLockShort = eliteLockShortReason()
        val eliteLockFull = eliteLockReason()
        val hasLocalCivSpawner = entities.any {
            it.alive && it.faction == Faction.UNSC &&
                (it.buildingType == BuildingType.HQ || it.buildingType == BuildingType.HABITAT)
        }
        val civSpawnInterval = PlaceholderTuning.civilianSpawnIntervalSec(totalHabitats)
        val nextHabBonus = PlaceholderTuning.nextHabitatCapBonus(totalHabitats)
        val civSpawnActive = hasLocalCivSpawner && galaxyUnscCivilians < civCap
        val civSpawnRatio = if (civSpawnActive) {
            (civilianSpawnTimerSec / civSpawnInterval).coerceIn(0f, 1f)
        } else 0f
        val civSpawnRemSec = if (civSpawnActive) {
            (civSpawnInterval - civilianSpawnTimerSec).coerceAtLeast(0f)
        } else 0f

        val unscArmy = entities.count { it.isCombatPlayerUnit }
        val unscMarines = entities.count { it.alive && it.faction == Faction.UNSC && it.kind == EntityKind.MARINE_SQUAD }
        val unscCivilians = galaxyUnscCivilians
        val playerBuildings = entities.count { it.isAnyPlayerBuilding }
        val claimedVehicles = entities.count { it.alive && it.faction == Faction.UNSC && it.kind == EntityKind.PASSIVE_VEHICLE }
        val neutralPassives = entities.count { it.alive && it.faction == Faction.PASSIVE }
        val floodBodies = entities.count { it.isFloodBody }
        val floodNests = entities.count { it.isFloodNest }
        val infested = entities.count { it.alive && it.isInfestedConversion }
        val infestationProgressSum = entities
            .filter { it.alive && (it.kind == EntityKind.PASSIVE_BUILDING || it.kind == EntityKind.PASSIVE_VEHICLE) }
            .sumOf { if (it.isInfestedConversion) 1.0 else it.infestationProgress.toDouble() }
        val assetInfestPct = (((infestationProgressSum + consumedPassiveAssets) / totalInitialPassives.coerceAtLeast(1)) * 100.0).toInt().coerceIn(0, 100)
        val effectivePodPct = if (floodBodies == 0 && floodNests == 0) 0 else spacePodInfestationPct
        val infestPct = maxOf(assetInfestPct, effectivePodPct).coerceIn(0, 100)
        val rebuild = hasRebuildPath()

        val activeLoc = strategicLocations.firstOrNull { it.id == activeLocationId }
        val globalBodies = strategicLocations.sumOf { it.floodBodies } + floodBodies - (activeLoc?.floodBodies ?: 0)
        val globalNests = strategicLocations.sumOf { it.floodNests } + floodNests - (activeLoc?.floodNests ?: 0)
        val spaceFloodCount = countAliveSpaceFlood()
        val aliveFleetShips = spaceActors.filter {
            it.alive && it.faction == Faction.UNSC && it.isPersistentShip &&
                (it.kind == SpaceActorKind.UNSC_ESCORT || it.kind == SpaceActorKind.UNSC_TRANSPORT)
        }
        val activeFleetPresent = activeLoc != null && aliveFleetShips.any {
            WrapMath.distance(it.x, it.y, activeLoc.x, activeLoc.y, SpaceCatalog.SPACE_WIDTH, SpaceCatalog.SPACE_HEIGHT) <= PlaceholderTuning.FLEET_ARRIVAL_RADIUS
        }

        val selected = entities.filter { it.selected && it.alive }
        val selectedBuildingEntity = selected.singleOrNull()?.takeIf { it.isAnyPlayerBuilding }
        val selectedBuildingInfo = selectedBuildingEntity?.let { b ->
            val options = UnitCatalog.optionsFor(b.buildingType)
            val lockedMap = if (!elitesUnlocked && eliteLockShort != null) {
                options.filter { isEliteUnit(it.spriteId) }.associate { it.spriteId to eliteLockShort }
            } else emptyMap()
            val bStaff = staffCounts[b.id] ?: 0
            val isCivSpawner = b.buildingType == BuildingType.HQ || b.buildingType == BuildingType.HABITAT
            val isThisPowered = (b.buildingType?.powerDelta ?: 0) >= 0 || (b.id !in powerState.pausedBuildingIds)
            val demoBlocked = demolishBlockedReason(b)
            val bt = b.buildingType
            SelectedBuildingInfo(
                entityId = b.id,
                buildingType = bt,
                displayName = b.displayName,
                hp = b.hp.toInt(),
                maxHp = b.maxHp.toInt(),
                staffCount = bStaff,
                maxStaff = bt?.maxStaff ?: if (b.kind == EntityKind.PASSIVE_BUILDING) 1 else 0,
                rallyX = b.rallyX,
                rallyY = b.rallyY,
                canProduce = b.isProducer,
                queue = b.productionQueue.toList(),
                options = options,
                powerEfficiencyPercent = (powerEff * 100f).toInt(),
                staffPriority = b.staffPriority,
                isPowered = isThisPowered,
                inactiveReason = buildingInactiveReason(b, bStaff, isThisPowered),
                powerDelta = bt?.powerDelta ?: if (b.spriteId == UnitSpriteId.BLDG_POWER_PLANT) 18 else 0,
                civSpawnProgressRatio = if (isCivSpawner) civSpawnRatio else null,
                civSpawnRemainingSec = if (isCivSpawner) civSpawnRemSec else null,
                civSpawnIntervalSec = if (isCivSpawner) civSpawnInterval else null,
                nextHabitatCapBonus = if (bt == BuildingType.HABITAT || bt == BuildingType.HQ) nextHabBonus else null,
                lockedReasonBySprite = lockedMap,
                canDemolish = demoBlocked == null,
                demolishBlockedReason = demoBlocked,
                demolishSupplyRefund = if (bt != null) (bt.supplyCost * PlaceholderTuning.DEMOLISH_REFUND_RATE).toInt() else 0,
                demolishCreditRefund = if (bt != null && bt.creditCost > 0) (bt.creditCost * PlaceholderTuning.DEMOLISH_REFUND_RATE).toInt() else 0,
            )
        }

        val selectedSummary = when {
            selected.isEmpty() -> null
            selected.size == 1 -> "${selected.first().displayName} (${selected.first().hp.toInt()}/${selected.first().maxHp.toInt()})"
            else -> "${selected.size} units selected"
        }
        val primarySelected = selected.firstOrNull()
        val selectedSprite = primarySelected?.spriteId
        val selectedHpRatio = if (primarySelected != null) {
            (primarySelected.hp / primarySelected.maxHp.coerceAtLeast(1f)).coerceIn(0f, 1f)
        } else 0f

        val defeatNote = when {
            !rebuild -> "No HQ/location or rebuild group left"
            unscArmy == 0 && unscCivilians == 0 -> "No defeat: base rebuild path remains [PROPOSED]"
            unscArmy == 0 -> "No defeat: civilians/base rebuild path remains [PROPOSED]"
            unscCivilians == 0 -> "No defeat: army/base rebuild path remains [PROPOSED]"
            else -> "Rebuild path active"
        }

        val unscCivsList = entities.filter { it.alive && it.faction == Faction.UNSC && it.kind == EntityKind.CIVILIAN }
        val aliveBuildingIds = entities.filter { it.isAnyPlayerBuilding }.map { it.id }.toHashSet()
        val unscAssignedCivs = unscCivsList.count { it.assignedBuildingId != null && it.assignedBuildingId in aliveBuildingIds }
        val unscIdleCivs = (unscCivsList.size - unscAssignedCivs).coerceAtLeast(0)

        val ringLoc = strategicLocations.firstOrNull { it.id == SpaceCatalog.ID_RING }
        val ringState = sectorStates[SpaceCatalog.ID_RING]
        val anyFloodDiscovered = strategicLocations.any { it.floodDiscovered && (it.floodBodies > 0 || it.floodNests > 0) } ||
            entities.any { it.isFloodBody || it.isFloodNest }

        val effectiveStage = when {
            !anyFloodDiscovered -> FloodStage.FERAL
            activeLocationId == SpaceCatalog.ID_RING -> floodStage
            ringLoc?.floodDiscovered == true -> maxOf(floodStage, ringState?.floodStage ?: FloodStage.FERAL, compareBy { it.ordinal })
            else -> floodStage
        }

        val onFloodHeldOrRingThreat = anyFloodDiscovered && (
            activeLoc?.owner == LocationOwner.FLOOD_HELD ||
                (activeLocationId == SpaceCatalog.ID_RING && (floodNests > 0 || floodBodies > 0))
            )
        val objectiveAlert = when {
            !anyFloodDiscovered -> "Build base, protect civilians, scout space."
            cityHelpAlertActive && entities.any { it.isFloodBody } -> "HELP! City militia engaging The Paratelevore!"
            spaceActors.any { it.faction == Faction.FLOOD && it.detectedByPlayer && !it.isPersistentShip } -> "ALERT: Intercept detected Paratelevore pod!"
            onFloodHeldOrRingThreat -> "Scout, defend, and attack Paratelevore nests & bodies on The Feeding Ring."
            infested > 0 -> "Defend city — ${effectiveStage.label} spreading ($infested infested)"
            floodNests > 0 -> "${effectiveStage.label} nest active — do NOT send lone Rifle Squads"
            strategicLocations.any { it.floodDiscovered && it.floodNests > 0 } -> "${effectiveStage.label} on The Feeding Ring — intercept pods / assault The Feeding Ring!"
            else -> "Clear remaining Paratelevore bodies & nests."
        }

        entities.firstOrNull { it.isFloodNest }?.let { nestPos = it.x to it.y }
        entities.firstOrNull { it.alive && it.buildingType == BuildingType.HQ }?.let { hqPos = it.x to it.y }

        val globalInfestPct = if (strategicLocations.isEmpty()) infestPct else {
            val knownSum = strategicLocations.sumOf { loc ->
                when {
                    loc.id == activeLocationId -> infestPct
                    loc.floodDiscovered -> loc.infestationPercent
                    else -> 0
                }
            }
            (knownSum / strategicLocations.size).coerceIn(0, 100)
        }
        val infestThird = InfestationThird.fromPercent(globalInfestPct)

        val selectedSpace = spaceActors.filter { it.alive && it.faction == Faction.UNSC && it.selected }
        val primarySpace = selectedSpace.firstOrNull()
        val selectedSpaceSummary = when {
            selectedSpace.isEmpty() -> null
            selectedSpace.size == 1 -> "${primarySpace!!.label} (${primarySpace.hp.toInt()}/${primarySpace.maxHp.toInt()}) · ${primarySpace.orderType.label}"
            else -> "${selectedSpace.size} ships selected"
        }

        val locationsCopy = strategicLocations.map { loc ->
            loc.copy(
                hasFleetPresent = isFleetPresentAt(loc.id),
                actualCargoSummary = actualFleetCargoSummaryAt(loc.id),
            )
        }

        // Build 1.0.27: Check ALL selected ships for transport landing eligibility & cargo count
        val selectedEligibleTransports = selectedSpace.filter(::isTransportEligibleToLand)
        val readyToLandTransports = if (activeLoc != null) {
            selectedEligibleTransports.filter {
                WrapMath.distance(it.x, it.y, activeLoc.x, activeLoc.y, SpaceCatalog.SPACE_WIDTH, SpaceCatalog.SPACE_HEIGHT) <=
                    PlaceholderTuning.FLEET_ARRIVAL_RADIUS
            }
        } else {
            emptyList()
        }
        val selectedLandBlockedReason = when {
            selectedEligibleTransports.isEmpty() -> null
            readyToLandTransports.isNotEmpty() -> null
            activeLoc != null -> {
                val closest = selectedEligibleTransports.minByOrNull {
                    WrapMath.distance(it.x, it.y, activeLoc.x, activeLoc.y, SpaceCatalog.SPACE_WIDTH, SpaceCatalog.SPACE_HEIGHT)
                }!!
                val d = WrapMath.distance(closest.x, closest.y, activeLoc.x, activeLoc.y, SpaceCatalog.SPACE_WIDTH, SpaceCatalog.SPACE_HEIGHT)
                "TRANSPORT TOO FAR FROM ${activeLoc.name.uppercase()} (${d.toInt()}u > ${PlaceholderTuning.FLEET_ARRIVAL_RADIUS.toInt()}u)"
            }
            else -> "NO ACTIVE PLANET"
        }
        val selectedCargoAll = selectedEligibleTransports.flatMap { it.cargoUnits }
        val selectedUnlocked = selectedSpace.filterNot { it.isConvoyDelivery }
        val selectedUnlockedIds = selectedUnlocked.map { it.id }.toSet()
        val hasSpaceHostileTarget = spaceActors.any { it.alive && it.faction == Faction.FLOOD } ||
            strategicLocations.any { it.floodBodies > 0 || it.floodNests > 0 }
        val hasOtherFriendly = selectedUnlocked.isNotEmpty() &&
            aliveFleetShips.any { it.id !in selectedUnlockedIds }

        val detectedFloodActors = spaceActors.count { it.alive && it.faction == Faction.FLOOD && it.detectedByPlayer }
        val spaceSnap = SpaceSimSnapshot(
            worldWidth = SpaceCatalog.SPACE_WIDTH,
            worldHeight = SpaceCatalog.SPACE_HEIGHT,
            locations = locationsCopy,
            actors = spaceActors.map { it.copy() },
            tracers = spaceTracers.map { it.copy() },
            bursts = spaceBursts.map { it.copy() },
            alerts = spaceAlerts.toList(),
            activeLocationId = activeLocationId,
            selectedLocationId = selectedLocationId,
            floodStartRingId = floodStartRingId,
            playerSpaceVehicles = aliveFleetShips.size,
            canViewSpace = true, // LOCKED: always viewable regardless of fleet
            canControlSpace = aliveFleetShips.isNotEmpty(), // LOCKED: fleet required to control space units
            fleetSpriteIds = aliveFleetShips.mapNotNull { it.spriteId },
            fleetCargoPreview = actualFleetCargoSummaryAt(selectedLocationId ?: activeLocationId),
            floodHeldCount = strategicLocations.count { it.owner == LocationOwner.FLOOD_HELD && it.floodDiscovered },
            unscHeldCount = strategicLocations.count { it.owner == LocationOwner.UNSC },
            globalInfestationPercent = globalInfestPct,
            infestationThird = infestThird,
            spaceBattleActive = spaceTracers.isNotEmpty() || (detectedFloodActors > 0 && aliveFleetShips.isNotEmpty()),
            selectedSpaceCount = selectedSpace.size,
            selectedSpaceSummary = selectedSpaceSummary,
            selectedSpaceActorId = primarySpace?.id,
            selectedSpaceSpriteId = primarySpace?.spriteId,
            selectedSpaceHpRatio = primarySpace?.let { (it.hp / it.maxHp.coerceAtLeast(1f)).coerceIn(0f, 1f) } ?: 0f,
            group1Count = spaceActors.count { it.alive && it.faction == Faction.UNSC && it.controlGroup == 1 },
            group2Count = spaceActors.count { it.alive && it.faction == Faction.UNSC && it.controlGroup == 2 },
            floodDiscovered = anyFloodDiscovered,
            detectedFloodSpaceActors = detectedFloodActors,
            selectedSpaceCargoCount = selectedCargoAll.size,
            selectedSpaceCargoLabels = selectedCargoAll.map { it.displayName },
            selectedSpaceCanLand = readyToLandTransports.isNotEmpty(),
            effectiveFloodStage = effectiveStage,
            fleetStrikeCooldownSec = fleetStrikeCooldownSec,
            selectedSpaceLandBlockedReason = selectedLandBlockedReason,
            selectedSpaceEligibleTransportCount = selectedEligibleTransports.size,
            selectedSpaceLandCandidateCount = readyToLandTransports.size,
            selectedSpaceHasUnlockedShip = selectedUnlocked.isNotEmpty(),
            selectedSpaceHasEscort = selectedSpace.any { it.kind == SpaceActorKind.UNSC_ESCORT },
            selectedSpaceHasLockedConvoy = selectedSpace.any { it.isConvoyDelivery },
            hasSpaceHostileTarget = hasSpaceHostileTarget,
            hasOtherFriendlyShipToEscort = hasOtherFriendly,
        )

        return SimSnapshot(
            phase = phase,
            simTimeSec = simTimeSec,
            worldWidth = worldWidth,
            worldHeight = worldHeight,
            floodMass = floodMass,
            waveMassThreshold = PlaceholderTuning.WAVE_MASS_THRESHOLD,
            wavesLaunched = wavesLaunched,
            infestationPercent = infestPct,
            supply = supply.toInt(),
            credits = credits.toInt(),
            powerProduced = powerProd,
            powerUsed = powerUsed,
            powerEfficiency = powerEff,
            unscArmyCount = unscArmy,
            unscMarines = unscMarines,
            unscCivilians = unscCivilians,
            civilianCap = civCap,
            playerBuildings = playerBuildings,
            claimedVehicles = claimedVehicles,
            neutralPassives = neutralPassives,
            floodBodies = floodBodies,
            floodNests = floodNests,
            infestedEntities = infested,
            hasRebuildPath = rebuild,
            winConditionMet = globalBodies <= 0 && globalNests <= 0 && spaceFloodCount <= 0,
            loseConditionMet = !rebuild,
            defeatCheckNote = defeatNote,
            selectedSummary = selectedSummary,
            selectedUnitSpriteId = selectedSprite,
            selectedUnitHpRatio = selectedHpRatio,
            selectedBuilding = selectedBuildingInfo,
            selectedMovableCount = selected.count { it.isMovablePlayerUnit },
            entities = entities.map { it.copy(productionQueue = it.productionQueue.toList()) },
            staffCounts = staffCounts,
            tracers = tracers.map { it.copy() },
            bursts = bursts.map { it.copy() },
            events = eventLog.toList(),
            hqPos = hqPos,
            colonyPos = colonyPos,
            nestPos = nestPos,
            floodStage = floodStage,
            totalMassEarned = totalMassEarned,
            corruptionPatches = corruptionPatches.toList(),
            activeSectorName = activeLoc?.name ?: "Jungle Planet",
            objectiveAlert = objectiveAlert,
            spaceState = spaceSnap,
            hasSpaceFleet = aliveFleetShips.isNotEmpty(),
            totalGlobalFloodBodies = globalBodies.coerceAtLeast(0),
            totalGlobalFloodNests = globalNests.coerceAtLeast(0),
            globalInfestationPercent = globalInfestPct,
            infestationThird = infestThird,
            group1Count = entities.count { it.isMovablePlayerUnit && it.controlGroup == 1 },
            group2Count = entities.count { it.isMovablePlayerUnit && it.controlGroup == 2 },
            orbitalSupportReady = activeFleetPresent && orbitalSupportCooldownSec <= 0f,
            orbitalSupportCooldownSec = orbitalSupportCooldownSec,
            passiveMilitiaCount = entities.count { it.alive && it.faction == Faction.PASSIVE && it.spriteId == UnitSpriteId.CIV_MILITIA },
            cityHelpAlertActive = cityHelpAlertActive,
            floodDiscovered = anyFloodDiscovered,
            ringFloodMass = if (activeLocationId == SpaceCatalog.ID_RING) floodMass else (ringState?.floodMass ?: ringLoc?.ringFloodMass ?: 0),
            ringFloodStage = if (activeLocationId == SpaceCatalog.ID_RING) floodStage else (ringState?.floodStage ?: FloodStage.FERAL),
            consumedHostCount = consumedHostCount,
            ringConsumedHosts = if (activeLocationId == SpaceCatalog.ID_RING) consumedHostCount else (ringState?.consumedHostCount ?: 0),
            selectedTransport = selected.singleOrNull()?.takeIf { it.isTransport }?.let { tp ->
                val cap = tp.cargoCapacity.takeIf { it > 0 } ?: PlaceholderTuning.PELICAN_CARGO_CAPACITY
                SelectedTransportInfo(
                    entityId = tp.id,
                    displayName = tp.displayName,
                    hp = tp.hp.toInt(),
                    maxHp = tp.maxHp.toInt(),
                    cargo = tp.embarkedCargo.map { CargoItemInfo(it.id, it.displayName, it.spriteId, it.cargoWeight) },
                    usedSlots = tp.cargoUsedSlots,
                    capacity = cap,
                    isDocked = tp.isAirDocked,
                    canLiftToOrbit = tp.alive,
                    canUnload = tp.embarkedCargo.isNotEmpty(),
                )
            },
            hasPlanetTransport = entities.any { it.alive && it.faction == Faction.UNSC && it.isTransport },
            orbitalBlastRadius = PlaceholderTuning.ORBITAL_BLAST_RADIUS,
            effectiveFloodStage = effectiveStage,
            unscIdleCivilians = unscIdleCivs,
            unscAssignedCivilians = unscAssignedCivs,
            worldSeed = worldSeed,
            activeLocationId = activeLocationId,
            activeBiome = activeLoc?.biome ?: LocationBiome.JUNGLE,
            lastTickTimeMs = lastTickTimeMs,
            totalTrackedEntityCount = entities.count { it.alive } + spaceActors.count { it.alive },
            civSpawnProgressRatio = civSpawnRatio,
            civSpawnRemainingSec = civSpawnRemSec,
            civSpawnIntervalSec = civSpawnInterval,
            civSpawnActive = civSpawnActive,
            elitesUnlocked = elitesUnlocked,
            eliteUnlockReason = eliteLockFull ?: "",
            totalGalaxyHabitats = totalHabitats,
            nextHabitatCapBonus = nextHabBonus,
            hasFleetAtActiveSector = activeFleetPresent,
            totalGlobalSpaceFlood = spaceFloodCount,
        )
    }
}
