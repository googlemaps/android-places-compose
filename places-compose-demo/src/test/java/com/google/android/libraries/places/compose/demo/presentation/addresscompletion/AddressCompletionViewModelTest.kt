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
package com.google.android.libraries.places.compose.demo.presentation.addresscompletion

import android.text.SpannableString
import com.google.android.libraries.places.compose.autocomplete.models.AutocompletePlace
import com.google.android.libraries.places.compose.demo.presentation.landmark.addresshandlers.us.UsDisplayAddress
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
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
// Robolectric is required because AutocompletePlace wraps android.text.SpannableString.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
internal class AddressCompletionViewModelTest {

    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun boulderPlace(): AutocompletePlace = AutocompletePlace(
        placeId = "place_boulder",
        primaryText = SpannableString("Google Boulder"),
        secondaryText = SpannableString("1600 Pearl St, Boulder, CO"),
    )

    private fun TestScope.startViewModel(
        locationRepo: FakeMergedLocationRepository = FakeMergedLocationRepository(),
    ): AddressCompletionViewModel {
        val viewModel = AddressCompletionViewModel(
            geocoderRepository = FakeGeocoderRepository(),
            placesRepository = FakePlaceRepository(),
            mergedLocationRepository = locationRepo,
        )
        // Activate WhileSubscribed stateIn flows before dispatching UI events.
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.addressCompletionViewState.collect {}
        }
        advanceUntilIdle()
        return viewModel
    }

    @Test
    fun onAddressSelected_loadsUsAddressAndNearbyLandmarks() = runTest(testDispatcher) {
        val viewModel = startViewModel()
        assertThat(viewModel.addressCompletionViewState.value)
            .isInstanceOf(AddressCompletionViewState.Autocomplete::class.java)

        viewModel.onEvent(AddressCompletionEvent.OnAddressSelected(boulderPlace()))
        advanceUntilIdle()

        val entry = viewModel.addressCompletionViewState.value as AddressCompletionViewState.AddressEntry
        val usAddress = entry.displayAddress as UsDisplayAddress
        assertThat(usAddress.city).isEqualTo("Boulder")
        assertThat(usAddress.state).isEqualTo("CO")
        assertThat(usAddress.zipCode).isEqualTo("80302")
        assertThat(entry.nearbyObjects.map { it.name }).contains("Ferry Building")
    }

    @Test
    fun onAddressChanged_updatesEditableAddressFields() = runTest(testDispatcher) {
        val viewModel = startViewModel()
        viewModel.onEvent(AddressCompletionEvent.OnAddressSelected(boulderPlace()))
        advanceUntilIdle()

        val entry = viewModel.addressCompletionViewState.value as AddressCompletionViewState.AddressEntry
        val edited = (entry.displayAddress as UsDisplayAddress).copy(additionalAddressInfo = "Suite 200")
        viewModel.onEvent(AddressCompletionEvent.OnAddressChanged(edited))
        advanceUntilIdle()

        val updated = viewModel.addressCompletionViewState.value as AddressCompletionViewState.AddressEntry
        assertThat((updated.displayAddress as UsDisplayAddress).additionalAddressInfo).isEqualTo("Suite 200")
    }

    @Test
    fun onMapClicked_updatesMockLocationAndRefreshesNearbyObjects() = runTest(testDispatcher) {
        val locationRepo = FakeMergedLocationRepository()
        val viewModel = startViewModel(locationRepo)
        viewModel.onEvent(AddressCompletionEvent.OnAddressSelected(boulderPlace()))
        advanceUntilIdle()

        viewModel.onEvent(AddressCompletionEvent.OnMapClicked(TestLocations.bangaloreKtpo))
        advanceUntilIdle()

        assertThat(locationRepo.location.first().latLng).isEqualTo(TestLocations.bangaloreKtpo)
        val refreshed = viewModel.addressCompletionViewState.value as AddressCompletionViewState.AddressEntry
        assertThat(refreshed.nearbyObjects.map { it.name }).contains("AksharDham Temple")
    }

    @Test
    fun onNavigateUp_resetsDisplayAddressToCountryDefault() = runTest(testDispatcher) {
        val viewModel = startViewModel()
        viewModel.onEvent(AddressCompletionEvent.OnAddressSelected(boulderPlace()))
        advanceUntilIdle()

        val entry = viewModel.addressCompletionViewState.value as AddressCompletionViewState.AddressEntry
        val edited = (entry.displayAddress as UsDisplayAddress).copy(additionalAddressInfo = "Suite 200")
        viewModel.onEvent(AddressCompletionEvent.OnAddressChanged(edited))
        advanceUntilIdle()

        viewModel.onEvent(AddressCompletionEvent.OnNavigateUp)
        advanceUntilIdle()

        val afterNavigateUp = viewModel.addressCompletionViewState.value as AddressCompletionViewState.AddressEntry
        assertThat(afterNavigateUp.displayAddress).isEqualTo(UsDisplayAddress())
    }
}
