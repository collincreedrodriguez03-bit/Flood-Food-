package com.example.game.render

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.game.sim.Faction
import com.example.game.sim.InfestationThird
import com.example.game.sim.InteractionMode
import com.example.game.sim.LocationBiome
import com.example.game.sim.LocationOwner
import com.example.game.sim.PlaceholderTuning
import com.example.game.sim.SpaceActorKind
import com.example.game.sim.SpaceOrderType
import com.example.game.sim.SpaceSimSnapshot
import com.example.game.sim.StrategicLocation
import com.example.game.sim.WrapMath
import com.example.game.sprites.SpriteAtlas
import com.example.game.sprites.UnitSpriteId
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

/**
 * Full-screen flat top-down wrapped Space map (Build 1.0.27):
 * - Single unified gesture arbitrator: tap / 1-finger pan / BOX_SELECT-only marquee / 2-finger pinch+pan.
 * - Zoom centered on finger midpoint, clamped to SpaceControlsMath [PH] range.
 * - No visible circles on unselected ships; invisible 48.dp diameter hit targets resolved in screen space.
 * - Selected ship gets a thin crisp ring preserving full sprite visibility across zoom levels.
 * - Real ETA route line from actual distance / speed math; clears on arrival, Clear, or new order.
 * - Non-overlapping zoom-aware label hierarchy (no stacked/duplicate text).
 */
@Composable
fun SpaceMapCanvas(
    space: SpaceSimSnapshot,
    spaceCameraX: Float,
    spaceCameraY: Float,
    spaceZoom: Float = SpaceControlsMath.SPACE_ZOOM_DEFAULT,
    simTimeSec: Float,
    mode: InteractionMode = InteractionMode.COMMAND,
    isInteractionAllowed: Boolean = true,
    onSelectLocation: (String) -> Unit,
    onTapSpaceWorld: (Float, Float) -> Unit = { _, _ -> },
    onTapSpaceScreen: ((Float, Float, Float, Float, Float) -> Unit)? = null,
    onBoxSelectSpace: (Float, Float, Float, Float) -> Unit = { _, _, _, _ -> },
    onPanSpace: (Float, Float) -> Unit = { _, _ -> },
    onPinchPanSpace: ((Float, Float, Float, Float, Float, Float, Float) -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val textMeasurer = rememberTextMeasurer()
    val density = LocalDensity.current.density
    val tapMaxMovePx = with(LocalDensity.current) { SpaceControlsMath.TAP_MAX_MOVE_DP.dp.toPx() }
    val arbiter = remember(tapMaxMovePx) { SpaceGestureArbiter(tapMaxMovePx) }
    var dragStartScreen by remember { mutableStateOf<Offset?>(null) }
    var dragEndScreen by remember { mutableStateOf<Offset?>(null) }

    val latestSpace by rememberUpdatedState(space)
    val latestCamX by rememberUpdatedState(spaceCameraX)
    val latestCamY by rememberUpdatedState(spaceCameraY)
    val latestZoom by rememberUpdatedState(spaceZoom)
    val latestMode by rememberUpdatedState(mode)
    val latestInteractionAllowed by rememberUpdatedState(isInteractionAllowed)
    val latestTapWorld by rememberUpdatedState(onTapSpaceWorld)
    val latestTapScreen by rememberUpdatedState(onTapSpaceScreen)
    val latestBoxSelect by rememberUpdatedState(onBoxSelectSpace)
    val latestSelect by rememberUpdatedState(onSelectLocation)
    val latestPan by rememberUpdatedState(onPanSpace)
    val latestPinchPan by rememberUpdatedState(onPinchPanSpace)
    val latestDensity by rememberUpdatedState(density)

    // Cancel any active drag/box-select immediately if paused or leaving BOX_SELECT mode.
    LaunchedEffect(isInteractionAllowed, mode) {
        if (!isInteractionAllowed || mode != InteractionMode.BOX_SELECT) {
            if (arbiter.state == SpaceGestureState.BOX_SELECTING || !isInteractionAllowed) {
                arbiter.cancel()
            }
            dragStartScreen = null
            dragEndScreen = null
        }
    }

    val floodCarrierBmp = remember { SpriteAtlas.getInfested(UnitSpriteId.CIV_FREIGHTER, stage = 3) }
    val floodPodBmp = remember { SpriteAtlas.get(UnitSpriteId.FLOOD_INFECTION) }
    val defaultEscortBmp = remember { SpriteAtlas.get(UnitSpriteId.PARIS) }

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .pointerInput(arbiter) {
                awaitPointerEventScope {
                    var lastSinglePos = Offset.Zero
                    var wasDownCount = 0
                    while (true) {
                        val event = awaitPointerEvent()
                        if (!latestInteractionAllowed) {
                            arbiter.cancel()
                            dragStartScreen = null
                            dragEndScreen = null
                            wasDownCount = 0
                            continue
                        }

                        val pressed = event.changes.filter { it.pressed }
                        val boxMode = latestMode == InteractionMode.BOX_SELECT
                        val sp = latestSpace
                        val cw = size.width.toFloat().coerceAtLeast(1f)
                        val ch = size.height.toFloat().coerceAtLeast(1f)

                        fun viewport(): SpaceViewport = ViewportMath.computeSpaceViewport(
                            canvasWidth = cw,
                            canvasHeight = ch,
                            worldWidth = sp.worldWidth,
                            worldHeight = sp.worldHeight,
                            cameraX = latestCamX,
                            cameraY = latestCamY,
                            zoom = latestZoom,
                        )

                        fun handleAction(action: SpaceGestureAction) {
                            when (action) {
                                is SpaceGestureAction.Tap -> {
                                    val screenCb = latestTapScreen
                                    if (screenCb != null) {
                                        screenCb(action.x, action.y, cw, ch, latestDensity)
                                    } else {
                                        val vp = viewport()
                                        latestTapWorld(vp.screenToWorldX(action.x), vp.screenToWorldY(action.y))
                                    }
                                    if (sp.worldWidth < 0f) latestSelect(sp.activeLocationId)
                                }
                                is SpaceGestureAction.Pan -> {
                                    val vp = viewport()
                                    latestPan(-action.deltaScreenX / vp.scaleX, -action.deltaScreenY / vp.scaleY)
                                }
                                is SpaceGestureAction.PinchPan -> {
                                    latestPinchPan?.invoke(
                                        action.prevCentroidX,
                                        action.prevCentroidY,
                                        action.centroidX,
                                        action.centroidY,
                                        action.zoomFactor,
                                        cw,
                                        ch,
                                    )
                                }
                                is SpaceGestureAction.BoxUpdate -> {
                                    dragStartScreen = Offset(action.startX, action.startY)
                                    dragEndScreen = Offset(action.endX, action.endY)
                                }
                                is SpaceGestureAction.BoxFinish -> {
                                    val vp = viewport()
                                    val s = Offset(action.startX, action.startY)
                                    val e = Offset(action.endX, action.endY)
                                    val wx1 = latestCamX + (s.x - size.width * 0.5f) / vp.scaleX
                                    val wy1 = latestCamY + (s.y - size.height * 0.5f) / vp.scaleY
                                    val wx2 = latestCamX + (e.x - size.width * 0.5f) / vp.scaleX
                                    val wy2 = latestCamY + (e.y - size.height * 0.5f) / vp.scaleY
                                    latestBoxSelect(wx1, wy1, wx2, wy2)
                                    dragStartScreen = null
                                    dragEndScreen = null
                                }
                                SpaceGestureAction.BoxClear -> {
                                    dragStartScreen = null
                                    dragEndScreen = null
                                }
                                SpaceGestureAction.None -> Unit
                            }
                        }

                        if (pressed.size >= 2) {
                            var sumX = 0f
                            var sumY = 0f
                            for (c in pressed) {
                                sumX += c.position.x
                                sumY += c.position.y
                            }
                            val cx = sumX / pressed.size
                            val cy = sumY / pressed.size
                            var spanSum = 0f
                            for (c in pressed) {
                                spanSum += hypot(c.position.x - cx, c.position.y - cy)
                            }
                            val span = (spanSum / pressed.size) * 2f
                            val p0 = pressed.first().position
                            val action = if (wasDownCount < 2) {
                                arbiter.onPointerDown(pressed.size, p0.x, p0.y, cx, cy, span)
                            } else {
                                arbiter.onPointerMove(pressed.size, p0.x, p0.y, cx, cy, span, boxMode)
                            }
                            handleAction(action)
                            event.changes.forEach { it.consume() }
                            wasDownCount = pressed.size
                        } else if (pressed.size == 1) {
                            val p = pressed.first().position
                            lastSinglePos = p
                            val action = if (wasDownCount == 0) {
                                arbiter.onPointerDown(1, p.x, p.y)
                            } else {
                                arbiter.onPointerMove(1, p.x, p.y, boxSelectMode = boxMode)
                            }
                            handleAction(action)
                            if (arbiter.state != SpaceGestureState.TAP_CANDIDATE) {
                                pressed.first().consume()
                            }
                            wasDownCount = 1
                        } else {
                            val liftPos = event.changes.lastOrNull()?.position ?: lastSinglePos
                            val action = arbiter.onPointerUp(0, liftPos.x, liftPos.y, boxSelectMode = boxMode)
                            handleAction(action)
                            wasDownCount = 0
                        }
                    }
                }
            },
    ) {
        val pulse = (sin(simTimeSec * 3.4f) * 0.5f + 0.5f)
        val nebulaTint = when (space.infestationThird) {
            InfestationThird.FERAL -> Color(0xFF131E24)
            InfestationThird.HIVE_PODS -> Color(0xFF1D1D24)
            InfestationThird.FLOOD_WORLD -> Color(0xFF231823)
        }
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(nebulaTint, Color(0xFF06090B)),
                center = Offset(size.width * 0.52f, size.height * 0.48f),
                radius = size.maxDimension * 0.72f,
            ),
        )
        val starRng = Random(4042)
        repeat(165) {
            val sx = starRng.nextFloat() * size.width
            val sy = starRng.nextFloat() * size.height
            val sr = if (starRng.nextFloat() < 0.14f) 2.2f else 1.2f
            val alpha = 0.25f + starRng.nextFloat() * 0.55f
            drawCircle(Color(0xFFD5E4E8).copy(alpha = alpha), sr, Offset(sx, sy))
        }

        if (space.infestationThird.ordinal >= InfestationThird.HIVE_PODS.ordinal) {
            val wisps = if (space.infestationThird == InfestationThird.FLOOD_WORLD) 10 else 5
            for (i in 0 until wisps) {
                val wx = ((i * 197f + simTimeSec * (8f + i % 3 * 3f)) % size.width)
                val wy = (size.height * (0.14f + (i * 0.083f) % 0.72f)) + sin(simTimeSec * 0.6f + i) * 14f
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0x287BE83A), Color(0x186B3E61), Color.Transparent),
                        center = Offset(wx, wy),
                        radius = 90f + pulse * 20f,
                    ),
                    radius = 90f + pulse * 20f,
                    center = Offset(wx, wy),
                )
            }
        }

        val vp = ViewportMath.computeSpaceViewport(
            canvasWidth = size.width,
            canvasHeight = size.height,
            worldWidth = space.worldWidth,
            worldHeight = space.worldHeight,
            cameraX = spaceCameraX,
            cameraY = spaceCameraY,
            zoom = spaceZoom,
        )
        val scale = vp.uniformScale

        fun toScreen(wx: Float, wy: Float) = Offset(vp.toScreenX(wx), vp.toScreenY(wy))

        val dashSeam = PathEffect.dashPathEffect(floatArrayOf(12f, 9f), 0f)
        // Subtle torus wrap seam lines
        val seamWorldX = WrapMath.delta(spaceCameraX, 0f, space.worldWidth)
        val seamScreenX = size.width * 0.5f + seamWorldX * vp.scaleX
        if (seamScreenX in 0f..size.width) {
            drawLine(Color(0x445FA8D3), Offset(seamScreenX, 0f), Offset(seamScreenX, size.height), strokeWidth = 1.6f, pathEffect = dashSeam)
        }
        val seamWorldY = WrapMath.delta(spaceCameraY, 0f, space.worldHeight)
        val seamScreenY = size.height * 0.5f + seamWorldY * vp.scaleY
        if (seamScreenY in 0f..size.height) {
            drawLine(Color(0x445FA8D3), Offset(0f, seamScreenY), Offset(size.width, seamScreenY), strokeWidth = 1.6f, pathEffect = dashSeam)
        }

        // Trade/transit guide lanes connecting the 4 spread-out worlds (shortest wrapped arc)
        val locs = space.locations
        for (i in locs.indices) {
            for (j in i + 1 until locs.size) {
                val p1 = toScreen(locs[i].x, locs[i].y)
                val p2 = Offset(p1.x + vp.deltaScreenX(locs[i].x, locs[j].x), p1.y + vp.deltaScreenY(locs[i].y, locs[j].y))
                drawLine(Color(0x267A9EA8), p1, p2, strokeWidth = 1.2f, pathEffect = dashSeam)
            }
        }

        val labelCandidates = ArrayList<SpaceLabelCandidate>(24)
        var maxSelectedEtaSec: Float? = null
        var selectedEtaDestPos: Offset? = null
        var selectedEtaDestName: String? = null
        val selectedShipActors = space.actors.filter { it.alive && it.faction == Faction.UNSC && it.selected }

        // Active RTS order lines + real ETA tracking for selected UNSC ships & hostile Flood transit arcs
        for (actor in space.actors) {
            if (!actor.alive) continue
            val p1 = toScreen(actor.x, actor.y)
            if (actor.faction == Faction.UNSC && actor.selected) {
                when (actor.orderType) {
                    SpaceOrderType.MOVE -> {
                        val p2 = Offset(p1.x + vp.deltaScreenX(actor.x, actor.targetX), p1.y + vp.deltaScreenY(actor.y, actor.targetY))
                        drawLine(Color(0xCCB4CC82), p1, p2, strokeWidth = 2.0f, pathEffect = dashSeam)
                        drawCircle(Color(0xFFB4CC82), 5f, p2, style = Stroke(width = 1.6f))
                        val eta = SpaceControlsMath.computeTravelEtaSec(
                            actor.x, actor.y, actor.targetX, actor.targetY, actor.speed,
                            space.worldWidth, space.worldHeight, arrivalRadius = 18f,
                        )
                        val curMax = maxSelectedEtaSec
                        if (eta != null && (curMax == null || eta > curMax)) {
                            maxSelectedEtaSec = eta
                            selectedEtaDestPos = p2
                            selectedEtaDestName = "ETA ${SpaceControlsMath.formatEta(eta)}"
                        }
                    }
                    SpaceOrderType.ATTACK -> {
                        val enemy = actor.targetActorId?.let { tid -> space.actors.firstOrNull { it.id == tid && it.alive } }
                        val tx = enemy?.x ?: actor.targetX
                        val ty = enemy?.y ?: actor.targetY
                        val p2 = Offset(p1.x + vp.deltaScreenX(actor.x, tx), p1.y + vp.deltaScreenY(actor.y, ty))
                        drawLine(Color(0xCCE05246), p1, p2, strokeWidth = 2.2f, pathEffect = dashSeam)
                        drawCircle(Color(0xFFE05246), 6f, p2, style = Stroke(width = 1.8f))
                        val eta = SpaceControlsMath.computeTravelEtaSec(
                            actor.x, actor.y, tx, ty, actor.speed,
                            space.worldWidth, space.worldHeight, arrivalRadius = actor.attackRange.coerceAtLeast(18f),
                        )
                        val curMax = maxSelectedEtaSec
                        if (eta != null && (curMax == null || eta > curMax)) {
                            maxSelectedEtaSec = eta
                            selectedEtaDestPos = p2
                            selectedEtaDestName = "ENGAGE ${SpaceControlsMath.formatEta(eta)}"
                        }
                    }
                    SpaceOrderType.PATROL -> {
                        val pa = toScreen(actor.patrolAnchorX, actor.patrolAnchorY)
                        val pb = Offset(pa.x + vp.deltaScreenX(actor.patrolAnchorX, actor.targetX), pa.y + vp.deltaScreenY(actor.patrolAnchorY, actor.targetY))
                        drawLine(Color(0xCC7BE8F8), pa, pb, strokeWidth = 1.9f, pathEffect = dashSeam)
                        drawCircle(Color(0xFF7BE8F8), 5f, pa, style = Stroke(width = 1.6f))
                        drawCircle(Color(0xFF7BE8F8), 5f, pb, style = Stroke(width = 1.6f))
                    }
                    SpaceOrderType.ESCORT -> {
                        val ally = actor.escortTargetId?.let { aid -> space.actors.firstOrNull { it.id == aid && it.alive } }
                        if (ally != null) {
                            val p2 = Offset(p1.x + vp.deltaScreenX(actor.x, ally.x), p1.y + vp.deltaScreenY(actor.y, ally.y))
                            drawLine(Color(0xCCF2B63D), p1, p2, strokeWidth = 2.0f, pathEffect = dashSeam)
                            drawCircle(Color(0xFFF2B63D), 5f, p2, style = Stroke(width = 1.6f))
                        }
                    }
                    SpaceOrderType.DOCK -> {
                        val p2 = Offset(p1.x + vp.deltaScreenX(actor.x, actor.targetX), p1.y + vp.deltaScreenY(actor.y, actor.targetY))
                        drawLine(Color(0xCC5FA8D3), p1, p2, strokeWidth = 2.2f, pathEffect = dashSeam)
                        drawCircle(Color(0xFF5FA8D3), 7f, p2, style = Stroke(width = 2.0f))
                        val eta = SpaceControlsMath.computeTravelEtaSec(
                            actor.x, actor.y, actor.targetX, actor.targetY, actor.speed,
                            space.worldWidth, space.worldHeight, arrivalRadius = PlaceholderTuning.FLEET_ARRIVAL_RADIUS,
                        )
                        val curMax = maxSelectedEtaSec
                        if (eta != null && (curMax == null || eta > curMax)) {
                            maxSelectedEtaSec = eta
                            selectedEtaDestPos = p2
                            val destName = actor.targetLocationId?.let { id -> space.locations.firstOrNull { it.id == id }?.name }
                            selectedEtaDestName = if (destName != null) {
                                "$destName · ETA ${SpaceControlsMath.formatEta(eta)}"
                            } else {
                                "ETA ${SpaceControlsMath.formatEta(eta)}"
                            }
                        }
                    }
                    else -> Unit
                }
            } else if (actor.faction == Faction.FLOOD && actor.detectedByPlayer && !actor.isPersistentShip) {
                val p2 = Offset(p1.x + vp.deltaScreenX(actor.x, actor.targetX), p1.y + vp.deltaScreenY(actor.y, actor.targetY))
                drawLine(Color(0x777BE83A), p1, p2, strokeWidth = 1.6f, pathEffect = dashSeam)
            }
        }

        // Highest-priority label: selected fleet route ETA (or compact selected fleet summary if stationary)
        val etaPos = selectedEtaDestPos
        val etaLabel = selectedEtaDestName
        if (etaPos != null && etaLabel != null) {
            val etaMeasured = textMeasurer.measure(
                text = etaLabel,
                style = TextStyle(color = Color(0xFFE6F4A8), fontSize = 10.sp, fontWeight = FontWeight.Bold),
            )
            labelCandidates.add(
                SpaceLabelCandidate(
                    id = "selected_eta",
                    kind = SpaceLabelKind.SELECTED_FLEET,
                    text = etaLabel,
                    anchorX = etaPos.x,
                    anchorY = etaPos.y - etaMeasured.size.height - 10f,
                    width = etaMeasured.size.width + 8f,
                    height = etaMeasured.size.height + 4f,
                    colorHex = 0xFFE6F4A8L,
                    dedupKey = "selected_eta",
                ),
            )
        } else if (selectedShipActors.size > 1) {
            val avgX = selectedShipActors.map { toScreen(it.x, it.y).x }.average().toFloat()
            val minY = selectedShipActors.minOf { toScreen(it.x, it.y).y }
            val text = "${selectedShipActors.size} SHIPS"
            val m = textMeasurer.measure(
                text = text,
                style = TextStyle(color = Color(0xFFE6F4A8), fontSize = 10.sp, fontWeight = FontWeight.Bold),
            )
            labelCandidates.add(
                SpaceLabelCandidate(
                    id = "selected_fleet_count",
                    kind = SpaceLabelKind.SELECTED_FLEET,
                    text = text,
                    anchorX = avgX,
                    anchorY = minY - 46f,
                    width = m.size.width + 8f,
                    height = m.size.height + 4f,
                    colorHex = 0xFFE6F4A8L,
                    dedupKey = "selected_fleet_count",
                ),
            )
        }

        // Draw the 4 spread-out destinations + rally pins + queue planet/fleet-count labels
        for (loc in space.locations) {
            val pos = toScreen(loc.x, loc.y)
            val isActive = loc.id == space.activeLocationId
            val isSelected = loc.id == space.selectedLocationId
            drawStrategicLocation(loc, pos, scale, pulse, isActive, isSelected)

            if (isSelected) {
                val rallyPos = Offset(pos.x + vp.deltaScreenX(loc.x, loc.rallyX), pos.y + vp.deltaScreenY(loc.y, loc.rallyY))
                drawLine(Color(0xAAF2B63D), pos, rallyPos, strokeWidth = 1.8f, pathEffect = dashSeam)
                drawCircle(Color(0xFFF2B63D), 6f, rallyPos, style = Stroke(width = 1.8f))
                drawCircle(Color(0xFFF2B63D), 2.5f, rallyPos)
            }

            val nameHex = if (!loc.floodDiscovered) {
                0xFFCDE0E8L
            } else {
                when (loc.owner) {
                    LocationOwner.FLOOD_HELD -> 0xFF9BFF5AL
                    LocationOwner.CONTESTED -> 0xFFF2B63DL
                    LocationOwner.UNSC -> 0xFFB4CC82L
                    LocationOwner.PASSIVE -> 0xFFCDE0E8L
                }
            }
            val measured = textMeasurer.measure(
                text = loc.name,
                style = TextStyle(color = Color(nameHex), fontSize = 11.sp, fontWeight = FontWeight.Bold),
            )
            val labelY = pos.y + 42f * scale.coerceAtLeast(0.75f)
            labelCandidates.add(
                SpaceLabelCandidate(
                    id = "planet_${loc.id}",
                    kind = SpaceLabelKind.PLANET_NAME,
                    text = loc.name,
                    anchorX = pos.x,
                    anchorY = labelY,
                    width = measured.size.width + 6f,
                    height = measured.size.height + 2f,
                    colorHex = nameHex,
                    dedupKey = "planet:${loc.id}",
                ),
            )

            // Fleet count around this location (shown at far & mid zoom)
            val shipsNear = space.actors.count {
                it.alive && it.faction == Faction.UNSC &&
                    WrapMath.distance(it.x, it.y, loc.x, loc.y, space.worldWidth, space.worldHeight) <= PlaceholderTuning.FLEET_ARRIVAL_RADIUS
            }
            if (shipsNear > 0) {
                val fleetText = "Fleet $shipsNear"
                val fm = textMeasurer.measure(
                    text = fleetText,
                    style = TextStyle(color = Color(0xFF9BC6E8), fontSize = 9.sp, fontWeight = FontWeight.Bold),
                )
                labelCandidates.add(
                    SpaceLabelCandidate(
                        id = "fleet_count_${loc.id}",
                        kind = SpaceLabelKind.FLEET_COUNT,
                        text = fleetText,
                        anchorX = pos.x,
                        anchorY = labelY + measured.size.height + 4f,
                        width = fm.size.width + 6f,
                        height = fm.size.height + 2f,
                        colorHex = 0xFF9BC6E8L,
                        dedupKey = "fleet_count:${loc.id}",
                    ),
                )
            }
        }

        // Draw Space Battle Laser / Plasma Tracers
        for (t in space.tracers) {
            val s1 = toScreen(t.x1, t.y1)
            val s2 = Offset(s1.x + vp.deltaScreenX(t.x1, t.x2), s1.y + vp.deltaScreenY(t.y1, t.y2))
            val alpha = (t.ttl / t.maxTtl).coerceIn(0f, 1f)
            drawLine(Color(t.colorHex).copy(alpha = alpha), s1, s2, strokeWidth = 2.8f)
        }

        // Draw Space Battle Explosion Bursts
        for (b in space.bursts) {
            val sc = toScreen(b.x, b.y)
            val progress = 1f - (b.ttl / b.maxTtl).coerceIn(0f, 1f)
            drawCircle(
                color = Color(b.colorHex).copy(alpha = (1f - progress) * 0.9f),
                radius = (b.radius * (0.35f + progress * 0.85f)) * scale.coerceAtLeast(0.75f),
                center = sc,
                style = Stroke(width = 2.6f),
            )
        }

        // Draw controllable ships & detected Flood Space actors with crisp pixel sprites.
        // Build 1.0.27: NO visible circle on unselected player ships! Thin crisp ring on selected ships only.
        for (actor in space.actors) {
            if (!actor.alive) continue
            if (actor.faction == Faction.FLOOD && !actor.detectedByPlayer) continue
            val pos = toScreen(actor.x, actor.y)
            val heading = actor.angleDeg

            if (actor.selected) {
                if (actor.faction == Faction.UNSC && actor.attackRange > 0f) {
                    drawCircle(
                        color = Color(0x4CB4CC82),
                        radius = actor.attackRange * scale,
                        center = pos,
                        style = Stroke(width = 1.2f, pathEffect = dashSeam),
                    )
                }
                drawCircle(Color(0xFFE6F4A8), 26f, pos, style = Stroke(width = 2.0f))
            }

            when (actor.kind) {
                SpaceActorKind.FLOOD_POD -> {
                    drawCircle(Color(0x557BE83A), 16f, pos)
                    rotate(heading, pos) {
                        drawImage(floodPodBmp, IntOffset((pos.x - 12f).roundToInt(), (pos.y - 12f).roundToInt()), IntSize(24, 24), filterQuality = FilterQuality.None)
                    }
                }
                SpaceActorKind.FLOOD_SPORE -> {
                    drawCircle(Color(0x5588D94A), 20f + pulse * 5f, pos)
                    drawCircle(Color(0xAA6B3E61), 9f, pos)
                    drawImage(floodPodBmp, IntOffset((pos.x - 10f).roundToInt(), (pos.y - 10f).roundToInt()), IntSize(20, 20), filterQuality = FilterQuality.None)
                }
                SpaceActorKind.FLOOD_CARRIER, SpaceActorKind.FLOOD_INFECTED_SHIP -> {
                    drawCircle(Color(0x559B4B8A), 22f, pos)
                    rotate(heading, pos) {
                        drawImage(floodCarrierBmp, IntOffset((pos.x - 13f).roundToInt(), (pos.y - 26f).roundToInt()), IntSize(26, 52), filterQuality = FilterQuality.None)
                    }
                }
                else -> {
                    val bmp = actor.spriteId?.let { SpriteAtlas.get(it) } ?: defaultEscortBmp
                    rotate(heading, pos) {
                        drawImage(bmp, IntOffset((pos.x - 13f).roundToInt(), (pos.y - 26f).roundToInt()), IntSize(26, 52), filterQuality = FilterQuality.None)
                    }
                }
            }

            // Space ship HP bar (always visible for selected ships or damaged ships)
            if (actor.selected || actor.hp < actor.maxHp || actor.faction == Faction.UNSC) {
                val bw = 34f
                val hpRatio = (actor.hp / actor.maxHp.coerceAtLeast(1f)).coerceIn(0f, 1f)
                val barCol = if (actor.faction == Faction.FLOOD) Color(0xFF7BE83A) else Color(0xFFB4CC82)
                drawRect(Color(0xCC0A0D0B), Offset(pos.x - bw * 0.5f, pos.y - 34f), Size(bw, 4.5f))
                drawRect(barCol, Offset(pos.x - bw * 0.5f, pos.y - 34f), Size(bw * hpRatio, 4.5f))
            }

            if (actor.controlGroup != null && actor.faction == Faction.UNSC &&
                (actor.selected || spaceZoom >= SpaceControlsMath.SPACE_LABEL_CLOSE_MIN_ZOOM)
            ) {
                val gTag = textMeasurer.measure(
                    text = "G${actor.controlGroup}",
                    style = TextStyle(color = Color(0xFFE6F4A8), fontSize = 8.sp, fontWeight = FontWeight.Bold),
                )
                drawRect(Color(0xDD101510), Offset(pos.x + 14f, pos.y - 28f), Size(gTag.size.width + 4f, gTag.size.height + 2f))
                drawText(gTag, topLeft = Offset(pos.x + 16f, pos.y - 27f))
            }

            // Single combined ship name + cargo count label (shown at mid/close zoom only via layoutSpaceLabels)
            if (actor.faction == Faction.UNSC) {
                val cargoSuffix = if (actor.kind == SpaceActorKind.UNSC_TRANSPORT && actor.cargoUnits.isNotEmpty()) {
                    " (${actor.cargoUnits.size})"
                } else {
                    ""
                }
                val shipText = "${actor.label}$cargoSuffix"
                val sm = textMeasurer.measure(
                    text = shipText,
                    style = TextStyle(color = if (actor.selected) Color(0xFFE6F4A8) else Color(0xFFD5E4E8), fontSize = 9.sp, fontWeight = FontWeight.SemiBold),
                )
                labelCandidates.add(
                    SpaceLabelCandidate(
                        id = "ship_${actor.id}",
                        kind = SpaceLabelKind.SHIP_NAME_CARGO,
                        text = shipText,
                        anchorX = pos.x,
                        anchorY = pos.y + 30f,
                        width = sm.size.width + 6f,
                        height = sm.size.height + 2f,
                        colorHex = if (actor.selected) 0xFFE6F4A8L else 0xFFD5E4E8L,
                        dedupKey = "ship:${actor.id}",
                        isSelected = actor.selected,
                    ),
                )
            }
        }

        // Resolve and draw non-overlapping zoom-aware labels
        val placedLabels = SpaceControlsMath.layoutSpaceLabels(
            zoom = spaceZoom,
            canvasWidth = size.width,
            canvasHeight = size.height,
            candidates = labelCandidates,
        )
        for (placed in placedLabels) {
            val c = placed.candidate
            val fontSize = when (c.kind) {
                SpaceLabelKind.PLANET_NAME -> 11.sp
                SpaceLabelKind.SELECTED_FLEET -> 10.sp
                SpaceLabelKind.FLEET_COUNT -> 9.sp
                SpaceLabelKind.SHIP_NAME_CARGO -> 9.sp
            }
            val weight = when (c.kind) {
                SpaceLabelKind.PLANET_NAME, SpaceLabelKind.SELECTED_FLEET, SpaceLabelKind.FLEET_COUNT -> FontWeight.Bold
                SpaceLabelKind.SHIP_NAME_CARGO -> FontWeight.SemiBold
            }
            val measured = textMeasurer.measure(
                text = c.text,
                style = TextStyle(color = Color(c.colorHex), fontSize = fontSize, fontWeight = weight),
            )
            val bgAlpha = if (c.kind == SpaceLabelKind.PLANET_NAME || c.kind == SpaceLabelKind.FLEET_COUNT) 0xA8060B0EL else 0xC8080D10L
            drawRect(
                color = Color(bgAlpha),
                topLeft = Offset(placed.left, placed.top),
                size = Size(placed.width, placed.height),
            )
            drawText(
                textLayoutResult = measured,
                topLeft = Offset(placed.left + (placed.width - measured.size.width) * 0.5f, placed.top + 1f),
            )
        }

        // Box-select marquee overlay in Space (only in BOX_SELECT mode)
        val bs = dragStartScreen
        val be = dragEndScreen
        if (bs != null && be != null && mode == InteractionMode.BOX_SELECT) {
            val left = min(bs.x, be.x)
            val top = min(bs.y, be.y)
            val w = abs(be.x - bs.x)
            val h = abs(be.y - bs.y)
            drawRect(Color(0x33B4CC82), Offset(left, top), Size(w, h))
            drawRect(Color(0xFFB4CC82), Offset(left, top), Size(w, h), style = Stroke(width = 2.2f))
        }
    }
}

private fun DrawScope.drawStrategicLocation(
    loc: StrategicLocation,
    pos: Offset,
    scale: Float,
    pulse: Float,
    isActive: Boolean,
    isSelected: Boolean,
) {
    val r = (if (loc.biome == LocationBiome.RING) 34f else 38f) * scale.coerceAtLeast(0.75f)

    if (loc.floodDiscovered && loc.owner == LocationOwner.FLOOD_HELD) {
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0x997BE83A), Color(0x556B3E61), Color.Transparent),
                center = pos,
                radius = r * (2.1f + pulse * 0.3f),
            ),
            radius = r * (2.1f + pulse * 0.3f),
            center = pos,
        )
    } else if (loc.floodDiscovered && loc.owner == LocationOwner.CONTESTED) {
        drawCircle(Color(0x33F2B63D), r * 1.48f, pos)
    }

    if (loc.floodDiscovered && loc.orbitalDefenseHp > 0f && loc.owner != LocationOwner.FLOOD_HELD) {
        drawCircle(
            color = Color(0x667BE8F8),
            radius = r + 10f,
            center = pos,
            style = Stroke(width = 1.6f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)),
        )
    }

    if (isSelected) {
        drawCircle(Color(0xFFE6F4A8), r + 14f, pos, style = Stroke(width = 2.6f))
    } else if (isActive) {
        drawCircle(Color(0xFFB4CC82), r + 12f, pos, style = Stroke(width = 2.0f))
    }

    val (baseCol, hiCol, darkCol) = when (loc.biome) {
        LocationBiome.FROZEN -> Triple(Color(0xFF7CB8D4), Color(0xFFC7ECFF), Color(0xFF3A5C70))
        LocationBiome.DESERT -> Triple(Color(0xFFC68F57), Color(0xFFE8C089), Color(0xFF6E4728))
        LocationBiome.JUNGLE -> Triple(Color(0xFF567D46), Color(0xFF83AB66), Color(0xFF283D22))
        LocationBiome.RING -> Triple(Color(0xFF80959E), Color(0xFFC4D8E0), Color(0xFF37474E))
    }

    if (loc.biome == LocationBiome.RING) {
        drawCircle(darkCol, r, pos, style = Stroke(width = 10f))
        drawCircle(baseCol, r * 0.90f, pos, style = Stroke(width = 7f))
        drawCircle(Color(0xFF0A1014), r * 0.62f, pos)
        drawCircle(hiCol, r * 0.90f, pos, style = Stroke(width = 1.8f))
        drawCircle(Color(0xFF5FA8D3).copy(alpha = 0.25f), r * 0.60f, pos, style = Stroke(width = 2f))
    } else {
        drawCircle(darkCol, r, pos)
        drawCircle(baseCol, r * 0.90f, Offset(pos.x - 1.5f, pos.y - 1.5f))
        drawCircle(hiCol.copy(alpha = 0.45f), r * 0.46f, Offset(pos.x - r * 0.24f, pos.y - r * 0.24f))
        drawLine(darkCol.copy(alpha = 0.55f), Offset(pos.x - r * 0.72f, pos.y + 4f), Offset(pos.x + r * 0.72f, pos.y - 3f), strokeWidth = 4f)
        drawLine(hiCol.copy(alpha = 0.30f), Offset(pos.x - r * 0.45f, pos.y - r * 0.35f), Offset(pos.x + r * 0.35f, pos.y + r * 0.22f), strokeWidth = 3f)
    }

    if (loc.floodDiscovered && loc.infestationPercent > 0) {
        val ratio = loc.infestationPercent / 100f
        repeat((2 + ratio * 7).toInt()) { idx ->
            val a = idx * 1.15f
            val bx = pos.x + cos(a).toFloat() * r * (0.35f + 0.35f * ratio)
            val by = pos.y + sin(a).toFloat() * r * (0.35f + 0.35f * ratio)
            drawCircle(if (idx % 2 == 0) Color(0xCC6B3E61) else Color(0xCC7BE83A), r * 0.24f, Offset(bx, by))
        }
    }

    if (loc.hasAlert) {
        val ax = pos.x + r * 0.80f
        val ay = pos.y - r * 0.80f
        drawCircle(if (loc.owner == LocationOwner.FLOOD_HELD) Color(0xFFE05246) else Color(0xFFF2B63D), 8.5f, Offset(ax, ay))
        drawCircle(Color(0xFF0A0D0B), 8.5f, Offset(ax, ay), style = Stroke(width = 1.4f))
    }
}
