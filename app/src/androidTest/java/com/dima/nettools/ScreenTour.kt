package com.dima.nettools

import android.graphics.Bitmap
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.accessibility.enableAccessibilityChecks
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.services.storage.TestStorage
import com.dima.nettools.settings.ThemeMode
import com.dima.nettools.ui.MainActivity
import kotlinx.coroutines.runBlocking
import org.junit.Before
import org.junit.FixMethodOrder
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.MethodSorters

/**
 * Walks every screen with Accessibility Test Framework checks on (touch targets, labels, contrast)
 * and saves a screenshot of each, in light and dark.
 *
 * Run: ./gradlew :app:pixel6Api34DebugAndroidTest
 * Screenshots: app/build/outputs/managed_device_android_test_additional_output/
 */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
@FixMethodOrder(MethodSorters.NAME_ASCENDING)
class ScreenTour {
    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    @Before
    fun setUp() {
        compose.enableAccessibilityChecks()
    }

    private fun theme(mode: ThemeMode) {
        runBlocking { AppContainer.settings.setThemeMode(mode) }
        compose.waitForIdle()
    }

    private fun shot(name: String) {
        compose.waitForIdle()
        val bitmap = InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot() ?: return
        TestStorage().openOutputFile("screenshots/$name.png").use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun openTool(title: String) {
        compose.onAllNodesWithText(title).onFirst().performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithText("Run").fetchSemanticsNodes().isNotEmpty() }
    }

    private fun run(target: String?) {
        if (target != null) compose.onAllNodes(hasSetTextAction()).onFirst().performTextReplacement(target)
        compose.onNodeWithText("Run").performClick()
        compose.waitUntil(60_000) { compose.onAllNodes(hasText("Done")).fetchSemanticsNodes().isNotEmpty() }
    }

    private fun back() {
        compose.onNodeWithContentDescription("Back").performClick()
        compose.waitForIdle()
    }

    @Test
    fun a_lightTour() {
        theme(ThemeMode.Light)
        shot("01-home-light")

        openTool("Ping")
        run("1.1.1.1")
        shot("02-ping-light")
        compose.onNodeWithContentDescription("Save to favorites").performClick()
        compose.onNodeWithText("Options", substring = true).performClick()
        shot("03-ping-options-light")
        back()

        openTool("Traceroute")
        run("1.1.1.1")
        shot("04-traceroute-light")
        back()

        openTool("DNS")
        compose.onNodeWithText("MX").performClick()
        run("gmail.com")
        shot("05-dns-light")
        back()

        openTool("HTTP")
        run("https://example.com")
        shot("06-http-light")
        back()

        openTool("Network info")
        run(null)
        shot("07-netinfo-light")
        back()

        shot("08-home-recent-light")
        compose.onNodeWithText("History").performClick()
        shot("09-history-light")
        compose.onNodeWithText("Favorites").performClick()
        shot("10-favorites-light")
        compose.onNodeWithText("Settings").performClick()
        shot("11-settings-light")
    }

    @Test
    fun b_darkTour() {
        theme(ThemeMode.Dark)
        shot("12-home-dark")
        openTool("Ping")
        run("1.1.1.1")
        shot("13-ping-dark")
        back()
        compose.onNodeWithText("History").performClick()
        shot("14-history-dark")
        compose.onNodeWithText("Settings").performClick()
        shot("15-settings-dark")
        theme(ThemeMode.Light)
    }
}
