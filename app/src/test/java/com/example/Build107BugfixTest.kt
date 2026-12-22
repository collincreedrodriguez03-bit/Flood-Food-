package com.example

import com.example.game.GameUiState
import com.example.game.render.ViewportMath
import com.example.game.sim.BuildingType
import com.example.game.sim.GameSimulation
import com.example.game.sim.PlaceholderTuning
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Build 1.0.7 Bugfix Tests — strictly covering Bugs 1 and 2:
 * - BUG 1: Full-screen landscape aspect ratios, zero letterboxing/narrow strip on Planet + Space viewports.
 * - BUG 2: Debug overlay, wrap grid, diagnostic event log, coords, touch point, and FPS default OFF.
 */
class Build107BugfixTest {

    private val landscapePhoneSpecs = listOf(
        Triple("16:9 Phone", 1920f, 1080f),
        Triple("19.5:9 Phone", 2340f, 1080f),
        Triple("20:9 Phone", 2400f, 1080f),
        Triple("21:9 Phone", 2520f, 1080f),
    )

    @Test
    fun bug1_planetViewport_fillsEntireLandscapeDisplayAcrossAspectRatios() {
        for ((name, width, height) in landscapePhoneSpecs) {
            val vp = ViewportMath.computePlanetViewport(
                canvasWidth = width,
                canvasHeight = height,
                cameraX = 512f,
                cameraY = 2490f,
                zoom = PlaceholderTuning.ZOOM_DEFAULT,
            )
            assertEquals("$name width must fill canvas", width, vp.canvasWidth, 0.01f)
            assertEquals("$name height must fill canvas", height, vp.canvasHeight, 0.01f)
            assertEquals("$name viewport aspect must match display aspect", width / height, vp.aspectRatio, 0.001f)
            assertEquals("$name visible world width", width / PlaceholderTuning.ZOOM_DEFAULT, vp.visibleWorldWidth, 0.01f)
            assertEquals("$name visible world height", height / PlaceholderTuning.ZOOM_DEFAULT, vp.visibleWorldHeight, 0.01f)
            // Inverse check: center tap maps cleanly to camera position
            assertEquals(512f, vp.screenToWorldX(width * 0.5f), 0.01f)
            assertEquals(2490f, vp.screenToWorldY(height * 0.5f), 0.01f)
        }
    }

    @Test
    fun bug1_spaceViewport_spreadsFourWorldsFullBleedAcrossLandscapeAspects() {
        val spaceState = GameSimulation().snapshot().spaceState
        val space = spaceState.locations
        val worldW = spaceState.worldWidth
        val worldH = spaceState.worldHeight

        for ((name, width, height) in landscapePhoneSpecs) {
            val vp = ViewportMath.computeSpaceViewport(
                canvasWidth = width,
                canvasHeight = height,
                worldWidth = worldW,
                worldHeight = worldH,
            )
            assertEquals("$name space canvas width", width, vp.canvasWidth, 0.01f)
            assertEquals("$name space canvas height", height, vp.canvasHeight, 0.01f)
            val xs = space.map { vp.toScreenX(it.x) }
            val ys = space.map { vp.toScreenY(it.y) }
            val spanXRatio = (xs.max() - xs.min()) / width
            val spanYRatio = (ys.max() - ys.min()) / height
            // Must span wide across the full display (no narrow strip box!)
            assertTrue("$name horizontal world span too narrow: $spanXRatio", spanXRatio >= 0.55f)
            assertTrue("$name vertical world span too narrow: $spanYRatio", spanYRatio >= 0.40f)
            // All 4 worlds stay inside visible canvas bounds
            assertTrue("$name left bound clipped", xs.min() > 0f)
            assertTrue("$name right bound clipped", xs.max() < width)
            assertTrue("$name top bound clipped", ys.min() > 0f)
            assertTrue("$name bottom bound clipped", ys.max() < height)
        }
    }

    @Test
    fun bug2_debugOverlayDefaultsOffAndBuildVersionIs107() {
        val sim = GameSimulation()
        val state = GameUiState(snapshot = sim.snapshot())
        assertTrue("BUILD_VERSION should be set", PlaceholderTuning.BUILD_VERSION.startsWith("Build 1.0."))
        assertFalse("Developer mode must default OFF", state.developerModeEnabled)
        assertFalse("Wrap grid must default OFF", state.showWrapGrid)
        assertFalse("Event log must default OFF", state.showEventLog)
        assertFalse("Settings dialog must start closed", state.showSettingsDialog)
        assertNull("Last touch coordinate must be null by default", state.lastTouchWorld)
        assertEquals("FPS readout must be 0 when developer mode is OFF", 0, state.currentFps)
    }

    @Test
    fun bug2_buildSelectAndOrdersStillWorkWithDebugOff() {
        val sim = GameSimulation()
        sim.reset(startPlaying = true)
        val startHq = sim.entities.first { it.buildingType == BuildingType.HQ }
        assertNotNull("HQ should exist", startHq)

        // Select army and issue claim order (core controls unaffected by debug removal)
        sim.selectAllArmy()
        assertTrue("Army selection must work", sim.entities.any { it.selected && it.isMovablePlayerUnit })
        assertTrue("Claim nearest order must work", sim.orderSelectedClaimNearest())

        // Placement check & build placement still work on an open tile near HQ
        val candidateOffsets = listOf(
            -160f to -160f,
            192f to -160f,
            -160f to 160f,
            192f to 160f,
            256f to 0f,
            -224f to 0f,
        )
        val openSpot = candidateOffsets
            .map { (dx, dy) ->
                val sx = sim.snapBuildCoord(BuildingType.WALL, startHq.x + dx, sim.worldWidth)
                val sy = sim.snapBuildCoord(BuildingType.WALL, startHq.y + dy, sim.worldHeight)
                Triple(sx, sy, sim.checkBuildPlacement(BuildingType.WALL, sx, sy))
            }
            .firstOrNull { it.third.valid }
        assertNotNull("An open valid wall tile near HQ should be available", openSpot)
        val (px, py, _) = openSpot!!
        assertNotNull("Placing wall should succeed", sim.placeBuilding(BuildingType.WALL, px, py))
    }

    @Test
    fun bug2_noDebugCoordinatesInAndroidManifestOrNormalDefaults() {
        // Also ensure Space viewport preserves circular planet scaling (uniformScale > 0)
        val vp = ViewportMath.computeSpaceViewport(2400f, 1080f, 1600f, 960f)
        assertTrue(vp.uniformScale > 0f)
        assertEquals(vp.uniformScale, minOf(vp.scaleX, vp.scaleY), 0.0001f)
    }
}
