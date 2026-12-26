package com.example.ui

import android.graphics.Bitmap
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Static 2D pixel-art main menu scene and "FLOOD FOOD" title renderer.
 * Built once and cached as ImageBitmaps rendered with FilterQuality.None.
 * Zero animation, zero moving ships, zero battle scene, original pixel art.
 */
object MainMenuPixelArt {

    private val BAYER_4X4 = arrayOf(
        intArrayOf(0, 8, 2, 10),
        intArrayOf(12, 4, 14, 6),
        intArrayOf(3, 11, 1, 9),
        intArrayOf(15, 7, 13, 5),
    )

    private const val BG_W = 480
    private const val BG_H = 270

    private const val TITLE_W = 234
    private const val TITLE_H = 68

    @Volatile
    private var cachedBg: ImageBitmap? = null

    @Volatile
    private var cachedTitle: ImageBitmap? = null

    fun backgroundBitmap(): ImageBitmap {
        cachedBg?.let { return it }
        val px = IntArray(BG_W * BG_H)
        renderStarfieldAndNebula(px, BG_W, BG_H)
        renderStars(px, BG_W, BG_H)
        renderRingArc(px, BG_W, BG_H)
        renderDesertPlanet(px, BG_W, BG_H)
        renderCornerBiomass(px, BG_W, BG_H)
        val bmp = Bitmap.createBitmap(px, BG_W, BG_H, Bitmap.Config.ARGB_8888)
        return bmp.asImageBitmap().also { cachedBg = it }
    }

    fun titleBitmap(): ImageBitmap {
        cachedTitle?.let { return it }
        val px = IntArray(TITLE_W * TITLE_H)
        renderTitleGraphic(px, TITLE_W, TITLE_H)
        val bmp = Bitmap.createBitmap(px, TITLE_W, TITLE_H, Bitmap.Config.ARGB_8888)
        return bmp.asImageBitmap().also { cachedTitle = it }
    }

    // ---------- Deterministic hash / value noise ----------

    private fun hash2(x: Int, y: Int, seed: Int = 1337): Int {
        var n = x * 374761393 + y * 668265263 + seed * 1442695041
        n = (n xor (n ushr 13)) * 1274126177
        return n xor (n ushr 16)
    }

    private fun rand01(x: Int, y: Int, seed: Int = 1337): Float {
        return (hash2(x, y, seed) and 0x7FFFFFFF).toFloat() / 0x7FFFFFFF.toFloat()
    }

    private fun smoothNoise(x: Float, y: Float, scale: Float, seed: Int): Float {
        val sx = x / scale
        val sy = y / scale
        val ix = floor(sx).toInt()
        val iy = floor(sy).toInt()
        val fx = sx - ix
        val fy = sy - iy
        val ux = fx * fx * (3f - 2f * fx)
        val uy = fy * fy * (3f - 2f * fy)
        val a = rand01(ix, iy, seed)
        val b = rand01(ix + 1, iy, seed)
        val c = rand01(ix, iy + 1, seed)
        val d = rand01(ix + 1, iy + 1, seed)
        val ab = a + (b - a) * ux
        val cd = c + (d - c) * ux
        return ab + (cd - ab) * uy
    }

    private fun fbm(x: Float, y: Float, baseScale: Float, seed: Int): Float {
        var sum = 0f
        var amp = 0.5f
        var scale = baseScale
        var totalAmp = 0f
        repeat(3) {
            sum += smoothNoise(x, y, scale, seed + it * 97) * amp
            totalAmp += amp
            amp *= 0.5f
            scale *= 0.5f
        }
        return sum / totalAmp
    }

    private fun setPx(px: IntArray, w: Int, h: Int, x: Int, y: Int, argb: Int) {
        if (x in 0 until w && y in 0 until h) {
            px[y * w + x] = argb
        }
    }

    private fun blendPx(px: IntArray, w: Int, h: Int, x: Int, y: Int, argb: Int, alpha: Float) {
        if (x !in 0 until w || y !in 0 until h) return
        val a = alpha.coerceIn(0f, 1f)
        val dst = px[y * w + x]
        val dr = (dst shr 16) and 0xFF
        val dg = (dst shr 8) and 0xFF
        val db = dst and 0xFF
        val sr = (argb shr 16) and 0xFF
        val sg = (argb shr 8) and 0xFF
        val sb = argb and 0xFF
        val r = (dr + (sr - dr) * a).toInt().coerceIn(0, 255)
        val g = (dg + (sg - dg) * a).toInt().coerceIn(0, 255)
        val b = (db + (sb - db) * a).toInt().coerceIn(0, 255)
        px[y * w + x] = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
    }

    private fun bayer(x: Int, y: Int): Float = BAYER_4X4[y and 3][x and 3] / 16f

    // ---------- 1. Deep Starfield & Subtle Pixel Nebula ----------

    private fun renderStarfieldAndNebula(px: IntArray, w: Int, h: Int) {
        val c0 = 0xFF02040B.toInt()
        val c1 = 0xFF050D1E.toInt()
        val c2 = 0xFF081630.toInt()
        val c3 = 0xFF0D2347.toInt()

        for (y in 0 until h) {
            for (x in 0 until w) {
                val nx = x.toFloat() / w
                val ny = y.toFloat() / h
                // Faint sweeping diagonal deep-space cloud band
                val n = fbm(x.toFloat(), y.toFloat(), 58f, 401)
                val band = 1f - abs((ny - (0.36f + 0.35f * (nx - 0.5f))) * 1.9f)
                val radialLeft = 1f - sqrt((nx - 0.22f) * (nx - 0.22f) + (ny - 0.65f) * (ny - 0.65f)) * 1.8f
                val density = (n * 0.72f + band.coerceAtLeast(0f) * 0.24f + radialLeft.coerceAtLeast(0f) * 0.26f)
                val d = bayer(x, y)
                val col = when {
                    density > 0.78f + d * 0.14f -> c3
                    density > 0.58f + d * 0.14f -> c2
                    density > 0.38f + d * 0.16f -> c1
                    else -> c0
                }
                px[y * w + x] = col
            }
        }
    }

    private fun renderStars(px: IntArray, w: Int, h: Int) {
        // Fine pixel dust stars
        val palette = intArrayOf(
            0xFFDCEEFF.toInt(),
            0xFFA6D2F7.toInt(),
            0xFF7FA6CF.toInt(),
            0xFFF0D4A0.toInt(),
            0xFF7EDFE2.toInt(),
        )
        for (i in 0 until 320) {
            val sx = (rand01(i, 1, 709) * w).toInt().coerceIn(0, w - 1)
            val sy = (rand01(i, 2, 709) * h).toInt().coerceIn(0, h - 1)
            val bright = rand01(i, 3, 709)
            val col = palette[(rand01(i, 4, 709) * palette.size).toInt().coerceIn(0, palette.lastIndex)]
            if (bright > 0.88f) {
                setPx(px, w, h, sx, sy, 0xFFFFFFFF.toInt())
                blendPx(px, w, h, sx - 1, sy, col, 0.45f)
                blendPx(px, w, h, sx + 1, sy, col, 0.45f)
                blendPx(px, w, h, sx, sy - 1, col, 0.45f)
                blendPx(px, w, h, sx, sy + 1, col, 0.45f)
            } else if (bright > 0.42f) {
                setPx(px, w, h, sx, sy, col)
            } else {
                blendPx(px, w, h, sx, sy, col, 0.42f)
            }
        }

        // Crisp 4-point pixel diamond glint stars (matching reference corners/left sky)
        val glints = arrayOf(
            intArrayOf(46, 178, 3),
            intArrayOf(73, 198, 4),
            intArrayOf(18, 224, 3),
            intArrayOf(128, 70, 2),
            intArrayOf(196, 118, 2),
            intArrayOf(372, 34, 3),
            intArrayOf(418, 12, 2),
            intArrayOf(212, 240, 2),
            intArrayOf(154, 244, 3),
            intArrayOf(316, 168, 2),
        )
        for (g in glints) {
            val gx = g[0]
            val gy = g[1]
            val r = g[2]
            setPx(px, w, h, gx, gy, 0xFFFFFFFF.toInt())
            for (k in 1..r) {
                val a = (1f - k.toFloat() / (r + 1)) * 0.85f
                val col = if (k == 1) 0xFFB8ECFF.toInt() else 0xFF4F9EDB.toInt()
                blendPx(px, w, h, gx - k, gy, col, a)
                blendPx(px, w, h, gx + k, gy, col, a)
                blendPx(px, w, h, gx, gy - k, col, a)
                blendPx(px, w, h, gx, gy + k, col, a)
            }
        }
    }

    // ---------- 2. Massive Sweeping Ring Arc Band ----------

    private fun renderRingArc(px: IntArray, w: Int, h: Int) {
        val rimDark = 0xFF0A2430.toInt()
        val rimMid = 0xFF1E8E99.toInt()
        val rimBright = 0xFF55E0DA.toInt()

        val hullDark = 0xFF09131F.toInt()
        val hullMid = 0xFF112234.toInt()
        val hullLight = 0xFF1A3147.toInt()
        val hullSeam = 0xFF050B14.toInt()

        for (x in 0 until w) {
            val u = x.toFloat() / w
            // Curve dips from top-left (y≈22) through lower-center (y≈158) up toward right edge (y≈46)
            val d = u - 0.60f
            val rightLift = if (u > 0.60f) (u - 0.60f) * (u - 0.60f) * 330f else 0f
            val centerY = 158f - 375f * d * d - rightLift
            val halfW = 12f + 16f * u // Wider on the near outer-hull right curve
            val topY = (centerY - halfW).toInt()
            val botY = (centerY + halfW).toInt()

            // Terrain covers left/center inner side, jagged transition into shadowed hull
            val edgeNoise = (smoothNoise(x.toFloat(), 11f, 9f, 513) - 0.5f) * 0.12f
            val terrainCutoff = 0.60f + edgeNoise

            for (y in (topY - 2)..(botY + 2)) {
                if (y !in 0 until h) continue
                val rel = (y - centerY) / halfW // -1 = upper edge, +1 = lower edge

                // Thin dark atmospheric outer lip
                if (rel < -1.04f || rel > 1.04f) continue
                if (abs(rel) > 0.96f) {
                    setPx(px, w, h, x, y, rimDark)
                    continue
                }

                // Chunky teal rim walls along top and bottom borders
                if (abs(rel) > 0.84f) {
                    val rib = ((x + (if (rel > 0) 2 else 0)) % 7 == 0)
                    val col = when {
                        abs(rel) < 0.90f && !rib && u < 0.78f -> rimBright
                        abs(rel) < 0.92f -> rimMid
                        else -> rimDark
                    }
                    setPx(px, w, h, x, y, col)
                    continue
                }

                // Inner face: habitable terrain on left/center, shadowed outer hull on right
                val inTerrainBand = u < terrainCutoff && !(u > 0.50f && rel > 0.45f)
                if (inTerrainBand) {
                    // Project along ring surface coordinates so continents curve naturally along the band
                    val s = x * 1.15f
                    val t = (rel + 0.84f) / 1.68f // 0..1 across terrain strip
                    val elev = fbm(s, t * 44f, 18f, 811)
                    val detail = smoothNoise(s, t * 50f, 5f, 919)
                    val cloud = fbm(s + 90f, t * 38f + 12f, 13f, 977)
                    val borderFade = if (u > terrainCutoff - 0.06f) {
                        ((terrainCutoff - u) / 0.06f).coerceIn(0f, 1f)
                    } else 1f

                    val terrainCol = when {
                        // Crisp white clouds over terrain
                        cloud > 0.70f -> if (detail > 0.52f) 0xFFE6F5FA.toInt() else 0xFFBCD9E6.toInt()
                        // Deep to shallow ocean
                        elev < 0.42f -> if (elev < 0.31f) 0xFF16437A.toInt() else 0xFF2162AC.toInt()
                        elev < 0.47f -> 0xFF338DC2.toInt()
                        // Sandy coastlines
                        elev < 0.52f -> 0xFFCDB986.toInt()
                        // Lush green forest & meadows
                        elev < 0.64f -> if (detail > 0.48f) 0xFF5FA34C.toInt() else 0xFF3D7D3E.toInt()
                        elev < 0.73f -> 0xFF2B5D32.toInt()
                        // Highland ridges & pale peaks
                        elev < 0.80f -> 0xFF9A9A8A.toInt()
                        else -> 0xFFD9DFD7.toInt()
                    }
                    // Inner rim drop shadows so band feels recessed between metallic rails
                    val edgeShade = when {
                        t < 0.12f || t > 0.88f -> 0.62f
                        else -> 1f
                    }
                    val shaded = multiplyColor(terrainCol, edgeShade * (0.35f + 0.65f * borderFade))
                    setPx(px, w, h, x, y, shaded)
                } else {
                    // Shadowed metallic outer hull with ribbed armor plates & pinpoint beacons
                    val panelX = (x + (rel * 6f).toInt())
                    val seamV = (panelX % 18 == 0)
                    val seamH = (abs((rel * 4.5f) - floor(rel * 4.5f)) < 0.11f)
                    val plateHash = rand01(panelX / 18, floor((rel + 1f) * 2.5f).toInt(), 307)
                    var col = when {
                        seamV || seamH -> hullSeam
                        plateHash > 0.76f -> hullLight
                        plateHash > 0.28f -> hullMid
                        else -> hullDark
                    }
                    // Soft cyan sheen near the curved upper lip
                    if (rel < -0.58f && !seamV) {
                        col = blendColor(col, 0xFF1F6F7E.toInt(), 0.28f)
                    }
                    // Sparse tiny hull window/beacon lights
                    val winSeed = rand01(x / 2, y / 2, 613)
                    if (!seamV && !seamH && winSeed > 0.991f) {
                        col = if (winSeed > 0.996f) 0xFF4BE3DF.toInt() else 0xFFB8924C.toInt()
                    } else if (!seamV && !seamH && winSeed < 0.008f) {
                        col = 0xFF1E5D6B.toInt()
                    }
                    setPx(px, w, h, x, y, col)
                }
            }
        }
    }

    // ---------- 3. Far Desert Planet ----------

    private fun renderDesertPlanet(px: IntArray, w: Int, h: Int) {
        val cx = 86f
        val cy = 158f
        val r = 22f
        val lx = -0.62f
        val ly = -0.55f
        val lz = 0.56f

        for (y in (cy - r - 2).toInt()..(cy + r + 2).toInt()) {
            for (x in (cx - r - 2).toInt()..(cx + r + 2).toInt()) {
                val dx = x - cx
                val dy = y - cy
                val distSq = dx * dx + dy * dy
                if (distSq > r * r) {
                    // Very faint 1px warm sunlit atmosphere rim
                    if (distSq <= (r + 1.15f) * (r + 1.15f) && dx < 6f && dy < 6f) {
                        blendPx(px, w, h, x, y, 0xFFD9974A.toInt(), 0.16f)
                    }
                    continue
                }
                val dz = sqrt((r * r - distSq).coerceAtLeast(0f))
                val nx = dx / r
                val ny = dy / r
                val nz = dz / r
                val ndotl = (nx * lx + ny * ly + nz * lz).coerceIn(0f, 1f)

                // Tilted swirling desert dune / storm bands
                val rotY = ny * 0.92f - nx * 0.34f
                val band = sin((rotY * 14f + smoothNoise(x.toFloat(), y.toFloat(), 6f, 223) * 2.2f).toDouble()).toFloat()
                val mottling = smoothNoise(x.toFloat(), y.toFloat(), 4f, 449)
                val lit = ndotl + (bayer(x, y) - 0.5f) * 0.18f + (band * 0.08f) + (mottling - 0.5f) * 0.10f

                val col = when {
                    lit > 0.72f -> 0xFFF4C57C.toInt()
                    lit > 0.54f -> 0xFFDFA05A.toInt()
                    lit > 0.38f -> 0xFFB87039.toInt()
                    lit > 0.24f -> 0xFF8C4A28.toInt()
                    lit > 0.12f -> 0xFF5A2B1D.toInt()
                    else -> 0xFF2B1312.toInt()
                }
                setPx(px, w, h, x, y, col)
            }
        }
    }

    // ---------- 4. Faint Corner Biomass Creep (Bottom-Right) ----------

    private fun renderCornerBiomass(px: IntArray, w: Int, h: Int) {
        // Dark organic base mass hugging bottom-right
        val blobs = arrayOf(
            intArrayOf(468, 260, 26),
            intArrayOf(442, 264, 21),
            intArrayOf(414, 268, 17),
            intArrayOf(472, 232, 18),
            intArrayOf(454, 240, 15),
            intArrayOf(432, 246, 12),
            intArrayOf(390, 270, 14),
            intArrayOf(364, 272, 11),
            intArrayOf(476, 206, 13),
        )
        for (b in blobs) {
            drawBiomassSac(px, w, h, b[0], b[1], b[2], alpha = 0.72f)
        }

        // Subtle creeping pixel tendrils reaching left and upward
        drawTendril(px, w, h, 434f, 250f, -1f, -0.35f, 68, 2.2f, 0xFF5A1836.toInt(), 0xFF8C2A4B.toInt(), 0.70f)
        drawTendril(px, w, h, 405f, 261f, -1f, -0.18f, 94, 1.9f, 0xFF4D152F.toInt(), 0xFF7E2443.toInt(), 0.65f)
        drawTendril(px, w, h, 368f, 266f, -1f, -0.12f, 66, 1.4f, 0xFF421228.toInt(), 0xFF6B1E3B.toInt(), 0.58f)
        drawTendril(px, w, h, 466f, 224f, -0.32f, -1f, 44, 1.8f, 0xFF4F1630.toInt(), 0xFF822647.toInt(), 0.64f)
        drawTendril(px, w, h, 444f, 236f, -0.58f, -0.78f, 38, 1.5f, 0xFF4A142E.toInt(), 0xFF782240.toInt(), 0.60f)

        // Small faint glowing toxic-green Flood spore nodules
        val spores = arrayOf(
            intArrayOf(452, 236),
            intArrayOf(468, 214),
            intArrayOf(436, 252),
            intArrayOf(416, 259),
            intArrayOf(474, 248),
        )
        for (s in spores) {
            drawSporeGlow(px, w, h, s[0], s[1], alpha = 0.68f)
        }
    }

    private fun drawBiomassSac(
        px: IntArray,
        w: Int,
        h: Int,
        cx: Int,
        cy: Int,
        r: Int,
        alpha: Float,
    ) {
        val rf = r.toFloat()
        for (y in (cy - r)..(cy + r)) {
            for (x in (cx - r)..(cx + r)) {
                val dx = x - cx
                val dy = y - cy
                val d = sqrt((dx * dx + dy * dy).toFloat())
                val warp = (smoothNoise(x.toFloat(), y.toFloat(), 5f, cx * 3 + cy) - 0.5f) * 3.8f
                if (d + warp > rf) continue
                val n = (dx * -0.55f + dy * -0.65f) / rf
                val rim = (d + warp) / rf
                val col = when {
                    rim > 0.86f -> 0xFF1F0815.toInt()
                    n > 0.45f -> 0xFF9C3256.toInt()
                    n > 0.14f -> 0xFF6B1E3D.toInt()
                    n > -0.18f -> 0xFF48132B.toInt()
                    else -> 0xFF2B0B1B.toInt()
                }
                blendPx(px, w, h, x, y, col, alpha)
            }
        }
    }

    private fun drawTendril(
        px: IntArray,
        w: Int,
        h: Int,
        startX: Float,
        startY: Float,
        dirX: Float,
        dirY: Float,
        steps: Int,
        startThickness: Float,
        darkCol: Int,
        hiCol: Int,
        alpha: Float,
    ) {
        val len = sqrt(dirX * dirX + dirY * dirY).coerceAtLeast(0.001f)
        val vx = dirX / len
        val vy = dirY / len
        val perpX = -vy
        val perpY = vx
        var cx = startX
        var cy = startY
        for (i in 0 until steps) {
            val t = i.toFloat() / steps
            val wiggle = sin(i * 0.24 + startX * 0.1).toFloat() * 0.65f
            cx += vx + perpX * wiggle * 0.45f
            cy += vy + perpY * wiggle * 0.45f
            val thick = (startThickness * (1f - t * 0.72f)).coerceAtLeast(0.6f)
            val rad = thick.toInt()
            for (oy in -rad..rad) {
                for (ox in -rad..rad) {
                    if (ox * ox + oy * oy <= thick * thick) {
                        val col = if (oy < 0) hiCol else darkCol
                        blendPx(px, w, h, cx.toInt() + ox, cy.toInt() + oy, col, alpha * (1f - t * 0.25f))
                    }
                }
            }
        }
    }

    private fun drawSporeGlow(px: IntArray, w: Int, h: Int, x: Int, y: Int, alpha: Float) {
        blendPx(px, w, h, x - 1, y, 0xFF47B82A.toInt(), alpha * 0.45f)
        blendPx(px, w, h, x + 1, y, 0xFF47B82A.toInt(), alpha * 0.45f)
        blendPx(px, w, h, x, y - 1, 0xFF47B82A.toInt(), alpha * 0.45f)
        blendPx(px, w, h, x, y + 1, 0xFF47B82A.toInt(), alpha * 0.45f)
        blendPx(px, w, h, x, y, 0xFF9BFF5E.toInt(), alpha)
    }

    // ---------- 5. Static Pixel Title: infected "FLOOD" + clean teal "FOOD" ----------

    private val GLYPHS = mapOf(
        'F' to arrayOf(
            "111111111",
            "111111111",
            "111000000",
            "111000000",
            "111111100",
            "111111100",
            "111000000",
            "111000000",
            "111000000",
            "111000000",
            "111000000",
            "111000000",
        ),
        'L' to arrayOf(
            "111000000",
            "111000000",
            "111000000",
            "111000000",
            "111000000",
            "111000000",
            "111000000",
            "111000000",
            "111000000",
            "111000000",
            "111111111",
            "111111111",
        ),
        'O' to arrayOf(
            "011111110",
            "111111111",
            "111000111",
            "111000111",
            "111000111",
            "111000111",
            "111000111",
            "111000111",
            "111000111",
            "111000111",
            "111111111",
            "011111110",
        ),
        'D' to arrayOf(
            "111111100",
            "111111110",
            "111000111",
            "111000111",
            "111000111",
            "111000111",
            "111000111",
            "111000111",
            "111000111",
            "111000111",
            "111111110",
            "111111100",
        ),
    )

    private fun renderTitleGraphic(px: IntArray, w: Int, h: Int) {
        val scale = 2
        val letterTop = 20
        val floodStartX = 16
        val letterStep = 21 // 9*2 = 18 wide + 3 gap

        // Draw chunky 3D shadow/outline + crisp letters for "FLOOD" (silver-white bone/steel)
        val floodWord = "FLOOD"
        floodWord.forEachIndexed { idx, ch ->
            drawBlockLetter(
                px = px, w = w, h = h,
                ch = ch,
                ox = floodStartX + idx * letterStep,
                oy = letterTop,
                scale = scale,
                topColor = 0xFFF0F5F8.toInt(),
                midColor = 0xFFC2CFD6.toInt(),
                botColor = 0xFF7D909C.toInt(),
                bevelColor = 0xFF41505A.toInt(),
                outlineColor = 0xFF060E18.toInt(),
            )
        }

        // Apply rich Flood biomass overgrowth ONLY over "FLOOD" (strictly left of x=128!)
        renderTitleBiomassInfection(px, w, h, floodStartX, letterTop)

        // Draw clean teal military lettering for "FOOD" — ZERO infection on FOOD
        val foodStartX = 136
        val foodWord = "FOOD"
        foodWord.forEachIndexed { idx, ch ->
            drawBlockLetter(
                px = px, w = w, h = h,
                ch = ch,
                ox = foodStartX + idx * letterStep,
                oy = letterTop,
                scale = scale,
                topColor = 0xFF66F6E6.toInt(),
                midColor = 0xFF28C8C0.toInt(),
                botColor = 0xFF14858A.toInt(),
                bevelColor = 0xFF0C525A.toInt(),
                outlineColor = 0xFF052028.toInt(),
            )
        }

        // Clean military underline bracket beneath FOOD + tiny diamond divider pip
        val barY = letterTop + 12 * scale + 6
        for (x in (foodStartX + 4)..(foodStartX + 4 * letterStep - 10)) {
            setPx(px, w, h, x, barY, 0xFF24B8B4.toInt())
            setPx(px, w, h, x, barY + 1, 0xFF0E4A52.toInt())
        }
        // Angled end ticks
        for (k in 0..4) {
            setPx(px, w, h, foodStartX + 4 - k, barY - k, 0xFF24B8B4.toInt())
            setPx(px, w, h, foodStartX + 4 * letterStep - 10 + k, barY - k, 0xFF24B8B4.toInt())
        }
        // Small teal diamond divider between FLOOD and FOOD
        val dx = 128
        val dy = barY
        setPx(px, w, h, dx, dy - 2, 0xFF5CF2E2.toInt())
        setPx(px, w, h, dx - 1, dy - 1, 0xFF28C8C0.toInt())
        setPx(px, w, h, dx, dy - 1, 0xFF5CF2E2.toInt())
        setPx(px, w, h, dx + 1, dy - 1, 0xFF28C8C0.toInt())
        setPx(px, w, h, dx - 2, dy, 0xFF1C8E92.toInt())
        setPx(px, w, h, dx - 1, dy, 0xFF28C8C0.toInt())
        setPx(px, w, h, dx, dy, 0xFFFFFFFF.toInt())
        setPx(px, w, h, dx + 1, dy, 0xFF28C8C0.toInt())
        setPx(px, w, h, dx + 2, dy, 0xFF1C8E92.toInt())
        setPx(px, w, h, dx - 1, dy + 1, 0xFF14777A.toInt())
        setPx(px, w, h, dx, dy + 1, 0xFF28C8C0.toInt())
        setPx(px, w, h, dx + 1, dy + 1, 0xFF14777A.toInt())
        setPx(px, w, h, dx, dy + 2, 0xFF0E4A52.toInt())
    }

    private fun drawBlockLetter(
        px: IntArray,
        w: Int,
        h: Int,
        ch: Char,
        ox: Int,
        oy: Int,
        scale: Int,
        topColor: Int,
        midColor: Int,
        botColor: Int,
        bevelColor: Int,
        outlineColor: Int,
    ) {
        val glyph = GLYPHS[ch] ?: return
        val gh = glyph.size
        val gw = glyph[0].length

        // Pass 1: dark outline + downward 3D drop bevel
        for (gy in 0 until gh) {
            for (gx in 0 until gw) {
                if (glyph[gy][gx] != '1') continue
                val bx = ox + gx * scale
                val by = oy + gy * scale
                for (sy in -1..(scale + 2)) {
                    for (sx in -1..(scale)) {
                        val isBevel = sy >= scale && sy < scale + 2 && sx in 0 until scale
                        val col = if (isBevel) bevelColor else outlineColor
                        if (col == bevelColor) {
                            setPx(px, w, h, bx + sx, by + sy, bevelColor)
                        } else if (getAlpha(px, w, h, bx + sx, by + sy) == 0) {
                            setPx(px, w, h, bx + sx, by + sy, outlineColor)
                        }
                    }
                }
            }
        }
        // Pass 2: crisp vertical-shaded military letter face
        for (gy in 0 until gh) {
            val col = when {
                gy < 3 -> topColor
                gy < 8 -> midColor
                else -> botColor
            }
            for (gx in 0 until gw) {
                if (glyph[gy][gx] != '1') continue
                val bx = ox + gx * scale
                val by = oy + gy * scale
                for (sy in 0 until scale) {
                    for (sx in 0 until scale) {
                        // Crisp subtle corner highlight on top edge of glyph
                        val shade = if (gy == 0 && sy == 0) 0xFF9EFFF4.toInt().let {
                            if (topColor == 0xFFF0F5F8.toInt()) 0xFFFFFFFF.toInt() else it
                        } else col
                        setPx(px, w, h, bx + sx, by + sy, shade)
                    }
                }
            }
        }
    }

    private fun renderTitleBiomassInfection(px: IntArray, w: Int, h: Int, fx: Int, fy: Int) {
        // Organic bulbous sacs clinging across top, middle, and underside of FLOOD (never past x=126!)
        val sacs = arrayOf(
            intArrayOf(fx + 26, fy - 3, 9),
            intArrayOf(fx + 40, fy - 5, 10),
            intArrayOf(fx + 56, fy - 2, 8),
            intArrayOf(fx + 74, fy - 4, 9),
            intArrayOf(fx + 88, fy + 1, 7),
            intArrayOf(fx + 10, fy + 19, 5),
            intArrayOf(fx + 30, fy + 14, 5),
            intArrayOf(fx + 52, fy + 11, 6),
            intArrayOf(fx + 66, fy + 16, 5),
            intArrayOf(fx + 84, fy + 13, 6),
            intArrayOf(fx + 96, fy + 19, 5),
            intArrayOf(fx + 22, fy + 27, 6),
            intArrayOf(fx + 44, fy + 26, 7),
            intArrayOf(fx + 72, fy + 26, 6),
        )
        for (s in sacs) {
            drawTitleSac(px, w, h, s[0], s[1], s[2])
        }

        // Tangled purple/crimson tendrils curling over & below FLOOD
        drawTendril(px, w, h, (fx + 14).toFloat(), (fy + 2).toFloat(), -0.6f, -0.8f, 16, 1.5f, 0xFF3E1027.toInt(), 0xFF9C2F54.toInt(), 0.95f)
        drawTendril(px, w, h, (fx + 46).toFloat(), (fy - 3).toFloat(), 0.25f, -0.95f, 14, 1.6f, 0xFF3E1027.toInt(), 0xFFAE395E.toInt(), 0.95f)
        drawTendril(px, w, h, (fx + 92).toFloat(), (fy + 4).toFloat(), 0.7f, -0.7f, 12, 1.3f, 0xFF3E1027.toInt(), 0xFF962D50.toInt(), 0.95f)
        drawTendril(px, w, h, (fx + 26).toFloat(), (fy + 25).toFloat(), -0.1f, 1f, 18, 1.4f, 0xFF3E1027.toInt(), 0xFF8C2A4B.toInt(), 0.92f)
        drawTendril(px, w, h, (fx + 52).toFloat(), (fy + 26).toFloat(), 0.08f, 1f, 15, 1.2f, 0xFF3E1027.toInt(), 0xFF8A2849.toInt(), 0.90f)
        drawTendril(px, w, h, (fx + 76).toFloat(), (fy + 25).toFloat(), -0.22f, 0.95f, 13, 1.1f, 0xFF3E1027.toInt(), 0xFF7D2443.toInt(), 0.88f)
        drawTendril(px, w, h, (fx + 4).toFloat(), (fy + 16).toFloat(), -0.85f, 0.5f, 11, 1.3f, 0xFF3E1027.toInt(), 0xFF8E2B4C.toInt(), 0.90f)

        // Bright toxic-green glowing eyes / Flood spores embedded on FLOOD biomass
        val spores = arrayOf(
            intArrayOf(fx + 38, fy - 5),
            intArrayOf(fx + 54, fy + 10),
            intArrayOf(fx + 72, fy + 15),
            intArrayOf(fx + 18, fy + 22),
            intArrayOf(fx + 88, fy + 6),
        )
        for (sp in spores) {
            drawSporeGlow(px, w, h, sp[0], sp[1], alpha = 0.95f)
        }
    }

    private fun drawTitleSac(px: IntArray, w: Int, h: Int, cx: Int, cy: Int, r: Int) {
        val rf = r.toFloat()
        for (y in (cy - r)..(cy + r)) {
            for (x in (cx - r)..(cx + r)) {
                if (x >= 122) continue // Strict boundary: NEVER bleed biomass onto "FOOD"
                val dx = x - cx
                val dy = y - cy
                val d = sqrt((dx * dx + dy * dy).toFloat())
                val warp = (smoothNoise(x.toFloat(), y.toFloat(), 3.2f, cx * 7 + cy) - 0.5f) * 3.0f
                if (d + warp > rf) continue
                val n = (dx * -0.5f + dy * -0.65f) / rf
                val rim = (d + warp) / rf
                val col = when {
                    rim > 0.82f -> 0xFF200614.toInt()
                    n > 0.42f -> 0xFFC2436B.toInt()
                    n > 0.12f -> 0xFF8A284C.toInt()
                    n > -0.20f -> 0xFF5A1734.toInt()
                    else -> 0xFF330C1F.toInt()
                }
                setPx(px, w, h, x, y, col)
            }
        }
    }

    private fun getAlpha(px: IntArray, w: Int, h: Int, x: Int, y: Int): Int {
        if (x !in 0 until w || y !in 0 until h) return 0
        return (px[y * w + x] ushr 24) and 0xFF
    }

    private fun multiplyColor(argb: Int, factor: Float): Int {
        val r = (((argb shr 16) and 0xFF) * factor).toInt().coerceIn(0, 255)
        val g = (((argb shr 8) and 0xFF) * factor).toInt().coerceIn(0, 255)
        val b = ((argb and 0xFF) * factor).toInt().coerceIn(0, 255)
        return (0xFF shl 24) or (r shl 16) or (g shl 8) or b
    }

    private fun blendColor(dst: Int, src: Int, alpha: Float): Int {
        val a = alpha.coerceIn(0f, 1f)
        val dr = (dst shr 16) and 0xFF
        val dg = (dst shr 8) and 0xFF
        val db = dst and 0xFF
        val sr = (src shr 16) and 0xFF
        val sg = (src shr 8) and 0xFF
        val sb = src and 0xFF
        val r = (dr + (sr - dr) * a).toInt().coerceIn(0, 255)
        val g = (dg + (sg - dg) * a).toInt().coerceIn(0, 255)
        val b = (db + (sb - db) * a).toInt().coerceIn(0, 255)
        return (0xFF shl 24) or (r shl 16) or (g shl 8) or b
    }
}
