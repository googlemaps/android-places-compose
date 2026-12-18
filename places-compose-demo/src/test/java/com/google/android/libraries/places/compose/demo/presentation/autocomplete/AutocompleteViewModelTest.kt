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
package com.google.android.libraries.places.compose.demo.presentation.autocomplete

import android.text.SpannableString
import com.google.android.libraries.places.api.net.FindAutocompletePredictionsRequest
import com.google.android.libraries.places.compose.autocomplete.data.meters
import com.google.android.libraries.places.compose.autocomplete.models.AutocompletePlace
import com.google.android.libraries.places.compose.autocomplete.repositories.AutocompleteRepository
import com.google.android.libraries.places.compose.demo.domain.usecases.GetAutocompletionPredictionsUseCase
import com.google.android.libraries.places.compose.demo.testing.FakeMergedLocationRepository
import com.google.android.libraries.places.compose.demo.testing.FakePlaceRepository
import com.google.android.libraries.places.compose.demo.testing.TestLocations
import com.google.android.libraries.places.compose.demo.testing.createFakePlacesClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
internal class AutocompleteViewModelTest {

    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun createViewModel(
        autocompleteRepository: AutocompleteRepository = AutocompleteRepository(createFakePlacesClient()),
        locationRepository: FakeMergedLocationRepository = FakeMergedLocationRepository(),
    ): AutocompleteViewModel = AutocompleteViewModel(
        mergedLocationRepository = locationRepository,
        placesRepository = FakePlaceRepository(),
        getAutocompletionPredictionsUseCase = GetAutocompletionPredictionsUseCase(autocompleteRepository),
    )

    @Test
    fun onQueryChanged_debounces500MsAndClearingQueryResetsSelectedPlace() = runTest(testDispatcher) {
        val capturedRequests = mutableListOf<FindAutocompletePredictionsRequest>()
        val firstRequestLatch = CountDownLatch(1)
        val autocompleteRepository = AutocompleteRepository(
            createFakePlacesClient(
                onFindAutocompletePredictions = {
                    capturedRequests.add(it)
                    firstRequestLatch.countDown()
                },
            ),
        )

        val viewModel = createViewModel(autocompleteRepository = autocompleteRepository)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.autocompleteViewState.collect {}
        }
        advanceUntilIdle()

        viewModel.onEvent(AutocompleteEvent.OnQueryChanged("Google Boulder"))
        advanceTimeBy(400)
        assert(capturedRequests.isEmpty())

        advanceTimeBy(150)
        advanceUntilIdle()
        assert(firstRequestLatch.await(2, TimeUnit.SECONDS))
        val deadlineNanos = System.nanoTime() + TimeUnit.SECONDS.toNanos(2)
        while (viewModel.autocompleteViewState.value.predictions.isEmpty() && System.nanoTime() < deadlineNanos) {
            Thread.yield()
            advanceUntilIdle()
        }
        assert(capturedRequests.size == 1)
        assert(capturedRequests.single().query == "Google Boulder")
        assert(viewModel.autocompleteViewState.value.predictions.size == 1)
        assert(viewModel.autocompleteViewState.value.predictions.first().placeId == "place_boulder")

        val selected = AutocompletePlace(
            placeId = "place_boulder",
            primaryText = SpannableString("Google Boulder"),
            secondaryText = SpannableString("1600 Pearl St"),
            distance = 350.meters,
        )
        viewModel.onEvent(AutocompleteEvent.OnPlaceSelected(selected))
        advanceUntilIdle()
        assert(viewModel.autocompleteViewState.value.selectedPlace?.latLng == TestLocations.boulder)

        viewModel.onEvent(AutocompleteEvent.OnQueryChanged(""))
        runCurrent()
        assert(viewModel.autocompleteViewState.value.selectedPlace == null)
        advanceTimeBy(600)
        advanceUntilIdle()
        assert(capturedRequests.size == 1)
        assert(viewModel.autocompleteViewState.value.predictions.isEmpty())
    }

    @Test
    fun onPlaceSelected_togglesSelectionAndOnMapClickedUpdatesLocation() = runTest(testDispatcher) {
        val locationRepo = FakeMergedLocationRepository()
        val viewModel = createViewModel(locationRepository = locationRepo)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.autocompleteViewState.collect {}
        }
        advanceUntilIdle()

        val place = AutocompletePlace(
            placeId = "place_boulder",
            primaryText = SpannableString("Google Boulder"),
            secondaryText = SpannableString("1600 Pearl St"),
        )

        viewModel.onEvent(AutocompleteEvent.OnPlaceSelected(place))
        advanceUntilIdle()
        assert(viewModel.autocompleteViewState.value.selectedPlace?.placeId == "place_boulder")

        // Selecting the exact same place again clears selection
        viewModel.onEvent(AutocompleteEvent.OnPlaceSelected(place))
        advanceUntilIdle()
        assert(viewModel.autocompleteViewState.value.selectedPlace == null)

        // Selecting again then tapping the map clears selection and updates mock location
        viewModel.onEvent(AutocompleteEvent.OnPlaceSelected(place))
        advanceUntilIdle()
        viewModel.onEvent(AutocompleteEvent.OnMapClicked(TestLocations.sf))
        advanceUntilIdle()

        assert(viewModel.autocompleteViewState.value.selectedPlace == null)
        assert(locationRepo.location.first().latLng == TestLocations.sf)
    }
}
