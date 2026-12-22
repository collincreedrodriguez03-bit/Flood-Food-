package com.example.game.render

import com.example.game.sim.WrapMath
import kotlin.math.min

/**
 * Pure Kotlin viewport projection math shared by BattlefieldCanvas (BOX ARENA),
 * SpaceMapCanvas (WRAPPED torus), and Build 1.0.7 / 1.0.8 unit tests.
 */
data class SpaceViewport(
    val canvasWidth: Float,
    val canvasHeight: Float,
    val worldWidth: Float,
    val worldHeight: Float,
    val cameraX: Float,
    val cameraY: Float,
    val padX: Float,
    val padY: Float,
    val scaleX: Float,
    val scaleY: Float,
    val uniformScale: Float,
) {
    /** Wrapped projection from Space world coordinates to screen pixels. */
    fun toScreenX(worldX: Float): Float =
        canvasWidth * 0.5f + WrapMath.delta(cameraX, worldX, worldWidth) * scaleX

    fun toScreenY(worldY: Float): Float =
        canvasHeight * 0.5f + WrapMath.delta(cameraY, worldY, worldHeight) * scaleY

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
     * Computes a full-bleed landscape Space viewport with WRAPPED camera support
     * (centered on [cameraX], [cameraY], defaulting to world center).
     */
    fun computeSpaceViewport(
        canvasWidth: Float,
        canvasHeight: Float,
        worldWidth: Float,
        worldHeight: Float,
        cameraX: Float = worldWidth * 0.5f,
        cameraY: Float = worldHeight * 0.5f,
    ): SpaceViewport {
        val safeW = canvasWidth.coerceAtLeast(1f)
        val safeH = canvasHeight.coerceAtLeast(1f)
        val safeWorldW = worldWidth.coerceAtLeast(1f)
        val safeWorldH = worldHeight.coerceAtLeast(1f)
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
            cameraX = WrapMath.wrap(cameraX, safeWorldW),
            cameraY = WrapMath.wrap(cameraY, safeWorldH),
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
