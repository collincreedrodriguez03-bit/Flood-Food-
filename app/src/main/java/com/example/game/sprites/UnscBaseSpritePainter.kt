package com.example.game.sprites

import com.example.game.sprites.SpritePalettes as P

/**
 * Crisp top-down pixel sprites for the 9 buildable UNSC base structures [SLICE 2A].
 * Distinct military olive/steel/amber language vs. civilian tan/blue passive structures.
 */
object UnscBaseSpritePainter {
    fun draw(id: UnitSpriteId, c: PixelCanvas) {
        when (id) {
            UnitSpriteId.BASE_HQ -> drawHq(c)
            UnitSpriteId.BASE_HABITAT -> drawHabitat(c)
            UnitSpriteId.BASE_MINE -> drawMine(c)
            UnitSpriteId.BASE_REACTOR -> drawReactor(c)
            UnitSpriteId.BASE_BARRACKS -> drawBarracks(c)
            UnitSpriteId.BASE_VEHICLE_FACTORY -> drawVehicleFactory(c)
            UnitSpriteId.BASE_AIRPAD -> drawAirpad(c)
            UnitSpriteId.BASE_TURRET -> drawTurret(c)
            UnitSpriteId.BASE_WALL -> drawWall(c)
            else -> Unit
        }
        c.addOutline(P.OUTLINE)
    }

    // 80x80: Command HQ with armored octagonal deck, radar dish, blue command visor, beacon
    private fun drawHq(c: PixelCanvas) {
        c.polygon(
            listOf(
                18 to 4, 62 to 4, 76 to 18, 76 to 62,
                62 to 76, 18 to 76, 4 to 62, 4 to 18,
            ),
            P.UNSC_GRAY_DARK,
        )
        c.rect(12, 12, 56, 56, P.UNSC_OLIVE_DARK)
        c.rect(16, 16, 48, 48, P.UNSC_OLIVE)
        // Corner reinforced bastions
        c.rectSym(8, 8, 12, 12, P.UNSC_GRAY)
        c.rectSym(8, 60, 12, 12, P.UNSC_GRAY)
        // Upper command bridge
        c.rect(22, 18, 36, 18, P.UNSC_GRAY_LIGHT)
        c.rect(26, 22, 28, 6, P.UNSC_VISOR_BLUE)
        c.rect(28, 23, 24, 2, P.UNSC_ENGINE_HOT)
        // Comm radar dish
        c.circle(26f, 48f, 8f, P.UNSC_WHITE)
        c.circle(26f, 48f, 4f, P.UNSC_GRAY_DARK)
        c.line(26, 48, 31, 43, P.UNSC_WARN_AMBER, 2)
        // Exit rally bay ramp
        c.rect(40, 44, 22, 28, P.UNSC_BLACK_DARK)
        c.rect(42, 46, 18, 24, P.UNSC_GRAY_DARK)
        c.rect(44, 64, 14, 3, P.UNSC_WARN_AMBER)
        c.rect(44, 56, 14, 3, P.UNSC_WARN_AMBER)
        // White UNSC roof chevron
        c.rect(28, 62, 8, 3, P.UNSC_WHITE)
        c.rect(26, 59, 4, 3, P.UNSC_WHITE)
    }

    // 64x64: UNSC modular armored Habitat barracks pods
    private fun drawHabitat(c: PixelCanvas) {
        c.rect(4, 6, 56, 52, P.UNSC_GRAY_DARK)
        c.rect(8, 10, 22, 44, P.UNSC_OLIVE)
        c.rect(34, 10, 22, 44, P.UNSC_OLIVE)
        c.rect(10, 12, 18, 14, P.UNSC_GRAY_LIGHT)
        c.rect(36, 12, 18, 14, P.UNSC_GRAY_LIGHT)
        // Connecting breezeway
        c.rect(28, 24, 8, 16, P.UNSC_WHITE)
        // Warm crew viewport lights
        c.rect(12, 32, 6, 4, P.UNSC_WARN_AMBER)
        c.rect(12, 42, 6, 4, P.UNSC_WARN_AMBER)
        c.rect(46, 32, 6, 4, P.UNSC_WARN_AMBER)
        c.rect(46, 42, 6, 4, P.UNSC_WARN_AMBER)
        c.rect(18, 49, 28, 5, P.UNSC_BLACK_DARK)
    }

    // 64x64: Armored Supply Mine / Extractor drill rig + ore conveyor hopper
    private fun drawMine(c: PixelCanvas) {
        c.rect(4, 6, 56, 52, P.UNSC_GRAY_DARK)
        c.rect(8, 10, 48, 44, P.UNSC_OLIVE_DARK)
        // Deep pit extractor rotary bore
        c.circle(26f, 32f, 16f, P.UNSC_BLACK_DARK)
        c.circle(26f, 32f, 12f, P.UNSC_GRAY)
        c.line(16, 22, 36, 42, P.UNSC_WARN_AMBER, 3)
        c.line(36, 22, 16, 42, P.UNSC_WARN_AMBER, 3)
        c.circle(26f, 32f, 5f, P.UNSC_GRAY_LIGHT)
        // Ore hopper conveyor belt on right
        c.rect(44, 14, 12, 36, P.UNSC_GRAY)
        c.rect(46, 16, 8, 32, P.UNSC_WARN_AMBER)
        c.rect(46, 20, 8, 6, P.CIV_TAN)
        c.rect(46, 32, 8, 6, P.CIV_TAN_LIGHT)
    }

    // 64x64: Fusion Power Reactor with glowing blue core rings & heat sinks
    private fun drawReactor(c: PixelCanvas) {
        c.rect(6, 6, 52, 52, P.UNSC_GRAY_DARK)
        // 4 diagonal cooling fins
        c.rectSym(8, 8, 12, 12, P.UNSC_GRAY_LIGHT)
        c.rectSym(8, 44, 12, 12, P.UNSC_GRAY_LIGHT)
        c.rect(12, 12, 40, 40, P.UNSC_OLIVE_DARK)
        // Glowing central fusion core
        c.circle(32f, 32f, 16f, P.UNSC_BLACK_DARK)
        c.ring(32f, 32f, 14f, 10f, P.UNSC_GRAY)
        c.circle(32f, 32f, 9f, P.UNSC_ENGINE)
        c.circle(32f, 32f, 5f, P.UNSC_ENGINE_HOT)
        // Busbar power conduits
        c.rect(30, 4, 4, 12, P.UNSC_ENGINE)
        c.rect(30, 48, 4, 12, P.UNSC_ENGINE)
        c.rect(4, 30, 12, 4, P.UNSC_ENGINE)
        c.rect(48, 30, 12, 4, P.UNSC_ENGINE)
    }

    // 64x64: Infantry Barracks with roof skylights, muster pad, olive ribbed bunker
    private fun drawBarracks(c: PixelCanvas) {
        c.rect(4, 6, 56, 52, P.UNSC_GRAY_DARK)
        c.rect(6, 8, 52, 34, P.UNSC_OLIVE)
        for (x in 10..50 step 8) {
            c.rect(x, 10, 5, 30, P.UNSC_OLIVE_LIGHT)
        }
        // Tactical helmet/chevron roof insignia
        c.rect(24, 16, 16, 12, P.UNSC_GRAY_DARK)
        c.rect(27, 19, 10, 4, P.UNSC_WHITE)
        // Wide muster staging courtyard + green entry door
        c.rect(8, 42, 48, 16, P.UNSC_BLACK_DARK)
        c.rect(20, 44, 24, 12, P.UNSC_GRAY)
        c.rect(24, 42, 16, 4, P.UNSC_ENGINE)
        c.rectSym(10, 46, 6, 4, P.UNSC_WARN_AMBER)
    }

    // 64x64: Vehicle Factory with wide double roll-up bay & crane rail
    private fun drawVehicleFactory(c: PixelCanvas) {
        c.rect(2, 4, 60, 56, P.UNSC_GRAY_DARK)
        c.rect(6, 8, 52, 32, P.UNSC_GRAY)
        // Heavy yellow-black gantry crane beams across roof
        c.rect(8, 12, 48, 6, P.UNSC_WARN_AMBER)
        c.rect(8, 28, 48, 6, P.UNSC_WARN_AMBER)
        c.rect(20, 10, 6, 28, P.UNSC_OLIVE_LIGHT)
        c.rect(38, 10, 6, 28, P.UNSC_OLIVE_LIGHT)
        // Huge vehicle exit apron + tread guide stripes
        c.rect(10, 40, 44, 18, P.UNSC_BLACK_DARK)
        c.rect(14, 42, 36, 16, P.UNSC_GRAY_DARK)
        c.rect(18, 44, 4, 14, P.UNSC_WARN_AMBER)
        c.rect(42, 44, 4, 14, P.UNSC_WARN_AMBER)
        c.rect(28, 44, 8, 14, P.UNSC_OLIVE_DARK)
    }

    // 64x64: Airpad landing helipad with bold 'H', corner beacons, control booth
    private fun drawAirpad(c: PixelCanvas) {
        c.rect(2, 2, 60, 60, P.UNSC_GRAY_DARK)
        c.rect(6, 6, 52, 52, P.UNSC_GRAY)
        c.circle(32f, 34f, 22f, P.UNSC_BLACK_DARK)
        c.ring(32f, 34f, 21f, 18f, P.UNSC_WARN_AMBER)
        // Bold landing H
        c.rect(22, 22, 4, 24, P.UNSC_WHITE)
        c.rect(38, 22, 4, 24, P.UNSC_WHITE)
        c.rect(22, 32, 20, 4, P.UNSC_WHITE)
        // Corner pad beacons
        c.rectSym(5, 5, 5, 5, P.UNSC_ENGINE)
        c.rectSym(5, 54, 5, 5, P.UNSC_WARN_AMBER)
        // Top mini flight control tower
        c.rect(22, 4, 20, 8, P.UNSC_OLIVE)
        c.rect(26, 6, 12, 3, P.UNSC_VISOR_BLUE)
    }

    // 32x32: Rotary automated twin-barrel Defense Turret pointing UP
    private fun drawTurret(c: PixelCanvas) {
        // Sandbag/armored octagon base
        c.circle(16f, 16f, 13f, P.UNSC_GRAY_DARK)
        c.circle(16f, 16f, 10f, P.UNSC_OLIVE_DARK)
        c.rectSym(4, 13, 4, 6, P.UNSC_GRAY)
        c.rectSym(13, 4, 6, 4, P.UNSC_GRAY)
        // Turret head
        c.circle(16f, 17f, 7f, P.UNSC_OLIVE_LIGHT)
        c.rect(12, 13, 8, 8, P.UNSC_OLIVE)
        // Twin long gun barrels pointing UP
        c.rectSym(12, 2, 3, 14, P.UNSC_GRAY_LIGHT)
        c.rectSym(12, 1, 3, 3, P.UNSC_BLACK_DARK)
        // Targeting optic
        c.rect(15, 14, 2, 3, P.UNSC_ENGINE_HOT)
    }

    // 32x32: Heavy interlocking armored UNSC Barricade Wall
    private fun drawWall(c: PixelCanvas) {
        c.rect(1, 2, 30, 28, P.UNSC_GRAY_DARK)
        c.rect(3, 4, 26, 24, P.UNSC_GRAY)
        c.rect(5, 6, 22, 18, P.UNSC_OLIVE)
        // Reinforced horizontal ribs & yellow hazard trim
        c.rect(3, 13, 26, 4, P.UNSC_GRAY_LIGHT)
        c.rect(6, 22, 6, 3, P.UNSC_WARN_AMBER)
        c.rect(20, 22, 6, 3, P.UNSC_WARN_AMBER)
        c.rectSym(1, 10, 3, 10, P.UNSC_GRAY_LIGHT) // interlock lugs
    }
}
