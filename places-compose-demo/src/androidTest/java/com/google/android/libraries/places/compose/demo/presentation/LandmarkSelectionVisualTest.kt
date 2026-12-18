// Copyright 2026 Google LLC
//
// Licensed under the Apache License, Version 2.0 (the "License");
// you may not use this file except in compliance with the License.
// You may obtain a copy of the License at
//
//      http://www.apache.org/licenses/LICENSE-2.0
//
// Unless required by applicable law or agreed to in writing, software
// distributed under the License is distributed on an "AS IS" BASIS,
// WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
// See the License for the specific language governing permissions and
// limitations under the License.
package com.google.android.libraries.places.compose.demo.presentation

import android.Manifest
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.rule.GrantPermissionRule
import com.google.android.libraries.places.compose.demo.presentation.landmark.LandmarkSelectionActivity
import com.google.maps.android.testing.visual.BaseVisualTest
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import kotlinx.coroutines.runBlocking
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@HiltAndroidTest
@RunWith(AndroidJUnit4::class)
class LandmarkSelectionVisualTest : BaseVisualTest() {

    @get:Rule(order = 0)
    val hiltRule = HiltAndroidRule(this)

    @get:Rule(order = 1)
    val permissionRule: GrantPermissionRule = GrantPermissionRule.grant(
        Manifest.permission.ACCESS_FINE_LOCATION,
        Manifest.permission.ACCESS_COARSE_LOCATION,
    )

    @get:Rule(order = 2)
    val composeRule = createEmptyComposeRule()

    @Before
    fun setUp() {
        hiltRule.inject()
    }

    @Test
    fun cuj10_landmarkSelection_bangalorePinsAndIndiaFormRenderCleanly() = runBlocking {
        ActivityScenario.launch(LandmarkSelectionActivity::class.java).use {
            composeRule.waitUntil(timeoutMillis = 5_000) {
                composeRule.onAllNodesWithText("Try Bangalore, India (KTPO)")
                    .fetchSemanticsNodes().isNotEmpty()
            }
            composeRule.onNodeWithText("Try Bangalore, India (KTPO)")
                .performScrollTo()
                .performClick()

            composeRule.waitUntil(timeoutMillis = 10_000) {
                composeRule.onAllNodesWithText("nearby landmarks", substring = true)
                    .fetchSemanticsNodes().isNotEmpty()
            }
            composeRule.waitForIdle()
            waitForMapRendering(timeoutSeconds = 15)

            val screenshotBitmap = captureScreenshot("landmark_selection_bangalore.png")
            val prompt = """
                Please act as a UI tester and analyze this screenshot of an Android application.
                Verify the following criteria:
                1. Confirm that the top app bar displays "Landmark selector".
                2. Confirm that a Google Map surface with marker pins is rendered cleanly in the upper card.
                3. Confirm that a "nearby landmarks" banner and an India address form are visible below the map.
                4. Confirm that the interface renders cleanly without error banners, crash dialogs, or ANRs.

                If all criteria are met, reply with "PASSED".
                If any criteria is not met, please detail the discrepancy.
            """.trimIndent()

            verifyScreenshotWithGoldenFallback(
                testName = "landmark_selection_bangalore",
                screenshotBitmap = screenshotBitmap,
                prompt = prompt,
            )
        }
    }
}
