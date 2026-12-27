package com.example

import com.example.game.GameViewModel
import com.example.game.ViewLayer
import com.example.game.render.SpaceControlsMath
import com.example.game.render.SpaceGestureAction
import com.example.game.render.SpaceGestureArbiter
import com.example.game.render.SpaceGestureState
import com.example.game.render.SpaceLabelCandidate
import com.example.game.render.SpaceLabelKind
import com.example.game.render.ViewportMath
import com.example.game.sim.BuildInfo
import com.example.game.sim.EntityKind
import com.example.game.sim.Faction
import com.example.game.sim.GamePhase
import com.example.game.sim.GameSimulation
import com.example.game.sim.InteractionMode
import com.example.game.sim.PlaceholderTuning
import com.example.game.sim.SpaceActor
import com.example.game.sim.SpaceActorKind
import com.example.game.sim.SpaceCatalog
import com.example.game.sim.SpaceOrderType
import com.example.game.sim.WrapMath
import com.example.game.sprites.UnitSpriteId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

/**
 * Build 1.0.27 — Space Controls + Readability verification suite.
 * Covers pure gesture arbitration, pinch/zoom midpoint math, screen-space 48dp hit-testing,
 * non-overlapping zoom-aware labels, collapsed planet panel state, multi-ship Land eligibility,
 * real ETA math, cargo sync, duplicate-cargo removal, and Build 1.0.26 pause/version regressions.
 *
 * NOTE: Visual feel, ring rendering clarity, and touch ergonomics on physical hardware remain
 * DEVICE-UNVERIFIED until owner emulator/device recording.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Build1027SpaceControlsTest {

    private fun testShip(
        id: Int,
        x: Float,
        y: Float,
        kind: SpaceActorKind = SpaceActorKind.UNSC_ESCORT,
        faction: Faction = Faction.UNSC,
        detected: Boolean = true,
    ) = SpaceActor(
        id = id,
        kind = kind,
        faction = faction,
        label = "Ship $id",
        x = x,
        y = y,
        originId = SpaceCatalog.ID_JUNGLE,
        targetId = SpaceCatalog.ID_JUNGLE,
        spriteId = if (kind == SpaceActorKind.UNSC_TRANSPORT) UnitSpriteId.PELICAN else UnitSpriteId.PARIS,
        isPersistentShip = faction == Faction.UNSC,
        detectedByPlayer = detected,
    )

    @Test
    fun pinchZoom_clampsRange_keepsMidpointStable_supportsTwoFingerPanAndReset() {
        val cw = 1280f
        val ch = 720f
        val ww = SpaceCatalog.SPACE_WIDTH
        val wh = SpaceCatalog.SPACE_HEIGHT

        // Zoom out past min clamps to SPACE_ZOOM_MIN
        val minOut = SpaceControlsMath.applyZoomAtCenter(900f, 540f, 1.0f, 0.05f, ww, wh)
        assertEquals(SpaceControlsMath.SPACE_ZOOM_MIN, minOut.zoom, 0.0001f)

        // Zoom in past max clamps to SPACE_ZOOM_MAX
        val maxIn = SpaceControlsMath.applyZoomAtCenter(900f, 540f, 1.0f, 99f, ww, wh)
        assertEquals(SpaceControlsMath.SPACE_ZOOM_MAX, maxIn.zoom, 0.0001f)

        // Midpoint stability: world point under (prevCx, prevCy) projects onto (cx, cy) after pinch+pan
        val prevCx = 420f
        val prevCy = 260f
        val nextCx = 470f
        val nextCy = 290f
        val startVp = ViewportMath.computeSpaceViewport(cw, ch, ww, wh, 720f, 480f, 1.0f)
        val anchorWx = startVp.screenToWorldX(prevCx)
        val anchorWy = startVp.screenToWorldY(prevCy)

        val after = SpaceControlsMath.applyPinchAndPan(
            cameraX = 720f,
            cameraY = 480f,
            currentZoom = 1.0f,
            prevCentroidX = prevCx,
            prevCentroidY = prevCy,
            centroidX = nextCx,
            centroidY = nextCy,
            zoomFactor = 1.6f,
            canvasWidth = cw,
            canvasHeight = ch,
            worldWidth = ww,
            worldHeight = wh,
        )
        assertEquals(1.6f, after.zoom, 0.0001f)
        val afterVp = ViewportMath.computeSpaceViewport(cw, ch, ww, wh, after.cameraX, after.cameraY, after.zoom)
        assertEquals(nextCx, afterVp.toScreenX(anchorWx), 0.25f)
        assertEquals(nextCy, afterVp.toScreenY(anchorWy), 0.25f)

        // Reset restores default center AND default zoom
        val vm = GameViewModel()
        vm.startSlice1()
        vm.toggleSpaceView()
        vm.zoomInSpace()
        vm.panSpaceCamera(240f, -180f)
        assertTrue(vm.uiState.value.spaceZoom > SpaceControlsMath.SPACE_ZOOM_DEFAULT)
        vm.resetSpaceCamera()
        assertEquals(ww * 0.5f, vm.uiState.value.spaceCameraX, 0.01f)
        assertEquals(wh * 0.5f, vm.uiState.value.spaceCameraY, 0.01f)
        assertEquals(SpaceControlsMath.SPACE_ZOOM_DEFAULT, vm.uiState.value.spaceZoom, 0.0001f)
    }

    @Test
    fun gestureArbiter_preventsTapDragBoxPinchConflicts() {
        val arbiter = SpaceGestureArbiter(tapMaxMovePx = 12f)

        // 1. Short tap emits Tap
        assertEquals(SpaceGestureAction.None, arbiter.onPointerDown(1, 100f, 100f))
        val tap = arbiter.onPointerUp(0, 104f, 103f, boxSelectMode = false)
        assertTrue("Short touch must emit Tap, got $tap", tap is SpaceGestureAction.Tap)

        // 2. Drag past threshold cancels tap and emits Pan only (never Tap or Box)
        arbiter.onPointerDown(1, 100f, 100f)
        val pan = arbiter.onPointerMove(1, 130f, 100f, boxSelectMode = false)
        assertTrue("Drag past threshold must emit Pan, got $pan", pan is SpaceGestureAction.Pan)
        assertEquals(SpaceGestureState.PANNING, arbiter.state)
        assertEquals(SpaceGestureAction.None, arbiter.onPointerUp(0, 140f, 100f, boxSelectMode = false))

        // 3. BOX_SELECT only emits BoxUpdate/BoxFinish in boxSelectMode
        arbiter.onPointerDown(1, 10f, 10f)
        assertTrue(arbiter.onPointerMove(1, 80f, 80f, boxSelectMode = true) is SpaceGestureAction.BoxUpdate)
        assertTrue(arbiter.onPointerUp(0, 80f, 80f, boxSelectMode = true) is SpaceGestureAction.BoxFinish)

        // 4. Second finger down cancels BOX_SELECT immediately and pinching never emits Tap or BoxFinish
        arbiter.onPointerDown(1, 10f, 10f)
        assertTrue(arbiter.onPointerMove(1, 60f, 60f, boxSelectMode = true) is SpaceGestureAction.BoxUpdate)
        val cancelBox = arbiter.onPointerDown(2, 10f, 10f, centroidX = 100f, centroidY = 100f, spanPx = 120f)
        assertEquals(SpaceGestureAction.BoxClear, cancelBox)
        assertEquals(SpaceGestureState.PINCHING, arbiter.state)
        val pinchMove = arbiter.onPointerMove(2, 10f, 10f, centroidX = 110f, centroidY = 105f, spanPx = 180f, boxSelectMode = true)
        assertTrue(pinchMove is SpaceGestureAction.PinchPan)
        // Lifting one finger then last finger never emits Tap or BoxFinish
        assertEquals(SpaceGestureAction.None, arbiter.onPointerUp(1, 110f, 105f, boxSelectMode = true))
        assertEquals(SpaceGestureAction.None, arbiter.onPointerUp(0, 110f, 105f, boxSelectMode = true))
        assertEquals(SpaceGestureState.IDLE, arbiter.state)

        // 5. Cancel clears active box (pause guard)
        arbiter.onPointerDown(1, 10f, 10f)
        arbiter.onPointerMove(1, 60f, 60f, boxSelectMode = true)
        assertEquals(SpaceGestureAction.BoxClear, arbiter.cancel())
        assertEquals(SpaceGestureState.IDLE, arbiter.state)
    }

    @Test
    fun shipHitTest_screenSpace48dpDiameter_nearestWins_tieBreakById_emptyReturnsNull() {
        val density = 2f // 48dp diameter = 96px diameter = 48px radius
        val vp = ViewportMath.computeSpaceViewport(
            canvasWidth = 1280f,
            canvasHeight = 720f,
            worldWidth = SpaceCatalog.SPACE_WIDTH,
            worldHeight = SpaceCatalog.SPACE_HEIGHT,
            cameraX = 900f,
            cameraY = 540f,
            zoom = 1.5f,
        )
        val s1 = testShip(id = 12, x = 900f, y = 540f)
        val s2 = testShip(id = 7, x = 900f, y = 540f) // exact tie with s1 -> lower id (7) wins
        val s3 = testShip(id = 20, x = 910f, y = 540f)

        val sx1 = vp.toScreenX(s1.x)
        val sy1 = vp.toScreenY(s1.y)

        // Exact tie breaks to lower id (7 < 12)
        assertEquals(7, SpaceControlsMath.findHitShipId(listOf(s1, s2), sx1, sy1, vp, density))

        // Inside 24dp radius (47px away) hits
        assertEquals(12, SpaceControlsMath.findHitShipId(listOf(s1), sx1 + 47f, sy1, vp, density))

        // Outside 24dp radius (50px away) misses — never selects distant ship
        assertNull(SpaceControlsMath.findHitShipId(listOf(s1), sx1 + 50f, sy1, vp, density))

        // Overlapping targets: nearest center wins
        val sx3 = vp.toScreenX(s3.x)
        assertEquals(20, SpaceControlsMath.findHitShipId(listOf(s1, s3), sx3 - 1f, sy1, vp, density))

        // Empty tap far away returns null
        assertNull(SpaceControlsMath.findHitShipId(listOf(s1, s2, s3), 20f, 20f, vp, density))

        // Verify source removed unselected player ship circle draw
        val canvasSrc = (File("src/main/java/com/example/game/render/SpaceMapCanvas.kt").takeIf { it.exists() }
            ?: File("app/src/main/java/com/example/game/render/SpaceMapCanvas.kt")).readText()
        assertFalse(
            "Unselected player ships must not draw a circle halo",
            canvasSrc.contains("drawCircle(Color(0x38B4CC82), 20f, pos)"),
        )
    }

    @Test
    fun labels_farHidesShipCargo_closePrioritizesShipOverPlanet_overlapAndDuplicatesSuppressed() {
        val candidates = listOf(
            SpaceLabelCandidate("eta", SpaceLabelKind.SELECTED_FLEET, "ETA 12s", anchorX = 300f, anchorY = 120f, width = 80f, height = 20f, colorHex = 0xFFE6F4A8L),
            SpaceLabelCandidate("planet", SpaceLabelKind.PLANET_NAME, "Jungle Planet", anchorX = 300f, anchorY = 200f, width = 100f, height = 20f, colorHex = 0xFFB4CC82L),
            SpaceLabelCandidate("fleet", SpaceLabelKind.FLEET_COUNT, "Fleet 2", anchorX = 300f, anchorY = 224f, width = 60f, height = 16f, colorHex = 0xFF9BC6E8L),
            SpaceLabelCandidate("ship", SpaceLabelKind.SHIP_NAME_CARGO, "Dropship (2)", anchorX = 300f, anchorY = 200f, width = 90f, height = 18f, colorHex = 0xFFD5E4E8L),
            // Duplicate cargo label with identical dedupKey must be dropped
            SpaceLabelCandidate("ship_dup", SpaceLabelKind.SHIP_NAME_CARGO, "Dropship (2)", anchorX = 500f, anchorY = 200f, width = 90f, height = 18f, colorHex = 0xFFD5E4E8L),
        )

        // Far zoom: planet + fleet count + selected fleet ETA visible; ship name/cargo hidden
        val farPlaced = SpaceControlsMath.layoutSpaceLabels(SpaceControlsMath.SPACE_LABEL_FAR_MAX_ZOOM, 1280f, 720f, candidates)
        val farIds = farPlaced.map { it.candidate.id }.toSet()
        assertTrue("eta" in farIds)
        assertTrue("planet" in farIds)
        assertTrue("fleet" in farIds)
        assertFalse("Ship name/cargo must be hidden at far zoom", "ship" in farIds)
        assertFalse("ship_dup" in farIds)

        // Close zoom: ship name/cargo placed ahead of planet; duplicate dropped; zero overlaps
        val closePlaced = SpaceControlsMath.layoutSpaceLabels(SpaceControlsMath.SPACE_LABEL_CLOSE_MIN_ZOOM, 1280f, 720f, candidates)
        val closeIds = closePlaced.map { it.candidate.id }.toSet()
        assertTrue("eta" in closeIds)
        assertTrue("ship" in closeIds)
        assertFalse("Duplicate label must be suppressed", "ship_dup" in closeIds)
        for (i in closePlaced.indices) {
            for (j in i + 1 until closePlaced.size) {
                val a = closePlaced[i]
                val b = closePlaced[j]
                val overlaps = a.left < b.left + b.width && a.left + a.width > b.left &&
                    a.top < b.top + b.height && a.top + a.height > b.top
                assertFalse("Labels ${a.candidate.id} and ${b.candidate.id} must not overlap", overlaps)
            }
        }
    }

    @Test
    fun planetPanel_startsCollapsed_retainsSelectionOnClose_blocksPassThrough_singleCargoReadout() {
        val vm = GameViewModel()
        vm.startSlice1()
        vm.toggleSpaceView()

        // Selecting a planet starts collapsed (never blocks center map)
        vm.selectSpaceLocation(SpaceCatalog.ID_DESERT)
        assertFalse(vm.uiState.value.showSpaceDestPanel)
        assertEquals(SpaceCatalog.ID_DESERT, vm.uiState.value.snapshot.spaceState.selectedLocationId)

        // Expand then close keeps destination selected & highlighted
        vm.toggleSpaceDestPanel()
        assertTrue(vm.uiState.value.showSpaceDestPanel)
        vm.closeSpaceDestPanel()
        assertFalse(vm.uiState.value.showSpaceDestPanel)
        assertEquals(SpaceCatalog.ID_DESERT, vm.uiState.value.snapshot.spaceState.selectedLocationId)

        // Verify source guarantees: touch-blocking, capped scroll panel, and single cargo readout
        val hudSrc = (File("src/main/java/com/example/ui/SpaceOverlayHud.kt").takeIf { it.exists() }
            ?: File("app/src/main/java/com/example/ui/SpaceOverlayHud.kt")).readText()
        assertTrue("SpaceOverlayHud must block map pass-through on panels", hudSrc.contains("blockMapPassThrough()"))
        assertTrue("SpaceOverlayHud must cap expanded panel height", hudSrc.contains("heightIn(max = 228.dp)"))
        assertTrue("SpaceOverlayHud must scroll expanded panel internally", hudSrc.contains("verticalScroll"))
        assertFalse("Duplicate 'Ready cargo:' readout must be removed", hudSrc.contains("Ready cargo:"))
        assertFalse("Duplicate 'CARGO:' button must be removed", hudSrc.contains("CARGO: \$actualCargo"))
        assertTrue("Single authoritative cargo readout must remain", hudSrc.contains("space_panel_cargo_text"))
    }

    @Test
    fun commandFlow_etaMath_escortPlusTransportLand_andCargoSync() {
        val sim = GameSimulation(seed = 102701)
        sim.startGame()

        // Real ETA math: 440u at 88u/s = 5.0s; arrived returns null
        val eta = SpaceControlsMath.computeTravelEtaSec(
            fromX = 0f, fromY = 0f, toX = 440f, toY = 0f, speed = 88f,
            worldWidth = SpaceCatalog.SPACE_WIDTH, worldHeight = SpaceCatalog.SPACE_HEIGHT,
        )
        assertNotNull(eta)
        assertEquals(5.0f, eta!!, 0.001f)
        assertEquals("5s", SpaceControlsMath.formatEta(eta))
        assertNull(
            SpaceControlsMath.computeTravelEtaSec(
                fromX = 10f, fromY = 10f, toX = 10f, toY = 10f, speed = 88f,
                worldWidth = SpaceCatalog.SPACE_WIDTH, worldHeight = SpaceCatalog.SPACE_HEIGHT,
            ),
        )

        // Embark real marine onto starter Pelican, lift to orbit -> cargo count updates to 1
        val pelican = sim.findTransport()
        assertNotNull(pelican)
        val marine = sim.entities.firstOrNull { it.alive && it.faction == Faction.UNSC && it.kind == EntityKind.MARINE_SQUAD }
        assertNotNull(marine)
        marine!!.x = pelican!!.x
        marine.y = pelican.y
        marine.selected = true
        sim.orderSelectedEmbark(pelican.id)
        assertTrue(sim.liftTransportToOrbit(pelican.id))

        val escort = sim.spaceActors.first { it.alive && it.faction == Faction.UNSC && it.kind == SpaceActorKind.UNSC_ESCORT }
        val orbitalTransport = sim.spaceActors.first { it.alive && it.faction == Faction.UNSC && it.spriteId == UnitSpriteId.PELICAN }
        val jungle = sim.strategicLocations.first { it.id == SpaceCatalog.ID_JUNGLE }
        orbitalTransport.x = jungle.x + 10f
        orbitalTransport.y = jungle.y

        // Place Escort FIRST in selection list + Transport SECOND -> Land MUST appear and succeed!
        sim.spaceActors.clear()
        sim.spaceActors.add(escort)
        sim.spaceActors.add(orbitalTransport)
        escort.selected = true
        orbitalTransport.selected = true

        val snap = sim.snapshot().spaceState
        assertEquals("Transport must be recognized even when Escort is primary", 1, snap.selectedSpaceEligibleTransportCount)
        assertTrue("selectedSpaceCanLand must be true when ANY selected ship is eligible transport in range", snap.selectedSpaceCanLand)
        assertEquals("Cargo count must reflect embarked unit immediately", 1, snap.selectedSpaceCargoCount)

        // Landing with both selected lands ONLY the transport; escort stays alive in space
        val landRes = sim.landSpaceTransportWithResult()
        assertTrue("Land must succeed for Escort+Transport selection: ${landRes.reason}", landRes.ok)
        assertTrue("Escort must remain alive in space", sim.spaceActors.any { it.id == escort.id && it.alive })
        assertFalse("Transport moved to planet surface", sim.spaceActors.any { it.id == orbitalTransport.id })
        val landedPelican = sim.findTransport()
        assertNotNull(landedPelican)
        assertEquals(1, landedPelican!!.embarkedCargo.size)

        // Unload updates cargo count immediately to 0
        assertEquals(1, sim.unloadTransportCargo(landedPelican.id))
        assertEquals(0, landedPelican.embarkedCargo.size)

        // Escort-only selection hides Land
        sim.spaceActors.forEach { it.selected = (it.id == escort.id) }
        val escortOnly = sim.snapshot().spaceState
        assertEquals(0, escortOnly.selectedSpaceEligibleTransportCount)
        assertFalse(escortOnly.selectedSpaceCanLand)

        // Verify tap planet with NO fleet selected inspects only (collapsed, no ship order)
        val vm = GameViewModel()
        vm.startSlice1()
        vm.toggleSpaceView()
        vm.clearCurrentSelection()
        val desert = vm.uiState.value.snapshot.spaceState.locations.first { it.id == SpaceCatalog.ID_DESERT }
        val vp = ViewportMath.computeSpaceViewport(1280f, 720f, SpaceCatalog.SPACE_WIDTH, SpaceCatalog.SPACE_HEIGHT)
        vm.onSpaceTapScreen(vp.toScreenX(desert.x), vp.toScreenY(desert.y), 1280f, 720f, 2f)
        assertFalse(vm.uiState.value.showSpaceDestPanel)
        assertEquals(SpaceCatalog.ID_DESERT, vm.uiState.value.snapshot.spaceState.selectedLocationId)
        assertTrue(
            "Inspecting planet with no fleet selected must not issue DOCK orders",
            vm.uiState.value.snapshot.spaceState.actors.none { it.orderType == SpaceOrderType.DOCK },
        )
    }

    @Test
    fun safetyRegression_pauseBlocksAllNewSpaceGestures_andVersionIs1028() {
        assertEquals("1.0.28", BuildInfo.versionName)
        assertEquals(1028, BuildInfo.versionCode)
        assertEquals("Build 1.0.28", PlaceholderTuning.BUILD_VERSION)

        val vm = GameViewModel()
        vm.startSlice1()
        vm.toggleSpaceView()
        vm.selectAllSpaceFleet()
        val before = vm.uiState.value
        val beforeSelectedLoc = before.snapshot.spaceState.selectedLocationId

        // Pause game
        vm.togglePause()
        assertEquals(GamePhase.PAUSED, vm.uiState.value.snapshot.phase)

        // Attempt every new space gesture while paused — NONE may mutate camera, zoom, mode, or selection
        vm.pinchPanSpaceCamera(100f, 100f, 220f, 180f, 1.8f, 1280f, 720f)
        vm.zoomInSpace()
        vm.zoomOutSpace()
        vm.zoomSpaceBy(1.5f)
        vm.panSpaceCamera(300f, -250f)
        vm.resetSpaceCamera()
        vm.onSpaceTapScreen(300f, 300f, 1280f, 720f, 2f)
        vm.onSpaceBoxSelect(0f, 0f, 1000f, 600f)
        vm.selectSpaceLocation(SpaceCatalog.ID_FROZEN)

        val after = vm.uiState.value
        assertEquals(before.spaceCameraX, after.spaceCameraX, 0.0001f)
        assertEquals(before.spaceCameraY, after.spaceCameraY, 0.0001f)
        assertEquals(before.spaceZoom, after.spaceZoom, 0.0001f)
        assertEquals(beforeSelectedLoc, after.snapshot.spaceState.selectedLocationId)
        assertEquals(InteractionMode.COMMAND, after.spaceMode)
    }
}
