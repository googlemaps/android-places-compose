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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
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
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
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

    @Test
    fun onAddressSelected_transitionsToAddressEntryWithNearbyObjectsAndSupportsEditsAndMapTaps() =
        runTest(testDispatcher) {
            val locationRepo = FakeMergedLocationRepository()
            val viewModel = AddressCompletionViewModel(
                geocoderRepository = FakeGeocoderRepository(),
                placesRepository = FakePlaceRepository(),
                mergedLocationRepository = locationRepo,
            )
            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
                viewModel.addressCompletionViewState.collect {}
            }
            advanceUntilIdle()

            assert(viewModel.addressCompletionViewState.value is AddressCompletionViewState.Autocomplete)

            val selectedPlace = AutocompletePlace(
                placeId = "place_boulder",
                primaryText = SpannableString("Google Boulder"),
                secondaryText = SpannableString("1600 Pearl St, Boulder, CO"),
            )
            viewModel.onEvent(AddressCompletionEvent.OnAddressSelected(selectedPlace))
            advanceUntilIdle()

            val entry = viewModel.addressCompletionViewState.value as AddressCompletionViewState.AddressEntry
            val usAddress = entry.displayAddress as UsDisplayAddress
            assert(usAddress.city == "Boulder")
            assert(usAddress.state == "CO")
            assert(usAddress.zipCode == "80302")
            assert(entry.nearbyObjects.any { it.name == "Ferry Building" })

            val editedAddress = usAddress.copy(additionalAddressInfo = "Suite 200")
            viewModel.onEvent(AddressCompletionEvent.OnAddressChanged(editedAddress))
            advanceUntilIdle()
            val updatedEntry = viewModel.addressCompletionViewState.value as AddressCompletionViewState.AddressEntry
            assert((updatedEntry.displayAddress as UsDisplayAddress).additionalAddressInfo == "Suite 200")

            // Tapping the map updates mock location and refreshes nearbyObjects for India
            viewModel.onEvent(AddressCompletionEvent.OnMapClicked(TestLocations.bangaloreKtpo))
            advanceUntilIdle()

            assert(locationRepo.location.first().latLng == TestLocations.bangaloreKtpo)
            val refreshedEntry = viewModel.addressCompletionViewState.value as AddressCompletionViewState.AddressEntry
            assert(refreshedEntry.nearbyObjects.any { it.name == "AksharDham Temple" })

            viewModel.onEvent(AddressCompletionEvent.OnNavigateUp)
            advanceUntilIdle()
            val afterNavigateUp = viewModel.addressCompletionViewState.value as AddressCompletionViewState.AddressEntry
            assert(afterNavigateUp.displayAddress == UsDisplayAddress())
        }
}
