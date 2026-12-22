package com.example.game.sprites

import androidx.compose.ui.graphics.ImageBitmap
import kotlin.random.Random

/**
 * Generates and caches all crisp pixel sprites + silhouette-preserving Flood infestation overlays
 * + seamless wrapped ground tile bitmap.
 */
object SpriteAtlas {
    private val baseCanvases = HashMap<UnitSpriteId, PixelCanvas>()
    private val baseBitmaps = HashMap<UnitSpriteId, ImageBitmap>()
    private val infestedBitmaps = HashMap<Pair<UnitSpriteId, Int>, ImageBitmap>()
    private var groundTileBitmap: ImageBitmap? = null

    @Synchronized
    fun get(id: UnitSpriteId): ImageBitmap {
        baseBitmaps[id]?.let { return it }
        val canvas = getCanvas(id)
        val bmp = canvas.toImageBitmap()
        baseBitmaps[id] = bmp
        return bmp
    }

    /**
     * Stage 1..3 biomass overlay strictly over the original entity silhouette.
     */
    @Synchronized
    fun getInfested(id: UnitSpriteId, stage: Int): ImageBitmap {
        val clamped = stage.coerceIn(1, 3)
        val key = id to clamped
        infestedBitmaps[key]?.let { return it }
        val canvas = getCanvas(id).copy()
        canvas.applyInfestationOverlay(seed = id.ordinal * 97 + clamped * 13, stage = clamped)
        val bmp = canvas.toImageBitmap()
        infestedBitmaps[key] = bmp
        return bmp
    }

    @Synchronized
    fun getCanvas(id: UnitSpriteId): PixelCanvas {
        baseCanvases[id]?.let { return it }
        val c = PixelCanvas(id.widthPx, id.heightPx)
        when {
            id.category == SpriteCategory.UNSC_BASE -> UnscBaseSpritePainter.draw(id, c)
            id.faction == SpriteFaction.UNSC -> UnscSpritePainter.draw(id, c)
            id.faction == SpriteFaction.PASSIVE -> PassiveSpritePainter.draw(id, c)
            else -> FloodSpritePainter.draw(id, c)
        }
        baseCanvases[id] = c
        return c
    }

    /**
     * Seamless 128x128 pixel tactical terrain tile (muted olive-earth/concrete so silhouettes pop).
     */
    @Synchronized
    fun getGroundTile(): ImageBitmap {
        groundTileBitmap?.let { return it }
        val size = 128
        val c = PixelCanvas(size, size)
        val rng = Random(1337)
        val base = 0xFF283024.toInt()
        val shade1 = 0xFF232A20.toInt()
        val shade2 = 0xFF2E3829.toInt()
        val rock = 0xFF3A4236.toInt()
        val dirt = 0xFF363326.toInt()

        c.rect(0, 0, size, size, base)
        // Soft mottled pixel patches wrapping across tile boundaries
        repeat(28) {
            val px = rng.nextInt(size)
            val py = rng.nextInt(size)
            val col = when (rng.nextInt(4)) {
                0 -> shade1
                1 -> shade2
                2 -> dirt
                else -> rock
            }
            val r = 2 + rng.nextInt(5)
            for (dy in -r..r) {
                for (dx in -r..r) {
                    if (dx * dx + dy * dy <= r * r && rng.nextFloat() < 0.7f) {
                        c.set((px + dx + size) % size, (py + dy + size) % size, col)
                    }
                }
            }
        }
        // Subtle pixel grain
        repeat(260) {
            val px = rng.nextInt(size)
            val py = rng.nextInt(size)
            c.set(px, py, if (rng.nextBoolean()) shade1 else shade2)
        }
        val bmp = c.toImageBitmap()
        groundTileBitmap = bmp
        return bmp
    }
}
