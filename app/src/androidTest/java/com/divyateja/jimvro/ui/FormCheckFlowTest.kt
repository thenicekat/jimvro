package com.divyateja.jimvro.ui

import android.Manifest
import android.os.Build
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.isEnabled
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.lifecycle.Lifecycle
import androidx.test.platform.app.InstrumentationRegistry
import com.divyateja.jimvro.domain.Movement
import com.divyateja.jimvro.domain.SetMetrics
import org.junit.Assert.assertEquals
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test

class FormCheckFlowTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    @Test fun bundledModelRunsWithoutKeyAndPauseEndsCheck() {
        assumeTrue(Build.MODEL.contains("sdk_gphone") && Build.VERSION.SDK_INT >= 28)
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        instrumentation.uiAutomation.grantRuntimePermission(
            instrumentation.targetContext.packageName, Manifest.permission.CAMERA,
        )
        rule.setContent { FormCheckDialog(Movement.SQUAT, "", { error("Key not needed") }, {}) }
        fun start() {
            rule.waitUntil(15_000) {
                rule.onAllNodes(hasText("Start form check") and isEnabled()).fetchSemanticsNodes().isNotEmpty()
            }
            rule.onNodeWithText("Start form check").performClick()
            // Emulator camera has no person. This cue requires a successful model inference.
            rule.waitUntil(20_000) {
                rule.onAllNodesWithText("Show one person from the side").fetchSemanticsNodes().isNotEmpty()
            }
        }
        start()
        rule.activityRule.scenario.moveToState(Lifecycle.State.CREATED)
        rule.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
        rule.onNodeWithText("Set summary").assertIsDisplayed()
        rule.onNodeWithText("Gemini review").assertDoesNotExist()
        rule.onNodeWithText("Check another set").performClick()
        start()
        rule.onNodeWithText("Finish check").performClick()
        rule.onNodeWithText("0 reps detected").assertIsDisplayed()
    }

    @Test fun summaryWaitsForExplicitReviewAndSendsOnlyMetrics() {
        val metrics = SetMetrics(4, 54, 161, 2)
        var requests = 0
        rule.setContent {
            FormSummary(Movement.CURL, metrics, "test-key", {}, {}, {}) { _, movement, summary ->
                assertEquals(Movement.CURL, movement)
                assertEquals(metrics, summary)
                requests++
                "Review complete"
            }
        }
        rule.onNodeWithText("4 reps detected").assertIsDisplayed()
        rule.onNodeWithText("Elbow range · 54°–161°").assertIsDisplayed()
        assertEquals(0, requests)
        rule.onNodeWithText("Review with Gemini").performScrollTo().performClick()
        rule.onNodeWithText("Review complete").performScrollTo().assertIsDisplayed()
        assertEquals(1, requests)
    }
}
