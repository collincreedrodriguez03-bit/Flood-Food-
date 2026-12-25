package com.example.game.render

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.sp
import com.example.game.sim.Faction
import com.example.game.sim.InfestationThird
import com.example.game.sim.InteractionMode
import com.example.game.sim.LocationBiome
import com.example.game.sim.LocationOwner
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
 * Full-screen flat top-down wrapped Space map:
 * - ONLY 4 spread-out destinations: Frozen, Desert, Jungle (start), Ring (starts NOT consumed).
 * - Crisp canonical ship sprites (FilterQuality.None), orbital defense rings,
 *   real Space Battle tracers/bursts/HP bars, and animated Infestation Third backdrop extensions.
 * - ALWAYS viewable regardless of whether the player owns space vehicles (LOCKED rule).
 */
@Composable
fun SpaceMapCanvas(
    space: SpaceSimSnapshot,
    spaceCameraX: Float,
    spaceCameraY: Float,
    simTimeSec: Float,
    mode: InteractionMode = InteractionMode.COMMAND,
    onSelectLocation: (String) -> Unit,
    onTapSpaceWorld: (Float, Float) -> Unit = { _, _ -> },
    onBoxSelectSpace: (Float, Float, Float, Float) -> Unit = { _, _, _, _ -> },
    onPanSpace: (Float, Float) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier,
) {
    val textMeasurer = rememberTextMeasurer()
    var dragStartScreen by remember { mutableStateOf<Offset?>(null) }
    var dragEndScreen by remember { mutableStateOf<Offset?>(null) }
    val latestSpace by rememberUpdatedState(space)
    val latestCamX by rememberUpdatedState(spaceCameraX)
    val latestCamY by rememberUpdatedState(spaceCameraY)
    val latestTapWorld by rememberUpdatedState(onTapSpaceWorld)
    val latestBoxSelect by rememberUpdatedState(onBoxSelectSpace)
    val latestSelect by rememberUpdatedState(onSelectLocation)
    val latestPan by rememberUpdatedState(onPanSpace)
    val floodCarrierBmp = remember { SpriteAtlas.getInfested(UnitSpriteId.CIV_FREIGHTER, stage = 3) }
    val floodPodBmp = remember { SpriteAtlas.get(UnitSpriteId.FLOOD_INFECTION) }
    val defaultEscortBmp = remember { SpriteAtlas.get(UnitSpriteId.PARIS) }

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    val sp = latestSpace
                    val vp = ViewportMath.computeSpaceViewport(
                        canvasWidth = size.width.toFloat(),
                        canvasHeight = size.height.toFloat(),
                        worldWidth = sp.worldWidth,
                        worldHeight = sp.worldHeight,
                        cameraX = latestCamX,
                        cameraY = latestCamY,
                    )
                    val wx = WrapMath.wrap(latestCamX + (offset.x - size.width * 0.5f) / vp.scaleX, sp.worldWidth)
                    val wy = WrapMath.wrap(latestCamY + (offset.y - size.height * 0.5f) / vp.scaleY, sp.worldHeight)
                    latestTapWorld(wx, wy)
                    // Suppress unused warning on legacy callback
                    if (sp.worldWidth < 0f) latestSelect(sp.activeLocationId)
                }
            }
            .pointerInput(mode) {
                if (mode == InteractionMode.BOX_SELECT) {
                    detectDragGestures(
                        onDragStart = { start ->
                            dragStartScreen = start
                            dragEndScreen = start
                        },
                        onDrag = { change, _ ->
                            change.consume()
                            dragEndScreen = change.position
                        },
                        onDragEnd = {
                            val s = dragStartScreen
                            val e = dragEndScreen
                            val sp = latestSpace
                            if (s != null && e != null) {
                                val vp = ViewportMath.computeSpaceViewport(
                                    canvasWidth = size.width.toFloat(),
                                    canvasHeight = size.height.toFloat(),
                                    worldWidth = sp.worldWidth,
                                    worldHeight = sp.worldHeight,
                                    cameraX = latestCamX,
                                    cameraY = latestCamY,
                                )
                                val wx1 = WrapMath.wrap(latestCamX + (s.x - size.width * 0.5f) / vp.scaleX, sp.worldWidth)
                                val wy1 = WrapMath.wrap(latestCamY + (s.y - size.height * 0.5f) / vp.scaleY, sp.worldHeight)
                                val wx2 = WrapMath.wrap(latestCamX + (e.x - size.width * 0.5f) / vp.scaleX, sp.worldWidth)
                                val wy2 = WrapMath.wrap(latestCamY + (e.y - size.height * 0.5f) / vp.scaleY, sp.worldHeight)
                                latestBoxSelect(wx1, wy1, wx2, wy2)
                            }
                            dragStartScreen = null
                            dragEndScreen = null
                        },
                        onDragCancel = {
                            dragStartScreen = null
                            dragEndScreen = null
                        },
                    )
                } else {
                    detectDragGestures { change, dragAmount ->
                        change.consume()
                        val sp = latestSpace
                        val vp = ViewportMath.computeSpaceViewport(
                            canvasWidth = size.width.toFloat(),
                            canvasHeight = size.height.toFloat(),
                            worldWidth = sp.worldWidth,
                            worldHeight = sp.worldHeight,
                            cameraX = latestCamX,
                            cameraY = latestCamY,
                        )
                        latestPan(-dragAmount.x / vp.scaleX, -dragAmount.y / vp.scaleY)
                    }
                }
            },
    ) {
        val pulse = (sin(simTimeSec * 3.4f) * 0.5f + 0.5f)
        // Backdrop nebula reacts subtly to Global Infestation Third (0-33, 34-66, 67-100)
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

        // Animated spore drift filaments in Space when Global Infestation enters Hive/Flood World thirds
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
        )
        val scale = vp.uniformScale

        fun toScreen(wx: Float, wy: Float) = Offset(vp.toScreenX(wx), vp.toScreenY(wy))

        val dashSeam = PathEffect.dashPathEffect(floatArrayOf(12f, 9f), 0f)
        // Subtle moving cyan torus wrap seam lines so wrapped Space clearly reads differently from box-arena Planet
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

        // Subtle wrapped trade/transit guide lanes connecting the 4 spread-out worlds (shortest wrapped arc)
        val locs = space.locations
        for (i in locs.indices) {
            for (j in i + 1 until locs.size) {
                val p1 = toScreen(locs[i].x, locs[i].y)
                val p2 = Offset(p1.x + vp.deltaScreenX(locs[i].x, locs[j].x), p1.y + vp.deltaScreenY(locs[i].y, locs[j].y))
                drawLine(Color(0x267A9EA8), p1, p2, strokeWidth = 1.2f, pathEffect = dashSeam)
            }
        }

        // Active RTS order lines for selected UNSC ships & hostile Flood transit arcs
        for (actor in space.actors) {
            if (!actor.alive) continue
            val p1 = toScreen(actor.x, actor.y)
            if (actor.faction == Faction.UNSC && actor.selected) {
                when (actor.orderType) {
                    SpaceOrderType.MOVE -> {
                        val p2 = Offset(p1.x + vp.deltaScreenX(actor.x, actor.targetX), p1.y + vp.deltaScreenY(actor.y, actor.targetY))
                        drawLine(Color(0xCCB4CC82), p1, p2, strokeWidth = 2.0f, pathEffect = dashSeam)
                        drawCircle(Color(0xFFB4CC82), 5f, p2, style = Stroke(width = 1.6f))
                    }
                    SpaceOrderType.ATTACK -> {
                        val enemy = actor.targetActorId?.let { tid -> space.actors.firstOrNull { it.id == tid && it.alive } }
                        val tx = enemy?.x ?: actor.targetX
                        val ty = enemy?.y ?: actor.targetY
                        val p2 = Offset(p1.x + vp.deltaScreenX(actor.x, tx), p1.y + vp.deltaScreenY(actor.y, ty))
                        drawLine(Color(0xCCE05246), p1, p2, strokeWidth = 2.2f, pathEffect = dashSeam)
                        drawCircle(Color(0xFFE05246), 6f, p2, style = Stroke(width = 1.8f))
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
                        drawLine(Color(0xCC5FA8D3), p1, p2, strokeWidth = 2.0f, pathEffect = dashSeam)
                        drawCircle(Color(0xFF5FA8D3), 6f, p2, style = Stroke(width = 1.8f))
                    }
                    else -> Unit
                }
            } else if (actor.faction == Faction.FLOOD && actor.detectedByPlayer && !actor.isPersistentShip) {
                val p2 = Offset(p1.x + vp.deltaScreenX(actor.x, actor.targetX), p1.y + vp.deltaScreenY(actor.y, actor.targetY))
                drawLine(Color(0x777BE83A), p1, p2, strokeWidth = 1.6f, pathEffect = dashSeam)
            }
        }

        // Draw the 4 spread-out destinations + rally pins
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

            val nameColor = if (!loc.floodDiscovered) {
                Color(0xFFCDE0E8)
            } else {
                when (loc.owner) {
                    LocationOwner.FLOOD_HELD -> Color(0xFF9BFF5A)
                    LocationOwner.CONTESTED -> Color(0xFFF2B63D)
                    LocationOwner.UNSC -> Color(0xFFB4CC82)
                    LocationOwner.PASSIVE -> Color(0xFFCDE0E8)
                }
            }
            val measured = textMeasurer.measure(
                text = loc.name,
                style = TextStyle(color = nameColor, fontSize = 11.sp, fontWeight = FontWeight.Bold),
            )
            val labelY = pos.y + 48f * scale.coerceAtLeast(0.8f)
            drawText(
                textLayoutResult = measured,
                topLeft = Offset(pos.x - measured.size.width * 0.5f, labelY),
            )
            val statusStr = when {
                !loc.floodDiscovered -> "UNSCANNED · SCOUT SECTOR"
                loc.owner == LocationOwner.FLOOD_HELD -> "FLOOD WORLD 100%"
                loc.infestationPercent > 0 -> "${loc.owner.label.uppercase()} · ${loc.infestationPercent}% INF"
                else -> "${loc.owner.label.uppercase()} · DEF ${loc.orbitalDefenseHp.toInt()}"
            }
            val subMeasured = textMeasurer.measure(
                text = statusStr,
                style = TextStyle(
                    color = when {
                        !loc.floodDiscovered -> Color(0xFF9BB0B8)
                        loc.owner == LocationOwner.FLOOD_HELD -> Color(0xFFE05246)
                        loc.infestationPercent > 0 -> Color(0xFF9BFF5A)
                        else -> Color(0xFF9BB0B8)
                    },
                    fontSize = 9.sp,
                ),
            )
            drawText(
                textLayoutResult = subMeasured,
                topLeft = Offset(pos.x - subMeasured.size.width * 0.5f, labelY + 13f),
            )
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

        // Draw controllable ships & detected Flood Space actors with crisp pixel sprites, selection rings & HP bars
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
                        style = Stroke(width = 1.4f, pathEffect = dashSeam),
                    )
                }
                drawCircle(Color(0x36B4CC82), 29f, pos)
                drawCircle(Color(0xFFE6F4A8), 29f, pos, style = Stroke(width = 2.6f))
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
                    drawCircle(Color(0x38B4CC82), 20f, pos)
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

            if (actor.controlGroup != null && actor.faction == Faction.UNSC) {
                val gTag = textMeasurer.measure(
                    text = "G${actor.controlGroup}",
                    style = TextStyle(color = Color(0xFFE6F4A8), fontSize = 8.sp, fontWeight = FontWeight.Bold),
                )
                drawRect(Color(0xDD101510), Offset(pos.x + 14f, pos.y - 28f), Size(gTag.size.width + 4f, gTag.size.height + 2f))
                drawText(gTag, topLeft = Offset(pos.x + 16f, pos.y - 27f))
            }
        }

        // Box-select marquee overlay in Space (unified with Planet!)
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

    // Orbital defense perimeter arc when online and scanned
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
        // Larger detailed Halo Ring installation with glowing metallic inner band (starts NOT consumed!)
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

    // Biomass corruption blotches scale proportionally to infestation % (hidden until sector discovered!)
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
