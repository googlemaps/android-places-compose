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
package com.google.android.libraries.places.compose.demo.presentation.minimal

import com.google.android.gms.maps.model.LatLng
import com.google.maps.android.robolectric.powerassert.assertGeo
import com.google.maps.android.robolectric.powerassert.distanceTo
import com.google.maps.android.robolectric.powerassert.meters
import org.junit.Test
import kotlin.math.abs
import com.google.android.libraries.places.compose.autocomplete.data.meters as autocompleteMeters

internal class PlacesAutocompleteMinimalActivityTest {

    @Test
    fun toRectangularBounds_createsSymmetricSouthwestAndNortheastCorners() {
        val boulder = LatLng(40.01924246438453, -105.259858527573)

        val bounds = boulder.toRectangularBounds(offset = 1000.autocompleteMeters)
        val midpoint = LatLng(
            (bounds.southwest.latitude + bounds.northeast.latitude) / 2.0,
            (bounds.southwest.longitude + bounds.northeast.longitude) / 2.0,
        )

        assertGeo(
            (bounds.southwest distanceTo boulder) >= 990.meters &&
                (bounds.southwest distanceTo boulder) <= 1010.meters &&
                (bounds.northeast distanceTo boulder) >= 990.meters &&
                (bounds.northeast distanceTo boulder) <= 1010.meters &&
                abs((midpoint distanceTo boulder).meters) < 5.0,
        )
    }
}
