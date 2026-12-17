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

import com.google.android.gms.maps.model.LatLng
import com.google.android.libraries.places.compose.demo.data.repositories.CompositeLocation
import com.google.android.libraries.places.compose.demo.data.repositories.GeocoderRepository
import com.google.android.libraries.places.compose.demo.presentation.ViewModelEvent
import com.google.android.libraries.places.compose.demo.presentation.landmark.addresshandlers.`in`.IndiaDisplayAddress
import com.google.android.libraries.places.compose.demo.testing.FakeGeocoderRepository
import com.google.android.libraries.places.compose.demo.testing.FakeMergedLocationRepository
import com.google.android.libraries.places.compose.demo.testing.FakePlaceRepository
import com.google.android.libraries.places.compose.demo.testing.TestLocations
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
internal class LandmarkSelectionViewModelTest {

    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun TestScope.startViewModel(
        geocoderRepository: GeocoderRepository = FakeGeocoderRepository(),
        locationRepository: FakeMergedLocationRepository = FakeMergedLocationRepository(),
        events: MutableList<ViewModelEvent> = mutableListOf(),
    ): LandmarkSelectionViewModel {
        val viewModel = LandmarkSelectionViewModel(
            mergedLocationRepository = locationRepository,
            geocoderRepository = geocoderRepository,
            placesRepository = FakePlaceRepository(),
        )
        // Activate WhileSubscribed flows and capture one-shot events before triggering assertions.
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.landmarkMarkers.collect {}
        }
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.viewModelEventChannel.collect { events.add(it) }
        }
        advanceUntilIdle()
        return viewModel
    }

    @Test
    fun locationUpdate_populatesLandmarkMarkersAndIndiaDisplayAddress() = runTest(testDispatcher) {
        val events = mutableListOf<ViewModelEvent>()
        val viewModel = startViewModel(
            locationRepository = FakeMergedLocationRepository(
                initialLocation = CompositeLocation(
                    latLng = TestLocations.bangaloreKtpo,
                    label = "Bangalore",
                    isMockLocation = true,
                ),
            ),
            events = events,
        )

        val pins = viewModel.landmarkMarkers.value
        assertThat(pins).isNotEmpty()
        assertThat(pins.first().landmark.name).isEqualTo("AksharDham Temple")
        assertThat(viewModel.displayAddress.value).isInstanceOf(IndiaDisplayAddress::class.java)
        assertThat(viewModel.isLoading.value).isFalse()
        assertThat(events.filterIsInstance<ViewModelEvent.UserMessage>().map { it.message })
            .contains("Found ${pins.size} nearby landmarks.")
    }

    @Test
    fun onUserLocationChanged_updatesLocationAndEmitsPinMovedMessage() = runTest(testDispatcher) {
        val locationRepo = FakeMergedLocationRepository()
        val events = mutableListOf<ViewModelEvent>()
        val viewModel = startViewModel(locationRepository = locationRepo, events = events)

        viewModel.onEvent(LandmarkSelectionEvent.OnUserLocationChanged(TestLocations.bangaloreKtpo))
        advanceUntilIdle()

        assertThat(locationRepo.location.first().latLng).isEqualTo(TestLocations.bangaloreKtpo)
        assertThat(events.filterIsInstance<ViewModelEvent.UserMessage>().any { it.message.contains("Pin set to") })
            .isTrue()
    }

    @Test
    fun reverseGeocodeNonOkStatus_emitsGeocodingNotice() = runTest(testDispatcher) {
        val geocoderRepo = FakeGeocoderRepository().apply {
            nextResponseOverride = loadResponseFromResource("reverse_geocoded_test_data_in.json")!!
                .copy(status = "REQUEST_DENIED", errorMessage = "Denied")
        }
        val events = mutableListOf<ViewModelEvent>()
        startViewModel(geocoderRepository = geocoderRepo, events = events)

        assertThat(events.filterIsInstance<ViewModelEvent.UserMessage>().map { it.message })
            .contains("Geocoding notice: Denied")
    }

    @Test
    fun reverseGeocodeNullResponse_emitsFailureMessage() = runTest(testDispatcher) {
        val events = mutableListOf<ViewModelEvent>()
        startViewModel(
            geocoderRepository = object : GeocoderRepository {
                override suspend fun reverseGeocode(latLng: LatLng, includeAddressDescriptors: Boolean) = null
            },
            events = events,
        )

        assertThat(
            events.filterIsInstance<ViewModelEvent.UserMessage>().any {
                it.message.contains("Reverse geocoding request failed")
            },
        ).isTrue()
    }

    @Test
    fun reverseGeocodeException_emitsErrorAndClearsLoadingState() = runTest(testDispatcher) {
        val events = mutableListOf<ViewModelEvent>()
        val viewModel = startViewModel(
            geocoderRepository = object : GeocoderRepository {
                override suspend fun reverseGeocode(latLng: LatLng, includeAddressDescriptors: Boolean): Nothing =
                    throw IllegalStateException("Network unavailable")
            },
            events = events,
        )

        assertThat(events.filterIsInstance<ViewModelEvent.UserMessage>().map { it.message })
            .contains("Geocoding error: Network unavailable")
        assertThat(viewModel.isLoading.value).isFalse()
    }
}
