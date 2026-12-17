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
package com.google.android.libraries.places.compose.demo.presentation.landmark

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.model.LatLng
import com.google.android.libraries.places.api.model.Place
import com.google.android.libraries.places.compose.autocomplete.models.NearbyObject
import com.google.android.libraries.places.compose.autocomplete.models.geocoder.DisplayName
import com.google.android.libraries.places.compose.autocomplete.models.geocoder.Landmark
import com.google.android.libraries.places.compose.demo.presentation.landmark.addresshandlers.`in`.IndiaDisplayAddress
import com.google.android.libraries.places.compose.demo.testing.ShadowBitmapDescriptorFactoryWithPinConfig
import com.google.maps.android.compose.rememberCameraPositionState
import com.google.maps.android.compose.rememberUpdatedMarkerState
import com.google.maps.android.robolectric.MapsRobolectricTestRunner
import com.google.maps.android.robolectric.clickMarker
import com.google.maps.android.robolectric.getMapBlocking
import com.google.maps.android.robolectric.markerWithTitle
import com.google.maps.android.robolectric.requireMapView
import com.google.maps.android.robolectric.simulateUserCameraMove
import com.google.maps.android.robolectric.truth.GoogleMapSubject.Companion.assertThat
import com.google.maps.android.robolectric.truth.meters
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowLooper
import com.google.common.truth.Truth.assertThat as truthAssertThat

@RunWith(MapsRobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], shadows = [ShadowBitmapDescriptorFactoryWithPinConfig::class])
internal class NearbyLandmarksMapRobolectricTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val bangaloreUser = LatLng(12.9794404, 77.7179181)
    private val ktpoPin = LandmarkPinUiModel(
        landmark = NearbyObject.NearbyLandmark(
            Landmark(
                displayName = DisplayName("en", "KTPO Convention Centre"),
                placeId = "landmark_ktpo",
                spatialRelationship = "BESIDE",
                straightLineDistanceMeters = 80.0,
                travelDistanceMeters = 120.0,
                types = listOf("point_of_interest"),
            ),
        ),
        latLng = LatLng(12.9802, 77.7186),
    )
    private val whitefieldPin = LandmarkPinUiModel(
        landmark = NearbyObject.NearbyLandmark(
            Landmark(
                displayName = DisplayName("en", "Whitefield Metro Station"),
                placeId = "landmark_whitefield",
                spatialRelationship = "NEAR",
                straightLineDistanceMeters = 250.0,
                travelDistanceMeters = 320.0,
                types = listOf("transit_station"),
            ),
        ),
        latLng = LatLng(12.9809, 77.7212),
    )

    @Test
    fun cuj3_landmarkSelectionContent_populatesMarkersAndEnforcesSingleActiveInfoWindow() {
        val pins = listOf(ktpoPin, whitefieldPin)
        val nearbyPlaces = pins.map { pin ->
            pin.landmark to Place.builder().setId(pin.landmark.placeId).setLocation(pin.latLng).build()
        }

        composeRule.setContent {
            MaterialTheme {
                val userMarker = rememberUpdatedMarkerState(position = bangaloreUser)
                LandmarkSelectionContent(
                    modifier = Modifier.fillMaxSize(),
                    userLocation = bangaloreUser,
                    userMarker = userMarker,
                    nearbyObjectsWithLocations = nearbyPlaces,
                    landmarkMarkers = pins,
                    address = IndiaDisplayAddress(
                        streetAddress = "Whitefield Main Rd",
                        city = "Bengaluru",
                        state = "Karnataka",
                        pinCode = "560066",
                        country = "India",
                    ),
                    showMap = true,
                    onMapClicked = {},
                )
            }
        }

        composeRule.waitForIdle()
        ShadowLooper.idleMainLooper()

        composeRule.onNodeWithTag("google_map").assertExists().assertIsDisplayed()

        val map = composeRule.activity.window.decorView.requireMapView().getMapBlocking()
        assertThat(map).hasMarkerCount(3)

        map.clickMarker("KTPO Convention Centre")
        composeRule.waitForIdle()
        ShadowLooper.idleMainLooper()

        assertThat(map).hasActiveInfoWindowWithTitle("KTPO Convention Centre")

        map.clickMarker("Whitefield Metro Station")
        composeRule.waitForIdle()
        ShadowLooper.idleMainLooper()

        assertThat(map).hasActiveInfoWindowWithTitle("Whitefield Metro Station")
        val firstMarker = requireNotNull(map.markerWithTitle("KTPO Convention Centre"))
        truthAssertThat(firstMarker.isInfoWindowShown).isFalse()
    }

    @Test
    fun cuj4_nearbyLandmarksMap_switchesZoomThresholdAndHandlesUserGesturePan() {
        val pins = listOf(ktpoPin, whitefieldPin)
        var selectedPlaceId by mutableStateOf<String?>(ktpoPin.landmark.placeId)

        composeRule.setContent {
            MaterialTheme {
                val cameraState = rememberCameraPositionState()
                val userMarker = rememberUpdatedMarkerState(position = bangaloreUser)
                NearbyLandmarksMap(
                    cameraPositionState = cameraState,
                    userMarker = userMarker,
                    modifier = Modifier.fillMaxSize(),
                    selectedPlaceId = selectedPlaceId,
                    onLandmarkSelected = { selectedPlaceId = it },
                    landmarkMarkers = pins,
                )
            }
        }

        composeRule.waitForIdle()
        ShadowLooper.idleMainLooper()

        val map = composeRule.activity.window.decorView.requireMapView().getMapBlocking()

        map.moveCamera(CameraUpdateFactory.newLatLngZoom(bangaloreUser, 16.5f))
        composeRule.waitForIdle()
        ShadowLooper.idleMainLooper()
        truthAssertThat(shouldRenderLandmarkPins(map.cameraPosition.zoom)).isTrue()
        assertThat(map).hasMarkerCount(3)
        truthAssertThat(map.markerWithTitle("KTPO Convention Centre")).isNotNull()
        truthAssertThat(map.markerWithTitle("Whitefield Metro Station")).isNotNull()

        map.clickMarker("Whitefield Metro Station")
        composeRule.waitForIdle()
        ShadowLooper.idleMainLooper()
        truthAssertThat(selectedPlaceId).isEqualTo(whitefieldPin.landmark.placeId)

        map.moveCamera(CameraUpdateFactory.newLatLngZoom(bangaloreUser, 17.5f))
        composeRule.waitForIdle()
        ShadowLooper.idleMainLooper()
        truthAssertThat(shouldRenderLandmarkPins(map.cameraPosition.zoom)).isFalse()
        assertThat(map).hasMarkerCount(3)
        truthAssertThat(map.markerWithTitle("KTPO Convention Centre")).isNull()
        truthAssertThat(map.markerWithTitle("Whitefield Metro Station")).isNull()

        val panTarget = LatLng(12.9820, 77.7200)
        map.simulateUserCameraMove(panTarget, 15f)
        composeRule.waitForIdle()
        ShadowLooper.idleMainLooper()

        assertThat(map)
            .isCenteredOn(panTarget, tolerance = 5.meters)
            .hasMarkerCount(3)
    }

    @Test
    fun cuj6_emptyLandmarksList_rendersOnlyUserMarker() {
        composeRule.setContent {
            MaterialTheme {
                val cameraState = rememberCameraPositionState()
                val userMarker = rememberUpdatedMarkerState(position = bangaloreUser)
                NearbyLandmarksMap(
                    cameraPositionState = cameraState,
                    userMarker = userMarker,
                    modifier = Modifier.fillMaxSize(),
                    selectedPlaceId = null,
                    onLandmarkSelected = {},
                    landmarkMarkers = emptyList(),
                )
            }
        }

        composeRule.waitForIdle()
        ShadowLooper.idleMainLooper()

        val map = composeRule.activity.window.decorView.requireMapView().getMapBlocking()
        assertThat(map).hasMarkerCount(1)
    }

    @Test
    fun shouldRenderLandmarkPins_switchesAtZoomThreshold17() {
        truthAssertThat(shouldRenderLandmarkPins(15.0f)).isTrue()
        truthAssertThat(shouldRenderLandmarkPins(16.99f)).isTrue()
        truthAssertThat(shouldRenderLandmarkPins(17.0f)).isFalse()
        truthAssertThat(shouldRenderLandmarkPins(18.5f)).isFalse()
    }
}
