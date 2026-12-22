package com.example.game

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.game.sim.ArenaMath
import com.example.game.sim.BuildGhostState
import com.example.game.sim.BuildingType
import com.example.game.sim.GamePhase
import com.example.game.sim.GameSimulation
import com.example.game.sim.InteractionMode
import com.example.game.sim.PlaceholderTuning
import com.example.game.sim.ProducibleUnitSpec
import com.example.game.sim.SimSnapshot
import com.example.game.sim.SpaceCatalog
import com.example.game.sim.WrapMath
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class AppScreen {
    MENU,
    GAME,
    SPRITE_SHEET,
    UNIT_INDEX,
    HOW_TO_PLAY,
}

enum class ViewLayer {
    PLANET,
    SPACE,
}

data class CameraState(
    val x: Float = 512f,
    val y: Float = 2490f,
    val zoom: Float = PlaceholderTuning.ZOOM_DEFAULT,
)

data class GameUiState(
    val screen: AppScreen = AppScreen.MENU,
    val previousScreen: AppScreen = AppScreen.MENU,
    val viewLayer: ViewLayer = ViewLayer.PLANET,
    val snapshot: SimSnapshot,
    val camera: CameraState = CameraState(),
    val spaceCameraX: Float = SpaceCatalog.SPACE_WIDTH * 0.5f, // WRAPPED Space camera X
    val spaceCameraY: Float = SpaceCatalog.SPACE_HEIGHT * 0.5f, // WRAPPED Space camera Y
    val speedMultiplier: Float = 1f,
    val mode: InteractionMode = InteractionMode.COMMAND,
    val spaceMode: InteractionMode = InteractionMode.COMMAND,
    val showBuildMenu: Boolean = false,
    val buildGhost: BuildGhostState? = null,
    val rallyBuildingId: Int? = null,
    val showObjectiveCard: Boolean = true, // BUG 43: collapsible compact objective
    val showMinimap: Boolean = true, // BUG 43: collapsible minimap
    val showSpaceDestPanel: Boolean = false, // BUG 43: starts collapsed so starfield stays clean
    val showSpaceInfoCard: Boolean = false, // BUG 43: collapsible orbital alert/infestation card
    val developerModeEnabled: Boolean = false, // BUG 2 FIX: debug overlay strictly OFF by default
    val showSettingsDialog: Boolean = false,
    val showWrapGrid: Boolean = false, // Only shown when developerModeEnabled && showWrapGrid
    val showEventLog: Boolean = false, // Only shown when developerModeEnabled && showEventLog
    val lastTouchWorld: Pair<Float, Float>? = null, // Developer-only diagnostic
    val currentFps: Int = 0, // Developer-only diagnostic
    val orderToast: String? = null,
    val orderToastTick: Int = 0,
    val transitionAlpha: Float = 0f,
    val transitionTitle: String? = null,
    val transitionSubtitle: String? = null,
)

class GameViewModel : ViewModel() {
    private val sim = GameSimulation()

    private val _uiState = MutableStateFlow(
        GameUiState(
            snapshot = sim.snapshot(),
            camera = CameraState(x = sim.hqPos.first + 95f, y = sim.hqPos.second - 95f, zoom = PlaceholderTuning.ZOOM_DEFAULT),
        ),
    )
    val uiState: StateFlow<GameUiState> = _uiState.asStateFlow()

    private var toastTtl = 0f
    private var isTransitioning = false
    private var fpsFrameCount = 0
    private var fpsAccumSec = 0f
    private var planetViewportW = 1920f
    private var planetViewportH = 1080f

    init {
        viewModelScope.launch {
            var lastNs = System.nanoTime()
            while (true) {
                delay(16L)
                val nowNs = System.nanoTime()
                val rawDt = ((nowNs - lastNs) / 1_000_000_000f).coerceIn(0f, 0.05f)
                lastNs = nowNs

                fpsFrameCount++
                fpsAccumSec += rawDt
                if (fpsAccumSec >= 0.5f) {
                    val fps = (fpsFrameCount / fpsAccumSec).toInt().coerceIn(0, 240)
                    fpsFrameCount = 0
                    fpsAccumSec = 0f
                    if (_uiState.value.developerModeEnabled) {
                        _uiState.update { it.copy(currentFps = fps) }
                    }
                }

                if (toastTtl > 0f) {
                    toastTtl -= rawDt
                    if (toastTtl <= 0f) {
                        _uiState.update { it.copy(orderToast = null) }
                    }
                }

                val state = _uiState.value
                if (state.screen == AppScreen.GAME && sim.phase == GamePhase.PLAYING) {
                    sim.tick(rawDt * state.speedMultiplier)
                    val refreshedGhost = state.buildGhost?.let { g ->
                        val check = sim.checkBuildPlacement(g.buildingType, g.worldX, g.worldY)
                        g.copy(valid = check.valid, reason = check.reason)
                    }
                    _uiState.update { it.copy(snapshot = sim.snapshot(), buildGhost = refreshedGhost) }
                }
            }
        }
    }

    fun startSlice1() {
        sim.reset(startPlaying = true)
        _uiState.update {
            it.copy(
                screen = AppScreen.GAME,
                previousScreen = AppScreen.MENU,
                viewLayer = ViewLayer.PLANET,
                snapshot = sim.snapshot(),
                camera = CameraState(x = sim.hqPos.first + 95f, y = sim.hqPos.second - 95f, zoom = PlaceholderTuning.ZOOM_DEFAULT),
                mode = InteractionMode.COMMAND,
                spaceMode = InteractionMode.COMMAND,
                showBuildMenu = false,
                buildGhost = null,
                rallyBuildingId = null,
                showObjectiveCard = true,
                showMinimap = true,
                showSpaceDestPanel = false,
                showSpaceInfoCard = false,
                showEventLog = false,
                orderToast = null,
                transitionAlpha = 0f,
                transitionTitle = null,
                transitionSubtitle = null,
            )
        }
    }

    fun toggleSpaceView() {
        // LOCKED RULE: viewing space / 4-world strategic layer is ALWAYS available!
        _uiState.update {
            val next = if (it.viewLayer == ViewLayer.PLANET) ViewLayer.SPACE else ViewLayer.PLANET
            it.copy(
                viewLayer = next,
                showBuildMenu = false,
                buildGhost = null,
                rallyBuildingId = null,
                mode = InteractionMode.COMMAND,
                spaceMode = InteractionMode.COMMAND,
            )
        }
    }

    fun toggleObjectiveCard() {
        _uiState.update {
            if (it.viewLayer == ViewLayer.SPACE) {
                it.copy(showSpaceInfoCard = !it.showSpaceInfoCard)
            } else {
                it.copy(showObjectiveCard = !it.showObjectiveCard)
            }
        }
    }

    fun toggleMinimap() {
        _uiState.update { it.copy(showMinimap = !it.showMinimap) }
    }

    fun toggleSpaceDestPanel() {
        _uiState.update { it.copy(showSpaceDestPanel = !it.showSpaceDestPanel) }
    }

    fun closeSpaceDestPanel() {
        _uiState.update { it.copy(showSpaceDestPanel = false) }
    }

    fun selectSpaceLocation(locationId: String) {
        sim.selectStrategicLocation(locationId)
        _uiState.update { it.copy(showSpaceDestPanel = true, snapshot = sim.snapshot()) }
    }

    fun onSpaceTap(worldX: Float, worldY: Float) {
        val state = _uiState.value
        val wx = WrapMath.wrap(worldX, SpaceCatalog.SPACE_WIDTH)
        val wy = WrapMath.wrap(worldY, SpaceCatalog.SPACE_HEIGHT)
        if (state.developerModeEnabled) {
            _uiState.update { it.copy(lastTouchWorld = wx to wy) }
        }

        when (state.spaceMode) {
            InteractionMode.PATROL -> {
                if (sim.orderSpacePatrol(wx, wy)) showToast("FLEET: PATROL SET")
                _uiState.update { it.copy(spaceMode = InteractionMode.COMMAND, snapshot = sim.snapshot()) }
                return
            }
            InteractionMode.SET_RALLY -> {
                val locId = sim.selectedLocationId ?: sim.activeLocationId
                if (sim.setSpaceRallyPoint(locId, wx, wy)) showToast("ORBIT RALLY SET")
                _uiState.update { it.copy(spaceMode = InteractionMode.COMMAND, snapshot = sim.snapshot()) }
                return
            }
            else -> Unit
        }

        val friendlyShip = sim.spaceActors
            .filter { it.alive && it.faction == com.example.game.sim.Faction.UNSC }
            .minByOrNull { WrapMath.distance(wx, wy, it.x, it.y, SpaceCatalog.SPACE_WIDTH, SpaceCatalog.SPACE_HEIGHT) }
            ?.takeIf { WrapMath.distance(wx, wy, it.x, it.y, SpaceCatalog.SPACE_WIDTH, SpaceCatalog.SPACE_HEIGHT) <= it.radius + 36f }

        val hasSelectedShips = sim.spaceActors.any { it.alive && it.faction == com.example.game.sim.Faction.UNSC && it.selected }

        if (friendlyShip != null) {
            if (hasSelectedShips && !friendlyShip.selected && friendlyShip.kind == com.example.game.sim.SpaceActorKind.UNSC_TRANSPORT &&
                sim.spaceActors.any { it.selected && it.kind == com.example.game.sim.SpaceActorKind.UNSC_ESCORT }
            ) {
                if (sim.orderSpaceEscort(friendlyShip.id)) showToast("ESCORTING ${friendlyShip.label.uppercase()}")
            } else {
                sim.selectSpaceActorAt(wx, wy, extraTapTolerance = 36f)
                showToast("SELECTED ${friendlyShip.label.uppercase()}")
            }
            syncSnapshot()
            return
        }

        val tappedWorld = sim.strategicLocations
            .minByOrNull { WrapMath.distance(wx, wy, it.x, it.y, SpaceCatalog.SPACE_WIDTH, SpaceCatalog.SPACE_HEIGHT) }
            ?.takeIf { WrapMath.distance(wx, wy, it.x, it.y, SpaceCatalog.SPACE_WIDTH, SpaceCatalog.SPACE_HEIGHT) <= 68f }

        if (hasSelectedShips) {
            sim.issueSpaceOrderAt(wx, wy, extraTapTolerance = 38f)?.let(::showToast)
            if (tappedWorld != null) {
                _uiState.update { it.copy(showSpaceDestPanel = true, snapshot = sim.snapshot()) }
                return
            }
        } else if (tappedWorld != null) {
            sim.selectStrategicLocation(tappedWorld.id)
            _uiState.update { it.copy(showSpaceDestPanel = true, snapshot = sim.snapshot()) }
            return
        } else {
            sim.clearSpaceSelection()
            _uiState.update { it.copy(showSpaceDestPanel = false, snapshot = sim.snapshot()) }
            return
        }
        syncSnapshot()
    }

    fun onSpaceBoxSelect(wx1: Float, wy1: Float, wx2: Float, wy2: Float) {
        val count = sim.selectSpaceBox(wx1, wy1, wx2, wy2)
        showToast(if (count > 0) "SELECTED $count SHIP(S)" else "NO SHIPS IN BOX")
        _uiState.update { it.copy(spaceMode = InteractionMode.COMMAND, snapshot = sim.snapshot()) }
    }

    fun selectAllSpaceFleet() {
        val n = sim.selectAllSpaceFleet()
        showToast(if (n > 0) "FLEET SELECTED ($n)" else "NO SHIPS IN ORBIT")
        syncSnapshot()
    }

    fun startSetSpaceRally() {
        _uiState.update { it.copy(spaceMode = InteractionMode.SET_RALLY, showSpaceDestPanel = false) }
        showToast("TAP SPACE TO SET ORBIT RALLY")
    }

    fun clearCurrentSelection() {
        if (_uiState.value.viewLayer == ViewLayer.SPACE) {
            sim.clearSpaceSelection()
        } else {
            sim.clearSelection()
        }
        _uiState.update { it.copy(mode = InteractionMode.COMMAND, spaceMode = InteractionMode.COMMAND, snapshot = sim.snapshot()) }
    }

    fun selectGroup(group: Int) {
        val count = if (_uiState.value.viewLayer == ViewLayer.SPACE) {
            sim.selectSpaceGroup(group)
        } else {
            sim.selectControlGroup(group)
        }
        showToast(if (count > 0) "GROUP $group ($count)" else "GROUP $group EMPTY")
        syncSnapshot()
    }

    fun assignGroup(group: Int) {
        val count = if (_uiState.value.viewLayer == ViewLayer.SPACE) {
            sim.assignSpaceControlGroup(group)
        } else {
            sim.assignControlGroup(group)
        }
        showToast(if (count > 0) "SET GROUP $group ($count)" else "SELECT UNITS FIRST")
        syncSnapshot()
    }

    fun togglePatrolMode() {
        _uiState.update {
            if (it.viewLayer == ViewLayer.SPACE) {
                val next = if (it.spaceMode == InteractionMode.PATROL) InteractionMode.COMMAND else InteractionMode.PATROL
                if (next == InteractionMode.PATROL) showToast("TAP SPACE FOR PATROL POINT")
                it.copy(spaceMode = next)
            } else {
                val next = if (it.mode == InteractionMode.PATROL) InteractionMode.COMMAND else InteractionMode.PATROL
                if (next == InteractionMode.PATROL) showToast("TAP MAP FOR PATROL POINT")
                it.copy(mode = next, buildGhost = null, showBuildMenu = false)
            }
        }
    }

    fun toggleOrbitalSupportMode() {
        val snap = sim.snapshot()
        if (!snap.orbitalSupportReady) {
            showToast(if (snap.hasSpaceFleet) "ORBITAL COOLDOWN ${snap.orbitalSupportCooldownSec.toInt()}s" else "NO FLEET IN ORBIT")
            return
        }
        _uiState.update {
            val next = if (it.mode == InteractionMode.ORBITAL_SUPPORT) InteractionMode.COMMAND else InteractionMode.ORBITAL_SUPPORT
            if (next == InteractionMode.ORBITAL_SUPPORT) showToast("TAP BATTLEFIELD FOR ORBITAL SALVO")
            it.copy(mode = next, buildGhost = null, showBuildMenu = false)
        }
    }

    fun orderEscort() {
        val ok = if (_uiState.value.viewLayer == ViewLayer.SPACE) {
            sim.orderSpaceEscort()
        } else {
            sim.orderSelectedEscort()
        }
        showToast(if (ok) "ORDER: ESCORT" else "NEED ANOTHER ALLY TO ESCORT")
        syncSnapshot()
    }

    fun orderDockOrClaim() {
        if (_uiState.value.viewLayer == ViewLayer.SPACE) {
            val targetId = sim.selectedLocationId ?: sim.activeLocationId
            if (sim.orderSpaceDockAt(targetId)) showToast("FLEET: DOCK AT WORLD")
            syncSnapshot()
        } else {
            orderClaimNearest()
        }
    }

    fun sendFleetStrike(locationId: String) {
        if (sim.sendFleetStrike(locationId)) {
            showToast("ORBITAL STRIKE DISPATCHED")
        } else {
            showToast("BUILD SPACE SHIP AT AIRPAD FIRST [PH]")
        }
        syncSnapshot()
    }

    fun sendTransportConvoy(locationId: String) {
        if (sim.sendTransportConvoy(locationId)) {
            showToast("TRANSPORT CONVOY DISPATCHED [PH]")
        } else {
            showToast("BUILD SPACE SHIP AT AIRPAD FIRST [PH]")
        }
        syncSnapshot()
    }

    fun reinforceOrbitalDefense(locationId: String) {
        if (sim.reinforceOrbitalDefense(locationId)) {
            showToast("ORBITAL DEFENSE REINFORCED [PH]")
        } else {
            showToast("NEED FLEET & 55 SUP / 25 CR [PH]")
        }
        syncSnapshot()
    }

    fun rollCargoPreview() {
        val summary = sim.prepareFleetCargoPreview()
        showToast("CARGO [PH]: $summary")
        syncSnapshot()
    }

    fun travelOrLandAtLocation(locationId: String) {
        if (isTransitioning) return
        val loc = sim.strategicLocations.firstOrNull { it.id == locationId } ?: return
        val hasFleet = sim.playerSpaceVehicles > 0
        val cargo = if (hasFleet) sim.prepareFleetCargoPreview() else null
        isTransitioning = true
        viewModelScope.launch {
            val title = if (hasFleet) "TRANSIT TO ${loc.name.uppercase()}" else "SWITCHING TO ${loc.name.uppercase()}"
            val sub = cargo ?: "Inspecting sector (2s orbital transition)"
            // 2-second fade out -> switch -> fade in (LOCKED rule)
            val halfMs = 1000L
            val steps = 20
            for (i in 1..steps) {
                _uiState.update {
                    it.copy(
                        transitionAlpha = (i.toFloat() / steps),
                        transitionTitle = title,
                        transitionSubtitle = sub,
                    )
                }
                delay(halfMs / steps)
            }
            if (hasFleet || loc.id == sim.activeLocationId) {
                sim.travelToLocation(locationId)
            }
            _uiState.update {
                it.copy(
                    viewLayer = ViewLayer.PLANET,
                    snapshot = sim.snapshot(),
                    camera = CameraState(x = sim.hqPos.first + 95f, y = sim.hqPos.second - 95f, zoom = PlaceholderTuning.ZOOM_DEFAULT),
                )
            }
            for (i in steps downTo 0) {
                _uiState.update { it.copy(transitionAlpha = (i.toFloat() / steps)) }
                delay(halfMs / steps)
            }
            _uiState.update { it.copy(transitionAlpha = 0f, transitionTitle = null, transitionSubtitle = null) }
            showToast(if (hasFleet) "LANDED: ${loc.name.uppercase()}" else "ACTIVE SECTOR: ${loc.name.uppercase()}")
            isTransitioning = false
        }
    }

    fun openSpriteSheet() {
        _uiState.update {
            if (it.screen == AppScreen.SPRITE_SHEET) it
            else it.copy(previousScreen = it.screen, screen = AppScreen.SPRITE_SHEET)
        }
    }

    fun openUnitIndex() {
        _uiState.update {
            if (it.screen == AppScreen.UNIT_INDEX) it
            else it.copy(previousScreen = it.screen, screen = AppScreen.UNIT_INDEX)
        }
    }

    fun openHowToPlay() {
        _uiState.update {
            if (it.screen == AppScreen.HOW_TO_PLAY) it
            else it.copy(previousScreen = it.screen, screen = AppScreen.HOW_TO_PLAY)
        }
    }

    fun navigateBack() {
        _uiState.update {
            when {
                it.showSettingsDialog -> it.copy(showSettingsDialog = false)
                it.screen == AppScreen.SPRITE_SHEET || it.screen == AppScreen.UNIT_INDEX || it.screen == AppScreen.HOW_TO_PLAY ->
                    it.copy(screen = it.previousScreen)
                it.viewLayer == ViewLayer.SPACE -> it.copy(viewLayer = ViewLayer.PLANET)
                it.mode == InteractionMode.BUILD_GHOST -> it.copy(mode = InteractionMode.COMMAND, buildGhost = null)
                it.mode == InteractionMode.SET_RALLY -> it.copy(mode = InteractionMode.COMMAND, rallyBuildingId = null)
                it.showBuildMenu -> it.copy(showBuildMenu = false)
                it.screen == AppScreen.GAME -> {
                    sim.reset(startPlaying = false)
                    it.copy(screen = AppScreen.MENU, snapshot = sim.snapshot(), showEventLog = false)
                }
                else -> it
            }
        }
    }

    fun returnToMenu() {
        sim.reset(startPlaying = false)
        _uiState.update {
            it.copy(
                screen = AppScreen.MENU,
                viewLayer = ViewLayer.PLANET,
                snapshot = sim.snapshot(),
                mode = InteractionMode.COMMAND,
                showBuildMenu = false,
                buildGhost = null,
                rallyBuildingId = null,
                showEventLog = false,
            )
        }
    }

    fun retrySlice1() = startSlice1()

    fun togglePause() {
        sim.togglePause()
        syncSnapshot()
    }

    fun cycleSpeed() {
        _uiState.update {
            val next = if (it.speedMultiplier < 1.5f) 2f else 1f
            it.copy(speedMultiplier = next)
        }
    }

    fun toggleBoxSelectMode() {
        _uiState.update {
            if (it.viewLayer == ViewLayer.SPACE) {
                val nextMode = if (it.spaceMode == InteractionMode.BOX_SELECT) InteractionMode.COMMAND else InteractionMode.BOX_SELECT
                it.copy(spaceMode = nextMode, showSpaceDestPanel = false)
            } else {
                val nextMode = if (it.mode == InteractionMode.BOX_SELECT) InteractionMode.COMMAND else InteractionMode.BOX_SELECT
                it.copy(mode = nextMode, buildGhost = null, rallyBuildingId = null, showBuildMenu = false)
            }
        }
    }

    fun toggleBuildMenu() {
        _uiState.update {
            val open = !it.showBuildMenu
            it.copy(
                showBuildMenu = open,
                mode = if (open) InteractionMode.COMMAND else it.mode,
                buildGhost = if (!open) null else it.buildGhost,
                rallyBuildingId = null,
            )
        }
    }

    fun startBuildGhost(type: BuildingType) {
        val cam = _uiState.value.camera
        val sx = sim.snapBuildCoord(type, cam.x, sim.worldWidth)
        val sy = sim.snapBuildCoord(type, cam.y, sim.worldHeight)
        val check = sim.checkBuildPlacement(type, sx, sy)
        _uiState.update {
            it.copy(
                mode = InteractionMode.BUILD_GHOST,
                showBuildMenu = false,
                rallyBuildingId = null,
                buildGhost = BuildGhostState(type, sx, sy, check.valid, check.reason),
            )
        }
        showToast("PLACING: ${type.displayName.uppercase()}")
    }

    fun moveBuildGhost(rawX: Float, rawY: Float) {
        val g = _uiState.value.buildGhost ?: return
        val sx = sim.snapBuildCoord(g.buildingType, rawX, sim.worldWidth)
        val sy = sim.snapBuildCoord(g.buildingType, rawY, sim.worldHeight)
        val check = sim.checkBuildPlacement(g.buildingType, sx, sy)
        _uiState.update {
            it.copy(buildGhost = g.copy(worldX = sx, worldY = sy, valid = check.valid, reason = check.reason))
        }
    }

    fun confirmBuildGhost() {
        val g = _uiState.value.buildGhost ?: return
        val placed = sim.placeBuilding(g.buildingType, g.worldX, g.worldY)
        if (placed == null) {
            val check = sim.checkBuildPlacement(g.buildingType, g.worldX, g.worldY)
            showToast(check.reason ?: "INVALID TILE")
            _uiState.update { it.copy(buildGhost = g.copy(valid = false, reason = check.reason)) }
            return
        }
        showToast("BUILT ${g.buildingType.displayName.uppercase()}")
        if (g.buildingType == BuildingType.WALL) {
            // Keep wall ghost active for fast barricade chaining
            val nextCheck = sim.checkBuildPlacement(g.buildingType, g.worldX + 32f, g.worldY)
            _uiState.update {
                it.copy(
                    snapshot = sim.snapshot(),
                    buildGhost = g.copy(
                        worldX = ArenaMath.clampAxis(g.worldX + 32f, sim.worldWidth, g.buildingType.radius + 16f),
                        valid = nextCheck.valid,
                        reason = nextCheck.reason,
                    ),
                )
            }
        } else {
            _uiState.update {
                it.copy(
                    snapshot = sim.snapshot(),
                    mode = InteractionMode.COMMAND,
                    buildGhost = null,
                )
            }
        }
    }

    fun cancelBuildGhost() {
        _uiState.update { it.copy(mode = InteractionMode.COMMAND, buildGhost = null) }
    }

    fun startSetRally(buildingId: Int) {
        _uiState.update {
            it.copy(mode = InteractionMode.SET_RALLY, rallyBuildingId = buildingId, buildGhost = null, showBuildMenu = false)
        }
        showToast("TAP MAP TO SET RALLY POINT")
    }

    fun queueUnit(buildingId: Int, spec: ProducibleUnitSpec) {
        val cap = spec.maxAllowed
        val ok = sim.queueUnit(buildingId, spec)
        val msg = when {
            ok -> "QUEUED ${spec.label.uppercase()}"
            cap != null && sim.countAliveAndQueued(spec.spriteId) >= cap -> "LIMIT: MAX $cap ${spec.label.uppercase()} [PH]"
            else -> "NEED SUPPLY/CREDITS OR HABITAT CAP"
        }
        showToast(msg)
        syncSnapshot()
    }

    fun cancelQueueItem(buildingId: Int, queueItemId: Int) {
        if (sim.cancelQueueItem(buildingId, queueItemId)) {
            showToast("REFUNDED")
        }
        syncSnapshot()
    }

    fun autoStaffBuildings() {
        val n = sim.autoAssignIdleStaff()
        showToast(if (n > 0) "STAFFED $n CIVILIAN(S)" else "NO IDLE CIVS OR OPEN SLOTS")
        syncSnapshot()
    }

    fun openSettingsDialog() {
        _uiState.update { it.copy(showSettingsDialog = true) }
    }

    fun closeSettingsDialog() {
        _uiState.update { it.copy(showSettingsDialog = false) }
    }

    fun setDeveloperMode(enabled: Boolean) {
        _uiState.update {
            if (enabled) {
                it.copy(developerModeEnabled = true)
            } else {
                // Immediately clear all debug overlays when Developer Mode is turned OFF
                it.copy(
                    developerModeEnabled = false,
                    showWrapGrid = false,
                    showEventLog = false,
                    lastTouchWorld = null,
                    currentFps = 0,
                )
            }
        }
    }

    fun toggleWrapGrid() {
        _uiState.update {
            if (!it.developerModeEnabled) it else it.copy(showWrapGrid = !it.showWrapGrid)
        }
    }

    fun toggleEventLog() {
        _uiState.update {
            if (!it.developerModeEnabled) it else it.copy(showEventLog = !it.showEventLog)
        }
    }

    fun onPlanetViewportSizeChanged(widthPx: Float, heightPx: Float) {
        if (widthPx <= 0f || heightPx <= 0f) return
        planetViewportW = widthPx
        planetViewportH = heightPx
        _uiState.update { it.copy(camera = clampPlanetCamera(it.camera)) }
    }

    private fun clampPlanetCamera(cam: CameraState): CameraState {
        val viewW = planetViewportW / cam.zoom
        val viewH = planetViewportH / cam.zoom
        return cam.copy(
            x = ArenaMath.clampCameraAxis(cam.x, viewW, sim.worldWidth),
            y = ArenaMath.clampCameraAxis(cam.y, viewH, sim.worldHeight),
        )
    }

    fun panCamera(deltaWorldX: Float, deltaWorldY: Float) {
        _uiState.update {
            it.copy(
                camera = clampPlanetCamera(
                    it.camera.copy(
                        x = it.camera.x + deltaWorldX,
                        y = it.camera.y + deltaWorldY,
                    ),
                ),
            )
        }
    }

    fun panSpaceCamera(deltaWorldX: Float, deltaWorldY: Float) {
        // LOCKED RULE (Bug 37): Space strategic layer IS WRAPPED
        _uiState.update {
            it.copy(
                spaceCameraX = WrapMath.wrap(it.spaceCameraX + deltaWorldX, SpaceCatalog.SPACE_WIDTH),
                spaceCameraY = WrapMath.wrap(it.spaceCameraY + deltaWorldY, SpaceCatalog.SPACE_HEIGHT),
            )
        }
    }

    fun resetSpaceCamera() {
        _uiState.update {
            it.copy(
                spaceCameraX = SpaceCatalog.SPACE_WIDTH * 0.5f,
                spaceCameraY = SpaceCatalog.SPACE_HEIGHT * 0.5f,
            )
        }
    }

    fun zoomCamera(factor: Float) {
        _uiState.update {
            it.copy(
                camera = clampPlanetCamera(
                    it.camera.copy(
                        zoom = (it.camera.zoom * factor).coerceIn(PlaceholderTuning.ZOOM_MIN, PlaceholderTuning.ZOOM_MAX),
                    ),
                ),
            )
        }
    }

    fun zoomIn() = zoomCamera(1.25f)

    fun zoomOut() = zoomCamera(0.80f)

    fun jumpToHq() {
        _uiState.update { it.copy(camera = clampPlanetCamera(it.camera.copy(x = sim.hqPos.first, y = sim.hqPos.second - 40f))) }
    }

    fun jumpToColony() {
        _uiState.update { it.copy(camera = clampPlanetCamera(it.camera.copy(x = sim.colonyPos.first, y = sim.colonyPos.second))) }
    }

    fun jumpToNest() {
        _uiState.update { it.copy(camera = clampPlanetCamera(it.camera.copy(x = sim.nestPos.first, y = sim.nestPos.second))) }
    }

    fun jumpCameraTo(wx: Float, wy: Float) {
        _uiState.update {
            it.copy(camera = clampPlanetCamera(it.camera.copy(x = wx, y = wy)))
        }
    }

    fun resetZoom() {
        _uiState.update { it.copy(camera = clampPlanetCamera(it.camera.copy(zoom = PlaceholderTuning.ZOOM_DEFAULT))) }
    }

    fun onMapTap(worldX: Float, worldY: Float) {
        val state = _uiState.value
        val wx = ArenaMath.clampAxis(worldX, sim.worldWidth, 0f)
        val wy = ArenaMath.clampAxis(worldY, sim.worldHeight, 0f)
        if (state.developerModeEnabled) {
            _uiState.update { it.copy(lastTouchWorld = wx to wy) }
        }

        when (state.mode) {
            InteractionMode.BUILD_GHOST -> {
                moveBuildGhost(wx, wy)
                return
            }
            InteractionMode.SET_RALLY -> {
                val bid = state.rallyBuildingId
                if (bid != null) {
                    sim.setRallyPoint(bid, wx, wy)
                    showToast("RALLY POINT SET")
                }
                _uiState.update { it.copy(mode = InteractionMode.COMMAND, rallyBuildingId = null, snapshot = sim.snapshot()) }
                return
            }
            InteractionMode.PATROL -> {
                if (sim.orderSelectedPatrol(wx, wy)) showToast("ORDER: PATROL SET")
                _uiState.update { it.copy(mode = InteractionMode.COMMAND, snapshot = sim.snapshot()) }
                return
            }
            InteractionMode.ORBITAL_SUPPORT -> {
                if (sim.orderOrbitalSupportAt(wx, wy)) {
                    showToast("ORBITAL SALVO INBOUND!")
                } else {
                    showToast("ORBITAL SUPPORT UNAVAILABLE")
                }
                _uiState.update { it.copy(mode = InteractionMode.COMMAND, snapshot = sim.snapshot()) }
                return
            }
            else -> Unit
        }

        val tol = (26f / state.camera.zoom).coerceIn(22f, 46f)
        val friendlyHit = sim.entities
            .filter { it.canPlayerSelect }
            .minByOrNull { ArenaMath.distance(wx, wy, it.x, it.y) }
            ?.takeIf { ArenaMath.distance(wx, wy, it.x, it.y) <= it.radius + tol }

        val hasSelectedMovable = sim.entities.any { it.selected && it.isMovablePlayerUnit }
        val hasSelectedCiv = sim.entities.any { it.selected && it.kind == com.example.game.sim.EntityKind.CIVILIAN }

        if (friendlyHit != null) {
            if (friendlyHit.isAnyPlayerBuilding && hasSelectedCiv) {
                sim.issueOrderAt(wx, wy, extraTapTolerance = tol)?.let(::showToast)
            } else {
                sim.selectAt(wx, wy, extraTapTolerance = tol)
                showToast("SELECTED ${friendlyHit.displayName.uppercase()}")
            }
        } else if (hasSelectedMovable) {
            sim.issueOrderAt(wx, wy, extraTapTolerance = tol)?.let(::showToast)
        } else {
            sim.clearSelection()
        }
        syncSnapshot()
    }

    fun onBoxSelect(wx1: Float, wy1: Float, wx2: Float, wy2: Float) {
        val count = sim.selectBox(wx1, wy1, wx2, wy2)
        showToast(if (count > 0) "SELECTED $count UNIT(S)" else "NO UNITS IN BOX")
        _uiState.update { it.copy(mode = InteractionMode.COMMAND, snapshot = sim.snapshot()) }
    }

    fun selectAllArmy() {
        sim.selectAllArmy()
        showToast("ARMY SELECTED")
        syncSnapshot()
    }

    fun selectAllCivilians() {
        sim.selectAllCivilians()
        showToast("CIVILIANS SELECTED")
        syncSnapshot()
    }

    fun orderClaimNearest() {
        if (sim.orderSelectedClaimNearest()) showToast("ORDER: CLAIM NEAREST")
        syncSnapshot()
    }

    fun orderAttackNest() {
        if (_uiState.value.viewLayer == ViewLayer.SPACE) {
            if (sim.orderSpaceAttackNearest()) showToast("FLEET: ATTACK NEAREST")
            syncSnapshot()
        } else {
            if (sim.orderSelectedAttackNest()) showToast("ORDER: ATTACK NEST")
            syncSnapshot()
        }
    }

    fun orderHold() {
        if (_uiState.value.viewLayer == ViewLayer.SPACE) {
            if (sim.orderSpaceHold()) showToast("FLEET: HOLD")
            syncSnapshot()
        } else {
            sim.orderSelectedHold()
            showToast("ORDER: HOLD")
            syncSnapshot()
        }
    }

    private fun showToast(msg: String) {
        toastTtl = 1.9f
        _uiState.update { it.copy(orderToast = msg, orderToastTick = it.orderToastTick + 1) }
    }

    private fun syncSnapshot() {
        _uiState.update { it.copy(snapshot = sim.snapshot()) }
    }
}
