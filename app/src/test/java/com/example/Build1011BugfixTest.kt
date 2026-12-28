package com.example

import com.example.game.sim.GameSimulation
import com.example.game.sim.InfestationThird
import com.example.game.sim.PlaceholderTuning
import com.example.game.sim.SpaceCatalog
import com.example.ui.DOCK_MIN_TOUCH_DP
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File

/**
 * Build 1.0.11 Easy Bugfix Tests — strictly covering Bugs 21, 24, 34, and 8:
 * - BUG 21: Every version label synced across Gradle, PlaceholderTuning, strings.xml, README, menu, metadata.json.
 * - BUG 24: No stale 12-location, 2400x2400, toroidal planet, or Slice 1/2A comments/docs in active code.
 * - BUG 34: Accessibility — 48dp dock metric + non-color-only selected states & content descriptions present.
 * - BUG 8: Infestation clarity — Global %, Local %, Flood Mass, Stage Third mathematically consistent & non-contradictory.
 */
@RunWith(RobolectricTestRunner::class)
class Build1011BugfixTest {

    @Test
    fun bug21_everyVersionLabelSyncedTo1011() {
        assertEquals("Build 1.0.28", PlaceholderTuning.BUILD_VERSION)

        val gradle = (File("build.gradle.kts").takeIf { it.exists() } ?: File("app/build.gradle.kts")).readText()
        assertTrue("versionName must be 1.0.28", gradle.contains("""versionName = "1.0.28""""))
        assertTrue("versionCode must be 1031", gradle.contains("versionCode = 1031"))

        val strings = (File("src/main/res/values/strings.xml").takeIf { it.exists() } ?: File("app/src/main/res/values/strings.xml")).readText()
        assertTrue("strings.xml badge must be BUILD 1.0.28", strings.contains("BUILD 1.0.28"))
        assertTrue("strings.xml deploy must be DEPLOY BUILD 1.0.28", strings.contains("DEPLOY BUILD 1.0.28"))
        assertTrue("strings.xml menu version must be Build 1.0.28", strings.contains("Build 1.0.28"))

        val menu = (File("src/main/java/com/example/ui/MainMenuScreen.kt").takeIf { it.exists() } ?: File("app/src/main/java/com/example/ui/MainMenuScreen.kt")).readText()
        assertTrue("MainMenuScreen must render live BuildInfo.displayVersion", menu.contains("text = BuildInfo.displayVersion"))

        val hud = (File("src/main/java/com/example/ui/GameHudScreen.kt").takeIf { it.exists() } ?: File("app/src/main/java/com/example/ui/GameHudScreen.kt")).readText()
        assertTrue("GameHudScreen must render live BuildInfo.displayVersion", hud.contains("text = BuildInfo.displayVersion"))

        val rootDir = File("..").takeIf { File(it, "README.md").exists() } ?: File(".")
        val readme = File(rootDir, "README.md").readText()
        assertTrue("README.md must list Build 1.0.28", readme.contains("Build 1.0.28"))
        assertTrue("README.md must list versionCode = 1031", readme.contains("versionCode = 1031"))

        val metadata = File(rootDir, "metadata.json").readText()
        assertTrue("metadata.json description must show Build 1.0.28", metadata.contains("Build 1.0.28"))
        assertTrue("metadata.json must keep MAJOR_CAPABILITY_SERVER_SIDE_GEMINI_API", metadata.contains("MAJOR_CAPABILITY_SERVER_SIDE_GEMINI_API"))
    }

    @Test
    fun bug24_noStaleMapOrSliceDocsInActiveSource() {
        val srcRoot = File("src/main").takeIf { it.exists() } ?: File("app/src/main")
        val staleHits = mutableListOf<String>()
        val patterns = listOf(
            Regex("""12[- ]location""", RegexOption.IGNORE_CASE),
            Regex("""2400\s*x\s*2400""", RegexOption.IGNORE_CASE),
            Regex("""1600\s*x\s*1600""", RegexOption.IGNORE_CASE),
            Regex("""Slice\s+[12]A?""", RegexOption.IGNORE_CASE),
            Regex("""• S1"""),
        )
        srcRoot.walkTopDown().filter { it.isFile && (it.extension == "kt" || it.extension == "xml") }.forEach { f ->
            val text = f.readText()
            patterns.forEach { rx ->
                if (rx.containsMatchIn(text)) {
                    staleHits.add("${f.name}: ${rx.pattern}")
                }
            }
        }
        assertTrue("Found stale docs/comments: $staleHits", staleHits.isEmpty())
    }

    @Test
    fun bug8_infestationMetricsAreSeparateAndMathematicallyConsistent() {
        val sim = GameSimulation()
        val snap = sim.snapshot()

        // Start state (Bug 41): Frozen 0%, Desert 0%, Jungle (active) 0%, Ring 0% (not yet consumed!) -> Global avg = 0%
        assertEquals(0, snap.infestationPercent) // Local active sector (Jungle)
        val ring = snap.spaceState.locations.first { it.id == SpaceCatalog.ID_RING }
        assertEquals(0, ring.infestationPercent) // Ring untouched before real Flood consumption
        val expectedGlobal = snap.spaceState.locations.sumOf { loc ->
            if (loc.id == snap.spaceState.activeLocationId) snap.infestationPercent else loc.infestationPercent
        } / snap.spaceState.locations.size
        assertEquals(expectedGlobal, snap.globalInfestationPercent)
        assertEquals(expectedGlobal, snap.spaceState.globalInfestationPercent)
        assertEquals(0, snap.globalInfestationPercent)

        // Mass is strictly separate from infestation % and starts at 0
        assertEquals(0, snap.floodMass)
        assertEquals(InfestationThird.FERAL, snap.infestationThird)
        assertEquals(snap.infestationThird, snap.spaceState.infestationThird)

        // Verify stage thirds map cleanly with zero gaps
        assertEquals(InfestationThird.FERAL, InfestationThird.fromPercent(0))
        assertEquals(InfestationThird.FERAL, InfestationThird.fromPercent(33))
        assertEquals(InfestationThird.HIVE_PODS, InfestationThird.fromPercent(34))
        assertEquals(InfestationThird.HIVE_PODS, InfestationThird.fromPercent(66))
        assertEquals(InfestationThird.FLOOD_WORLD, InfestationThird.fromPercent(67))
        assertEquals(InfestationThird.FLOOD_WORLD, InfestationThird.fromPercent(100))

        // Verify How to Play documents all four metrics
        val refScreens = (File("src/main/java/com/example/ui/ReferenceScreens.kt").takeIf { it.exists() }
            ?: File("app/src/main/java/com/example/ui/ReferenceScreens.kt")).readText()
        assertTrue(refScreens.contains("GLOBAL % (GLB)"))
        assertTrue(refScreens.contains("LOCAL % (LOC)"))
        assertTrue(refScreens.contains("PARATELEVORE MASS"))
        assertTrue(refScreens.contains("STAGE THIRD"))
    }

    @Test
    fun bug34_accessibilityTargetsNonColorStatesAndDescriptionsPresent() {
        assertTrue("Dock min touch target >= 48dp", DOCK_MIN_TOUCH_DP >= 48)
        val hud = (File("src/main/java/com/example/ui/GameHudScreen.kt").takeIf { it.exists() }
            ?: File("app/src/main/java/com/example/ui/GameHudScreen.kt")).readText()
        val topBar = (File("src/main/java/com/example/ui/HudTopBar.kt").takeIf { it.exists() } ?: File("app/src/main/java/com/example/ui/HudTopBar.kt")).readText()
        assertTrue("DockActionChip must expose selected semantics", hud.contains("this.selected = selected"))
        assertTrue("DockActionChip must use non-color-only check indicator", hud.contains("if (selected) Icons.Filled.Check else icon"))
        assertTrue("Top bar pills must separate GLB and LOC", topBar.contains(""""GLB"""") && topBar.contains(""""LOC""""))
        assertFalse("Ambiguous bare INF top-bar pill must be replaced", hud.contains("""LogisticsPill("INF"""") || topBar.contains("""label = "INF""""))

        val panels = (File("src/main/java/com/example/ui/HudPanels.kt").takeIf { it.exists() }
            ?: File("app/src/main/java/com/example/ui/HudPanels.kt")).readText()
        assertTrue("BuildGhostBar must show non-color-only validity symbols", panels.contains("✓ VALID"))
        assertTrue("BuildMenuStrip must expose contentDescription", panels.contains("contentDescription ="))
    }
}
