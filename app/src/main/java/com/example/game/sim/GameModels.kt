package com.example.game.sim

import com.example.game.sprites.UnitSpriteId

enum class Faction {
    UNSC,
    PASSIVE,
    FLOOD,
}

enum class EntityKind {
    MARINE_SQUAD,
    UNSC_COMBAT_UNIT, // Produced infantry/ground/air using UnitCatalog stats
    CIVILIAN,
    PASSIVE_BUILDING,
    PASSIVE_VEHICLE,
    UNSC_BUILDING, // Buildable base structures (HQ, Habitat, Mine, Reactor, Barracks, VehFactory, Airpad, Turret, Wall)
    FLOOD_INFECTION,
    FLOOD_COMBAT,
    FLOOD_CARRIER,
    FLOOD_PURE_FORM, // Shape-shifts between Stalker, Tank, Ranged
    FLOOD_JUGGERNAUT, // Coordinated-stage monstrosity
    FLOOD_NEST,
}

enum class FloodStage(val label: String, val massThreshold: Int, val consumedThreshold: Int) {
    FERAL("Feral", 0, 0),
    HIVE("Hive", 60, 3), // [PH] requires real earned Mass AND consumed hosts/buildings/vehicles
    PROTO_GRAVEMIND("Proto-Gravemind", 140, 6), // [PH]
    COORDINATED("Coordinated", 240, 9), // [PH]
}

data class CorruptionPatch(
    val x: Float,
    val y: Float,
    val radius: Float,
    val intensity: Float, // 0..1 visual dread strength
    val seed: Int,
)

enum class OrderType {
    IDLE,
    MOVE,
    ATTACK,
    CLAIM,
    HOLD,
    WORK,
    STAFF,
    PATROL,
    ESCORT,
    EMBARK,
}

enum class GamePhase {
    MENU,
    PLAYING,
    PAUSED,
    VICTORY,
    DEFEAT,
}

enum class InteractionMode {
    COMMAND, // Tap friendly to select; tap world/enemy/passive to Move/Attack/Claim/Dock
    BOX_SELECT, // Drag marquee rectangle to select multiple units/ships
    BUILD_GHOST, // Position & confirm/cancel building placement ghost
    SET_RALLY, // Tap world/space to place rally point for selected factory/HQ/world
    PATROL, // Tap destination to set patrol loop endpoint for selected units/ships
    ORBITAL_SUPPORT, // Planet only: tap target to trigger orbital fleet bombardment
}

/**
 * ALL numeric values here are explicitly PLACEHOLDER tuning values.
 * Not locked canon numbers; subject to audit once final balance pass is approved.
 */
object PlaceholderTuning {
    const val BUILD_VERSION = "Build 1.0.23"

    // 3200x3200 non-wrapping Planet/Ring Box Arena placeholder for wide base separation
    const val WORLD_WIDTH = 3200f
    const val WORLD_HEIGHT = 3200f
    const val BUILD_GRID_LARGE = 64f
    const val BUILD_GRID_SMALL = 32f

    // Readable zoom & battlefield visual display scale (sprite sheet stays honest 1:1)
    const val ZOOM_MIN = 0.50f
    const val ZOOM_DEFAULT = 1.45f
    const val ZOOM_MAX = 2.80f
    const val BATTLEFIELD_MOBILE_DISPLAY_SCALE = 1.32f

    // LOCKED rule: starting Flood Mass MUST be 0 (never triggers a wave before consumption/attack).
    const val INITIAL_FLOOD_MASS = 0

    // PLACEHOLDER [PH] wave Mass threshold (constant — NO wave-number term, NO timer).
    const val WAVE_MASS_THRESHOLD = 60

    // PLACEHOLDER [PH] Mass gains from actual Flood consumption/attack events only
    const val MASS_GAIN_ON_ATTACK_HIT = 1
    const val MASS_GAIN_CONSUME_CIVILIAN = 8
    const val MASS_GAIN_CONSUME_MARINE = 10
    const val MASS_GAIN_CONSUME_VEHICLE = 14
    const val MASS_GAIN_CONSUME_BUILDING = 20

    // PLACEHOLDER HP values (Nest HARDENED stronghold: 2-4 Marines CANNOT solo/rush-win in 45s!)
    const val HP_MARINE_SQUAD = 135f
    const val HP_CIVILIAN = 45f
    const val HP_PASSIVE_VEHICLE = 140f
    const val HP_PASSIVE_BUILDING = 240f
    const val HP_FLOOD_INFECTION = 38f
    const val HP_FLOOD_COMBAT = 125f
    const val HP_FLOOD_CARRIER = 105f
    const val HP_FLOOD_PURE_STALKER = 175f
    const val HP_FLOOD_PURE_TANK = 420f
    const val HP_FLOOD_PURE_RANGED = 155f
    const val HP_FLOOD_JUGGERNAUT = 760f
    const val HP_FLOOD_NEST = 3400f

    // PLACEHOLDER movement speeds (world units / sec)
    const val SPEED_MARINE_SQUAD = 92f
    const val SPEED_CIVILIAN = 82f
    const val SPEED_VEHICLE = 74f
    const val SPEED_FLOOD_INFECTION = 108f
    const val SPEED_FLOOD_COMBAT = 78f
    const val SPEED_FLOOD_CARRIER = 52f
    const val SPEED_FLOOD_PURE_STALKER = 118f
    const val SPEED_FLOOD_PURE_TANK = 56f
    const val SPEED_FLOOD_PURE_RANGED = 48f
    const val SPEED_FLOOD_JUGGERNAUT = 42f

    // Ship travel / landing transition duration (LOCKED: 2-second fade)
    const val SPACE_TRANSITION_SEC = 2.0f

    // PLACEHOLDER combat / claim / infest radii & timings
    const val MARINE_RANGE = 175f
    const val MARINE_DAMAGE = 20f
    const val MARINE_FIRE_INTERVAL = 0.50f

    const val MILITIA_RANGE = 130f
    const val MILITIA_DAMAGE = 7f
    const val MILITIA_FIRE_INTERVAL = 0.80f

    const val TURRET_RANGE = 235f
    const val TURRET_DAMAGE = 26f
    const val TURRET_FIRE_INTERVAL = 0.42f

    const val FLOOD_ATTACK_RANGE = 32f
    const val FLOOD_INFECTION_DMG = 7f
    const val FLOOD_COMBAT_DMG = 16f
    const val FLOOD_CARRIER_BURST_DMG = 24f
    const val FLOOD_PURE_STALKER_DMG = 22f
    const val FLOOD_PURE_TANK_DMG = 34f
    const val FLOOD_PURE_RANGED_DMG = 18f
    const val FLOOD_PURE_RANGED_RANGE = 235f
    const val FLOOD_JUGGERNAUT_DMG = 48f
    const val FLOOD_NEST_SPINE_RANGE = 275f
    const val FLOOD_NEST_SPINE_DMG = 34f
    const val FLOOD_NEST_SPINE_INTERVAL = 0.58f
    const val FLOOD_ATTACK_INTERVAL = 0.78f
    const val FLOOD_AGGRO_RANGE = 265f

    const val CLAIM_RADIUS = 62f
    const val CLAIM_TIME_SEC = 2.4f // Deliberate capture pacing so player defends claim squads
    const val INFEST_CONTACT_RATE = 0.08f // [PH] per second while actively attacked/infested by Flood

    // Bug 41 autonomous world & detection radii [PH]
    const val POD_LAUNCH_MASS_THRESHOLD = 75 // [PH] Mass earned via consumption/attack (Hive+ only) to launch a Space pod/spore
    const val FLOOD_HUNT_RANGE = 340f // [PH] Autonomous Ring scout host-seeking range (prevents chain-aggro snowballs!)
    const val CIVILIAN_FLEE_RANGE = 220f // [PH] Distance at which passive civilians flee Flood
    const val MILITIA_DETECT_RANGE = 260f // [PH] Distance at which passive city military reacts & calls help
    const val MILITIA_HELP_COOLDOWN_SEC = 18f // [PH] Cooldown between city distress alerts
    const val RELAY_DETECT_RANGE = 320f // [PH] Orbital defense / player world Space detection radius
    const val FLEET_VISION_RANGE = 290f // [PH] UNSC Space fleet vision radius for discovering Ring/pods
    const val FLEET_ARRIVAL_RADIUS = 140f // [PH] Required physical proximity for Travel/Land at a destination

    // Build 1.0.19 starting economy, diminishing galaxy-wide Habitat cap & 15-20 min match pacing [PH]
    const val INITIAL_SUPPLY = 120f
    const val INITIAL_CREDITS = 45f
    const val BASE_CIVILIAN_CAP = 6 // [PH] HQ base cap before Habitats
    const val HABITAT_BONUS_1_2 = 7 // LOCKED: Habitats 1-2 +7 cap each
    const val HABITAT_BONUS_3_4 = 6 // LOCKED: Habitats 3-4 +6 cap each
    const val HABITAT_BONUS_5_6 = 5 // LOCKED: Habitats 5-6 +5 cap each
    const val HABITAT_BONUS_7_PLUS = 4 // LOCKED: Habitats 7+ +4 cap each
    const val CIV_SPAWN_INTERVAL_SEC = 45f // [PH] base 45s per civilian
    const val CIV_SPAWN_REDUCTION_PER_HABITAT_SEC = 3f // [PH] -3s per galaxy Habitat
    const val CIV_SPAWN_MIN_INTERVAL_SEC = 20f // [PH] floor 20s per civilian
    const val CIVILIAN_MANUAL_HOLD_SEC = 30f // [PH] manual civilian move blocks auto-staff recall for 30s
    const val DEMOLISH_REFUND_RATE = 0.5f // [PH] 50% Supply refund (and 50% Credit if building cost Credit)
    const val ELITE_UNLOCK_TIME_SEC = 480f // [PH] 8:00 elapsed unlocks elites if Hive not discovered
    const val MINE_SUPPLY_PER_STAFF_PER_SEC = 0.85f // [PH] 1.70/s w/ 2 staff (~102/min)
    const val MINE_CREDIT_PER_STAFF_PER_SEC = 0.28f // [PH] 0.56/s w/ 2 staff (~33.6/min)
    const val MINE_UNSTAFFED_TRICKLE = 0f // Build 1.0.19: unstaffed Mine MUST produce 0
    const val CLAIMED_PASSIVE_SUPPLY_PER_STAFF = 0.70f // [PH] slowed for 15-20 min pacing
    const val HQ_SUPPLY_TRICKLE = 0f // Build 1.0.21: hidden HQ trickles removed
    const val HQ_CREDIT_TRICKLE = 0f // Build 1.0.21: hidden HQ trickles removed
    const val MAX_PRODUCTION_QUEUE = 5

    /** Paired diminishing bonus for a specific 1-based Habitat index: +7/+7/+6/+6/+5/+5/+4+. */
    fun habitatCapBonusAtIndex(oneBasedIndex: Int): Int = when (oneBasedIndex) {
        1, 2 -> HABITAT_BONUS_1_2
        3, 4 -> HABITAT_BONUS_3_4
        5, 6 -> HABITAT_BONUS_5_6
        else -> HABITAT_BONUS_7_PLUS
    }

    /** Next Habitat cap bonus given the current galaxy-wide Habitat count. */
    fun nextHabitatCapBonus(currentHabitatCount: Int): Int =
        habitatCapBonusAtIndex(currentHabitatCount.coerceAtLeast(0) + 1)

    /** Paired diminishing galaxy-wide Habitat cap bonus: +7, +7, +6, +6, +5, +5, +4, +4, ... */
    fun habitatCapBonusForCount(habitatCount: Int): Int {
        var total = 0
        for (i in 1..habitatCount.coerceAtLeast(0)) {
            total += habitatCapBonusAtIndex(i)
        }
        return total
    }

    /** [PH] Civilian spawn interval: 45s base, -3s per galaxy Habitat, floor 20s. */
    fun civilianSpawnIntervalSec(habitatCount: Int): Float =
        (CIV_SPAWN_INTERVAL_SEC - habitatCount.coerceAtLeast(0) * CIV_SPAWN_REDUCTION_PER_HABITAT_SEC)
            .coerceAtLeast(CIV_SPAWN_MIN_INTERVAL_SEC)

    // Bug 44: Orbital Salvo, Embark/Pelican transport & air dock constants [PH]
    const val ORBITAL_SUPPORT_COOLDOWN_SEC = 12f // [PH] seconds between orbital salvos
    const val ORBITAL_SUPPORT_TIMEOUT_SEC = 10f // [PH] auto-cancel targeting mode timeout
    const val ORBITAL_BLAST_RADIUS = 150f // [PH] world-unit blast radius
    const val ORBITAL_SALVO_DAMAGE = 120f // [PH] damage per Flood hit
    const val PELICAN_CARGO_CAPACITY = 4 // [PH] slots (infantry/civ=1, light vehicle=2)
    const val EMBARK_RADIUS = 72f // [PH] boarding radius around Pelican
    const val AIR_DOCK_RADIUS = 64f // [PH] airpad/HQ docking settle radius

    // Build 1.0.22: paid convoys & real fleet strike cooldown [PH]
    const val CONVOY_SUPPLY_COST = 60f // [PH] real Supply cost for transport convoy
    const val CONVOY_CREDIT_COST = 20f // [PH] real Credit cost for transport convoy
    const val CIV_CONVOY_SUPPLY_COST = 40f // [PH] real Supply cost for civilian convoy
    const val CIV_CONVOY_CREDIT_COST = 10f // [PH] real Credit cost for civilian convoy
    const val FLEET_STRIKE_COOLDOWN_SEC = 18f // [PH] cooldown between real fleet strike orders

    // Build 1.0.16: fixed-timestep & bounded-list stability caps [PH]
    const val FIXED_TIMESTEP_SEC = 1f / 30f // 30Hz deterministic simulation step independent of frame rate
    const val MAX_SUBSTEPS_PER_FRAME = 4
    const val MAX_EVENT_LOG = 80
    const val MAX_SPACE_ALERTS = 40
    const val MAX_CORRUPTION_PATCHES = 28
    const val MAX_TRACERS = 80
    const val MAX_BURSTS = 64
    const val MAX_SPACE_TRACERS = 64
    const val MAX_SPACE_BURSTS = 48
}

sealed class OrbitalOrderResult {
    data class Fired(val tx: Float, val ty: Float, val hits: Int) : OrbitalOrderResult()
    data class Invalid(val reason: String) : OrbitalOrderResult()
}

data class FleetActionResult(
    val ok: Boolean,
    val reason: String,
)

data class StaffActionResult(
    val changed: Int,
    val reason: String,
)

enum class StaffPriority(val label: String) {
    HIGH("High"),
    NORMAL("Normal"),
    OFF("Off"),
}

data class DemolishResult(
    val removed: Boolean,
    val supplyRefund: Int,
    val creditRefund: Int,
    val releasedWorkers: Int,
    val reason: String,
)

data class LocalPowerState(
    val produced: Int,
    val used: Int,
    val pausedBuildingIds: Set<Int>,
)

data class CargoItemInfo(
    val id: Int,
    val displayName: String,
    val spriteId: UnitSpriteId,
    val weight: Int,
)

data class SelectedTransportInfo(
    val entityId: Int,
    val displayName: String,
    val hp: Int,
    val maxHp: Int,
    val cargo: List<CargoItemInfo>,
    val usedSlots: Int,
    val capacity: Int,
    val isDocked: Boolean,
    val canLiftToOrbit: Boolean,
    val canUnload: Boolean,
)

data class ProductionItem(
    val id: Int,
    val spec: ProducibleUnitSpec,
    var progressSec: Float = 0f,
) {
    val progressRatio: Float
        get() = (progressSec / spec.buildTimeSec.coerceAtLeast(0.1f)).coerceIn(0f, 1f)
}

data class BuildPlacementCheck(
    val valid: Boolean,
    val reason: String? = null,
)

data class BuildGhostState(
    val buildingType: BuildingType,
    val worldX: Float,
    val worldY: Float,
    val valid: Boolean,
    val reason: String? = null,
)

data class SimEntity(
    val id: Int,
    var faction: Faction,
    var kind: EntityKind,
    var spriteId: UnitSpriteId,
    var x: Float,
    var y: Float,
    var angleDeg: Float = 0f,
    val radius: Float,
    var hp: Float,
    var maxHp: Float,
    var orderType: OrderType = OrderType.IDLE,
    var targetX: Float = x,
    var targetY: Float = y,
    var targetEntityId: Int? = null,
    var assignedBuildingId: Int? = null, // for civilians staffing buildings
    var buildingType: BuildingType? = null, // for UNSC_BUILDING
    var rallyX: Float = x,
    var rallyY: Float = y - 84f,
    var productionQueue: List<ProductionItem> = emptyList(),
    var selected: Boolean = false,
    var claimProgress: Float = 0f,
    var infestationProgress: Float = 0f,
    var isInfestedConversion: Boolean = false,
    var attackCooldown: Float = 0f,
    var shapeShiftCooldown: Float = 0f, // for Pure Form dynamic morphing
    var hitFlashTimer: Float = 0f,
    var muzzleFlashTimer: Float = 0f,
    var velocityX: Float = 0f, // Rusted-Warfare style air momentum
    var velocityY: Float = 0f,
    var patrolAnchorX: Float = x,
    var patrolAnchorY: Float = y,
    var patrolForward: Boolean = true,
    var escortTargetId: Int? = null,
    var controlGroup: Int? = null,
    var patrolWaypointIndex: Int = 0,
    var isFleeing: Boolean = false,
    // Bug 44: Pelican / transport cargo & Rusted-Warfare air dock state
    var embarkedCargo: List<SimEntity> = emptyList(),
    var cargoCapacity: Int = 0,
    var isAirDocked: Boolean = false,
    var staffPriority: StaffPriority = StaffPriority.NORMAL,
    var manualHoldTimerSec: Float = 0f, // Build 1.0.21 [PH]: manual civilian move hold (blocks auto-staff)
    var alive: Boolean = true,
) {
    val canPlayerSelect: Boolean
        get() = alive && faction == Faction.UNSC

    val isMovablePlayerUnit: Boolean
        get() = alive && faction == Faction.UNSC &&
            (kind == EntityKind.MARINE_SQUAD ||
                kind == EntityKind.UNSC_COMBAT_UNIT ||
                kind == EntityKind.CIVILIAN ||
                kind == EntityKind.PASSIVE_VEHICLE)

    val isCombatPlayerUnit: Boolean
        get() = alive && faction == Faction.UNSC &&
            (kind == EntityKind.MARINE_SQUAD || kind == EntityKind.UNSC_COMBAT_UNIT)

    val isAnyPlayerBuilding: Boolean
        get() = alive && faction == Faction.UNSC &&
            (kind == EntityKind.UNSC_BUILDING || kind == EntityKind.PASSIVE_BUILDING)

    val isProducer: Boolean
        get() = alive && faction == Faction.UNSC && kind == EntityKind.UNSC_BUILDING &&
            (buildingType == BuildingType.HQ ||
                buildingType == BuildingType.BARRACKS ||
                buildingType == BuildingType.VEHICLE_FACTORY ||
                buildingType == BuildingType.AIRPAD)

    val isFloodBody: Boolean
        get() = alive && faction == Faction.FLOOD && kind != EntityKind.FLOOD_NEST

    val isFloodNest: Boolean
        get() = alive && faction == Faction.FLOOD && kind == EntityKind.FLOOD_NEST

    val displayName: String
        get() = when {
            isInfestedConversion -> "Infested ${spriteId.displayName}"
            buildingType != null -> buildingType!!.displayName
            else -> spriteId.displayName
        }

    fun isAirUnit(): Boolean = UnitCatalog.specFor(spriteId)?.isAir == true

    val isTransport: Boolean
        get() = spriteId == UnitSpriteId.PELICAN || spriteId == UnitSpriteId.CIV_MEDEVAC_PELICAN

    val cargoWeight: Int
        get() = when {
            kind == EntityKind.PASSIVE_VEHICLE -> 2
            kind == EntityKind.UNSC_COMBAT_UNIT && !isAirUnit() -> 2
            else -> 1
        }

    val cargoUsedSlots: Int
        get() = embarkedCargo.sumOf { it.cargoWeight }

    val canEmbarkInTransport: Boolean
        get() = alive && faction == Faction.UNSC && isMovablePlayerUnit && !isAirUnit() && !isTransport
}

data class TracerEffect(
    val x1: Float,
    val y1: Float,
    val x2: Float,
    val y2: Float,
    val colorHex: Long,
    var ttl: Float,
    val maxTtl: Float,
)

data class BurstEffect(
    val x: Float,
    val y: Float,
    val radius: Float,
    val colorHex: Long,
    var ttl: Float,
    val maxTtl: Float,
)

data class SimEventLog(
    val id: Int,
    val simTimeSec: Float,
    val tag: String,
    val message: String,
    val isFlood: Boolean = false,
    val isAlert: Boolean = false,
)

data class SelectedBuildingInfo(
    val entityId: Int,
    val buildingType: BuildingType?,
    val displayName: String,
    val hp: Int,
    val maxHp: Int,
    val staffCount: Int,
    val maxStaff: Int,
    val rallyX: Float,
    val rallyY: Float,
    val canProduce: Boolean,
    val queue: List<ProductionItem>,
    val options: List<ProducibleUnitSpec>,
    val powerEfficiencyPercent: Int,
    // Build 1.0.19 truth fields
    val staffPriority: StaffPriority = StaffPriority.NORMAL,
    val isPowered: Boolean = true,
    val inactiveReason: String? = null,
    val powerDelta: Int = 0,
    val civSpawnProgressRatio: Float? = null,
    val civSpawnRemainingSec: Float? = null,
    val civSpawnIntervalSec: Float? = null,
    val nextHabitatCapBonus: Int? = null,
    val lockedReasonBySprite: Map<UnitSpriteId, String> = emptyMap(),
    // Build 1.0.21 demolish & refund preview
    val canDemolish: Boolean = true,
    val demolishBlockedReason: String? = null,
    val demolishSupplyRefund: Int = 0,
    val demolishCreditRefund: Int = 0,
)

data class SimSnapshot(
    val phase: GamePhase,
    val simTimeSec: Float,
    val worldWidth: Float,
    val worldHeight: Float,
    val floodMass: Int,
    val waveMassThreshold: Int,
    val wavesLaunched: Int,
    val infestationPercent: Int,
    val supply: Int,
    val credits: Int,
    val powerProduced: Int,
    val powerUsed: Int,
    val powerEfficiency: Float,
    val unscArmyCount: Int,
    val unscMarines: Int,
    val unscCivilians: Int,
    val civilianCap: Int,
    val playerBuildings: Int,
    val claimedVehicles: Int,
    val neutralPassives: Int,
    val floodBodies: Int,
    val floodNests: Int,
    val infestedEntities: Int,
    val hasRebuildPath: Boolean,
    val winConditionMet: Boolean,
    val loseConditionMet: Boolean,
    val defeatCheckNote: String,
    val selectedSummary: String?,
    val selectedUnitSpriteId: UnitSpriteId?,
    val selectedUnitHpRatio: Float,
    val selectedBuilding: SelectedBuildingInfo?,
    val selectedMovableCount: Int,
    val entities: List<SimEntity>,
    val staffCounts: Map<Int, Int>,
    val tracers: List<TracerEffect>,
    val bursts: List<BurstEffect>,
    val events: List<SimEventLog>,
    val hqPos: Pair<Float, Float>,
    val colonyPos: Pair<Float, Float>,
    val nestPos: Pair<Float, Float>,
    // Stage evolution, horror corruption, 4-destination Space layer & Infestation Thirds
    val floodStage: FloodStage,
    val totalMassEarned: Int,
    val corruptionPatches: List<CorruptionPatch>,
    val activeSectorName: String,
    val objectiveAlert: String?,
    val spaceState: SpaceSimSnapshot,
    val hasSpaceFleet: Boolean,
    val totalGlobalFloodBodies: Int,
    val totalGlobalFloodNests: Int,
    val globalInfestationPercent: Int,
    val infestationThird: InfestationThird,
    // Unified control groups & orbital support cooldown
    val group1Count: Int = 0,
    val group2Count: Int = 0,
    val orbitalSupportReady: Boolean = false,
    val orbitalSupportCooldownSec: Float = 0f,
    // Bug 41 autonomous city & discovery telemetry
    val passiveMilitiaCount: Int = 0,
    val cityHelpAlertActive: Boolean = false,
    val floodDiscovered: Boolean = false,
    val ringFloodMass: Int = 0,
    val ringFloodStage: FloodStage = FloodStage.FERAL,
    // Bug 41 Build 1.0.14/1.0.15: consumed-host stage gate & single-source-of-truth threat stage [PH]
    val consumedHostCount: Int = 0,
    val ringConsumedHosts: Int = 0,
    val effectiveFloodStage: FloodStage = FloodStage.FERAL,
    // Bug 10 Build 1.0.15: explicit idle vs assigned civilian counts
    val unscIdleCivilians: Int = 0,
    val unscAssignedCivilians: Int = 0,
    // Bug 44: Transport cargo panel & orbital radius telemetry
    val selectedTransport: SelectedTransportInfo? = null,
    val hasPlanetTransport: Boolean = false,
    val orbitalBlastRadius: Float = PlaceholderTuning.ORBITAL_BLAST_RADIUS,
    // Build 1.0.16: seed, active biome (prevents Ring Jungle clone), and Developer perf telemetry
    val worldSeed: Int = 0,
    val activeLocationId: String = SpaceCatalog.ID_JUNGLE,
    val activeBiome: LocationBiome = LocationBiome.JUNGLE,
    val lastTickTimeMs: Float = 0f,
    val totalTrackedEntityCount: Int = 0,
    // Build 1.0.19 economy, Habitat, civ spawn & elite lock telemetry [PH]
    val civSpawnProgressRatio: Float = 0f,
    val civSpawnRemainingSec: Float = 0f,
    val civSpawnIntervalSec: Float = PlaceholderTuning.CIV_SPAWN_INTERVAL_SEC,
    val civSpawnActive: Boolean = false,
    val elitesUnlocked: Boolean = false,
    val eliteUnlockReason: String = "",
    val totalGalaxyHabitats: Int = 0,
    val nextHabitatCapBonus: Int = PlaceholderTuning.HABITAT_BONUS_1_2,
    // Build 1.0.22: local orbital fleet presence & Space Flood count for victory/salvo truth
    val hasFleetAtActiveSector: Boolean = false,
    val totalGlobalSpaceFlood: Int = 0,
)
