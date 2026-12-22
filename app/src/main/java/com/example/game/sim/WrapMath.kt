package com.example.game.sim

import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.hypot

/**
 * Toroidal edge-to-opposite wrap utilities for the Space strategic layer ONLY (Planet/Ring use [ArenaMath] Box Arena).
 */
object WrapMath {
    fun wrap(value: Float, max: Float): Float {
        if (max <= 0f) return 0f
        var r = value % max
        if (r < 0f) r += max
        return r
    }

    /** Signed shortest delta from `from` to `to` across a wrapped axis of size `max`. */
    fun delta(from: Float, to: Float, max: Float): Float {
        var d = (to - from) % max
        val half = max * 0.5f
        if (d > half) d -= max
        if (d < -half) d += max
        return d
    }

    fun distance(x1: Float, y1: Float, x2: Float, y2: Float, worldW: Float, worldH: Float): Float {
        val dx = delta(x1, x2, worldW)
        val dy = delta(y1, y2, worldH)
        return hypot(dx, dy)
    }

    /** Heading angle in degrees where 0 = UP (-Y), 90 = RIGHT (+X). */
    fun angleDegUp(dx: Float, dy: Float): Float {
        val rad = atan2(dx, -dy)
        var deg = Math.toDegrees(rad.toDouble()).toFloat()
        if (deg < 0f) deg += 360f
        return deg
    }

    fun moveAngleTowards(currentDeg: Float, targetDeg: Float, maxStepDeg: Float): Float {
        var diff = (targetDeg - currentDeg) % 360f
        if (diff > 180f) diff -= 360f
        if (diff < -180f) diff += 360f
        val next = if (abs(diff) <= maxStepDeg) targetDeg else currentDeg + if (diff > 0f) maxStepDeg else -maxStepDeg
        var r = next % 360f
        if (r < 0f) r += 360f
        return r
    }

    /** Returns shifted positions near map edges so sprites never clip across wrap boundaries. */
    fun wrappedOffsets(worldX: Float, worldY: Float, radius: Float, worldW: Float, worldH: Float): List<Pair<Float, Float>> {
        val xs = ArrayList<Float>(3)
        val ys = ArrayList<Float>(3)
        xs.add(worldX)
        if (worldX - radius < 0f) xs.add(worldX + worldW)
        if (worldX + radius > worldW) xs.add(worldX - worldW)
        ys.add(worldY)
        if (worldY - radius < 0f) ys.add(worldY + worldH)
        if (worldY + radius > worldH) ys.add(worldY - worldH)
        val out = ArrayList<Pair<Float, Float>>(xs.size * ys.size)
        for (x in xs) {
            for (y in ys) out.add(x to y)
        }
        return out
    }
}
