package com.yatra.app.permissions

import com.yatra.app.roles.UserRole
import com.yatra.app.tourselection.domain.model.MembershipStatus
import com.yatra.app.tourselection.domain.model.TourMembership
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PermissionEvaluatorTest {
    private fun membership(
        tourId: String = "tour-1",
        role: UserRole,
        status: MembershipStatus = MembershipStatus.APPROVED,
        assigned: Set<Permission> = emptySet(),
    ) = TourMembership(
        id = "m-$tourId-${role.name}",
        userId = "user-1",
        tourId = tourId,
        tourName = "Saurashtra Yatra",
        role = role,
        status = status,
        assignedPermissions = assigned,
    )

    @Test
    fun superAdminGetsAllPermissionsWithinOwnApprovedTourOnly() {
        val admin = membership(tourId = "tour-1", role = UserRole.SUPER_ADMIN)
        assertEquals(Permission.entries.toSet(), PermissionEvaluator.effectivePermissions(admin))
        assertTrue(PermissionEvaluator.hasPermission(admin, "tour-1", Permission.TEAM_MANAGE))
        // Cross-tour isolation
        assertFalse(PermissionEvaluator.hasPermission(admin, "tour-2", Permission.TOUR_VIEW))
    }

    @Test
    fun teamMemberGetsOnlyAssignedPermissions() {
        val team = membership(
            tourId = "tour-1",
            role = UserRole.TEAM_MEMBER,
            assigned = setOf(Permission.TOUR_VIEW, Permission.SEAT_VIEW),
        ).copy(canManageSeats = true)
        assertTrue(PermissionEvaluator.hasPermission(team, "tour-1", Permission.SEAT_VIEW))
        assertTrue(PermissionEvaluator.hasPermission(team, "tour-1", Permission.SEAT_ASSIGN))
        assertFalse(PermissionEvaluator.hasPermission(team, "tour-1", Permission.PAYMENT_RECORD))
        assertFalse(PermissionEvaluator.hasPermission(team, "tour-1", Permission.TEAM_MANAGE))
    }

    @Test
    fun teamMemberSeatManagementRequiresExplicitCanManageSeatsFlag() {
        val withoutFlag = membership(
            tourId = "tour-1",
            role = UserRole.TEAM_MEMBER,
            assigned = setOf(Permission.SEAT_ASSIGN, Permission.SEAT_VIEW),
        )
        val authorized = withoutFlag.copy(canManageSeats = true)

        assertFalse(PermissionEvaluator.canManageSeats(withoutFlag, "tour-1"))
        assertFalse(Permission.SEAT_ASSIGN in PermissionEvaluator.effectivePermissions(withoutFlag))
        assertTrue(PermissionEvaluator.canManageSeats(authorized, "tour-1"))
        assertTrue(Permission.SEAT_ASSIGN in PermissionEvaluator.effectivePermissions(authorized))
    }

    @Test
    fun teamMemberPaymentRecordingRequiresExplicitCanRecordFlag() {
        val flaggedPermissionWithoutCapability = membership(
            tourId = "tour-1",
            role = UserRole.TEAM_MEMBER,
            assigned = setOf(Permission.PAYMENT_RECORD),
        )
        val authorized = flaggedPermissionWithoutCapability.copy(canRecordPayments = true)

        assertFalse(PermissionEvaluator.canManagePayments(flaggedPermissionWithoutCapability, "tour-1"))
        assertFalse(
            Permission.PAYMENT_RECORD in
                PermissionEvaluator.effectivePermissions(flaggedPermissionWithoutCapability),
        )
        assertTrue(PermissionEvaluator.canManagePayments(authorized, "tour-1"))
        assertTrue(Permission.PAYMENT_RECORD in PermissionEvaluator.effectivePermissions(authorized))
    }

    @Test
    fun driverCannotAccessPaymentManagementOrPrivatePassengerEditing() {
        val driver = membership(tourId = "tour-1", role = UserRole.DRIVER)
        assertTrue(PermissionEvaluator.hasPermission(driver, "tour-1", Permission.BUS_VIEW))
        assertTrue(PermissionEvaluator.hasPermission(driver, "tour-1", Permission.ROUTE_UPDATE))
        assertTrue(PermissionEvaluator.hasPermission(driver, "tour-1", Permission.LOCATION_SHARE))
        assertFalse(PermissionEvaluator.canManagePayments(driver, "tour-1"))
        assertFalse(PermissionEvaluator.canViewTourPayments(driver, "tour-1"))
        assertFalse(PermissionEvaluator.hasPermission(driver, "tour-1", Permission.PASSENGER_EDIT))
    }

    @Test
    fun passengerCannotAccessAdminOrOtherPassengerEditPermissions() {
        val passenger = membership(tourId = "tour-1", role = UserRole.PASSENGER)
        assertTrue(PermissionEvaluator.hasPermission(passenger, "tour-1", Permission.TOUR_VIEW))
        assertTrue(PermissionEvaluator.hasPermission(passenger, "tour-1", Permission.SEAT_VIEW))
        assertFalse(PermissionEvaluator.canManageAdminActions(passenger, "tour-1"))
        assertFalse(PermissionEvaluator.hasPermission(passenger, "tour-1", Permission.PASSENGER_EDIT))
        assertFalse(PermissionEvaluator.hasPermission(passenger, "tour-1", Permission.SEAT_ASSIGN))
        assertFalse(PermissionEvaluator.canManagePayments(passenger, "tour-1"))
    }

    @Test
    fun familyViewerCannotAccessPrivatePassengerRecordsOrPayments() {
        val family = membership(tourId = "tour-1", role = UserRole.FAMILY_VIEWER)
        assertTrue(PermissionEvaluator.hasPermission(family, "tour-1", Permission.TOUR_VIEW))
        assertTrue(PermissionEvaluator.hasPermission(family, "tour-1", Permission.LOCATION_VIEW))
        assertFalse(PermissionEvaluator.canViewPrivatePassengerRecords(family, "tour-1"))
        assertFalse(PermissionEvaluator.canViewTourPayments(family, "tour-1"))
        assertFalse(PermissionEvaluator.hasPermission(family, "tour-1", Permission.SEAT_VIEW))
        assertFalse(PermissionEvaluator.hasPermission(family, "tour-1", Permission.ALERT_SEND))
    }

    @Test
    fun pendingSuspendedAndRevokedMembershipsHaveZeroPermissions() {
        val pending = membership(role = UserRole.SUPER_ADMIN, status = MembershipStatus.PENDING)
        val suspended = membership(role = UserRole.SUPER_ADMIN, status = MembershipStatus.SUSPENDED)
        val revoked = membership(role = UserRole.SUPER_ADMIN, status = MembershipStatus.REVOKED)

        assertTrue(PermissionEvaluator.effectivePermissions(pending).isEmpty())
        assertTrue(PermissionEvaluator.effectivePermissions(suspended).isEmpty())
        assertTrue(PermissionEvaluator.effectivePermissions(revoked).isEmpty())
        assertFalse(PermissionEvaluator.hasPermission(pending, "tour-1", Permission.TOUR_VIEW))
        assertFalse(PermissionEvaluator.hasPermission(suspended, "tour-1", Permission.TOUR_VIEW))
        assertFalse(PermissionEvaluator.hasPermission(revoked, "tour-1", Permission.TOUR_VIEW))
    }
}
