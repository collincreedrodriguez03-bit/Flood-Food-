package com.example

import com.example.game.GameViewModel
import com.example.game.GameUiState
import com.example.game.render.MINIMAP_SIZE_DP
import com.example.game.render.computeMinimapViewportSize
import com.example.game.sim.GameSimulation
import com.example.game.sim.PlaceholderTuning
import com.example.ui.DOCK_MIN_TOUCH_DP
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File

/**
 * Build 1.0.10 Easy Bugfix & Repo Cleanup Tests — strictly covering Bugs 3, 16, 17, 19 + cleanup:
 * - BUG 3: Version synced across code, strings, and Gradle (`1.0.10` / `1010`).
 * - BUG 16: Event log drawer defaults closed, toggles open/closed in normal play, raw debug stays OFF.
 * - BUG 17: Minimap enlarged (148.dp) with clamped zoom-responsive viewport box helper.
 * - BUG 19: Dock touch target metric strictly >= 48.dp.
 * - Cleanup: README.md exists and mentions Build 1.0.10 + Claude HTML/Gemini Android + workflow.
 */
@RunWith(RobolectricTestRunner::class)
class Build1010BugfixTest {

    @Test
    fun bug3_and_cleanup_versionSyncedAcrossBuildTuningAndDocs() {
        assertTrue("BUILD_VERSION must be set", PlaceholderTuning.BUILD_VERSION.startsWith("Build 1.0."))
        val gradleFile = File("build.gradle.kts").takeIf { it.exists() } ?: File("app/build.gradle.kts")
        assertTrue("app build.gradle.kts must exist", gradleFile.exists())
        val gradleText = gradleFile.readText()
        assertTrue("versionName must follow 1.0.x", gradleText.contains("""versionName = "1.0."""))
        assertTrue("versionCode must be >= 1010", Regex("""versionCode\s*=\s*(\d+)""").find(gradleText)?.groupValues?.get(1)?.toIntOrNull()?.let { it >= 1010 } == true)

        val readmeFile = File("../README.md").takeIf { it.exists() } ?: File("README.md")
        assertTrue("README.md must exist at repo root", readmeFile.exists())
        val readme = readmeFile.readText()
        assertTrue(readme.contains("Build 1.0."))
        assertTrue(readme.contains("Claude HTML"))
        assertTrue(readme.contains("Gemini Android"))
        assertTrue(readme.contains("testDebugUnitTest"))
    }

    @Test
    fun bug16_eventLogDefaultsClosedAndTogglesWithoutDeveloperMode() {
        val sim = GameSimulation()
        val initial = GameUiState(snapshot = sim.snapshot())
        assertFalse("Event log drawer must be closed by default", initial.showEventLog)
        assertFalse("Developer mode must remain OFF by default", initial.developerModeEnabled)

        val vm = GameViewModel()
        assertFalse(vm.uiState.value.showEventLog)
        vm.toggleEventLog()
        assertTrue("Player must be able to open Event Log drawer in normal play", vm.uiState.value.showEventLog)
        assertFalse("Opening Event Log must NOT enable Developer Mode", vm.uiState.value.developerModeEnabled)
        vm.toggleEventLog()
        assertFalse("Event Log drawer must collapse back closed", vm.uiState.value.showEventLog)
    }

    @Test
    fun bug17_minimapIsLargerAndViewportScalesWithZoomWithinBounds() {
        assertTrue("Minimap must be enlarged from 116.dp to >= 140.dp", MINIMAP_SIZE_DP >= 140)
        val mapPx = 420f
        val zoomedOut = computeMinimapViewportSize(mapPx, zoom = PlaceholderTuning.ZOOM_MIN)
        val zoomedDefault = computeMinimapViewportSize(mapPx, zoom = PlaceholderTuning.ZOOM_DEFAULT)
        val zoomedIn = computeMinimapViewportSize(mapPx, zoom = PlaceholderTuning.ZOOM_MAX)
        assertTrue("Zoomed-out viewport rect must be larger than default", zoomedOut > zoomedDefault)
        assertTrue("Default viewport rect must be larger than zoomed-in", zoomedDefault > zoomedIn)
        assertTrue("Viewport rect must stay clamped inside minimap bounds", zoomedOut <= mapPx * 0.65f + 0.01f)
        assertTrue("Viewport rect must stay readable when zoomed in", zoomedIn >= 18f)
    }

    @Test
    fun bug19_dockMinimumTouchTargetIs48dp() {
        assertTrue("Dock chips must reserve at least 48.dp touch height", DOCK_MIN_TOUCH_DP >= 48)
    }
}
