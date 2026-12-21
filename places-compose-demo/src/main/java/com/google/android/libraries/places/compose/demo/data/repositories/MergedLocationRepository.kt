package com.google.android.libraries.places.compose.demo.data.repositories

import android.Manifest
import android.annotation.SuppressLint
import androidx.annotation.RequiresPermission
import com.google.android.gms.maps.model.LatLng
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.WhileSubscribed
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.flow.shareIn
import javax.inject.Inject
import kotlin.time.Duration.Companion.seconds

data class CompositeLocation(
    val latLng: LatLng = LatLng(0.0, 0.0),
    val label: String? = null,
    val isMockLocation: Boolean = true,
)

/**
 * A repository interface that allows switching between the actual device location and a mock location.
 */
interface MergedLocationRepository {
    /** Emits the active location and whether it originates from a mock preset. */
    val location: Flow<CompositeLocation>

    /** Advances to the next mock location (or resumes mock mode) and returns its display label. */
    fun nextMockLocation(): String

    /** Switches location updates to use the system device location. */
    fun useSystemLocation()

    /** Switches to mock mode pinned at [latLng]. */
    fun setMockLocation(latLng: LatLng)
}

/**
 * Default [MergedLocationRepository] combining device [LocationRepository] and preset [MockLocationRepository].
 */
class DefaultMergedLocationRepository
@Inject
constructor(
    private val locationRepository: LocationRepository,
    private val mockLocationRepository: MockLocationRepository,
    scope: CoroutineScope,
) : MergedLocationRepository {
    private val _useMockLocation = MutableStateFlow(true)

    @SuppressLint("MissingPermission")
    @ExperimentalCoroutinesApi
    @RequiresPermission(allOf = [Manifest.permission.ACCESS_COARSE_LOCATION, Manifest.permission.ACCESS_FINE_LOCATION])
    override val location = _useMockLocation.flatMapLatest { useMockLocation ->
        if (useMockLocation) {
            mockLocationRepository.location.map {
                CompositeLocation(
                    latLng = it.latLng,
                    label = it.label,
                    isMockLocation = true,
                )
            }
        } else {
            locationRepository.latestLocation.mapNotNull { latLng ->
                latLng?.let {
                    CompositeLocation(
                        latLng = it,
                        label = "Current Location",
                        isMockLocation = false,
                    )
                }
            }
        }
    }.shareIn(
        scope = scope,
        started = SharingStarted.WhileSubscribed(5.seconds),
        replay = 1,
    )

    /**
     * If we are already sending the mock location, advance to the next mock location, otherwise
     * switch to presenting the mock location.
     */
    override fun nextMockLocation(): String = if (_useMockLocation.value) {
        mockLocationRepository.nextMockLocation().first
    } else {
        _useMockLocation.value = true
        mockLocationRepository.getCurrentMockLocation().first
    }

    @ExperimentalCoroutinesApi
    @RequiresPermission(allOf = [Manifest.permission.ACCESS_COARSE_LOCATION, Manifest.permission.ACCESS_FINE_LOCATION])
    override fun useSystemLocation() {
        _useMockLocation.value = false
        locationRepository.updateLocation()
    }

    override fun setMockLocation(latLng: LatLng) {
        mockLocationRepository.setMockLocation(latLng)
        _useMockLocation.value = true
    }
}
