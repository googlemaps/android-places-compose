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
package com.google.android.libraries.places.compose.demo.presentation.components

import android.text.SpannableString
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.model.LatLng
import com.google.android.libraries.places.compose.autocomplete.models.AutocompletePlace
import com.google.android.libraries.places.compose.demo.presentation.autocomplete.AutocompleteDemo
import com.google.android.libraries.places.compose.demo.presentation.autocomplete.AutocompleteViewState
import com.google.maps.android.robolectric.MapsRobolectricTestRunner
import com.google.maps.android.robolectric.clickMap
import com.google.maps.android.robolectric.findMapView
import com.google.maps.android.robolectric.getMapBlocking
import com.google.maps.android.robolectric.powerassert.assertMap
import com.google.maps.android.robolectric.powerassert.distanceTo
import com.google.maps.android.robolectric.powerassert.hasMarker
import com.google.maps.android.robolectric.powerassert.meters
import com.google.maps.android.robolectric.requireMapView
import com.google.maps.android.robolectric.truth.GoogleMapSubject.Companion.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowLooper
import com.google.android.libraries.places.compose.autocomplete.data.meters as autocompleteMeters
import com.google.maps.android.robolectric.truth.meters as truthMeters

@RunWith(MapsRobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34])
internal class GoogleMapContainerRobolectricTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val boulder = LatLng(40.0150, -105.2705)

    @Test
    fun cuj1_autocompleteDemo_selectedPlaceRendersMapCentersCameraAndPlacesMarker() {
        val selectedPlace = AutocompletePlace(
            placeId = "place_boulder",
            primaryText = SpannableString("Google Boulder"),
            secondaryText = SpannableString("1600 Pearl St, Boulder, CO"),
            distance = 350.autocompleteMeters,
            latLng = boulder,
        )

        composeRule.setContent {
            MaterialTheme {
                AutocompleteDemo(
                    autocompleteViewState = AutocompleteViewState(selectedPlace = selectedPlace),
                    location = boulder,
                    showMap = true,
                    locationLabel = "Boulder, CO",
                    onQueryChanged = {},
                    onPlaceSelected = {},
                    onMapCloseClick = {},
                    onMapClick = {},
                )
            }
        }

        composeRule.waitForIdle()
        ShadowLooper.idleMainLooper()

        composeRule.onNodeWithTag("google_map").assertExists().assertIsDisplayed()

        val map = composeRule.activity.window.decorView.requireMapView().getMapBlocking()
        assertThat(map)
            .isCenteredOn(boulder, tolerance = 5.truthMeters)
            .hasZoom(15f)
            .hasMarkerCount(1)
            .hasMarkerWithTitle("Google Boulder")

        map.assertMap(
            (map.cameraPosition.target distanceTo boulder) <= 5.meters &&
                map.hasMarker(title = "Google Boulder"),
        )
    }

    @Test
    fun cuj2_googleMapContainer_mapClickFiresCallbackAndCloseButtonUnmountsMap() {
        var showMap by mutableStateOf(true)
        var clickedLatLng: LatLng? = null

        composeRule.setContent {
            MaterialTheme {
                if (showMap) {
                    GoogleMapContainer(
                        modifier = Modifier.fillMaxSize(),
                        markerLatLng = boulder,
                        markerTitle = "Google Boulder",
                        onMapClick = { clickedLatLng = it },
                        onMapCloseClick = { showMap = false },
                    )
                }
            }
        }

        composeRule.waitForIdle()
        ShadowLooper.idleMainLooper()

        val map = composeRule.activity.window.decorView.requireMapView().getMapBlocking()
        val tapTarget = LatLng(37.7749, -122.4194)
        map.clickMap(tapTarget)
        assert(clickedLatLng == tapTarget)

        composeRule.onNodeWithContentDescription("Close the map").performClick()
        composeRule.waitForIdle()
        ShadowLooper.idleMainLooper()

        assert(!showMap)
        assert(composeRule.activity.window.decorView.findMapView() == null)
    }

    @Test
    fun cuj6_edgeCases_nullMarkerHidesMapAndBoundaryCoordinatesProjectWithoutNan() {
        var markerLocation by mutableStateOf<LatLng?>(null)

        composeRule.setContent {
            MaterialTheme {
                GoogleMapContainer(
                    modifier = Modifier.fillMaxSize(),
                    markerLatLng = markerLocation,
                    markerTitle = "Boundary Pin",
                )
            }
        }

        composeRule.waitForIdle()
        assert(composeRule.activity.window.decorView.findMapView() == null)

        val antimeridian = LatLng(0.0, 180.0)
        markerLocation = antimeridian
        composeRule.waitForIdle()
        ShadowLooper.idleMainLooper()

        val map = composeRule.activity.window.decorView.requireMapView().getMapBlocking()
        val antimeridianPoint = map.projection.toScreenLocation(antimeridian)
        assert(antimeridianPoint.x >= 0 && antimeridianPoint.y >= 0)

        val nearPole = LatLng(85.0, -180.0)
        map.moveCamera(CameraUpdateFactory.newLatLngZoom(nearPole, 4f))
        val polePoint = map.projection.toScreenLocation(nearPole)
        assertThat(map).isCenteredOn(nearPole, tolerance = 50.meters)
        assert(polePoint.x >= 0 && polePoint.y >= 0)
    }
}
