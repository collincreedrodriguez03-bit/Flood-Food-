package com.example.game

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.game.render.SpaceControlsMath
import com.example.game.render.ViewportMath
import com.example.game.sim.ArenaMath
import com.example.game.sim.BuildInfo
import com.example.game.sim.BuildGhostState
import com.example.game.sim.BuildingType
import com.example.game.sim.Faction
import com.example.game.sim.GamePhase
import com.example.game.sim.GameSimulation
import com.example.game.sim.InteractionMode
import com.example.game.sim.OrbitalOrderResult
import com.example.game.sim.PlaceholderTuning
import com.example.game.sim.ProducibleUnitSpec
import com.example.game.sim.SafeSaveWriter
import com.example.game.sim.SimSnapshot
import com.example.game.sim.SpaceActorKind
import com.example.game.sim.SpaceCatalog
import com.example.game.sim.WrapMath
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.File
import kotlin.random.Random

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
    val spaceZoom: Float = SpaceControlsMath.SPACE_ZOOM_DEFAULT, // Build 1.0.27: wrapped Space zoom [PH]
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
    val showEventLog: Boolean = false, // BUG 16: collapsible Event Log drawer, closed by default
    val lastTouchWorld: Pair<Float, Float>? = null, // Developer-only diagnostic
    val currentFps: Int = 0, // Developer-only diagnostic
    val orderToast: String? = null,
    val orderToastTick: Int = 0,
    val transitionAlpha: Float = 0f,
    val transitionTitle: String? = null,
    val transitionSubtitle: String? = null,
    // Bug 44: Orbital Salvo targeting timeout/reticle & crash recovery notice
    val orbitalTargetingRemainingSec: Float = 0f,
    val orbitalPreviewWorld: Pair<Float, Float>? = null,
    val crashRecoveryNotice: String? = null,
    // Build 1.0.16/1.0.25: separate manual save and background autosave availability
    val hasSaveGame: Boolean = false,
    val hasAutosave: Boolean = false,
    // Build 1.0.24: unsaved-progress confirmation when leaving active/paused match to menu
    val showExitConfirmDialog: Boolean = false,
    // Build 1.0.25 (Item 2): unsaved-progress confirmation when restarting from Pause
    val showRetryConfirmDialog: Boolean = false,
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

    @Volatile
    private var toastTtl = 0f
    private var isTransitioning = false
    private var fpsFrameCount = 0
    private var fpsAccumSec = 0f
    private var planetViewportW = 1920f
    private var planetViewportH = 1080f
    private var manualSaveFile: File? = null
    private var autosaveFile: File? = null
    private var simAccumulatorSec = 0f
    private var isAppInForeground = true
    private var resetFrameClock = false
    private var autosavedThisPauseCycle = false
    private val saveMutex = Mutex()
    private var pendingSaveJob: Job? = null
    private var simLoopJob: Job? = null
    private var lastFrameNs: Long? = null
    private var retryCommitInProgress = false
    internal var clockNanos: () -> Long = System::nanoTime
    internal var saveDispatcher: CoroutineDispatcher = Dispatchers.IO

    internal fun isSimLoopActiveForTest(): Boolean = simLoopJob?.isActive == true

    private fun startSimLoop() {
        val state = _uiState.value
        val shouldRun = isAppInForeground &&
            state.screen == AppScreen.GAME &&
            sim.phase == GamePhase.PLAYING &&
            !state.showSettingsDialog &&
            !state.showExitConfirmDialog &&
            !state.showRetryConfirmDialog &&
            !isTransitioning
        if (!shouldRun) {
            stopSimLoop()
            return
        }
        if (simLoopJob?.isActive == true) return
        simAccumulatorSec = 0f
        lastFrameNs = null
        resetFrameClock = true
        simLoopJob = viewModelScope.launch {
            while (true) {
                delay(16L)
                stepFrame(clockNanos())
            }
        }
    }

    private fun stopSimLoop() {
        simLoopJob?.cancel()
        simLoopJob = null
        simAccumulatorSec = 0f
        lastFrameNs = null
        resetFrameClock = true
    }

    override fun onCleared() {
        stopSimLoop()
        super.onCleared()
    }

    /**
     * Build 1.0.26: Shared deterministic frame stepper used by both the live coroutine loop
     * and automated lifecycle tests. Strictly freezes simulation, timers, and catch-up ticks
     * whenever backgrounded, paused in foreground, or covered by a blocking dialog.
     */
    internal fun stepFrame(nowNs: Long) {
        val state = _uiState.value
        val canAdvance = isAppInForeground &&
            state.screen == AppScreen.GAME &&
            sim.phase == GamePhase.PLAYING &&
            !state.showSettingsDialog &&
            !state.showExitConfirmDialog &&
            !state.showRetryConfirmDialog &&
            !isTransitioning
        if (!canAdvance) {
            lastFrameNs = nowNs
            simAccumulatorSec = 0f
            resetFrameClock = true
            return
        }

        val prev = lastFrameNs
        if (prev == null || resetFrameClock || nowNs <= prev) {
            lastFrameNs = nowNs
            resetFrameClock = false
            simAccumulatorSec = 0f
            return
        }

        val rawDt = ((nowNs - prev) / 1_000_000_000f).coerceIn(0f, 0.05f)
        lastFrameNs = nowNs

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

        // Bug 44: Auto-timeout Orbital Salvo targeting ONLY while actively playing in foreground
        if (state.mode == InteractionMode.ORBITAL_SUPPORT && state.orbitalTargetingRemainingSec > 0f) {
            val remaining = state.orbitalTargetingRemainingSec - rawDt
            if (remaining <= 0f) {
                _uiState.update {
                    it.copy(
                        mode = InteractionMode.COMMAND,
                        orbitalTargetingRemainingSec = 0f,
                        orbitalPreviewWorld = null,
                    )
                }
                showToast("ORBITAL TARGETING TIMED OUT [PH]")
            } else {
                _uiState.update { it.copy(orbitalTargetingRemainingSec = remaining) }
            }
        }

        try {
            // Build 1.0.16 fixed-timestep simulation accumulator independent of frame rate
            simAccumulatorSec += rawDt * state.speedMultiplier
            var steps = 0
            while (simAccumulatorSec >= PlaceholderTuning.FIXED_TIMESTEP_SEC &&
                steps < PlaceholderTuning.MAX_SUBSTEPS_PER_FRAME
            ) {
                sim.tick(PlaceholderTuning.FIXED_TIMESTEP_SEC)
                simAccumulatorSec -= PlaceholderTuning.FIXED_TIMESTEP_SEC
                steps++
            }
            if (steps > 0) {
                val refreshedGhost = state.buildGhost?.let { g ->
                    val check = sim.checkBuildPlacement(g.buildingType, g.worldX, g.worldY)
                    g.copy(valid = check.valid, reason = check.reason)
                }
                _uiState.update { it.copy(snapshot = sim.snapshot(), buildGhost = refreshedGhost) }
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            stopSimLoop()
            recordCrashGuard("sim_tick", t)
            try {
                if (sim.phase == GamePhase.PLAYING) sim.pauseGame()
            } catch (pauseErr: Throwable) {
                Log.e("FloodFoodCrashGuard", "Pause fallback failed after sim_tick error", pauseErr)
            }
            _uiState.update {
                it.copy(
                    mode = InteractionMode.COMMAND,
                    spaceMode = InteractionMode.COMMAND,
                    buildGhost = null,
                    orbitalTargetingRemainingSec = 0f,
                    orbitalPreviewWorld = null,
                    crashRecoveryNotice = "Recovered from error (${t.javaClass.simpleName}). Paused safely.",
                    snapshot = runCatching { sim.snapshot() }
                        .onFailure { snapErr -> Log.e("FloodFoodCrashGuard", "Snapshot fallback failed", snapErr) }
                        .getOrDefault(it.snapshot),
                )
            }
        }
    }

    private fun recordCrashGuard(source: String, t: Throwable) {
        runCatching {
            Log.e("FloodFoodCrashGuard", "${BuildInfo.displayVersion} error in $source", t)
        }
        showToast("SAFE RECOVERY: $source (${t.javaClass.simpleName})")
    }

    private fun safeSimCall(source: String, block: () -> Unit) {
        try {
            block()
        } catch (t: Throwable) {
            recordCrashGuard(source, t)
            runCatching { syncSnapshot() }
        }
    }

    fun attachSaveDirectory(dir: File) {
        val manual = File(dir, MANUAL_SAVE_FILE_NAME)
        val auto = File(dir, AUTOSAVE_FILE_NAME)
        manualSaveFile = manual
        autosaveFile = auto
        _uiState.update {
            it.copy(
                hasSaveGame = manual.exists() && manual.length() > 0L,
                hasAutosave = auto.exists() && auto.length() > 0L,
            )
        }
    }

    /** Manual save (Pause -> SAVE GAME). Never touches autosave file. Writes atomically off main thread. */
    fun saveGame(): Boolean {
        val file = manualSaveFile ?: run {
            showToast("SAVE UNAVAILABLE (NO STORAGE DIR)")
            return false
        }
        return enqueueAtomicSave(file = file, isManual = true, showFeedback = true)
    }

    /** Background autosave. Writes ONLY to separate autosave file — NEVER overwrites manual save. */
    private fun autosaveToSeparateSlot(): Boolean {
        val file = autosaveFile ?: return false
        return enqueueAtomicSave(file = file, isManual = false, showFeedback = false)
    }

    private fun enqueueAtomicSave(file: File, isManual: Boolean, showFeedback: Boolean): Boolean {
        val json = try {
            sim.saveToJson()
        } catch (t: Throwable) {
            recordCrashGuard(if (isManual) "save_game" else "autosave", t)
            if (showFeedback) {
                _uiState.update { it.copy(crashRecoveryNotice = "Save failed: ${t.message ?: t.javaClass.simpleName}") }
            }
            return false
        }
        val seedSnapshot = sim.worldSeed
        val previousJob = pendingSaveJob
        pendingSaveJob = viewModelScope.launch(saveDispatcher) {
            previousJob?.join()
            try {
                saveMutex.withLock {
                    SafeSaveWriter.writeAtomic(file, json)
                }
                _uiState.update {
                    if (isManual) it.copy(hasSaveGame = true) else it.copy(hasAutosave = true)
                }
                if (showFeedback) showToast("GAME SAVED (SEED $seedSnapshot)")
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                recordCrashGuard(if (isManual) "save_game" else "autosave", t)
                if (showFeedback) {
                    _uiState.update { it.copy(crashRecoveryNotice = "Save failed: ${t.message ?: t.javaClass.simpleName}") }
                }
            }
        }
        return true
    }

    /** Awaits any in-flight background save write (used by tests for deterministic verification). */
    suspend fun flushPendingSaves() {
        pendingSaveJob?.join()
    }

    /**
     * Build 1.0.24 / 1.0.25: Immediately pauses an active match when the app loses foreground
     * (onPause / onStop / onWindowFocusChanged(false) — covers Home, recents/app-switch, and
     * split-screen/multi-window), zeroes accumulated frame time, and writes at most one
     * autosave per pause cycle to the SEPARATE autosave slot so manual saves stay untouched.
     */
    fun onAppBackgrounded(triggerAutosave: Boolean = true) {
        isAppInForeground = false
        stopSimLoop()
        if (_uiState.value.screen != AppScreen.GAME) return
        val wasPlaying = sim.phase == GamePhase.PLAYING
        if (wasPlaying) {
            sim.pauseGame()
        }
        if (triggerAutosave && !autosavedThisPauseCycle && sim.phase == GamePhase.PAUSED && autosaveFile != null) {
            autosavedThisPauseCycle = true
            autosaveToSeparateSlot()
        }
        syncSnapshot()
    }

    /**
     * Build 1.0.25/1.0.26: Restores foreground flag and resets frame clock WITHOUT auto-resuming.
     * Returning to the app always shows the paused match until the player taps Resume.
     */
    fun onAppResumed() {
        isAppInForeground = true
        simAccumulatorSec = 0f
        lastFrameNs = null
        resetFrameClock = true
        if (_uiState.value.screen == AppScreen.GAME && sim.phase == GamePhase.PLAYING) {
            startSimLoop()
        } else {
            stopSimLoop()
        }
        syncSnapshot()
    }

    fun continueGame() {
        val manual = manualSaveFile
        val auto = autosaveFile
        val target = when {
            manual != null && manual.exists() && manual.length() > 0L -> manual
            auto != null && auto.exists() && auto.length() > 0L -> auto
            else -> null
        } ?: run {
            _uiState.update { it.copy(hasSaveGame = false, hasAutosave = false) }
            showToast("NO SAVE FILE FOUND")
            return
        }
        loadFromSaveFile(target, label = if (target == manual) "LOADED SAVE" else "LOADED AUTOSAVE")
    }

    fun continueAutosave() {
        val auto = autosaveFile ?: return
        if (!auto.exists() || auto.length() == 0L) {
            _uiState.update { it.copy(hasAutosave = false) }
            showToast("NO AUTOSAVE FOUND")
            return
        }
        loadFromSaveFile(auto, label = "LOADED AUTOSAVE")
    }

    private fun loadFromSaveFile(file: File, label: String) {
        try {
            val json = file.readText()
            sim.loadFromJson(json)
            simAccumulatorSec = 0f
            resetFrameClock = true
            autosavedThisPauseCycle = false
            _uiState.update {
                it.copy(
                    screen = AppScreen.GAME,
                    previousScreen = AppScreen.MENU,
                    viewLayer = ViewLayer.PLANET,
                    snapshot = sim.snapshot(),
                    camera = clampPlanetCamera(CameraState(x = sim.hqPos.first + 95f, y = sim.hqPos.second - 95f, zoom = PlaceholderTuning.ZOOM_DEFAULT)),
                    mode = InteractionMode.COMMAND,
                    spaceMode = InteractionMode.COMMAND,
                    showBuildMenu = false,
                    buildGhost = null,
                    rallyBuildingId = null,
                    showEventLog = false,
                    showExitConfirmDialog = false,
                    showRetryConfirmDialog = false,
                    orbitalTargetingRemainingSec = 0f,
                    orbitalPreviewWorld = null,
                    crashRecoveryNotice = null,
                )
            }
            showToast("$label (SEED ${sim.worldSeed})")
            if (sim.phase == GamePhase.PLAYING && isAppInForeground) {
                startSimLoop()
            } else {
                stopSimLoop()
            }
        } catch (t: Throwable) {
            recordCrashGuard("load_game", t)
            _uiState.update {
                it.copy(crashRecoveryNotice = "Save load failed: ${t.message ?: t.javaClass.simpleName}")
            }
        }
    }

    fun startSlice1() {
        stopSimLoop()
        isAppInForeground = true
        autosavedThisPauseCycle = false
        sim.reset(startPlaying = true, newSeed = Random.nextInt(100_000, 999_999))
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
                showSettingsDialog = false,
                showEventLog = false,
                showExitConfirmDialog = false,
                showRetryConfirmDialog = false,
                orderToast = null,
                transitionAlpha = 0f,
                transitionTitle = null,
                transitionSubtitle = null,
                orbitalTargetingRemainingSec = 0f,
                orbitalPreviewWorld = null,
                crashRecoveryNotice = null,
            )
        }
        startSimLoop()
    }

    private fun isGameplayInputAllowed(): Boolean {
        val s = _uiState.value
        return s.screen == AppScreen.GAME &&
            sim.phase == GamePhase.PLAYING &&
            !s.showSettingsDialog &&
            !s.showExitConfirmDialog &&
            !s.showRetryConfirmDialog &&
            !isTransitioning
    }

    companion object {
        const val MANUAL_SAVE_FILE_NAME = "flood_food_save_v1.json"
        const val AUTOSAVE_FILE_NAME = "flood_food_autosave_v1.json"
    }

    fun toggleSpaceView() {
        if (!isGameplayInputAllowed()) return
        // LOCKED RULE: viewing space / 4-world strategic layer is ALWAYS available during active play!
        _uiState.update {
            val next = if (it.viewLayer == ViewLayer.PLANET) ViewLayer.SPACE else ViewLayer.PLANET
            it.copy(
                viewLayer = next,
                showBuildMenu = false,
                showSpaceDestPanel = false,
                buildGhost = null,
                rallyBuildingId = null,
                mode = InteractionMode.COMMAND,
                spaceMode = InteractionMode.COMMAND,
                orbitalTargetingRemainingSec = 0f,
                orbitalPreviewWorld = null,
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
        if (!isGameplayInputAllowed()) return
        _uiState.update { it.copy(showSpaceDestPanel = !it.showSpaceDestPanel) }
    }

    fun collapseSpaceDestPanel() {
        _uiState.update { it.copy(showSpaceDestPanel = false) }
    }

    fun closeSpaceDestPanel() {
        // Build 1.0.27: Close/collapse keeps selectedLocationId highlighted and selected.
        _uiState.update { it.copy(showSpaceDestPanel = false) }
    }

    fun selectSpaceLocation(locationId: String) {
        if (!isGameplayInputAllowed()) return
        sim.selectStrategicLocation(locationId)
        // Build 1.0.27: Selecting a planet starts panel collapsed so center map stays open.
        _uiState.update { it.copy(showSpaceDestPanel = false, snapshot = sim.snapshot()) }
    }

    /**
     * Build 1.0.27: Primary screen-space Space tap entry point.
     * - Hit-tests friendly (and enemy) ships using a strict 48.dp diameter invisible target
     *   in screen space with camera pan + zoom applied.
     * - Empty taps beyond every target never snap to a distant ship.
     * - Fleet selected + tap planet = travel/engage order, destination highlighted, panel stays collapsed.
     * - No fleet selected + tap planet = inspect only (panel collapsed), no order issued.
     */
    fun onSpaceTapScreen(
        screenX: Float,
        screenY: Float,
        canvasWidth: Float,
        canvasHeight: Float,
        density: Float,
    ) = safeSimCall("space_tap_screen") {
        if (!isGameplayInputAllowed()) return@safeSimCall
        if (!screenX.isFinite() || !screenY.isFinite() || canvasWidth <= 0f || canvasHeight <= 0f) {
            return@safeSimCall
        }
        val state = _uiState.value
        val vp = ViewportMath.computeSpaceViewport(
            canvasWidth = canvasWidth,
            canvasHeight = canvasHeight,
            worldWidth = SpaceCatalog.SPACE_WIDTH,
            worldHeight = SpaceCatalog.SPACE_HEIGHT,
            cameraX = state.spaceCameraX,
            cameraY = state.spaceCameraY,
            zoom = state.spaceZoom,
        )
        val wx = vp.screenToWorldX(screenX)
        val wy = vp.screenToWorldY(screenY)
        if (state.developerModeEnabled) {
            _uiState.update { it.copy(lastTouchWorld = wx to wy) }
        }

        when (state.spaceMode) {
            InteractionMode.PATROL -> {
                if (sim.orderSpacePatrol(wx, wy)) {
                    showToast("FLEET: PATROL SET" + (sim.lockedConvoyReasonForSelected()?.let { " ($it)" } ?: ""))
                } else {
                    sim.lockedConvoyReasonForSelected()?.let(::showToast)
                }
                _uiState.update { it.copy(spaceMode = InteractionMode.COMMAND, snapshot = sim.snapshot()) }
                return@safeSimCall
            }
            InteractionMode.SET_RALLY -> {
                val locId = sim.selectedLocationId ?: sim.activeLocationId
                if (sim.setSpaceRallyPoint(locId, wx, wy)) showToast("ORBIT RALLY SET")
                _uiState.update { it.copy(spaceMode = InteractionMode.COMMAND, snapshot = sim.snapshot()) }
                return@safeSimCall
            }
            else -> Unit
        }

        val hitFriendlyId = SpaceControlsMath.findHitShipId(
            actors = sim.spaceActors,
            screenX = screenX,
            screenY = screenY,
            viewport = vp,
            density = density,
            faction = Faction.UNSC,
        )
        val hasSelectedShips = sim.spaceActors.any { it.alive && it.faction == Faction.UNSC && it.selected }

        if (hitFriendlyId != null) {
            val friendlyShip = sim.spaceActors.firstOrNull { it.id == hitFriendlyId && it.alive && it.faction == Faction.UNSC }
            if (friendlyShip != null) {
                if (hasSelectedShips && !friendlyShip.selected &&
                    friendlyShip.kind == SpaceActorKind.UNSC_TRANSPORT &&
                    sim.spaceActors.any { it.alive && it.selected && it.kind == SpaceActorKind.UNSC_ESCORT }
                ) {
                    if (sim.orderSpaceEscort(friendlyShip.id)) showToast("ESCORTING ${friendlyShip.label.uppercase()}")
                } else {
                    sim.selectSpaceActorById(friendlyShip.id)
                    showToast("SELECTED ${friendlyShip.label.uppercase()}")
                }
                syncSnapshot()
                return@safeSimCall
            }
        }

        if (hasSelectedShips) {
            val hitEnemyId = SpaceControlsMath.findHitShipId(
                actors = sim.spaceActors,
                screenX = screenX,
                screenY = screenY,
                viewport = vp,
                density = density,
                faction = Faction.FLOOD,
                onlyDetected = true,
            )
            if (hitEnemyId != null) {
                sim.issueSpaceOrderAtEnemy(hitEnemyId)?.let(::showToast)
                syncSnapshot()
                return@safeSimCall
            }
        }

        val tappedWorld = sim.strategicLocations
            .minByOrNull { WrapMath.distance(wx, wy, it.x, it.y, SpaceCatalog.SPACE_WIDTH, SpaceCatalog.SPACE_HEIGHT) }
            ?.takeIf { WrapMath.distance(wx, wy, it.x, it.y, SpaceCatalog.SPACE_WIDTH, SpaceCatalog.SPACE_HEIGHT) <= SpaceControlsMath.PLANET_HIT_RADIUS_WORLD }

        if (hasSelectedShips) {
            sim.issueSpaceOrderAt(wx, wy, extraTapTolerance = 38f)?.let(::showToast)
            if (tappedWorld != null) {
                // Travel order issued; keep destination highlighted and panel collapsed so route+ETA stay visible.
                _uiState.update { it.copy(showSpaceDestPanel = false, snapshot = sim.snapshot()) }
                return@safeSimCall
            }
        } else if (tappedWorld != null) {
            // Inspect only — no fleet order, panel starts collapsed.
            sim.selectStrategicLocation(tappedWorld.id)
            _uiState.update { it.copy(showSpaceDestPanel = false, snapshot = sim.snapshot()) }
            return@safeSimCall
        } else {
            sim.clearSpaceSelection()
            _uiState.update { it.copy(showSpaceDestPanel = false, snapshot = sim.snapshot()) }
            return@safeSimCall
        }
        syncSnapshot()
    }

    fun onSpaceTap(worldX: Float, worldY: Float) = safeSimCall("space_tap") {
        if (!isGameplayInputAllowed()) return@safeSimCall
        val state = _uiState.value
        val wx = WrapMath.wrap(worldX, SpaceCatalog.SPACE_WIDTH)
        val wy = WrapMath.wrap(worldY, SpaceCatalog.SPACE_HEIGHT)
        if (state.developerModeEnabled) {
            _uiState.update { it.copy(lastTouchWorld = wx to wy) }
        }

        when (state.spaceMode) {
            InteractionMode.PATROL -> {
                if (sim.orderSpacePatrol(wx, wy)) {
                    showToast("FLEET: PATROL SET" + (sim.lockedConvoyReasonForSelected()?.let { " ($it)" } ?: ""))
                } else {
                    sim.lockedConvoyReasonForSelected()?.let(::showToast)
                }
                _uiState.update { it.copy(spaceMode = InteractionMode.COMMAND, snapshot = sim.snapshot()) }
                return@safeSimCall
            }
            InteractionMode.SET_RALLY -> {
                val locId = sim.selectedLocationId ?: sim.activeLocationId
                if (sim.setSpaceRallyPoint(locId, wx, wy)) showToast("ORBIT RALLY SET")
                _uiState.update { it.copy(spaceMode = InteractionMode.COMMAND, snapshot = sim.snapshot()) }
                return@safeSimCall
            }
            else -> Unit
        }

        val friendlyShip = sim.spaceActors
            .filter { it.alive && it.faction == Faction.UNSC }
            .minByOrNull { WrapMath.distance(wx, wy, it.x, it.y, SpaceCatalog.SPACE_WIDTH, SpaceCatalog.SPACE_HEIGHT) }
            ?.takeIf { WrapMath.distance(wx, wy, it.x, it.y, SpaceCatalog.SPACE_WIDTH, SpaceCatalog.SPACE_HEIGHT) <= it.radius + 36f }

        val hasSelectedShips = sim.spaceActors.any { it.alive && it.faction == Faction.UNSC && it.selected }

        if (friendlyShip != null) {
            if (hasSelectedShips && !friendlyShip.selected && friendlyShip.kind == SpaceActorKind.UNSC_TRANSPORT &&
                sim.spaceActors.any { it.selected && it.kind == SpaceActorKind.UNSC_ESCORT }
            ) {
                if (sim.orderSpaceEscort(friendlyShip.id)) showToast("ESCORTING ${friendlyShip.label.uppercase()}")
            } else {
                sim.selectSpaceActorById(friendlyShip.id)
                showToast("SELECTED ${friendlyShip.label.uppercase()}")
            }
            syncSnapshot()
            return@safeSimCall
        }

        val tappedWorld = sim.strategicLocations
            .minByOrNull { WrapMath.distance(wx, wy, it.x, it.y, SpaceCatalog.SPACE_WIDTH, SpaceCatalog.SPACE_HEIGHT) }
            ?.takeIf { WrapMath.distance(wx, wy, it.x, it.y, SpaceCatalog.SPACE_WIDTH, SpaceCatalog.SPACE_HEIGHT) <= SpaceControlsMath.PLANET_HIT_RADIUS_WORLD }

        if (hasSelectedShips) {
            sim.issueSpaceOrderAt(wx, wy, extraTapTolerance = 38f)?.let(::showToast)
            if (tappedWorld != null) {
                _uiState.update { it.copy(showSpaceDestPanel = false, snapshot = sim.snapshot()) }
                return@safeSimCall
            }
        } else if (tappedWorld != null) {
            sim.selectStrategicLocation(tappedWorld.id)
            _uiState.update { it.copy(showSpaceDestPanel = false, snapshot = sim.snapshot()) }
            return@safeSimCall
        } else {
            sim.clearSpaceSelection()
            _uiState.update { it.copy(showSpaceDestPanel = false, snapshot = sim.snapshot()) }
            return@safeSimCall
        }
        syncSnapshot()
    }

    fun onSpaceBoxSelect(wx1: Float, wy1: Float, wx2: Float, wy2: Float) = safeSimCall("space_box_select") {
        if (!isGameplayInputAllowed()) return@safeSimCall
        val count = sim.selectSpaceBox(wx1, wy1, wx2, wy2)
        showToast(if (count > 0) "SELECTED $count SHIP(S)" else "NO SHIPS IN BOX")
        _uiState.update { it.copy(spaceMode = InteractionMode.COMMAND, snapshot = sim.snapshot()) }
    }

    fun selectAllSpaceFleet() {
        if (!isGameplayInputAllowed()) return
        val n = sim.selectAllSpaceFleet()
        showToast(if (n > 0) "FLEET SELECTED ($n)" else "NO SHIPS IN ORBIT")
        syncSnapshot()
    }

    fun startSetSpaceRally() {
        if (!isGameplayInputAllowed()) return
        _uiState.update { it.copy(spaceMode = InteractionMode.SET_RALLY, showSpaceDestPanel = false) }
        showToast("TAP SPACE TO SET ORBIT RALLY")
    }

    fun clearCurrentSelection() {
        if (!isGameplayInputAllowed()) return
        if (_uiState.value.viewLayer == ViewLayer.SPACE) {
            sim.clearSpaceSelection()
        } else {
            sim.clearSelection()
        }
        _uiState.update { it.copy(mode = InteractionMode.COMMAND, spaceMode = InteractionMode.COMMAND, snapshot = sim.snapshot()) }
    }

    fun selectGroup(group: Int) {
        if (!isGameplayInputAllowed()) return
        val count = if (_uiState.value.viewLayer == ViewLayer.SPACE) {
            sim.selectSpaceGroup(group)
        } else {
            sim.selectControlGroup(group)
        }
        showToast(if (count > 0) "GROUP $group ($count)" else "GROUP $group EMPTY")
        syncSnapshot()
    }

    fun assignGroup(group: Int) {
        if (!isGameplayInputAllowed()) return
        val count = if (_uiState.value.viewLayer == ViewLayer.SPACE) {
            sim.assignSpaceControlGroup(group)
        } else {
            sim.assignControlGroup(group)
        }
        showToast(if (count > 0) "SET GROUP $group ($count)" else "SELECT UNITS FIRST")
        syncSnapshot()
    }

    fun togglePatrolMode() {
        if (!isGameplayInputAllowed()) return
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
        safeSimCall("toggle_orbital") {
            if (!isGameplayInputAllowed()) return@safeSimCall
            val state = _uiState.value
            if (state.mode == InteractionMode.ORBITAL_SUPPORT) {
                cancelOrbitalSupportMode()
                return@safeSimCall
            }
            val snap = sim.snapshot()
            if (!snap.hasSpaceFleet) {
                showToast("NO FLEET IN ORBIT — 0 SHIPS ALIVE [PH]")
                return@safeSimCall
            }
            if (!snap.hasFleetAtActiveSector) {
                showToast("NO FLEET AT ${snap.activeSectorName.uppercase()} — FLY FLEET TO ORBIT FIRST")
                return@safeSimCall
            }
            if (!snap.orbitalSupportReady) {
                val sec = kotlin.math.ceil(snap.orbitalSupportCooldownSec).toInt().coerceAtLeast(1)
                showToast("ORBITAL COOLDOWN ${sec}s [PH]")
                return@safeSimCall
            }
            // Works with ANY or NO unit selected!
            _uiState.update {
                it.copy(
                    mode = InteractionMode.ORBITAL_SUPPORT,
                    buildGhost = null,
                    showBuildMenu = false,
                    orbitalTargetingRemainingSec = PlaceholderTuning.ORBITAL_SUPPORT_TIMEOUT_SEC,
                    orbitalPreviewWorld = it.camera.x to it.camera.y,
                )
            }
            showToast("ORBITAL READY — TAP ARENA TO FIRE [PH]")
        }
    }

    fun cancelOrbitalSupportMode(reason: String = "ORBITAL TARGETING CANCELED") {
        if (!isGameplayInputAllowed()) return
        _uiState.update {
            it.copy(
                mode = if (it.mode == InteractionMode.ORBITAL_SUPPORT) InteractionMode.COMMAND else it.mode,
                orbitalTargetingRemainingSec = 0f,
                orbitalPreviewWorld = null,
            )
        }
        showToast(reason)
    }

    fun dismissCrashNotice() {
        _uiState.update { it.copy(crashRecoveryNotice = null) }
    }

    fun orderEmbarkToTransport() {
        safeSimCall("embark_order") {
            if (!isGameplayInputAllowed()) return@safeSimCall
            val msg = sim.orderSelectedEmbark()
            showToast(msg)
            syncSnapshot()
        }
    }

    fun unloadSelectedTransport() {
        safeSimCall("unload_transport") {
            if (!isGameplayInputAllowed()) return@safeSimCall
            val transportId = sim.snapshot().selectedTransport?.entityId ?: sim.findTransport()?.id
            if (transportId == null) {
                showToast("NO TRANSPORT SELECTED")
                return@safeSimCall
            }
            val count = sim.unloadTransportCargo(transportId)
            showToast(if (count > 0) "UNLOADED $count UNIT(S)" else "CARGO HOLD EMPTY")
            syncSnapshot()
        }
    }

    fun liftSelectedTransportToOrbit() {
        safeSimCall("lift_to_orbit") {
            if (!isGameplayInputAllowed()) return@safeSimCall
            val transportId = sim.snapshot().selectedTransport?.entityId ?: sim.findTransport()?.id
            if (transportId == null) {
                showToast("NO DROPSHIP TRANSPORT TO LIFT")
                return@safeSimCall
            }
            val ok = sim.liftTransportToOrbit(transportId)
            showToast(if (ok) "DROPSHIP LIFTED TO ORBIT" else "LIFT TO ORBIT FAILED")
            syncSnapshot()
        }
    }

    fun landTransportFromSpace(spaceActorId: Int? = null) {
        safeSimCall("land_transport") {
            if (!isGameplayInputAllowed()) return@safeSimCall
            val result = sim.landSpaceTransportWithResult(spaceActorId)
            if (result.ok) {
                _uiState.update {
                    it.copy(
                        viewLayer = ViewLayer.PLANET,
                        spaceMode = InteractionMode.COMMAND,
                        mode = InteractionMode.COMMAND,
                        camera = clampPlanetCamera(CameraState(x = sim.hqPos.first - 20f, y = sim.hqPos.second - 90f, zoom = it.camera.zoom)),
                        snapshot = sim.snapshot(),
                    )
                }
                showToast(result.reason)
            } else {
                showToast(result.reason)
                syncSnapshot()
            }
        }
    }

    fun toggleAirDockSelected() {
        safeSimCall("toggle_air_dock") {
            if (!isGameplayInputAllowed()) return@safeSimCall
            val id = sim.snapshot().selectedTransport?.entityId ?: sim.entities.firstOrNull { it.selected && it.isAirUnit() }?.id
            if (id != null && sim.toggleAirDock(id)) {
                val docked = sim.entities.firstOrNull { it.id == id }?.isAirDocked == true
                showToast(if (docked) "AIR UNIT: DOCKED" else "AIR UNIT: HOVERING")
                syncSnapshot()
            } else {
                showToast("SELECT AN AIR UNIT FIRST")
            }
        }
    }

    fun orderEscort() {
        if (!isGameplayInputAllowed()) return
        if (_uiState.value.viewLayer == ViewLayer.SPACE) {
            val ok = sim.orderSpaceEscort()
            val lockedMsg = sim.lockedConvoyReasonForSelected()
            showToast(
                when {
                    ok && lockedMsg != null -> "ORDER: ESCORT ($lockedMsg)"
                    ok -> "ORDER: ESCORT"
                    lockedMsg != null -> lockedMsg
                    else -> "NEED ANOTHER ALLY TO ESCORT"
                },
            )
        } else {
            val ok = sim.orderSelectedEscort()
            showToast(if (ok) "ORDER: ESCORT" else "NEED ANOTHER ALLY TO ESCORT")
        }
        syncSnapshot()
    }

    fun orderDockOrClaim() {
        if (!isGameplayInputAllowed()) return
        if (_uiState.value.viewLayer == ViewLayer.SPACE) {
            val targetId = sim.selectedLocationId ?: sim.activeLocationId
            val ok = sim.orderSpaceDockAt(targetId)
            val lockedMsg = sim.lockedConvoyReasonForSelected()
            when {
                ok && lockedMsg != null -> showToast("FLEET: DOCK AT WORLD ($lockedMsg)")
                ok -> showToast("FLEET: DOCK AT WORLD")
                lockedMsg != null -> showToast(lockedMsg)
            }
            syncSnapshot()
        } else {
            orderClaimNearest()
        }
    }

    fun sendFleetStrike(locationId: String) {
        if (!isGameplayInputAllowed()) return
        val result = sim.sendFleetStrikeWithResult(locationId)
        showToast(result.reason)
        syncSnapshot()
    }

    fun sendTransportConvoy(locationId: String) {
        if (!isGameplayInputAllowed()) return
        val result = sim.sendTransportConvoyWithResult(locationId)
        showToast(result.reason)
        syncSnapshot()
    }

    fun reinforceOrbitalDefense(locationId: String) {
        if (!isGameplayInputAllowed()) return
        if (sim.reinforceOrbitalDefense(locationId)) {
            showToast("ORBITAL DEFENSE REINFORCED [PH]")
        } else {
            showToast("NEED FLEET & 55 SUP / 25 CR [PH]")
        }
        syncSnapshot()
    }

    fun rollCargoPreview() {
        if (!isGameplayInputAllowed()) return
        val summary = sim.actualFleetCargoSummaryAt(sim.selectedLocationId ?: sim.activeLocationId)
        showToast("CARGO: $summary")
        syncSnapshot()
    }

    fun travelOrLandAtLocation(locationId: String) {
        if (isTransitioning) {
            showToast("TRANSIT IN PROGRESS")
            return
        }
        if (!isGameplayInputAllowed()) return
        val loc = sim.strategicLocations.firstOrNull { it.id == locationId } ?: run {
            showToast("DESTINATION UNAVAILABLE")
            return
        }
        val isCurrent = loc.id == sim.activeLocationId
        val hasFleet = sim.playerSpaceVehicles > 0
        val fleetHere = sim.isFleetPresentAt(locationId)

        // Bug 27: NO teleport travel! If fleet is elsewhere, order ships to physically fly there first.
        if (!isCurrent && !fleetHere) {
            if (hasFleet) {
                val ordered = sim.orderFleetToLocation(locationId)
                if (ordered) {
                    showToast("FLEET EN ROUTE TO ${loc.name.uppercase()} — WAIT FOR ARRIVAL")
                } else {
                    val lockedReason = sim.lockedConvoyReasonForSelected()
                        ?: sim.spaceActors.firstOrNull {
                            it.alive && it.faction == Faction.UNSC && it.isConvoyDelivery
                        }?.let { "CONVOY LOCKED — WAIT FOR DELIVERY" }
                        ?: "NO FREE FLEET AVAILABLE TO TRAVEL"
                    showToast(lockedReason)
                }
                syncSnapshot()
            } else {
                showToast("NO FLEET — ORBITAL DOCK REQUIRED [PH]")
            }
            return
        }

        val cargo = if (fleetHere || hasFleet) sim.actualFleetCargoSummaryAt(locationId) else null
        val title = if (isCurrent) "LANDING: ${loc.name.uppercase()}" else "TRANSIT TO ${loc.name.uppercase()}"
        val sub = cargo ?: "Inspecting sector (2s orbital transition)"
        isTransitioning = true
        stopSimLoop()
        // Immediately close destination panel and mount transition overlay on tap frame.
        _uiState.update {
            it.copy(
                showSpaceDestPanel = false,
                transitionAlpha = 0.05f,
                transitionTitle = title,
                transitionSubtitle = sub,
            )
        }
        viewModelScope.launch {
            try {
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
                if (isCurrent || sim.travelToLocation(locationId, requireFleetAtDest = true)) {
                    _uiState.update {
                        it.copy(
                            viewLayer = ViewLayer.PLANET,
                            snapshot = sim.snapshot(),
                            orbitalTargetingRemainingSec = 0f,
                            orbitalPreviewWorld = null,
                            mode = InteractionMode.COMMAND,
                            spaceMode = InteractionMode.COMMAND,
                            camera = CameraState(x = sim.hqPos.first + 95f, y = sim.hqPos.second - 95f, zoom = PlaceholderTuning.ZOOM_DEFAULT),
                        )
                    }
                    for (i in steps downTo 0) {
                        _uiState.update { it.copy(transitionAlpha = (i.toFloat() / steps)) }
                        delay(halfMs / steps)
                    }
                    showToast("LANDED: ${loc.name.uppercase()}")
                } else {
                    showToast("FLEET NOT AT ${loc.name.uppercase()}")
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                recordCrashGuard("travel_transition", t)
            } finally {
                _uiState.update { it.copy(transitionAlpha = 0f, transitionTitle = null, transitionSubtitle = null) }
                isTransitioning = false
                if (isAppInForeground && sim.phase == GamePhase.PLAYING) startSimLoop()
            }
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
                it.showRetryConfirmDialog -> it.copy(showRetryConfirmDialog = false)
                it.showExitConfirmDialog -> it.copy(showExitConfirmDialog = false)
                it.showSettingsDialog -> it.copy(showSettingsDialog = false)
                it.screen == AppScreen.SPRITE_SHEET || it.screen == AppScreen.UNIT_INDEX || it.screen == AppScreen.HOW_TO_PLAY ->
                    it.copy(screen = it.previousScreen)
                it.viewLayer == ViewLayer.SPACE -> it.copy(viewLayer = ViewLayer.PLANET)
                it.mode == InteractionMode.ORBITAL_SUPPORT -> it.copy(
                    mode = InteractionMode.COMMAND,
                    orbitalTargetingRemainingSec = 0f,
                    orbitalPreviewWorld = null,
                )
                it.mode == InteractionMode.BUILD_GHOST -> it.copy(mode = InteractionMode.COMMAND, buildGhost = null)
                it.mode == InteractionMode.SET_RALLY -> it.copy(mode = InteractionMode.COMMAND, rallyBuildingId = null)
                it.showBuildMenu -> it.copy(showBuildMenu = false)
                it.screen == AppScreen.GAME && sim.phase == GamePhase.PLAYING -> {
                    stopSimLoop()
                    sim.pauseGame()
                    it.copy(
                        snapshot = sim.snapshot(),
                        showEventLog = false,
                        orbitalTargetingRemainingSec = 0f,
                        orbitalPreviewWorld = null,
                    )
                }
                it.screen == AppScreen.GAME && sim.phase == GamePhase.PAUSED -> it
                it.screen == AppScreen.GAME -> {
                    stopSimLoop()
                    sim.reset(startPlaying = false)
                    it.copy(
                        screen = AppScreen.MENU,
                        viewLayer = ViewLayer.PLANET,
                        snapshot = sim.snapshot(),
                        showEventLog = false,
                        showExitConfirmDialog = false,
                        showRetryConfirmDialog = false,
                        orbitalTargetingRemainingSec = 0f,
                        orbitalPreviewWorld = null,
                    )
                }
                else -> it
            }
        }
    }

    /** Build 1.0.24: Menu button from Pause asks unsaved-progress confirmation. */
    fun requestReturnToMenu() {
        if (_uiState.value.screen == AppScreen.GAME &&
            (sim.phase == GamePhase.PLAYING || sim.phase == GamePhase.PAUSED)
        ) {
            stopSimLoop()
            sim.pauseGame()
            _uiState.update {
                it.copy(
                    showExitConfirmDialog = true,
                    showRetryConfirmDialog = false,
                    snapshot = sim.snapshot(),
                )
            }
        } else {
            returnToMenu()
        }
    }

    fun cancelReturnToMenu() {
        _uiState.update { it.copy(showExitConfirmDialog = false, snapshot = sim.snapshot()) }
    }

    fun confirmReturnToMenu() {
        if (!_uiState.value.showExitConfirmDialog) return
        returnToMenu()
    }

    /** Build 1.0.25/1.0.26: Pause Retry opens explicit unsaved-progress confirmation without changing match state. */
    fun requestRetryMatch() {
        if (_uiState.value.screen == AppScreen.GAME &&
            (sim.phase == GamePhase.PLAYING || sim.phase == GamePhase.PAUSED)
        ) {
            stopSimLoop()
            sim.pauseGame()
            _uiState.update {
                it.copy(
                    showRetryConfirmDialog = true,
                    showExitConfirmDialog = false,
                    snapshot = sim.snapshot(),
                )
            }
        } else {
            startSlice1()
        }
    }

    fun cancelRetryMatch() {
        _uiState.update { it.copy(showRetryConfirmDialog = false, snapshot = sim.snapshot()) }
    }

    /** Build 1.0.26: Double-tap guarded — only an active confirmation dialog authorizes one reset. */
    fun confirmRetryMatch() {
        if (!_uiState.value.showRetryConfirmDialog || retryCommitInProgress) return
        retryCommitInProgress = true
        try {
            _uiState.update { it.copy(showRetryConfirmDialog = false) }
            startSlice1()
        } finally {
            retryCommitInProgress = false
        }
    }

    fun returnToMenu() {
        stopSimLoop()
        autosavedThisPauseCycle = false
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
                showExitConfirmDialog = false,
                showRetryConfirmDialog = false,
            )
        }
    }

    fun retrySlice1() = startSlice1()

    fun togglePause() {
        val before = sim.phase
        sim.togglePause()
        simAccumulatorSec = 0f
        lastFrameNs = null
        resetFrameClock = true
        if (before == GamePhase.PAUSED && sim.phase == GamePhase.PLAYING) {
            isAppInForeground = true
            autosavedThisPauseCycle = false
            startSimLoop()
        } else {
            stopSimLoop()
        }
        syncSnapshot()
    }

    fun cycleSpeed() {
        if (!isGameplayInputAllowed()) return
        _uiState.update {
            val next = if (it.speedMultiplier < 1.5f) 2f else 1f
            it.copy(speedMultiplier = next)
        }
    }

    fun toggleBoxSelectMode() {
        if (!isGameplayInputAllowed()) return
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
        if (!isGameplayInputAllowed()) return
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
        if (!isGameplayInputAllowed()) return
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
        if (!isGameplayInputAllowed()) return
        val g = _uiState.value.buildGhost ?: return
        val sx = sim.snapBuildCoord(g.buildingType, rawX, sim.worldWidth)
        val sy = sim.snapBuildCoord(g.buildingType, rawY, sim.worldHeight)
        val check = sim.checkBuildPlacement(g.buildingType, sx, sy)
        _uiState.update {
            it.copy(buildGhost = g.copy(worldX = sx, worldY = sy, valid = check.valid, reason = check.reason))
        }
    }

    fun confirmBuildGhost() {
        if (!isGameplayInputAllowed()) return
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
        if (!isGameplayInputAllowed()) return
        _uiState.update { it.copy(mode = InteractionMode.COMMAND, buildGhost = null) }
    }

    fun startSetRally(buildingId: Int) {
        if (!isGameplayInputAllowed()) return
        _uiState.update {
            it.copy(mode = InteractionMode.SET_RALLY, rallyBuildingId = buildingId, buildGhost = null, showBuildMenu = false)
        }
        showToast("TAP MAP TO SET RALLY POINT")
    }

    fun queueUnit(buildingId: Int, spec: ProducibleUnitSpec) = safeSimCall("queue_unit") {
        if (!isGameplayInputAllowed()) return@safeSimCall
        val cap = spec.maxAllowed
        val ok = sim.queueUnit(buildingId, spec)
        val eliteLock = sim.eliteLockReason()
        val isElite = spec.spriteId == com.example.game.sprites.UnitSpriteId.SPARTAN_II ||
            spec.spriteId == com.example.game.sprites.UnitSpriteId.CYCLOPS ||
            spec.spriteId == com.example.game.sprites.UnitSpriteId.VULTURE
        val msg = when {
            ok -> "QUEUED ${spec.label.uppercase()}"
            spec.isSpace -> "LOCKED: ${spec.label.uppercase()} REQUIRES ORBITAL DOCK [PH]"
            isElite && eliteLock != null -> "${spec.label.uppercase()} $eliteLock"
            cap != null && sim.countAliveAndQueued(spec.spriteId) >= cap -> "LIMIT: MAX $cap ${spec.label.uppercase()} [PH]"
            else -> "NEED SUPPLY/CREDITS OR HABITAT CAP"
        }
        showToast(msg)
        syncSnapshot()
    }

    fun cancelQueueItem(buildingId: Int, queueItemId: Int) = safeSimCall("cancel_queue") {
        if (!isGameplayInputAllowed()) return@safeSimCall
        if (sim.cancelQueueItem(buildingId, queueItemId)) {
            showToast("REFUNDED")
        }
        syncSnapshot()
    }

    fun autoStaffBuildings() {
        if (!isGameplayInputAllowed()) return
        val result = sim.staffSelectedOrIdleWithResult()
        showToast(result.reason)
        syncSnapshot()
    }

    fun staffBuildingPlus(buildingId: Int) {
        if (!isGameplayInputAllowed()) return
        val result = sim.staffBuildingPlus(buildingId)
        showToast(result.reason)
        syncSnapshot()
    }

    fun staffBuildingMinus(buildingId: Int, setAutoOff: Boolean = false) {
        if (!isGameplayInputAllowed()) return
        val result = sim.staffBuildingMinus(buildingId, setAutoOff)
        showToast(result.reason)
        syncSnapshot()
    }

    fun demolishBuilding(buildingId: Int) = safeSimCall("demolish_building") {
        if (!isGameplayInputAllowed()) return@safeSimCall
        val result = sim.demolishBuilding(buildingId)
        showToast(result.reason)
        syncSnapshot()
    }

    fun setBuildingStaffPriority(buildingId: Int, priority: com.example.game.sim.StaffPriority) {
        if (!isGameplayInputAllowed()) return
        val result = sim.setBuildingStaffPriority(buildingId, priority)
        showToast(result.reason)
        syncSnapshot()
    }

    fun openSettingsDialog() {
        if (_uiState.value.screen == AppScreen.GAME && sim.phase == GamePhase.PLAYING) {
            stopSimLoop()
            sim.pauseGame()
        }
        _uiState.update { it.copy(showSettingsDialog = true, snapshot = sim.snapshot()) }
    }

    fun closeSettingsDialog() {
        _uiState.update { it.copy(showSettingsDialog = false, snapshot = sim.snapshot()) }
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
            it.copy(showEventLog = !it.showEventLog)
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
        if (!isGameplayInputAllowed()) return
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
        if (!isGameplayInputAllowed()) return
        // LOCKED RULE (Bug 37): Space strategic layer IS WRAPPED
        _uiState.update {
            it.copy(
                spaceCameraX = WrapMath.wrap(it.spaceCameraX + deltaWorldX, SpaceCatalog.SPACE_WIDTH),
                spaceCameraY = WrapMath.wrap(it.spaceCameraY + deltaWorldY, SpaceCatalog.SPACE_HEIGHT),
            )
        }
    }

    /** Build 1.0.27: Pause-guarded pinch zoom + two-finger pan centered on finger midpoint. */
    fun pinchPanSpaceCamera(
        prevCentroidX: Float,
        prevCentroidY: Float,
        centroidX: Float,
        centroidY: Float,
        zoomFactor: Float,
        canvasWidth: Float,
        canvasHeight: Float,
    ) {
        if (!isGameplayInputAllowed()) return
        _uiState.update {
            val next = SpaceControlsMath.applyPinchAndPan(
                cameraX = it.spaceCameraX,
                cameraY = it.spaceCameraY,
                currentZoom = it.spaceZoom,
                prevCentroidX = prevCentroidX,
                prevCentroidY = prevCentroidY,
                centroidX = centroidX,
                centroidY = centroidY,
                zoomFactor = zoomFactor,
                canvasWidth = canvasWidth,
                canvasHeight = canvasHeight,
                worldWidth = SpaceCatalog.SPACE_WIDTH,
                worldHeight = SpaceCatalog.SPACE_HEIGHT,
            )
            it.copy(
                spaceCameraX = next.cameraX,
                spaceCameraY = next.cameraY,
                spaceZoom = next.zoom,
            )
        }
    }

    fun zoomSpaceBy(factor: Float) {
        if (!isGameplayInputAllowed()) return
        _uiState.update {
            val next = SpaceControlsMath.applyZoomAtCenter(
                cameraX = it.spaceCameraX,
                cameraY = it.spaceCameraY,
                currentZoom = it.spaceZoom,
                zoomFactor = factor,
                worldWidth = SpaceCatalog.SPACE_WIDTH,
                worldHeight = SpaceCatalog.SPACE_HEIGHT,
            )
            it.copy(
                spaceCameraX = next.cameraX,
                spaceCameraY = next.cameraY,
                spaceZoom = next.zoom,
            )
        }
    }

    fun zoomInSpace() = zoomSpaceBy(SpaceControlsMath.SPACE_ZOOM_IN_FACTOR)

    fun zoomOutSpace() = zoomSpaceBy(SpaceControlsMath.SPACE_ZOOM_OUT_FACTOR)

    fun resetSpaceCamera() {
        if (!isGameplayInputAllowed()) return
        val def = SpaceControlsMath.defaultCamera(SpaceCatalog.SPACE_WIDTH, SpaceCatalog.SPACE_HEIGHT)
        _uiState.update {
            it.copy(
                spaceCameraX = def.cameraX,
                spaceCameraY = def.cameraY,
                spaceZoom = def.zoom,
            )
        }
    }

    fun zoomCamera(factor: Float) {
        if (!isGameplayInputAllowed()) return
        if (_uiState.value.viewLayer == ViewLayer.SPACE) {
            zoomSpaceBy(factor)
            return
        }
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

    fun zoomIn() = if (_uiState.value.viewLayer == ViewLayer.SPACE) zoomInSpace() else zoomCamera(1.25f)

    fun zoomOut() = if (_uiState.value.viewLayer == ViewLayer.SPACE) zoomOutSpace() else zoomCamera(0.80f)

    fun jumpToHq() {
        if (!isGameplayInputAllowed()) return
        _uiState.update { it.copy(camera = clampPlanetCamera(it.camera.copy(x = sim.hqPos.first, y = sim.hqPos.second - 40f))) }
    }

    fun jumpToColony() {
        if (!isGameplayInputAllowed()) return
        _uiState.update { it.copy(camera = clampPlanetCamera(it.camera.copy(x = sim.colonyPos.first, y = sim.colonyPos.second))) }
    }

    fun jumpToNest() {
        if (!isGameplayInputAllowed()) return
        _uiState.update { it.copy(camera = clampPlanetCamera(it.camera.copy(x = sim.nestPos.first, y = sim.nestPos.second))) }
    }

    fun jumpCameraTo(wx: Float, wy: Float) {
        if (!isGameplayInputAllowed()) return
        _uiState.update {
            it.copy(camera = clampPlanetCamera(it.camera.copy(x = wx, y = wy)))
        }
    }

    fun resetZoom() {
        if (!isGameplayInputAllowed()) return
        if (_uiState.value.viewLayer == ViewLayer.SPACE) {
            resetSpaceCamera()
            return
        }
        _uiState.update { it.copy(camera = clampPlanetCamera(it.camera.copy(zoom = PlaceholderTuning.ZOOM_DEFAULT))) }
    }

    fun onMapTap(worldX: Float, worldY: Float) {
        safeSimCall("map_tap") {
            if (!isGameplayInputAllowed()) return@safeSimCall
            val state = _uiState.value
            if (!worldX.isFinite() || !worldY.isFinite()) {
                showToast("INVALID TAP COORDINATES")
                return@safeSimCall
            }
            if (state.developerModeEnabled) {
                _uiState.update { it.copy(lastTouchWorld = worldX to worldY) }
            }

            // Bug 44: Validate Orbital Salvo taps BEFORE clamping so out-of-bounds taps show feedback!
            if (state.mode == InteractionMode.ORBITAL_SUPPORT) {
                when (val result = sim.orderOrbitalSupportWithResult(worldX, worldY)) {
                    is OrbitalOrderResult.Fired -> {
                        showToast("ORBITAL SALVO FIRED (${result.hits} HIT)!")
                        _uiState.update {
                            it.copy(
                                mode = InteractionMode.COMMAND,
                                orbitalTargetingRemainingSec = 0f,
                                orbitalPreviewWorld = null,
                                snapshot = sim.snapshot(),
                            )
                        }
                    }
                    is OrbitalOrderResult.Invalid -> {
                        showToast(result.reason)
                        if (result.reason.contains("OUTSIDE ARENA")) {
                            // Keep targeting active so player can re-tap inside the arena
                            _uiState.update { it.copy(orbitalPreviewWorld = ArenaMath.clampAxis(worldX, sim.worldWidth, 24f) to ArenaMath.clampAxis(worldY, sim.worldHeight, 24f)) }
                        } else {
                            _uiState.update {
                                it.copy(
                                    mode = InteractionMode.COMMAND,
                                    orbitalTargetingRemainingSec = 0f,
                                    orbitalPreviewWorld = null,
                                    snapshot = sim.snapshot(),
                                )
                            }
                        }
                    }
                }
                return@safeSimCall
            }

            val wx = ArenaMath.clampAxis(worldX, sim.worldWidth, 0f)
            val wy = ArenaMath.clampAxis(worldY, sim.worldHeight, 0f)

            when (state.mode) {
                InteractionMode.BUILD_GHOST -> {
                    moveBuildGhost(wx, wy)
                    return@safeSimCall
                }
                InteractionMode.SET_RALLY -> {
                    val bid = state.rallyBuildingId
                    if (bid != null) {
                        sim.setRallyPoint(bid, wx, wy)
                        showToast("RALLY POINT SET")
                    }
                    _uiState.update { it.copy(mode = InteractionMode.COMMAND, rallyBuildingId = null, snapshot = sim.snapshot()) }
                    return@safeSimCall
                }
                InteractionMode.PATROL -> {
                    if (sim.orderSelectedPatrol(wx, wy)) showToast("ORDER: PATROL SET")
                    _uiState.update { it.copy(mode = InteractionMode.COMMAND, snapshot = sim.snapshot()) }
                    return@safeSimCall
                }
                else -> Unit
            }

            val tol = (26f / state.camera.zoom).coerceIn(22f, 46f)
            val friendlyHit = sim.entities
                .filter { it.canPlayerSelect }
                .minByOrNull { ArenaMath.distance(wx, wy, it.x, it.y) }
                ?.takeIf { ArenaMath.distance(wx, wy, it.x, it.y) <= it.radius + tol }

            val hasSelectedMovable = sim.entities.any { it.selected && it.isMovablePlayerUnit }
            val hasSelectedEmbarkable = sim.entities.any { it.selected && it.canEmbarkInTransport }
            val hasSelectedCiv = sim.entities.any { it.selected && it.kind == com.example.game.sim.EntityKind.CIVILIAN }

            if (friendlyHit != null) {
                when {
                    friendlyHit.isTransport && hasSelectedEmbarkable -> {
                        val msg = sim.orderSelectedEmbark(friendlyHit.id)
                        showToast(msg)
                    }
                    friendlyHit.isAnyPlayerBuilding && hasSelectedCiv -> {
                        sim.issueOrderAt(wx, wy, extraTapTolerance = tol)?.let(::showToast)
                    }
                    else -> {
                        sim.selectAt(wx, wy, extraTapTolerance = tol)
                        showToast("SELECTED ${friendlyHit.displayName.uppercase()}")
                    }
                }
            } else if (hasSelectedMovable) {
                sim.issueOrderAt(wx, wy, extraTapTolerance = tol)?.let(::showToast)
            } else {
                sim.clearSelection()
            }
            syncSnapshot()
        }
    }

    fun onBoxSelect(wx1: Float, wy1: Float, wx2: Float, wy2: Float) = safeSimCall("box_select") {
        if (!isGameplayInputAllowed()) return@safeSimCall
        val count = sim.selectBox(wx1, wy1, wx2, wy2)
        showToast(if (count > 0) "SELECTED $count UNIT(S)" else "NO UNITS IN BOX")
        _uiState.update { it.copy(mode = InteractionMode.COMMAND, snapshot = sim.snapshot()) }
    }

    fun selectAllArmy() {
        if (!isGameplayInputAllowed()) return
        sim.selectAllArmy()
        showToast("ARMY SELECTED")
        syncSnapshot()
    }

    fun selectAllCivilians() {
        if (!isGameplayInputAllowed()) return
        sim.selectAllCivilians()
        showToast("CIVILIANS SELECTED")
        syncSnapshot()
    }

    fun orderClaimNearest() {
        if (!isGameplayInputAllowed()) return
        if (sim.orderSelectedClaimNearest()) showToast("ORDER: CLAIM NEAREST")
        syncSnapshot()
    }

    fun orderAttackNest() {
        if (!isGameplayInputAllowed()) return
        if (_uiState.value.viewLayer == ViewLayer.SPACE) {
            val ok = sim.orderSpaceAttackNearest()
            val lockedMsg = sim.lockedConvoyReasonForSelected()
            when {
                ok && lockedMsg != null -> showToast("FLEET: ATTACK NEAREST ($lockedMsg)")
                ok -> showToast("FLEET: ATTACK NEAREST")
                lockedMsg != null -> showToast(lockedMsg)
            }
            syncSnapshot()
        } else {
            if (sim.orderSelectedAttackNest()) showToast("ORDER: ATTACK NEST")
            syncSnapshot()
        }
    }

    fun orderHold() {
        if (!isGameplayInputAllowed()) return
        if (_uiState.value.viewLayer == ViewLayer.SPACE) {
            val ok = sim.orderSpaceHold()
            val lockedMsg = sim.lockedConvoyReasonForSelected()
            when {
                ok && lockedMsg != null -> showToast("FLEET: HOLD ($lockedMsg)")
                ok -> showToast("FLEET: HOLD")
                lockedMsg != null -> showToast(lockedMsg)
            }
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
