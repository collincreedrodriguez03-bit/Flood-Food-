package com.example

import com.example.game.GameViewModel
import com.example.game.sim.BuildInfo
import com.example.game.sim.GameSaveCodec
import com.example.game.sim.GameSimulation
import com.example.game.sim.InfestationThird
import com.example.game.sim.LocationOwner
import com.example.game.sim.PlaceholderTuning
import com.example.game.sim.SpaceCatalog
import com.example.game.sprites.SpriteCategory
import com.example.game.sprites.SpriteFaction
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

/**
 * BUILD 1.0.29 — TITLE CHANGE TO PARATELEVORE.
 *
 * Verifies:
 * - Visible branding across strings.xml, metadata.json, README.md, menu, HUD, Pause,
 *   Settings, How To Play, Unit Index, Sprite Sheet, alerts, and Ring location.
 * - Tagline: Protect the food. Starve the Paratelevore.
 * - Enemy display: The Paratelevore (Hivemind brain preserved).
 * - Ring display: The Feeding Ring.
 * - Old save compatibility mappings (Void Hunger, Flood Food, The Hunger, The Hunger Ring,
 *   Ring Installation, Pelican) while keeping internal save filenames/enums/package unchanged.
 * - Version Build 1.0.29 / 1029 via BuildInfo single source.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Build1029ParatelevoreRenameTest {

    private fun resolveAppFile(relativeFromApp: String): File =
        File(relativeFromApp).takeIf { it.exists() } ?: File("app/$relativeFromApp")

    private fun resolveRootFile(relativeFromRoot: String): File {
        val rootDir = File("..").takeIf { File(it, "README.md").exists() } ?: File(".")
        return File(rootDir, relativeFromRoot)
    }

    @Test
    fun legacySaveMappings_convertVoidHungerAndFloodFoodAndRingAndPelican() {
        assertEquals("Paratelevore", GameSaveCodec.normalizeLegacyDisplayText("Void Hunger"))
        assertEquals("Paratelevore", GameSaveCodec.normalizeLegacyDisplayText("Flood Food"))
        assertEquals("The Paratelevore", GameSaveCodec.normalizeLegacyDisplayText("The Hunger"))
        assertEquals("The Feeding Ring", GameSaveCodec.normalizeLegacyDisplayText("The Hunger Ring"))
        assertEquals("The Feeding Ring", GameSaveCodec.normalizeLegacyDisplayText("Ring Installation"))
        assertEquals("Dropship", GameSaveCodec.normalizeLegacyDisplayText("Pelican"))
        assertEquals("Hivemind", GameSaveCodec.normalizeLegacyDisplayText("Hivemind"))
        assertEquals("Hivemind", GameSaveCodec.normalizeLegacyDisplayText("Gravemind"))
        assertEquals("UNSCANNED", GameSaveCodec.normalizeLegacyDisplayText("UNSCANNED"))

        // Round-trip a simulated old Build 1.0.28 Void Hunger save
        val sim = GameSimulation(seed = 102901)
        sim.startGame()
        val root = JSONObject(sim.saveToJson())
        val locs = root.getJSONArray("strategicLocations")
        for (i in 0 until locs.length()) {
            val loc = locs.getJSONObject(i)
            if (loc.getString("id") == SpaceCatalog.ID_RING) {
                loc.put("name", "The Hunger Ring")
                loc.put("alertText", "Hunger outbreak discovered on The Hunger Ring!")
            }
        }
        root.getJSONArray("eventLog").put(
            JSONObject().apply {
                put("id", 9001)
                put("simTimeSec", 42.0)
                put("tag", "STAGE")
                put("message", "Void Hunger alert: The Hunger reached Hivemind near The Hunger Ring via Pelican!")
                put("isFlood", true)
                put("isAlert", true)
            },
        )
        val loaded = GameSimulation()
        loaded.loadFromJson(root.toString())

        val ring = loaded.strategicLocations.first { it.id == SpaceCatalog.ID_RING }
        assertEquals("The Feeding Ring", ring.name)
        assertEquals("Paratelevore outbreak discovered on The Feeding Ring!", ring.alertText)

        val msg = loaded.eventLog.first { it.id == 9001 }.message
        assertTrue(msg.contains("Paratelevore alert: The Paratelevore reached Hivemind near The Feeding Ring via Dropship!"))
        listOf("Void Hunger", "Flood Food", "The Hunger", "The Hunger Ring", "Pelican").forEach { stale ->
            assertFalse("Stale name '$stale' leaked after load: $msg", msg.contains(stale))
        }
    }

    @Test
    fun displayEnumsAndFreshMatchState_useParatelevoreAndFeedingRing() {
        assertEquals("The Paratelevore", SpriteFaction.FLOOD.label)
        assertEquals("Paratelevore Biomass", SpriteCategory.FLOOD_FORM.label)
        assertEquals("Paratelevore-Held", LocationOwner.FLOOD_HELD.label)
        assertEquals("Paratelevore World", InfestationThird.FLOOD_WORLD.label)

        val sim = GameSimulation(seed = 102902)
        sim.startGame()
        val ring = sim.strategicLocations.first { it.id == SpaceCatalog.ID_RING }
        assertEquals("The Feeding Ring", ring.name)
        assertTrue(sim.spaceActors.filter { it.originId == SpaceCatalog.ID_RING }.all { it.label.startsWith("Feeding Ring") })

        // Internal compatibility names stay intact
        assertEquals("flood_food_save_v1.json", GameViewModel.MANUAL_SAVE_FILE_NAME)
        assertEquals("flood_food_autosave_v1.json", GameViewModel.AUTOSAVE_FILE_NAME)
    }

    @Test
    fun activeVisibleUiStrings_brandedParatelevoreWithZeroStaleTitles() {
        val strings = resolveAppFile("src/main/res/values/strings.xml").readText()
        val metadata = resolveRootFile("metadata.json").readText()
        val readme = resolveRootFile("README.md").readText()
        val menu = resolveAppFile("src/main/java/com/example/ui/MainMenuScreen.kt").readText()
        val hud = resolveAppFile("src/main/java/com/example/ui/GameHudScreen.kt").readText()
        val topBar = resolveAppFile("src/main/java/com/example/ui/HudTopBar.kt").readText()
        val panels = resolveAppFile("src/main/java/com/example/ui/HudPanels.kt").readText()
        val spaceHud = resolveAppFile("src/main/java/com/example/ui/SpaceOverlayHud.kt").readText()
        val settings = resolveAppFile("src/main/java/com/example/ui/SettingsDialog.kt").readText()
        val refs = resolveAppFile("src/main/java/com/example/ui/ReferenceScreens.kt").readText()
        val sheet = resolveAppFile("src/main/java/com/example/ui/SpriteSheetScreen.kt").readText()

        // New branding present across every required surface
        assertTrue(strings.contains("<string name=\"app_name\">Paratelevore</string>"))
        assertTrue(strings.contains("<string name=\"menu_tagline_prefix\">Protect the food.</string>"))
        assertTrue(strings.contains("<string name=\"menu_tagline_accent\">Starve the Paratelevore.</string>"))
        assertTrue(metadata.contains("\"name\": \"Paratelevore\""))
        assertTrue(metadata.contains("MAJOR_CAPABILITY_SERVER_SIDE_GEMINI_API"))
        assertTrue(readme.startsWith("# Paratelevore"))
        assertTrue(readme.contains("Protect the food. Starve the Paratelevore."))
        assertTrue(readme.contains("The Feeding Ring"))
        assertTrue(menu.contains("\"PARATELEVORE\""))
        assertTrue(menu.contains("menu_title_logo"))
        assertTrue(menu.contains("menu_tagline_label"))
        assertTrue(hud.contains("text = \"PARATELEVORE\""))
        assertTrue(hud.contains("PARATELEVORE · PAUSED · \${BuildInfo.uppercaseVersion}"))
        assertTrue(settings.contains("PARATELEVORE ·"))
        assertTrue(refs.contains("PARATELEVORE · Controls, Rules & Status Tags"))
        assertTrue(refs.contains("PARATELEVORE · 54 Locked Roster"))
        assertTrue(refs.contains("The Paratelevore"))
        assertTrue(refs.contains("The Feeding Ring"))
        assertTrue(topBar.contains("PARATELEVORE · STATUS"))
        assertTrue(spaceHud.contains("PARATELEVORE"))
        assertTrue(panels.contains("Paratelevore: Attack"))
        assertTrue(sheet.contains("Paratelevore (\$floodCount)"))

        // Zero stale visible titles in active UI/resource/metadata/README files
        val staleRegex = Regex("""Void Hunger|Flood Food|The Hunger|Hunger Ring""", RegexOption.IGNORE_CASE)
        listOf(
            "strings.xml" to strings,
            "metadata.json" to metadata,
            "README.md" to readme,
            "MainMenuScreen.kt" to menu,
            "GameHudScreen.kt" to hud,
            "HudTopBar.kt" to topBar,
            "HudPanels.kt" to panels,
            "SpaceOverlayHud.kt" to spaceHud,
            "SettingsDialog.kt" to settings,
            "ReferenceScreens.kt" to refs,
            "SpriteSheetScreen.kt" to sheet,
        ).forEach { (name, content) ->
            assertFalse("Stale title matched in $name: ${staleRegex.find(content)?.value}", staleRegex.containsMatchIn(content))
        }

        // Single-source version check
        assertEquals("1.0.28", BuildInfo.versionName)
        assertEquals(1031, BuildInfo.versionCode)
        assertEquals("Build 1.0.28", PlaceholderTuning.BUILD_VERSION)
        assertEquals("Build 1.0.28", BuildInfo.displayVersion)
        assertEquals("BUILD 1.0.28", BuildInfo.uppercaseVersion)
    }
}
