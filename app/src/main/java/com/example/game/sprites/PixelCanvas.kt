package com.example.game.sprites

import android.graphics.Bitmap
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.random.Random

/**
 * Integer pixel raster helper for crisp top-down pixel art with zero anti-aliasing.
 */
class PixelCanvas(val width: Int, val height: Int) {
    private val pixels = IntArray(width * height)

    fun get(x: Int, y: Int): Int =
        if (x in 0 until width && y in 0 until height) pixels[y * width + x] else 0

    fun set(x: Int, y: Int, color: Int) {
        if (x in 0 until width && y in 0 until height) {
            pixels[y * width + x] = color
        }
    }

    fun setSym(x: Int, y: Int, color: Int) {
        set(x, y, color)
        set(width - 1 - x, y, color)
    }

    fun rect(x: Int, y: Int, w: Int, h: Int, color: Int) {
        val x0 = max(0, x)
        val y0 = max(0, y)
        val x1 = min(width, x + w)
        val y1 = min(height, y + h)
        for (py in y0 until y1) {
            val row = py * width
            for (px in x0 until x1) {
                pixels[row + px] = color
            }
        }
    }

    fun rectSym(x: Int, y: Int, w: Int, h: Int, color: Int) {
        rect(x, y, w, h, color)
        rect(width - x - w, y, w, h, color)
    }

    fun strokeRect(x: Int, y: Int, w: Int, h: Int, color: Int) {
        if (w <= 0 || h <= 0) return
        rect(x, y, w, 1, color)
        rect(x, y + h - 1, w, 1, color)
        rect(x, y, 1, h, color)
        rect(x + w - 1, y, 1, h, color)
    }

    fun ellipse(cx: Float, cy: Float, rx: Float, ry: Float, color: Int) {
        if (rx <= 0f || ry <= 0f) return
        val x0 = max(0, (cx - rx - 1).toInt())
        val x1 = min(width - 1, (cx + rx + 1).toInt())
        val y0 = max(0, (cy - ry - 1).toInt())
        val y1 = min(height - 1, (cy + ry + 1).toInt())
        for (y in y0..y1) {
            val dy = (y + 0.5f - cy) / ry
            for (x in x0..x1) {
                val dx = (x + 0.5f - cx) / rx
                if (dx * dx + dy * dy <= 1f) {
                    pixels[y * width + x] = color
                }
            }
        }
    }

    fun circle(cx: Float, cy: Float, r: Float, color: Int) = ellipse(cx, cy, r, r, color)

    fun ring(cx: Float, cy: Float, rOuter: Float, rInner: Float, color: Int) {
        val x0 = max(0, (cx - rOuter - 1).toInt())
        val x1 = min(width - 1, (cx + rOuter + 1).toInt())
        val y0 = max(0, (cy - rOuter - 1).toInt())
        val y1 = min(height - 1, (cy + rOuter + 1).toInt())
        val ro2 = rOuter * rOuter
        val ri2 = rInner * rInner
        for (y in y0..y1) {
            val dy = y + 0.5f - cy
            for (x in x0..x1) {
                val dx = x + 0.5f - cx
                val d2 = dx * dx + dy * dy
                if (d2 <= ro2 && d2 >= ri2) {
                    pixels[y * width + x] = color
                }
            }
        }
    }

    fun line(x0: Int, y0: Int, x1: Int, y1: Int, color: Int, thickness: Int = 1) {
        val steps = max(abs(x1 - x0), abs(y1 - y0)).coerceAtLeast(1)
        val half = thickness / 2
        for (i in 0..steps) {
            val t = i.toFloat() / steps
            val px = (x0 + (x1 - x0) * t).roundToInt()
            val py = (y0 + (y1 - y0) * t).roundToInt()
            if (thickness <= 1) {
                set(px, py, color)
            } else {
                rect(px - half, py - half, thickness, thickness, color)
            }
        }
    }

    fun lineSym(x0: Int, y0: Int, x1: Int, y1: Int, color: Int, thickness: Int = 1) {
        line(x0, y0, x1, y1, color, thickness)
        line(width - 1 - x0, y0, width - 1 - x1, y1, color, thickness)
    }

    fun polygon(points: List<Pair<Int, Int>>, color: Int) {
        if (points.size < 3) return
        val minY = max(0, points.minOf { it.second })
        val maxY = min(height - 1, points.maxOf { it.second })
        val xs = FloatArray(points.size)
        for (y in minY..maxY) {
            val fy = y + 0.5f
            var count = 0
            var j = points.size - 1
            for (i in points.indices) {
                val yi = points[i].second.toFloat()
                val yj = points[j].second.toFloat()
                val xi = points[i].first.toFloat()
                val xj = points[j].first.toFloat()
                if ((yi < fy && yj >= fy) || (yj < fy && yi >= fy)) {
                    xs[count++] = xi + (fy - yi) / (yj - yi) * (xj - xi)
                }
                j = i
            }
            // Insertion sort tiny array
            for (a in 1 until count) {
                val key = xs[a]
                var b = a - 1
                while (b >= 0 && xs[b] > key) {
                    xs[b + 1] = xs[b]
                    b--
                }
                xs[b + 1] = key
            }
            var k = 0
            while (k + 1 < count) {
                val startX = max(0, xs[k].roundToInt())
                val endX = min(width - 1, xs[k + 1].roundToInt())
                for (x in startX..endX) {
                    pixels[y * width + x] = color
                }
                k += 2
            }
        }
    }

    /**
     * Draw a 1-pixel opaque outline around all non-transparent pixels.
     */
    fun addOutline(outlineColor: Int = SpritePalettes.OUTLINE) {
        val copy = pixels.copyOf()
        for (y in 0 until height) {
            for (x in 0 until width) {
                if ((copy[y * width + x] ushr 24) != 0) continue
                val adj = (x > 0 && (copy[y * width + x - 1] ushr 24) != 0) ||
                    (x < width - 1 && (copy[y * width + x + 1] ushr 24) != 0) ||
                    (y > 0 && (copy[(y - 1) * width + x] ushr 24) != 0) ||
                    (y < height - 1 && (copy[(y + 1) * width + x] ushr 24) != 0)
                if (adj) {
                    pixels[y * width + x] = outlineColor
                }
            }
        }
    }

    /**
     * Apply organic Flood biomass overlay strictly over existing opaque silhouette pixels
     * plus minimal creeping border tendrils so the player recognizes what was lost.
     */
    fun applyInfestationOverlay(seed: Int, stage: Int = 2) {
        val rng = Random(seed)
        val base = pixels.copyOf()
        val coverage = when (stage) {
            1 -> 0.28f
            2 -> 0.56f
            else -> 0.80f
        }
        // Creeping blobs originating from a few anchor points inside the silhouette
        val opaquePoints = ArrayList<Pair<Int, Int>>()
        for (y in 0 until height) {
            for (x in 0 until width) {
                if ((base[y * width + x] ushr 24) != 0) {
                    opaquePoints.add(x to y)
                }
            }
        }
        if (opaquePoints.isEmpty()) return

        val blobCount = ((opaquePoints.size / 140) + 5) * stage
        val blobCenters = ArrayList<Triple<Int, Int, Float>>()
        repeat(blobCount) {
            val pt = opaquePoints[rng.nextInt(opaquePoints.size)]
            val r = (min(width, height) * (0.06f + rng.nextFloat() * 0.14f)).coerceAtLeast(2.2f)
            blobCenters.add(Triple(pt.first, pt.second, r))
        }

        for (y in 0 until height) {
            for (x in 0 until width) {
                val orig = base[y * width + x]
                if ((orig ushr 24) == 0) continue
                var bestRatio = 99f
                for ((cx, cy, r) in blobCenters) {
                    val dx = (x - cx).toFloat()
                    val dy = (y - cy).toFloat()
                    val ratio = (dx * dx + dy * dy) / (r * r)
                    if (ratio < bestRatio) bestRatio = ratio
                }
                if (bestRatio < coverage + rng.nextFloat() * 0.35f) {
                    pixels[y * width + x] = when {
                        bestRatio < 0.14f && rng.nextFloat() < 0.7f -> SpritePalettes.FLOOD_TOXIC_BRIGHT
                        bestRatio < 0.30f && rng.nextFloat() < 0.65f -> SpritePalettes.FLOOD_TOXIC
                        bestRatio < 0.52f -> SpritePalettes.FLOOD_FLESH
                        bestRatio < 0.78f -> SpritePalettes.FLOOD_FLESH_DARK
                        else -> SpritePalettes.FLOOD_BROWN
                    }
                }
            }
        }

        // Small creeping tendrils on the edge
        val tendrilCount = 3 + stage * 2
        repeat(tendrilCount) {
            val pt = opaquePoints[rng.nextInt(opaquePoints.size)]
            val dx = if (pt.first < width / 2) -1 else 1
            val dy = if (pt.second < height / 2) -1 else 1
            var tx = pt.first
            var ty = pt.second
            repeat(2 + stage) {
                if (rng.nextBoolean()) tx += dx else ty += dy
                if (tx in 0 until width && ty in 0 until height) {
                    set(tx, ty, if (rng.nextFloat() < 0.3f) SpritePalettes.FLOOD_TOXIC else SpritePalettes.FLOOD_BROWN)
                }
            }
        }
    }

    fun copy(): PixelCanvas {
        val c = PixelCanvas(width, height)
        System.arraycopy(pixels, 0, c.pixels, 0, pixels.size)
        return c
    }

    fun toPixelsCopy(): IntArray = pixels.copyOf()

    fun toImageBitmap(): ImageBitmap {
        val bmp = Bitmap.createBitmap(pixels, width, height, Bitmap.Config.ARGB_8888)
        return bmp.asImageBitmap()
    }
}
