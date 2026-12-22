package com.example.game.render

import com.example.game.sim.WrapMath
import kotlin.math.min

/**
 * Pure Kotlin viewport projection math shared by BattlefieldCanvas, SpaceMapCanvas,
 * and Build 1.0.7 aspect-ratio unit tests.
 *
 * Guarantees edge-to-edge full-display coverage with zero letterboxing or narrow strips
 * across landscape phone aspect ratios (16:9, 19.5:9, 20:9, 21:9).
 */
data class SpaceViewport(
    val canvasWidth: Float,
    val canvasHeight: Float,
    val worldWidth: Float,
    val worldHeight: Float,
    val padX: Float,
    val padY: Float,
    val scaleX: Float,
    val scaleY: Float,
    val uniformScale: Float,
) {
    fun toScreenX(worldX: Float): Float = padX + worldX * scaleX
    fun toScreenY(worldY: Float): Float = padY + worldY * scaleY
    fun deltaScreenX(fromWorldX: Float, toWorldX: Float): Float =
        WrapMath.delta(fromWorldX, toWorldX, worldWidth) * scaleX
    fun deltaScreenY(fromWorldY: Float, toWorldY: Float): Float =
        WrapMath.delta(fromWorldY, toWorldY, worldHeight) * scaleY
}

data class PlanetViewport(
    val canvasWidth: Float,
    val canvasHeight: Float,
    val cameraX: Float,
    val cameraY: Float,
    val zoom: Float,
) {
    val halfW: Float get() = canvasWidth * 0.5f
    val halfH: Float get() = canvasHeight * 0.5f
    val viewLeft: Float get() = cameraX - halfW / zoom
    val viewTop: Float get() = cameraY - halfH / zoom
    val viewRight: Float get() = cameraX + halfW / zoom
    val viewBottom: Float get() = cameraY + halfH / zoom
    val visibleWorldWidth: Float get() = canvasWidth / zoom
    val visibleWorldHeight: Float get() = canvasHeight / zoom
    val aspectRatio: Float get() = if (canvasHeight > 0f) canvasWidth / canvasHeight else 0f

    fun screenToWorldX(screenX: Float): Float = cameraX + (screenX - halfW) / zoom
    fun screenToWorldY(screenY: Float): Float = cameraY + (screenY - halfH) / zoom
}

object ViewportMath {
    /**
     * Computes a full-bleed landscape Space viewport that spans the entire display width
     * and height while keeping planet circles and ship sprites aspect-correct via [SpaceViewport.uniformScale].
     */
    fun computeSpaceViewport(
        canvasWidth: Float,
        canvasHeight: Float,
        worldWidth: Float,
        worldHeight: Float,
    ): SpaceViewport {
        val safeW = canvasWidth.coerceAtLeast(1f)
        val safeH = canvasHeight.coerceAtLeast(1f)
        val safeWorldW = worldWidth.coerceAtLeast(1f)
        val safeWorldH = worldHeight.coerceAtLeast(1f)
        // Small breathing margin only so planets/rings never clip off display edges;
        // backdrop starfield/nebula still fills 100% of [0..canvasWidth, 0..canvasHeight].
        val padX = (safeW * 0.03f).coerceIn(12f, 64f)
        val padY = (safeH * 0.08f).coerceIn(24f, 96f)
        val usableW = (safeW - padX * 2f).coerceAtLeast(1f)
        val usableH = (safeH - padY * 2f).coerceAtLeast(1f)
        val scaleX = usableW / safeWorldW
        val scaleY = usableH / safeWorldH
        return SpaceViewport(
            canvasWidth = safeW,
            canvasHeight = safeH,
            worldWidth = safeWorldW,
            worldHeight = safeWorldH,
            padX = padX,
            padY = padY,
            scaleX = scaleX,
            scaleY = scaleY,
            uniformScale = min(scaleX, scaleY),
        )
    }

    fun computePlanetViewport(
        canvasWidth: Float,
        canvasHeight: Float,
        cameraX: Float,
        cameraY: Float,
        zoom: Float,
    ): PlanetViewport = PlanetViewport(
        canvasWidth = canvasWidth.coerceAtLeast(1f),
        canvasHeight = canvasHeight.coerceAtLeast(1f),
        cameraX = cameraX,
        cameraY = cameraY,
        zoom = zoom.coerceAtLeast(0.1f),
    )
}
