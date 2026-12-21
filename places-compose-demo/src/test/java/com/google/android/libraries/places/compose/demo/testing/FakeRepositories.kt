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
import com.google.android.libraries.places.api.model.AddressComponent
import com.google.android.libraries.places.api.model.AddressComponents
import com.google.android.libraries.places.api.model.AutocompletePrediction
import com.google.android.libraries.places.api.model.Place
import com.google.android.libraries.places.api.net.FindAutocompletePredictionsRequest
import com.google.android.libraries.places.api.net.FindAutocompletePredictionsResponse
import com.google.android.libraries.places.api.net.PlacesClient
import com.google.android.libraries.places.compose.autocomplete.models.geocoder.ReverseGeocodingResponse
import com.google.android.libraries.places.compose.demo.data.repositories.ApiKeyProvider
import com.google.android.libraries.places.compose.demo.data.repositories.CompositeLocation
import com.google.android.libraries.places.compose.demo.data.repositories.GeocoderRepository
import com.google.android.libraries.places.compose.demo.data.repositories.MergedLocationRepository
import com.google.android.libraries.places.compose.demo.data.repositories.MockLocationRepository
import com.google.android.libraries.places.compose.demo.data.repositories.PlaceRepository
import com.google.gson.FieldNamingPolicy
import com.google.gson.GsonBuilder
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.lang.reflect.Proxy

internal object TestLocations {
    val boulder = LatLng(40.0150, -105.2705)
    val sf = LatLng(37.79394100222431, -122.39235812762442)
    val bangaloreKtpo = LatLng(12.9794404, 77.7179181)
    val ktpoLandmark = LatLng(12.9802, 77.7186)
    val whitefieldLandmark = LatLng(12.9785, 77.7169)
}

internal class FakeApiKeyProvider : ApiKeyProvider {
    override val mapsApiKey: String = "TEST_MAPS_API_KEY"
    override val placesApiKey: String = "TEST_PLACES_API_KEY"
}

internal class FakePlaceRepository : PlaceRepository {
    private val placesById: Map<String, Place> = mapOf(
        "place_boulder" to buildUsPlace(
            id = "place_boulder",
            latLng = TestLocations.boulder,
            formattedAddress = "1600 Pearl St, Boulder, CO 80302, USA",
        ),
        "ChIJ9TUGBPNF4DsRFeP7fIJKyuM" to Place.builder()
            .setId("ChIJ9TUGBPNF4DsRFeP7fIJKyuM")
            .setLocation(TestLocations.bangaloreKtpo)
            .build(),
        "ChIJiXRuVW9P4DsRvmMxDtJqmc8" to Place.builder()
            .setId("ChIJiXRuVW9P4DsRvmMxDtJqmc8")
            .setLocation(TestLocations.ktpoLandmark)
            .build(),
        "ChIJeUsqo_RF4DsRdDT0dLnR1wE" to Place.builder()
            .setId("ChIJeUsqo_RF4DsRdDT0dLnR1wE")
            .setLocation(TestLocations.whitefieldLandmark)
            .build(),
    )

    override suspend fun getPlaceLatLng(placeId: String): Pair<String, Place> {
        val place = placesById[placeId] ?: Place.builder()
            .setId(placeId)
            .setLocation(TestLocations.boulder)
            .build()
        return placeId to place
    }

    override suspend fun getPlaceAddress(placeId: String): Place = placesById[placeId] ?: buildUsPlace(
        id = placeId,
        latLng = TestLocations.boulder,
        formattedAddress = "1600 Pearl St, Boulder, CO 80302, USA",
    )
}

internal class FakeGeocoderRepository : GeocoderRepository {
    private val gson = GsonBuilder()
        .setFieldNamingPolicy(FieldNamingPolicy.LOWER_CASE_WITH_UNDERSCORES)
        .create()

    var nextResponseOverride: ReverseGeocodingResponse? = null

    override suspend fun reverseGeocode(
        latLng: LatLng,
        includeAddressDescriptors: Boolean,
    ): ReverseGeocodingResponse? {
        nextResponseOverride?.let { return it }
        val fileName = when {
            latLng.longitude > 70.0 -> "reverse_geocoded_test_data_in.json"
            else -> "reverse_geocoded_test_data_sf.json"
        }
        return loadResponseFromResource(fileName)
    }

    fun loadResponseFromResource(fileName: String): ReverseGeocodingResponse? {
        val stream = requireNotNull(ClassLoader.getSystemResourceAsStream(fileName)) {
            "Missing test resource: $fileName"
        }
        return stream.bufferedReader().use { reader ->
            gson.fromJson(reader, ReverseGeocodingResponse::class.java)
        }
    }
}

internal class FakeMergedLocationRepository(
    initialLocation: CompositeLocation = CompositeLocation(
        latLng = TestLocations.boulder,
        label = "Boulder, CO",
        isMockLocation = true,
    ),
) : MergedLocationRepository {
    private val _location = MutableStateFlow(initialLocation)
    override val location: Flow<CompositeLocation> = _location.asStateFlow()

    private var useMockLocation = initialLocation.isMockLocation
    private var mockIndex = MockLocationRepository.mockLocations
        .indexOfFirst { it.second == initialLocation.latLng }
        .coerceAtLeast(0)
    var useSystemLocationCalls = 0
        private set

    override fun nextMockLocation(): String {
        val (label, latLng) = if (useMockLocation) {
            mockIndex = (mockIndex + 1) % MockLocationRepository.mockLocations.size
            MockLocationRepository.mockLocations[mockIndex]
        } else {
            useMockLocation = true
            MockLocationRepository.mockLocations[mockIndex]
        }
        _location.value = CompositeLocation(latLng = latLng, label = label, isMockLocation = true)
        return label
    }

    override fun useSystemLocation() {
        useSystemLocationCalls++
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

internal fun createFakePlacesClient(
    onFindAutocompletePredictions: ((FindAutocompletePredictionsRequest) -> Unit)? = null,
): PlacesClient {
    val prediction = AutocompletePrediction.builder("place_boulder")
        .setPrimaryText("Google Boulder")
        .setSecondaryText("1600 Pearl St, Boulder, CO")
        .setFullText("Google Boulder, 1600 Pearl St, Boulder, CO")
        .setDistanceMeters(350)
        .build()

    lateinit var proxy: PlacesClient
    proxy = Proxy.newProxyInstance(
        PlacesClient::class.java.classLoader,
        arrayOf(PlacesClient::class.java),
    ) { _, method, args ->
        when {
            method.declaringClass == Any::class.java -> when (method.name) {
                "toString" -> "FakePlacesClient@${System.identityHashCode(proxy)}"
                "hashCode" -> System.identityHashCode(proxy)
                "equals" -> proxy === args?.firstOrNull()
                else -> null
            }

            method.name == "findAutocompletePredictions" -> {
                (args?.firstOrNull() as? FindAutocompletePredictionsRequest)?.let {
                    onFindAutocompletePredictions?.invoke(it)
                }
                Tasks.forResult(
                    FindAutocompletePredictionsResponse.newInstance(listOf(prediction)),
                )
            }

            else -> error("Unexpected PlacesClient method in test: ${method.name}")
        }
    } as PlacesClient
    return proxy
}

internal fun buildUsPlace(id: String, latLng: LatLng, formattedAddress: String): Place {
    val components = AddressComponents.newInstance(
        listOf(
            AddressComponent.builder("1600", listOf("street_number")).setShortName("1600").build(),
            AddressComponent.builder("Pearl St", listOf("route")).setShortName("Pearl St").build(),
            AddressComponent.builder("Boulder", listOf("locality", "political")).setShortName("Boulder").build(),
            AddressComponent.builder("Colorado", listOf("administrative_area_level_1", "political"))
                .setShortName("CO")
                .build(),
            AddressComponent.builder("80302", listOf("postal_code")).setShortName("80302").build(),
            AddressComponent.builder("United States", listOf("country", "political")).setShortName("US").build(),
        ),
    )
    return Place.builder()
        .setId(id)
        .setLocation(latLng)
        .setFormattedAddress(formattedAddress)
        .setAddressComponents(components)
        .build()
}
