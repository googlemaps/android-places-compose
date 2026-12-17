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
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.rule.GrantPermissionRule
import com.google.android.libraries.places.compose.demo.presentation.addresscompletion.AddressCompletionActivity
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
class AddressCompletionVisualTest : BaseVisualTest() {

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
    fun cuj12_addressCompletion_formAndToggledMapRenderCleanly() = runBlocking {
        ActivityScenario.launch(AddressCompletionActivity::class.java).use {
            composeRule.waitUntil(timeoutMillis = 5_000) {
                composeRule.onAllNodesWithText("Google Boulder", substring = true)
                    .fetchSemanticsNodes().isNotEmpty() ||
                    runCatching {
                        composeRule.onNodeWithTag("placesAutocompleteSearchField").fetchSemanticsNode()
                    }.isSuccess
            }

            composeRule.onNodeWithTag("placesAutocompleteSearchField").performTextInput("Boulder")
            composeRule.waitUntil(timeoutMillis = 5_000) {
                composeRule.onAllNodesWithText("Google Boulder")
                    .fetchSemanticsNodes().isNotEmpty()
            }
            composeRule.onNodeWithText("Google Boulder").performClick()

            composeRule.waitUntil(timeoutMillis = 5_000) {
                composeRule.onAllNodesWithText("Delivery information")
                    .fetchSemanticsNodes().isNotEmpty()
            }
            composeRule.onNodeWithContentDescription("Toggle map").performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithText("City").performScrollTo()
            composeRule.waitForIdle()
            waitForMapRendering(timeoutSeconds = 15)

            val screenshotBitmap = captureScreenshot("address_completion_map_toggled.png")
            val prompt = """
                Please act as a UI tester and analyze this screenshot of an Android application.
                Verify the following criteria:
                1. Confirm that the "Delivery information" address entry form fields are visible in the top half.
                2. Confirm that an embedded Google Map card with a close button and marker is visible
                   in the bottom half.
                3. Confirm that the layout is clean without clipped buttons, error banners, or crash dialogs.

                If all criteria are met, reply with "PASSED".
                If any criteria is not met, please detail the discrepancy.
            """.trimIndent()

            verifyScreenshotWithGoldenFallback(
                testName = "address_completion_map_toggled",
                screenshotBitmap = screenshotBitmap,
                prompt = prompt,
            )
        }
    }
}
