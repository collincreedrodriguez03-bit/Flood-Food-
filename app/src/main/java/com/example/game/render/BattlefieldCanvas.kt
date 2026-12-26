package com.example.game.render

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.example.game.CameraState
import com.example.game.sim.ArenaMath
import com.example.game.sim.BuildGhostState
import com.example.game.sim.BuildingType
import com.example.game.sim.CorruptionPatch
import com.example.game.sim.InfestationThird
import com.example.game.sim.UnitCatalog
import com.example.game.sprites.UnitSpriteId
import com.example.game.sim.EntityKind
import com.example.game.sim.Faction
import com.example.game.sim.InteractionMode
import com.example.game.sim.LocationBiome
import com.example.game.sim.OrderType
import com.example.game.sim.PlaceholderTuning
import com.example.game.sim.SimEntity
import com.example.game.sim.SimSnapshot
import com.example.game.sprites.SpriteAtlas
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

private data class TreeCluster(val x: Float, val y: Float, val r: Float, val shade: Int)

/**
 * Build 1.0.11 flat top-down crisp pixel Canvas renderer for the non-wrapping Planet/Ring Box Arena,
 * FilterQuality.None sprites, dirt colony roads, marsh ponds, forest clusters,
 * horror Flood biomass corruption (tendrils, flesh growths, toxic glow, spore fog),
 * diegetic structure labels, build ghost, rally/patrol/escort lines, production & staff pips.
 */
@Composable
fun BattlefieldCanvas(
    snapshot: SimSnapshot,
    camera: CameraState,
    mode: InteractionMode,
    buildGhost: BuildGhostState?,
    showWrapGrid: Boolean,
    onTapWorld: (Float, Float) -> Unit,
    onMoveGhostWorld: (Float, Float) -> Unit,
    onBoxSelectWorld: (Float, Float, Float, Float) -> Unit,
    onPanWorld: (Float, Float) -> Unit,
    onZoom: (Float) -> Unit,
    onViewportSizeChanged: (Float, Float) -> Unit = { _, _ -> },
    orbitalPreviewWorld: Pair<Float, Float>? = null,
    modifier: Modifier = Modifier,
) {
    val groundTile = remember { SpriteAtlas.getGroundTile() }
    val textMeasurer = rememberTextMeasurer()
    val trees = remember {
        val rng = Random(90210)
        buildList {
            // Frame borders & pockets while keeping HQ, Colony, Roads, and Nest clear
            repeat(120) {
                val tx = rng.nextFloat() * (PlaceholderTuning.WORLD_WIDTH - 120f) + 60f
                val ty = rng.nextFloat() * (PlaceholderTuning.WORLD_HEIGHT - 120f) + 60f
                val nearHq = ArenaMath.distance(tx, ty, 512f, 2560f) < 330f
                val nearColony = ArenaMath.distance(tx, ty, 1600f, 1600f) < 360f
                val nearNest = ArenaMath.distance(tx, ty, 2688f, 512f) < 300f
                val nearRoad1 = abs((tx + ty) - 3140f) < 120f
                if (!nearHq && !nearColony && !nearNest && !nearRoad1) {
                    add(TreeCluster(tx, ty, 24f + rng.nextFloat() * 24f, rng.nextInt(3)))
                }
            }
        }
    }

    var dragStartScreen by remember { mutableStateOf<Offset?>(null) }
    var dragEndScreen by remember { mutableStateOf<Offset?>(null) }

    val latestCamera by rememberUpdatedState(camera)
    val latestTap by rememberUpdatedState(onTapWorld)
    val latestMoveGhost by rememberUpdatedState(onMoveGhostWorld)
    val latestBoxSelect by rememberUpdatedState(onBoxSelectWorld)
    val latestPan by rememberUpdatedState(onPanWorld)
    val latestZoom by rememberUpdatedState(onZoom)

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .onSizeChanged { sz -> onViewportSizeChanged(sz.width.toFloat(), sz.height.toFloat()) }
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    val cam = latestCamera
                    val wx = cam.x + (offset.x - size.width * 0.5f) / cam.zoom
                    val wy = cam.y + (offset.y - size.height * 0.5f) / cam.zoom
                    latestTap(wx, wy)
                }
            }
            .pointerInput(mode) {
                when (mode) {
                    InteractionMode.BOX_SELECT -> {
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
                                val cam = latestCamera
                                if (s != null && e != null) {
                                    val wx1 = cam.x + (s.x - size.width * 0.5f) / cam.zoom
                                    val wy1 = cam.y + (s.y - size.height * 0.5f) / cam.zoom
                                    val wx2 = cam.x + (e.x - size.width * 0.5f) / cam.zoom
                                    val wy2 = cam.y + (e.y - size.height * 0.5f) / cam.zoom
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
                    }
                    InteractionMode.BUILD_GHOST -> {
                        detectDragGestures(
                            onDragStart = { pos ->
                                val cam = latestCamera
                                val wx = cam.x + (pos.x - size.width * 0.5f) / cam.zoom
                                val wy = cam.y + (pos.y - size.height * 0.5f) / cam.zoom
                                latestMoveGhost(wx, wy)
                            },
                            onDrag = { change, _ ->
                                change.consume()
                                val cam = latestCamera
                                val wx = cam.x + (change.position.x - size.width * 0.5f) / cam.zoom
                                val wy = cam.y + (change.position.y - size.height * 0.5f) / cam.zoom
                                latestMoveGhost(wx, wy)
                            },
                        )
                    }
                    else -> {
                        detectTransformGestures { _, pan, zoom, _ ->
                            val cam = latestCamera
                            if (zoom != 1f) latestZoom(zoom)
                            if (pan != Offset.Zero) {
                                latestPan(-pan.x / cam.zoom, -pan.y / cam.zoom)
                            }
                        }
                    }
                }
            },
    ) {
        val vp = ViewportMath.computePlanetViewport(
            canvasWidth = size.width,
            canvasHeight = size.height,
            cameraX = camera.x,
            cameraY = camera.y,
            zoom = camera.zoom,
        )
        val halfW = vp.halfW
        val halfH = vp.halfH
        val worldW = snapshot.worldWidth
        val worldH = snapshot.worldHeight
        val zoom = vp.zoom

        fun toScreen(wx: Float, wy: Float): Offset =
            Offset(halfW + (wx - camera.x) * zoom, halfH + (wy - camera.y) * zoom)

        // 0. Dark out-of-bounds void outside BOX ARENA [0..worldW, 0..worldH]
        drawRect(Color(0xFF070A08))

        // 1. Bounded pixel ground ONLY inside BOX ARENA [0..worldW, 0..worldH]
        val tileSizeWorld = 128f
        val viewLeft = max(0f, vp.viewLeft)
        val viewTop = max(0f, vp.viewTop)
        val viewRight = min(worldW, vp.viewRight)
        val viewBottom = min(worldH, vp.viewBottom)

        val startTileX = floor(viewLeft / tileSizeWorld).toInt().coerceAtLeast(0)
        val endTileX = (ceil(viewRight / tileSizeWorld).toInt() - 1).coerceAtMost((worldW / tileSizeWorld).toInt() - 1)
        val startTileY = floor(viewTop / tileSizeWorld).toInt().coerceAtLeast(0)
        val endTileY = (ceil(viewBottom / tileSizeWorld).toInt() - 1).coerceAtMost((worldH / tileSizeWorld).toInt() - 1)

        if (endTileX >= startTileX && endTileY >= startTileY) {
            when (snapshot.activeBiome) {
                LocationBiome.RING -> {
                    // Distinct Ring metallic alloy deck plates & cyan conduit seams (NO Jungle grass clone!)
                    for (ty in startTileY..endTileY) {
                        for (tx in startTileX..endTileX) {
                            val sx = (tx * tileSizeWorld - camera.x) * zoom + halfW
                            val sy = (ty * tileSizeWorld - camera.y) * zoom + halfH
                            val dw = ceil(tileSizeWorld * zoom) + 1f
                            val plateColor = if ((tx + ty) % 2 == 0) Color(0xFF1E262E) else Color(0xFF232C35)
                            drawRect(plateColor, Offset(sx, sy), Size(dw, dw))
                            drawRect(Color(0xFF33414E), Offset(sx, sy), Size(dw, dw), style = Stroke(width = 1.4f))
                            if (tx % 4 == 0) {
                                drawLine(
                                    Color(0x444FA8C8),
                                    Offset(sx + dw * 0.5f, sy),
                                    Offset(sx + dw * 0.5f, sy + dw),
                                    strokeWidth = 2.0f * zoom.coerceAtLeast(0.6f),
                                )
                            }
                            if (ty % 4 == 0) {
                                drawLine(
                                    Color(0x334FA8C8),
                                    Offset(sx, sy + dw * 0.5f),
                                    Offset(sx + dw, sy + dw * 0.5f),
                                    strokeWidth = 2.0f * zoom.coerceAtLeast(0.6f),
                                )
                            }
                        }
                    }
                }
                else -> {
                    for (ty in startTileY..endTileY) {
                        for (tx in startTileX..endTileX) {
                            val sx = (tx * tileSizeWorld - camera.x) * zoom + halfW
                            val sy = (ty * tileSizeWorld - camera.y) * zoom + halfH
                            val dw = ceil(tileSizeWorld * zoom).toInt() + 1
                            drawImage(
                                image = groundTile,
                                dstOffset = IntOffset(sx.roundToInt(), sy.roundToInt()),
                                dstSize = IntSize(dw, dw),
                                filterQuality = FilterQuality.None,
                            )
                        }
                    }
                    // Placeholder biome tint overlay for non-Jungle worlds (labeled [PH BIOME] in HUD)
                    val biomeOverlay = when (snapshot.activeBiome) {
                        LocationBiome.FROZEN -> Color(0x997FA8C8)
                        LocationBiome.DESERT -> Color(0x88A88954)
                        else -> null
                    }
                    if (biomeOverlay != null) {
                        drawRect(biomeOverlay, toScreen(viewLeft, viewTop), Size((viewRight - viewLeft) * zoom, (viewBottom - viewTop) * zoom))
                    }
                }
            }
        }

        // Visible fortified BOX ARENA perimeter wall & corner bastions (NO planet wrap!)
        val arenaTL = toScreen(0f, 0f)
        val arenaSize = Size(worldW * zoom, worldH * zoom)
        drawRect(Color(0xFF2B352A), arenaTL, arenaSize, style = Stroke(width = 14f * zoom.coerceAtLeast(0.6f)))
        drawRect(Color(0xFFB4CC82).copy(alpha = 0.72f), arenaTL, arenaSize, style = Stroke(width = 2.6f))
        val cornerSize = 18f * zoom.coerceAtLeast(0.75f)
        listOf(
            Offset(0f, 0f),
            Offset(worldW, 0f),
            Offset(0f, worldH),
            Offset(worldW, worldH),
        ).forEach { corner ->
            val cp = toScreen(corner.x, corner.y)
            drawRect(
                color = Color(0xFFF2B63D),
                topLeft = Offset(cp.x - cornerSize * 0.5f, cp.y - cornerSize * 0.5f),
                size = Size(cornerSize, cornerSize),
            )
            drawRect(
                color = Color(0xFF0E120F),
                topLeft = Offset(cp.x - cornerSize * 0.5f, cp.y - cornerSize * 0.5f),
                size = Size(cornerSize, cornerSize),
                style = Stroke(width = 1.6f),
            )
        }

        // 2. Environmental Landmarks: concrete aprons, colony roads, marsh ponds, tree pockets
        drawEnvironmentalLandmarks(snapshot, ::toScreen, zoom, trees)

        // 3. HORROR FLOOD CORRUPTION LAYER (tendrils, violet/flesh biomass pools, toxic glow, spore fog)
        val pulse = (sin(snapshot.simTimeSec * 2.8f) * 0.5f + 0.5f)
        for (patch in snapshot.corruptionPatches) {
            val sc = toScreen(patch.x, patch.y)
            val reach = patch.radius * zoom * 1.45f
            if (sc.x < -reach || sc.x > size.width + reach || sc.y < -reach || sc.y > size.height + reach) continue
            drawCorruptionPatch(patch, sc, zoom, pulse, snapshot.simTimeSec)
        }

        // Extra creeping corruption tendrils underneath every infested conversion
        for (e in snapshot.entities) {
            if (!e.alive || (!e.isInfestedConversion && e.infestationProgress <= 0.25f)) continue
            val sc = toScreen(e.x, e.y)
            if (sc.x < -120f || sc.x > size.width + 120f || sc.y < -120f || sc.y > size.height + 120f) continue
            drawEntityCorruptionAura(sc, e.radius * zoom, e.id, pulse, if (e.isInfestedConversion) 1f else e.infestationProgress)
        }

        // 4. Optional Developer arena coordinate grid OR build-placement snap grid (clamped to box arena)
        if (showWrapGrid || buildGhost != null) {
            val gridStep = if (buildGhost != null) 64f else 240f
            val gx0 = floor(viewLeft / gridStep).toInt().coerceAtLeast(0)
            val gx1 = ceil(viewRight / gridStep).toInt().coerceAtMost((worldW / gridStep).toInt())
            val yStart = toScreen(0f, 0f).y.coerceIn(0f, size.height)
            val yEnd = toScreen(0f, worldH).y.coerceIn(0f, size.height)
            for (gx in gx0..gx1) {
                val wx = gx * gridStep
                val sx = toScreen(wx, 0f).x
                drawLine(
                    color = if (buildGhost != null) Color(0x2AFFFFFF) else Color(0x1EFFFFFF),
                    start = Offset(sx, yStart),
                    end = Offset(sx, yEnd),
                    strokeWidth = 1f,
                )
            }
            val gy0 = floor(viewTop / gridStep).toInt().coerceAtLeast(0)
            val gy1 = ceil(viewBottom / gridStep).toInt().coerceAtMost((worldH / gridStep).toInt())
            val xStart = toScreen(0f, 0f).x.coerceIn(0f, size.width)
            val xEnd = toScreen(worldW, 0f).x.coerceIn(0f, size.width)
            for (gy in gy0..gy1) {
                val wy = gy * gridStep
                val sy = toScreen(0f, wy).y
                drawLine(
                    color = if (buildGhost != null) Color(0x2AFFFFFF) else Color(0x1EFFFFFF),
                    start = Offset(xStart, sy),
                    end = Offset(xEnd, sy),
                    strokeWidth = 1f,
                )
            }
        }

        // 5. Range rings (Rusted Warfare feel) + order lines & factory rally pins for selected entities
        val dashOrder = PathEffect.dashPathEffect(floatArrayOf(6f, 5f), 0f)
        val dashRange = PathEffect.dashPathEffect(floatArrayOf(8f, 6f), 0f)
        for (e in snapshot.entities) {
            if (!e.selected || !e.alive) continue
            val weaponRange = when {
                e.buildingType == BuildingType.TURRET -> PlaceholderTuning.TURRET_RANGE
                e.kind == EntityKind.MARINE_SQUAD -> PlaceholderTuning.MARINE_RANGE
                e.kind == EntityKind.UNSC_COMBAT_UNIT -> UnitCatalog.specFor(e.spriteId)?.range ?: PlaceholderTuning.MARINE_RANGE
                e.kind == EntityKind.CIVILIAN && e.spriteId == UnitSpriteId.CIV_MILITIA -> PlaceholderTuning.MILITIA_RANGE
                e.spriteId == UnitSpriteId.FLOOD_PURE_RANGED -> PlaceholderTuning.FLOOD_PURE_RANGED_RANGE
                else -> 0f
            }
            if (weaponRange > 0f) {
                val scR = toScreen(e.x, e.y)
                val ringColor = if (e.faction == Faction.FLOOD) Color(0x557BE83A) else Color(0x55B4CC82)
                drawCircle(
                    color = ringColor,
                    radius = weaponRange * zoom,
                    center = scR,
                    style = Stroke(width = 1.4f, pathEffect = dashRange),
                )
            }
            if (e.isProducer) {
                val s1 = toScreen(e.x, e.y)
                val s2 = toScreen(e.rallyX, e.rallyY)
                drawLine(Color(0xCCF2B63D), s1, s2, strokeWidth = 2f, pathEffect = dashOrder)
                drawCircle(Color(0xFFF2B63D), radius = 6f, center = s2, style = Stroke(width = 2f))
                drawCircle(Color(0xFFF2B63D), radius = 2.5f, center = s2)
            }
            when (e.orderType) {
                OrderType.MOVE, OrderType.ATTACK, OrderType.CLAIM, OrderType.STAFF -> {
                    val s1 = toScreen(e.x, e.y)
                    val tx = e.targetEntityId?.let { tid -> snapshot.entities.firstOrNull { it.id == tid }?.x } ?: e.targetX
                    val ty = e.targetEntityId?.let { tid -> snapshot.entities.firstOrNull { it.id == tid }?.y } ?: e.targetY
                    val s2 = toScreen(tx, ty)
                    val lineColor = when (e.orderType) {
                        OrderType.ATTACK -> Color(0xCCE05246)
                        OrderType.CLAIM -> Color(0xCC5FA8D3)
                        OrderType.STAFF -> Color(0xCCF2B63D)
                        else -> Color(0xAAB4CC82)
                    }
                    drawLine(lineColor, s1, s2, strokeWidth = 1.8f, pathEffect = dashOrder)
                    drawCircle(lineColor, radius = 4.5f, center = s2)
                }
                OrderType.PATROL -> {
                    val s1 = toScreen(e.patrolAnchorX, e.patrolAnchorY)
                    val s2 = toScreen(e.targetX, e.targetY)
                    drawLine(Color(0xCC7BE8F8), s1, s2, strokeWidth = 1.8f, pathEffect = dashOrder)
                    drawCircle(Color(0xFF7BE8F8), radius = 5f, center = s1, style = Stroke(width = 1.6f))
                    drawCircle(Color(0xFF7BE8F8), radius = 5f, center = s2, style = Stroke(width = 1.6f))
                }
                OrderType.ESCORT -> {
                    val ally = e.escortTargetId?.let { aid -> snapshot.entities.firstOrNull { it.id == aid && it.alive } }
                    if (ally != null) {
                        val s1 = toScreen(e.x, e.y)
                        val s2 = toScreen(ally.x, ally.y)
                        drawLine(Color(0xCCF2B63D), s1, s2, strokeWidth = 1.8f, pathEffect = dashOrder)
                        drawCircle(Color(0xFFF2B63D), radius = 5f, center = s2, style = Stroke(width = 1.5f))
                    }
                }
                else -> Unit
            }
        }

        // 6. Entities sorted back-to-front (buildings -> nest -> ground -> mobile -> air on top!)
        val sorted = snapshot.entities.sortedBy {
            when {
                it.kind == EntityKind.UNSC_BUILDING && it.buildingType != BuildingType.TURRET -> 0
                it.kind == EntityKind.PASSIVE_BUILDING -> 0
                it.kind == EntityKind.FLOOD_NEST -> 1
                it.kind == EntityKind.PASSIVE_VEHICLE -> 2
                it.buildingType == BuildingType.TURRET -> 2
                it.isAirUnit() -> 5
                else -> 3
            }
        }

        val nestPulse = sin(snapshot.simTimeSec * 3.8f) * 0.05f
        for (e in sorted) {
            if (!e.alive) continue
            val sc = toScreen(e.x, e.y)
            val drawSizePx = max(e.spriteId.widthPx, e.spriteId.heightPx) * zoom * 1.4f
            if (sc.x < -drawSizePx || sc.x > size.width + drawSizePx ||
                sc.y < -drawSizePx || sc.y > size.height + drawSizePx
            ) continue
            drawEntity(e, sc, zoom, nestPulse, simTimeSec = snapshot.simTimeSec, staffCount = snapshot.staffCounts[e.id] ?: 0)

            // Compact control group badge (G1 / G2) on grouped selected units
            if (e.selected && e.controlGroup != null && zoom >= 0.7f) {
                val gTag = textMeasurer.measure(
                    text = "G${e.controlGroup}",
                    style = TextStyle(color = Color(0xFFE6F4A8), fontSize = 8.sp, fontWeight = FontWeight.Bold),
                )
                val gx = sc.x + e.radius * zoom * 0.55f
                val gy = sc.y - e.radius * zoom * 0.85f
                drawRect(Color(0xDD101510), Offset(gx - 2f, gy - 1f), Size(gTag.size.width + 4f, gTag.size.height + 2f))
                drawText(gTag, topLeft = Offset(gx, gy))
            }

            // Bug 44: Compact Pelican cargo badge when carrying embarked units
            if (e.isTransport && (e.embarkedCargo.isNotEmpty() || e.selected)) {
                val cap = e.cargoCapacity.takeIf { it > 0 } ?: PlaceholderTuning.PELICAN_CARGO_CAPACITY
                val cTag = textMeasurer.measure(
                    text = "CARGO ${e.cargoUsedSlots}/$cap",
                    style = TextStyle(color = Color(0xFF7BE8F8), fontSize = 8.sp, fontWeight = FontWeight.Bold),
                )
                val cx = sc.x - cTag.size.width * 0.5f
                val cy = sc.y + e.radius * zoom * 0.72f + 4f
                drawRect(Color(0xDD0E1518), Offset(cx - 3f, cy - 1f), Size(cTag.size.width + 6f, cTag.size.height + 2f))
                drawText(cTag, topLeft = Offset(cx, cy))
            }

            // Crisp diegetic building labels (HQ, Barracks, Reactor, Mine, Clinic, Warehouse...) — NOT debug overlays
            if (zoom >= 0.85f &&
                (e.kind == EntityKind.UNSC_BUILDING && e.buildingType != BuildingType.WALL && e.buildingType != BuildingType.TURRET ||
                    e.kind == EntityKind.PASSIVE_BUILDING)
            ) {
                val label = e.displayName
                val measured = textMeasurer.measure(
                    text = label,
                    style = TextStyle(
                        color = when (e.faction) {
                            Faction.UNSC -> Color(0xFFE4EDCC)
                            Faction.FLOOD -> Color(0xFF9BFF5A)
                            Faction.PASSIVE -> Color(0xFFD5E6F0)
                        },
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                )
                val ly = sc.y - e.spriteId.heightPx * zoom * 0.5f - measured.size.height - 6f
                drawRect(
                    color = Color(0xAA0D110E),
                    topLeft = Offset(sc.x - measured.size.width * 0.5f - 3f, ly - 1f),
                    size = Size(measured.size.width + 6f, measured.size.height + 2f),
                )
                drawText(measured, topLeft = Offset(sc.x - measured.size.width * 0.5f, ly))
            }
        }

        // 7. Translucent drifting spore haze scaled by infestation third (readable horror dread, zero silhouette clutter!)
        val (fogCore, fogMid) = when (snapshot.infestationThird) {
            InfestationThird.FERAL -> Color(0x164E3538) to Color(0x0A332028)
            InfestationThird.HIVE_PODS -> Color(0x1E6B3E56) to Color(0x104A2A3B)
            InfestationThird.FLOOD_WORLD -> Color(0x2878344B) to Color(0x164E5D2B)
        }
        for (patch in snapshot.corruptionPatches) {
            val sc = toScreen(patch.x, patch.y)
            val reach = patch.radius * zoom * 1.18f
            if (sc.x < -reach || sc.x > size.width + reach || sc.y < -reach || sc.y > size.height + reach) continue
            val driftX = sin(snapshot.simTimeSec * 0.42f + patch.seed) * 14f * zoom
            val driftY = cos(snapshot.simTimeSec * 0.34f + patch.seed) * 10f * zoom
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(fogCore, fogMid, Color.Transparent),
                    center = Offset(sc.x + driftX, sc.y + driftY),
                    radius = patch.radius * zoom * 0.86f,
                ),
                radius = patch.radius * zoom * 0.86f,
                center = Offset(sc.x + driftX, sc.y + driftY),
            )
        }

        // 8. Tracers
        for (t in snapshot.tracers) {
            val s1 = toScreen(t.x1, t.y1)
            val s2 = toScreen(t.x2, t.y2)
            val alpha = (t.ttl / t.maxTtl).coerceIn(0f, 1f)
            drawLine(Color(t.colorHex).copy(alpha = alpha), s1, s2, strokeWidth = 2.8f)
        }

        // 9. Burst / order ping rings
        for (b in snapshot.bursts) {
            val sc = toScreen(b.x, b.y)
            val progress = 1f - (b.ttl / b.maxTtl).coerceIn(0f, 1f)
            drawCircle(
                color = Color(b.colorHex).copy(alpha = (1f - progress) * 0.9f),
                radius = (b.radius * (0.35f + progress * 0.8f)) * zoom,
                center = sc,
                style = Stroke(width = 2.6f),
            )
        }

        // 10. Build placement ghost preview (green valid / red invalid)
        if (buildGhost != null) {
            val sc = toScreen(buildGhost.worldX, buildGhost.worldY)
            val bmp = SpriteAtlas.get(buildGhost.buildingType.spriteId)
            val dw = (buildGhost.buildingType.spriteId.widthPx * zoom).roundToInt().coerceAtLeast(16)
            val dh = (buildGhost.buildingType.spriteId.heightPx * zoom).roundToInt().coerceAtLeast(16)
            val tint = if (buildGhost.valid) Color(0xFF6DD47E) else Color(0xFFE05246)
            val fp = buildGhost.buildingType.gridFootprint * zoom
            drawCircle(tint.copy(alpha = 0.22f), fp, sc)
            drawCircle(tint, fp, sc, style = Stroke(width = 2.5f))
            drawImage(
                image = bmp,
                dstOffset = IntOffset((sc.x - dw * 0.5f).roundToInt(), (sc.y - dh * 0.5f).roundToInt()),
                dstSize = IntSize(dw, dh),
                alpha = 0.72f,
                filterQuality = FilterQuality.None,
            )
        }

        // 10b. Bug 44: Orbital Salvo targeting reticle (distinct from Embark/Build modes)
        if (mode == InteractionMode.ORBITAL_SUPPORT) {
            val targetPt = orbitalPreviewWorld ?: (camera.x to camera.y)
            val sc = toScreen(targetPt.first, targetPt.second)
            val blastPx = snapshot.orbitalBlastRadius * zoom
            val pulseAlpha = 0.65f + pulse * 0.35f
            val reticleCol = Color(0xFF7BE8F8)
            val warnCol = Color(0xFFFFD54F)
            val dash = PathEffect.dashPathEffect(floatArrayOf(12f, 8f), 0f)
            drawCircle(reticleCol.copy(alpha = 0.14f), blastPx, sc)
            drawCircle(reticleCol.copy(alpha = pulseAlpha), blastPx, sc, style = Stroke(width = 3f, pathEffect = dash))
            drawCircle(warnCol.copy(alpha = pulseAlpha), blastPx * 0.38f, sc, style = Stroke(width = 2f))
            // Crosshair lines
            val ch = blastPx * 0.55f
            drawLine(warnCol, Offset(sc.x - ch, sc.y), Offset(sc.x - 12f, sc.y), strokeWidth = 2.2f)
            drawLine(warnCol, Offset(sc.x + 12f, sc.y), Offset(sc.x + ch, sc.y), strokeWidth = 2.2f)
            drawLine(warnCol, Offset(sc.x, sc.y - ch), Offset(sc.x, sc.y - 12f), strokeWidth = 2.2f)
            drawLine(warnCol, Offset(sc.x, sc.y + 12f), Offset(sc.x, sc.y + ch), strokeWidth = 2.2f)
            val label = textMeasurer.measure(
                text = "ORBITAL SALVO · ${snapshot.orbitalBlastRadius.toInt()}r [PH]",
                style = TextStyle(color = reticleCol, fontSize = 10.sp, fontWeight = FontWeight.Bold),
            )
            val lx = (sc.x - label.size.width * 0.5f).coerceIn(8f, (size.width - label.size.width - 8f).coerceAtLeast(8f))
            val ly = (sc.y - blastPx - label.size.height - 8f).coerceIn(8f, (size.height - label.size.height - 8f).coerceAtLeast(8f))
            drawRect(Color(0xDD0B1418), Offset(lx - 4f, ly - 2f), Size(label.size.width + 8f, label.size.height + 4f))
            drawText(label, topLeft = Offset(lx, ly))
        }

        // 11. Subtle atmospheric edge vignette (intensifies near corruption & higher Global Infestation Third!)
        val nestDist = ArenaMath.distance(camera.x, camera.y, snapshot.nestPos.first, snapshot.nestPos.second)
        val dreadRatio = if (snapshot.floodNests > 0) (1f - (nestDist / 1200f)).coerceIn(0f, 1f) else 0f
        val thirdBoost = snapshot.infestationThird.ordinal * 0.08f
        val vigColor = Color(
            red = 0.04f + dreadRatio * 0.05f + thirdBoost * 0.4f,
            green = 0.05f + dreadRatio * 0.09f + thirdBoost * 0.25f,
            blue = 0.04f + dreadRatio * 0.05f + thirdBoost * 0.35f,
            alpha = (0.26f + dreadRatio * 0.16f + thirdBoost).coerceAtMost(0.56f),
        )
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(Color.Transparent, vigColor),
                center = Offset(halfW, halfH),
                radius = size.maxDimension * 0.65f,
            ),
        )

        // 12. Box-select marquee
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

private fun DrawScope.drawEnvironmentalLandmarks(
    snapshot: SimSnapshot,
    toScreen: (Float, Float) -> Offset,
    zoom: Float,
    trees: List<TreeCluster>,
) {
    // Dirt road spine connecting HQ -> Colony -> Outpost
    val hq = toScreen(snapshot.hqPos.first, snapshot.hqPos.second)
    val col = toScreen(snapshot.colonyPos.first, snapshot.colonyPos.second)
    val out = toScreen(2480f, 780f)
    val dHqCol = ArenaMath.distance(snapshot.hqPos.first, snapshot.hqPos.second, snapshot.colonyPos.first, snapshot.colonyPos.second)
    if (dHqCol < 2200f) {
        drawLine(Color(0xFF423929), hq, col, strokeWidth = 42f * zoom, cap = StrokeCap.Round)
        drawLine(Color(0xFF544731), hq, col, strokeWidth = 24f * zoom, cap = StrokeCap.Round)
    }
    drawLine(Color(0xFF3E3528), col, out, strokeWidth = 30f * zoom, cap = StrokeCap.Round)
    drawLine(Color(0xFF4E4332), col, out, strokeWidth = 16f * zoom, cap = StrokeCap.Round)

    // Concrete apron under player HQ pocket
    val basePad = toScreen(snapshot.hqPos.first, snapshot.hqPos.second)
    drawRect(
        color = Color(0x553B4039),
        topLeft = Offset(basePad.x - 190f * zoom, basePad.y - 110f * zoom),
        size = Size(380f * zoom, 220f * zoom),
    )

    // Jungle-specific ponds, crop plots, and tree pockets (do NOT clone onto Ring / Frozen / Desert!)
    if (snapshot.activeBiome == LocationBiome.JUNGLE) {
        val pond1 = toScreen(1340f, 1360f)
        drawOval(Color(0xFF1F353A), Offset(pond1.x - 110f * zoom, pond1.y - 55f * zoom), Size(220f * zoom, 110f * zoom))
        drawOval(Color(0xFF284850), Offset(pond1.x - 84f * zoom, pond1.y - 38f * zoom), Size(168f * zoom, 76f * zoom))
        val pond2 = toScreen(1910f, 1390f)
        drawOval(Color(0xFF1C3034), Offset(pond2.x - 95f * zoom, pond2.y - 50f * zoom), Size(190f * zoom, 100f * zoom))
        drawOval(Color(0xFF254248), Offset(pond2.x - 68f * zoom, pond2.y - 34f * zoom), Size(136f * zoom, 68f * zoom))

        val farm = toScreen(1680f, 1420f)
        for (r in 0..3) {
            drawRect(Color(0xFF2E4226), Offset(farm.x - 75f * zoom, farm.y + (r * 14f - 28f) * zoom), Size(150f * zoom, 8f * zoom))
        }

        for (t in trees) {
            val sc = toScreen(t.x, t.y)
            val r = t.r * zoom
            if (sc.x < -r * 2f || sc.x > size.width + r * 2f || sc.y < -r * 2f || sc.y > size.height + r * 2f) continue
            drawCircle(Color(0x44000000), r * 1.05f, Offset(sc.x + 5f * zoom, sc.y + 6f * zoom))
            val colTree = when (t.shade) {
                0 -> Color(0xFF1C2919)
                1 -> Color(0xFF21311E)
                else -> Color(0xFF182415)
            }
            val hiTree = Color(0xFF2E4427)
            drawCircle(colTree, r, sc)
            drawCircle(hiTree, r * 0.62f, Offset(sc.x - r * 0.18f, sc.y - r * 0.2f))
        }
    } else if (snapshot.activeBiome == LocationBiome.RING) {
        // Metallic structure bays around Ring outpost so Ring reads unmistakably as an artificial megastructure
        val outpost = toScreen(1760f, 1430f)
        drawRect(
            color = Color(0x334FA8C8),
            topLeft = Offset(outpost.x - 160f * zoom, outpost.y - 140f * zoom),
            size = Size(320f * zoom, 280f * zoom),
            style = Stroke(width = 2.4f),
        )
    }
    if (out.x < -99999f) return
}

private fun DrawScope.drawCorruptionPatch(
    patch: CorruptionPatch,
    center: Offset,
    zoom: Float,
    pulse: Float,
    simTimeSec: Float,
) {
    val r = patch.radius * zoom
    // Deep bruised maroon/flesh biomass pool (high contrast under dark Flood silhouettes)
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                Color(0xC83A1A28).copy(alpha = patch.intensity),
                Color(0x9E2F1A18).copy(alpha = patch.intensity * 0.85f),
                Color(0x52211419).copy(alpha = patch.intensity * 0.50f),
                Color.Transparent,
            ),
            center = center,
            radius = r * 1.08f,
        ),
        radius = r * 1.08f,
        center = center,
    )

    // Restrained creeping tendrils with subtle veins (no noisy bright green web!)
    val rng = Random(patch.seed)
    val tendrilCount = 6 + (patch.intensity * 4).toInt()
    for (i in 0 until tendrilCount) {
        val baseAngle = (i.toFloat() / tendrilCount) * Math.PI.toFloat() * 2f + (rng.nextFloat() - 0.5f) * 0.42f
        val len = r * (0.62f + rng.nextFloat() * 0.44f)
        val midAngle = baseAngle + (rng.nextFloat() - 0.5f) * 0.50f
        val pMid = Offset(center.x + cos(midAngle) * len * 0.55f, center.y + sin(midAngle) * len * 0.55f)
        val pEnd = Offset(center.x + cos(baseAngle) * len, center.y + sin(baseAngle) * len)
        drawLine(Color(0x993E1C2B), center, pMid, strokeWidth = (6f * zoom * patch.intensity).coerceAtLeast(2.2f), cap = StrokeCap.Round)
        drawLine(Color(0x78542C44), pMid, pEnd, strokeWidth = (3.2f * zoom * patch.intensity).coerceAtLeast(1.4f), cap = StrokeCap.Round)
        drawLine(Color(0x3D6BA636), pMid, pEnd, strokeWidth = (0.9f * zoom).coerceAtLeast(0.6f), cap = StrokeCap.Round)
    }

    // Subtle organic spore pustules (muted glow so Flood silhouettes stay crisp)
    repeat(3) { idx ->
        val a = idx * 2.1f + patch.seed * 0.1f
        val d = r * (0.20f + (idx % 3) * 0.20f)
        val sx = center.x + cos(a).toFloat() * d
        val sy = center.y + sin(a).toFloat() * d
        val sacR = (6.5f + idx * 1.8f + pulse * 2.2f) * zoom * 0.85f
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0x667EC948), Color(0x28568C2E), Color.Transparent),
                center = Offset(sx, sy),
                radius = sacR * 1.45f,
            ),
            radius = sacR * 1.45f,
            center = Offset(sx, sy),
        )
        drawCircle(Color(0xCC6FAE3B), sacR * 0.36f, Offset(sx, sy))
    }
    if (simTimeSec < -1f) return
}

private fun DrawScope.drawEntityCorruptionAura(
    center: Offset,
    radiusPx: Float,
    entityId: Int,
    pulse: Float,
    ratio: Float,
) {
    val r = radiusPx * (1.45f + ratio * 0.35f)
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color(0x6652243B), Color(0x266BA636), Color.Transparent),
            center = center,
            radius = r,
        ),
        radius = r,
        center = center,
    )
    for (i in 0..2) {
        val a = i * 2.09f + entityId * 0.4f
        val ex = center.x + cos(a) * r * (0.68f + pulse * 0.08f)
        val ey = center.y + sin(a) * r * (0.68f + pulse * 0.08f)
        drawLine(Color(0x487BE83A), center, Offset(ex, ey), strokeWidth = 1.4f, cap = StrokeCap.Round)
    }
}

private fun DrawScope.drawEntity(
    e: SimEntity,
    rawCenter: Offset,
    zoom: Float,
    pulse: Float,
    simTimeSec: Float,
    staffCount: Int,
) {
    val isMobileVisual = e.kind == EntityKind.MARINE_SQUAD ||
        e.kind == EntityKind.UNSC_COMBAT_UNIT ||
        e.kind == EntityKind.CIVILIAN ||
        e.kind == EntityKind.PASSIVE_VEHICLE ||
        e.kind == EntityKind.FLOOD_INFECTION ||
        e.kind == EntityKind.FLOOD_COMBAT ||
        e.kind == EntityKind.FLOOD_CARRIER ||
        e.kind == EntityKind.FLOOD_PURE_FORM ||
        e.kind == EntityKind.FLOOD_JUGGERNAUT
    val displayBoost = if (isMobileVisual) PlaceholderTuning.BATTLEFIELD_MOBILE_DISPLAY_SCALE else 1f
    val spriteW = e.spriteId.widthPx * zoom * displayBoost
    val spriteH = e.spriteId.heightPx * zoom * displayBoost
    val scaled = if (e.kind == EntityKind.FLOOD_NEST) 1.12f + pulse else 1f
    val dw = (spriteW * scaled).roundToInt().coerceAtLeast(12)
    val dh = (spriteH * scaled).roundToInt().coerceAtLeast(12)

    // Rusted-Warfare style air layer elevation shadow & gentle hover bob
    val isAir = e.isAirUnit()
    val hoverBob = if (isAir) sin(simTimeSec * 4.2f + e.id * 1.3f) * 3.5f * zoom else 0f
    val center = if (isAir) Offset(rawCenter.x, rawCenter.y - 6f * zoom + hoverBob) else rawCenter

    val teamColor = when (e.faction) {
        Faction.UNSC -> Color(0xFFB4CC82)
        Faction.PASSIVE -> Color(0xFF5FA8D3)
        Faction.FLOOD -> Color(0xFF7BE83A)
    }

    if (isAir) {
        drawCircle(
            color = Color(0x4D000000),
            radius = (e.radius * 0.85f) * zoom,
            center = Offset(rawCenter.x + 12f * zoom, rawCenter.y + 14f * zoom),
        )
    }

    if (e.selected) {
        drawCircle(Color(0x36B4CC82), (e.radius + 7f) * zoom, center)
        drawCircle(Color(0xFFE6F4A8), (e.radius + 7f) * zoom, center, style = Stroke(width = 2.4f))
    } else {
        drawCircle(teamColor.copy(alpha = 0.28f), (e.radius + 2f) * zoom, center, style = Stroke(width = 1.2f))
    }

    val bitmap = when {
        e.isInfestedConversion -> SpriteAtlas.getInfested(e.spriteId, stage = 3)
        e.infestationProgress > 0.65f -> SpriteAtlas.getInfested(e.spriteId, stage = 2)
        e.infestationProgress > 0.2f -> SpriteAtlas.getInfested(e.spriteId, stage = 1)
        else -> SpriteAtlas.get(e.spriteId)
    }

    val shouldRotate = (e.kind != EntityKind.PASSIVE_BUILDING &&
        e.kind != EntityKind.FLOOD_NEST &&
        (e.kind != EntityKind.UNSC_BUILDING || e.buildingType == BuildingType.TURRET))
    if (shouldRotate) {
        rotate(degrees = e.angleDeg, pivot = center) {
            drawImage(
                image = bitmap,
                dstOffset = IntOffset((center.x - dw * 0.5f).roundToInt(), (center.y - dh * 0.5f).roundToInt()),
                dstSize = IntSize(dw, dh),
                filterQuality = FilterQuality.None,
            )
            if (e.muzzleFlashTimer > 0f) {
                drawCircle(Color(0xFFFFEE99), 4.5f * zoom, Offset(center.x, center.y - dh * 0.5f))
            }
        }
    } else {
        drawImage(
            image = bitmap,
            dstOffset = IntOffset((center.x - dw * 0.5f).roundToInt(), (center.y - dh * 0.5f).roundToInt()),
            dstSize = IntSize(dw, dh),
            filterQuality = FilterQuality.None,
        )
    }

    if (e.hitFlashTimer > 0f) {
        drawCircle(Color(0x99FFFFFF), e.radius * zoom * 0.78f, center)
    }

    val barW = (e.radius * 2f * zoom).coerceIn(24f, 76f)
    val barH = 4.2f
    val barX = center.x - barW * 0.5f
    val barY = center.y - max(spriteW, spriteH) * 0.5f - 9f
    if (e.selected || e.hp < e.maxHp || e.kind == EntityKind.FLOOD_NEST || e.isCombatPlayerUnit) {
        val ratio = (e.hp / e.maxHp).coerceIn(0f, 1f)
        drawRect(Color(0xCC0D110E), Offset(barX - 1f, barY - 1f), Size(barW + 2f, barH + 2f))
        drawRect(teamColor, Offset(barX, barY), Size(barW * ratio, barH))
        // Crisp team marker pip left of health bar (Copy Block 3)
        drawCircle(teamColor, radius = 2.8f, center = Offset(barX - 5f, barY + barH * 0.5f))
        drawCircle(Color(0xFF0E120F), radius = 2.8f, center = Offset(barX - 5f, barY + barH * 0.5f), style = Stroke(width = 0.8f))
    }

    // Active production queue progress bar directly on factory buildings
    if (e.isProducer && e.productionQueue.isNotEmpty()) {
        val prodY = center.y + max(spriteW, spriteH) * 0.5f + 3f
        val ratio = e.productionQueue.first().progressRatio
        drawRect(Color(0xCC0D110E), Offset(barX - 1f, prodY - 1f), Size(barW + 2f, 5f))
        drawRect(Color(0xFFF2B63D), Offset(barX, prodY), Size(barW * ratio, 3.2f))
    }

    // Civilian staffing pips on Mine/Reactor/Factories
    val maxStaff = e.buildingType?.maxStaff ?: 0
    if (e.kind == EntityKind.UNSC_BUILDING && maxStaff > 0) {
        for (i in 0 until maxStaff) {
            val px = center.x - ((maxStaff - 1) * 5f) + i * 10f
            val py = center.y + max(spriteW, spriteH) * 0.5f - 6f
            drawCircle(
                color = if (i < staffCount) Color(0xFF6DD47E) else Color(0xAA404842),
                radius = 3.2f,
                center = Offset(px, py),
            )
            drawCircle(Color(0xFF0E120F), 3.2f, Offset(px, py), style = Stroke(width = 0.8f))
        }
    }

    // Claim progress bar (blue)
    if (e.claimProgress > 0.01f && e.faction == Faction.PASSIVE) {
        drawRect(Color(0xCC0D110E), Offset(barX - 1f, barY - 7f), Size(barW + 2f, 4f))
        drawRect(Color(0xFF5FA8D3), Offset(barX, barY - 6f), Size(barW * e.claimProgress, 2.5f))
    }

    // Infestation growth bar (toxic green)
    if (e.infestationProgress > 0.01f && !e.isInfestedConversion) {
        drawRect(Color(0xCC0D110E), Offset(barX - 1f, barY + barH + 2f), Size(barW + 2f, 4f))
        drawRect(Color(0xFF7BE83A), Offset(barX, barY + barH + 3f), Size(barW * e.infestationProgress, 2.5f))
    }
}

const val MINIMAP_SIZE_DP = 148

/**
 * Pure helper for Bug 17 tests: computes clamped camera viewport box on the minimap.
 */
fun computeMinimapViewportSize(mapSizePx: Float, zoom: Float): Float {
    val safeZoom = zoom.coerceAtLeast(0.5f)
    return (mapSizePx * (0.28f / safeZoom)).coerceIn(18f, mapSizePx * 0.65f)
}

/**
 * Metallic-framed interactive Box Arena tactical minimap (Bug 17):
 * larger 148.dp display, crisp shaped markers (HQ/UNSC square, Colony blue diamond,
 * Flood Nest ringed beacon), dynamic zoom-scaled viewport box, legend strip, tap-to-jump.
 */
@Composable
fun TacticalMinimap(
    snapshot: SimSnapshot,
    camera: CameraState,
    onJumpToWorld: (Float, Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .width(MINIMAP_SIZE_DP.dp)
            .background(Color(0xEE101410), MaterialTheme.shapes.small)
            .border(1.5.dp, Color(0xFF4A5648), MaterialTheme.shapes.small)
            .padding(3.dp)
            .semantics { contentDescription = "Tactical Box Arena minimap. Tap anywhere to jump camera. Square is HQ, diamond is Colony, ringed beacon is Hunger Nest." },
    ) {
        Box(
            modifier = Modifier
                .size(MINIMAP_SIZE_DP.dp - 6.dp)
                .border(1.dp, Color(0x888AA066)),
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(snapshot.worldWidth, snapshot.worldHeight) {
                        detectTapGestures { pos ->
                            val wx = (pos.x / size.width).coerceIn(0f, 1f) * snapshot.worldWidth
                            val wy = (pos.y / size.height).coerceIn(0f, 1f) * snapshot.worldHeight
                            onJumpToWorld(wx, wy)
                        }
                    },
            ) {
                drawRect(Color(0xFF1A2218))
                val sx = size.width / snapshot.worldWidth
                val sy = size.height / snapshot.worldHeight

                // Subtle corridor lines connecting HQ -> Colony -> Nest so base separation reads clearly
                drawLine(
                    Color(0x666E5E44),
                    Offset(snapshot.hqPos.first * sx, snapshot.hqPos.second * sy),
                    Offset(snapshot.colonyPos.first * sx, snapshot.colonyPos.second * sy),
                    strokeWidth = 2.4f,
                )
                if (snapshot.floodNests > 0) {
                    drawLine(
                        Color(0x444A603C),
                        Offset(snapshot.colonyPos.first * sx, snapshot.colonyPos.second * sy),
                        Offset(snapshot.nestPos.first * sx, snapshot.nestPos.second * sy),
                        strokeWidth = 1.8f,
                    )
                }

                // Horror Flood corruption glow blotches on minimap
                for (p in snapshot.corruptionPatches) {
                    drawCircle(
                        color = Color(0x557BE83A),
                        radius = (p.radius * sx).coerceAtLeast(5f),
                        center = Offset(p.x * sx, p.y * sy),
                    )
                }

                // Draw units first, then prominent shaped structure markers on top
                for (e in snapshot.entities) {
                    if (!e.alive) continue
                    val px = e.x * sx
                    val py = e.y * sy
                    if (e.kind == EntityKind.FLOOD_NEST || e.kind == EntityKind.UNSC_BUILDING || e.kind == EntityKind.PASSIVE_BUILDING) continue
                    val col = when (e.faction) {
                        Faction.UNSC -> if (e.selected) Color(0xFFFFFFFF) else Color(0xFFC5DE8E)
                        Faction.PASSIVE -> Color(0xFF69B7E5)
                        Faction.FLOOD -> Color(0xFF8CFF40)
                    }
                    val r = if (e.kind == EntityKind.UNSC_COMBAT_UNIT || e.kind == EntityKind.PASSIVE_VEHICLE) 3.6f else 2.5f
                    drawCircle(col, r, Offset(px, py))
                }

                // Shaped building & landmark markers (clear separation & instant reading)
                for (e in snapshot.entities) {
                    if (!e.alive) continue
                    val px = e.x * sx
                    val py = e.y * sy
                    when (e.kind) {
                        EntityKind.UNSC_BUILDING -> {
                            val half = if (e.buildingType == BuildingType.HQ) 5.5f else 3.8f
                            drawRect(Color(0xFF101410), Offset(px - half - 1f, py - half - 1f), Size((half + 1f) * 2f, (half + 1f) * 2f))
                            drawRect(Color(0xFFB4CC82), Offset(px - half, py - half), Size(half * 2f, half * 2f))
                        }
                        EntityKind.PASSIVE_BUILDING -> {
                            val half = 3.8f
                            val d = Path().apply {
                                moveTo(px, py - half - 1.2f)
                                lineTo(px + half + 1.2f, py)
                                lineTo(px, py + half + 1.2f)
                                lineTo(px - half - 1.2f, py)
                                close()
                            }
                            drawPath(d, Color(0xFF5FA8D3))
                            drawPath(d, Color(0xFFD6F0FF), style = Stroke(width = 1f))
                        }
                        EntityKind.FLOOD_NEST -> {
                            drawCircle(Color(0x558CFF40), 11f, Offset(px, py))
                            drawCircle(Color(0xFF8CFF40), 6.2f, Offset(px, py))
                            drawCircle(Color(0xFF1C2C14), 2.5f, Offset(px, py))
                            drawCircle(Color(0xFFE05246), 7.8f, Offset(px, py), style = Stroke(width = 1.6f))
                        }
                        else -> Unit
                    }
                }

                // Visible Box Arena inner border on minimap (NO planet wrap)
                drawRect(
                    color = Color(0xCC8AA066),
                    topLeft = Offset(0.5f, 0.5f),
                    size = Size(size.width - 1f, size.height - 1f),
                    style = Stroke(width = 1.8f),
                )
                val rectW = computeMinimapViewportSize(size.width, camera.zoom)
                val rectH = (rectW * 0.62f).coerceIn(14f, size.height * 0.65f)
                val cx = (ArenaMath.clampAxis(camera.x, snapshot.worldWidth, 0f) * sx)
                    .coerceIn(rectW * 0.5f, (size.width - rectW * 0.5f).coerceAtLeast(rectW * 0.5f))
                val cy = (ArenaMath.clampAxis(camera.y, snapshot.worldHeight, 0f) * sy)
                    .coerceIn(rectH * 0.5f, (size.height - rectH * 0.5f).coerceAtLeast(rectH * 0.5f))
                drawRect(
                    color = Color(0xEEFFFFFF),
                    topLeft = Offset(cx - rectW * 0.5f, cy - rectH * 0.5f),
                    size = Size(rectW, rectH),
                    style = Stroke(width = 1.8f),
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 2.dp, start = 2.dp, end = 2.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("■ HQ", style = MaterialTheme.typography.labelSmall, color = Color(0xFFB4CC82), maxLines = 1)
            Text("◆ COL", style = MaterialTheme.typography.labelSmall, color = Color(0xFF5FA8D3), maxLines = 1)
            Text("◉ NEST", style = MaterialTheme.typography.labelSmall, color = Color(0xFF8CFF40), maxLines = 1)
        }
    }
}
