package com.yatra.app.tourselection.domain

import com.yatra.app.permissions.Permission
import com.yatra.app.roles.UserRole
import com.yatra.app.tourselection.data.TourMembershipParser
import com.yatra.app.tourselection.domain.model.MembershipStatus
import com.yatra.app.tourselection.domain.model.Tour
import com.yatra.app.tourselection.domain.model.TourMembership
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MembershipResolverTest {
    private fun tour(id: String, name: String) = Tour(
        id = id,
        name = name,
        description = "Bus tour",
        startLocation = "Karjan",
        destination = "Bagdana",
        startDate = "2026-12-14",
        endDate = "2026-12-16",
    )

    private fun membership(
        tourId: String,
        role: UserRole,
        status: MembershipStatus,
    ) = TourMembership(
        id = "m-$tourId",
        userId = "user-1",
        tourId = tourId,
        tourName = "Tour $tourId",
        role = role,
        status = status,
    )

    @Test
    fun missingMembershipsResolvesToNoMemberships() {
        val resolution = MembershipResolver.resolve(emptyList())
        assertEquals(MembershipResolution.NoMemberships, resolution)
    }

    @Test
    fun pendingOnlyResolvesToPendingApproval() {
        val pending = membership("tour-1", UserRole.PASSENGER, MembershipStatus.PENDING)
        val resolution = MembershipResolver.resolve(listOf(pending))
        assertTrue(resolution is MembershipResolution.PendingApproval)
        assertEquals(1, (resolution as MembershipResolution.PendingApproval).pendingMemberships.size)
    }

    @Test
    fun suspendedOrRevokedOnlyResolvesToAccessRestricted() {
        val suspended = membership("tour-1", UserRole.TEAM_MEMBER, MembershipStatus.SUSPENDED)
        val revoked = membership("tour-2", UserRole.DRIVER, MembershipStatus.REVOKED)
        val resolution = MembershipResolver.resolve(listOf(suspended, revoked))
        assertTrue(resolution is MembershipResolution.AccessRestricted)
        assertEquals(2, (resolution as MembershipResolution.AccessRestricted).restrictedMemberships.size)
    }

    @Test
    fun multipleApprovedToursWithDifferentRolesRequireTourSelectionAndPreservePerTourRole() {
        val tour1Membership = membership("tour-1", UserRole.PASSENGER, MembershipStatus.APPROVED)
        val tour2Membership = membership("tour-2", UserRole.TEAM_MEMBER, MembershipStatus.APPROVED)
            .copy(assignedPermissions = setOf(Permission.SEAT_VIEW, Permission.SEAT_ASSIGN))
        val tours = mapOf("tour-1" to tour("tour-1", "Saurashtra"), "tour-2" to tour("tour-2", "Dwarka"))

        val initial = MembershipResolver.resolve(listOf(tour1Membership, tour2Membership), tours)
        assertTrue(initial is MembershipResolution.RequiresTourSelection)

        val selectedTour1 = MembershipResolver.resolve(
            memberships = listOf(tour1Membership, tour2Membership),
            toursById = tours,
            preferredTourId = "tour-1",
        ) as MembershipResolution.ActiveTourSelected
        assertEquals(UserRole.PASSENGER, selectedTour1.activeMembership.role)

        val selectedTour2 = MembershipResolver.resolve(
            memberships = listOf(tour1Membership, tour2Membership),
            toursById = tours,
            preferredTourId = "tour-2",
        ) as MembershipResolution.ActiveTourSelected
        assertEquals(UserRole.TEAM_MEMBER, selectedTour2.activeMembership.role)
    }

    @Test
    fun parserFailsClosedOnUnknownRoleOrStatus() {
        assertNull(
            TourMembershipParser.parseMembership(
                id = "1",
                userId = "u1",
                tourId = "t1",
                tourName = "Tour",
                rawRole = "unknown_role",
                rawStatus = "approved",
            ),
        )
        assertNull(
            TourMembershipParser.parseMembership(
                id = "1",
                userId = "u1",
                tourId = "t1",
                tourName = "Tour",
                rawRole = "passenger",
                rawStatus = "invalid_status",
            ),
        )
    }

    @Test
    fun parserReadsExplicitPaymentRecordingCapability() {
        val membership = TourMembershipParser.parseMembership(
            id = "m1",
            userId = "u1",
            tourId = "t1",
            tourName = "Tour",
            rawRole = "team_member",
            rawStatus = "approved",
            canRecordPayments = true,
        )

        assertTrue(membership?.canRecordPayments == true)
    }
}
