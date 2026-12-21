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

import com.google.android.libraries.places.api.net.PlacesClient
import com.google.android.libraries.places.compose.autocomplete.repositories.AutocompleteRepository
import com.google.android.libraries.places.compose.demo.data.repositories.ApiKeyProvider
import com.google.android.libraries.places.compose.demo.data.repositories.CountriesRepository
import com.google.android.libraries.places.compose.demo.data.repositories.GeocoderRepository
import com.google.android.libraries.places.compose.demo.data.repositories.MergedLocationRepository
import com.google.android.libraries.places.compose.demo.data.repositories.PlaceRepository
import com.google.android.libraries.places.compose.demo.di.AppModule
import dagger.Module
import dagger.Provides
import dagger.hilt.components.SingletonComponent
import dagger.hilt.testing.TestInstallIn
import javax.inject.Singleton

/** Hilt test module replacing [AppModule] bindings with offline fakes for unit tests. */
@Module
@TestInstallIn(
    components = [SingletonComponent::class],
    replaces = [AppModule::class],
)
object TestAppModule {
    @Provides
    @Singleton
    fun provideApiKeyProvider(): ApiKeyProvider = FakeApiKeyProvider()

    @Provides
    @Singleton
    fun providePlacesClient(): PlacesClient = createFakePlacesClient()

    @Provides
    @Singleton
    fun provideAutocompleteRepository(placesClient: PlacesClient): AutocompleteRepository =
        AutocompleteRepository(placesClient)

    @Provides
    @Singleton
    fun providePlaceRepository(): PlaceRepository = FakePlaceRepository()

    @Provides
    @Singleton
    fun provideGeocoderRepository(): GeocoderRepository = FakeGeocoderRepository()

    @Provides
    @Singleton
    fun provideCountriesRepository(): CountriesRepository = CountriesRepository()

    @Provides
    @Singleton
    fun provideMergedLocationRepository(): MergedLocationRepository = FakeMergedLocationRepository()
}
