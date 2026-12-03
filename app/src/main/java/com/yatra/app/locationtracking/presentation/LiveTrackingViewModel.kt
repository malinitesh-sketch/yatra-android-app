package com.yatra.app.locationtracking.presentation

import androidx.lifecycle.ViewModel
import com.yatra.app.locationtracking.domain.LocationTrackingRules
import com.yatra.app.locationtracking.domain.TourTrackingWindow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class TrackingBus(
    val id: String,
    val registration: String,
    val driverName: String?,
    val driverPhone: String?,
    val routeProgress: Float,
    val colorArgb: Long,
    val speedKph: Int? = null,
    val currentPlace: String? = null,
    val nextStop: String? = null,
    val eta: String? = null,
    val remainingDistanceKm: Double? = null,
    val lastUpdatedAtEpochMillis: Long? = null,
)

data class LiveTrackingUiState(
    val buses: List<TrackingBus> = emptyList(),
    val selectedBusId: String? = null,
    val is3dRequested: Boolean = false,
    val passengerSharingEnabled: Boolean = false,
    val busSharingEnabled: Boolean = false,
    val trackingWindow: TourTrackingWindow? = null,
)

class LiveTrackingViewModel : ViewModel() {
    private val _uiState = MutableStateFlow(
        LiveTrackingUiState(
            buses = listOf(
                TrackingBus(
                    id = "bus-1",
                    registration = "GJ-06-AZ-4512",
                    driverName = null,
                    driverPhone = null,
                    routeProgress = 0.30f,
                    colorArgb = 0xFF2589D8,
                ),
                TrackingBus(
                    id = "bus-2",
                    registration = "GJ-06-BW-8821",
                    driverName = null,
                    driverPhone = null,
                    routeProgress = 0.66f,
                    colorArgb = 0xFFFF9F43,
                ),
            ),
            selectedBusId = "bus-1",
        ),
    )
    val uiState: StateFlow<LiveTrackingUiState> = _uiState.asStateFlow()

    fun selectBus(busId: String) {
        if (_uiState.value.buses.any { it.id == busId }) {
            _uiState.value = _uiState.value.copy(selectedBusId = busId)
        }
    }

    fun request3dTilt() {
        // Maps SDK/key and 3D coverage are not configured; remain in the safe 2D fallback.
        _uiState.value = _uiState.value.copy(is3dRequested = false)
    }

    fun show2dMap() {
        _uiState.value = _uiState.value.copy(is3dRequested = false)
    }

    fun setTourWindow(window: TourTrackingWindow?) {
        _uiState.value = _uiState.value.copy(
            trackingWindow = window,
            passengerSharingEnabled = LocationTrackingRules.isSharingEnabled(
                _uiState.value.passengerSharingEnabled,
                window,
                System.currentTimeMillis(),
            ),
            busSharingEnabled = LocationTrackingRules.isSharingEnabled(
                _uiState.value.busSharingEnabled,
                window,
                System.currentTimeMillis(),
            ),
        )
    }

    fun startPassengerSharing(nowEpochMillis: Long = System.currentTimeMillis()): Boolean =
        setSharing(passenger = true, enabled = true, nowEpochMillis = nowEpochMillis)

    fun stopPassengerSharing() {
        _uiState.value = _uiState.value.copy(passengerSharingEnabled = false)
    }

    fun setBusSharing(enabled: Boolean, nowEpochMillis: Long = System.currentTimeMillis()): Boolean =
        setSharing(passenger = false, enabled = enabled, nowEpochMillis = nowEpochMillis)

    fun refreshWindow(nowEpochMillis: Long = System.currentTimeMillis()) {
        val current = _uiState.value
        _uiState.value = current.copy(
            passengerSharingEnabled = LocationTrackingRules.isSharingEnabled(
                current.passengerSharingEnabled,
                current.trackingWindow,
                nowEpochMillis,
            ),
            busSharingEnabled = LocationTrackingRules.isSharingEnabled(
                current.busSharingEnabled,
                current.trackingWindow,
                nowEpochMillis,
            ),
        )
    }

    private fun setSharing(
        passenger: Boolean,
        enabled: Boolean,
        nowEpochMillis: Long,
    ): Boolean {
        val current = _uiState.value
        val allowed = !enabled || LocationTrackingRules.isWindowOpen(current.trackingWindow, nowEpochMillis)
        _uiState.value = if (passenger) {
            current.copy(passengerSharingEnabled = enabled && allowed)
        } else {
            current.copy(busSharingEnabled = enabled && allowed)
        }
        return allowed
    }
}
