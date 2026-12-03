package com.yatra.app.locationtracking.domain

import com.yatra.app.locationtracking.presentation.LiveTrackingViewModel
import com.yatra.app.roles.UserRole
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LocationTrackingRulesTest {
    @Test
    fun gpsFreshnessDistinguishesLiveUpdatingAndLastSeen() {
        val now = 1_000_000L
        assertEquals(LocationFreshness.LIVE, LocationTrackingRules.freshness(now - 30_000L, now))
        assertEquals(LocationFreshness.UPDATING, LocationTrackingRules.freshness(now - 2 * 60_000L, now))
        assertEquals(LocationFreshness.LAST_SEEN, LocationTrackingRules.freshness(now - 6 * 60_000L, now))
        assertEquals(LocationFreshness.UPDATING, LocationTrackingRules.freshness(null, now))
        assertEquals("Updating", LocationTrackingRules.freshnessLabel(null, now))
        assertTrue(
            LocationTrackingRules.freshnessLabel(now - 6 * 60_000L, now)
                .matches(Regex("Last seen at \\d{2}:\\d{2}")),
        )
    }

    @Test
    fun passengerSharingRequiresConsentAndAutomaticallyExpiresWithTourWindow() {
        val viewModel = LiveTrackingViewModel()
        val window = TourTrackingWindow(startsAtEpochMillis = 100L, endsAtEpochMillis = 200L)
        viewModel.setTourWindow(window)
        assertFalse(viewModel.startPassengerSharing(nowEpochMillis = 99L))
        assertFalse(viewModel.uiState.value.passengerSharingEnabled)
        assertTrue(viewModel.startPassengerSharing(nowEpochMillis = 150L))
        assertTrue(viewModel.uiState.value.passengerSharingEnabled)
        viewModel.refreshWindow(nowEpochMillis = 200L)
        assertFalse(viewModel.uiState.value.passengerSharingEnabled)
        assertFalse(LocationTrackingRules.isSharingEnabled(true, window, 200L))
    }

    @Test
    fun passengerLocationsRequireSharingAndTourScopedAuthorization() {
        val location = PassengerLocation(
            tourId = "tour-1",
            passengerId = "passenger-1",
            sharingEnabled = true,
            approvedViewerIds = setOf("family-1"),
        )
        val family = LocationViewer("family-1", "tour-1", UserRole.FAMILY_VIEWER, approvedMembership = true)
        val otherFamily = LocationViewer("family-2", "tour-1", UserRole.FAMILY_VIEWER, approvedMembership = true)
        val organizer = LocationViewer("organizer-1", "tour-1", UserRole.SUPER_ADMIN, approvedMembership = true)
        val teamWithPermission = LocationViewer(
            "team-1",
            "tour-1",
            UserRole.TEAM_MEMBER,
            approvedMembership = true,
            canViewPassengerLocations = true,
        )
        val teamWithoutPermission = teamWithPermission.copy(
            userId = "team-2",
            canViewPassengerLocations = false,
        )
        val otherTour = family.copy(tourId = "tour-2")

        assertTrue(LocationTrackingRules.canViewPassengerLocation(family, location))
        assertFalse(LocationTrackingRules.canViewPassengerLocation(otherFamily, location))
        assertTrue(LocationTrackingRules.canViewPassengerLocation(organizer, location))
        assertTrue(LocationTrackingRules.canViewPassengerLocation(teamWithPermission, location))
        assertFalse(LocationTrackingRules.canViewPassengerLocation(teamWithoutPermission, location))
        assertFalse(LocationTrackingRules.canViewPassengerLocation(otherTour, location))
        assertFalse(
            LocationTrackingRules.canViewPassengerLocation(
                family,
                location.copy(sharingEnabled = false),
            ),
        )
    }

    @Test
    fun approvedTourMembersCanSeeBusesButPendingOrCrossTourMembersCannot() {
        val approvedFamily = LocationViewer("family-1", "tour-1", UserRole.FAMILY_VIEWER, approvedMembership = true)
        assertTrue(LocationTrackingRules.canViewBusLocation(approvedFamily, "tour-1"))
        assertFalse(LocationTrackingRules.canViewBusLocation(approvedFamily, "tour-2"))
        assertFalse(approvedFamily.copy(approvedMembership = false).let {
            LocationTrackingRules.canViewBusLocation(it, "tour-1")
        })
    }

    @Test
    fun stopSharingIsImmediate() {
        val viewModel = LiveTrackingViewModel()
        viewModel.setTourWindow(TourTrackingWindow(100L, 300L))
        assertTrue(viewModel.startPassengerSharing(nowEpochMillis = 150L))
        viewModel.stopPassengerSharing()
        assertFalse(viewModel.uiState.value.passengerSharingEnabled)
    }
}
