package com.example.game.sprites

import com.example.game.sprites.SpritePalettes as P

object UnscSpritePainter {
    fun draw(id: UnitSpriteId, c: PixelCanvas) {
        when (id) {
            UnitSpriteId.PHOENIX -> drawPhoenix(c)
            UnitSpriteId.PARIS -> drawParis(c)
            UnitSpriteId.HALBERD -> drawHalberd(c)
            UnitSpriteId.MARATHON -> drawMarathon(c)
            UnitSpriteId.EPOCH -> drawEpoch(c)
            UnitSpriteId.SAHARA -> drawSahara(c)
            UnitSpriteId.PELICAN -> drawPelican(c)
            UnitSpriteId.HORNET -> drawHornet(c)
            UnitSpriteId.FALCON -> drawFalcon(c)
            UnitSpriteId.VULTURE -> drawVulture(c)
            UnitSpriteId.WARTHOG -> drawWarthog(c)
            UnitSpriteId.SCORPION -> drawScorpion(c)
            UnitSpriteId.WOLVERINE -> drawWolverine(c)
            UnitSpriteId.COBRA -> drawCobra(c)
            UnitSpriteId.MARINE_SQUAD -> drawMarineSquad(c)
            UnitSpriteId.HELLBRINGER_SQUAD -> drawHellbringerSquad(c)
            UnitSpriteId.ODST_SQUAD -> drawOdstSquad(c)
            UnitSpriteId.SPARTAN_II -> drawSpartanII(c)
            UnitSpriteId.CYCLOPS -> drawCyclops(c)
            else -> Unit
        }
        c.addOutline(P.OUTLINE)
    }

    // ---------- SPACE (6) ----------
    // 80x160: Long colony/support carrier with bulky twin side pods
    private fun drawPhoenix(c: PixelCanvas) {
        // Rear engine block
        c.rect(22, 134, 36, 20, P.UNSC_GRAY_DARK)
        c.rectSym(25, 150, 8, 6, P.UNSC_ENGINE)
        c.rectSym(27, 152, 4, 3, P.UNSC_ENGINE_HOT)
        // Twin protruding side colony pods (signature silhouette)
        c.rectSym(4, 54, 18, 66, P.UNSC_GRAY)
        c.rectSym(6, 56, 14, 62, P.UNSC_OLIVE)
        c.rectSym(8, 60, 10, 14, P.UNSC_GRAY_LIGHT)
        c.rectSym(8, 78, 10, 14, P.UNSC_GRAY_LIGHT)
        c.rectSym(8, 96, 10, 16, P.UNSC_WHITE)
        // Connecting pylons
        c.rectSym(20, 62, 6, 10, P.UNSC_GRAY_DARK)
        c.rectSym(20, 102, 6, 10, P.UNSC_GRAY_DARK)
        // Long central spine hull
        c.polygon(listOf(32 to 6, 47 to 6, 54 to 24, 54 to 136, 25 to 136, 25 to 24), P.UNSC_GRAY)
        c.polygon(listOf(34 to 10, 45 to 10, 50 to 26, 50 to 132, 29 to 132, 29 to 26), P.UNSC_WHITE)
        c.rect(34, 24, 12, 106, P.UNSC_GRAY_LIGHT)
        // Bow docking jaws
        c.rectSym(30, 8, 6, 16, P.UNSC_OLIVE_DARK)
        c.rect(37, 10, 6, 18, P.UNSC_GRAY_DARK)
        // Bridge & landing stripes
        c.rect(36, 46, 8, 18, P.UNSC_OLIVE_DARK)
        c.rect(38, 48, 4, 4, P.UNSC_VISOR_BLUE)
        c.rect(39, 72, 2, 46, P.UNSC_WARN_AMBER)
        c.rectSym(32, 64, 3, 52, P.UNSC_OLIVE)
    }

    // 48x96: Long narrow frigate, iconic forked bow, wide engine block rear
    private fun drawParis(c: PixelCanvas) {
        // Wide rear engine block
        c.rect(12, 72, 24, 16, P.UNSC_GRAY_DARK)
        c.rectSym(14, 86, 6, 5, P.UNSC_ENGINE)
        c.rect(21, 86, 6, 5, P.UNSC_ENGINE)
        c.rectSym(15, 88, 4, 2, P.UNSC_ENGINE_HOT)
        // Side radiator wings
        c.polygon(listOf(10 to 56, 4 to 68, 4 to 80, 13 to 82, 13 to 56), P.UNSC_GRAY_DARK)
        c.polygon(listOf(38 to 56, 44 to 68, 44 to 80, 35 to 82, 35 to 56), P.UNSC_GRAY_DARK)
        // Forked upper/lower twin-prong bow (instant silhouette!)
        c.rectSym(15, 4, 6, 36, P.UNSC_GRAY_LIGHT)
        c.rectSym(16, 6, 4, 32, P.UNSC_WHITE)
        c.rect(21, 14, 6, 20, P.TRANSPARENT) // Deep fork gap
        // Mid hull MAC rail spine
        c.rect(13, 36, 22, 38, P.UNSC_GRAY)
        c.rect(16, 38, 16, 34, P.UNSC_OLIVE)
        c.rect(20, 34, 8, 42, P.UNSC_GRAY_LIGHT)
        c.rect(22, 30, 4, 38, P.UNSC_GRAY_DARK)
        // Dorsal bridge
        c.rect(19, 52, 10, 8, P.UNSC_WHITE)
        c.rect(21, 53, 6, 2, P.UNSC_VISOR_BLUE)
        // Bow markings
        c.rectSym(16, 18, 4, 2, P.UNSC_OLIVE_DARK)
    }

    // 48x96: Sleek angular destroyer, sharp pointed wedge bow
    private fun drawHalberd(c: PixelCanvas) {
        // Sleek swept main diamond hull
        c.polygon(
            listOf(
                23 to 4, 24 to 4,
                34 to 34, 42 to 54, 42 to 68, 34 to 82, 30 to 88,
                17 to 88, 13 to 82, 5 to 68, 5 to 54, 13 to 34,
            ),
            P.UNSC_GRAY_DARK,
        )
        c.polygon(
            listOf(
                23 to 8, 24 to 8,
                32 to 35, 38 to 55, 38 to 66, 31 to 80,
                16 to 80, 9 to 66, 9 to 55, 15 to 35,
            ),
            P.UNSC_GRAY,
        )
        // Central angular armored dorsal ridge
        c.polygon(listOf(23 to 12, 24 to 12, 29 to 44, 29 to 78, 18 to 78, 18 to 44), P.UNSC_OLIVE)
        c.rect(22, 16, 4, 58, P.UNSC_GRAY_LIGHT)
        // Recessed winglet stripes
        c.lineSym(16, 40, 8, 62, P.UNSC_WHITE, 2)
        // Bridge slit
        c.rect(20, 48, 8, 5, P.UNSC_GRAY_DARK)
        c.rect(21, 49, 6, 2, P.UNSC_VISOR_BLUE)
        // Twin angled rear thrusters
        c.rectSym(16, 86, 5, 6, P.UNSC_ENGINE)
        c.rectSym(17, 88, 3, 3, P.UNSC_ENGINE_HOT)
        c.rect(22, 86, 4, 5, P.UNSC_ENGINE)
    }

    // 80x160: Bulky armored heavy cruiser, layered hull shoulders
    private fun drawMarathon(c: PixelCanvas) {
        // Rear wide thruster bay
        c.rect(16, 132, 48, 20, P.UNSC_GRAY_DARK)
        c.rectSym(20, 149, 10, 6, P.UNSC_ENGINE)
        c.rect(35, 149, 10, 6, P.UNSC_ENGINE)
        c.rectSym(22, 151, 6, 3, P.UNSC_ENGINE_HOT)
        // Bulky layered outer shoulders
        c.polygon(
            listOf(
                28 to 8, 51 to 8, 62 to 26, 70 to 52, 70 to 118, 62 to 136,
                17 to 136, 9 to 118, 9 to 52, 17 to 26,
            ),
            P.UNSC_GRAY_DARK,
        )
        c.polygon(
            listOf(
                30 to 12, 49 to 12, 58 to 28, 64 to 54, 64 to 114, 56 to 130,
                23 to 130, 15 to 114, 15 to 54, 21 to 28,
            ),
            P.UNSC_GRAY,
        )
        // Heavy twin forward MAC armor plates
        c.rectSym(22, 16, 14, 52, P.UNSC_GRAY_LIGHT)
        c.rectSym(24, 20, 10, 44, P.UNSC_OLIVE)
        // Deep recessed central channel
        c.rect(36, 10, 8, 62, P.UNSC_BLACK_DARK)
        c.rect(38, 12, 4, 56, P.UNSC_GRAY_DARK)
        // Layered aft superstructure tiers
        c.rect(22, 72, 36, 52, P.UNSC_OLIVE_DARK)
        c.rect(26, 76, 28, 42, P.UNSC_GRAY_LIGHT)
        c.rect(31, 82, 18, 28, P.UNSC_WHITE)
        c.rect(35, 86, 10, 6, P.UNSC_VISOR_BLUE)
        // Side turret sponsons
        c.rectSym(12, 60, 6, 16, P.UNSC_OLIVE_LIGHT)
        c.rectSym(12, 86, 6, 16, P.UNSC_OLIVE_LIGHT)
        c.rectSym(28, 30, 3, 20, P.UNSC_WHITE)
    }

    // 80x160: Very wide flat carrier deck, protruding hangar sides
    private fun drawEpoch(c: PixelCanvas) {
        // Huge flat armored wide carrier block
        c.polygon(
            listOf(
                18 to 14, 61 to 14, 72 to 32, 74 to 128, 62 to 146,
                17 to 146, 5 to 128, 7 to 32,
            ),
            P.UNSC_GRAY_DARK,
        )
        c.rect(12, 24, 56, 114, P.UNSC_GRAY)
        // Wide side hangar bays
        c.rectSym(6, 48, 10, 64, P.UNSC_OLIVE_DARK)
        c.rectSym(7, 56, 6, 22, P.UNSC_BLACK_DARK)
        c.rectSym(7, 84, 6, 22, P.UNSC_BLACK_DARK)
        // Flat flight deck runways
        c.rect(20, 20, 40, 120, P.UNSC_GRAY_LIGHT)
        c.rect(23, 22, 14, 116, P.UNSC_GRAY_DARK)
        c.rect(43, 22, 14, 116, P.UNSC_GRAY_DARK)
        // Crisp dashed amber/white launch stripes
        for (y in 26..126 step 12) {
            c.rect(29, y, 2, 7, P.UNSC_WARN_AMBER)
            c.rect(49, y, 2, 7, P.UNSC_WHITE)
        }
        // Offset starboard command island
        c.rect(58, 60, 12, 34, P.UNSC_OLIVE)
        c.rect(60, 64, 8, 8, P.UNSC_VISOR_BLUE)
        // Broad rear propulsion array
        c.rectSym(18, 146, 12, 7, P.UNSC_ENGINE)
        c.rect(34, 146, 12, 7, P.UNSC_ENGINE)
        c.rectSym(20, 148, 8, 3, P.UNSC_ENGINE_HOT)
    }

    // 48x96: Black stealth angular wedge, low profile, minimal lights
    private fun drawSahara(c: PixelCanvas) {
        c.polygon(
            listOf(
                23 to 6, 24 to 6,
                40 to 62, 42 to 76, 32 to 86, 24 to 78,
                15 to 86, 5 to 76, 7 to 62,
            ),
            P.UNSC_BLACK_DARK,
        )
        // Faceted stealth bevels
        c.polygon(listOf(23 to 10, 23 to 74, 9 to 72), P.UNSC_BLACK)
        c.polygon(listOf(24 to 10, 38 to 72, 24 to 74), P.UNSC_BLACK_EDGE)
        c.line(23, 10, 23, 76, P.UNSC_GRAY, 1)
        c.lineSym(19, 32, 11, 70, P.UNSC_BLACK_EDGE, 1)
        // Minimal stealth running lights (red/blue pinpoints only)
        c.set(23, 12, P.UNSC_VISOR_BLUE)
        c.setSym(8, 72, P.UNSC_WARN_AMBER)
        c.rectSym(17, 79, 3, 2, P.UNSC_ENGINE)
    }

    // ---------- AIR (4) 40x56 ----------
    // D77 Pelican: twin side nacelles, narrow fuselage, chin cockpit, wide rear troop ramp
    private fun drawPelican(c: PixelCanvas) {
        // Wide rear horizontal stabilizers & troop ramp
        c.polygon(listOf(12 to 36, 3 to 44, 3 to 50, 16 to 48), P.UNSC_OLIVE_DARK)
        c.polygon(listOf(27 to 36, 36 to 44, 36 to 50, 23 to 48), P.UNSC_OLIVE_DARK)
        // Signature twin heavy side engine nacelles
        c.rectSym(4, 16, 8, 22, P.UNSC_OLIVE)
        c.rectSym(5, 19, 6, 15, P.UNSC_OLIVE_LIGHT)
        c.rectSym(6, 36, 4, 4, P.UNSC_ENGINE)
        // Swept stubs joining fuselage to nacelles
        c.rectSym(11, 20, 4, 10, P.UNSC_GRAY_DARK)
        // Central boxy transport fuselage
        c.polygon(listOf(16 to 4, 23 to 4, 27 to 14, 27 to 49, 12 to 49, 12 to 14), P.UNSC_OLIVE)
        c.rect(14, 16, 12, 31, P.UNSC_OLIVE_LIGHT)
        // Chin cockpit armored glass
        c.polygon(listOf(17 to 6, 22 to 6, 24 to 13, 15 to 13), P.UNSC_BLACK_DARK)
        c.rect(17, 8, 6, 3, P.UNSC_VISOR_BLUE)
        // Rear troop bay hatch & ramp stripes
        c.rect(15, 42, 10, 9, P.UNSC_GRAY_DARK)
        c.rect(17, 45, 6, 5, P.UNSC_GRAY_LIGHT)
        c.rect(19, 24, 2, 12, P.UNSC_WHITE)
    }

    // AV-14 Hornet: small VTOL, twin side rotors, open cockpit
    private fun drawHornet(c: PixelCanvas) {
        // Rear twin tailboom
        c.polygon(listOf(17 to 30, 22 to 30, 24 to 48, 29 to 50, 29 to 53, 10 to 53, 10 to 50, 15 to 48), P.UNSC_GRAY_DARK)
        // Side rotor cross-wing
        c.rect(7, 19, 26, 6, P.UNSC_OLIVE)
        // Twin circular ducted side rotors (unmistakable VTOL silhouette)
        c.circle(8.5f, 22f, 7.5f, P.UNSC_OLIVE_DARK)
        c.circle(31.5f, 22f, 7.5f, P.UNSC_OLIVE_DARK)
        c.circle(8.5f, 22f, 5.2f, P.UNSC_BLACK_DARK)
        c.circle(31.5f, 22f, 5.2f, P.UNSC_BLACK_DARK)
        c.line(3, 22, 14, 22, P.UNSC_GRAY_LIGHT, 1)
        c.line(8, 17, 8, 27, P.UNSC_GRAY_LIGHT, 1)
        c.line(26, 22, 37, 22, P.UNSC_GRAY_LIGHT, 1)
        c.line(31, 17, 31, 27, P.UNSC_GRAY_LIGHT, 1)
        // Compact center fuselage & open cockpit
        c.polygon(listOf(17 to 8, 22 to 8, 24 to 22, 22 to 34, 17 to 34, 15 to 22), P.UNSC_OLIVE_LIGHT)
        c.rect(17, 12, 6, 9, P.UNSC_VISOR_BLUE)
        c.rect(18, 14, 4, 4, P.UNSC_BLACK_DARK)
        // Side gun skids
        c.rectSym(14, 9, 2, 7, P.UNSC_GRAY_LIGHT)
    }

    // UH-144 Falcon: tandem-rotor helicopter, side gunner doors
    private fun drawFalcon(c: PixelCanvas) {
        // Long fuselage with open side gunner door bays
        c.polygon(listOf(17 to 7, 22 to 7, 25 to 18, 28 to 24, 28 to 36, 24 to 42, 22 to 50, 17 to 50, 15 to 42, 11 to 36, 11 to 24, 14 to 18), P.UNSC_OLIVE)
        c.rect(15, 16, 10, 26, P.UNSC_OLIVE_LIGHT)
        // Side gunner doors + protruding barrels
        c.rectSym(11, 26, 4, 8, P.UNSC_BLACK_DARK)
        c.rectSym(6, 29, 5, 2, P.UNSC_GRAY_LIGHT)
        // Cockpit glass
        c.rect(17, 10, 6, 5, P.UNSC_VISOR_BLUE)
        // Tandem front + rear rotor hubs and crossed blades (signature silhouette!)
        c.line(5, 10, 34, 22, P.UNSC_BLACK_DARK, 2)
        c.line(34, 10, 5, 22, P.UNSC_GRAY_DARK, 1)
        c.circle(20f, 16f, 3f, P.UNSC_GRAY_LIGHT)
        c.line(6, 36, 33, 48, P.UNSC_BLACK_DARK, 2)
        c.line(33, 36, 6, 48, P.UNSC_GRAY_DARK, 1)
        c.circle(20f, 42f, 3f, P.UNSC_GRAY_LIGHT)
        c.rect(19, 16, 2, 26, P.UNSC_OLIVE_DARK)
    }

    // AC-220 Vulture: huge heavy gunship, 4 engine pods, missile racks
    private fun drawVulture(c: PixelCanvas) {
        // Broad heavy wings & missile racks
        c.rect(4, 20, 32, 12, P.UNSC_OLIVE_DARK)
        // 4 massive outer engine pods (2 forward, 2 aft)
        c.rectSym(2, 13, 7, 14, P.UNSC_GRAY_DARK)
        c.rectSym(3, 15, 5, 10, P.UNSC_OLIVE_LIGHT)
        c.rectSym(3, 25, 5, 3, P.UNSC_ENGINE)
        c.rectSym(5, 34, 7, 15, P.UNSC_GRAY_DARK)
        c.rectSym(6, 36, 5, 11, P.UNSC_OLIVE_LIGHT)
        c.rectSym(6, 47, 5, 3, P.UNSC_ENGINE)
        // Heavy armored missile racks flanking body
        c.rectSym(10, 14, 4, 10, P.UNSC_GRAY)
        c.setSym(11, 15, P.UNSC_FLAME)
        c.setSym(11, 18, P.UNSC_FLAME)
        // Heavy twin-nose gunship body
        c.polygon(listOf(15 to 4, 24 to 4, 28 to 14, 28 to 48, 22 to 52, 17 to 52, 11 to 48, 11 to 14), P.UNSC_OLIVE)
        c.rect(14, 10, 12, 34, P.UNSC_OLIVE_LIGHT)
        c.rect(16, 12, 8, 6, P.UNSC_VISOR_BLUE)
        // Twin forward autocannons
        c.rectSym(16, 2, 2, 6, P.UNSC_GRAY_LIGHT)
        // Dorsal rocket battery
        c.rect(16, 24, 8, 10, P.UNSC_GRAY_DARK)
        c.rect(17, 26, 2, 6, P.UNSC_WARN_AMBER)
        c.rect(21, 26, 2, 6, P.UNSC_WARN_AMBER)
    }

    // ---------- GROUND (4) 32x48 ----------
    // M12 Warthog: open 4-wheel jeep, rear turret
    private fun drawWarthog(c: PixelCanvas) {
        // 4 separated chunky wheels
        c.rectSym(3, 9, 5, 11, P.UNSC_TRACK)
        c.rectSym(4, 11, 3, 7, P.UNSC_TRACK_LIGHT)
        c.rectSym(3, 30, 5, 12, P.UNSC_TRACK)
        c.rectSym(4, 32, 3, 8, P.UNSC_TRACK_LIGHT)
        // Jeep axles
        c.rect(6, 13, 20, 3, P.UNSC_GRAY_DARK)
        c.rect(6, 34, 20, 3, P.UNSC_GRAY_DARK)
        // Angular hood & armored body
        c.polygon(listOf(11 to 5, 20 to 5, 24 to 12, 24 to 42, 7 to 42, 7 to 12), P.UNSC_OLIVE)
        c.rect(10, 7, 12, 13, P.UNSC_OLIVE_LIGHT)
        // Open windshield & cab interior
        c.rect(9, 19, 14, 3, P.UNSC_VISOR_BLUE)
        c.rect(10, 22, 12, 9, P.UNSC_BLACK_DARK)
        c.rectSym(11, 23, 4, 5, P.UNSC_OLIVE_DARK) // seats
        // Rear flatbed + signature rotating LAAG chain turret
        c.rect(9, 31, 14, 10, P.UNSC_OLIVE_DARK)
        c.circle(16f, 36f, 4f, P.UNSC_GRAY)
        c.rect(15, 26, 2, 10, P.UNSC_GRAY_LIGHT)
        c.rect(14, 24, 4, 2, P.UNSC_BLACK_DARK)
        // Bullbar bumper
        c.rect(10, 4, 12, 2, P.UNSC_GRAY_LIGHT)
    }

    // M808 Scorpion: 4 separate track pods, long cannon, low hull
    private fun drawScorpion(c: PixelCanvas) {
        // 4 distinct corner articulated track pods (instant Scorpion silhouette!)
        c.rectSym(1, 10, 7, 13, P.UNSC_TRACK)
        c.rectSym(2, 12, 5, 9, P.UNSC_TRACK_LIGHT)
        c.rectSym(1, 29, 7, 14, P.UNSC_TRACK)
        c.rectSym(2, 31, 5, 10, P.UNSC_TRACK_LIGHT)
        // Struts connecting pods to low hull
        c.rectSym(7, 14, 4, 6, P.UNSC_OLIVE_DARK)
        c.rectSym(7, 32, 4, 6, P.UNSC_OLIVE_DARK)
        // Low angular center hull
        c.polygon(listOf(11 to 13, 20 to 13, 23 to 18, 23 to 41, 8 to 41, 8 to 18), P.UNSC_OLIVE)
        c.rect(10, 17, 12, 22, P.UNSC_OLIVE_LIGHT)
        // Wide rear turret & long 90mm cannon extending past the nose
        c.polygon(listOf(11 to 22, 20 to 22, 22 to 32, 19 to 37, 12 to 37, 9 to 32), P.UNSC_OLIVE_DARK)
        c.rect(12, 24, 8, 10, P.UNSC_OLIVE)
        c.rect(14, 1, 4, 24, P.UNSC_GRAY_LIGHT)
        c.rect(13, 1, 6, 3, P.UNSC_GRAY_DARK) // muzzle brake
        // Hatch + machine gun coax
        c.circle(18f, 29f, 2f, P.UNSC_GRAY_LIGHT)
        c.rect(11, 16, 2, 7, P.UNSC_BLACK_DARK)
    }

    // M9 Wolverine: armored hull, twin angled missile pods
    private fun drawWolverine(c: PixelCanvas) {
        // Wide tracked armored lower hull
        c.rectSym(3, 10, 6, 32, P.UNSC_TRACK)
        c.rectSym(4, 12, 4, 28, P.UNSC_TRACK_LIGHT)
        c.polygon(listOf(10 to 8, 21 to 8, 24 to 14, 24 to 42, 7 to 42, 7 to 14), P.UNSC_OLIVE)
        c.rect(9, 12, 14, 28, P.UNSC_OLIVE_LIGHT)
        // Front armored cab glass
        c.rect(11, 12, 10, 4, P.UNSC_VISOR_BLUE)
        // Signature twin chunky missile launcher pods flanking rear turret
        c.rect(12, 25, 8, 10, P.UNSC_GRAY_DARK)
        c.rectSym(4, 22, 8, 16, P.UNSC_GRAY)
        c.rectSym(5, 24, 6, 12, P.UNSC_OLIVE_DARK)
        // Missile tube noses
        c.rectSym(6, 20, 2, 3, P.UNSC_WARN_AMBER)
        c.rectSym(9, 20, 2, 3, P.UNSC_WARN_AMBER)
        c.rectSym(6, 27, 4, 6, P.UNSC_WHITE)
    }

    // SP42 Cobra: long railgun vehicle, deployed stabilizers
    private fun drawCobra(c: PixelCanvas) {
        // Deployed wide stabilizer outriggers (signature anti-tank silhouette)
        c.lineSym(8, 28, 1, 34, P.UNSC_GRAY_LIGHT, 3)
        c.rectSym(1, 32, 3, 6, P.UNSC_WARN_AMBER)
        c.lineSym(8, 36, 2, 44, P.UNSC_GRAY_DARK, 2)
        // Compact 4-wheel armored base
        c.rectSym(5, 13, 4, 9, P.UNSC_TRACK)
        c.rectSym(5, 31, 4, 10, P.UNSC_TRACK)
        c.polygon(listOf(11 to 10, 20 to 10, 23 to 18, 23 to 44, 8 to 44, 8 to 18), P.UNSC_OLIVE)
        c.rect(10, 16, 12, 26, P.UNSC_OLIVE_LIGHT)
        // Very long twin-bar electromagnetic railgun barrel
        c.rect(12, 22, 8, 18, P.UNSC_GRAY_DARK)
        c.rectSym(13, 1, 2, 26, P.UNSC_GRAY_LIGHT)
        c.rect(15, 2, 2, 22, P.UNSC_ENGINE) // capacitor glow gap
        c.rect(11, 28, 10, 5, P.UNSC_GRAY)
    }

    // ---------- INFANTRY (5) 32x32 ----------
    private fun drawSoldier(c: PixelCanvas, cx: Int, cy: Int, armor: Int, shade: Int, visor: Int, gun: Int, tankColor: Int = 0) {
        if (tankColor != 0) {
            c.rect(cx - 4, cy + 1, 8, 4, tankColor)
        }
        // Rifle pointing UP
        c.rect(cx + 2, cy - 6, 2, 7, gun)
        // Shoulders/torso
        c.rect(cx - 3, cy - 2, 6, 5, armor)
        c.rect(cx - 3, cy + 2, 6, 2, shade)
        // Helmet
        c.circle(cx.toFloat() + 0.5f, cy.toFloat() - 2f, 2.6f, armor)
        c.rect(cx - 1, cy - 4, 3, 1, visor)
    }

    // 4 olive soldiers in staggered wedge formation
    private fun drawMarineSquad(c: PixelCanvas) {
        drawSoldier(c, 16, 8, P.UNSC_OLIVE_LIGHT, P.UNSC_OLIVE_DARK, P.UNSC_VISOR_BLUE, P.UNSC_GRAY_LIGHT)
        drawSoldier(c, 8, 18, P.UNSC_OLIVE, P.UNSC_OLIVE_DARK, P.UNSC_VISOR_BLUE, P.UNSC_GRAY_LIGHT)
        drawSoldier(c, 24, 18, P.UNSC_OLIVE, P.UNSC_OLIVE_DARK, P.UNSC_VISOR_BLUE, P.UNSC_GRAY_LIGHT)
        drawSoldier(c, 16, 25, P.UNSC_OLIVE_LIGHT, P.UNSC_OLIVE_DARK, P.UNSC_VISOR_BLUE, P.UNSC_GRAY_LIGHT)
    }

    // 3 bulky flame troopers with bright orange fuel tanks & flamethrowers
    private fun drawHellbringerSquad(c: PixelCanvas) {
        drawSoldier(c, 16, 10, P.UNSC_GRAY_LIGHT, P.UNSC_GRAY_DARK, P.UNSC_FLAME, P.UNSC_WARN_AMBER, tankColor = P.UNSC_FLAME)
        drawSoldier(c, 9, 23, P.UNSC_GRAY, P.UNSC_GRAY_DARK, P.UNSC_FLAME, P.UNSC_WARN_AMBER, tankColor = P.UNSC_FLAME)
        drawSoldier(c, 23, 23, P.UNSC_GRAY, P.UNSC_GRAY_DARK, P.UNSC_FLAME, P.UNSC_WARN_AMBER, tankColor = P.UNSC_FLAME)
    }

    // 4 sleek black drop armor troopers, silver-blue full visors
    private fun drawOdstSquad(c: PixelCanvas) {
        drawSoldier(c, 16, 8, P.UNSC_BLACK_EDGE, P.UNSC_BLACK_DARK, P.UNSC_WHITE, P.UNSC_GRAY)
        drawSoldier(c, 8, 18, P.UNSC_BLACK, P.UNSC_BLACK_DARK, P.UNSC_VISOR_BLUE, P.UNSC_GRAY)
        drawSoldier(c, 24, 18, P.UNSC_BLACK, P.UNSC_BLACK_DARK, P.UNSC_VISOR_BLUE, P.UNSC_GRAY)
        drawSoldier(c, 16, 25, P.UNSC_BLACK_EDGE, P.UNSC_BLACK_DARK, P.UNSC_WHITE, P.UNSC_GRAY)
    }

    // Single large green MJOLNIR Spartan-II, gold visor
    private fun drawSpartanII(c: PixelCanvas) {
        // Broad shoulders & chest
        c.rect(7, 13, 18, 10, P.UNSC_OLIVE_DARK)
        c.rect(8, 14, 16, 8, P.UNSC_OLIVE_LIGHT)
        // Heavy pauldrons
        c.rectSym(5, 13, 5, 7, P.UNSC_OLIVE)
        // Boots / stance
        c.rectSym(10, 23, 4, 6, P.UNSC_OLIVE_DARK)
        // Heavy assault rifle pointing up
        c.rect(20, 3, 4, 16, P.UNSC_GRAY_LIGHT)
        c.rect(21, 2, 2, 6, P.UNSC_BLACK_DARK)
        // Large MJOLNIR helmet with bright gold visor
        c.circle(16f, 14f, 5.2f, P.UNSC_OLIVE_LIGHT)
        c.rect(12, 10, 8, 3, P.UNSC_GOLD)
        c.rect(13, 11, 6, 1, P.UNSC_WHITE)
        // Shield shimmer pip on back
        c.rect(12, 19, 8, 3, P.UNSC_ENGINE)
    }

    // Cyclops powered exosuit frame, exposed pilot, twin heavy arms
    private fun drawCyclops(c: PixelCanvas) {
        // Twin massive mechanical arms reaching forward
        c.rectSym(3, 6, 7, 18, P.UNSC_GRAY)
        c.rectSym(4, 5, 5, 6, P.UNSC_WARN_AMBER) // claw/gauntlet caps
        c.rectSym(4, 12, 5, 9, P.UNSC_OLIVE)
        // Heavy armored frame shoulders
        c.rect(8, 12, 16, 12, P.UNSC_OLIVE_DARK)
        c.rect(9, 14, 14, 8, P.UNSC_GRAY_LIGHT)
        // Stompy walker legs
        c.rectSym(9, 24, 5, 6, P.UNSC_GRAY_DARK)
        // Exposed pilot cockpit inside roll cage
        c.rect(12, 13, 8, 7, P.UNSC_BLACK_DARK)
        c.circle(16f, 16f, 2.5f, P.UNSC_SKIN)
        c.rect(14, 14, 4, 2, P.UNSC_VISOR_BLUE)
        // Yellow caution cage bars
        c.rectSym(11, 12, 1, 8, P.UNSC_WARN_AMBER)
    }
}
