package com.example.game.sim

import kotlin.math.hypot
import kotlin.math.min

/**
 * Pure Euclidean non-wrapping math for Planet and Ring BOX ARENA maps.
 *
 * LOCKED RULE (Build 1.0.8 / Bug 37):
 * - Wrapped toroidal math ([WrapMath]) is ONLY used for the Space strategic layer.
 * - Planet/Ring surface maps are bounded box arenas: units, camera, and orders
 *   STOP at the arena boundary and NEVER wrap or leave the map.
 */
object ArenaMath {
    fun clamp(value: Float, minVal: Float, maxVal: Float): Float =
        if (maxVal <= minVal) minVal else value.coerceIn(minVal, maxVal)

    fun clampAxis(value: Float, axisMax: Float, margin: Float = 0f): Float {
        val safeMargin = margin.coerceIn(0f, axisMax * 0.45f)
        return value.coerceIn(safeMargin, (axisMax - safeMargin).coerceAtLeast(safeMargin))
    }

    fun delta(from: Float, to: Float): Float = to - from

    fun distance(x1: Float, y1: Float, x2: Float, y2: Float): Float =
        hypot(x2 - x1, y2 - y1)

    /**
     * Clamps camera center so the visible viewport never leaves [0..worldMax].
     * If the viewport span exceeds the arena dimension, centers on worldMax / 2.
     */
    fun clampCameraAxis(cameraCenter: Float, viewSpan: Float, worldMax: Float): Float {
        val half = viewSpan * 0.5f
        return if (viewSpan >= worldMax) {
            worldMax * 0.5f
        } else {
            cameraCenter.coerceIn(half, worldMax - half)
        }
    }

    fun angleDegUp(dx: Float, dy: Float): Float = WrapMath.angleDegUp(dx, dy)

    fun moveAngleTowards(current: Float, target: Float, maxDelta: Float): Float =
        WrapMath.moveAngleTowards(current, target, maxDelta)

    fun stepClamp(current: Float, target: Float, step: Float): Float {
        val d = target - current
        val dist = kotlin.math.abs(d)
        return if (dist <= step) target else current + (d / dist) * min(dist, step)
    }
}
