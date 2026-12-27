package com.example.game.sprites

enum class SpriteFaction(val label: String) {
    UNSC("Colonial Defense Force"),
    PASSIVE("Passive"),
    FLOOD("The Paratelevore"),
}

enum class SpriteCategory(val label: String) {
    UNSC_SPACE("CDF Space"),
    UNSC_AIR("CDF Air"),
    UNSC_GROUND("CDF Ground"),
    UNSC_INFANTRY("CDF Infantry"),
    PASSIVE_WORKER("Passive Workers"),
    PASSIVE_GROUND_AIR("Passive Ground/Air"),
    PASSIVE_SPACE("Passive Space"),
    PASSIVE_BUILDING("Passive Buildings"),
    FLOOD_FORM("Paratelevore Biomass"),
    UNSC_BASE("CDF Base [2A]"),
}

/**
 * Approved sprite orientation: pointing UP (nose/bow/front toward -Y).
 * Rectangular dimensions are width x height where height >= width (length x width).
 */
enum class UnitSpriteId(
    val displayName: String,
    val widthPx: Int,
    val heightPx: Int,
    val faction: SpriteFaction,
    val category: SpriteCategory,
    val silhouetteNote: String,
    val slice1Playable: Boolean = false,
) {
    // --- CDF SPACE (6) ---
    PHOENIX(
        "Colony Support Ship",
        80, 160,
        SpriteFaction.UNSC, SpriteCategory.UNSC_SPACE,
        "Long colony carrier, bulky twin side pods",
    ),
    PARIS(
        "Escort Frigate",
        48, 96,
        SpriteFaction.UNSC, SpriteCategory.UNSC_SPACE,
        "Narrow frigate, forked bow, rear engine block",
    ),
    HALBERD(
        "Hunter Destroyer",
        48, 96,
        SpriteFaction.UNSC, SpriteCategory.UNSC_SPACE,
        "Sleek angular destroyer, sharp pointed bow",
    ),
    MARATHON(
        "Heavy Cruiser",
        80, 160,
        SpriteFaction.UNSC, SpriteCategory.UNSC_SPACE,
        "Bulky layered heavy cruiser hull",
    ),
    EPOCH(
        "Carrier",
        80, 160,
        SpriteFaction.UNSC, SpriteCategory.UNSC_SPACE,
        "Wide flat carrier deck, hangar sides",
    ),
    SAHARA(
        "Stealth Frigate",
        48, 96,
        SpriteFaction.UNSC, SpriteCategory.UNSC_SPACE,
        "Black stealth wedge, minimal lights",
    ),

    // --- CDF AIR (4) ---
    PELICAN(
        "Dropship",
        40, 56,
        SpriteFaction.UNSC, SpriteCategory.UNSC_AIR,
        "Twin side nacelles, chin cockpit, rear ramp",
    ),
    HORNET(
        "Attack VTOL",
        40, 56,
        SpriteFaction.UNSC, SpriteCategory.UNSC_AIR,
        "Small VTOL, twin side rotors, open cockpit",
    ),
    FALCON(
        "Transport VTOL",
        40, 56,
        SpriteFaction.UNSC, SpriteCategory.UNSC_AIR,
        "Tandem-rotor craft, side gunner doors",
    ),
    VULTURE(
        "Heavy Gunship",
        40, 56,
        SpriteFaction.UNSC, SpriteCategory.UNSC_AIR,
        "Heavy gunship, 4 engine pods, missile racks",
    ),

    // --- CDF GROUND (4) ---
    WARTHOG(
        "Gun Buggy",
        32, 48,
        SpriteFaction.UNSC, SpriteCategory.UNSC_GROUND,
        "Open 4-wheel scout vehicle, rear chain turret",
    ),
    SCORPION(
        "Battle Tank",
        32, 48,
        SpriteFaction.UNSC, SpriteCategory.UNSC_GROUND,
        "4 separate track pods, long cannon, low hull",
    ),
    WOLVERINE(
        "AA Vehicle",
        32, 48,
        SpriteFaction.UNSC, SpriteCategory.UNSC_GROUND,
        "Armored hull, twin angled missile pods",
    ),
    COBRA(
        "Rail Tank",
        32, 48,
        SpriteFaction.UNSC, SpriteCategory.UNSC_GROUND,
        "Long railgun vehicle, deployed stabilizers",
    ),

    // --- CDF INFANTRY (5) ---
    MARINE_SQUAD(
        "Rifle Squad",
        32, 32,
        SpriteFaction.UNSC, SpriteCategory.UNSC_INFANTRY,
        "4 olive soldiers, helmets, assault rifles",
        slice1Playable = true,
    ),
    HELLBRINGER_SQUAD(
        "Flame Squad",
        32, 32,
        SpriteFaction.UNSC, SpriteCategory.UNSC_INFANTRY,
        "Bulky flame gear, orange fuel tanks",
    ),
    ODST_SQUAD(
        "Drop Troopers",
        32, 32,
        SpriteFaction.UNSC, SpriteCategory.UNSC_INFANTRY,
        "Black drop armor, full visor, suppressed",
    ),
    SPARTAN_II(
        "Armored Trooper",
        32, 32,
        SpriteFaction.UNSC, SpriteCategory.UNSC_INFANTRY,
        "Heavy powered olive armor, gold visor",
    ),
    CYCLOPS(
        "Combat Exosuit",
        32, 32,
        SpriteFaction.UNSC, SpriteCategory.UNSC_INFANTRY,
        "Exosuit frame, exposed pilot, heavy arms",
    ),

    // --- PASSIVE WORKERS (5) ---
    CIV_WORKER(
        "Worker",
        16, 16,
        SpriteFaction.PASSIVE, SpriteCategory.PASSIVE_WORKER,
        "Work clothes, hard hat, tool",
        slice1Playable = true,
    ),
    CIV_MEDIC(
        "Medic",
        16, 16,
        SpriteFaction.PASSIVE, SpriteCategory.PASSIVE_WORKER,
        "White suit, red cross",
        slice1Playable = true,
    ),
    CIV_ENGINEER(
        "Engineer",
        16, 16,
        SpriteFaction.PASSIVE, SpriteCategory.PASSIVE_WORKER,
        "Orange vest, wrench pack",
        slice1Playable = true,
    ),
    CIV_MILITIA(
        "Militia",
        16, 16,
        SpriteFaction.PASSIVE, SpriteCategory.PASSIVE_WORKER,
        "Light armor vest, carbine",
        slice1Playable = true,
    ),
    CIV_SCIENTIST(
        "Scientist",
        16, 16,
        SpriteFaction.PASSIVE, SpriteCategory.PASSIVE_WORKER,
        "White lab coat, datapad",
        slice1Playable = true,
    ),

    // --- PASSIVE GROUND & AIR (8) ---
    CIV_SUPPLY_TRUCK(
        "Supply Truck",
        32, 48,
        SpriteFaction.PASSIVE, SpriteCategory.PASSIVE_GROUND_AIR,
        "Blue cab, tan ribbed cargo bed",
        slice1Playable = true,
    ),
    CIV_COLONY_HAULER(
        "Colony Hauler",
        32, 48,
        SpriteFaction.PASSIVE, SpriteCategory.PASSIVE_GROUND_AIR,
        "Wide industrial container flatbed",
        slice1Playable = true,
    ),
    CIV_AMBULANCE(
        "Ambulance",
        32, 48,
        SpriteFaction.PASSIVE, SpriteCategory.PASSIVE_GROUND_AIR,
        "White van, red cross roof",
        slice1Playable = true,
    ),
    CIV_ENG_VEHICLE(
        "Eng. Vehicle",
        32, 48,
        SpriteFaction.PASSIVE, SpriteCategory.PASSIVE_GROUND_AIR,
        "Orange-tan rig, front blade & crane",
        slice1Playable = true,
    ),
    CIV_MEDEVAC_PELICAN(
        "Medevac Dropship",
        40, 56,
        SpriteFaction.PASSIVE, SpriteCategory.PASSIVE_GROUND_AIR,
        "White/blue twin-nacelle red cross",
    ),
    CIV_VTOL(
        "Civilian VTOL",
        40, 56,
        SpriteFaction.PASSIVE, SpriteCategory.PASSIVE_GROUND_AIR,
        "Light tan/blue twin-duct hopper",
    ),
    CIV_ALBATROSS(
        "Heavy Lifter",
        40, 56,
        SpriteFaction.PASSIVE, SpriteCategory.PASSIVE_GROUND_AIR,
        "Wide 4-pod bulky dropship",
    ),
    CIV_CARGO_LIFTER(
        "Cargo Lifter",
        40, 56,
        SpriteFaction.PASSIVE, SpriteCategory.PASSIVE_GROUND_AIR,
        "Open quad-lift frame, slung crate",
    ),

    // --- PASSIVE SPACE (6) ---
    CIV_COLONY_TRANSPORT(
        "Colony Transport",
        80, 160,
        SpriteFaction.PASSIVE, SpriteCategory.PASSIVE_SPACE,
        "Segmented cylinder habitat pods",
    ),
    CIV_FREIGHTER(
        "Civilian Freighter",
        80, 160,
        SpriteFaction.PASSIVE, SpriteCategory.PASSIVE_SPACE,
        "Central spine, colorful cargo bays",
    ),
    CIV_MINING_HAULER(
        "Mining Hauler",
        48, 96,
        SpriteFaction.PASSIVE, SpriteCategory.PASSIVE_SPACE,
        "Ore hopper bays, industrial rig",
    ),
    CIV_MEDICAL_SHIP(
        "Medical Ship",
        80, 160,
        SpriteFaction.PASSIVE, SpriteCategory.PASSIVE_SPACE,
        "White rounded cross-wing hospital",
    ),
    CIV_FUEL_TANKER(
        "Fuel Tanker",
        48, 96,
        SpriteFaction.PASSIVE, SpriteCategory.PASSIVE_SPACE,
        "6 spherical tank pods in frame",
    ),
    CIV_SURVEY_SHIP(
        "Survey Ship",
        48, 96,
        SpriteFaction.PASSIVE, SpriteCategory.PASSIVE_SPACE,
        "Forked sensor dish bow, blue/white",
    ),

    // --- PASSIVE BUILDINGS (8) ---
    BLDG_HOME(
        "Homes",
        64, 64,
        SpriteFaction.PASSIVE, SpriteCategory.PASSIVE_BUILDING,
        "Modular blue/tan hab domes",
        slice1Playable = true,
    ),
    BLDG_FARM(
        "Farm",
        64, 64,
        SpriteFaction.PASSIVE, SpriteCategory.PASSIVE_BUILDING,
        "Hydroponic green crop bays",
        slice1Playable = true,
    ),
    BLDG_WAREHOUSE(
        "Warehouse",
        64, 64,
        SpriteFaction.PASSIVE, SpriteCategory.PASSIVE_BUILDING,
        "Ribbed corrugated bay & ramp",
        slice1Playable = true,
    ),
    BLDG_DEPOT(
        "Depot",
        64, 64,
        SpriteFaction.PASSIVE, SpriteCategory.PASSIVE_BUILDING,
        "Crate yard, barrels, cargo pad",
        slice1Playable = true,
    ),
    BLDG_CLINIC(
        "Clinic",
        64, 64,
        SpriteFaction.PASSIVE, SpriteCategory.PASSIVE_BUILDING,
        "Cross-shaped roof, red cross",
        slice1Playable = true,
    ),
    BLDG_HANGAR(
        "Hangar",
        64, 64,
        SpriteFaction.PASSIVE, SpriteCategory.PASSIVE_BUILDING,
        "Curved bay roof, open apron",
        slice1Playable = true,
    ),
    BLDG_DOCK(
        "Dock",
        64, 64,
        SpriteFaction.PASSIVE, SpriteCategory.PASSIVE_BUILDING,
        "Landing pier, cranes, guide stripes",
        slice1Playable = true,
    ),
    BLDG_POWER_PLANT(
        "Reactor",
        64, 64,
        SpriteFaction.PASSIVE, SpriteCategory.PASSIVE_BUILDING,
        "Dual cooling stacks, blue coils",
        slice1Playable = true,
    ),

    // --- HUNGER BIOMASS (8) ---
    FLOOD_INFECTION(
        "Parasite Pod",
        16, 16,
        SpriteFaction.FLOOD, SpriteCategory.FLOOD_FORM,
        "Spore sac, tentacles, glowing core",
        slice1Playable = true,
    ),
    FLOOD_COMBAT(
        "Infected Host",
        32, 32,
        SpriteFaction.FLOOD, SpriteCategory.FLOOD_FORM,
        "Twisted host, elongated claw arm",
        slice1Playable = true,
    ),
    FLOOD_CARRIER(
        "Spore Carrier",
        32, 32,
        SpriteFaction.FLOOD, SpriteCategory.FLOOD_FORM,
        "Swollen spore sac, small legs",
        slice1Playable = true,
    ),
    FLOOD_PURE_STALKER(
        "Evolved Stalker",
        32, 32,
        SpriteFaction.FLOOD, SpriteCategory.FLOOD_FORM,
        "Quadruped spiky serrated form",
    ),
    FLOOD_PURE_TANK(
        "Evolved Tank",
        40, 48,
        SpriteFaction.FLOOD, SpriteCategory.FLOOD_FORM,
        "Huge hulking armored biomass brute",
    ),
    FLOOD_PURE_RANGED(
        "Evolved Ranged",
        32, 40,
        SpriteFaction.FLOOD, SpriteCategory.FLOOD_FORM,
        "Rooted base, spine-launching maw",
    ),
    FLOOD_JUGGERNAUT(
        "Siege Form",
        64, 64,
        SpriteFaction.FLOOD, SpriteCategory.FLOOD_FORM,
        "Massive merged command monstrosity",
    ),
    FLOOD_NEST(
        "Biomass Nest",
        96, 96,
        SpriteFaction.FLOOD, SpriteCategory.FLOOD_FORM,
        "Pulsing flesh mound, tendrils, vents",
        slice1Playable = true,
    ),

    // --- UNSC BUILDABLE BASE STRUCTURES (9) ---
    BASE_HQ(
        "HQ",
        80, 80,
        SpriteFaction.UNSC, SpriteCategory.UNSC_BASE,
        "Command octagon, radar, muster ramp",
        slice1Playable = true,
    ),
    BASE_HABITAT(
        "Habitat",
        64, 64,
        SpriteFaction.UNSC, SpriteCategory.UNSC_BASE,
        "Armored twin hab pods (+Civ cap)",
        slice1Playable = true,
    ),
    BASE_MINE(
        "Mine",
        64, 64,
        SpriteFaction.UNSC, SpriteCategory.UNSC_BASE,
        "Extractor bore pit & ore belt",
        slice1Playable = true,
    ),
    BASE_REACTOR(
        "Reactor",
        64, 64,
        SpriteFaction.UNSC, SpriteCategory.UNSC_BASE,
        "Fusion core ring & cooling fins",
        slice1Playable = true,
    ),
    BASE_BARRACKS(
        "Barracks",
        64, 64,
        SpriteFaction.UNSC, SpriteCategory.UNSC_BASE,
        "Ribbed bunker & muster pad",
        slice1Playable = true,
    ),
    BASE_VEHICLE_FACTORY(
        "Vehicle Factory",
        64, 64,
        SpriteFaction.UNSC, SpriteCategory.UNSC_BASE,
        "Double gantry bay & tread ramp",
        slice1Playable = true,
    ),
    BASE_AIRPAD(
        "Airpad",
        64, 64,
        SpriteFaction.UNSC, SpriteCategory.UNSC_BASE,
        "Helipad H circle & beacons",
        slice1Playable = true,
    ),
    BASE_TURRET(
        "Turret",
        32, 32,
        SpriteFaction.UNSC, SpriteCategory.UNSC_BASE,
        "Twin-barrel defense emplacement",
        slice1Playable = true,
    ),
    BASE_WALL(
        "Wall",
        32, 32,
        SpriteFaction.UNSC, SpriteCategory.UNSC_BASE,
        "Interlocking armored barricade",
        slice1Playable = true,
    ),
    ;

    val canBeInfestedOverlay: Boolean
        get() = category == SpriteCategory.PASSIVE_BUILDING ||
            category == SpriteCategory.PASSIVE_GROUND_AIR ||
            category == SpriteCategory.PASSIVE_SPACE
}

object SpritePalettes {
    const val TRANSPARENT = 0x00000000
    const val OUTLINE = 0xFF101311.toInt()
    const val OUTLINE_SOFT = 0xFF1E231F.toInt()

    // UNSC olive / gray / white military palette
    const val UNSC_OLIVE_DARK = 0xFF3E4D2F.toInt()
    const val UNSC_OLIVE = 0xFF5D7044.toInt()
    const val UNSC_OLIVE_LIGHT = 0xFF839962.toInt()
    const val UNSC_GRAY_DARK = 0xFF42494B.toInt()
    const val UNSC_GRAY = 0xFF6B7477.toInt()
    const val UNSC_GRAY_LIGHT = 0xFF9EA8AB.toInt()
    const val UNSC_WHITE = 0xFFD9DFDC.toInt()
    const val UNSC_BLACK_DARK = 0xFF1C2022.toInt()
    const val UNSC_BLACK = 0xFF2D3336.toInt()
    const val UNSC_BLACK_EDGE = 0xFF4A5357.toInt()
    const val UNSC_GOLD = 0xFFF0B93A.toInt()
    const val UNSC_VISOR_BLUE = 0xFF70C4EA.toInt()
    const val UNSC_ENGINE = 0xFF62C8FF.toInt()
    const val UNSC_ENGINE_HOT = 0xFFC5F0FF.toInt()
    const val UNSC_FLAME = 0xFFF28A2E.toInt()
    const val UNSC_WARN_AMBER = 0xFFD9A638.toInt()
    const val UNSC_TRACK = 0xFF2A2E2C.toInt()
    const val UNSC_TRACK_LIGHT = 0xFF4B524E.toInt()
    const val UNSC_SKIN = 0xFFD4A784.toInt()

    // Passive tan / blue / civilian palette
    const val CIV_BLUE_DARK = 0xFF2E5C7A.toInt()
    const val CIV_BLUE = 0xFF4A86AB.toInt()
    const val CIV_BLUE_LIGHT = 0xFF82B8D9.toInt()
    const val CIV_TAN_DARK = 0xFF8F744B.toInt()
    const val CIV_TAN = 0xFFC2A370.toInt()
    const val CIV_TAN_LIGHT = 0xFFDFC89F.toInt()
    const val CIV_WHITE = 0xFFE8ECEA.toInt()
    const val CIV_WHITE_SHADE = 0xFFBAC4C2.toInt()
    const val CIV_ORANGE = 0xFFE67E22.toInt()
    const val CIV_ORANGE_DARK = 0xFFA85210.toInt()
    const val CIV_RED = 0xFFD93E36.toInt()
    const val CIV_GLASS = 0xFF6EC6E8.toInt()
    const val CIV_CROP_DARK = 0xFF3E6E35.toInt()
    const val CIV_CROP = 0xFF6AA64A.toInt()
    const val CIV_CROP_LIGHT = 0xFF91C965.toInt()
    const val CIV_CONCRETE_DARK = 0xFF5D615B.toInt()
    const val CIV_CONCRETE = 0xFF7D827A.toInt()
    const val CIV_CONCRETE_LIGHT = 0xFF9DA39A.toInt()
    const val CIV_RUST = 0xFF8A543B.toInt()
    const val CIV_COIL = 0xFF5AD7FF.toInt()

    // Flood flesh / brown / toxic-green biomass palette
    const val FLOOD_DARK = 0xFF3A2218.toInt()
    const val FLOOD_BROWN = 0xFF5E3929.toInt()
    const val FLOOD_FLESH_DARK = 0xFF8B4F3A.toInt()
    const val FLOOD_FLESH = 0xFFBC7458.toInt()
    const val FLOOD_FLESH_LIGHT = 0xFFDCA184.toInt()
    const val FLOOD_BONE = 0xFFD9CCA8.toInt()
    const val FLOOD_TOXIC_DARK = 0xFF3B6B1E.toInt()
    const val FLOOD_TOXIC = 0xFF6FD635.toInt()
    const val FLOOD_TOXIC_BRIGHT = 0xFFBDFC6B.toInt()
}
