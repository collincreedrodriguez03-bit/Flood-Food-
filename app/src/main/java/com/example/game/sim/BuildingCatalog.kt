package com.example.game.sim

import com.example.game.sprites.UnitSpriteId

/**
 * PLACEHOLDER building catalog for UNSC base building & logistics.
 */
enum class BuildingType(
    val displayName: String,
    val spriteId: UnitSpriteId,
    val supplyCost: Int,
    val creditCost: Int,
    val powerDelta: Int, // positive = generates when staffed, negative = consumes
    val maxStaff: Int,
    val maxHp: Float,
    val radius: Float,
    val gridFootprint: Float, // clearance radius for valid placement
    val description: String,
) {
    HQ(
        displayName = "HQ",
        spriteId = UnitSpriteId.BASE_HQ,
        supplyCost = 140,
        creditCost = 80,
        powerDelta = 15,
        maxStaff = 2,
        maxHp = 520f,
        radius = 38f,
        gridFootprint = 44f,
        description = "Base anchor · Recruits Civs",
    ),
    HABITAT(
        displayName = "Habitat",
        spriteId = UnitSpriteId.BASE_HABITAT,
        supplyCost = 35,
        creditCost = 0,
        powerDelta = -4,
        maxStaff = 0,
        maxHp = 240f,
        radius = 30f,
        gridFootprint = 34f,
        description = "Galaxy Civ cap +7/+7/+6/+6/+5/+5/+4+",
    ),
    MINE(
        displayName = "Mine",
        spriteId = UnitSpriteId.BASE_MINE,
        supplyCost = 40,
        creditCost = 0,
        powerDelta = -6,
        maxStaff = 2,
        maxHp = 260f,
        radius = 30f,
        gridFootprint = 34f,
        description = "Staff -> Supply + Credits [PH/PROPOSED]",
    ),
    REACTOR(
        displayName = "Reactor",
        spriteId = UnitSpriteId.BASE_REACTOR,
        supplyCost = 50,
        creditCost = 0,
        powerDelta = 30,
        maxStaff = 1,
        maxHp = 260f,
        radius = 30f,
        gridFootprint = 34f,
        description = "Staff -> +30 Power Cap",
    ),
    BARRACKS(
        displayName = "Barracks",
        spriteId = UnitSpriteId.BASE_BARRACKS,
        supplyCost = 60,
        creditCost = 0,
        powerDelta = -8,
        maxStaff = 1,
        maxHp = 320f,
        radius = 32f,
        gridFootprint = 36f,
        description = "Trains Infantry (5)",
    ),
    VEHICLE_FACTORY(
        displayName = "Veh. Factory",
        spriteId = UnitSpriteId.BASE_VEHICLE_FACTORY,
        supplyCost = 90,
        creditCost = 0,
        powerDelta = -12,
        maxStaff = 1,
        maxHp = 360f,
        radius = 34f,
        gridFootprint = 38f,
        description = "Builds Ground (4)",
    ),
    AIRPAD(
        displayName = "Airpad",
        spriteId = UnitSpriteId.BASE_AIRPAD,
        supplyCost = 110,
        creditCost = 0,
        powerDelta = -14,
        maxStaff = 1,
        maxHp = 340f,
        radius = 34f,
        gridFootprint = 38f,
        description = "Builds Air (4) · No Capital Ships",
    ),
    TURRET(
        displayName = "Turret",
        spriteId = UnitSpriteId.BASE_TURRET,
        supplyCost = 35,
        creditCost = 0,
        powerDelta = -5,
        maxStaff = 0,
        maxHp = 220f,
        radius = 18f,
        gridFootprint = 22f,
        description = "Defense gun vs Hunger",
    ),
    WALL(
        displayName = "Wall",
        spriteId = UnitSpriteId.BASE_WALL,
        supplyCost = 12,
        creditCost = 0,
        powerDelta = 0,
        maxStaff = 0,
        maxHp = 340f,
        radius = 16f,
        gridFootprint = 18f,
        description = "Blocks Hunger advance",
    ),
}

/**
 * PLACEHOLDER unit stats for all producible UNSC units, ships, and workers.
 */
data class ProducibleUnitSpec(
    val spriteId: UnitSpriteId,
    val label: String,
    val producer: BuildingType,
    val supplyCost: Int,
    val creditCost: Int,
    val buildTimeSec: Float,
    val maxHp: Float,
    val speed: Float,
    val range: Float,
    val damage: Float,
    val fireInterval: Float,
    val radius: Float,
    val isAir: Boolean = false,
    val isSpace: Boolean = false,
    val isCivilian: Boolean = false,
    val maxAllowed: Int? = null, // PLACEHOLDER anti-spam unit cap (alive + queued)
    val labelTag: String? = null, // e.g. "PH/PROPOSED"
)

object UnitCatalog {
    val CIV_WORKER = ProducibleUnitSpec(
        UnitSpriteId.CIV_WORKER, "Civilian", BuildingType.HQ,
        supplyCost = 22, creditCost = 0, buildTimeSec = 6.5f,
        maxHp = 45f, speed = 82f, range = 0f, damage = 0f, fireInterval = 1f, radius = 14f,
        isCivilian = true,
        labelTag = "PH/PROPOSED",
    )

    val BARRACKS_UNITS = listOf(
        ProducibleUnitSpec(
            UnitSpriteId.MARINE_SQUAD, "Rifle Squad", BuildingType.BARRACKS,
            supplyCost = 36, creditCost = 0, buildTimeSec = 7.5f,
            maxHp = 135f, speed = 92f, range = 175f, damage = 20f, fireInterval = 0.5f, radius = 18f,
        ),
        ProducibleUnitSpec(
            UnitSpriteId.HELLBRINGER_SQUAD, "Flame Squad", BuildingType.BARRACKS,
            supplyCost = 52, creditCost = 14, buildTimeSec = 9.0f,
            maxHp = 145f, speed = 84f, range = 120f, damage = 32f, fireInterval = 0.45f, radius = 18f,
        ),
        ProducibleUnitSpec(
            UnitSpriteId.ODST_SQUAD, "Drop Troopers", BuildingType.BARRACKS,
            supplyCost = 68, creditCost = 24, buildTimeSec = 10.5f,
            maxHp = 170f, speed = 102f, range = 195f, damage = 28f, fireInterval = 0.42f, radius = 18f,
        ),
        ProducibleUnitSpec(
            UnitSpriteId.SPARTAN_II, "Armored Trooper", BuildingType.BARRACKS,
            supplyCost = 210, creditCost = 130, buildTimeSec = 22.0f,
            maxHp = 340f, speed = 108f, range = 205f, damage = 44f, fireInterval = 0.46f, radius = 19f,
            maxAllowed = 2,
            labelTag = "PH CAP 2",
        ),
        ProducibleUnitSpec(
            UnitSpriteId.CYCLOPS, "Combat Exosuit", BuildingType.BARRACKS,
            supplyCost = 155, creditCost = 88, buildTimeSec = 16.0f,
            maxHp = 290f, speed = 78f, range = 135f, damage = 46f, fireInterval = 0.72f, radius = 20f,
            maxAllowed = 4,
            labelTag = "PH CAP 4",
        ),
    )

    val VEHICLE_UNITS = listOf(
        ProducibleUnitSpec(
            UnitSpriteId.WARTHOG, "Gun Buggy", BuildingType.VEHICLE_FACTORY,
            supplyCost = 58, creditCost = 0, buildTimeSec = 9.5f,
            maxHp = 190f, speed = 148f, range = 185f, damage = 18f, fireInterval = 0.30f, radius = 22f,
        ),
        ProducibleUnitSpec(
            UnitSpriteId.SCORPION, "Battle Tank", BuildingType.VEHICLE_FACTORY,
            supplyCost = 125, creditCost = 55, buildTimeSec = 16.5f,
            maxHp = 410f, speed = 76f, range = 275f, damage = 76f, fireInterval = 1.25f, radius = 26f,
        ),
        ProducibleUnitSpec(
            UnitSpriteId.WOLVERINE, "AA Vehicle", BuildingType.VEHICLE_FACTORY,
            supplyCost = 92, creditCost = 36, buildTimeSec = 12.0f,
            maxHp = 240f, speed = 104f, range = 240f, damage = 32f, fireInterval = 0.55f, radius = 24f,
        ),
        ProducibleUnitSpec(
            UnitSpriteId.COBRA, "Rail Tank", BuildingType.VEHICLE_FACTORY,
            supplyCost = 115, creditCost = 48, buildTimeSec = 14.0f,
            maxHp = 260f, speed = 82f, range = 320f, damage = 84f, fireInterval = 1.35f, radius = 25f,
        ),
    )

    val AIR_UNITS = listOf(
        ProducibleUnitSpec(
            UnitSpriteId.HORNET, "Attack VTOL", BuildingType.AIRPAD,
            supplyCost = 85, creditCost = 0, buildTimeSec = 11.5f,
            maxHp = 180f, speed = 156f, range = 210f, damage = 24f, fireInterval = 0.40f, radius = 24f, isAir = true,
        ),
        ProducibleUnitSpec(
            UnitSpriteId.FALCON, "Transport VTOL", BuildingType.AIRPAD,
            supplyCost = 74, creditCost = 24, buildTimeSec = 10.0f,
            maxHp = 210f, speed = 142f, range = 195f, damage = 20f, fireInterval = 0.35f, radius = 25f, isAir = true,
        ),
        ProducibleUnitSpec(
            UnitSpriteId.PELICAN, "Dropship", BuildingType.AIRPAD,
            supplyCost = 105, creditCost = 42, buildTimeSec = 13.5f,
            maxHp = 310f, speed = 132f, range = 190f, damage = 30f, fireInterval = 0.50f, radius = 26f, isAir = true,
        ),
        ProducibleUnitSpec(
            UnitSpriteId.VULTURE, "Heavy Gunship", BuildingType.AIRPAD,
            supplyCost = 250, creditCost = 160, buildTimeSec = 24.0f,
            maxHp = 440f, speed = 108f, range = 265f, damage = 64f, fireInterval = 0.65f, radius = 28f, isAir = true,
            maxAllowed = 2,
            labelTag = "PH CAP 2",
        ),
    )

    // All 6 Colonial Defense Force Space ships — locked behind Orbital Dock placeholder/chain (NOT buildable at Airpad!)
    val SPACE_UNITS = listOf(
        ProducibleUnitSpec(
            UnitSpriteId.PARIS, "Escort Frigate", BuildingType.AIRPAD,
            supplyCost = 165, creditCost = 95, buildTimeSec = 18.5f,
            maxHp = 600f, speed = 90f, range = 0f, damage = 65f, fireInterval = 2f, radius = 32f,
            isSpace = true, labelTag = "ORBITAL DOCK [PH]",
        ),
        ProducibleUnitSpec(
            UnitSpriteId.HALBERD, "Hunter Destroyer", BuildingType.AIRPAD,
            supplyCost = 185, creditCost = 110, buildTimeSec = 20.5f,
            maxHp = 650f, speed = 95f, range = 0f, damage = 75f, fireInterval = 2f, radius = 32f,
            isSpace = true, labelTag = "ORBITAL DOCK [PH]",
        ),
        ProducibleUnitSpec(
            UnitSpriteId.SAHARA, "Stealth Frigate", BuildingType.AIRPAD,
            supplyCost = 140, creditCost = 82, buildTimeSec = 16.0f,
            maxHp = 420f, speed = 115f, range = 0f, damage = 45f, fireInterval = 2f, radius = 28f,
            isSpace = true, labelTag = "ORBITAL DOCK [PH]",
        ),
        ProducibleUnitSpec(
            UnitSpriteId.PHOENIX, "Colony Support", BuildingType.AIRPAD,
            supplyCost = 240, creditCost = 135, buildTimeSec = 24.0f,
            maxHp = 900f, speed = 65f, range = 0f, damage = 50f, fireInterval = 2f, radius = 40f,
            isSpace = true, maxAllowed = 2, labelTag = "ORBITAL DOCK [PH]",
        ),
        ProducibleUnitSpec(
            UnitSpriteId.MARATHON, "Heavy Cruiser", BuildingType.AIRPAD,
            supplyCost = 280, creditCost = 165, buildTimeSec = 28.0f,
            maxHp = 1100f, speed = 60f, range = 0f, damage = 110f, fireInterval = 2f, radius = 42f,
            isSpace = true, maxAllowed = 2, labelTag = "ORBITAL DOCK [PH]",
        ),
        ProducibleUnitSpec(
            UnitSpriteId.EPOCH, "Carrier", BuildingType.AIRPAD,
            supplyCost = 310, creditCost = 185, buildTimeSec = 32.0f,
            maxHp = 1200f, speed = 55f, range = 0f, damage = 95f, fireInterval = 2f, radius = 44f,
            isSpace = true, maxAllowed = 1, labelTag = "ORBITAL DOCK [PH]",
        ),
    )

    val ALL_SPECS = listOf(CIV_WORKER) + BARRACKS_UNITS + VEHICLE_UNITS + AIR_UNITS + SPACE_UNITS
    private val BY_SPRITE = ALL_SPECS.associateBy { it.spriteId }

    fun specFor(spriteId: UnitSpriteId): ProducibleUnitSpec? = BY_SPRITE[spriteId]

    fun optionsFor(buildingType: BuildingType?): List<ProducibleUnitSpec> = when (buildingType) {
        BuildingType.HQ -> listOf(CIV_WORKER)
        BuildingType.BARRACKS -> BARRACKS_UNITS
        BuildingType.VEHICLE_FACTORY -> VEHICLE_UNITS
        BuildingType.AIRPAD -> AIR_UNITS // Capital space ships require Orbital Dock placeholder/locked chain
        else -> emptyList()
    }
}
