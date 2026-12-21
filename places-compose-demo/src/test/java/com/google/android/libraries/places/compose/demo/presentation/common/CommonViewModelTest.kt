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
import com.google.android.libraries.places.compose.autocomplete.models.geocoder.ReverseGeocodingResponse
import com.google.android.libraries.places.compose.demo.data.repositories.CompositeLocation
import com.google.android.libraries.places.compose.demo.data.repositories.GeocoderRepository
import com.google.android.libraries.places.compose.demo.data.repositories.MockLocationRepository
import com.google.android.libraries.places.compose.demo.testing.FakeGeocoderRepository
import com.google.android.libraries.places.compose.demo.testing.FakeMergedLocationRepository
import com.google.android.libraries.places.compose.demo.testing.TestLocations
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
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

    private fun TestScope.startViewModel(
        geocoderRepository: GeocoderRepository = FakeGeocoderRepository(),
        locationRepository: FakeMergedLocationRepository = FakeMergedLocationRepository(),
        snackbarMessages: MutableList<String>? = null,
    ): CommonViewModel {
        val viewModel = CommonViewModel(
            geocoderRepository = geocoderRepository,
            mergedLocationRepository = locationRepository,
        )
        // Activate WhileSubscribed stateIn flows before driving events.
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.commonViewState.collect {}
        }
        if (snackbarMessages != null) {
            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
                viewModel.snackbarMessage.collect { snackbarMessages.add(it) }
            }
        }
        advanceUntilIdle()
        return viewModel
    }

    private fun recordingGeocoder(recordedLatLngs: MutableList<LatLng>): GeocoderRepository {
        val delegate = FakeGeocoderRepository()
        return object : GeocoderRepository {
            override suspend fun reverseGeocode(
                latLng: LatLng,
                includeAddressDescriptors: Boolean,
            ): ReverseGeocodingResponse? {
                recordedLatLngs.add(latLng)
                return delegate.reverseGeocode(latLng, includeAddressDescriptors)
            }
        }
    }

    @Test
    fun onToggleMapAndSetMapVisible_updatesShowMapAndButtonState() = runTest(testDispatcher) {
        val viewModel = startViewModel()
        assertThat(viewModel.commonViewState.value.showMap).isFalse()
        assertThat(viewModel.commonViewState.value.buttonStates.map).isEqualTo(ButtonState.NORMAL)

        viewModel.onEvent(CommonEvent.OnToggleMap)
        advanceUntilIdle()
        assertThat(viewModel.commonViewState.value.showMap).isTrue()
        assertThat(viewModel.commonViewState.value.buttonStates.map).isEqualTo(ButtonState.SELECTED)

        viewModel.onEvent(CommonEvent.SetMapVisible(false))
        advanceUntilIdle()
        assertThat(viewModel.commonViewState.value.showMap).isFalse()
        assertThat(viewModel.commonViewState.value.buttonStates.map).isEqualTo(ButtonState.NORMAL)

        viewModel.onEvent(CommonEvent.SetMapVisible(true))
        advanceUntilIdle()
        assertThat(viewModel.commonViewState.value.showMap).isTrue()
        assertThat(viewModel.commonViewState.value.buttonStates.map).isEqualTo(ButtonState.SELECTED)
    }

    @Test
    fun onNextMockLocation_emitsSnackbarMessageAndUpdatesLocation() = runTest(testDispatcher) {
        val snackbarMessages = mutableListOf<String>()
        val viewModel = startViewModel(snackbarMessages = snackbarMessages)

        viewModel.onEvent(CommonEvent.OnNextMockLocation)
        advanceUntilIdle()

        assertThat(snackbarMessages).containsExactly("Location: San Francisco")
        assertThat(viewModel.commonViewState.value.location).isEqualTo(TestLocations.sf)
        assertThat(viewModel.commonViewState.value.locationLabel).isEqualTo("San Francisco")
    }

    @Test
    fun onUseSystemLocation_switchesButtonStateToCurrentLocation() = runTest(testDispatcher) {
        val locationRepo = FakeMergedLocationRepository()
        val viewModel = startViewModel(locationRepository = locationRepo)
        assertThat(viewModel.commonViewState.value.buttonStates.mockLocation).isEqualTo(ButtonState.SELECTED)

        viewModel.onEvent(CommonEvent.OnUseSystemLocation)
        advanceUntilIdle()

        assertThat(locationRepo.useSystemLocationCalls).isEqualTo(1)
        assertThat(viewModel.commonViewState.value.buttonStates.currentLocation).isEqualTo(ButtonState.SELECTED)
        assertThat(viewModel.commonViewState.value.buttonStates.mockLocation).isEqualTo(ButtonState.NORMAL)

        // Switching back via OnNextMockLocation resumes mock mode at the first mock preset without advancing.
        viewModel.onEvent(CommonEvent.OnNextMockLocation)
        advanceUntilIdle()
        assertThat(viewModel.commonViewState.value.buttonStates.mockLocation).isEqualTo(ButtonState.SELECTED)
        assertThat(viewModel.commonViewState.value.location)
            .isEqualTo(MockLocationRepository.mockLocations.first().second)
    }

    @Test
    fun location_skipsUnsetOriginSentinelBeforeGeocoding() = runTest(testDispatcher) {
        val geocodedLatLngs = mutableListOf<LatLng>()
        val locationRepo = FakeMergedLocationRepository(
            initialLocation = CompositeLocation(LatLng(0.0, 0.0), "Unset", isMockLocation = true),
        )
        startViewModel(
            geocoderRepository = recordingGeocoder(geocodedLatLngs),
            locationRepository = locationRepo,
        )

        // (0.0, 0.0) is CompositeLocation's unset sentinel and must not burn a reverse-geocode call.
        assertThat(geocodedLatLngs).isEmpty()

        locationRepo.setMockLocation(TestLocations.sf)
        advanceUntilIdle()
        assertThat(geocodedLatLngs).containsExactly(TestLocations.sf)
    }

    @Test
    fun locationChanges_throttlesGeocodingWithin50MetersAndUpdatesCountry() = runTest(testDispatcher) {
        val geocodedLatLngs = mutableListOf<LatLng>()
        val locationRepo = FakeMergedLocationRepository(
            initialLocation = CompositeLocation(TestLocations.sf, "San Francisco", isMockLocation = true),
        )
        val viewModel = startViewModel(
            geocoderRepository = recordingGeocoder(geocodedLatLngs),
            locationRepository = locationRepo,
        )
        assertThat(geocodedLatLngs).containsExactly(TestLocations.sf)
        assertThat(viewModel.commonViewState.value.countryCode).isEqualTo("US")

        // ~10m move north stays within the 50m spherical-distance throttle.
        locationRepo.setMockLocation(LatLng(TestLocations.sf.latitude + 0.00009, TestLocations.sf.longitude))
        advanceUntilIdle()
        assertThat(geocodedLatLngs).containsExactly(TestLocations.sf)

        // Cross-region move (> 50m) triggers reverse geocoding and updates countryCode.
        locationRepo.setMockLocation(TestLocations.bangaloreKtpo)
        advanceUntilIdle()
        assertThat(geocodedLatLngs).containsExactly(TestLocations.sf, TestLocations.bangaloreKtpo).inOrder()
        assertThat(viewModel.commonViewState.value.countryCode).isEqualTo("IN")
    }
}
