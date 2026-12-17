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

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ActivityScenario
import com.google.android.libraries.places.compose.demo.presentation.addresscompletion.AddressCompletionActivity
import com.google.android.libraries.places.compose.demo.presentation.autocomplete.AutocompleteActivity
import com.google.android.libraries.places.compose.demo.presentation.landmark.LandmarkSelectionActivity
import com.google.android.libraries.places.compose.demo.testing.ShadowBitmapDescriptorFactoryWithPinConfig
import com.google.android.libraries.places.compose.demo.testing.TestLocations
import com.google.maps.android.robolectric.MapsRobolectricTestRunner
import com.google.maps.android.robolectric.getMapBlocking
import com.google.maps.android.robolectric.requireMapView
import com.google.maps.android.robolectric.truth.GoogleMapSubject.Companion.assertThat
import com.google.maps.android.robolectric.truth.meters
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.android.testing.HiltTestApplication
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowLooper

@HiltAndroidTest
@RunWith(MapsRobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(
    sdk = [34],
    application = HiltTestApplication::class,
    shadows = [ShadowBitmapDescriptorFactoryWithPinConfig::class],
)
internal class ProductionActivitiesIntegrationTest {

    @get:Rule(order = 0)
    val hiltRule = HiltAndroidRule(this)

    @get:Rule(order = 1)
    val composeRule = createEmptyComposeRule()

    @Before
    fun setUp() {
        hiltRule.inject()
    }

    @Test
    fun cuj5_autocompleteActivity_hostsDisplayedGoogleMapInProductionUi() {
        ActivityScenario.launch(AutocompleteActivity::class.java).use { scenario ->
            composeRule.onNodeWithText("Use Mock Location Instead").performClick()
            composeRule.onNodeWithContentDescription("Toggle map").performClick()
            composeRule.waitForIdle()
            ShadowLooper.idleMainLooper()

            composeRule.onNodeWithTag("google_map").assertExists().assertIsDisplayed()
            scenario.onActivity { activity ->
                val map = activity.window.decorView.requireMapView().getMapBlocking()
                assertThat(map)
                    .isCenteredOn(TestLocations.boulder, tolerance = 50.meters)
                    .hasZoom(15f)
                    .hasMarkerCount(1)
            }
        }
    }

    @Test
    fun cuj5_landmarkSelectionActivity_hostsDisplayedGoogleMapInProductionUi() {
        ActivityScenario.launch(LandmarkSelectionActivity::class.java).use { scenario ->
            composeRule.onNodeWithText("Use Mock Location Instead").performClick()
            composeRule.waitForIdle()
            ShadowLooper.idleMainLooper()

            composeRule.onNodeWithTag("google_map").assertExists().assertIsDisplayed()
            scenario.onActivity { activity ->
                val map = activity.window.decorView.requireMapView().getMapBlocking()
                assertThat(map)
                    .isCenteredOn(TestLocations.boulder, tolerance = 50.meters)
                    .hasZoom(15f)
                    .hasMarkerCount(6)
            }
        }
    }

    @Test
    fun cuj5_addressCompletionActivity_hostsDisplayedGoogleMapInProductionUi() {
        ActivityScenario.launch(AddressCompletionActivity::class.java).use { scenario ->
            composeRule.onNodeWithText("Use Mock Location Instead").performClick()
            composeRule.onNodeWithContentDescription("Toggle map").performClick()
            composeRule.waitForIdle()
            ShadowLooper.idleMainLooper()

            composeRule.onNodeWithTag("google_map").assertExists().assertIsDisplayed()
            scenario.onActivity { activity ->
                val map = activity.window.decorView.requireMapView().getMapBlocking()
                assertThat(map)
                    .isCenteredOn(TestLocations.boulder, tolerance = 50.meters)
                    .hasZoom(15f)
                    .hasMarkerCount(1)
            }
        }
    }
}
