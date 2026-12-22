package com.example.game.sprites

import com.example.game.sprites.SpritePalettes as P

object PassiveSpritePainter {
    fun draw(id: UnitSpriteId, c: PixelCanvas) {
        when (id) {
            UnitSpriteId.CIV_WORKER -> drawWorker(c, P.CIV_BLUE, P.CIV_TAN_LIGHT, P.CIV_TAN, tool = true)
            UnitSpriteId.CIV_MEDIC -> drawWorker(c, P.CIV_WHITE, P.CIV_WHITE_SHADE, P.CIV_WHITE, redCross = true)
            UnitSpriteId.CIV_ENGINEER -> drawWorker(c, P.CIV_ORANGE, P.CIV_TAN, P.CIV_ORANGE_DARK, tool = true)
            UnitSpriteId.CIV_MILITIA -> drawWorker(c, P.CIV_TAN, P.CIV_BLUE_DARK, P.CIV_BLUE, carbine = true)
            UnitSpriteId.CIV_SCIENTIST -> drawWorker(c, P.CIV_WHITE, P.CIV_BLUE_LIGHT, P.CIV_WHITE_SHADE, datapad = true)
            UnitSpriteId.CIV_SUPPLY_TRUCK -> drawSupplyTruck(c)
            UnitSpriteId.CIV_COLONY_HAULER -> drawColonyHauler(c)
            UnitSpriteId.CIV_AMBULANCE -> drawAmbulance(c)
            UnitSpriteId.CIV_ENG_VEHICLE -> drawEngVehicle(c)
            UnitSpriteId.CIV_MEDEVAC_PELICAN -> drawMedevacPelican(c)
            UnitSpriteId.CIV_VTOL -> drawCivVtol(c)
            UnitSpriteId.CIV_ALBATROSS -> drawAlbatross(c)
            UnitSpriteId.CIV_CARGO_LIFTER -> drawCargoLifter(c)
            UnitSpriteId.CIV_COLONY_TRANSPORT -> drawColonyTransport(c)
            UnitSpriteId.CIV_FREIGHTER -> drawFreighter(c)
            UnitSpriteId.CIV_MINING_HAULER -> drawMiningHauler(c)
            UnitSpriteId.CIV_MEDICAL_SHIP -> drawMedicalShip(c)
            UnitSpriteId.CIV_FUEL_TANKER -> drawFuelTanker(c)
            UnitSpriteId.CIV_SURVEY_SHIP -> drawSurveyShip(c)
            UnitSpriteId.BLDG_HOME -> drawHome(c)
            UnitSpriteId.BLDG_FARM -> drawFarm(c)
            UnitSpriteId.BLDG_WAREHOUSE -> drawWarehouse(c)
            UnitSpriteId.BLDG_DEPOT -> drawDepot(c)
            UnitSpriteId.BLDG_CLINIC -> drawClinic(c)
            UnitSpriteId.BLDG_HANGAR -> drawHangar(c)
            UnitSpriteId.BLDG_DOCK -> drawDock(c)
            UnitSpriteId.BLDG_POWER_PLANT -> drawPowerPlant(c)
            else -> Unit
        }
        c.addOutline(P.OUTLINE_SOFT)
    }

    // ---------- WORKERS (5) 16x16 ----------
    private fun drawWorker(
        c: PixelCanvas,
        body: Int,
        head: Int,
        trim: Int,
        tool: Boolean = false,
        redCross: Boolean = false,
        carbine: Boolean = false,
        datapad: Boolean = false,
    ) {
        c.rect(4, 6, 8, 6, body)
        c.rect(4, 10, 8, 2, trim)
        c.circle(8f, 6.5f, 3f, head)
        c.rect(6, 5, 4, 1, P.OUTLINE) // face/visor facing up
        if (tool) c.rect(12, 3, 2, 6, P.UNSC_GRAY_LIGHT)
        if (carbine) c.rect(11, 2, 2, 7, P.UNSC_BLACK)
        if (datapad) c.rect(11, 5, 3, 4, P.CIV_GLASS)
        if (redCross) {
            c.rect(7, 8, 2, 4, P.CIV_RED)
            c.rect(6, 9, 4, 2, P.CIV_RED)
        }
    }

    // ---------- PASSIVE GROUND (4) 32x48 ----------
    private fun drawSupplyTruck(c: PixelCanvas) {
        c.rectSym(4, 9, 4, 9, P.UNSC_TRACK)
        c.rectSym(4, 28, 4, 12, P.UNSC_TRACK)
        // Blue cab
        c.rect(8, 6, 16, 12, P.CIV_BLUE)
        c.rect(10, 8, 12, 4, P.CIV_GLASS)
        // Tan ribbed cargo bed
        c.rect(7, 19, 18, 23, P.CIV_TAN)
        for (y in 21..39 step 4) {
            c.rect(8, y, 16, 2, P.CIV_TAN_LIGHT)
        }
        c.rect(8, 19, 16, 1, P.CIV_TAN_DARK)
    }

    private fun drawColonyHauler(c: PixelCanvas) {
        c.rectSym(2, 10, 5, 10, P.UNSC_TRACK)
        c.rectSym(2, 26, 5, 16, P.UNSC_TRACK)
        // Blunt industrial front tractor
        c.rect(6, 5, 20, 11, P.CIV_BLUE_DARK)
        c.rect(8, 7, 16, 4, P.CIV_GLASS)
        // Heavy flatbed with dual containers
        c.rect(6, 17, 20, 26, P.CIV_CONCRETE_DARK)
        c.rect(8, 19, 7, 22, P.CIV_TAN)
        c.rect(17, 19, 7, 22, P.CIV_BLUE)
        c.rect(9, 21, 5, 18, P.CIV_TAN_LIGHT)
        c.rect(18, 21, 5, 18, P.CIV_BLUE_LIGHT)
    }

    private fun drawAmbulance(c: PixelCanvas) {
        c.rectSym(4, 9, 4, 9, P.UNSC_TRACK)
        c.rectSym(4, 30, 4, 10, P.UNSC_TRACK)
        c.rect(7, 6, 18, 36, P.CIV_WHITE)
        c.rect(8, 8, 16, 4, P.CIV_GLASS)
        // Blue side trim stripe
        c.rectSym(7, 14, 2, 26, P.CIV_BLUE)
        // Crisp red cross roof
        c.rect(14, 21, 4, 12, P.CIV_RED)
        c.rect(10, 25, 12, 4, P.CIV_RED)
        // Emergency bar
        c.rect(10, 13, 5, 2, P.CIV_RED)
        c.rect(17, 13, 5, 2, P.CIV_BLUE_LIGHT)
    }

    private fun drawEngVehicle(c: PixelCanvas) {
        // Front dozer blade
        c.rect(5, 4, 22, 4, P.CIV_ORANGE)
        c.rect(6, 5, 20, 2, P.UNSC_WARN_AMBER)
        c.rectSym(4, 12, 5, 28, P.UNSC_TRACK)
        c.rect(8, 11, 16, 29, P.CIV_TAN)
        c.rect(10, 13, 12, 10, P.CIV_ORANGE_DARK)
        c.rect(11, 15, 10, 4, P.CIV_GLASS)
        // Rear crane arm
        c.rect(13, 25, 6, 14, P.CIV_ORANGE)
        c.rect(14, 22, 4, 14, P.UNSC_WARN_AMBER)
    }

    // ---------- PASSIVE AIR (4) 40x56 ----------
    private fun drawMedevacPelican(c: PixelCanvas) {
        c.polygon(listOf(12 to 36, 3 to 44, 3 to 50, 16 to 48), P.CIV_BLUE)
        c.polygon(listOf(27 to 36, 36 to 44, 36 to 50, 23 to 48), P.CIV_BLUE)
        c.rectSym(4, 16, 8, 22, P.CIV_WHITE_SHADE)
        c.rectSym(5, 19, 6, 15, P.CIV_WHITE)
        c.rectSym(6, 36, 4, 4, P.UNSC_ENGINE)
        c.rectSym(11, 20, 4, 10, P.CIV_BLUE_DARK)
        c.polygon(listOf(16 to 4, 23 to 4, 27 to 14, 27 to 49, 12 to 49, 12 to 14), P.CIV_WHITE)
        c.rect(17, 8, 6, 4, P.CIV_GLASS)
        // Medical cross on fuselage
        c.rect(18, 22, 4, 12, P.CIV_RED)
        c.rect(14, 26, 12, 4, P.CIV_RED)
    }

    private fun drawCivVtol(c: PixelCanvas) {
        c.rect(7, 21, 26, 6, P.CIV_TAN_DARK)
        c.circle(8.5f, 24f, 6.5f, P.CIV_BLUE)
        c.circle(31.5f, 24f, 6.5f, P.CIV_BLUE)
        c.circle(8.5f, 24f, 4f, P.CIV_WHITE_SHADE)
        c.circle(31.5f, 24f, 4f, P.CIV_WHITE_SHADE)
        c.polygon(listOf(16 to 9, 23 to 9, 25 to 26, 22 to 48, 17 to 48, 14 to 26), P.CIV_TAN)
        c.rect(16, 12, 8, 8, P.CIV_GLASS)
        c.rect(18, 28, 4, 14, P.CIV_BLUE_LIGHT)
    }

    private fun drawAlbatross(c: PixelCanvas) {
        // Wide bulky 4-pod civilian heavy dropship
        c.rectSym(2, 16, 7, 11, P.CIV_TAN_DARK)
        c.rectSym(2, 33, 7, 12, P.CIV_TAN_DARK)
        c.polygon(listOf(12 to 8, 27 to 8, 33 to 18, 33 to 44, 27 to 50, 12 to 50, 6 to 44, 6 to 18), P.CIV_TAN)
        c.rect(11, 12, 18, 32, P.CIV_BLUE)
        c.rect(13, 14, 14, 28, P.CIV_TAN_LIGHT)
        c.rect(15, 10, 10, 5, P.CIV_GLASS)
        c.rect(13, 44, 14, 5, P.UNSC_GRAY_DARK)
    }

    private fun drawCargoLifter(c: PixelCanvas) {
        // Open quad-lift crane airframe with slung crate
        c.line(8, 10, 31, 46, P.CIV_ORANGE, 3)
        c.line(31, 10, 8, 46, P.CIV_ORANGE, 3)
        c.circle(8f, 10f, 5f, P.UNSC_GRAY_DARK)
        c.circle(31f, 10f, 5f, P.UNSC_GRAY_DARK)
        c.circle(8f, 46f, 5f, P.UNSC_GRAY_DARK)
        c.circle(31f, 46f, 5f, P.UNSC_GRAY_DARK)
        // Slung tan cargo container
        c.rect(12, 16, 16, 24, P.CIV_TAN)
        c.rect(14, 18, 12, 20, P.CIV_TAN_LIGHT)
        c.strokeRect(12, 16, 16, 24, P.CIV_BLUE_DARK)
    }

    // ---------- PASSIVE SPACE (6) ----------
    // 80x160 segmented cylinder habitat pods
    private fun drawColonyTransport(c: PixelCanvas) {
        c.rect(34, 12, 12, 134, P.CIV_CONCRETE)
        c.rectSym(14, 28, 18, 28, P.CIV_WHITE)
        c.rectSym(14, 62, 18, 28, P.CIV_BLUE_LIGHT)
        c.rectSym(14, 96, 18, 28, P.CIV_TAN_LIGHT)
        c.rectSym(18, 32, 10, 20, P.CIV_BLUE)
        c.rectSym(18, 66, 10, 20, P.CIV_WHITE)
        c.rectSym(18, 100, 10, 20, P.CIV_TAN)
        c.rect(30, 6, 20, 18, P.CIV_BLUE_DARK)
        c.rect(34, 9, 12, 5, P.CIV_GLASS)
        c.rectSym(24, 144, 10, 8, P.UNSC_ENGINE)
    }

    // 80x160 central spine lined with colorful container bays
    private fun drawFreighter(c: PixelCanvas) {
        c.rect(32, 8, 16, 140, P.CIV_CONCRETE_DARK)
        val colors = listOf(P.CIV_TAN, P.CIV_BLUE, P.CIV_ORANGE, P.CIV_WHITE, P.CIV_TAN_LIGHT, P.CIV_BLUE_LIGHT)
        for (i in 0 until 6) {
            val y = 26 + i * 18
            c.rectSym(12, y, 18, 14, colors[i])
            c.rectSym(14, y + 2, 14, 10, colors[(i + 2) % colors.size])
        }
        c.rect(28, 128, 24, 22, P.CIV_BLUE_DARK)
        c.rect(33, 131, 14, 5, P.CIV_GLASS)
        c.rectSym(22, 148, 10, 7, P.UNSC_ENGINE)
    }

    // 48x96 ore hopper bays, industrial rig
    private fun drawMiningHauler(c: PixelCanvas) {
        c.rect(14, 8, 20, 16, P.CIV_ORANGE)
        c.rect(16, 10, 16, 4, P.CIV_GLASS)
        c.rect(12, 24, 24, 56, P.CIV_CONCRETE_DARK)
        c.rectSym(6, 28, 8, 22, P.CIV_RUST)
        c.rectSym(6, 54, 8, 22, P.CIV_TAN_DARK)
        c.rect(16, 28, 16, 48, P.CIV_TAN)
        c.rect(16, 80, 16, 10, P.CIV_BLUE_DARK)
        c.rectSym(16, 88, 6, 4, P.UNSC_ENGINE)
    }

    // 80x160 white rounded cross-wing hospital ship
    private fun drawMedicalShip(c: PixelCanvas) {
        c.ellipse(40f, 80f, 22f, 68f, P.CIV_WHITE_SHADE)
        c.ellipse(40f, 80f, 18f, 62f, P.CIV_WHITE)
        c.rect(10, 62, 60, 36, P.CIV_WHITE)
        c.strokeRect(10, 62, 60, 36, P.CIV_BLUE)
        c.rect(34, 46, 12, 68, P.CIV_RED)
        c.rect(16, 74, 48, 12, P.CIV_RED)
        c.rect(32, 20, 16, 8, P.CIV_GLASS)
        c.rectSym(26, 144, 8, 7, P.UNSC_ENGINE)
    }

    // 48x96 6 spherical tank pods in frame
    private fun drawFuelTanker(c: PixelCanvas) {
        c.rect(18, 8, 12, 78, P.CIV_CONCRETE)
        for (i in 0 until 3) {
            val cy = 28f + i * 21f
            c.circle(13f, cy, 8.5f, P.CIV_TAN)
            c.circle(13f, cy - 2f, 4f, P.CIV_TAN_LIGHT)
            c.circle(35f, cy, 8.5f, P.CIV_BLUE)
            c.circle(35f, cy - 2f, 4f, P.CIV_BLUE_LIGHT)
        }
        c.rect(16, 6, 16, 10, P.CIV_ORANGE)
        c.rectSym(17, 86, 5, 5, P.UNSC_ENGINE)
    }

    // 48x96 forked sensor dish array bow, blue/white science hull
    private fun drawSurveyShip(c: PixelCanvas) {
        c.lineSym(19, 26, 10, 8, P.CIV_BLUE, 3)
        c.circle(10f, 9f, 5f, P.CIV_WHITE)
        c.circle(38f, 9f, 5f, P.CIV_WHITE)
        c.polygon(listOf(18 to 22, 29 to 22, 34 to 42, 34 to 78, 28 to 88, 19 to 88, 13 to 78, 13 to 42), P.CIV_WHITE)
        c.rect(17, 30, 14, 44, P.CIV_BLUE_LIGHT)
        c.circle(24f, 50f, 7f, P.CIV_GLASS)
        c.rect(20, 78, 8, 10, P.CIV_BLUE_DARK)
    }

    // ---------- PASSIVE BUILDINGS (8) 64x64 ----------
    private fun drawHome(c: PixelCanvas) {
        c.rect(6, 6, 52, 52, P.CIV_CONCRETE)
        // Twin modular hab domes + walkway
        c.rect(10, 10, 22, 26, P.CIV_TAN)
        c.rect(12, 12, 18, 12, P.CIV_TAN_LIGHT)
        c.rect(34, 16, 20, 24, P.CIV_BLUE)
        c.rect(36, 18, 16, 10, P.CIV_BLUE_LIGHT)
        c.rect(12, 40, 28, 14, P.CIV_WHITE)
        // Lit windows
        c.rect(14, 29, 4, 4, P.CIV_GLASS)
        c.rect(22, 29, 4, 4, P.CIV_GLASS)
        c.rect(38, 32, 4, 4, P.CIV_GLASS)
        c.rect(46, 32, 4, 4, P.CIV_GLASS)
        c.rect(22, 49, 8, 5, P.CIV_TAN_DARK)
    }

    private fun drawFarm(c: PixelCanvas) {
        c.rect(4, 6, 56, 52, P.CIV_CONCRETE_DARK)
        // Hydroponic crop rows
        for (row in 0 until 4) {
            val y = 10 + row * 12
            c.rect(8, y, 48, 9, P.CIV_CROP_DARK)
            c.rect(10, y + 1, 44, 6, P.CIV_CROP)
            c.rect(10, y + 2, 44, 2, P.CIV_CROP_LIGHT)
        }
        // Glass greenhouse ribs
        c.rect(20, 8, 2, 48, P.CIV_GLASS)
        c.rect(42, 8, 2, 48, P.CIV_GLASS)
        c.strokeRect(6, 8, 52, 48, P.CIV_WHITE)
    }

    private fun drawWarehouse(c: PixelCanvas) {
        c.rect(5, 8, 54, 48, P.CIV_CONCRETE)
        c.rect(8, 10, 48, 38, P.CIV_TAN_DARK)
        for (x in 10..50 step 6) {
            c.rect(x, 12, 4, 34, P.CIV_TAN)
            c.rect(x + 1, 12, 2, 34, P.CIV_TAN_LIGHT)
        }
        // Loading bay doors & blue trim
        c.rect(8, 10, 48, 4, P.CIV_BLUE)
        c.rect(14, 48, 14, 8, P.UNSC_GRAY_DARK)
        c.rect(36, 48, 14, 8, P.UNSC_GRAY_DARK)
    }

    private fun drawDepot(c: PixelCanvas) {
        c.rect(4, 4, 56, 56, P.CIV_CONCRETE_LIGHT)
        c.strokeRect(4, 4, 56, 56, P.CIV_CONCRETE_DARK)
        // Stacked crates and fuel drums
        c.rect(8, 10, 18, 14, P.CIV_TAN)
        c.rect(10, 12, 14, 10, P.CIV_TAN_LIGHT)
        c.rect(30, 10, 14, 14, P.CIV_BLUE)
        c.rect(30, 26, 14, 12, P.CIV_ORANGE)
        c.circle(16f, 38f, 6f, P.CIV_BLUE_DARK)
        c.circle(26f, 44f, 6f, P.CIV_RUST)
        // Central apron stripes
        c.rect(46, 10, 10, 44, P.CIV_CONCRETE_DARK)
        for (y in 14..48 step 8) c.rect(48, y, 6, 3, P.UNSC_WARN_AMBER)
    }

    private fun drawClinic(c: PixelCanvas) {
        c.rect(18, 6, 28, 52, P.CIV_WHITE)
        c.rect(6, 18, 52, 28, P.CIV_WHITE)
        c.strokeRect(18, 6, 28, 52, P.CIV_BLUE)
        c.strokeRect(6, 18, 52, 28, P.CIV_BLUE)
        c.rect(26, 16, 12, 32, P.CIV_RED)
        c.rect(16, 26, 32, 12, P.CIV_RED)
        c.rect(22, 52, 20, 6, P.CIV_GLASS)
    }

    private fun drawHangar(c: PixelCanvas) {
        c.rect(6, 6, 52, 52, P.CIV_CONCRETE_DARK)
        // Curved ribbed hangar roof
        c.rect(8, 8, 48, 36, P.CIV_BLUE_DARK)
        c.rect(10, 10, 44, 32, P.CIV_BLUE)
        for (y in 12..38 step 5) {
            c.rect(10, y, 44, 2, P.CIV_BLUE_LIGHT)
        }
        // Wide dark open landing apron
        c.rect(14, 42, 36, 16, P.UNSC_BLACK_DARK)
        c.rect(16, 46, 32, 2, P.UNSC_WARN_AMBER)
    }

    private fun drawDock(c: PixelCanvas) {
        c.rect(4, 4, 56, 56, P.CIV_CONCRETE)
        c.rect(14, 14, 36, 36, P.CIV_CONCRETE_DARK)
        // Landing H-pad stripes
        c.rect(22, 20, 4, 24, P.UNSC_WARN_AMBER)
        c.rect(38, 20, 4, 24, P.UNSC_WARN_AMBER)
        c.rect(22, 30, 20, 4, P.UNSC_WARN_AMBER)
        // Corner guide beacons & crane arm
        c.rectSym(6, 6, 6, 6, P.CIV_ORANGE)
        c.rectSym(6, 52, 6, 6, P.CIV_BLUE)
        c.rect(48, 12, 10, 26, P.CIV_ORANGE)
    }

    private fun drawPowerPlant(c: PixelCanvas) {
        c.rect(6, 6, 52, 52, P.CIV_CONCRETE_DARK)
        c.rect(10, 10, 44, 44, P.CIV_CONCRETE)
        // Dual cooling turbine stacks
        c.circle(21f, 22f, 11f, P.CIV_WHITE_SHADE)
        c.circle(21f, 22f, 7f, P.UNSC_BLACK_DARK)
        c.circle(43f, 22f, 11f, P.CIV_WHITE_SHADE)
        c.circle(43f, 22f, 7f, P.UNSC_BLACK_DARK)
        // Glowing cyan-blue capacitor coils
        for (i in 0 until 3) {
            c.rect(12 + i * 15, 39, 10, 12, P.CIV_BLUE_DARK)
            c.rect(14 + i * 15, 41, 6, 8, P.CIV_COIL)
        }
    }
}
