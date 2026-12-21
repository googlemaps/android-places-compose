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
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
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
// Robolectric is required because AutocompletePlace wraps android.text.SpannableString.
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

    private fun boulderPlace(): AutocompletePlace = AutocompletePlace(
        placeId = "place_boulder",
        primaryText = SpannableString("Google Boulder"),
        secondaryText = SpannableString("1600 Pearl St"),
        distance = 350.meters,
    )

    private fun TestScope.startViewModel(
        autocompleteRepository: AutocompleteRepository = AutocompleteRepository(createFakePlacesClient()),
        locationRepository: FakeMergedLocationRepository = FakeMergedLocationRepository(),
    ): AutocompleteViewModel {
        val viewModel = AutocompleteViewModel(
            mergedLocationRepository = locationRepository,
            placesRepository = FakePlaceRepository(),
            getAutocompletionPredictionsUseCase = GetAutocompletionPredictionsUseCase(autocompleteRepository),
        )
        // Activate WhileSubscribed stateIn flows before advancing virtual time.
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.autocompleteViewState.collect {}
        }
        advanceUntilIdle()
        return viewModel
    }

    @Test
    fun onQueryChanged_debounces500MsBeforeFetchingPredictions() = runTest(testDispatcher) {
        val capturedRequests = mutableListOf<FindAutocompletePredictionsRequest>()
        val firstRequestLatch = CountDownLatch(1)
        val viewModel = startViewModel(
            autocompleteRepository = AutocompleteRepository(
                createFakePlacesClient(
                    onFindAutocompletePredictions = {
                        capturedRequests.add(it)
                        firstRequestLatch.countDown()
                    },
                ),
            ),
        )

        viewModel.onEvent(AutocompleteEvent.OnQueryChanged("Google Boulder"))
        advanceTimeBy(400)
        assertThat(capturedRequests).isEmpty()

        advanceTimeBy(150)
        advanceUntilIdle()
        // AutocompleteRepository executes PlacesClient work on Dispatchers.IO outside runTest's scheduler.
        assertThat(firstRequestLatch.await(2, TimeUnit.SECONDS)).isTrue()
        val deadlineNanos = System.nanoTime() + TimeUnit.SECONDS.toNanos(2)
        while (viewModel.autocompleteViewState.value.predictions.isEmpty() && System.nanoTime() < deadlineNanos) {
            Thread.yield()
            advanceUntilIdle()
        }

        assertThat(capturedRequests.map { it.query }).containsExactly("Google Boulder")
        assertThat(viewModel.autocompleteViewState.value.predictions.map { it.placeId })
            .containsExactly("place_boulder")
    }

    @Test
    fun onQueryChanged_emptyQueryImmediatelyClearsSelectedPlaceWithoutFetching() = runTest(testDispatcher) {
        val capturedRequests = mutableListOf<FindAutocompletePredictionsRequest>()
        val viewModel = startViewModel(
            autocompleteRepository = AutocompleteRepository(
                createFakePlacesClient(onFindAutocompletePredictions = { capturedRequests.add(it) }),
            ),
        )
        viewModel.onEvent(AutocompleteEvent.OnPlaceSelected(boulderPlace()))
        advanceUntilIdle()
        assertThat(viewModel.autocompleteViewState.value.selectedPlace?.latLng).isEqualTo(TestLocations.boulder)

        viewModel.onEvent(AutocompleteEvent.OnQueryChanged(""))
        runCurrent()
        assertThat(viewModel.autocompleteViewState.value.selectedPlace).isNull()

        advanceTimeBy(600)
        advanceUntilIdle()
        assertThat(capturedRequests).isEmpty()
        assertThat(viewModel.autocompleteViewState.value.predictions).isEmpty()
    }

    @Test
    fun onPlaceSelected_selectingSamePlaceTogglesSelectionOff() = runTest(testDispatcher) {
        val viewModel = startViewModel()
        val place = boulderPlace()

        viewModel.onEvent(AutocompleteEvent.OnPlaceSelected(place))
        advanceUntilIdle()
        assertThat(viewModel.autocompleteViewState.value.selectedPlace?.placeId).isEqualTo("place_boulder")

        viewModel.onEvent(AutocompleteEvent.OnPlaceSelected(place))
        advanceUntilIdle()
        assertThat(viewModel.autocompleteViewState.value.selectedPlace).isNull()
    }

    @Test
    fun onMapClicked_clearsSelectedPlaceAndUpdatesLocation() = runTest(testDispatcher) {
        val locationRepo = FakeMergedLocationRepository()
        val viewModel = startViewModel(locationRepository = locationRepo)

        viewModel.onEvent(AutocompleteEvent.OnPlaceSelected(boulderPlace()))
        advanceUntilIdle()
        viewModel.onEvent(AutocompleteEvent.OnMapClicked(TestLocations.sf))
        advanceUntilIdle()

        assertThat(viewModel.autocompleteViewState.value.selectedPlace).isNull()
        assertThat(locationRepo.location.first().latLng).isEqualTo(TestLocations.sf)
    }
}
