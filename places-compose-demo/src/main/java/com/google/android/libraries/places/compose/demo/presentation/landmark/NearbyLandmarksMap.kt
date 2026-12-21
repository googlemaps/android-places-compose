// Copyright 2024 Google LLC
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

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.GoogleMapOptions
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.PinConfig
import com.google.android.libraries.places.compose.demo.R
import com.google.maps.android.compose.AdvancedMarker
import com.google.maps.android.compose.CameraPositionState
import com.google.maps.android.compose.GoogleMap
import com.google.maps.android.compose.GoogleMapComposable
import com.google.maps.android.compose.MapProperties
import com.google.maps.android.compose.MarkerComposable
import com.google.maps.android.compose.MarkerState
import kotlinx.coroutines.CancellationException

@Composable
fun NearbyLandmarksMap(
    cameraPositionState: CameraPositionState,
    userMarker: MarkerState,
    modifier: Modifier = Modifier,
    onMapClick: (LatLng) -> Unit = {},
    selectedPlaceId: String?,
    onLandmarkSelected: (String?) -> Unit,
    landmarkMarkers: List<LandmarkPinUiModel>,
    mapTestTag: String = "google_map",
    mapProperties: MapProperties = MapProperties(),
    overlayContent:
    @Composable @GoogleMapComposable
    () -> Unit = {},
) {
    val mapId = stringResource(id = R.string.map_id)

    var showAsMarkers by remember { mutableStateOf(shouldRenderLandmarkPins(cameraPositionState.position.zoom)) }

    LaunchedEffect(cameraPositionState.position.zoom) {
        showAsMarkers = shouldRenderLandmarkPins(cameraPositionState.position.zoom)
    }

    val markerStates = remember(landmarkMarkers) {
        landmarkMarkers.associate { pin ->
            pin.landmark.placeId to MarkerState(position = pin.latLng)
        }
    }

    val droppedPinPinConfig = with(PinConfig.builder()) {
        setBackgroundColor(MaterialTheme.colorScheme.tertiaryContainer.toArgb())
        setBorderColor(MaterialTheme.colorScheme.onTertiaryContainer.toArgb())
        build()
    }

    val selectedPinPinConfig = with(PinConfig.builder()) {
        setBackgroundColor(MaterialTheme.colorScheme.secondaryContainer.toArgb())
        setBorderColor(MaterialTheme.colorScheme.onSecondaryContainer.toArgb())
        setGlyph(PinConfig.Glyph(MaterialTheme.colorScheme.onSecondaryContainer.toArgb()))
        build()
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .padding(16.dp),
    ) {
        GoogleMap(
            modifier = Modifier
                .fillMaxSize()
                .testTag(mapTestTag),
            cameraPositionState = cameraPositionState,
            properties = mapProperties,
            onMapClick = onMapClick,
            googleMapOptionsFactory = {
                GoogleMapOptions().mapId(mapId)
            },
        ) {
            AdvancedMarker(
                state = userMarker,
                zIndex = 2f,
            )
            key(landmarkMarkers) {
                if (showAsMarkers) {
                    landmarkMarkers.forEach { landmarkPin ->
                        val markerState = markerStates.getValue(landmarkPin.landmark.placeId)
                        val (pinConfig, zIndex) = if (landmarkPin.landmark.placeId == selectedPlaceId) {
                            selectedPinPinConfig to 5f
                        } else {
                            droppedPinPinConfig to 1f
                        }

                        AdvancedMarker(
                            state = markerState,
                            title = landmarkPin.landmark.name,
                            snippet = landmarkPin.landmark.spatialRelationship(),
                            zIndex = zIndex,
                            pinConfig = pinConfig,
                            onClick = {
                                onLandmarkSelected(landmarkPin.landmark.placeId)
                                false
                            },
                        )
                    }
                } else {
                    landmarkMarkers.forEach { landmarkPin ->
                        val nearbyObject = landmarkPin.landmark
                        val placeId = nearbyObject.placeId
                        val markerState = markerStates.getValue(placeId)

                        if (placeId == selectedPlaceId) {
                            MarkerComposable(
                                state = markerState,
                                zIndex = 5f,
                                onClick = {
                                    onLandmarkSelected(placeId)
                                    false
                                },
                            ) {
                                LandmarkMarker(
                                    nearbyObject.name,
                                    textColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                    borderColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                    backgroundColor = MaterialTheme.colorScheme.secondaryContainer,
                                )
                            }
                        } else {
                            MarkerComposable(
                                state = markerState,
                                zIndex = 1f,
                                onClick = {
                                    onLandmarkSelected(placeId)
                                    false
                                },
                            ) {
                                LandmarkMarker(nearbyObject.name)
                            }
                        }
                    }
                }
            }
            overlayContent()
        }

        LaunchedEffect(selectedPlaceId, markerStates) {
            landmarkMarkers.forEach { landmarkPin ->
                val markerState = markerStates[landmarkPin.landmark.placeId] ?: return@forEach
                if (landmarkPin.landmark.placeId == selectedPlaceId) {
                    try {
                        cameraPositionState.animate(
                            update = CameraUpdateFactory.newLatLng(markerState.position),
                        )
                    } catch (e: CancellationException) {
                        throw e
                    } catch (_: Exception) {
                        // Fall back to snapping position when animate() runs without an attached native map (e.g., Robolectric).
                        cameraPositionState.position = CameraPosition.fromLatLngZoom(
                            markerState.position,
                            cameraPositionState.position.zoom,
                        )
                    }
                    markerState.showInfoWindow()
                } else {
                    markerState.hideInfoWindow()
                }
            }
        }
    }
}
