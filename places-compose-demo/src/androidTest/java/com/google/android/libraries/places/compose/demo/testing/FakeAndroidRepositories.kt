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
package com.google.android.libraries.places.compose.demo.testing

import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.tasks.Tasks
import com.google.android.libraries.places.api.model.AddressComponents
import com.google.android.libraries.places.api.model.AutocompletePrediction
import com.google.android.libraries.places.api.model.Place
import com.google.android.libraries.places.api.net.FindAutocompletePredictionsResponse
import com.google.android.libraries.places.api.net.PlacesClient
import com.google.android.libraries.places.compose.autocomplete.models.geocoder.AddressComponent
import com.google.android.libraries.places.compose.autocomplete.models.geocoder.AddressDescriptor
import com.google.android.libraries.places.compose.autocomplete.models.geocoder.AddressDto
import com.google.android.libraries.places.compose.autocomplete.models.geocoder.Area
import com.google.android.libraries.places.compose.autocomplete.models.geocoder.DisplayName
import com.google.android.libraries.places.compose.autocomplete.models.geocoder.Geometry
import com.google.android.libraries.places.compose.autocomplete.models.geocoder.Landmark
import com.google.android.libraries.places.compose.autocomplete.models.geocoder.Location
import com.google.android.libraries.places.compose.autocomplete.models.geocoder.PlusCode
import com.google.android.libraries.places.compose.autocomplete.models.geocoder.ReverseGeocodingResponse
import com.google.android.libraries.places.compose.autocomplete.models.geocoder.Viewport
import com.google.android.libraries.places.compose.demo.data.repositories.ApiKeyProvider
import com.google.android.libraries.places.compose.demo.data.repositories.CompositeLocation
import com.google.android.libraries.places.compose.demo.data.repositories.GeocoderRepository
import com.google.android.libraries.places.compose.demo.data.repositories.MergedLocationRepository
import com.google.android.libraries.places.compose.demo.data.repositories.MockLocationRepository
import com.google.android.libraries.places.compose.demo.data.repositories.PlaceRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.lang.reflect.Proxy

internal object AndroidTestLocations {
    val boulder = LatLng(40.0150, -105.2705)
    val bangaloreKtpo = LatLng(12.9794404, 77.7179181)
    val whitefieldMetro = LatLng(12.9809, 77.7212)
}

internal class FakeAndroidApiKeyProvider : ApiKeyProvider {
    override val mapsApiKey: String = "TEST_MAPS_API_KEY"
    override val placesApiKey: String = "TEST_PLACES_API_KEY"
}

internal class FakeAndroidPlaceRepository : PlaceRepository {
    private val boulderPlace = buildUsPlace(
        id = "place_boulder",
        latLng = AndroidTestLocations.boulder,
        formattedAddress = "1600 Pearl St, Boulder, CO 80302, USA",
    )

    private val placesById: Map<String, Place> = mapOf(
        "place_boulder" to boulderPlace,
        "landmark_ktpo" to Place.builder()
            .setId("landmark_ktpo")
            .setLocation(AndroidTestLocations.bangaloreKtpo)
            .build(),
        "landmark_whitefield" to Place.builder()
            .setId("landmark_whitefield")
            .setLocation(AndroidTestLocations.whitefieldMetro)
            .build(),
    )

    override suspend fun getPlaceLatLng(placeId: String): Pair<String, Place> =
        placeId to (placesById[placeId] ?: boulderPlace)

    override suspend fun getPlaceAddress(placeId: String): Place = placesById[placeId] ?: boulderPlace
}

internal class FakeAndroidGeocoderRepository : GeocoderRepository {

    override suspend fun reverseGeocode(latLng: LatLng, includeAddressDescriptors: Boolean): ReverseGeocodingResponse =
        if (latLng.longitude > 70.0) {
            buildIndiaResponse()
        } else {
            buildUsResponse()
        }

    private fun buildUsResponse(): ReverseGeocodingResponse = ReverseGeocodingResponse(
        status = "OK",
        addressDescriptor = null,
        plusCode = PlusCode("85GP2P8H+2Q", "Boulder, CO"),
        addresses = listOf(
            AddressDto(
                addressComponents = listOf(
                    AddressComponent("1600", "1600", listOf("street_number")),
                    AddressComponent("Pearl St", "Pearl St", listOf("route")),
                    AddressComponent("Boulder", "Boulder", listOf("locality", "political")),
                    AddressComponent("Colorado", "CO", listOf("administrative_area_level_1", "political")),
                    AddressComponent("80302", "80302", listOf("postal_code")),
                    AddressComponent("United States", "US", listOf("country", "political")),
                ),
                formattedAddress = "1600 Pearl St, Boulder, CO 80302, USA",
                geometry = Geometry(
                    location = Location(AndroidTestLocations.boulder.latitude, AndroidTestLocations.boulder.longitude),
                    locationType = "ROOFTOP",
                    viewport = Viewport(
                        northeast = Location(40.016, -105.269),
                        southwest = Location(40.014, -105.271),
                    ),
                    bounds = null,
                ),
                placeId = "place_boulder",
                plusCode = PlusCode("85GP2P8H+2Q", "Boulder, CO"),
                types = listOf("street_address"),
            ),
        ),
    )

    private fun buildIndiaResponse(): ReverseGeocodingResponse = ReverseGeocodingResponse(
        status = "OK",
        addressDescriptor = AddressDescriptor(
            areas = listOf(
                Area(
                    containment = "WITHIN",
                    displayName = DisplayName("en", "Whitefield"),
                    placeId = "area_whitefield",
                ),
            ),
            landmarks = listOf(
                Landmark(
                    displayName = DisplayName("en", "KTPO Convention Centre"),
                    placeId = "landmark_ktpo",
                    spatialRelationship = "BESIDE",
                    straightLineDistanceMeters = 80.0,
                    travelDistanceMeters = 120.0,
                    types = listOf("point_of_interest"),
                ),
                Landmark(
                    displayName = DisplayName("en", "Whitefield Metro Station"),
                    placeId = "landmark_whitefield",
                    spatialRelationship = "NEAR",
                    straightLineDistanceMeters = 250.0,
                    travelDistanceMeters = 320.0,
                    types = listOf("transit_station"),
                ),
            ),
        ),
        plusCode = PlusCode("7J4VXPJ9+Q5", "Bengaluru, Karnataka, India"),
        addresses = listOf(
            AddressDto(
                addressComponents = listOf(
                    AddressComponent(
                        "Whitefield Industrial Area",
                        "Whitefield",
                        listOf("sublocality_level_1", "political"),
                    ),
                    AddressComponent("Bengaluru", "Bengaluru", listOf("locality", "political")),
                    AddressComponent("Karnataka", "KA", listOf("administrative_area_level_1", "political")),
                    AddressComponent("560066", "560066", listOf("postal_code")),
                    AddressComponent("India", "IN", listOf("country", "political")),
                ),
                formattedAddress = "KTPO, Whitefield, Bengaluru, Karnataka 560066, India",
                geometry = Geometry(
                    location = Location(
                        AndroidTestLocations.bangaloreKtpo.latitude,
                        AndroidTestLocations.bangaloreKtpo.longitude,
                    ),
                    locationType = "ROOFTOP",
                    viewport = Viewport(
                        northeast = Location(12.981, 77.719),
                        southwest = Location(12.978, 77.716),
                    ),
                    bounds = null,
                ),
                placeId = "landmark_ktpo",
                plusCode = PlusCode("7J4VXPJ9+Q5", "Bengaluru, Karnataka, India"),
                types = listOf("point_of_interest"),
            ),
        ),
    )
}

internal class FakeAndroidMergedLocationRepository : MergedLocationRepository {
    private val _location = MutableStateFlow(
        CompositeLocation(
            latLng = AndroidTestLocations.boulder,
            label = "Boulder, CO",
            isMockLocation = true,
        ),
    )
    override val location: Flow<CompositeLocation> = _location.asStateFlow()

    private var mockIndex = 0
    private var useMockLocation = true

    override fun nextMockLocation(): String {
        if (!useMockLocation) {
            useMockLocation = true
        } else {
            mockIndex = (mockIndex + 1) % MockLocationRepository.mockLocations.size
        }
        val (label, latLng) = MockLocationRepository.mockLocations[mockIndex]
        _location.value = CompositeLocation(latLng = latLng, label = label, isMockLocation = true)
        return label
    }

    override fun useSystemLocation() {
        useMockLocation = false
        _location.value = _location.value.copy(label = "Current Location", isMockLocation = false)
    }

    override fun setMockLocation(latLng: LatLng) {
        useMockLocation = true
        _location.value = CompositeLocation(
            latLng = latLng,
            label = "User selected",
            isMockLocation = true,
        )
    }
}

internal fun createFakeAndroidPlacesClient(): PlacesClient {
    val prediction = AutocompletePrediction.builder("place_boulder")
        .setPrimaryText("Google Boulder")
        .setSecondaryText("1600 Pearl St, Boulder, CO")
        .setFullText("Google Boulder, 1600 Pearl St, Boulder, CO")
        .setDistanceMeters(350)
        .build()

    return Proxy.newProxyInstance(
        PlacesClient::class.java.classLoader,
        arrayOf(PlacesClient::class.java),
    ) { proxy, method, args ->
        when (method.name) {
            "toString" -> "FakeAndroidPlacesClient"

            "hashCode" -> System.identityHashCode(proxy)

            "equals" -> proxy === args?.firstOrNull()

            "findAutocompletePredictions" -> Tasks.forResult(
                FindAutocompletePredictionsResponse.newInstance(listOf(prediction)),
            )

            else -> error("Unexpected PlacesClient method in androidTest: ${method.name}")
        }
    } as PlacesClient
}

private fun buildUsPlace(id: String, latLng: LatLng, formattedAddress: String): Place {
    val components = AddressComponents.newInstance(
        listOf(
            com.google.android.libraries.places.api.model.AddressComponent.builder("1600", listOf("street_number"))
                .setShortName("1600")
                .build(),
            com.google.android.libraries.places.api.model.AddressComponent.builder("Pearl St", listOf("route"))
                .setShortName("Pearl St")
                .build(),
            com.google.android.libraries.places.api.model.AddressComponent
                .builder("Boulder", listOf("locality", "political"))
                .setShortName("Boulder")
                .build(),
            com.google.android.libraries.places.api.model.AddressComponent
                .builder("Colorado", listOf("administrative_area_level_1", "political"))
                .setShortName("CO")
                .build(),
            com.google.android.libraries.places.api.model.AddressComponent.builder("80302", listOf("postal_code"))
                .setShortName("80302")
                .build(),
            com.google.android.libraries.places.api.model.AddressComponent
                .builder("United States", listOf("country", "political"))
                .setShortName("US")
                .build(),
        ),
    )
    return Place.builder()
        .setId(id)
        .setLocation(latLng)
        .setFormattedAddress(formattedAddress)
        .setAddressComponents(components)
        .build()
}
