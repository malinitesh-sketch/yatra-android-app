package com.yatra.app.locationtracking.domain

import com.yatra.app.roles.UserRole
import java.text.SimpleDateFormat
import java.text.ParseException
import java.util.Calendar
import java.util.Date
import java.util.Locale

enum class LocationFreshness {
    LIVE,
    UPDATING,
    LAST_SEEN,
}

data class TourTrackingWindow(
    val startsAtEpochMillis: Long,
    val endsAtEpochMillis: Long,
)

data class PassengerLocation(
    val tourId: String,
    val passengerId: String,
    val sharingEnabled: Boolean,
    val approvedViewerIds: Set<String>,
)

data class LocationViewer(
    val userId: String,
    val tourId: String,
    val role: UserRole,
    val approvedMembership: Boolean,
    val canViewPassengerLocations: Boolean = false,
)

object LocationTrackingRules {
    private const val LIVE_WINDOW_MILLIS = 90_000L
    private const val UPDATE_WINDOW_MILLIS = 5 * 60_000L

    fun freshness(lastUpdatedAtEpochMillis: Long?, nowEpochMillis: Long): LocationFreshness {
        if (lastUpdatedAtEpochMillis == null || lastUpdatedAtEpochMillis > nowEpochMillis) {
            return LocationFreshness.UPDATING
        }
        val age = nowEpochMillis - lastUpdatedAtEpochMillis
        return when {
            age <= LIVE_WINDOW_MILLIS -> LocationFreshness.LIVE
            age <= UPDATE_WINDOW_MILLIS -> LocationFreshness.UPDATING
            else -> LocationFreshness.LAST_SEEN
        }
    }

    fun freshnessLabel(lastUpdatedAtEpochMillis: Long?, nowEpochMillis: Long): String =
        when (freshness(lastUpdatedAtEpochMillis, nowEpochMillis)) {
            LocationFreshness.LIVE -> "Live"
            LocationFreshness.UPDATING -> "Updating"
            LocationFreshness.LAST_SEEN -> {
                val time = SimpleDateFormat("HH:mm", Locale.getDefault())
                    .format(Date(lastUpdatedAtEpochMillis!!))
                "Last seen at $time"
            }
        }

    fun isWindowOpen(window: TourTrackingWindow?, nowEpochMillis: Long): Boolean =
        window != null &&
            window.startsAtEpochMillis <= nowEpochMillis &&
            nowEpochMillis < window.endsAtEpochMillis

    fun isSharingEnabled(
        sharingEnabled: Boolean,
        window: TourTrackingWindow?,
        nowEpochMillis: Long,
    ): Boolean = sharingEnabled && isWindowOpen(window, nowEpochMillis)

    fun canViewBusLocation(viewer: LocationViewer, updateTourId: String): Boolean =
        viewer.approvedMembership && viewer.tourId == updateTourId

    fun canViewPassengerLocation(
        viewer: LocationViewer,
        passengerLocation: PassengerLocation,
    ): Boolean {
        if (!viewer.approvedMembership || viewer.tourId != passengerLocation.tourId ||
            !passengerLocation.sharingEnabled
        ) {
            return false
        }
        return viewer.userId == passengerLocation.passengerId ||
            viewer.userId in passengerLocation.approvedViewerIds ||
            (viewer.role == UserRole.SUPER_ADMIN) ||
            (viewer.role == UserRole.TEAM_MEMBER && viewer.canViewPassengerLocations)
    }

    fun windowFromTourDates(startDate: String?, endDate: String?): TourTrackingWindow? {
        val start = parseDate(startDate, endOfDay = false) ?: return null
        val end = parseDate(endDate, endOfDay = true) ?: return null
        return if (end > start) TourTrackingWindow(start, end) else null
    }

    private fun parseDate(value: String?, endOfDay: Boolean): Long? {
        if (value.isNullOrBlank()) return null
        val parser = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { isLenient = false }
        val date = try {
            parser.parse(value)
        } catch (_: ParseException) {
            null
        } ?: return null
        return if (endOfDay) {
            Calendar.getInstance().apply {
                time = date
                set(Calendar.HOUR_OF_DAY, 23)
                set(Calendar.MINUTE, 59)
                set(Calendar.SECOND, 59)
                set(Calendar.MILLISECOND, 999)
            }.timeInMillis
        } else {
            date.time
        }
    }
}
