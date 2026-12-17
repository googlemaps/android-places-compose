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
package com.google.android.libraries.places.compose.demo.presentation.common

import com.google.android.gms.maps.model.LatLng
import com.google.android.libraries.places.compose.autocomplete.models.NearbyObject
import com.google.android.libraries.places.compose.autocomplete.models.geocoder.ReverseGeocodingResponse
import com.google.android.libraries.places.compose.demo.data.repositories.CompositeLocation
import com.google.android.libraries.places.compose.demo.data.repositories.GeocoderRepository
import com.google.android.libraries.places.compose.demo.testing.FakeGeocoderRepository
import com.google.android.libraries.places.compose.demo.testing.FakeMergedLocationRepository
import com.google.android.libraries.places.compose.demo.testing.TestLocations
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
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
internal class CommonViewModelTest {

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
    fun onToggleMapAndSetMapVisible_updatesShowMapAndButtonState() = runTest(testDispatcher) {
        val viewModel = CommonViewModel(
            geocoderRepository = FakeGeocoderRepository(),
            mergedLocationRepository = FakeMergedLocationRepository(),
        )
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.commonViewState.collect {}
        }
        advanceUntilIdle()

        assert(!viewModel.commonViewState.value.showMap)
        assert(viewModel.commonViewState.value.buttonStates.map == ButtonState.NORMAL)

        viewModel.onEvent(CommonEvent.OnToggleMap)
        advanceUntilIdle()
        assert(viewModel.commonViewState.value.showMap)
        assert(viewModel.commonViewState.value.buttonStates.map == ButtonState.SELECTED)

        viewModel.onEvent(CommonEvent.SetMapVisible(false))
        advanceUntilIdle()
        assert(!viewModel.commonViewState.value.showMap)
        assert(viewModel.commonViewState.value.buttonStates.map == ButtonState.NORMAL)
    }

    @Test
    fun onNextMockLocation_emitsSnackbarMessageAndUpdatesLocation() = runTest(testDispatcher) {
        val locationRepo = FakeMergedLocationRepository()
        val viewModel = CommonViewModel(
            geocoderRepository = FakeGeocoderRepository(),
            mergedLocationRepository = locationRepo,
        )
        val snackbarMessages = mutableListOf<String>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.commonViewState.collect {}
        }
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.snackbarMessage.collect { snackbarMessages.add(it) }
        }
        advanceUntilIdle()

        viewModel.onEvent(CommonEvent.OnNextMockLocation)
        advanceUntilIdle()

        assert(snackbarMessages.single() == "Location: San Francisco")
        assert(viewModel.commonViewState.value.location == TestLocations.sf)
        assert(viewModel.commonViewState.value.locationLabel == "San Francisco")
    }

    @Test
    fun onUseSystemLocation_switchesButtonStateToCurrentLocation() = runTest(testDispatcher) {
        val locationRepo = FakeMergedLocationRepository()
        val viewModel = CommonViewModel(
            geocoderRepository = FakeGeocoderRepository(),
            mergedLocationRepository = locationRepo,
        )
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.commonViewState.collect {}
        }
        advanceUntilIdle()

        assert(viewModel.commonViewState.value.buttonStates.mockLocation == ButtonState.SELECTED)

        viewModel.onEvent(CommonEvent.OnUseSystemLocation)
        advanceUntilIdle()

        assert(locationRepo.useSystemLocationCalls == 1)
        assert(viewModel.commonViewState.value.buttonStates.currentLocation == ButtonState.SELECTED)
        assert(viewModel.commonViewState.value.buttonStates.mockLocation == ButtonState.NORMAL)
    }

    @Test
    fun locationChanges_throttlesGeocodingWithin50MetersAndUpdatesCountryOnLargerMove() = runTest(testDispatcher) {
        val delegate = FakeGeocoderRepository()
        var reverseGeocodeCalls = 0
        val countingGeocoder = object : GeocoderRepository {
            override val nearbyObjects: StateFlow<List<NearbyObject>> =
                MutableStateFlow(emptyList())

            override suspend fun reverseGeocode(
                latLng: LatLng,
                includeAddressDescriptors: Boolean,
            ): ReverseGeocodingResponse? {
                reverseGeocodeCalls++
                return delegate.reverseGeocode(latLng, includeAddressDescriptors)
            }
        }
        val locationRepo = FakeMergedLocationRepository(
            initialLocation = CompositeLocation(TestLocations.sf, "San Francisco", isMockLocation = true),
        )
        val viewModel = CommonViewModel(
            geocoderRepository = countingGeocoder,
            mergedLocationRepository = locationRepo,
        )
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.commonViewState.collect {}
        }
        advanceUntilIdle()

        assert(reverseGeocodeCalls == 1)
        assert(viewModel.commonViewState.value.countryCode == "US")

        // Move ~10 meters north: should be throttled (no second geocode call)
        locationRepo.setMockLocation(LatLng(TestLocations.sf.latitude + 0.00009, TestLocations.sf.longitude))
        advanceUntilIdle()
        assert(reverseGeocodeCalls == 1)

        // Move to Bangalore (> 50m): triggers reverse geocode and updates country code to IN
        locationRepo.setMockLocation(TestLocations.bangaloreKtpo)
        advanceUntilIdle()
        assert(reverseGeocodeCalls == 2)
        assert(viewModel.commonViewState.value.countryCode == "IN")
    }
}
