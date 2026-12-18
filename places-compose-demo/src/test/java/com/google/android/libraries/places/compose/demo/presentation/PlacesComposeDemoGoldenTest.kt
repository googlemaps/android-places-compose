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

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.LatLng
import com.google.android.libraries.places.compose.autocomplete.models.NearbyObject
import com.google.android.libraries.places.compose.autocomplete.models.geocoder.DisplayName
import com.google.android.libraries.places.compose.autocomplete.models.geocoder.Landmark
import com.google.android.libraries.places.compose.demo.presentation.components.GoogleMapContainer
import com.google.android.libraries.places.compose.demo.presentation.landmark.LandmarkPinUiModel
import com.google.android.libraries.places.compose.demo.presentation.landmark.NearbyLandmarksMap
import com.google.android.libraries.places.compose.demo.testing.ShadowBitmapDescriptorFactoryWithPinConfig
import com.google.maps.android.compose.MapProperties
import com.google.maps.android.compose.MapType
import com.google.maps.android.compose.TileOverlay
import com.google.maps.android.compose.rememberCameraPositionState
import com.google.maps.android.compose.rememberUpdatedMarkerState
import com.google.maps.android.robolectric.MapsRobolectricTestRunner
import com.google.maps.android.robolectric.getMapBlocking
import com.google.maps.android.robolectric.requireMapView
import com.google.maps.android.testing.golden.GoldenTileStrategy
import com.google.maps.android.testing.golden.assertMatchesGoldenBlocking
import com.google.maps.android.testing.golden.rememberGoldenTileProvider
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowLooper
import java.io.File

@RunWith(MapsRobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], shadows = [ShadowBitmapDescriptorFactoryWithPinConfig::class])
internal class PlacesComposeDemoGoldenTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val boulder = LatLng(40.0150, -105.2705)
    private val bangaloreUser = LatLng(12.9794404, 77.7179181)

    private val bangalorePins = listOf(
        LandmarkPinUiModel(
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
        ),
        LandmarkPinUiModel(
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
        ),
        LandmarkPinUiModel(
            landmark = NearbyObject.NearbyLandmark(
                Landmark(
                    displayName = DisplayName("en", "Phoenix Marketcity"),
                    placeId = "landmark_phoenix",
                    spatialRelationship = "DOWN_THE_ROAD",
                    straightLineDistanceMeters = 450.0,
                    travelDistanceMeters = 600.0,
                    types = listOf("shopping_mall"),
                ),
            ),
            latLng = LatLng(12.9781, 77.7165),
        ),
    )

    private fun moduleRootDir(): File =
        if (File("src/test/resources").exists()) File(".") else File("places-compose-demo")

    private fun goldenFile(fileName: String): File = File(moduleRootDir(), "src/test/resources/goldens/$fileName")

    private fun diffOutputDir(): File = File(moduleRootDir(), "build/reports/golden-diffs")

    @Test
    fun cuj7_googleMapContainer_boulderMarkerOverCoordinateGridMatchesGolden() {
        composeRule.setContent {
            MaterialTheme {
                GoogleMapContainer(
                    modifier = Modifier.size(320.dp),
                    header = { Text("Google Boulder") },
                    markerLatLng = boulder,
                    markerTitle = "Google Boulder",
                    markerSnippet = "1600 Pearl St, Boulder, CO",
                    mapProperties = MapProperties(mapType = MapType.NONE),
                    overlayContent = {
                        val tileProvider = rememberGoldenTileProvider(
                            strategy = GoldenTileStrategy.CoordinateGrid(),
                        )
                        TileOverlay(
                            tileProvider = tileProvider,
                            fadeIn = false,
                            zIndex = -1000f,
                        )
                    },
                )
            }
        }

        composeRule.waitForIdle()
        ShadowLooper.idleMainLooper()

        val map = composeRule.activity.window.decorView.requireMapView().getMapBlocking()
        map.moveCamera(CameraUpdateFactory.newLatLngZoom(boulder, 15f))
        map.assertMatchesGoldenBlocking(
            goldenFile = goldenFile("google_map_container_boulder.png"),
            maxDiffPercentage = 0.0,
            outputDir = diffOutputDir(),
        )
    }

    @Test
    fun cuj8_nearbyLandmarksMap_bangalorePinsOverSolidColorHashMatchesGolden() {
        composeRule.setContent {
            MaterialTheme {
                val cameraState = rememberCameraPositionState {
                    position = CameraPosition.fromLatLngZoom(bangaloreUser, 15f)
                }
                val userMarker = rememberUpdatedMarkerState(position = bangaloreUser)
                NearbyLandmarksMap(
                    cameraPositionState = cameraState,
                    userMarker = userMarker,
                    modifier = Modifier.size(320.dp),
                    selectedPlaceId = "landmark_ktpo",
                    onLandmarkSelected = {},
                    landmarkMarkers = bangalorePins,
                    mapProperties = MapProperties(mapType = MapType.NONE),
                    overlayContent = {
                        val tileProvider = rememberGoldenTileProvider(
                            strategy = GoldenTileStrategy.SolidColorHash(),
                        )
                        TileOverlay(
                            tileProvider = tileProvider,
                            fadeIn = false,
                            zIndex = -1000f,
                        )
                    },
                )
            }
        }

        composeRule.waitForIdle()
        ShadowLooper.idleMainLooper()

        val map = composeRule.activity.window.decorView.requireMapView().getMapBlocking()
        map.moveCamera(CameraUpdateFactory.newLatLngZoom(bangaloreUser, 15f))
        map.assertMatchesGoldenBlocking(
            goldenFile = goldenFile("nearby_landmarks_bangalore.png"),
            maxDiffPercentage = 0.0,
            outputDir = diffOutputDir(),
        )
    }

    @Test
    fun cuj9_nearbyLandmarksMap_zoom18CustomPillsOverCheckerboardMatchesGolden() {
        composeRule.setContent {
            MaterialTheme {
                val cameraState = rememberCameraPositionState {
                    position = CameraPosition.fromLatLngZoom(bangaloreUser, 18f)
                }
                val userMarker = rememberUpdatedMarkerState(position = bangaloreUser)
                NearbyLandmarksMap(
                    cameraPositionState = cameraState,
                    userMarker = userMarker,
                    modifier = Modifier.size(320.dp),
                    selectedPlaceId = "landmark_ktpo",
                    onLandmarkSelected = {},
                    landmarkMarkers = bangalorePins,
                    mapProperties = MapProperties(mapType = MapType.NONE),
                    overlayContent = {
                        val tileProvider = rememberGoldenTileProvider(
                            strategy = GoldenTileStrategy.Checkerboard(),
                        )
                        TileOverlay(
                            tileProvider = tileProvider,
                            fadeIn = false,
                            zIndex = -1000f,
                        )
                    },
                )
            }
        }

        composeRule.waitForIdle()
        ShadowLooper.idleMainLooper()

        val map = composeRule.activity.window.decorView.requireMapView().getMapBlocking()
        map.moveCamera(CameraUpdateFactory.newLatLngZoom(bangaloreUser, 18f))
        map.assertMatchesGoldenBlocking(
            goldenFile = goldenFile("nearby_landmarks_zoom18_pills.png"),
            maxDiffPercentage = 0.0,
            outputDir = diffOutputDir(),
        )
    }
}
