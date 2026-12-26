package com.example.game.sim

import com.example.game.sprites.UnitSpriteId
import org.json.JSONArray
import org.json.JSONObject

/**
 * Build 1.0.16 — Versioned full-state JSON save/load codec (no extra dependencies).
 * Saves active sector, all background sectors, Space layer, fleet cargo, queues, staff,
 * orders, control groups, corruption, Flood Mass/stage, resources, seed, and event logs.
 * Explicitly rejects unsupported schema versions or malformed JSON instead of silently dropping state.
 */
object GameSaveCodec {
    const val SAVE_SCHEMA_VERSION = 4

    data class PersistedSectorData(
        val id: String,
        val entities: List<SimEntity>,
        val corruptionPatches: List<CorruptionPatch>,
        val totalInitialPassives: Int,
        val consumedPassiveAssets: Int,
        val consumedHostCount: Int,
        val floodMass: Int,
        val podLaunchMass: Int,
        val totalMassEarned: Int,
        val floodStage: FloodStage,
        val wavesLaunched: Int,
        val hqPos: Pair<Float, Float>,
        val colonyPos: Pair<Float, Float>,
        val nestPos: Pair<Float, Float>,
        val spacePodInfestationPct: Int = 0,
    )

    data class PersistedGameState(
        val schemaVersion: Int,
        val buildVersion: String,
        val worldSeed: Int,
        val phase: GamePhase,
        val simTimeSec: Float,
        val activeLocationId: String,
        val selectedLocationId: String?,
        val floodStartRingId: String,
        val nextEntityId: Int,
        val nextEventId: Int,
        val nextQueueId: Int,
        val nextSpaceActorId: Int,
        val nextSpaceAlertId: Int,
        val supply: Float,
        val credits: Float,
        val floodMass: Int,
        val podLaunchMass: Int,
        val totalMassEarned: Int,
        val floodStage: FloodStage,
        val consumedHostCount: Int,
        val wavesLaunched: Int,
        val totalInitialPassives: Int,
        val consumedPassiveAssets: Int,
        val orbitalSupportCooldownSec: Float,
        val cityHelpAlertCooldownSec: Float,
        val cityHelpAlertActive: Boolean,
        val fleetCargoPreview: String?,
        val civilianSpawnTimerSec: Float = 0f,
        val playerSpaceVehicles: Int,
        val fleetSpriteIds: List<UnitSpriteId>,
        val hqPos: Pair<Float, Float>,
        val colonyPos: Pair<Float, Float>,
        val nestPos: Pair<Float, Float>,
        val activeEntities: List<SimEntity>,
        val activeCorruption: List<CorruptionPatch>,
        val eventLog: List<SimEventLog>,
        val strategicLocations: List<StrategicLocation>,
        val spaceActors: List<SpaceActor>,
        val spaceAlerts: List<SpaceAlert>,
        val sectorStates: List<PersistedSectorData>,
        val spacePodInfestationPct: Int = 0,
        val fleetStrikeCooldownSec: Float = 0f,
    )

    fun encode(state: PersistedGameState): String {
        val root = JSONObject()
        root.put("schemaVersion", state.schemaVersion)
        root.put("buildVersion", state.buildVersion)
        root.put("worldSeed", state.worldSeed)
        root.put("phase", state.phase.name)
        root.put("simTimeSec", state.simTimeSec.toDouble())
        root.put("activeLocationId", state.activeLocationId)
        if (state.selectedLocationId != null) root.put("selectedLocationId", state.selectedLocationId)
        root.put("floodStartRingId", state.floodStartRingId)
        root.put("nextEntityId", state.nextEntityId)
        root.put("nextEventId", state.nextEventId)
        root.put("nextQueueId", state.nextQueueId)
        root.put("nextSpaceActorId", state.nextSpaceActorId)
        root.put("nextSpaceAlertId", state.nextSpaceAlertId)
        root.put("supply", state.supply.toDouble())
        root.put("credits", state.credits.toDouble())
        root.put("floodMass", state.floodMass)
        root.put("podLaunchMass", state.podLaunchMass)
        root.put("totalMassEarned", state.totalMassEarned)
        root.put("floodStage", state.floodStage.name)
        root.put("consumedHostCount", state.consumedHostCount)
        root.put("wavesLaunched", state.wavesLaunched)
        root.put("totalInitialPassives", state.totalInitialPassives)
        root.put("consumedPassiveAssets", state.consumedPassiveAssets)
        root.put("orbitalSupportCooldownSec", state.orbitalSupportCooldownSec.toDouble())
        root.put("fleetStrikeCooldownSec", state.fleetStrikeCooldownSec.toDouble())
        root.put("spacePodInfestationPct", state.spacePodInfestationPct)
        root.put("cityHelpAlertCooldownSec", state.cityHelpAlertCooldownSec.toDouble())
        root.put("cityHelpAlertActive", state.cityHelpAlertActive)
        if (state.fleetCargoPreview != null) root.put("fleetCargoPreview", state.fleetCargoPreview)
        root.put("civilianSpawnTimerSec", state.civilianSpawnTimerSec.toDouble())
        root.put("playerSpaceVehicles", state.playerSpaceVehicles)
        root.put("fleetSpriteIds", JSONArray(state.fleetSpriteIds.map { it.name }))
        root.put("hqX", state.hqPos.first.toDouble())
        root.put("hqY", state.hqPos.second.toDouble())
        root.put("colonyX", state.colonyPos.first.toDouble())
        root.put("colonyY", state.colonyPos.second.toDouble())
        root.put("nestX", state.nestPos.first.toDouble())
        root.put("nestY", state.nestPos.second.toDouble())

        root.put("activeEntities", encodeEntities(state.activeEntities))
        root.put("activeCorruption", encodeCorruption(state.activeCorruption))
        root.put("eventLog", encodeEventLog(state.eventLog))
        root.put("strategicLocations", encodeLocations(state.strategicLocations))
        root.put("spaceActors", encodeSpaceActors(state.spaceActors))
        root.put("spaceAlerts", encodeSpaceAlerts(state.spaceAlerts))

        val sectorsArr = JSONArray()
        state.sectorStates.forEach { sec ->
            val obj = JSONObject()
            obj.put("id", sec.id)
            obj.put("entities", encodeEntities(sec.entities))
            obj.put("corruptionPatches", encodeCorruption(sec.corruptionPatches))
            obj.put("totalInitialPassives", sec.totalInitialPassives)
            obj.put("consumedPassiveAssets", sec.consumedPassiveAssets)
            obj.put("consumedHostCount", sec.consumedHostCount)
            obj.put("floodMass", sec.floodMass)
            obj.put("podLaunchMass", sec.podLaunchMass)
            obj.put("totalMassEarned", sec.totalMassEarned)
            obj.put("floodStage", sec.floodStage.name)
            obj.put("wavesLaunched", sec.wavesLaunched)
            obj.put("hqX", sec.hqPos.first.toDouble())
            obj.put("hqY", sec.hqPos.second.toDouble())
            obj.put("colonyX", sec.colonyPos.first.toDouble())
            obj.put("colonyY", sec.colonyPos.second.toDouble())
            obj.put("nestX", sec.nestPos.first.toDouble())
            obj.put("nestY", sec.nestPos.second.toDouble())
            obj.put("spacePodInfestationPct", sec.spacePodInfestationPct)
            sectorsArr.put(obj)
        }
        root.put("sectorStates", sectorsArr)
        return root.toString()
    }

    fun decode(json: String): PersistedGameState {
        val root = JSONObject(json)
        val version = root.optInt("schemaVersion", -1)
        require(version in 1..SAVE_SCHEMA_VERSION) {
            "Unsupported save schema version: $version (expected 1..$SAVE_SCHEMA_VERSION)"
        }
        val fleetArr = root.getJSONArray("fleetSpriteIds")
        val fleetSprites = buildList {
            for (i in 0 until fleetArr.length()) {
                add(UnitSpriteId.valueOf(fleetArr.getString(i)))
            }
        }
        val sectorsArr = root.getJSONArray("sectorStates")
        val sectors = buildList {
            for (i in 0 until sectorsArr.length()) {
                val obj = sectorsArr.getJSONObject(i)
                add(
                    PersistedSectorData(
                        id = obj.getString("id"),
                        entities = decodeEntities(obj.getJSONArray("entities")),
                        corruptionPatches = decodeCorruption(obj.getJSONArray("corruptionPatches")),
                        totalInitialPassives = obj.getInt("totalInitialPassives"),
                        consumedPassiveAssets = obj.getInt("consumedPassiveAssets"),
                        consumedHostCount = obj.getInt("consumedHostCount"),
                        floodMass = obj.getInt("floodMass"),
                        podLaunchMass = obj.getInt("podLaunchMass"),
                        totalMassEarned = obj.getInt("totalMassEarned"),
                        floodStage = FloodStage.valueOf(obj.getString("floodStage")),
                        wavesLaunched = obj.getInt("wavesLaunched"),
                        hqPos = obj.getDouble("hqX").toFloat() to obj.getDouble("hqY").toFloat(),
                        colonyPos = obj.getDouble("colonyX").toFloat() to obj.getDouble("colonyY").toFloat(),
                        nestPos = obj.getDouble("nestX").toFloat() to obj.getDouble("nestY").toFloat(),
                        spacePodInfestationPct = obj.optInt("spacePodInfestationPct", 0),
                    ),
                )
            }
        }
        return PersistedGameState(
            schemaVersion = version,
            buildVersion = root.optString("buildVersion", PlaceholderTuning.BUILD_VERSION),
            worldSeed = root.getInt("worldSeed"),
            phase = GamePhase.valueOf(root.getString("phase")),
            simTimeSec = root.getDouble("simTimeSec").toFloat(),
            activeLocationId = root.getString("activeLocationId"),
            selectedLocationId = root.optString("selectedLocationId").takeIf { it.isNotEmpty() },
            floodStartRingId = root.getString("floodStartRingId"),
            nextEntityId = root.getInt("nextEntityId"),
            nextEventId = root.getInt("nextEventId"),
            nextQueueId = root.getInt("nextQueueId"),
            nextSpaceActorId = root.getInt("nextSpaceActorId"),
            nextSpaceAlertId = root.getInt("nextSpaceAlertId"),
            supply = root.getDouble("supply").toFloat(),
            credits = root.getDouble("credits").toFloat(),
            floodMass = root.getInt("floodMass"),
            podLaunchMass = root.getInt("podLaunchMass"),
            totalMassEarned = root.getInt("totalMassEarned"),
            floodStage = FloodStage.valueOf(root.getString("floodStage")),
            consumedHostCount = root.getInt("consumedHostCount"),
            wavesLaunched = root.getInt("wavesLaunched"),
            totalInitialPassives = root.getInt("totalInitialPassives"),
            consumedPassiveAssets = root.getInt("consumedPassiveAssets"),
            orbitalSupportCooldownSec = root.getDouble("orbitalSupportCooldownSec").toFloat(),
            cityHelpAlertCooldownSec = root.getDouble("cityHelpAlertCooldownSec").toFloat(),
            cityHelpAlertActive = root.getBoolean("cityHelpAlertActive"),
            fleetCargoPreview = root.optString("fleetCargoPreview").takeIf { it.isNotEmpty() },
            civilianSpawnTimerSec = root.optDouble("civilianSpawnTimerSec", 0.0).toFloat(),
            playerSpaceVehicles = root.getInt("playerSpaceVehicles"),
            fleetSpriteIds = fleetSprites,
            hqPos = root.getDouble("hqX").toFloat() to root.getDouble("hqY").toFloat(),
            colonyPos = root.getDouble("colonyX").toFloat() to root.getDouble("colonyY").toFloat(),
            nestPos = root.getDouble("nestX").toFloat() to root.getDouble("nestY").toFloat(),
            activeEntities = decodeEntities(root.getJSONArray("activeEntities")),
            activeCorruption = decodeCorruption(root.getJSONArray("activeCorruption")),
            eventLog = decodeEventLog(root.getJSONArray("eventLog")),
            strategicLocations = decodeLocations(root.getJSONArray("strategicLocations")),
            spaceActors = decodeSpaceActors(root.getJSONArray("spaceActors")),
            spaceAlerts = decodeSpaceAlerts(root.getJSONArray("spaceAlerts")),
            sectorStates = sectors,
            spacePodInfestationPct = root.optInt("spacePodInfestationPct", 0),
            fleetStrikeCooldownSec = root.optDouble("fleetStrikeCooldownSec", 0.0).toFloat(),
        )
    }

    private fun encodeEntities(list: List<SimEntity>): JSONArray = JSONArray().apply {
        list.forEach { put(encodeEntity(it)) }
    }

    private fun encodeEntity(e: SimEntity): JSONObject = JSONObject().apply {
        put("id", e.id)
        put("faction", e.faction.name)
        put("kind", e.kind.name)
        put("spriteId", e.spriteId.name)
        put("x", e.x.toDouble())
        put("y", e.y.toDouble())
        put("angleDeg", e.angleDeg.toDouble())
        put("radius", e.radius.toDouble())
        put("hp", e.hp.toDouble())
        put("maxHp", e.maxHp.toDouble())
        put("orderType", e.orderType.name)
        put("targetX", e.targetX.toDouble())
        put("targetY", e.targetY.toDouble())
        if (e.targetEntityId != null) put("targetEntityId", e.targetEntityId)
        if (e.assignedBuildingId != null) put("assignedBuildingId", e.assignedBuildingId)
        if (e.buildingType != null) put("buildingType", e.buildingType!!.name)
        put("rallyX", e.rallyX.toDouble())
        put("rallyY", e.rallyY.toDouble())
        val qArr = JSONArray()
        e.productionQueue.forEach { item ->
            qArr.put(
                JSONObject().apply {
                    put("id", item.id)
                    put("spriteId", item.spec.spriteId.name)
                    put("progressSec", item.progressSec.toDouble())
                },
            )
        }
        put("productionQueue", qArr)
        put("selected", e.selected)
        put("claimProgress", e.claimProgress.toDouble())
        put("infestationProgress", e.infestationProgress.toDouble())
        put("isInfestedConversion", e.isInfestedConversion)
        put("attackCooldown", e.attackCooldown.toDouble())
        put("shapeShiftCooldown", e.shapeShiftCooldown.toDouble())
        put("patrolAnchorX", e.patrolAnchorX.toDouble())
        put("patrolAnchorY", e.patrolAnchorY.toDouble())
        put("patrolForward", e.patrolForward)
        if (e.escortTargetId != null) put("escortTargetId", e.escortTargetId)
        if (e.controlGroup != null) put("controlGroup", e.controlGroup)
        put("patrolWaypointIndex", e.patrolWaypointIndex)
        put("isFleeing", e.isFleeing)
        put("embarkedCargo", encodeEntities(e.embarkedCargo))
        put("cargoCapacity", e.cargoCapacity)
        put("isAirDocked", e.isAirDocked)
        put("staffPriority", e.staffPriority.name)
        put("manualHoldTimerSec", e.manualHoldTimerSec.toDouble())
        put("alive", e.alive)
    }

    private fun decodeEntities(arr: JSONArray): List<SimEntity> = buildList {
        for (i in 0 until arr.length()) add(decodeEntity(arr.getJSONObject(i)))
    }

    private fun decodeEntity(o: JSONObject): SimEntity {
        val qArr = o.getJSONArray("productionQueue")
        val queue = buildList {
            for (i in 0 until qArr.length()) {
                val q = qArr.getJSONObject(i)
                val sprite = UnitSpriteId.valueOf(q.getString("spriteId"))
                val spec = UnitCatalog.specFor(sprite)
                    ?: throw IllegalArgumentException("Unknown unit spec for sprite $sprite")
                add(ProductionItem(id = q.getInt("id"), spec = spec, progressSec = q.getDouble("progressSec").toFloat()))
            }
        }
        return SimEntity(
            id = o.getInt("id"),
            faction = Faction.valueOf(o.getString("faction")),
            kind = EntityKind.valueOf(o.getString("kind")),
            spriteId = UnitSpriteId.valueOf(o.getString("spriteId")),
            x = o.getDouble("x").toFloat(),
            y = o.getDouble("y").toFloat(),
            angleDeg = o.getDouble("angleDeg").toFloat(),
            radius = o.getDouble("radius").toFloat(),
            hp = o.getDouble("hp").toFloat(),
            maxHp = o.getDouble("maxHp").toFloat(),
            orderType = OrderType.valueOf(o.getString("orderType")),
            targetX = o.getDouble("targetX").toFloat(),
            targetY = o.getDouble("targetY").toFloat(),
            targetEntityId = if (o.has("targetEntityId")) o.getInt("targetEntityId") else null,
            assignedBuildingId = if (o.has("assignedBuildingId")) o.getInt("assignedBuildingId") else null,
            buildingType = o.optString("buildingType").takeIf { it.isNotEmpty() }?.let { BuildingType.valueOf(it) },
            rallyX = o.getDouble("rallyX").toFloat(),
            rallyY = o.getDouble("rallyY").toFloat(),
            productionQueue = queue,
            selected = o.getBoolean("selected"),
            claimProgress = o.getDouble("claimProgress").toFloat(),
            infestationProgress = o.getDouble("infestationProgress").toFloat(),
            isInfestedConversion = o.getBoolean("isInfestedConversion"),
            attackCooldown = o.getDouble("attackCooldown").toFloat(),
            shapeShiftCooldown = o.getDouble("shapeShiftCooldown").toFloat(),
            patrolAnchorX = o.getDouble("patrolAnchorX").toFloat(),
            patrolAnchorY = o.getDouble("patrolAnchorY").toFloat(),
            patrolForward = o.getBoolean("patrolForward"),
            escortTargetId = if (o.has("escortTargetId")) o.getInt("escortTargetId") else null,
            controlGroup = if (o.has("controlGroup")) o.getInt("controlGroup") else null,
            patrolWaypointIndex = o.getInt("patrolWaypointIndex"),
            isFleeing = o.getBoolean("isFleeing"),
            embarkedCargo = decodeEntities(o.getJSONArray("embarkedCargo")),
            cargoCapacity = o.getInt("cargoCapacity"),
            isAirDocked = o.getBoolean("isAirDocked"),
            staffPriority = o.optString("staffPriority", StaffPriority.NORMAL.name)
                .let { raw -> StaffPriority.entries.firstOrNull { it.name == raw } ?: StaffPriority.NORMAL },
            manualHoldTimerSec = o.optDouble("manualHoldTimerSec", 0.0).toFloat().coerceAtLeast(0f),
            alive = o.getBoolean("alive"),
        )
    }

    private fun encodeCorruption(list: List<CorruptionPatch>): JSONArray = JSONArray().apply {
        list.forEach { p ->
            put(
                JSONObject().apply {
                    put("x", p.x.toDouble())
                    put("y", p.y.toDouble())
                    put("radius", p.radius.toDouble())
                    put("intensity", p.intensity.toDouble())
                    put("seed", p.seed)
                },
            )
        }
    }

    private fun decodeCorruption(arr: JSONArray): List<CorruptionPatch> = buildList {
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            add(
                CorruptionPatch(
                    x = o.getDouble("x").toFloat(),
                    y = o.getDouble("y").toFloat(),
                    radius = o.getDouble("radius").toFloat(),
                    intensity = o.getDouble("intensity").toFloat(),
                    seed = o.getInt("seed"),
                ),
            )
        }
    }

    private fun encodeEventLog(list: List<SimEventLog>): JSONArray = JSONArray().apply {
        list.forEach { ev ->
            put(
                JSONObject().apply {
                    put("id", ev.id)
                    put("simTimeSec", ev.simTimeSec.toDouble())
                    put("tag", ev.tag)
                    put("message", ev.message)
                    put("isFlood", ev.isFlood)
                    put("isAlert", ev.isAlert)
                },
            )
        }
    }

    private fun decodeEventLog(arr: JSONArray): List<SimEventLog> = buildList {
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            add(
                SimEventLog(
                    id = o.getInt("id"),
                    simTimeSec = o.getDouble("simTimeSec").toFloat(),
                    tag = o.getString("tag"),
                    message = o.getString("message"),
                    isFlood = o.getBoolean("isFlood"),
                    isAlert = o.getBoolean("isAlert"),
                ),
            )
        }
    }

    private fun encodeLocations(list: List<StrategicLocation>): JSONArray = JSONArray().apply {
        list.forEach { l ->
            put(
                JSONObject().apply {
                    put("id", l.id)
                    put("name", l.name)
                    put("biome", l.biome.name)
                    put("x", l.x.toDouble())
                    put("y", l.y.toDouble())
                    put("owner", l.owner.name)
                    put("infestationPercent", l.infestationPercent)
                    put("passiveCivilians", l.passiveCivilians)
                    put("floodBodies", l.floodBodies)
                    put("floodNests", l.floodNests)
                    put("hasPlayerBase", l.hasPlayerBase)
                    put("hasAlert", l.hasAlert)
                    if (l.alertText != null) put("alertText", l.alertText)
                    put("isStartingSector", l.isStartingSector)
                    put("orbitalDefenseHp", l.orbitalDefenseHp.toDouble())
                    put("orbitalDefenseMaxHp", l.orbitalDefenseMaxHp.toDouble())
                    put("orbitalAttackCooldown", l.orbitalAttackCooldown.toDouble())
                    put("maxBaseLabel", l.maxBaseLabel)
                    put("tradeoffNote", l.tradeoffNote)
                    put("rallyX", l.rallyX.toDouble())
                    put("rallyY", l.rallyY.toDouble())
                    put("floodDiscovered", l.floodDiscovered)
                    put("isRingHiddenSource", l.isRingHiddenSource)
                    put("ringFloodMass", l.ringFloodMass)
                },
            )
        }
    }

    private fun decodeLocations(arr: JSONArray): List<StrategicLocation> = buildList {
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            add(
                StrategicLocation(
                    id = o.getString("id"),
                    name = o.getString("name"),
                    biome = LocationBiome.valueOf(o.getString("biome")),
                    x = o.getDouble("x").toFloat(),
                    y = o.getDouble("y").toFloat(),
                    owner = LocationOwner.valueOf(o.getString("owner")),
                    infestationPercent = o.getInt("infestationPercent"),
                    passiveCivilians = o.getInt("passiveCivilians"),
                    floodBodies = o.getInt("floodBodies"),
                    floodNests = o.getInt("floodNests"),
                    hasPlayerBase = o.getBoolean("hasPlayerBase"),
                    hasAlert = o.getBoolean("hasAlert"),
                    alertText = o.optString("alertText").takeIf { it.isNotEmpty() },
                    isStartingSector = o.getBoolean("isStartingSector"),
                    orbitalDefenseHp = o.getDouble("orbitalDefenseHp").toFloat(),
                    orbitalDefenseMaxHp = o.getDouble("orbitalDefenseMaxHp").toFloat(),
                    orbitalAttackCooldown = o.getDouble("orbitalAttackCooldown").toFloat(),
                    maxBaseLabel = o.optString("maxBaseLabel", "Max Base +1"),
                    tradeoffNote = o.optString("tradeoffNote", "Balanced colony terrain"),
                    rallyX = o.getDouble("rallyX").toFloat(),
                    rallyY = o.getDouble("rallyY").toFloat(),
                    floodDiscovered = o.getBoolean("floodDiscovered"),
                    isRingHiddenSource = o.getBoolean("isRingHiddenSource"),
                    ringFloodMass = o.getInt("ringFloodMass"),
                ),
            )
        }
    }

    private fun encodeSpaceActors(list: List<SpaceActor>): JSONArray = JSONArray().apply {
        list.forEach { a ->
            put(
                JSONObject().apply {
                    put("id", a.id)
                    put("kind", a.kind.name)
                    put("faction", a.faction.name)
                    put("label", a.label)
                    put("x", a.x.toDouble())
                    put("y", a.y.toDouble())
                    put("originId", a.originId)
                    put("targetId", a.targetId)
                    put("progress", a.progress.toDouble())
                    if (a.spriteId != null) put("spriteId", a.spriteId.name)
                    put("strikePower", a.strikePower)
                    if (a.cargoSummary != null) put("cargoSummary", a.cargoSummary)
                    put("selected", a.selected)
                    put("hp", a.hp.toDouble())
                    put("maxHp", a.maxHp.toDouble())
                    put("damage", a.damage.toDouble())
                    put("attackRange", a.attackRange.toDouble())
                    put("fireInterval", a.fireInterval.toDouble())
                    put("attackCooldown", a.attackCooldown.toDouble())
                    put("orderType", a.orderType.name)
                    put("targetX", a.targetX.toDouble())
                    put("targetY", a.targetY.toDouble())
                    if (a.targetActorId != null) put("targetActorId", a.targetActorId)
                    if (a.targetLocationId != null) put("targetLocationId", a.targetLocationId)
                    if (a.escortTargetId != null) put("escortTargetId", a.escortTargetId)
                    if (a.controlGroup != null) put("controlGroup", a.controlGroup)
                    put("patrolAnchorX", a.patrolAnchorX.toDouble())
                    put("patrolAnchorY", a.patrolAnchorY.toDouble())
                    put("patrolForward", a.patrolForward)
                    put("speed", a.speed.toDouble())
                    put("radius", a.radius.toDouble())
                    put("isPersistentShip", a.isPersistentShip)
                    put("angleDeg", a.angleDeg.toDouble())
                    put("detectedByPlayer", a.detectedByPlayer)
                    put("cargoUnits", encodeEntities(a.cargoUnits))
                    put("isConvoyDelivery", a.isConvoyDelivery)
                    put("alive", a.alive)
                },
            )
        }
    }

    private fun decodeSpaceActors(arr: JSONArray): List<SpaceActor> = buildList {
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            add(
                SpaceActor(
                    id = o.getInt("id"),
                    kind = SpaceActorKind.valueOf(o.getString("kind")),
                    faction = Faction.valueOf(o.getString("faction")),
                    label = o.getString("label"),
                    x = o.getDouble("x").toFloat(),
                    y = o.getDouble("y").toFloat(),
                    originId = o.getString("originId"),
                    targetId = o.getString("targetId"),
                    progress = o.getDouble("progress").toFloat(),
                    spriteId = o.optString("spriteId").takeIf { it.isNotEmpty() }?.let { UnitSpriteId.valueOf(it) },
                    strikePower = o.getInt("strikePower"),
                    cargoSummary = o.optString("cargoSummary").takeIf { it.isNotEmpty() },
                    selected = o.getBoolean("selected"),
                    hp = o.getDouble("hp").toFloat(),
                    maxHp = o.getDouble("maxHp").toFloat(),
                    damage = o.getDouble("damage").toFloat(),
                    attackRange = o.getDouble("attackRange").toFloat(),
                    fireInterval = o.getDouble("fireInterval").toFloat(),
                    attackCooldown = o.getDouble("attackCooldown").toFloat(),
                    orderType = SpaceOrderType.valueOf(o.getString("orderType")),
                    targetX = o.getDouble("targetX").toFloat(),
                    targetY = o.getDouble("targetY").toFloat(),
                    targetActorId = if (o.has("targetActorId")) o.getInt("targetActorId") else null,
                    targetLocationId = o.optString("targetLocationId").takeIf { it.isNotEmpty() },
                    escortTargetId = if (o.has("escortTargetId")) o.getInt("escortTargetId") else null,
                    controlGroup = if (o.has("controlGroup")) o.getInt("controlGroup") else null,
                    patrolAnchorX = o.getDouble("patrolAnchorX").toFloat(),
                    patrolAnchorY = o.getDouble("patrolAnchorY").toFloat(),
                    patrolForward = o.getBoolean("patrolForward"),
                    speed = o.getDouble("speed").toFloat(),
                    radius = o.getDouble("radius").toFloat(),
                    isPersistentShip = o.getBoolean("isPersistentShip"),
                    angleDeg = o.getDouble("angleDeg").toFloat(),
                    detectedByPlayer = o.getBoolean("detectedByPlayer"),
                    cargoUnits = decodeEntities(o.getJSONArray("cargoUnits")),
                    isConvoyDelivery = o.optBoolean("isConvoyDelivery", false),
                    alive = o.getBoolean("alive"),
                ),
            )
        }
    }

    private fun encodeSpaceAlerts(list: List<SpaceAlert>): JSONArray = JSONArray().apply {
        list.forEach { a ->
            put(
                JSONObject().apply {
                    put("id", a.id)
                    put("locationId", a.locationId)
                    put("message", a.message)
                    put("isFlood", a.isFlood)
                },
            )
        }
    }

    private fun decodeSpaceAlerts(arr: JSONArray): List<SpaceAlert> = buildList {
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            add(
                SpaceAlert(
                    id = o.getInt("id"),
                    locationId = o.getString("locationId"),
                    message = o.getString("message"),
                    isFlood = o.getBoolean("isFlood"),
                ),
            )
        }
    }
}
