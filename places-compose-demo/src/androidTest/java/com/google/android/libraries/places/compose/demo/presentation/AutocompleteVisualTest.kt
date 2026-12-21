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
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.rule.GrantPermissionRule
import com.google.android.libraries.places.compose.demo.presentation.autocomplete.AutocompleteActivity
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
class AutocompleteVisualTest : BaseVisualTest() {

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
    fun cuj11_autocomplete_selectedPredictionDisplaysMapCardCleanly() = runBlocking {
        ActivityScenario.launch(AutocompleteActivity::class.java).use {
            composeRule.waitUntil(timeoutMillis = 5_000) {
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
            composeRule.waitForIdle()
            waitForMapRendering(timeoutSeconds = 15)

            val screenshotBitmap = captureScreenshot("autocomplete_selected_map.png")
            val prompt = """
                Please act as a UI tester and analyze this screenshot of an Android application.
                Verify the following criteria:
                1. Confirm that the autocomplete search field is populated with place suggestions.
                2. Confirm that the map card header displays the selected place name and address ("Google Boulder").
                3. Confirm that a Google Map surface and marker pin are visible without overlapping controls
                   or crash dialogs.

                If all criteria are met, reply with "PASSED".
                If any criteria is not met, please detail the discrepancy.
            """.trimIndent()

            verifyScreenshotWithGoldenFallback(
                testName = "autocomplete_selected_map",
                screenshotBitmap = screenshotBitmap,
                prompt = prompt,
            )
        }
    }
}
