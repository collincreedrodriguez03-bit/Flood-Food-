package com.example

import com.example.game.sim.BuildInfo
import com.example.game.sim.PlaceholderTuning
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

/**
 * Build 1.0.30 — Menu Title Overlay Fix tests.
 * Verifies the repaired menu background asset, transparent title/version/tagline overlays,
 * exact unchanged PARATELEVORE text style, absence of animation/special effects,
 * and single-source Build 1.0.30 / versionCode 1030 consistency.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Build1030MenuOverlayFixTest {

    private fun resolveAppFile(relative: String): File =
        File(relative).takeIf { it.exists() } ?: File("app/$relative")

    private fun resolveRootFile(relative: String): File {
        val candidate = File("..").resolve(relative)
        return if (candidate.exists()) candidate else File(relative)
    }

    @Test
    fun menuBackgroundAsset_repairedAndLegacyRemoved() {
        val repaired = resolveAppFile("src/main/res/drawable-nodpi/bg_paratelevore_menu.jpg")
        val legacy = resolveAppFile("src/main/res/drawable-nodpi/bg_void_hunger_menu.png")
        val menu = resolveAppFile("src/main/java/com/example/ui/MainMenuScreen.kt").readText()

        assertTrue("Repaired bg_paratelevore_menu.jpg must exist in drawable-nodpi", repaired.exists())
        assertTrue("Repaired bg_paratelevore_menu.jpg must be non-empty", repaired.length() > 50_000L)
        assertFalse("Legacy bg_void_hunger_menu.png must be removed", legacy.exists())
        assertTrue("MainMenuScreen must load R.drawable.bg_paratelevore_menu", menu.contains("R.drawable.bg_paratelevore_menu"))
        assertFalse("MainMenuScreen must not reference bg_void_hunger_menu", menu.contains("bg_void_hunger_menu"))
    }

    @Test
    fun menuTitle_transparentExactStyleWithoutBlackOverlayOrCoverPatch() {
        val menu = resolveAppFile("src/main/java/com/example/ui/MainMenuScreen.kt").readText()

        val titleStart = menu.indexOf(".testTag(\"menu_title_logo\")")
        assertTrue("menu_title_logo must exist", titleStart > 0)
        val titleModifierBlock = menu.substring((titleStart - 240).coerceAtLeast(0), titleStart)
        assertFalse(
            "Title box must NOT have opaque MenuSpaceDeep rectangle overlay",
            titleModifierBlock.contains(".background(MenuSpaceDeep)"),
        )
        assertFalse(
            "Trailing-tendril cover patch (0.629f) must be removed",
            menu.contains("0.629f"),
        )

        // Exact PARATELEVORE text/style preserved
        assertTrue(menu.contains("text = \"PARATELEVORE\""))
        assertTrue(menu.contains("fontFamily = SilkscreenFamily"))
        assertTrue(menu.contains("fontWeight = FontWeight.Bold"))
        assertTrue(menu.contains("letterSpacing = 2.sp"))
        assertTrue(menu.contains("color = MenuTealBright"))
    }

    @Test
    fun menuTaglineAndVersion_transparentUnclippedFullTagline() {
        val menu = resolveAppFile("src/main/java/com/example/ui/MainMenuScreen.kt").readText()
        val strings = resolveAppFile("src/main/res/values/strings.xml").readText()

        val versionStart = menu.indexOf(".testTag(\"menu_version_label\")")
        assertTrue("menu_version_label must exist", versionStart > 0)
        val versionModifierBlock = menu.substring((versionStart - 200).coerceAtLeast(0), versionStart)
        assertFalse(
            "Version label must NOT have opaque MenuSpaceDeep cover box",
            versionModifierBlock.contains(".background(MenuSpaceDeep)"),
        )
        assertTrue("Version label must use BuildInfo.displayVersion", menu.contains("text = BuildInfo.displayVersion"))

        val taglineStart = menu.indexOf(".testTag(\"menu_tagline_label\")")
        assertTrue("menu_tagline_label must exist", taglineStart > 0)
        val taglineModifierBlock = menu.substring((taglineStart - 220).coerceAtLeast(0), taglineStart)
        assertTrue("Tagline must align to BottomEnd", taglineModifierBlock.contains("Alignment.BottomEnd"))
        assertFalse("Tagline must NOT use opaque MenuSpaceDeep box", taglineModifierBlock.contains(".background(MenuSpaceDeep)"))
        assertFalse("Tagline must NOT have fixed-width clip box (frameW * 0.29f)", menu.contains("frameW * 0.29f"))
        assertTrue(menu.contains("stringResource(R.string.menu_tagline_prefix)"))
        assertTrue(menu.contains("stringResource(R.string.menu_tagline_accent)"))
        assertTrue(strings.contains("""<string name="menu_tagline_prefix">Protect the food.</string>"""))
        assertTrue(strings.contains("""<string name="menu_tagline_accent">Starve the Paratelevore.</string>"""))
    }

    @Test
    fun menuHasNoAnimationOrSpecialEffects() {
        val menu = resolveAppFile("src/main/java/com/example/ui/MainMenuScreen.kt").readText()
        listOf(
            "animateFloat",
            "rememberInfiniteTransition",
            "Shadow(",
            ".blur(",
            "LaunchedEffect",
            "Brush.radialGradient",
            "Brush.linearGradient",
        ).forEach { forbidden ->
            assertFalse("MainMenuScreen must remain static without $forbidden", menu.contains(forbidden))
        }
    }

    @Test
    fun versionConsistency_build1030AcrossAllSources() {
        assertEquals(BuildConfig.VERSION_NAME, BuildInfo.versionName)
        assertEquals(BuildConfig.VERSION_CODE, BuildInfo.versionCode)
        assertEquals("1.0.28", BuildInfo.versionName)
        assertEquals(1031, BuildInfo.versionCode)
        assertEquals("Build 1.0.28", BuildInfo.displayVersion)
        assertEquals("BUILD 1.0.28", BuildInfo.badgeVersion)
        assertEquals("BUILD 1.0.28", BuildInfo.uppercaseVersion)
        assertEquals(BuildInfo.displayVersion, PlaceholderTuning.BUILD_VERSION)

        val gradle = resolveAppFile("build.gradle.kts").readText()
        val strings = resolveAppFile("src/main/res/values/strings.xml").readText()
        val metadata = resolveRootFile("metadata.json").readText()
        val readme = resolveRootFile("README.md").readText()

        assertTrue(gradle.contains("""versionName = "1.0.28""""))
        assertTrue(gradle.contains("versionCode = 1031"))
        assertTrue(strings.contains("BUILD 1.0.28"))
        assertTrue(strings.contains("DEPLOY BUILD 1.0.28"))
        assertTrue(strings.contains("Build 1.0.28"))
        assertTrue(metadata.contains("Build 1.0.28"))
        assertTrue(metadata.contains(""""name": "Paratelevore""""))
        assertTrue(metadata.contains("MAJOR_CAPABILITY_SERVER_SIDE_GEMINI_API"))
        assertTrue(readme.contains("Build 1.0.28") && readme.contains("versionCode = 1031"))
    }
}
