package com.example

import com.example.game.render.ViewportMath
import com.example.game.sim.ArenaMath
import com.example.game.sim.BuildingType
import com.example.game.sim.GameSimulation
import com.example.game.sim.PlaceholderTuning
import com.example.game.sim.SpaceCatalog
import com.example.game.sim.WrapMath
import com.example.game.sprites.SpriteCategory
import com.example.game.sprites.SpriteFaction
import com.example.game.sprites.UnitSpriteId
import com.example.ui.computeThumbnailFit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

/**
 * Build 1.0.8 Bugfix Tests — strictly covering Bugs 36 and 37:
 * - BUG 36: Every sprite (all 63: 54 locked + 9 base) fits completely uncropped, centered, aspect-preserved
 *   inside the fixed Unit Index thumbnail box, and all 5 filter buckets add up accurately.
 * - BUG 37: Planet/Ring surface maps are non-wrapping BOX ARENAS (units/orders/camera/build stop at boundary).
 *   Space strategic layer REMAINS wrapped with 4 destinations spread far apart (no clustering/cutoff).
 */
class Build108BugfixTest {

    @Test
    fun bug36_all63SpritesFitUncroppedCenteredAspectPreservedInThumbnailBox() {
        val boxPx = 204f // ~68dp @ 3x density
        val padPx = 18f // ~6dp @ 3x density
        val allSprites = UnitSpriteId.entries
        assertEquals("Expected 63 total sprites (54 roster + 9 base)", 63, allSprites.size)

        for (sprite in allSprites) {
            val fit = computeThumbnailFit(
                spriteWidth = sprite.widthPx,
                spriteHeight = sprite.heightPx,
                boxWidth = boxPx,
                boxHeight = boxPx,
                innerPadding = padPx,
            )
            // Fully inside box bounds with zero crop
            assertTrue("${sprite.name} left clipped", fit.offsetX >= padPx - 1f)
            assertTrue("${sprite.name} top clipped", fit.offsetY >= padPx - 1f)
            assertTrue("${sprite.name} right clipped", fit.offsetX + fit.width <= boxPx - padPx + 1f)
            assertTrue("${sprite.name} bottom clipped", fit.offsetY + fit.height <= boxPx - padPx + 1f)
            // Centered horizontally & vertically
            val centerX = fit.offsetX + fit.width * 0.5f
            val centerY = fit.offsetY + fit.height * 0.5f
            assertEquals("${sprite.name} X center", boxPx * 0.5f, centerX, 1.5f)
            assertEquals("${sprite.name} Y center", boxPx * 0.5f, centerY, 1.5f)
            // Aspect ratio preserved (within rounding tolerance)
            val srcAspect = sprite.widthPx.toFloat() / sprite.heightPx.toFloat()
            val dstAspect = fit.width.toFloat() / fit.height.toFloat()
            assertEquals("${sprite.name} aspect ratio", srcAspect, dstAspect, 0.05f)
        }
    }

    @Test
    fun bug36_unitIndexFiltersPartitionAll63Sprites() {
        val all = UnitSpriteId.entries
        val unsc = all.filter { it.faction == SpriteFaction.UNSC && it.category != SpriteCategory.UNSC_BASE }
        val base = all.filter { it.category == SpriteCategory.UNSC_BASE }
        val passive = all.filter { it.faction == SpriteFaction.PASSIVE }
        val flood = all.filter { it.faction == SpriteFaction.FLOOD }
        assertEquals(19, unsc.size)
        assertEquals(9, base.size)
        assertEquals(27, passive.size)
        assertEquals(8, flood.size)
        assertEquals(all.size, unsc.size + base.size + passive.size + flood.size)
    }

    @Test
    fun bug37_planetUnitHitsBoxArenaBoundaryAndStopsWithoutWrapping() {
        val sim = GameSimulation()
        sim.reset(startPlaying = true)
        val marine = sim.spawnMarineSquad(x = 80f, y = 1600f, selected = true)
        val minBound = marine.radius + 8f

        // Order far outside the left wall (-500, 1600) — must clamp inside arena, NOT wrap to 2700+!
        sim.issueOrderAt(-500f, 1600f)
        assertTrue("Order targetX must clamp inside left boundary, was ${marine.targetX}", marine.targetX >= minBound)
        assertTrue("Order targetX must NOT wrap to right side, was ${marine.targetX}", marine.targetX < sim.worldWidth * 0.5f)

        // Simulate 10 seconds moving west into boundary
        repeat(200) { sim.tick(0.05f) }
        assertTrue("Marine must stop at left wall (>= $minBound), was ${marine.x}", marine.x >= minBound - 0.1f)
        assertTrue("Marine must NOT wrap to right side, was ${marine.x}", marine.x < 200f)

        // Test out-of-bounds building rejection
        val badCheck = sim.checkBuildPlacement(BuildingType.WALL, -20f, 500f)
        assertFalse("Building outside box arena must be rejected", badCheck.valid)
    }

    @Test
    fun bug37_planetCameraClampsInsideBoxArenaAndNeverWraps() {
        val world = PlaceholderTuning.WORLD_WIDTH
        val viewW = 1920f / PlaceholderTuning.ZOOM_DEFAULT
        val half = viewW * 0.5f
        assertEquals(half, ArenaMath.clampCameraAxis(-800f, viewW, world), 0.01f)
        assertEquals(world - half, ArenaMath.clampCameraAxis(world + 800f, viewW, world), 0.01f)
        // Euclidean distance (NOT wrapped) from 10 to 3190 is 3180, NOT 20!
        assertEquals(3180f, ArenaMath.distance(10f, 0f, 3190f, 0f), 0.01f)
    }

    @Test
    fun bug37_spaceRemainsWrappedAndFourWorldsAreFarApartWithoutClustering() {
        assertTrue("BUILD_VERSION should be set", PlaceholderTuning.BUILD_VERSION.startsWith("Build 1.0."))
        val spaceState = GameSimulation().snapshot().spaceState
        val locs = spaceState.locations
        assertEquals(4, locs.size)

        // Check every pair has generous wrapped separation (no clustering!)
        for (i in locs.indices) {
            for (j in i + 1 until locs.size) {
                val wrappedDist = WrapMath.distance(
                    locs[i].x,
                    locs[i].y,
                    locs[j].x,
                    locs[j].y,
                    spaceState.worldWidth,
                    spaceState.worldHeight,
                )
                assertTrue(
                    "Space worlds ${locs[i].name} & ${locs[j].name} too close (wrapped dist=$wrappedDist)",
                    wrappedDist >= 550f,
                )
            }
        }

        // Verify Space camera wraps cleanly from left edge to opposite side
        val vpLeft = ViewportMath.computeSpaceViewport(
            canvasWidth = 2400f,
            canvasHeight = 1080f,
            worldWidth = SpaceCatalog.SPACE_WIDTH,
            worldHeight = SpaceCatalog.SPACE_HEIGHT,
            cameraX = 10f,
            cameraY = SpaceCatalog.SPACE_HEIGHT * 0.5f,
        )
        // World at x = 1790 sits only 20u left of cameraX=10 across the wrapped seam!
        val sxWrapped = vpLeft.toScreenX(1790f)
        assertTrue("Wrapped Space world at x=1790 should appear just left of screen center (sx=$sxWrapped)", sxWrapped < 1200f && sxWrapped > 1100f)
        assertTrue("Distance across edge wraps cleanly", abs(vpLeft.deltaScreenX(10f, 1790f)) < 40f)
    }
}
