package com.example.game.sim

import com.example.game.sprites.UnitSpriteId
import kotlin.random.Random

/**
 * BUILD 1.0.5 — LOCKED Space biomes: ONLY Frozen, Desert, Jungle planets + Ring.
 * No ocean or lava. One destination per planet/Ring (4 total, spread out, wrapped space).
 */
enum class LocationBiome(val label: String) {
    FROZEN("Frozen"),
    DESERT("Desert"),
    JUNGLE("Jungle"),
    RING("Ring"),
}

enum class LocationOwner(val label: String) {
    UNSC("UNSC"),
    CONTESTED("Contested"),
    PASSIVE("Neutral"),
    FLOOD_HELD("Flood-Held"),
}

/**
 * Global Infestation % Thirds (HUD + animation/extensions change by third):
 * 0-33: Feral
 * 34-66: Hive / Pods
 * 67-100: Flood Planet / Carriers / Space Spread
 */
enum class InfestationThird(val label: String, val rangeLabel: String, val behaviorNote: String) {
    FERAL("Feral", "0–33%", "Local infestation · Containment window"),
    HIVE_PODS("Hive / Pods", "34–66%", "Active spore pods · Pure Forms unlocked"),
    FLOOD_WORLD("Flood Planet", "67–100%", "Flood carriers & rapid space spread"),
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
    CIVILIAN_CONVOY("Convoy"),
    FLOOD_POD("Spore Pod"),
    FLOOD_CARRIER("Flood Carrier"),
    FLOOD_INFECTED_SHIP("Infected Ship"),
    FLOOD_SPORE("Spore Cloud"),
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
    val cargoSummary: String? = null,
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
)

object SpaceCatalog {
    const val SPACE_WIDTH = 1600f
    const val SPACE_HEIGHT = 960f

    const val ID_FROZEN = "planet_frozen"
    const val ID_DESERT = "planet_desert"
    const val ID_JUNGLE = "planet_jungle"
    const val ID_RING = "halo_ring"

    /**
     * BUILD 1.0.5 LOCKED Space layout:
     * ONLY 4 spread-out destinations: Frozen, Desert, Jungle (start), and Ring.
     * NO ocean/lava. NO 3 locations per planet. Ring starts NOT consumed (< 100%).
     */
    fun generate4Destinations(activeSectorId: String = ID_JUNGLE): Pair<List<StrategicLocation>, String> {
        val locations = listOf(
            StrategicLocation(
                id = ID_FROZEN,
                name = "Frozen Planet",
                biome = LocationBiome.FROZEN,
                x = 290f,
                y = 210f,
                owner = LocationOwner.PASSIVE,
                infestationPercent = 0,
                passiveCivilians = 14,
                orbitalDefenseHp = 180f,
                orbitalDefenseMaxHp = 320f,
                maxBaseLabel = "Max Base + Reactor Bonus [PH]",
                tradeoffNote = "+Power output · Slow cold-start economy",
            ),
            StrategicLocation(
                id = ID_DESERT,
                name = "Desert Planet",
                biome = LocationBiome.DESERT,
                x = 1280f,
                y = 750f,
                owner = LocationOwner.PASSIVE,
                infestationPercent = 0,
                passiveCivilians = 16,
                orbitalDefenseHp = 180f,
                orbitalDefenseMaxHp = 320f,
                maxBaseLabel = "Max Base + Mine Bonus [PH]",
                tradeoffNote = "+Supply yield · Exposed open approaches",
            ),
            StrategicLocation(
                id = activeSectorId,
                name = "Jungle Planet",
                biome = LocationBiome.JUNGLE,
                x = 340f,
                y = 720f,
                owner = LocationOwner.CONTESTED,
                infestationPercent = 0,
                passiveCivilians = 16,
                floodBodies = 11,
                floodNests = 1,
                hasPlayerBase = true,
                hasAlert = true,
                alertText = "Surface Flood Nest active — contain biomass!",
                isStartingSector = true,
                orbitalDefenseHp = 260f,
                orbitalDefenseMaxHp = 320f,
                maxBaseLabel = "Max Base + Colony Hub [PH]",
                tradeoffNote = "Rich colony salvage · Dense spore cover",
            ),
            // Ring starts CONTESTED / NOT consumed (LOCKED Build 1.0.5 rule!)
            StrategicLocation(
                id = ID_RING,
                name = "Ring Installation",
                biome = LocationBiome.RING,
                x = 1230f,
                y = 240f,
                owner = LocationOwner.CONTESTED,
                infestationPercent = 28,
                passiveCivilians = 8,
                floodBodies = 8,
                floodNests = 1,
                orbitalDefenseHp = 140f,
                orbitalDefenseMaxHp = 320f,
                hasAlert = true,
                alertText = "Outbreak spotted — Ring NOT yet consumed!",
                maxBaseLabel = "Max Base + Orbital Dock [PH]",
                tradeoffNote = "High strategic reach · Heavy Flood risk",
            ),
        )
        return locations to ID_RING
    }

    fun rollRandomCargo(rng: Random): RandomCargoLoad = RandomCargoLoad(
        marines = 1 + rng.nextInt(3),
        civilians = 2 + rng.nextInt(4),
        supply = 80 + rng.nextInt(120),
        powerKit = 15 + rng.nextInt(25),
        credits = 40 + rng.nextInt(80),
        buildings = listOf("HQ Kit", "Mine", "Reactor").take(1 + rng.nextInt(3)),
    )
}
