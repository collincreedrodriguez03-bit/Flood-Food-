package com.example.game.render

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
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
import com.example.game.sim.LocationBiome
import com.example.game.sim.LocationOwner
import com.example.game.sim.SpaceActorKind
import com.example.game.sim.SpaceSimSnapshot
import com.example.game.sim.StrategicLocation
import com.example.game.sim.WrapMath
import com.example.game.sprites.SpriteAtlas
import com.example.game.sprites.UnitSpriteId
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

/**
 * BUILD 1.0.5 full-screen flat top-down wrapped Space map:
 * - ONLY 4 spread-out destinations: Frozen, Desert, Jungle (start), Ring (starts NOT consumed).
 * - Crisp canonical ship sprites (FilterQuality.None), orbital defense rings,
 *   real Space Battle tracers/bursts/HP bars, and animated Infestation Third backdrop extensions.
 * - ALWAYS viewable regardless of whether the player owns space vehicles (LOCKED rule).
 */
@Composable
fun SpaceMapCanvas(
    space: SpaceSimSnapshot,
    simTimeSec: Float,
    onSelectLocation: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val textMeasurer = rememberTextMeasurer()
    val latestSpace by rememberUpdatedState(space)
    val latestSelect by rememberUpdatedState(onSelectLocation)
    val floodCarrierBmp = remember { SpriteAtlas.getInfested(UnitSpriteId.CIV_FREIGHTER, stage = 3) }
    val floodPodBmp = remember { SpriteAtlas.get(UnitSpriteId.FLOOD_INFECTION) }
    val defaultEscortBmp = remember { SpriteAtlas.get(UnitSpriteId.PARIS) }

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    val sp = latestSpace
                    val scale = min(size.width / sp.worldWidth, size.height / sp.worldHeight)
                    val ox = (size.width - sp.worldWidth * scale) * 0.5f
                    val oy = (size.height - sp.worldHeight * scale) * 0.5f
                    val hit = sp.locations.minByOrNull { loc ->
                        val sx = ox + loc.x * scale
                        val sy = oy + loc.y * scale
                        hypot(offset.x - sx, offset.y - sy)
                    }
                    if (hit != null) {
                        val sx = ox + hit.x * scale
                        val sy = oy + hit.y * scale
                        if (hypot(offset.x - sx, offset.y - sy) <= 70f.coerceAtLeast(48f * scale)) {
                            latestSelect(hit.id)
                        }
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

        val scale = min(size.width / space.worldWidth, size.height / space.worldHeight)
        val ox = (size.width - space.worldWidth * scale) * 0.5f
        val oy = (size.height - space.worldHeight * scale) * 0.5f

        fun toScreen(wx: Float, wy: Float) = Offset(ox + wx * scale, oy + wy * scale)

        val dashSeam = PathEffect.dashPathEffect(floatArrayOf(12f, 9f), 0f)
        drawRect(
            color = Color(0x554D6B5A),
            topLeft = Offset(ox + 8f, oy + 8f),
            size = Size(space.worldWidth * scale - 16f, space.worldHeight * scale - 16f),
            style = Stroke(width = 1.6f, pathEffect = dashSeam),
        )

        // Subtle wrapped trade/transit guide cross-lanes connecting the 4 worlds
        val locs = space.locations
        for (i in locs.indices) {
            for (j in i + 1 until locs.size) {
                val p1 = toScreen(locs[i].x, locs[i].y)
                val p2 = toScreen(locs[j].x, locs[j].y)
                drawLine(Color(0x227A9EA8), p1, p2, strokeWidth = 1.2f, pathEffect = dashSeam)
            }
        }

        // Active transit lanes
        for (actor in space.actors) {
            val origin = space.locations.firstOrNull { it.id == actor.originId } ?: continue
            val target = space.locations.firstOrNull { it.id == actor.targetId } ?: continue
            val p1 = toScreen(origin.x, origin.y)
            val p2 = toScreen(target.x, target.y)
            val lineCol = if (actor.faction == Faction.FLOOD) Color(0xAA7BE83A) else Color(0xAA5FA8D3)
            drawLine(lineCol, p1, p2, strokeWidth = 2.0f, pathEffect = dashSeam)
        }

        // Draw the 4 spread-out destinations
        for (loc in space.locations) {
            val pos = toScreen(loc.x, loc.y)
            val isActive = loc.id == space.activeLocationId
            val isSelected = loc.id == space.selectedLocationId
            drawStrategicLocation(loc, pos, scale, pulse, isActive, isSelected)

            // Draw real orbiting UNSC fleet pixel silhouettes around active sector when built
            if (isActive && space.fleetSpriteIds.isNotEmpty()) {
                space.fleetSpriteIds.take(4).forEachIndexed { idx, shipId ->
                    val angle = simTimeSec * 0.55f + idx * (Math.PI.toFloat() * 2f / space.fleetSpriteIds.size.coerceAtLeast(1))
                    val orbitR = 54f * scale.coerceAtLeast(0.85f)
                    val sp = Offset(pos.x + cos(angle) * orbitR, pos.y + sin(angle) * orbitR)
                    val bmp = SpriteAtlas.get(shipId)
                    val targetW = (bmp.width * 0.30f * scale.coerceAtLeast(0.85f)).roundToInt().coerceIn(12, 28)
                    val targetH = (bmp.height * 0.30f * scale.coerceAtLeast(0.85f)).roundToInt().coerceIn(22, 48)
                    val deg = Math.toDegrees(angle.toDouble()).toFloat() + 180f
                    rotate(degrees = deg, pivot = sp) {
                        drawImage(
                            image = bmp,
                            dstOffset = IntOffset((sp.x - targetW * 0.5f).roundToInt(), (sp.y - targetH * 0.5f).roundToInt()),
                            dstSize = IntSize(targetW, targetH),
                            filterQuality = FilterQuality.None,
                        )
                    }
                }
            }

            val nameColor = when (loc.owner) {
                LocationOwner.FLOOD_HELD -> Color(0xFF9BFF5A)
                LocationOwner.CONTESTED -> Color(0xFFF2B63D)
                LocationOwner.UNSC -> Color(0xFFB4CC82)
                LocationOwner.PASSIVE -> Color(0xFFCDE0E8)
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
                loc.owner == LocationOwner.FLOOD_HELD -> "FLOOD WORLD 100%"
                loc.infestationPercent > 0 -> "${loc.owner.label.uppercase()} · ${loc.infestationPercent}% INF"
                else -> "${loc.owner.label.uppercase()} · DEF ${loc.orbitalDefenseHp.toInt()}"
            }
            val subMeasured = textMeasurer.measure(
                text = statusStr,
                style = TextStyle(
                    color = when {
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
            val dx = WrapMath.delta(t.x1, t.x2, space.worldWidth)
            val dy = WrapMath.delta(t.y1, t.y2, space.worldHeight)
            val s2 = Offset(s1.x + dx * scale, s1.y + dy * scale)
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

        // Draw transit actors using crisp canonical pixel sprites + HP bar
        for (actor in space.actors) {
            val pos = toScreen(actor.x, actor.y)
            val heading = actor.angleDeg

            when (actor.kind) {
                SpaceActorKind.FLOOD_POD -> {
                    drawCircle(Color(0x557BE83A), 14f, pos)
                    rotate(heading, pos) {
                        drawImage(floodPodBmp, IntOffset((pos.x - 10f).roundToInt(), (pos.y - 10f).roundToInt()), IntSize(20, 20), filterQuality = FilterQuality.None)
                    }
                }
                SpaceActorKind.FLOOD_SPORE -> {
                    drawCircle(Color(0x5588D94A), 18f + pulse * 5f, pos)
                    drawCircle(Color(0xAA6B3E61), 8f, pos)
                    drawImage(floodPodBmp, IntOffset((pos.x - 8f).roundToInt(), (pos.y - 8f).roundToInt()), IntSize(16, 16), filterQuality = FilterQuality.None)
                }
                SpaceActorKind.FLOOD_CARRIER, SpaceActorKind.FLOOD_INFECTED_SHIP -> {
                    drawCircle(Color(0x559B4B8A), 20f, pos)
                    rotate(heading, pos) {
                        drawImage(floodCarrierBmp, IntOffset((pos.x - 12f).roundToInt(), (pos.y - 24f).roundToInt()), IntSize(24, 48), filterQuality = FilterQuality.None)
                    }
                }
                else -> {
                    val bmp = actor.spriteId?.let { SpriteAtlas.get(it) } ?: defaultEscortBmp
                    drawCircle(Color(0x44B4CC82), 16f, pos)
                    rotate(heading, pos) {
                        drawImage(bmp, IntOffset((pos.x - 11f).roundToInt(), (pos.y - 22f).roundToInt()), IntSize(22, 44), filterQuality = FilterQuality.None)
                    }
                }
            }

            // Space combat HP bar
            if (actor.hp < actor.maxHp) {
                val bw = 28f
                val hpRatio = (actor.hp / actor.maxHp.coerceAtLeast(1f)).coerceIn(0f, 1f)
                val barCol = if (actor.faction == Faction.FLOOD) Color(0xFF7BE83A) else Color(0xFFB4CC82)
                drawRect(Color(0xCC0A0D0B), Offset(pos.x - bw * 0.5f, pos.y - 28f), Size(bw, 4f))
                drawRect(barCol, Offset(pos.x - bw * 0.5f, pos.y - 28f), Size(bw * hpRatio, 4f))
            }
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

    if (loc.owner == LocationOwner.FLOOD_HELD) {
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0x997BE83A), Color(0x556B3E61), Color.Transparent),
                center = pos,
                radius = r * (2.1f + pulse * 0.3f),
            ),
            radius = r * (2.1f + pulse * 0.3f),
            center = pos,
        )
    } else if (loc.owner == LocationOwner.CONTESTED) {
        drawCircle(Color(0x33F2B63D), r * 1.48f, pos)
    }

    // Orbital defense perimeter arc when online
    if (loc.orbitalDefenseHp > 0f && loc.owner != LocationOwner.FLOOD_HELD) {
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

    // Biomass corruption blotches scale proportionally to infestation %
    if (loc.infestationPercent > 0) {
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
