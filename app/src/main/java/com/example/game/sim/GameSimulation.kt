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
 * Pure Kotlin headless RTS simulation for Flood Food — Slice 2A.
 *
 * Preserves ALL Slice 1 locked/corrected rules:
 * 1. Starting Flood Mass is 0.
 * 2. Flood waves launch ONLY from Mass gained by consumption & successful Flood attacks.
 *    NO wave-number term, NO fixed/max-wait timer.
 * 3. NO idle-timer Flood spread (unattended state advances strictly via events/contact).
 * 4. Victory ONLY when ALL Flood bodies AND ALL Flood nests are destroyed.
 * 5. Defeat (PROPOSED) does NOT trigger while a valid rebuild path remains.
 *
 * Adds Slice 2A player agency & Mindustry-style base building:
 * - 2400x2400 toroidal map with maximum practical separation between Player SW, Passive Center, Flood NE.
 * - 9 buildable UNSC structures (HQ, Habitat, Mine, Reactor, Barracks, VehFactory, Airpad, Turret, Wall).
 * - Civilian staffing -> Mine (Supply+Credits), Reactor (Power), Habitat (+Civ cap), Logistics HUD.
 * - Real FIFO production queues + rally points (Barracks=5 infantry, VehFactory=4 ground, Airpad=4 air, HQ=Civ).
 */
class GameSimulation(
    val worldWidth: Float = PlaceholderTuning.WORLD_WIDTH,
    val worldHeight: Float = PlaceholderTuning.WORLD_HEIGHT,
    seed: Int = 20261221,
) {
    private val rng = Random(seed)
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

    // 12-location strategic Space layer (always viewable; controlling fleet requires space vehicles!)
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
    var playerSpaceVehicles: Int = 0 // 0 at start -> Space View is always viewable, fleet control locked until ship built/present
        private set
    val fleetSpriteIds = mutableListOf<UnitSpriteId>()
    private var nextSpaceActorId = 1
    private var nextSpaceAlertId = 1
    private var fleetCargoPreview: String? = null

    var hqPos: Pair<Float, Float> = 512f to 2560f
        private set
    var colonyPos: Pair<Float, Float> = 1600f to 1600f
        private set
    var nestPos: Pair<Float, Float> = 2688f to 512f
        private set

    private var totalInitialPassives = 1

    init {
        reset(startPlaying = false)
    }

    fun reset(startPlaying: Boolean = true) {
        nextEntityId = 1
        nextEventId = 1
        nextQueueId = 1
        simTimeSec = 0f
        floodMass = PlaceholderTuning.INITIAL_FLOOD_MASS
        totalMassEarned = 0
        floodStage = FloodStage.FERAL
        wavesLaunched = 0
        supply = PlaceholderTuning.INITIAL_SUPPLY
        credits = PlaceholderTuning.INITIAL_CREDITS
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
        nextSpaceActorId = 1
        nextSpaceAlertId = 1
        playerSpaceVehicles = 0
        fleetSpriteIds.clear()
        fleetCargoPreview = SpaceCatalog.rollRandomCargo(rng).summary()
        activeLocationId = SpaceCatalog.ID_JUNGLE
        val (locs, ringId) = SpaceCatalog.generate4Destinations(activeLocationId)
        strategicLocations.addAll(locs)
        floodStartRingId = ringId
        selectedLocationId = activeLocationId
        addSpaceAlert(floodStartRingId, "Ring outbreak detected (NOT yet consumed)", isFlood = true)
        addSpaceAlert(activeLocationId, "Feral Flood Nest active on Jungle Planet", isFlood = true)
        phase = if (startPlaying) GamePhase.PLAYING else GamePhase.MENU

        // 1. Player UNSC Start Pocket — SW (max practical wrapped distance on 3200x3200 torus!)
        hqPos = 512f to 2560f
        val hq = spawnUnscBuilding(BuildingType.HQ, hqPos.first, hqPos.second)
        val mine = spawnUnscBuilding(BuildingType.MINE, 384f, 2560f)
        val reactor = spawnUnscBuilding(BuildingType.REACTOR, 640f, 2560f)

        // Starting mobile force (2 Marine squads selected by default so player can act immediately)
        spawnCombatUnit(UnitCatalog.specFor(UnitSpriteId.MARINE_SQUAD)!!, 464f, 2440f, selected = true)
        spawnCombatUnit(UnitCatalog.specFor(UnitSpriteId.MARINE_SQUAD)!!, 560f, 2440f, selected = true)

        // 5 civilian workers (all 5 visual job variants), staffed on Mine & Reactor right away
        val c1 = spawnCivilian(UnitSpriteId.CIV_WORKER, Faction.UNSC, 384f, 2624f)
        val c2 = spawnCivilian(UnitSpriteId.CIV_ENGINEER, Faction.UNSC, 424f, 2608f)
        val c3 = spawnCivilian(UnitSpriteId.CIV_SCIENTIST, Faction.UNSC, 640f, 2624f)
        val c4 = spawnCivilian(UnitSpriteId.CIV_MEDIC, Faction.UNSC, 488f, 2636f)
        val c5 = spawnCivilian(UnitSpriteId.CIV_MILITIA, Faction.UNSC, 575f, 2500f)
        assignWorkerToBuilding(c1, mine)
        assignWorkerToBuilding(c2, mine)
        assignWorkerToBuilding(c3, reactor)
        assignWorkerToBuilding(c4, hq)
        assignWorkerToBuilding(c5, hq)

        // 2. Neutral Passive Colony — Center (~1450u+ from BOTH player SW and Flood NE!)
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

        // Neutral passive workers at colony + small outpost away from Nest aggro (player can rescue/claim before Flood reaches it!)
        spawnCivilian(UnitSpriteId.CIV_WORKER, Faction.PASSIVE, 1565f, 1575f)
        spawnCivilian(UnitSpriteId.CIV_ENGINEER, Faction.PASSIVE, 1640f, 1555f)
        spawnCivilian(UnitSpriteId.CIV_SCIENTIST, Faction.PASSIVE, 1645f, 1615f)
        spawnCivilian(UnitSpriteId.CIV_WORKER, Faction.PASSIVE, 2260f, 940f) // Outpost risk zone — untouched at start
        spawnPassiveBuilding(UnitSpriteId.BLDG_HOME, Faction.PASSIVE, 2280f, 980f)

        // 3. HARDER Feral Flood Nest Stronghold — NE (~1541u wrapped distance from Player SW on 3200x3200!)
        // Build 1.0.5 LOCKED RULE: ZERO Pure Forms at start — Pure Forms unlock ONLY after Hive/Coordinated Mass!
        nestPos = 2688f to 512f
        spawnFloodNest(nestPos.first, nestPos.second)
        spawnFloodUnit(EntityKind.FLOOD_INFECTION, 2585f, 580f)
        spawnFloodUnit(EntityKind.FLOOD_INFECTION, 2655f, 615f)
        spawnFloodUnit(EntityKind.FLOOD_INFECTION, 2740f, 590f)
        spawnFloodUnit(EntityKind.FLOOD_INFECTION, 2610f, 445f)
        spawnFloodUnit(EntityKind.FLOOD_COMBAT, 2575f, 515f)
        spawnFloodUnit(EntityKind.FLOOD_COMBAT, 2635f, 600f)
        spawnFloodUnit(EntityKind.FLOOD_COMBAT, 2755f, 535f)
        spawnFloodUnit(EntityKind.FLOOD_COMBAT, 2555f, 560f)
        spawnFloodUnit(EntityKind.FLOOD_COMBAT, 2645f, 435f)
        spawnFloodUnit(EntityKind.FLOOD_CARRIER, 2615f, 540f)
        spawnFloodUnit(EntityKind.FLOOD_CARRIER, 2705f, 460f)

        // Horror biomass corruption anchored strictly around the Flood Nest (grows ONLY from events/conversions)
        corruptionPatches.add(CorruptionPatch(nestPos.first, nestPos.second, 360f, 1.0f, 101))
        corruptionPatches.add(CorruptionPatch(nestPos.first - 210f, nestPos.second + 150f, 190f, 0.72f, 202))
        corruptionPatches.add(CorruptionPatch(nestPos.first + 165f, nestPos.second + 125f, 165f, 0.65f, 303))
        corruptionPatches.add(CorruptionPatch(nestPos.first - 140f, nestPos.second - 130f, 150f, 0.60f, 404))

        totalInitialPassives = entities.count {
            it.kind == EntityKind.PASSIVE_BUILDING || it.kind == EntityKind.PASSIVE_VEHICLE ||
                (it.kind == EntityKind.CIVILIAN && it.faction == Faction.PASSIVE)
        }.coerceAtLeast(1)

        logEvent("INIT", "${PlaceholderTuning.BUILD_VERSION} ready (3200×3200 · 4 Space Worlds). Feral Nest (no start Pure Forms) · Mass = 0.")
    }

    fun startGame() {
        if (phase == GamePhase.MENU) phase = GamePhase.PLAYING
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
        val wx = WrapMath.wrap(x, worldWidth)
        val wy = WrapMath.wrap(y, worldHeight)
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
            rallyX = WrapMath.wrap(wx, worldWidth),
            rallyY = WrapMath.wrap(wy - type.radius - 58f, worldHeight),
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
            x = WrapMath.wrap(x, worldWidth),
            y = WrapMath.wrap(y, worldHeight),
            radius = spec.radius,
            hp = spec.maxHp,
            maxHp = spec.maxHp,
            selected = selected,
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
            x = WrapMath.wrap(x, worldWidth),
            y = WrapMath.wrap(y, worldHeight),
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
            x = WrapMath.wrap(x, worldWidth),
            y = WrapMath.wrap(y, worldHeight),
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
            x = WrapMath.wrap(x, worldWidth),
            y = WrapMath.wrap(y, worldHeight),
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
            x = WrapMath.wrap(x, worldWidth),
            y = WrapMath.wrap(y, worldHeight),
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
            x = WrapMath.wrap(x, worldWidth),
            y = WrapMath.wrap(y, worldHeight),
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
        return WrapMath.wrap(round(rawCoord / step) * step, maxAxis)
    }

    fun checkBuildPlacement(type: BuildingType, rawX: Float, rawY: Float): BuildPlacementCheck {
        val x = snapBuildCoord(type, rawX, worldWidth)
        val y = snapBuildCoord(type, rawY, worldHeight)
        if (supply < type.supplyCost) return BuildPlacementCheck(false, "Need ${type.supplyCost} Supply")
        if (credits < type.creditCost) return BuildPlacementCheck(false, "Need ${type.creditCost} Credits")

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
            if (WrapMath.distance(x, y, other.x, other.y, worldWidth, worldHeight) < minDist) {
                return if (other.kind == EntityKind.FLOOD_NEST) {
                    BuildPlacementCheck(false, "Too close to Flood Nest")
                } else {
                    BuildPlacementCheck(false, "Blocked by ${other.displayName}")
                }
            }
        }
        return BuildPlacementCheck(true)
    }

    fun placeBuilding(type: BuildingType, rawX: Float, rawY: Float): SimEntity? {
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

    // ---------- Production Queues & Rally Points ----------

    fun countAliveAndQueued(spriteId: UnitSpriteId): Int {
        val aliveGround = entities.count { it.alive && it.faction == Faction.UNSC && it.spriteId == spriteId }
        val aliveSpace = fleetSpriteIds.count { it == spriteId }
        val queued = entities.filter { it.isProducer }.sumOf { b -> b.productionQueue.count { it.spec.spriteId == spriteId } }
        return aliveGround + aliveSpace + queued
    }

    fun queueUnit(buildingId: Int, spec: ProducibleUnitSpec): Boolean {
        val bldg = entities.firstOrNull { it.id == buildingId && it.isProducer } ?: return false
        if (bldg.buildingType != spec.producer) return false
        if (bldg.productionQueue.size >= PlaceholderTuning.MAX_PRODUCTION_QUEUE) return false
        val cap = spec.maxAllowed
        if (cap != null && countAliveAndQueued(spec.spriteId) >= cap) {
            logEvent("CAP", "${spec.label} limit reached ($cap max) [PLACEHOLDER]", isAlert = true)
            return false
        }
        if (spec.isCivilian) {
            val aliveCivs = entities.count { it.alive && it.faction == Faction.UNSC && it.kind == EntityKind.CIVILIAN }
            val queuedCivs = entities.filter { it.isProducer }.sumOf { b -> b.productionQueue.count { it.spec.isCivilian } }
            if (aliveCivs + queuedCivs >= computeCivilianCap()) {
                logEvent("CAP", "Build Habitat for more Civilian cap! [PH/PROPOSED]", isAlert = true)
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
        val bldg = entities.firstOrNull { it.id == buildingId && it.isProducer } ?: return false
        val item = bldg.productionQueue.firstOrNull { it.id == queueItemId } ?: return false
        bldg.productionQueue = bldg.productionQueue.filterNot { it.id == queueItemId }
        supply += item.spec.supplyCost
        credits += item.spec.creditCost
        logEvent("CANCEL", "Refunded ${item.spec.label}")
        return true
    }

    fun setRallyPoint(buildingId: Int, wx: Float, wy: Float) {
        val bldg = entities.firstOrNull { it.id == buildingId && it.isProducer } ?: return
        bldg.rallyX = WrapMath.wrap(wx, worldWidth)
        bldg.rallyY = WrapMath.wrap(wy, worldHeight)
        bursts.add(BurstEffect(bldg.rallyX, bldg.rallyY, 24f, 0xFFF2B63DL, 0.45f, 0.45f))
        logEvent("RALLY", "${bldg.displayName} rally point set")
    }

    // ---------- Staffing & Logistics ----------

    fun assignWorkerToBuilding(worker: SimEntity, building: SimEntity) {
        worker.assignedBuildingId = building.id
        worker.orderType = OrderType.STAFF
        worker.targetEntityId = building.id
        worker.targetX = building.x
        worker.targetY = building.y
    }

    fun autoAssignIdleStaff(): Int {
        val staffCounts = computeStaffCounts().toMutableMap()
        val priorityBuildings = entities
            .filter { it.alive && it.faction == Faction.UNSC &&
                (it.buildingType?.maxStaff ?: 0) > 0 }
            .sortedBy {
                when (it.buildingType) {
                    BuildingType.REACTOR -> 0
                    BuildingType.MINE -> 1
                    BuildingType.BARRACKS, BuildingType.VEHICLE_FACTORY, BuildingType.AIRPAD -> 2
                    else -> 3
                }
            }
        var assigned = 0
        val availableCivs = entities.filter {
            it.alive && it.faction == Faction.UNSC && it.kind == EntityKind.CIVILIAN &&
                (it.assignedBuildingId == null || entities.none { b -> b.id == it.assignedBuildingId && b.alive })
        }
        for (civ in availableCivs) {
            val target = priorityBuildings.firstOrNull { (staffCounts[it.id] ?: 0) < (it.buildingType?.maxStaff ?: 0) }
                ?: break
            assignWorkerToBuilding(civ, target)
            staffCounts[target.id] = (staffCounts[target.id] ?: 0) + 1
            assigned++
        }
        if (assigned > 0) logEvent("STAFF", "Assigned $assigned civilian(s) to base buildings")
        return assigned
    }

    fun computeStaffCounts(): Map<Int, Int> {
        val counts = HashMap<Int, Int>()
        for (e in entities) {
            if (!e.alive || e.faction != Faction.UNSC || e.kind != EntityKind.CIVILIAN) continue
            val bid = e.assignedBuildingId ?: continue
            counts[bid] = (counts[bid] ?: 0) + 1
        }
        return counts
    }

    fun computeCivilianCap(): Int {
        val habitats = entities.count { it.alive && it.faction == Faction.UNSC && it.buildingType == BuildingType.HABITAT }
        return PlaceholderTuning.BASE_CIVILIAN_CAP + habitats * PlaceholderTuning.HABITAT_CIV_BONUS
    }

    fun computePowerStats(): Triple<Int, Int, Float> {
        val staff = computeStaffCounts()
        var produced = 0
        var used = 0
        for (e in entities) {
            if (!e.alive || e.faction != Faction.UNSC) continue
            when (e.kind) {
                EntityKind.UNSC_BUILDING -> {
                    val bt = e.buildingType ?: continue
                    if (bt.powerDelta > 0) {
                        val sCount = staff[e.id] ?: 0
                        produced += when {
                            bt == BuildingType.HQ -> bt.powerDelta
                            sCount > 0 -> bt.powerDelta
                            else -> bt.powerDelta / 5 // Minimal unstaffed idle output
                        }
                    } else if (bt.powerDelta < 0) {
                        used += -bt.powerDelta
                    }
                }
                EntityKind.PASSIVE_BUILDING -> {
                    if (e.spriteId == UnitSpriteId.BLDG_POWER_PLANT) produced += 18
                }
                else -> Unit
            }
        }
        val efficiency = if (used <= 0) 1f else (produced.toFloat() / used.toFloat()).coerceIn(0.35f, 1f)
        return Triple(produced, used, efficiency)
    }

    // ---------- Event-Driven Flood Mass & Wave Launcher (LOCKED RULE) ----------

    fun addFloodMassFromEvent(amount: Int, reasonTag: String) {
        if (amount <= 0) return
        floodMass += amount
        totalMassEarned += amount
        updateFloodStageFromMass()
        logEvent(reasonTag, "+$amount Flood Mass (total $floodMass/${PlaceholderTuning.WAVE_MASS_THRESHOLD})", isFlood = true)
        while (floodMass >= PlaceholderTuning.WAVE_MASS_THRESHOLD) {
            val nest = entities.firstOrNull { it.isFloodNest } ?: break
            floodMass -= PlaceholderTuning.WAVE_MASS_THRESHOLD
            wavesLaunched++
            launchWaveFromNest(nest)
        }
    }

    private fun updateFloodStageFromMass() {
        val next = when {
            totalMassEarned >= FloodStage.COORDINATED.massThreshold -> FloodStage.COORDINATED
            totalMassEarned >= FloodStage.PROTO_GRAVEMIND.massThreshold -> FloodStage.PROTO_GRAVEMIND
            totalMassEarned >= FloodStage.HIVE.massThreshold -> FloodStage.HIVE
            else -> FloodStage.FERAL
        }
        if (next != floodStage) {
            floodStage = next
            logEvent("STAGE", "Flood evolved to ${next.label.uppercase()} (earned Mass: $totalMassEarned)", isFlood = true, isAlert = true)
            // Fully infested locations can launch pods/spores when Flood reaches Hive or higher!
            if (next.ordinal >= FloodStage.HIVE.ordinal) {
                launchFloodSpaceEventFromHeldLocation()
            }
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
            val target = findNearestTargetForFlood(unit, maxRange = worldWidth)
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
                x = WrapMath.wrap(nest.x + cos(cAng).toFloat() * (140f + wavesLaunched * 28f), worldWidth),
                y = WrapMath.wrap(nest.y + sin(cAng).toFloat() * (140f + wavesLaunched * 28f), worldHeight),
                radius = 120f + rng.nextFloat() * 65f,
                intensity = 0.65f,
                seed = 700 + wavesLaunched * 31,
            ),
        )
        if (corruptionPatches.size > 28) corruptionPatches.removeAt(4)
        bursts.add(BurstEffect(nest.x, nest.y, 92f, 0xFF7BE83AL, 0.58f, 0.58f))
        logEvent("WAVE", "Wave #$wavesLaunched (${floodStage.label}) launched from consumption/attack Mass!", isFlood = true, isAlert = true)
    }

    // ---------- Space Strategic Layer (4 Wrapped Destinations + Full Space Battles) ----------

    fun launchFloodSpaceEventFromHeldLocation(forceKind: SpaceActorKind? = null) {
        val held = strategicLocations.filter { it.owner == LocationOwner.FLOOD_HELD }
        val origin = held.randomOrNull(rng)
            ?: strategicLocations.firstOrNull { it.floodNests > 0 && it.id != activeLocationId }
            ?: return
        val target = strategicLocations
            .filter { it.id != origin.id && it.owner != LocationOwner.FLOOD_HELD }
            .minByOrNull { WrapMath.distance(origin.x, origin.y, it.x, it.y, SpaceCatalog.SPACE_WIDTH, SpaceCatalog.SPACE_HEIGHT) }
            ?: return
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
        spaceActors.add(
            SpaceActor(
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
            ),
        )
        addSpaceAlert(target.id, "${origin.name} launched ${kind.label} toward ${target.name}", isFlood = true)
        target.hasAlert = true
        target.alertText = "Incoming ${kind.label}!"
    }

    fun selectStrategicLocation(locationId: String?) {
        selectedLocationId = locationId
    }

    fun travelToLocation(locationId: String): Boolean {
        val dest = strategicLocations.firstOrNull { it.id == locationId } ?: return false
        activeLocationId = dest.id
        selectedLocationId = dest.id
        if (playerSpaceVehicles > 0 && dest.owner == LocationOwner.PASSIVE) {
            dest.owner = LocationOwner.UNSC
            dest.hasPlayerBase = true
            dest.orbitalDefenseHp = max(dest.orbitalDefenseHp, 200f)
            // Transport deploys a real air escort unit hovering on the air layer near HQ/landing pad
            deployTransportedAirUnit(UnitSpriteId.FALCON, hqPos.first + 80f, hqPos.second - 110f)
            addSpaceAlert(dest.id, "UNSC transport landed at ${dest.name} (Falcon air unit docked)", isFlood = false)
        }
        return true
    }

    fun deployTransportedAirUnit(spriteId: UnitSpriteId, x: Float, y: Float): SimEntity {
        val spec = UnitCatalog.specFor(spriteId) ?: UnitCatalog.AIR_UNITS.first()
        val air = spawnCombatUnit(spec, x, y, selected = false)
        air.orderType = OrderType.IDLE
        logEvent("AIRDROP", "Transport dropped ${spec.label} (hovering air layer)")
        return air
    }

    fun sendCivilianConvoy(targetLocationId: String): Boolean {
        val origin = strategicLocations.firstOrNull { it.id == activeLocationId } ?: return false
        val target = strategicLocations.firstOrNull { it.id == targetLocationId } ?: return false
        if (origin.id == target.id) return false
        spaceActors.add(
            SpaceActor(
                id = nextSpaceActorId++,
                kind = SpaceActorKind.CIVILIAN_CONVOY,
                faction = Faction.UNSC,
                label = "Civ Convoy -> ${target.name}",
                x = origin.x,
                y = origin.y,
                originId = origin.id,
                targetId = target.id,
                progress = 0f,
                spriteId = UnitSpriteId.CIV_FREIGHTER,
                hp = 150f,
                maxHp = 150f,
                damage = 8f,
                attackRange = 110f,
            ),
        )
        addSpaceAlert(target.id, "Civilian Convoy departed for ${target.name}", isFlood = false)
        return true
    }

    fun reinforceOrbitalDefense(targetLocationId: String): Boolean {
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

    fun prepareFleetCargoPreview(): String {
        val cargo = SpaceCatalog.rollRandomCargo(rng).summary()
        fleetCargoPreview = cargo
        return cargo
    }

    fun sendTransportConvoy(targetLocationId: String): Boolean {
        if (playerSpaceVehicles <= 0 || fleetSpriteIds.isEmpty()) return false
        val origin = strategicLocations.firstOrNull { it.id == activeLocationId } ?: return false
        val target = strategicLocations.firstOrNull { it.id == targetLocationId } ?: return false
        if (origin.id == target.id) return false
        val cargo = SpaceCatalog.rollRandomCargo(rng)
        fleetCargoPreview = cargo.summary()
        val shipSprite = fleetSpriteIds.firstOrNull { it == UnitSpriteId.PHOENIX } ?: UnitSpriteId.CIV_FREIGHTER
        spaceActors.add(
            SpaceActor(
                id = nextSpaceActorId++,
                kind = SpaceActorKind.UNSC_TRANSPORT,
                faction = Faction.UNSC,
                label = "Transport -> ${target.name}",
                x = origin.x,
                y = origin.y,
                originId = origin.id,
                targetId = target.id,
                progress = 0f,
                spriteId = shipSprite,
                cargoSummary = cargo.summary(),
                hp = 260f,
                maxHp = 260f,
                damage = 18f,
                attackRange = 155f,
            ),
        )
        addSpaceAlert(target.id, "Convoy dispatched to ${target.name} (${cargo.summary()})", isFlood = false)
        return true
    }

    fun sendFleetStrike(targetLocationId: String): Boolean {
        if (playerSpaceVehicles <= 0 || fleetSpriteIds.isEmpty()) return false
        val origin = strategicLocations.firstOrNull { it.id == activeLocationId } ?: return false
        val target = strategicLocations.firstOrNull { it.id == targetLocationId } ?: return false
        if (target.id == origin.id && target.floodBodies == 0 && target.floodNests == 0) return false
        val shipSprite = fleetSpriteIds.maxByOrNull { UnitCatalog.specFor(it)?.damage ?: 0f } ?: UnitSpriteId.PARIS
        val shipSpec = UnitCatalog.specFor(shipSprite)
        val power = ((shipSpec?.damage ?: 60f) / 18f).toInt().coerceAtLeast(3)
        val shipHp = (shipSpec?.maxHp ?: 600f) * 0.45f
        val shipDmg = (shipSpec?.damage ?: 65f) * 0.55f
        spaceActors.add(
            SpaceActor(
                id = nextSpaceActorId++,
                kind = SpaceActorKind.UNSC_ESCORT,
                faction = Faction.UNSC,
                label = "${shipSprite.displayName} -> ${target.name}",
                x = origin.x,
                y = origin.y,
                originId = origin.id,
                targetId = target.id,
                progress = 0f,
                spriteId = shipSprite,
                strikePower = power,
                hp = shipHp,
                maxHp = shipHp,
                damage = shipDmg,
                attackRange = 195f,
                fireInterval = 0.7f,
            ),
        )
        addSpaceAlert(target.id, "${shipSprite.displayName} dispatched to strike ${target.name}!", isFlood = false)
        logEvent("FLEET", "Dispatched ${shipSprite.displayName} toward ${target.name}", isAlert = true)
        return true
    }

    fun addSpaceAlert(locationId: String, message: String, isFlood: Boolean) {
        spaceAlerts.add(0, SpaceAlert(nextSpaceAlertId++, locationId, message, isFlood))
        if (spaceAlerts.size > 16) spaceAlerts.removeAt(spaceAlerts.lastIndex)
    }

    private fun tickSpaceActors(dt: Float) {
        spaceTracers.forEach { it.ttl -= dt }
        spaceTracers.removeAll { it.ttl <= 0f }
        spaceBursts.forEach { it.ttl -= dt }
        spaceBursts.removeAll { it.ttl <= 0f }

        // 1. Orbital Defense platforms auto-engage approaching Flood Space actors!
        for (loc in strategicLocations) {
            if (loc.orbitalAttackCooldown > 0f) loc.orbitalAttackCooldown = max(0f, loc.orbitalAttackCooldown - dt)
            if (loc.orbitalDefenseHp <= 0f || loc.owner == LocationOwner.FLOOD_HELD) continue
            if (loc.orbitalAttackCooldown <= 0f) {
                val threat = spaceActors
                    .filter { it.alive && it.faction == Faction.FLOOD }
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

        // 2. Space ship-to-ship & pod combat!
        val living = spaceActors.filter { it.alive }
        for (actor in living) {
            if (actor.attackCooldown > 0f) actor.attackCooldown = max(0f, actor.attackCooldown - dt)
            if (actor.attackCooldown > 0f) continue
            val enemy = living
                .filter { it.alive && it.faction != actor.faction }
                .minByOrNull { WrapMath.distance(actor.x, actor.y, it.x, it.y, SpaceCatalog.SPACE_WIDTH, SpaceCatalog.SPACE_HEIGHT) }
                ?.takeIf { WrapMath.distance(actor.x, actor.y, it.x, it.y, SpaceCatalog.SPACE_WIDTH, SpaceCatalog.SPACE_HEIGHT) <= actor.attackRange }
            if (enemy != null) {
                actor.attackCooldown = actor.fireInterval
                enemy.hp -= actor.damage
                val tracerCol = if (actor.faction == Faction.FLOOD) 0xFF7BE83AL else 0xFFFFE082L
                spaceTracers.add(SpaceTracerEffect(actor.x, actor.y, enemy.x, enemy.y, tracerCol, 0.20f, 0.20f))
                if (enemy.hp <= 0f) {
                    enemy.alive = false
                    spaceBursts.add(SpaceBurstEffect(enemy.x, enemy.y, 40f, if (enemy.faction == Faction.FLOOD) 0xFF7BE83AL else 0xFFE05246L, 0.5f, 0.5f))
                    addSpaceAlert(actor.targetId, "${actor.kind.label} destroyed ${enemy.kind.label} in orbit!", isFlood = actor.faction == Faction.FLOOD)
                }
            }
        }

        // 3. Wrapped toroidal transit & arrival impacts
        val finished = mutableListOf<SpaceActor>()
        for (actor in spaceActors) {
            if (!actor.alive) {
                finished.add(actor)
                continue
            }
            val o = strategicLocations.firstOrNull { it.id == actor.originId } ?: continue
            val t = strategicLocations.firstOrNull { it.id == actor.targetId } ?: continue
            val speed = when (actor.kind) {
                SpaceActorKind.FLOOD_POD -> 0.08f
                SpaceActorKind.FLOOD_SPORE -> 0.05f
                SpaceActorKind.FLOOD_CARRIER -> 0.04f
                SpaceActorKind.FLOOD_INFECTED_SHIP -> 0.06f
                SpaceActorKind.UNSC_ESCORT -> 0.14f
                SpaceActorKind.UNSC_TRANSPORT -> 0.09f
                else -> 0.07f
            }
            actor.progress = min(1f, actor.progress + speed * dt)
            val dx = WrapMath.delta(o.x, t.x, SpaceCatalog.SPACE_WIDTH)
            val dy = WrapMath.delta(o.y, t.y, SpaceCatalog.SPACE_HEIGHT)
            actor.angleDeg = WrapMath.angleDegUp(dx, dy)
            actor.x = WrapMath.wrap(o.x + dx * actor.progress, SpaceCatalog.SPACE_WIDTH)
            actor.y = WrapMath.wrap(o.y + dy * actor.progress, SpaceCatalog.SPACE_HEIGHT)
            if (actor.progress >= 1f) {
                finished.add(actor)
                if (actor.faction == Faction.FLOOD) {
                    // Damage orbital defense first; breach adds real infestation!
                    if (t.orbitalDefenseHp > 0f) {
                        t.orbitalDefenseHp = (t.orbitalDefenseHp - actor.damage * 2.5f).coerceAtLeast(0f)
                        spaceBursts.add(SpaceBurstEffect(t.x, t.y, 44f, 0xFF7BE83AL, 0.5f, 0.5f))
                    }
                    val infGain = when (actor.kind) {
                        SpaceActorKind.FLOOD_CARRIER -> 45
                        SpaceActorKind.FLOOD_INFECTED_SHIP -> 35
                        else -> 25
                    }
                    t.infestationPercent = (t.infestationPercent + infGain).coerceAtMost(100)
                    t.floodBodies += 3
                    if (t.floodNests == 0) t.floodNests = 1
                    t.owner = if (t.infestationPercent >= 100) LocationOwner.FLOOD_HELD else LocationOwner.CONTESTED
                    t.hasAlert = true
                    t.alertText = if (t.owner == LocationOwner.FLOOD_HELD) "Flood Planet! Launching carriers/spores!" else "${actor.kind.label} impact! +$infGain% Infest"
                    addSpaceAlert(t.id, "${t.name}: ${t.alertText}", isFlood = true)
                    if (t.id == activeLocationId) {
                        val n = entities.firstOrNull { it.isFloodNest }
                        if (n != null) {
                            spawnFloodUnit(EntityKind.FLOOD_INFECTION, n.x - 40f, n.y + 40f)
                            spawnFloodUnit(EntityKind.FLOOD_COMBAT, n.x - 20f, n.y + 60f)
                        }
                    }
                } else if (actor.kind == SpaceActorKind.CIVILIAN_CONVOY) {
                    supply += 85f
                    credits += 35f
                    addSpaceAlert(t.id, "Civilian Convoy arrived at ${t.name} (+85 Sup / +35 Cr [PH])", isFlood = false)
                } else if (actor.kind == SpaceActorKind.UNSC_TRANSPORT) {
                    t.hasPlayerBase = true
                    if (t.owner == LocationOwner.PASSIVE) t.owner = LocationOwner.UNSC
                    t.orbitalDefenseHp = (t.orbitalDefenseHp + 110f).coerceAtMost(t.orbitalDefenseMaxHp)
                    supply += 65f
                    credits += 30f
                    if (t.id == activeLocationId) {
                        deployTransportedAirUnit(UnitSpriteId.HORNET, hqPos.first + 70f, hqPos.second - 110f)
                    }
                    addSpaceAlert(t.id, "Transport delivered reinforcements + air escort to ${t.name}!", isFlood = false)
                } else if (actor.faction == Faction.UNSC && actor.kind == SpaceActorKind.UNSC_ESCORT) {
                    // Real orbital bombardment resolution (assault support!)
                    spaceBursts.add(SpaceBurstEffect(t.x, t.y, 48f, 0xFFFFE082L, 0.55f, 0.55f))
                    if (t.id == activeLocationId) {
                        entities.filter { it.isFloodBody || it.isFloodNest }.take(2).forEach { targetEnt ->
                            targetEnt.hp -= actor.strikePower * 45f
                            targetEnt.hitFlashTimer = 0.2f
                            bursts.add(BurstEffect(targetEnt.x, targetEnt.y, targetEnt.radius + 26f, 0xFFFFE082L, 0.5f, 0.5f))
                            if (targetEnt.hp <= 0f) targetEnt.alive = false
                        }
                        logEvent("ORBITAL", "Fleet assault support struck surface Flood on ${t.name}!", isAlert = true)
                        addSpaceAlert(t.id, "Orbital strike hit ${t.name} surface Flood!", isFlood = false)
                    } else {
                        t.floodBodies = (t.floodBodies - actor.strikePower).coerceAtLeast(0)
                        if (t.floodBodies == 0 && t.floodNests > 0) {
                            t.floodNests = (t.floodNests - 1).coerceAtLeast(0)
                        }
                        if (t.floodBodies == 0 && t.floodNests == 0) {
                            t.infestationPercent = 0
                            t.owner = LocationOwner.UNSC
                            t.hasAlert = false
                            t.alertText = null
                            addSpaceAlert(t.id, "${t.name} PURGED by UNSC fleet strike!", isFlood = false)
                        } else {
                            t.infestationPercent = (t.infestationPercent - 25).coerceAtLeast(10)
                            addSpaceAlert(t.id, "Orbital strike on ${t.name}: ${t.floodBodies} bodies / ${t.floodNests} nest left", isFlood = false)
                        }
                    }
                }
            }
        }
        spaceActors.removeAll(finished)
    }

    // ---------- Selection & Orders (Generous Touch Targets) ----------

    fun selectAt(worldX: Float, worldY: Float, extraTapTolerance: Float = 24f): SimEntity? {
        val hit = entities
            .filter { it.canPlayerSelect }
            .minByOrNull { WrapMath.distance(worldX, worldY, it.x, it.y, worldWidth, worldHeight) }
            ?.takeIf { WrapMath.distance(worldX, worldY, it.x, it.y, worldWidth, worldHeight) <= it.radius + extraTapTolerance }
        entities.forEach { it.selected = false }
        if (hit != null) hit.selected = true
        return hit
    }

    fun selectBox(wx1: Float, wy1: Float, wx2: Float, wy2: Float): Int {
        val cx = WrapMath.wrap((wx1 + wx2) * 0.5f, worldWidth)
        val cy = WrapMath.wrap((wy1 + wy2) * 0.5f, worldHeight)
        val hw = abs(WrapMath.delta(wx1, wx2, worldWidth)) * 0.5f + 16f
        val hh = abs(WrapMath.delta(wy1, wy2, worldHeight)) * 0.5f + 16f
        var count = 0
        entities.forEach { e ->
            val inside = e.isMovablePlayerUnit &&
                abs(WrapMath.delta(cx, e.x, worldWidth)) <= hw &&
                abs(WrapMath.delta(cy, e.y, worldHeight)) <= hh
            e.selected = inside
            if (inside) count++
        }
        return count
    }

    fun selectAllArmy() {
        entities.forEach { e ->
            e.selected = e.isCombatPlayerUnit || (e.alive && e.faction == Faction.UNSC && e.kind == EntityKind.PASSIVE_VEHICLE)
        }
    }

    fun selectAllCivilians() {
        entities.forEach { e ->
            e.selected = e.alive && e.faction == Faction.UNSC && e.kind == EntityKind.CIVILIAN
        }
    }

    fun clearSelection() {
        entities.forEach { it.selected = false }
    }

    fun issueOrderAt(worldX: Float, worldY: Float, extraTapTolerance: Float = 26f): String? {
        val selectedUnits = entities.filter { it.selected && it.isMovablePlayerUnit }
        if (selectedUnits.isEmpty()) return null

        val tappedEntity = entities
            .filter { it.alive }
            .minByOrNull { WrapMath.distance(worldX, worldY, it.x, it.y, worldWidth, worldHeight) }
            ?.takeIf { WrapMath.distance(worldX, worldY, it.x, it.y, worldWidth, worldHeight) <= it.radius + extraTapTolerance }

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
                    assignWorkerToBuilding(unit, tappedEntity)
                    feedbackLabel = "ORDER: STAFF ${tappedEntity.displayName.uppercase()}"
                    markerColor = 0xFFF2B63DL
                }
                else -> {
                    val col = (idx % 4) - 1.5f
                    val row = (idx / 4)
                    val ox = if (selectedUnits.size > 1) col * 30f else 0f
                    val oy = if (selectedUnits.size > 1) row * 30f else 0f
                    unit.orderType = OrderType.MOVE
                    unit.targetEntityId = null
                    unit.assignedBuildingId = null
                    unit.targetX = WrapMath.wrap(worldX + ox, worldWidth)
                    unit.targetY = WrapMath.wrap(worldY + oy, worldHeight)
                }
            }
        }
        bursts.add(BurstEffect(WrapMath.wrap(worldX, worldWidth), WrapMath.wrap(worldY, worldHeight), 26f, markerColor, 0.42f, 0.42f))
        return feedbackLabel
    }

    fun orderSelectedClaimNearest(): Boolean {
        val selected = entities.filter { it.selected && it.isMovablePlayerUnit }
        if (selected.isEmpty()) return false
        val first = selected.first()
        val passive = entities
            .filter { it.alive && it.faction == Faction.PASSIVE &&
                (it.kind == EntityKind.PASSIVE_BUILDING || it.kind == EntityKind.PASSIVE_VEHICLE) }
            .minByOrNull { WrapMath.distance(first.x, first.y, it.x, it.y, worldWidth, worldHeight) }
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
        entities.filter { it.selected && it.isMovablePlayerUnit }.forEach {
            it.orderType = OrderType.HOLD
            it.targetEntityId = null
            it.assignedBuildingId = null
        }
    }

    // ---------- Tick Step ----------

    fun tick(rawDt: Float) {
        if (phase != GamePhase.PLAYING) return
        val dt = rawDt.coerceIn(0f, 0.05f)
        if (dt <= 0f) return
        simTimeSec += dt

        tracers.forEach { it.ttl -= dt }
        tracers.removeAll { it.ttl <= 0f }
        bursts.forEach { it.ttl -= dt }
        bursts.removeAll { it.ttl <= 0f }

        val staffCounts = computeStaffCounts()
        val (_, _, powerEff) = computePowerStats()

        val current = entities.toList()
        for (e in current) {
            if (!e.alive) continue
            if (e.hitFlashTimer > 0f) e.hitFlashTimer = max(0f, e.hitFlashTimer - dt)
            if (e.muzzleFlashTimer > 0f) e.muzzleFlashTimer = max(0f, e.muzzleFlashTimer - dt)
            if (e.attackCooldown > 0f) e.attackCooldown = max(0f, e.attackCooldown - dt)
            if (e.shapeShiftCooldown > 0f) e.shapeShiftCooldown = max(0f, e.shapeShiftCooldown - dt)

            when (e.faction) {
                Faction.UNSC -> tickUnscEntity(e, dt, staffCounts[e.id] ?: 0, powerEff)
                Faction.FLOOD -> tickFloodEntity(e, dt)
                Faction.PASSIVE -> Unit // Passive never drifts or spawns on idle timer
            }
        }

        entities.removeAll { !it.alive }
        tickSpaceActors(dt)
        syncActiveLocationStats()
        evaluateEndConditions()
    }

    private fun tickUnscEntity(e: SimEntity, dt: Float, staffCount: Int, powerEff: Float) {
        when (e.kind) {
            EntityKind.UNSC_BUILDING -> tickUnscBuilding(e, dt, staffCount, powerEff)
            EntityKind.MARINE_SQUAD, EntityKind.UNSC_COMBAT_UNIT -> {
                val spec = UnitCatalog.specFor(e.spriteId)
                val range = spec?.range ?: PlaceholderTuning.MARINE_RANGE
                val dmg = spec?.damage ?: PlaceholderTuning.MARINE_DAMAGE
                val fireInt = spec?.fireInterval ?: PlaceholderTuning.MARINE_FIRE_INTERVAL
                val speed = spec?.speed ?: PlaceholderTuning.SPEED_MARINE_SQUAD
                val enemy = findTargetEntity(e.targetEntityId)?.takeIf { it.faction == Faction.FLOOD }
                    ?: findNearestFlood(e, range)
                if (e.orderType == OrderType.ATTACK && enemy != null) {
                    val dist = WrapMath.distance(e.x, e.y, enemy.x, enemy.y, worldWidth, worldHeight)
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
                        OrderType.IDLE -> if (e.isAirUnit()) {
                            // Rusted-Warfare style smooth hover-orbit / airpad dock drift when idle
                            val dock = entities.firstOrNull { it.alive && it.buildingType == BuildingType.AIRPAD }
                            val ax = dock?.x ?: e.targetX
                            val ay = dock?.y ?: e.targetY
                            val orbitAng = simTimeSec * 0.9f + e.id * 1.4f
                            val ox = ax + cos(orbitAng) * 44f
                            val oy = ay + sin(orbitAng) * 44f
                            moveTowards(e, ox, oy, speed * 0.48f, dt)
                        }
                        else -> Unit
                    }
                    if (enemy != null && WrapMath.distance(e.x, e.y, enemy.x, enemy.y, worldWidth, worldHeight) <= range) {
                        faceEntity(e, enemy, dt)
                        tryFireAt(e, enemy, dmg, fireInt, tracerColorFor(e.spriteId))
                    }
                }
            }
            EntityKind.CIVILIAN -> {
                when (e.orderType) {
                    OrderType.MOVE -> if (moveTowards(e, e.targetX, e.targetY, PlaceholderTuning.SPEED_CIVILIAN, dt)) e.orderType = OrderType.IDLE
                    OrderType.CLAIM -> tickClaimOrder(e, PlaceholderTuning.SPEED_CIVILIAN, dt)
                    OrderType.STAFF -> {
                        val bldg = findTargetEntity(e.assignedBuildingId)
                        if (bldg == null || !bldg.isAnyPlayerBuilding) {
                            e.assignedBuildingId = null
                            e.orderType = OrderType.IDLE
                        } else {
                            val dist = WrapMath.distance(e.x, e.y, bldg.x, bldg.y, worldWidth, worldHeight)
                            if (dist > bldg.radius + 26f) {
                                moveTowards(e, bldg.x, bldg.y, PlaceholderTuning.SPEED_CIVILIAN, dt)
                            } else if (bldg.kind == EntityKind.PASSIVE_BUILDING) {
                                supply += PlaceholderTuning.CLAIMED_PASSIVE_SUPPLY_PER_STAFF * dt
                            }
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
                if (e.orderType == OrderType.MOVE) {
                    if (moveTowards(e, e.targetX, e.targetY, PlaceholderTuning.SPEED_VEHICLE, dt)) e.orderType = OrderType.IDLE
                } else if (e.orderType == OrderType.CLAIM) {
                    tickClaimOrder(e, PlaceholderTuning.SPEED_VEHICLE, dt)
                }
            }
            else -> Unit
        }
    }

    private fun tickUnscBuilding(e: SimEntity, dt: Float, staffCount: Int, powerEff: Float) {
        when (e.buildingType) {
            BuildingType.HQ -> {
                supply += PlaceholderTuning.HQ_SUPPLY_TRICKLE * dt
                credits += PlaceholderTuning.HQ_CREDIT_TRICKLE * dt
            }
            BuildingType.MINE -> {
                if (staffCount > 0) {
                    supply += PlaceholderTuning.MINE_SUPPLY_PER_STAFF_PER_SEC * staffCount * powerEff * dt
                    credits += PlaceholderTuning.MINE_CREDIT_PER_STAFF_PER_SEC * staffCount * powerEff * dt
                } else {
                    supply += PlaceholderTuning.MINE_UNSTAFFED_TRICKLE * dt
                }
            }
            BuildingType.TURRET -> {
                val enemy = findNearestFlood(e, PlaceholderTuning.TURRET_RANGE)
                if (enemy != null) {
                    faceEntity(e, enemy, dt)
                    val effInterval = PlaceholderTuning.TURRET_FIRE_INTERVAL / powerEff.coerceAtLeast(0.35f)
                    tryFireAt(e, enemy, PlaceholderTuning.TURRET_DAMAGE, effInterval, 0xFF9BE7FFL)
                }
            }
            else -> Unit
        }

        // Process real FIFO production queue
        if (e.isProducer && e.productionQueue.isNotEmpty()) {
            val staffBoost = if (staffCount > 0) 1.25f else 1.0f
            val head = e.productionQueue.first()
            val updatedProgress = head.progressSec + dt * powerEff * staffBoost
            if (updatedProgress >= head.spec.buildTimeSec) {
                e.productionQueue = e.productionQueue.drop(1)
                val sx = WrapMath.wrap(e.x + (rng.nextFloat() - 0.5f) * 26f, worldWidth)
                val sy = WrapMath.wrap(e.y - e.radius - 26f, worldHeight)
                if (head.spec.isSpace) {
                    // Deploy newly commissioned canonical UNSC Space ship directly into orbital fleet!
                    fleetSpriteIds.add(head.spec.spriteId)
                    playerSpaceVehicles = fleetSpriteIds.size
                    addSpaceAlert(activeLocationId, "${head.spec.label} deployed to orbit! Space control unlocked.", isFlood = false)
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
        val dist = WrapMath.distance(e.x, e.y, target.x, target.y, worldWidth, worldHeight)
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
            .minByOrNull { WrapMath.distance(e.x, e.y, it.x, it.y, worldWidth, worldHeight) }
            ?.takeIf { WrapMath.distance(e.x, e.y, it.x, it.y, worldWidth, worldHeight) <= it.radius + e.radius + 14f }

        val target = nearWall
            ?: findTargetEntity(e.targetEntityId)?.takeIf { it.faction != Faction.FLOOD }
            ?: findNearestTargetForFlood(e, PlaceholderTuning.FLOOD_AGGRO_RANGE)
        if (target == null) return // Stay idle — NO timer-driven wandering/spread!

        e.targetEntityId = target.id
        val dist = WrapMath.distance(e.x, e.y, target.x, target.y, worldWidth, worldHeight)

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
            logEvent("BURST", "Carrier burst into 2 Infection Forms", isFlood = true)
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
        logEvent("MORPH", "Pure Form shifted -> ${targetForm.displayName}", isFlood = true)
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
                logEvent("CONVERT", "${target.displayName} converted into Combat Form!", isFlood = true, isAlert = true)
            }
            addFloodMassFromEvent(consumeMass, "CONSUME")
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
        addFloodMassFromEvent(PlaceholderTuning.MASS_GAIN_CONSUME_VEHICLE, "INFEST")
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
                logEvent("DESTROY", "Biomass Nest destroyed! Clear remaining Flood bodies to win.", isAlert = true)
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

    private fun moveTowards(e: SimEntity, tx: Float, ty: Float, speed: Float, dt: Float): Boolean {
        val dx = WrapMath.delta(e.x, tx, worldWidth)
        val dy = WrapMath.delta(e.y, ty, worldHeight)
        val dist = hypot(dx, dy)
        if (e.isAirUnit()) {
            // Rusted-Warfare style smooth banked air momentum & deceleration
            if (dist <= 10f) {
                e.velocityX *= (1f - 3.5f * dt).coerceIn(0f, 1f)
                e.velocityY *= (1f - 3.5f * dt).coerceIn(0f, 1f)
                e.x = WrapMath.wrap(e.x + e.velocityX * dt, worldWidth)
                e.y = WrapMath.wrap(e.y + e.velocityY * dt, worldHeight)
                return true
            }
            val desiredVx = (dx / dist) * speed
            val desiredVy = (dy / dist) * speed
            val accel = (4.2f * dt).coerceIn(0f, 1f)
            e.velocityX += (desiredVx - e.velocityX) * accel
            e.velocityY += (desiredVy - e.velocityY) * accel
            e.angleDeg = WrapMath.moveAngleTowards(e.angleDeg, WrapMath.angleDegUp(e.velocityX, e.velocityY), 240f * dt)
            e.x = WrapMath.wrap(e.x + e.velocityX * dt, worldWidth)
            e.y = WrapMath.wrap(e.y + e.velocityY * dt, worldHeight)
            return false
        }
        if (dist <= 6f) return true
        e.angleDeg = WrapMath.moveAngleTowards(e.angleDeg, WrapMath.angleDegUp(dx, dy), 360f * dt)
        val step = min(dist, speed * dt)
        e.x = WrapMath.wrap(e.x + dx / dist * step, worldWidth)
        e.y = WrapMath.wrap(e.y + dy / dist * step, worldHeight)
        return false
    }

    private fun faceEntity(e: SimEntity, target: SimEntity, dt: Float) {
        val dx = WrapMath.delta(e.x, target.x, worldWidth)
        val dy = WrapMath.delta(e.y, target.y, worldHeight)
        e.angleDeg = WrapMath.moveAngleTowards(e.angleDeg, WrapMath.angleDegUp(dx, dy), 420f * dt)
    }

    private fun findTargetEntity(id: Int?): SimEntity? =
        if (id == null) null else entities.firstOrNull { it.id == id && it.alive }

    private fun findNearestFlood(from: SimEntity, maxRange: Float): SimEntity? =
        entities
            .filter { it.alive && it.faction == Faction.FLOOD }
            .map { it to WrapMath.distance(from.x, from.y, it.x, it.y, worldWidth, worldHeight) }
            .filter { it.second <= maxRange }
            .minByOrNull { it.second }
            ?.first

    private fun findNearestTargetForFlood(from: SimEntity, maxRange: Float): SimEntity? =
        entities
            .filter { it.alive && it.faction != Faction.FLOOD }
            .map { it to WrapMath.distance(from.x, from.y, it.x, it.y, worldWidth, worldHeight) }
            .filter { it.second <= maxRange }
            .minByOrNull { it.second }
            ?.first

    // ---------- Locked Win & Proposed Lose Evaluation ----------

    private fun syncActiveLocationStats() {
        val loc = strategicLocations.firstOrNull { it.id == activeLocationId } ?: return
        val localBodies = entities.count { it.isFloodBody }
        val localNests = entities.count { it.isFloodNest }
        loc.floodBodies = localBodies
        loc.floodNests = localNests
        loc.passiveCivilians = entities.count { it.alive && it.kind == EntityKind.CIVILIAN }
        loc.hasPlayerBase = entities.any { it.isAnyPlayerBuilding }
        val infSum = entities
            .filter { it.alive && (it.kind == EntityKind.PASSIVE_BUILDING || it.kind == EntityKind.PASSIVE_VEHICLE) }
            .sumOf { if (it.isInfestedConversion) 1.0 else it.infestationProgress.toDouble() }
        loc.infestationPercent = ((infSum / totalInitialPassives) * 100.0).toInt().coerceIn(0, 100)
        loc.owner = when {
            localBodies == 0 && localNests == 0 -> LocationOwner.UNSC
            loc.infestationPercent >= 100 || (!loc.hasPlayerBase && localBodies > 0) -> LocationOwner.FLOOD_HELD
            else -> LocationOwner.CONTESTED
        }
    }

    private fun evaluateEndConditions() {
        val totalBodies = strategicLocations.sumOf { it.floodBodies } +
            entities.count { it.isFloodBody } -
            (strategicLocations.firstOrNull { it.id == activeLocationId }?.floodBodies ?: 0)
        val totalNests = strategicLocations.sumOf { it.floodNests } +
            entities.count { it.isFloodNest } -
            (strategicLocations.firstOrNull { it.id == activeLocationId }?.floodNests ?: 0)
        val rebuild = hasRebuildPath()

        if (totalBodies <= 0 && totalNests <= 0) {
            phase = GamePhase.VICTORY
            logEvent("VICTORY", "ALL Flood bodies AND nests/locations destroyed!", isAlert = true)
        } else if (!rebuild) {
            phase = GamePhase.DEFEAT
            logEvent("DEFEAT", "No HQ/location or rebuild path remains (PROPOSED rule).", isFlood = true, isAlert = true)
        }
    }

    fun hasRebuildPath(): Boolean {
        val buildings = entities.count { it.isAnyPlayerBuilding && it.buildingType != BuildingType.WALL }
        val civilians = entities.count { it.alive && it.faction == Faction.UNSC && it.kind == EntityKind.CIVILIAN }
        val army = entities.count { it.isCombatPlayerUnit }
        val vehicles = entities.count { it.alive && it.faction == Faction.UNSC && it.kind == EntityKind.PASSIVE_VEHICLE }
        return buildings > 0 || civilians > 0 || (army > 0 && vehicles > 0)
    }

    fun logEvent(tag: String, message: String, isFlood: Boolean = false, isAlert: Boolean = false) {
        eventLog.add(0, SimEventLog(nextEventId++, simTimeSec, tag, message, isFlood, isAlert))
        if (eventLog.size > 30) eventLog.removeAt(eventLog.lastIndex)
    }

    fun snapshot(): SimSnapshot {
        val staffCounts = computeStaffCounts()
        val (powerProd, powerUsed, powerEff) = computePowerStats()
        val civCap = computeCivilianCap()
        val unscArmy = entities.count { it.isCombatPlayerUnit }
        val unscMarines = entities.count { it.alive && it.faction == Faction.UNSC && it.kind == EntityKind.MARINE_SQUAD }
        val unscCivilians = entities.count { it.alive && it.faction == Faction.UNSC && it.kind == EntityKind.CIVILIAN }
        val playerBuildings = entities.count { it.isAnyPlayerBuilding }
        val claimedVehicles = entities.count { it.alive && it.faction == Faction.UNSC && it.kind == EntityKind.PASSIVE_VEHICLE }
        val neutralPassives = entities.count { it.alive && it.faction == Faction.PASSIVE }
        val floodBodies = entities.count { it.isFloodBody }
        val floodNests = entities.count { it.isFloodNest }
        val infested = entities.count { it.alive && it.isInfestedConversion }
        val infestationProgressSum = entities
            .filter { it.alive && (it.kind == EntityKind.PASSIVE_BUILDING || it.kind == EntityKind.PASSIVE_VEHICLE) }
            .sumOf { if (it.isInfestedConversion) 1.0 else it.infestationProgress.toDouble() }
        val infestPct = ((infestationProgressSum / totalInitialPassives) * 100.0).toInt().coerceIn(0, 100)
        val rebuild = hasRebuildPath()

        val activeLoc = strategicLocations.firstOrNull { it.id == activeLocationId }
        val globalBodies = strategicLocations.sumOf { it.floodBodies } + floodBodies - (activeLoc?.floodBodies ?: 0)
        val globalNests = strategicLocations.sumOf { it.floodNests } + floodNests - (activeLoc?.floodNests ?: 0)

        val selected = entities.filter { it.selected && it.alive }
        val selectedBuildingEntity = selected.singleOrNull()?.takeIf { it.isAnyPlayerBuilding }
        val selectedBuildingInfo = selectedBuildingEntity?.let { b ->
            SelectedBuildingInfo(
                entityId = b.id,
                buildingType = b.buildingType,
                displayName = b.displayName,
                hp = b.hp.toInt(),
                maxHp = b.maxHp.toInt(),
                staffCount = staffCounts[b.id] ?: 0,
                maxStaff = b.buildingType?.maxStaff ?: if (b.kind == EntityKind.PASSIVE_BUILDING) 1 else 0,
                rallyX = b.rallyX,
                rallyY = b.rallyY,
                canProduce = b.isProducer,
                queue = b.productionQueue.toList(),
                options = UnitCatalog.optionsFor(b.buildingType),
                powerEfficiencyPercent = (powerEff * 100f).toInt(),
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

        val objectiveAlert = when {
            infested > 0 -> "Flood biomass spreading ($infested infested)"
            floodStage.ordinal >= FloodStage.HIVE.ordinal -> "Stage: ${floodStage.label} — Pure Forms active!"
            spaceActors.any { it.faction == Faction.FLOOD } -> "Incoming Flood spore pod detected!"
            floodNests > 0 -> "Nest active — do NOT send lone Marines"
            globalNests > 0 -> "Sector clear · Strike ${strategicLocations.count { it.owner == LocationOwner.FLOOD_HELD }} Flood orbit site(s)"
            else -> null
        }

        entities.firstOrNull { it.isFloodNest }?.let { nestPos = it.x to it.y }
        entities.firstOrNull { it.alive && it.buildingType == BuildingType.HQ }?.let { hqPos = it.x to it.y }

        val globalInfestPct = if (strategicLocations.isEmpty()) infestPct else {
            val activeOverride = strategicLocations.sumOf { loc ->
                if (loc.id == activeLocationId) infestPct else loc.infestationPercent
            }
            (activeOverride / strategicLocations.size).coerceIn(0, 100)
        }
        val infestThird = InfestationThird.fromPercent(globalInfestPct)

        val spaceSnap = SpaceSimSnapshot(
            worldWidth = SpaceCatalog.SPACE_WIDTH,
            worldHeight = SpaceCatalog.SPACE_HEIGHT,
            locations = strategicLocations.map { it.copy() },
            actors = spaceActors.map { it.copy() },
            tracers = spaceTracers.map { it.copy() },
            bursts = spaceBursts.map { it.copy() },
            alerts = spaceAlerts.toList(),
            activeLocationId = activeLocationId,
            selectedLocationId = selectedLocationId,
            floodStartRingId = floodStartRingId,
            playerSpaceVehicles = playerSpaceVehicles,
            canViewSpace = true, // LOCKED: always viewable regardless of fleet
            canControlSpace = playerSpaceVehicles > 0, // LOCKED: fleet required to control space units
            fleetSpriteIds = fleetSpriteIds.toList(),
            fleetCargoPreview = fleetCargoPreview,
            floodHeldCount = strategicLocations.count { it.owner == LocationOwner.FLOOD_HELD },
            unscHeldCount = strategicLocations.count { it.owner == LocationOwner.UNSC },
            globalInfestationPercent = globalInfestPct,
            infestationThird = infestThird,
            spaceBattleActive = spaceTracers.isNotEmpty() || (spaceActors.any { it.faction == Faction.FLOOD } && spaceActors.any { it.faction == Faction.UNSC }),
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
            winConditionMet = globalBodies <= 0 && globalNests <= 0,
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
            hasSpaceFleet = playerSpaceVehicles > 0,
            totalGlobalFloodBodies = globalBodies.coerceAtLeast(0),
            totalGlobalFloodNests = globalNests.coerceAtLeast(0),
            globalInfestationPercent = globalInfestPct,
            infestationThird = infestThird,
        )
    }
}
