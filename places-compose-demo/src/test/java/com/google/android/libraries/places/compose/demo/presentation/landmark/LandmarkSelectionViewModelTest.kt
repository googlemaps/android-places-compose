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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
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

    @Test
    fun locationUpdate_populatesLandmarkPinUiModelsAndIndiaDisplayAddress() = runTest(testDispatcher) {
        val geocoderRepo = FakeGeocoderRepository()
        val locationRepo = FakeMergedLocationRepository(
            initialLocation = CompositeLocation(
                latLng = TestLocations.bangaloreKtpo,
                label = "Bangalore",
                isMockLocation = true,
            ),
        )
        val viewModel = LandmarkSelectionViewModel(
            mergedLocationRepository = locationRepo,
            geocoderRepository = geocoderRepo,
            placesRepository = FakePlaceRepository(),
        )
        val events = mutableListOf<ViewModelEvent>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.landmarkMarkers.collect {}
        }
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.viewModelEventChannel.collect { events.add(it) }
        }
        advanceUntilIdle()

        val pins = viewModel.landmarkMarkers.value
        assert(pins.isNotEmpty())
        assert(pins.first().landmark.name == "AksharDham Temple")
        assert(viewModel.displayAddress.value is IndiaDisplayAddress)
        assert(!viewModel.isLoading.value)
        assert(events.filterIsInstance<ViewModelEvent.UserMessage>().any { it.message.contains("nearby landmarks") })
    }

    @Test
    fun onUserLocationChangedAndGeocoderErrors_emitExpectedUserMessages() = runTest(testDispatcher) {
        val geocoderRepo = FakeGeocoderRepository()
        val locationRepo = FakeMergedLocationRepository()
        val viewModel = LandmarkSelectionViewModel(
            mergedLocationRepository = locationRepo,
            geocoderRepository = geocoderRepo,
            placesRepository = FakePlaceRepository(),
        )
        val events = mutableListOf<ViewModelEvent>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.landmarkMarkers.collect {}
        }
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.viewModelEventChannel.collect { events.add(it) }
        }
        advanceUntilIdle()

        // Non-OK status emits Geocoding notice
        geocoderRepo.nextResponseOverride = geocoderRepo
            .loadResponseFromResource("reverse_geocoded_test_data_in.json")!!
            .copy(status = "REQUEST_DENIED", errorMessage = "Denied")
        viewModel.onEvent(LandmarkSelectionEvent.OnUserLocationChanged(TestLocations.bangaloreKtpo))
        advanceUntilIdle()

        assert(
            events.filterIsInstance<ViewModelEvent.UserMessage>().any {
                it.message.contains("Pin set to")
            },
        )
        assert(
            events.filterIsInstance<ViewModelEvent.UserMessage>().any {
                it.message.contains("Geocoding notice: Denied")
            },
        )

        // Null geocoder response emits failure guidance
        val nullGeocoderViewModel = LandmarkSelectionViewModel(
            mergedLocationRepository = FakeMergedLocationRepository(),
            geocoderRepository = object : GeocoderRepository {
                override suspend fun reverseGeocode(latLng: LatLng, includeAddressDescriptors: Boolean) = null
            },
            placesRepository = FakePlaceRepository(),
        )
        val nullEvents = mutableListOf<ViewModelEvent>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            nullGeocoderViewModel.viewModelEventChannel.collect { nullEvents.add(it) }
        }
        advanceUntilIdle()

        assert(
            nullEvents.filterIsInstance<ViewModelEvent.UserMessage>().any {
                it.message.contains("Reverse geocoding request failed")
            },
        )
    }

    @Test
    fun onAddressChangedAndGeocoderException_updateStateOrEmitError() = runTest(testDispatcher) {
        val throwingViewModel = LandmarkSelectionViewModel(
            mergedLocationRepository = FakeMergedLocationRepository(),
            geocoderRepository = object : GeocoderRepository {
                override suspend fun reverseGeocode(latLng: LatLng, includeAddressDescriptors: Boolean): Nothing =
                    throw IllegalStateException("Network unavailable")
            },
            placesRepository = FakePlaceRepository(),
        )
        val events = mutableListOf<ViewModelEvent>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            throwingViewModel.viewModelEventChannel.collect { events.add(it) }
        }
        advanceUntilIdle()

        assert(
            events.filterIsInstance<ViewModelEvent.UserMessage>().any {
                it.message.contains("Geocoding error: Network unavailable")
            },
        )
        assert(!throwingViewModel.isLoading.value)
    }
}
