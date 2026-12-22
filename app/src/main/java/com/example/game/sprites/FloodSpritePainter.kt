package com.example.game.sprites

import com.example.game.sprites.SpritePalettes as P
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

object FloodSpritePainter {
    fun draw(id: UnitSpriteId, c: PixelCanvas) {
        when (id) {
            UnitSpriteId.FLOOD_INFECTION -> drawInfection(c)
            UnitSpriteId.FLOOD_COMBAT -> drawCombat(c)
            UnitSpriteId.FLOOD_CARRIER -> drawCarrier(c)
            UnitSpriteId.FLOOD_PURE_STALKER -> drawPureStalker(c)
            UnitSpriteId.FLOOD_PURE_TANK -> drawPureTank(c)
            UnitSpriteId.FLOOD_PURE_RANGED -> drawPureRanged(c)
            UnitSpriteId.FLOOD_JUGGERNAUT -> drawJuggernaut(c)
            UnitSpriteId.FLOOD_NEST -> drawNest(c)
            else -> Unit
        }
        c.addOutline(P.OUTLINE)
    }

    // 16x16: small round spore body, tentacles, glowing toxic center
    private fun drawInfection(c: PixelCanvas) {
        // Radiating tentacles
        c.line(8, 8, 2, 3, P.FLOOD_BROWN)
        c.line(8, 8, 13, 3, P.FLOOD_BROWN)
        c.line(8, 8, 1, 9, P.FLOOD_BROWN)
        c.line(8, 8, 14, 9, P.FLOOD_BROWN)
        c.line(8, 8, 4, 14, P.FLOOD_BROWN)
        c.line(8, 8, 12, 14, P.FLOOD_BROWN)
        // Round spore sac
        c.circle(8f, 8f, 4.2f, P.FLOOD_FLESH_DARK)
        c.circle(8f, 7.6f, 3.2f, P.FLOOD_FLESH)
        // Glowing toxic-green center
        c.circle(8f, 7.5f, 1.8f, P.FLOOD_TOXIC)
        c.set(8, 7, P.FLOOD_TOXIC_BRIGHT)
    }

    // 32x32: twisted humanoid host, elongated whip-claw arm reaching UP, biomass chest
    private fun drawCombat(c: PixelCanvas) {
        // Elongated mutated right whip-claw arm
        c.line(21, 14, 26, 5, P.FLOOD_FLESH_DARK, 3)
        c.line(26, 5, 23, 2, P.FLOOD_BONE, 2)
        c.line(26, 5, 28, 3, P.FLOOD_BONE, 1)
        // Twisted hunched left arm
        c.line(10, 15, 6, 10, P.FLOOD_BROWN, 3)
        // Legs trailing slightly behind
        c.rect(10, 21, 5, 8, P.FLOOD_BROWN)
        c.rect(17, 22, 5, 7, P.FLOOD_BROWN)
        // Twisted humanoid torso with split biomass chest
        c.ellipse(16f, 16f, 7.5f, 6.5f, P.FLOOD_FLESH_DARK)
        c.ellipse(15.5f, 15f, 5.5f, 4.8f, P.FLOOD_FLESH)
        // Ruptured glowing chest & small hanging host head
        c.circle(16f, 14f, 3.2f, P.FLOOD_TOXIC_DARK)
        c.circle(16f, 13.5f, 2f, P.FLOOD_TOXIC)
        c.set(16, 13, P.FLOOD_TOXIC_BRIGHT)
        // Skewed skull/head off-center
        c.circle(11f, 11f, 2.8f, P.FLOOD_BONE)
    }

    // 32x32: swollen bloated torso sac, tiny legs, bursting glowing spores
    private fun drawCarrier(c: PixelCanvas) {
        // Tiny splayed legs peeking under huge sac
        c.lineSym(10, 24, 6, 29, P.FLOOD_BROWN, 2)
        c.lineSym(9, 10, 5, 6, P.FLOOD_BROWN, 2)
        // Huge bloated pale spore sac
        c.ellipse(16f, 16f, 10.5f, 11.5f, P.FLOOD_FLESH_DARK)
        c.ellipse(16f, 15.5f, 8.8f, 9.8f, P.FLOOD_FLESH_LIGHT)
        // Bursting glowing toxic-green blisters across sac
        c.circle(12f, 12f, 3.2f, P.FLOOD_TOXIC)
        c.circle(20f, 14f, 2.8f, P.FLOOD_TOXIC)
        c.circle(15f, 21f, 3.0f, P.FLOOD_TOXIC_DARK)
        c.circle(12f, 11.5f, 1.4f, P.FLOOD_TOXIC_BRIGHT)
        c.circle(20f, 13.5f, 1.2f, P.FLOOD_TOXIC_BRIGHT)
        c.circle(15f, 21f, 1.2f, P.FLOOD_TOXIC_BRIGHT)
    }

    // 32x32: quadruped spiky form
    private fun drawPureStalker(c: PixelCanvas) {
        // 4 splayed arachnid-like legs
        c.lineSym(12, 13, 4, 6, P.FLOOD_BROWN, 2)
        c.lineSym(12, 19, 3, 25, P.FLOOD_BROWN, 2)
        // Spiky tail
        c.line(16, 22, 16, 30, P.FLOOD_DARK, 2)
        // Lean serrated chassis
        c.polygon(listOf(16 to 4, 21 to 12, 19 to 23, 13 to 23, 11 to 12), P.FLOOD_FLESH_DARK)
        c.polygon(listOf(16 to 6, 19 to 13, 17 to 21, 15 to 21, 13 to 13), P.FLOOD_FLESH)
        // Spine spikes & toxic eyes
        c.setSym(12, 15, P.FLOOD_BONE)
        c.setSym(13, 19, P.FLOOD_BONE)
        c.setSym(14, 9, P.FLOOD_TOXIC_BRIGHT)
    }

    // 40x48: huge hulking biomass brute
    private fun drawPureTank(c: PixelCanvas) {
        // Massive armored brute arms/shoulders
        c.ellipse(9f, 17f, 7f, 11f, P.FLOOD_BROWN)
        c.ellipse(31f, 17f, 7f, 11f, P.FLOOD_BROWN)
        c.ellipse(20f, 22f, 13f, 16f, P.FLOOD_DARK)
        c.ellipse(20f, 21f, 11f, 14f, P.FLOOD_FLESH_DARK)
        c.ellipse(20f, 18f, 8.5f, 10f, P.FLOOD_FLESH)
        // Bone armor plates & spine ridge
        c.rect(14, 8, 12, 6, P.FLOOD_BONE)
        c.rect(18, 12, 4, 22, P.FLOOD_BONE)
        // Glowing toxic veins
        c.circle(14f, 18f, 2.5f, P.FLOOD_TOXIC)
        c.circle(26f, 18f, 2.5f, P.FLOOD_TOXIC)
        c.circle(20f, 27f, 3f, P.FLOOD_TOXIC_BRIGHT)
        // Heavy fists reaching up
        c.circle(7f, 8f, 4.5f, P.FLOOD_FLESH_DARK)
        c.circle(33f, 8f, 4.5f, P.FLOOD_FLESH_DARK)
    }

    // 32x40: rooted/anchored form with spine-firing maw pointing up
    private fun drawPureRanged(c: PixelCanvas) {
        // Rooted tripod anchor base
        c.line(16, 26, 4, 36, P.FLOOD_BROWN, 3)
        c.line(16, 26, 28, 36, P.FLOOD_BROWN, 3)
        c.line(16, 26, 16, 38, P.FLOOD_DARK, 3)
        c.ellipse(16f, 26f, 10f, 8f, P.FLOOD_DARK)
        c.ellipse(16f, 25f, 8f, 6f, P.FLOOD_FLESH_DARK)
        // Long protruding spine-firing neck pointing UP
        c.polygon(listOf(12 to 8, 20 to 8, 22 to 24, 10 to 24), P.FLOOD_FLESH)
        c.circle(16f, 9f, 5f, P.FLOOD_TOXIC_DARK)
        c.circle(16f, 8f, 3f, P.FLOOD_TOXIC_BRIGHT)
        // Bone quill projectiles primed
        c.line(16, 2, 16, 8, P.FLOOD_BONE, 2)
        c.lineSym(11, 5, 13, 12, P.FLOOD_BONE, 1)
    }

    // 64x64: massive merged command monstrosity
    private fun drawJuggernaut(c: PixelCanvas) {
        // Radiating heavy fleshy whip tentacles
        val angles = listOf(-140, -105, -75, -40, 15, 55, 125, 165)
        for (a in angles) {
            val rad = Math.toRadians(a.toDouble())
            val ex = (32 + cos(rad) * 28).toInt()
            val ey = (32 + sin(rad) * 28).toInt()
            c.line(32, 32, ex, ey, P.FLOOD_BROWN, 4)
            c.line(32, 32, (32 + cos(rad) * 22).toInt(), (32 + sin(rad) * 22).toInt(), P.FLOOD_FLESH_DARK, 3)
        }
        // Colossal merged central biomass body
        c.ellipse(32f, 32f, 18f, 20f, P.FLOOD_DARK)
        c.ellipse(32f, 31f, 15f, 17f, P.FLOOD_FLESH_DARK)
        c.ellipse(32f, 29f, 11f, 13f, P.FLOOD_FLESH)
        // Bone crown plates
        c.polygon(listOf(22 to 13, 32 to 8, 42 to 13, 38 to 20, 26 to 20), P.FLOOD_BONE)
        // Multiple glowing command eyes / spore cores
        c.circle(26f, 25f, 3.2f, P.FLOOD_TOXIC_BRIGHT)
        c.circle(38f, 25f, 3.2f, P.FLOOD_TOXIC_BRIGHT)
        c.circle(32f, 36f, 5.2f, P.FLOOD_TOXIC_DARK)
        c.circle(32f, 36f, 3.4f, P.FLOOD_TOXIC)
        c.circle(32f, 35.5f, 1.5f, P.FLOOD_TOXIC_BRIGHT)
    }

    // 96x96: pulsing flesh mound hive, tendrils, glowing spore vents
    private fun drawNest(c: PixelCanvas) {
        val rng = Random(4207)
        // Creeping outer biomass tendrils across ground
        for (i in 0 until 14) {
            val baseAngle = i * (Math.PI * 2.0 / 14.0)
            var px = 48f
            var py = 48f
            var ang = baseAngle
            repeat(18) {
                ang += (rng.nextFloat() - 0.5f) * 0.45f
                val nx = px + cos(ang).toFloat() * 2.3f
                val ny = py + sin(ang).toFloat() * 2.3f
                val thick = if (it < 7) 5 else if (it < 13) 3 else 2
                c.line(px.toInt(), py.toInt(), nx.toInt(), ny.toInt(), P.FLOOD_BROWN, thick)
                px = nx
                py = ny
            }
        }
        // Main pulsing multi-lobe hive mound
        c.circle(48f, 48f, 34f, P.FLOOD_DARK)
        c.circle(48f, 47f, 29f, P.FLOOD_BROWN)
        c.circle(40f, 42f, 16f, P.FLOOD_FLESH_DARK)
        c.circle(57f, 44f, 15f, P.FLOOD_FLESH_DARK)
        c.circle(48f, 56f, 16f, P.FLOOD_FLESH_DARK)
        c.circle(48f, 47f, 20f, P.FLOOD_FLESH)
        c.circle(48f, 45f, 13f, P.FLOOD_FLESH_LIGHT)
        // Glowing cratered spore vents
        val vents = listOf(
            Triple(48f, 46f, 7.5f),
            Triple(34f, 40f, 4.5f),
            Triple(60f, 42f, 4.0f),
            Triple(42f, 60f, 4.2f),
            Triple(56f, 59f, 3.6f),
        )
        for ((vx, vy, vr) in vents) {
            c.circle(vx, vy, vr + 1.8f, P.FLOOD_DARK)
            c.circle(vx, vy, vr, P.FLOOD_TOXIC_DARK)
            c.circle(vx, vy, vr * 0.68f, P.FLOOD_TOXIC)
            c.circle(vx - 0.5f, vy - 0.5f, vr * 0.3f, P.FLOOD_TOXIC_BRIGHT)
        }
    }
}
