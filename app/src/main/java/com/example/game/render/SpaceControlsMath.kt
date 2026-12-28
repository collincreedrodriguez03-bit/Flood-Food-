package com.example.game.render

import com.example.game.sim.Faction
import com.example.game.sim.SpaceActor
import com.example.game.sim.WrapMath
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

/**
 * Build 1.0.27 — Pure Kotlin space camera, gesture arbitration, screen-space hit-testing,
 * route ETA, and non-overlapping label layout helpers.
 *
 * All tunable thresholds are marked [PH] (playtest values) so they can be refined after device testing.
 */
object SpaceControlsMath {
    const val SPACE_ZOOM_MIN = 0.65f          // [PH] min zoom-out on wrapped space map
    const val SPACE_ZOOM_DEFAULT = 1.00f      // [PH] default space zoom on open & Reset
    const val SPACE_ZOOM_MAX = 2.60f          // [PH] max zoom-in on wrapped space map
    const val SPACE_ZOOM_IN_FACTOR = 1.25f    // [PH] side + button zoom step
    const val SPACE_ZOOM_OUT_FACTOR = 0.80f   // [PH] side - button zoom step

    const val SPACE_LABEL_FAR_MAX_ZOOM = 1.05f   // [PH] <= 1.05x (incl. default 1.00x): planet names + fleet count + route ETA only
    const val SPACE_LABEL_CLOSE_MIN_ZOOM = 1.35f // [PH] >= 1.35x: ship name + cargo count, planet if space allows; hide redundant fleet count

    const val TAP_MAX_MOVE_DP = 10f           // [PH] drag past 10dp cancels tap/order
    const val SHIP_HIT_DIAMETER_DP = 48f      // Required minimum invisible tap target diameter
    const val SHIP_HIT_RADIUS_DP = SHIP_HIT_DIAMETER_DP * 0.5f
    const val PLANET_HIT_RADIUS_WORLD = 68f   // Existing world-space planet tap radius

    fun clampZoom(zoom: Float): Float =
        if (zoom.isFinite()) zoom.coerceIn(SPACE_ZOOM_MIN, SPACE_ZOOM_MAX) else SPACE_ZOOM_DEFAULT

    fun defaultCamera(worldWidth: Float, worldHeight: Float): SpaceCameraTransform =
        SpaceCameraTransform(
            cameraX = worldWidth * 0.5f,
            cameraY = worldHeight * 0.5f,
            zoom = SPACE_ZOOM_DEFAULT,
        )

    /**
     * Pinch zoom + two-finger pan centered on the finger midpoint.
     * The world coordinate under [prevCentroidX]/[prevCentroidY] at [currentZoom]
     * stays pinned under [centroidX]/[centroidY] at the clamped new zoom.
     */
    fun applyPinchAndPan(
        cameraX: Float,
        cameraY: Float,
        currentZoom: Float,
        prevCentroidX: Float,
        prevCentroidY: Float,
        centroidX: Float,
        centroidY: Float,
        zoomFactor: Float,
        canvasWidth: Float,
        canvasHeight: Float,
        worldWidth: Float,
        worldHeight: Float,
    ): SpaceCameraTransform {
        val oldVp = ViewportMath.computeSpaceViewport(
            canvasWidth = canvasWidth,
            canvasHeight = canvasHeight,
            worldWidth = worldWidth,
            worldHeight = worldHeight,
            cameraX = cameraX,
            cameraY = cameraY,
            zoom = clampZoom(currentZoom),
        )
        val anchorWorldX = oldVp.screenToWorldX(prevCentroidX)
        val anchorWorldY = oldVp.screenToWorldY(prevCentroidY)
        val safeFactor = if (zoomFactor.isFinite() && zoomFactor > 0f) zoomFactor else 1f
        val newZoom = clampZoom(oldVp.zoom * safeFactor)
        val newVpBase = ViewportMath.computeSpaceViewport(
            canvasWidth = canvasWidth,
            canvasHeight = canvasHeight,
            worldWidth = worldWidth,
            worldHeight = worldHeight,
            cameraX = cameraX,
            cameraY = cameraY,
            zoom = newZoom,
        )
        val newCamX = WrapMath.wrap(
            anchorWorldX - (centroidX - newVpBase.canvasWidth * 0.5f) / newVpBase.scaleX,
            worldWidth,
        )
        val newCamY = WrapMath.wrap(
            anchorWorldY - (centroidY - newVpBase.canvasHeight * 0.5f) / newVpBase.scaleY,
            worldHeight,
        )
        return SpaceCameraTransform(cameraX = newCamX, cameraY = newCamY, zoom = newZoom)
    }

    fun applyZoomAtCenter(
        cameraX: Float,
        cameraY: Float,
        currentZoom: Float,
        zoomFactor: Float,
        worldWidth: Float,
        worldHeight: Float,
    ): SpaceCameraTransform {
        val safeFactor = if (zoomFactor.isFinite() && zoomFactor > 0f) zoomFactor else 1f
        return SpaceCameraTransform(
            cameraX = WrapMath.wrap(cameraX, worldWidth),
            cameraY = WrapMath.wrap(cameraY, worldHeight),
            zoom = clampZoom(clampZoom(currentZoom) * safeFactor),
        )
    }

    /**
     * Screen-space ship hit-test using the rendered viewport (zoom + pan applied).
     * - Invisible hit circle is strictly [SHIP_HIT_DIAMETER_DP] diameter ([SHIP_HIT_RADIUS_DP] radius) in screen px.
     * - Overlapping targets resolve to the nearest rendered ship center.
     * - Exact distance ties break deterministically by lowest [SpaceActor.id].
     * - Empty taps beyond every ship target return null (never snap to a distant ship).
     */
    fun findHitShipId(
        actors: List<SpaceActor>,
        screenX: Float,
        screenY: Float,
        viewport: SpaceViewport,
        density: Float,
        faction: Faction = Faction.UNSC,
        onlyDetected: Boolean = false,
    ): Int? {
        val safeDensity = density.coerceAtLeast(0.5f)
        val hitRadiusPx = SHIP_HIT_RADIUS_DP * safeDensity
        var bestId: Int? = null
        var bestDist = Float.POSITIVE_INFINITY
        for (actor in actors) {
            if (!actor.alive || actor.faction != faction) continue
            if (onlyDetected && !actor.detectedByPlayer) continue
            val sx = viewport.toScreenX(actor.x)
            val sy = viewport.toScreenY(actor.y)
            val dist = hypot(sx - screenX, sy - screenY)
            if (dist <= hitRadiusPx) {
                val closer = dist < bestDist - 0.001f
                val tiedLowerId = abs(dist - bestDist) <= 0.001f && (bestId == null || actor.id < bestId)
                if (closer || tiedLowerId) {
                    bestDist = dist
                    bestId = actor.id
                }
            }
        }
        return bestId
    }

    /**
     * Real wrapped travel ETA in seconds from actual distance and ship [speed] (units/sec).
     * Returns null when speed is non-positive or ship is already within [arrivalRadius].
     */
    fun computeTravelEtaSec(
        fromX: Float,
        fromY: Float,
        toX: Float,
        toY: Float,
        speed: Float,
        worldWidth: Float,
        worldHeight: Float,
        arrivalRadius: Float = 0f,
    ): Float? {
        if (!speed.isFinite() || speed <= 0f) return null
        val dist = WrapMath.distance(fromX, fromY, toX, toY, worldWidth, worldHeight)
        val remaining = dist - arrivalRadius.coerceAtLeast(0f)
        if (remaining <= 1f) return null
        return remaining / speed
    }

    fun formatEta(etaSec: Float): String {
        val total = etaSec.coerceAtLeast(0f)
        return when {
            total < 1f -> "<1s"
            total < 60f -> "${kotlin.math.ceil(total).toInt()}s"
            else -> {
                val rounded = kotlin.math.ceil(total).toInt()
                val mins = rounded / 60
                val secs = rounded % 60
                "${mins}m${secs.toString().padStart(2, '0')}s"
            }
        }
    }

    /**
     * Deterministic label placement solver:
     * - Far zoom (<= [SPACE_LABEL_FAR_MAX_ZOOM] [PH]): planet names + fleet count (+ selected route ETA) only; hide ship names/cargo.
     * - Mid zoom (between far & close [PH]): planet names + fleet count + SELECTED ship name/cargo only.
     * - Close zoom (>= [SPACE_LABEL_CLOSE_MIN_ZOOM] [PH]): ship name + cargo count placed ahead of planet name; suppress redundant fleet count.
     * - Deduplicates identical [SpaceLabelCandidate.dedupKey] and identical (kind, text).
     * - Overlap handling: tries staggered offsets first, then hides the lower-priority label. Never shrinks unreadable text.
     */
    fun layoutSpaceLabels(
        zoom: Float,
        canvasWidth: Float,
        canvasHeight: Float,
        candidates: List<SpaceLabelCandidate>,
        paddingPx: Float = 8f,
    ): List<PlacedSpaceLabel> {
        val safeZoom = clampZoom(zoom)
        val isFar = safeZoom <= SPACE_LABEL_FAR_MAX_ZOOM
        val isClose = safeZoom >= SPACE_LABEL_CLOSE_MIN_ZOOM

        val filtered = candidates.filter { c ->
            when {
                isFar && c.kind == SpaceLabelKind.SHIP_NAME_CARGO -> false
                !isFar && !isClose && c.kind == SpaceLabelKind.SHIP_NAME_CARGO && !c.isSelected -> false
                isClose && c.kind == SpaceLabelKind.FLEET_COUNT -> false
                else -> true
            }
        }

        val ordered = filtered.sortedWith(
            compareBy<SpaceLabelCandidate> { c ->
                if (isClose) {
                    when (c.kind) {
                        SpaceLabelKind.SELECTED_FLEET -> 0
                        SpaceLabelKind.SHIP_NAME_CARGO -> if (c.isSelected) 1 else 2
                        SpaceLabelKind.PLANET_NAME -> 3
                        SpaceLabelKind.FLEET_COUNT -> 4
                    }
                } else {
                    when (c.kind) {
                        SpaceLabelKind.SELECTED_FLEET -> 0
                        SpaceLabelKind.PLANET_NAME -> 1
                        SpaceLabelKind.FLEET_COUNT -> 2
                        SpaceLabelKind.SHIP_NAME_CARGO -> 3
                    }
                }
            }.thenBy { it.id },
        )

        val seenKeys = HashSet<String>()
        val seenKindText = HashSet<String>()
        val placed = ArrayList<PlacedSpaceLabel>(ordered.size)
        val placedRects = ArrayList<LabelRect>(ordered.size)

        for (c in ordered) {
            val key = c.dedupKey.trim()
            if (key.isNotEmpty() && !seenKeys.add(key)) continue
            val textKey = "${c.kind.name}:${c.text.trim()}"
            if (c.kind == SpaceLabelKind.PLANET_NAME && !seenKindText.add(textKey)) continue
            if (c.width <= 0f || c.height <= 0f) continue

            val halfW = c.width * 0.5f
            val baseLeft = c.anchorX - halfW
            val baseTop = c.anchorY
            val stepY = c.height + paddingPx + 4f
            val stepX = max(24f, c.width * 0.5f + paddingPx + 4f)

            val offsets = listOf(
                0f to 0f,
                0f to stepY,
                0f to -stepY,
                stepX to 0f,
                -stepX to 0f,
                0f to stepY * 2f,
                0f to -stepY * 2f,
            )

            var chosen: LabelRect? = null
            for ((ox, oy) in offsets) {
                val left = baseLeft + ox
                val top = baseTop + oy
                val right = left + c.width
                val bottom = top + c.height
                if (right < 0f || left > canvasWidth || bottom < 0f || top > canvasHeight) continue
                val rect = LabelRect(left, top, right, bottom)
                if (placedRects.none { it.overlaps(rect, paddingPx) }) {
                    chosen = rect
                    break
                }
            }

            if (chosen != null) {
                placedRects.add(chosen)
                placed.add(
                    PlacedSpaceLabel(
                        candidate = c,
                        left = chosen.left,
                        top = chosen.top,
                        width = c.width,
                        height = c.height,
                    ),
                )
            }
        }
        return placed
    }
}

data class SpaceCameraTransform(
    val cameraX: Float,
    val cameraY: Float,
    val zoom: Float,
)

enum class SpaceLabelKind {
    SELECTED_FLEET,
    PLANET_NAME,
    FLEET_COUNT,
    SHIP_NAME_CARGO,
}

data class SpaceLabelCandidate(
    val id: String,
    val kind: SpaceLabelKind,
    val text: String,
    val subText: String? = null,
    val anchorX: Float,
    val anchorY: Float,
    val width: Float,
    val height: Float,
    val colorHex: Long,
    val subColorHex: Long = 0xFF9BB0B8L,
    val dedupKey: String = "${kind.name}:$text:${subText.orEmpty()}",
    val isSelected: Boolean = false,
)

data class PlacedSpaceLabel(
    val candidate: SpaceLabelCandidate,
    val left: Float,
    val top: Float,
    val width: Float,
    val height: Float,
)

private data class LabelRect(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
) {
    fun overlaps(other: LabelRect, pad: Float): Boolean =
        left - pad < other.right &&
            right + pad > other.left &&
            top - pad < other.bottom &&
            bottom + pad > other.top
}

enum class SpaceGestureState {
    IDLE,
    TAP_CANDIDATE,
    PANNING,
    BOX_SELECTING,
    PINCHING,
}

sealed interface SpaceGestureAction {
    data object None : SpaceGestureAction
    data class Tap(val x: Float, val y: Float) : SpaceGestureAction
    data class Pan(val deltaScreenX: Float, val deltaScreenY: Float) : SpaceGestureAction
    data class PinchPan(
        val prevCentroidX: Float,
        val prevCentroidY: Float,
        val centroidX: Float,
        val centroidY: Float,
        val zoomFactor: Float,
    ) : SpaceGestureAction
    data class BoxUpdate(val startX: Float, val startY: Float, val endX: Float, val endY: Float) : SpaceGestureAction
    data class BoxFinish(val startX: Float, val startY: Float, val endX: Float, val endY: Float) : SpaceGestureAction
    data object BoxClear : SpaceGestureAction
}

/**
 * Single-rule-set gesture arbitrator for the Space canvas:
 * - Short single-finger tap (< [tapMaxMovePx]) emits [SpaceGestureAction.Tap].
 * - Single-finger drag past threshold cancels tap and emits [SpaceGestureAction.Pan] (or Box in BOX_SELECT mode).
 * - Second finger down immediately cancels tap/box-select (emitting [SpaceGestureAction.BoxClear] if boxing)
 *   and transitions to [SpaceGestureState.PINCHING].
 * - Pinching/two-finger pan never emits a tap or box-select when fingers lift.
 */
class SpaceGestureArbiter(
    private val tapMaxMovePx: Float,
) {
    var state: SpaceGestureState = SpaceGestureState.IDLE
        private set

    private var downX = 0f
    private var downY = 0f
    private var lastX = 0f
    private var lastY = 0f
    private var lastCentroidX = 0f
    private var lastCentroidY = 0f
    private var lastSpan = 0f
    private var suppressedUntilAllUp = false

    fun cancel(): SpaceGestureAction {
        val wasBoxing = state == SpaceGestureState.BOX_SELECTING
        state = SpaceGestureState.IDLE
        suppressedUntilAllUp = false
        lastSpan = 0f
        return if (wasBoxing) SpaceGestureAction.BoxClear else SpaceGestureAction.None
    }

    fun onPointerDown(
        pointerCount: Int,
        x: Float,
        y: Float,
        centroidX: Float = x,
        centroidY: Float = y,
        spanPx: Float = 0f,
    ): SpaceGestureAction {
        if (pointerCount >= 2) {
            val wasBoxing = state == SpaceGestureState.BOX_SELECTING
            state = SpaceGestureState.PINCHING
            suppressedUntilAllUp = true
            lastCentroidX = centroidX
            lastCentroidY = centroidY
            lastSpan = spanPx
            return if (wasBoxing) SpaceGestureAction.BoxClear else SpaceGestureAction.None
        }
        if (suppressedUntilAllUp) return SpaceGestureAction.None
        state = SpaceGestureState.TAP_CANDIDATE
        downX = x
        downY = y
        lastX = x
        lastY = y
        return SpaceGestureAction.None
    }

    fun onPointerMove(
        pointerCount: Int,
        x: Float,
        y: Float,
        centroidX: Float = x,
        centroidY: Float = y,
        spanPx: Float = 0f,
        boxSelectMode: Boolean = false,
    ): SpaceGestureAction {
        if (pointerCount >= 2) {
            if (state != SpaceGestureState.PINCHING) {
                val wasBoxing = state == SpaceGestureState.BOX_SELECTING
                state = SpaceGestureState.PINCHING
                suppressedUntilAllUp = true
                lastCentroidX = centroidX
                lastCentroidY = centroidY
                lastSpan = spanPx
                return if (wasBoxing) SpaceGestureAction.BoxClear else SpaceGestureAction.None
            }
            val factor = if (lastSpan > 8f && spanPx > 8f) spanPx / lastSpan else 1f
            val prevCx = lastCentroidX
            val prevCy = lastCentroidY
            lastCentroidX = centroidX
            lastCentroidY = centroidY
            lastSpan = spanPx
            val moved = abs(centroidX - prevCx) > 0.01f || abs(centroidY - prevCy) > 0.01f || abs(factor - 1f) > 0.001f
            return if (moved) {
                SpaceGestureAction.PinchPan(
                    prevCentroidX = prevCx,
                    prevCentroidY = prevCy,
                    centroidX = centroidX,
                    centroidY = centroidY,
                    zoomFactor = factor,
                )
            } else {
                SpaceGestureAction.None
            }
        }

        if (suppressedUntilAllUp || state == SpaceGestureState.PINCHING) {
            return SpaceGestureAction.None
        }

        return when (state) {
            SpaceGestureState.TAP_CANDIDATE -> {
                val totalMove = hypot(x - downX, y - downY)
                if (totalMove > tapMaxMovePx) {
                    if (boxSelectMode) {
                        state = SpaceGestureState.BOX_SELECTING
                        lastX = x
                        lastY = y
                        SpaceGestureAction.BoxUpdate(downX, downY, x, y)
                    } else {
                        state = SpaceGestureState.PANNING
                        val dx = x - lastX
                        val dy = y - lastY
                        lastX = x
                        lastY = y
                        SpaceGestureAction.Pan(dx, dy)
                    }
                } else {
                    SpaceGestureAction.None
                }
            }
            SpaceGestureState.PANNING -> {
                val dx = x - lastX
                val dy = y - lastY
                lastX = x
                lastY = y
                if (abs(dx) > 0.01f || abs(dy) > 0.01f) SpaceGestureAction.Pan(dx, dy) else SpaceGestureAction.None
            }
            SpaceGestureState.BOX_SELECTING -> {
                lastX = x
                lastY = y
                if (boxSelectMode) {
                    SpaceGestureAction.BoxUpdate(downX, downY, x, y)
                } else {
                    state = SpaceGestureState.IDLE
                    SpaceGestureAction.BoxClear
                }
            }
            else -> SpaceGestureAction.None
        }
    }

    fun onPointerUp(
        remainingCount: Int,
        x: Float,
        y: Float,
        boxSelectMode: Boolean = false,
    ): SpaceGestureAction {
        if (remainingCount > 0) {
            if (state == SpaceGestureState.PINCHING) {
                lastSpan = 0f
            }
            return SpaceGestureAction.None
        }
        val action = when {
            suppressedUntilAllUp -> SpaceGestureAction.None
            state == SpaceGestureState.TAP_CANDIDATE -> SpaceGestureAction.Tap(x, y)
            state == SpaceGestureState.BOX_SELECTING && boxSelectMode ->
                SpaceGestureAction.BoxFinish(downX, downY, x, y)
            state == SpaceGestureState.BOX_SELECTING -> SpaceGestureAction.BoxClear
            else -> SpaceGestureAction.None
        }
        state = SpaceGestureState.IDLE
        suppressedUntilAllUp = false
        lastSpan = 0f
        return action
    }
}
