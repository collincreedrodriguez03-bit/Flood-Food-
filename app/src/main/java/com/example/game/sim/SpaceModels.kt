package com.example.game.sim

import com.example.game.sprites.UnitSpriteId
import kotlin.random.Random

/**
 * LOCKED Space biomes: ONLY Frozen, Desert, Jungle planets + Ring.
 * No ocean or lava. One destination per planet/Ring (4 total, spread out, wrapped Space).
 */
enum class LocationBiome(val label: String) {
    FROZEN("Frozen"),
    DESERT("Desert"),
    JUNGLE("Jungle"),
    RING("Ring"),
}

enum class LocationOwner(val label: String) {
    UNSC("CDF"),
    CONTESTED("Contested"),
    PASSIVE("Neutral"),
    FLOOD_HELD("Paratelevore-Held"),
}

/**
 * Global Infestation % Thirds (HUD + animation/extensions change by third):
 * 0-33: Feral
 * 34-66: Hive / Pods
 * 67-100: Paratelevore World / Carriers / Space Spread
 */
enum class InfestationThird(val label: String, val rangeLabel: String, val behaviorNote: String) {
    FERAL("Feral", "0–33%", "Local infestation · Containment window"),
    HIVE_PODS("Hive / Pods", "34–66%", "Active spore pods · Evolved Forms unlocked"),
    FLOOD_WORLD("Paratelevore World", "67–100%", "Paratelevore carriers & rapid space spread"),
    ;

    companion object {
        fun fromPercent(percent: Int): InfestationThird = when {
            percent >= 67 -> FLOOD_WORLD
            percent >= 34 -> HIVE_PODS
            else -> FERAL
        }
    }
}

enum class SpaceActorKind(val label: String) {
    UNSC_ESCORT("Escort"),
    UNSC_TRANSPORT("Transport"),
    FLOOD_POD("Spore Pod"),
    FLOOD_CARRIER("Spore Carrier"),
    FLOOD_INFECTED_SHIP("Infected Ship"),
    FLOOD_SPORE("Spore Cloud"),
}

enum class SpaceOrderType(val label: String) {
    IDLE("Idle"),
    MOVE("Move"),
    ATTACK("Attack"),
    HOLD("Hold"),
    PATROL("Patrol"),
    ESCORT("Escort"),
    DOCK("Dock"),
}

data class StrategicLocation(
    val id: String,
    val name: String,
    val biome: LocationBiome,
    val x: Float, // 0..SPACE_WIDTH wrapped coordinates
    val y: Float,
    var owner: LocationOwner,
    var infestationPercent: Int = 0, // 0..100
    var passiveCivilians: Int = 12,
    var floodBodies: Int = 0,
    var floodNests: Int = 0,
    var hasPlayerBase: Boolean = false,
    var hasAlert: Boolean = false,
    var alertText: String? = null,
    val isStartingSector: Boolean = false,
    // Orbital defense (equals ground turret presence in Space layer!) [PLACEHOLDER]
    var orbitalDefenseHp: Float = 0f,
    var orbitalDefenseMaxHp: Float = 320f,
    var orbitalAttackCooldown: Float = 0f,
    // Base capacity + tradeoff note per destination [PLACEHOLDER]
    val maxBaseLabel: String = "Max Base +1",
    val tradeoffNote: String = "Balanced colony terrain",
    // Orbital fleet rally pin (wrapped Space coordinates)
    var rallyX: Float = WrapMath.wrap(x + 95f, SpaceCatalog.SPACE_WIDTH),
    var rallyY: Float = WrapMath.wrap(y - 60f, SpaceCatalog.SPACE_HEIGHT),
    // Bug 41 discovery & hidden Ring background ecosystem
    var floodDiscovered: Boolean = true,
    var isRingHiddenSource: Boolean = false,
    var ringFloodMass: Int = 0,
    // Bug 27 Build 1.0.15: live physical fleet presence & real cargo manifest
    var hasFleetPresent: Boolean = false,
    var actualCargoSummary: String? = null,
) {
    val canLand: Boolean
        get() = owner != LocationOwner.FLOOD_HELD || floodNests == 0
}

data class SpaceActor(
    val id: Int,
    val kind: SpaceActorKind,
    val faction: Faction,
    val label: String,
    var x: Float,
    var y: Float,
    val originId: String,
    val targetId: String,
    var progress: Float = 0f, // 0..1 travel along wrapped path
    val spriteId: UnitSpriteId? = null,
    val strikePower: Int = 1,
    var cargoSummary: String? = null,
    var selected: Boolean = false,
    // Real Space Combat stats [PLACEHOLDER]
    var hp: Float = 160f,
    var maxHp: Float = 160f,
    val damage: Float = 22f,
    val attackRange: Float = 165f,
    val fireInterval: Float = 0.85f,
    var attackCooldown: Float = 0f,
    var angleDeg: Float = 0f,
    var alive: Boolean = true,
    // Unified RTS Space controls (free wrapped movement + orders + groups)
    var orderType: SpaceOrderType = SpaceOrderType.IDLE,
    var targetX: Float = x,
    var targetY: Float = y,
    var targetActorId: Int? = null,
    var targetLocationId: String? = null,
    var patrolAnchorX: Float = x,
    var patrolAnchorY: Float = y,
    var patrolForward: Boolean = true,
    var escortTargetId: Int? = null,
    var controlGroup: Int? = null,
    val speed: Float = 88f,
    val radius: Float = 24f,
    val isPersistentShip: Boolean = false,
    // Bug 41: hostile Flood actors start hidden until detected by relay/fleet vision/scouting Ring
    var detectedByPlayer: Boolean = (faction != Faction.FLOOD),
    // Bug 44: real surface units carried into orbit by a Pelican/transport
    var cargoUnits: List<SimEntity> = emptyList(),
    // Build 1.0.23: marks a real persistent transport dispatched as a paid convoy to deliver cargoUnits on arrival
    var isConvoyDelivery: Boolean = false,
)

data class SpaceTracerEffect(
    val x1: Float,
    val y1: Float,
    val x2: Float,
    val y2: Float,
    val colorHex: Long,
    var ttl: Float,
    val maxTtl: Float,
)

data class SpaceBurstEffect(
    val x: Float,
    val y: Float,
    val radius: Float,
    val colorHex: Long,
    var ttl: Float,
    val maxTtl: Float,
)

data class SpaceAlert(
    val id: Int,
    val locationId: String,
    val message: String,
    val isFlood: Boolean,
)

data class RandomCargoLoad(
    val marines: Int,
    val civilians: Int,
    val supply: Int,
    val powerKit: Int,
    val credits: Int,
    val buildings: List<String>,
) {
    fun summary(): String =
        "M:$marines · C:$civilians · Sup:$supply · Pwr:$powerKit · ${buildings.joinToString("/")} [PH]"
}

data class SpaceSimSnapshot(
    val worldWidth: Float,
    val worldHeight: Float,
    val locations: List<StrategicLocation>,
    val actors: List<SpaceActor>,
    val tracers: List<SpaceTracerEffect>,
    val bursts: List<SpaceBurstEffect>,
    val alerts: List<SpaceAlert>,
    val activeLocationId: String,
    val selectedLocationId: String?,
    val floodStartRingId: String,
    val playerSpaceVehicles: Int,
    val canViewSpace: Boolean, // ALWAYS true (LOCKED rule)
    val canControlSpace: Boolean, // true ONLY when escort/transport/fleet present
    val fleetSpriteIds: List<UnitSpriteId>,
    val fleetCargoPreview: String?,
    val floodHeldCount: Int,
    val unscHeldCount: Int,
    val globalInfestationPercent: Int,
    val infestationThird: InfestationThird,
    val spaceBattleActive: Boolean,
    // Unified selection & control group summaries
    val selectedSpaceCount: Int = 0,
    val selectedSpaceSummary: String? = null,
    val selectedSpaceActorId: Int? = null,
    val selectedSpaceSpriteId: UnitSpriteId? = null,
    val selectedSpaceHpRatio: Float = 0f,
    val group1Count: Int = 0,
    val group2Count: Int = 0,
    val floodDiscovered: Boolean = false,
    val detectedFloodSpaceActors: Int = 0,
    // Bug 44: selected orbital transport cargo info for Land + Unload
    val selectedSpaceCargoCount: Int = 0,
    val selectedSpaceCargoLabels: List<String> = emptyList(),
    val selectedSpaceCanLand: Boolean = false,
    // Bug 41 Build 1.0.15: single source of truth stage label for Space meter
    val effectiveFloodStage: FloodStage = FloodStage.FERAL,
    // Build 1.0.22: real fleet strike cooldown & physical transport landing range block reason
    val fleetStrikeCooldownSec: Float = 0f,
    val selectedSpaceLandBlockedReason: String? = null,
    // Build 1.0.27: multi-ship selection Land & command-validity truth
    val selectedSpaceEligibleTransportCount: Int = 0,
    val selectedSpaceLandCandidateCount: Int = 0,
    val selectedSpaceHasUnlockedShip: Boolean = false,
    val selectedSpaceHasEscort: Boolean = false,
    val selectedSpaceHasLockedConvoy: Boolean = false,
    val hasSpaceHostileTarget: Boolean = false,
    val hasOtherFriendlyShipToEscort: Boolean = false,
)

object SpaceCatalog {
    const val SPACE_WIDTH = 1800f
    const val SPACE_HEIGHT = 1080f

    const val ID_FROZEN = "planet_frozen"
    const val ID_DESERT = "planet_desert"
    const val ID_JUNGLE = "planet_jungle"
    const val ID_RING = "halo_ring"

    /**
     * LOCKED Space layout (WRAPPED Space ONLY):
     * ONLY 4 destinations spread far apart diagonally (>= 611u wrapped distance between every pair,
     * zero clustering, zero edge cutoff). Ring starts NOT consumed (< 100%).
     */
    fun generate4Destinations(activeSectorId: String = ID_JUNGLE): Pair<List<StrategicLocation>, String> {
        val locations = listOf(
            StrategicLocation(
                id = ID_FROZEN,
                name = "Frozen Planet",
                biome = LocationBiome.FROZEN,
                x = 280f,
                y = 260f,
                owner = LocationOwner.PASSIVE,
                infestationPercent = 0,
                passiveCivilians = 14,
                orbitalDefenseHp = 0f,
                orbitalDefenseMaxHp = 320f,
                maxBaseLabel = "Max Base + Reactor Bonus [PH]",
                tradeoffNote = "+Power output · Slow cold-start economy",
            ),
            StrategicLocation(
                id = ID_DESERT,
                name = "Desert Planet",
                biome = LocationBiome.DESERT,
                x = 1500f,
                y = 780f,
                owner = LocationOwner.PASSIVE,
                infestationPercent = 0,
                passiveCivilians = 16,
                orbitalDefenseHp = 0f,
                orbitalDefenseMaxHp = 320f,
                maxBaseLabel = "Max Base + Mine Bonus [PH]",
                tradeoffNote = "+Supply yield · Exposed open approaches",
            ),
            StrategicLocation(
                id = activeSectorId,
                name = "Jungle Planet",
                biome = LocationBiome.JUNGLE,
                x = 600f,
                y = 820f,
                owner = LocationOwner.UNSC,
                infestationPercent = 0,
                passiveCivilians = 16,
                floodBodies = 0,
                floodNests = 0,
                hasPlayerBase = true,
                hasAlert = false,
                alertText = null,
                isStartingSector = true,
                orbitalDefenseHp = 260f,
                orbitalDefenseMaxHp = 320f,
                maxBaseLabel = "Max Base + Colony Hub [PH]",
                tradeoffNote = "Rich colony salvage · Dense jungle canopy",
                floodDiscovered = true,
            ),
            // Ring starts hidden/growing with Flood (NOT consumed, NOT pre-alerted until scouted/detected!)
            StrategicLocation(
                id = ID_RING,
                name = "The Feeding Ring",
                biome = LocationBiome.RING,
                x = 1180f,
                y = 220f,
                owner = LocationOwner.PASSIVE,
                infestationPercent = 0,
                passiveCivilians = 8,
                floodBodies = 0,
                floodNests = 0,
                orbitalDefenseHp = 0f,
                orbitalDefenseMaxHp = 320f,
                hasAlert = false,
                alertText = null,
                maxBaseLabel = "Max Base + Orbital Dock [PH]",
                tradeoffNote = "High strategic reach · Unscanned sector [PH]",
                floodDiscovered = false,
                isRingHiddenSource = true,
                ringFloodMass = 0,
            ),
        )
        return locations to ID_RING
    }
}
