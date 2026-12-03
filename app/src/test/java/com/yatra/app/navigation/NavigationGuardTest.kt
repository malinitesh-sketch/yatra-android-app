package com.yatra.app.navigation

import com.yatra.app.YatraRoute
import com.yatra.app.auth.domain.model.AuthSession
import com.yatra.app.auth.domain.model.AuthState
import com.yatra.app.auth.domain.model.UserProfile
import com.yatra.app.auth.domain.model.VerificationFlow
import com.yatra.app.permissions.Permission
import com.yatra.app.roles.UserRole
import com.yatra.app.tourselection.domain.MembershipResolution
import com.yatra.app.tourselection.domain.model.MembershipStatus
import com.yatra.app.tourselection.domain.model.TourMembership
import org.junit.Assert.assertEquals
import org.junit.Test

class NavigationGuardTest {
    private val validSession = AuthSession(
        userId = "user-1",
        accessToken = "token-abc",
        refreshToken = "refresh-xyz",
        expiresAtEpochMillis = 2_000_000_000_000L,
    )
    private val expiredSession = validSession.copy(expiresAtEpochMillis = 100L)
    private val profile = UserProfile(
        id = "user-1",
        fullName = "Aarav Patel",
        phoneNumber = "+919825041230",
    )

    private fun activeResolution(
        role: UserRole,
        status: MembershipStatus = MembershipStatus.APPROVED,
        canRecordPayments: Boolean = false,
        canManageSeats: Boolean = false,
        permissions: Set<Permission> = emptySet(),
    ): MembershipResolution.ActiveTourSelected {
        val membership = TourMembership(
            id = "m-1",
            userId = "user-1",
            tourId = "tour-1",
            tourName = "Saurashtra Darshan",
            role = role,
            status = status,
            canRecordPayments = canRecordPayments,
            canManageSeats = canManageSeats,
            assignedPermissions = permissions,
        )
        return MembershipResolution.ActiveTourSelected(
            activeMembership = membership,
            activeTour = null,
            approvedMemberships = listOf(membership),
            toursById = emptyMap(),
        )
    }

    @Test
    fun unauthenticatedUserCannotAccessProtectedRoutes() {
        val protected = listOf(
            YatraRoute.TourSelection,
            YatraRoute.JoinTour,
            YatraRoute.PendingApproval,
            YatraRoute.UserProfile,
            YatraRoute.AdminDashboard,
            YatraRoute.TeamDashboard,
            YatraRoute.DriverDashboard,
            YatraRoute.PassengerDashboard,
            YatraRoute.FamilyDashboard,
            YatraRoute.FamilyBookingList,
            YatraRoute.FamilyBookingDetails,
            YatraRoute.BusSeatPlanner,
            YatraRoute.LiveTracking,
            YatraRoute.PassengerLocationSharing,
        )
        protected.forEach { route ->
            val resolved = NavigationGuard.resolveAuthorizedRoute(
                requestedRoute = route,
                authState = AuthState.Unauthenticated,
                membershipResolution = MembershipResolution.NoMemberships,
                nowEpochMillis = 1_000L,
            )
            assertEquals(YatraRoute.Login, resolved)
        }
    }

    @Test
    fun expiredSessionRedirectsProtectedRouteToLogin() {
        val resolved = NavigationGuard.resolveAuthorizedRoute(
            requestedRoute = YatraRoute.AdminDashboard,
            authState = AuthState.Authenticated(expiredSession, profile),
            membershipResolution = activeResolution(UserRole.SUPER_ADMIN),
            nowEpochMillis = 5_000L,
        )
        assertEquals(YatraRoute.Login, resolved)
    }

    @Test
    fun passengerCannotNavigateToAdminDashboard() {
        val resolved = NavigationGuard.resolveAuthorizedRoute(
            requestedRoute = YatraRoute.AdminDashboard,
            authState = AuthState.Authenticated(validSession, profile),
            membershipResolution = activeResolution(UserRole.PASSENGER),
            nowEpochMillis = 1_000L,
        )
        assertEquals(YatraRoute.PassengerDashboard, resolved)
    }

    @Test
    fun eachApprovedRoleRoutesToExactRoleDashboard() {
        val auth = AuthState.Authenticated(validSession, profile)
        val cases = listOf(
            UserRole.SUPER_ADMIN to YatraRoute.AdminDashboard,
            UserRole.TEAM_MEMBER to YatraRoute.TeamDashboard,
            UserRole.DRIVER to YatraRoute.DriverDashboard,
            UserRole.PASSENGER to YatraRoute.PassengerDashboard,
            UserRole.FAMILY_VIEWER to YatraRoute.FamilyDashboard,
        )
        cases.forEach { (role, expected) ->
            val resolved = NavigationGuard.resolveAuthorizedRoute(
                requestedRoute = expected,
                authState = auth,
                membershipResolution = activeResolution(role),
                nowEpochMillis = 1_000L,
            )
            assertEquals(expected, resolved)
        }
    }

    @Test
    fun onlySuperAdminAndFlaggedTeamMemberCanOpenFamilyBookings() {
        val auth = AuthState.Authenticated(validSession, profile)
        assertEquals(
            YatraRoute.FamilyBookingList,
            NavigationGuard.resolveAuthorizedRoute(
                YatraRoute.FamilyBookingList,
                auth,
                activeResolution(UserRole.SUPER_ADMIN),
                1_000L,
            ),
        )
        assertEquals(
            YatraRoute.FamilyBookingDetails,
            NavigationGuard.resolveAuthorizedRoute(
                YatraRoute.FamilyBookingDetails,
                auth,
                activeResolution(UserRole.TEAM_MEMBER, canRecordPayments = true),
                1_000L,
            ),
        )
        assertEquals(
            YatraRoute.TeamDashboard,
            NavigationGuard.resolveAuthorizedRoute(
                YatraRoute.FamilyBookingList,
                auth,
                activeResolution(UserRole.TEAM_MEMBER),
                1_000L,
            ),
        )
        assertEquals(
            YatraRoute.FamilyDashboard,
            NavigationGuard.resolveAuthorizedRoute(
                YatraRoute.FamilyBookingList,
                auth,
                activeResolution(UserRole.FAMILY_VIEWER),
                1_000L,
            ),
        )
    }

    @Test
    fun onlyAuthorizedRolesCanOpenBusSeatPlanner() {
        val auth = AuthState.Authenticated(validSession, profile)
        assertEquals(
            YatraRoute.BusSeatPlanner,
            NavigationGuard.resolveAuthorizedRoute(
                YatraRoute.BusSeatPlanner,
                auth,
                activeResolution(UserRole.SUPER_ADMIN),
                1_000L,
            ),
        )
        assertEquals(
            YatraRoute.BusSeatPlanner,
            NavigationGuard.resolveAuthorizedRoute(
                YatraRoute.BusSeatPlanner,
                auth,
                activeResolution(UserRole.TEAM_MEMBER, canManageSeats = true),
                1_000L,
            ),
        )
        assertEquals(
            YatraRoute.TeamDashboard,
            NavigationGuard.resolveAuthorizedRoute(
                YatraRoute.BusSeatPlanner,
                auth,
                activeResolution(UserRole.TEAM_MEMBER, canManageSeats = false),
                1_000L,
            ),
        )
        assertEquals(
            YatraRoute.FamilyDashboard,
            NavigationGuard.resolveAuthorizedRoute(
                YatraRoute.BusSeatPlanner,
                auth,
                activeResolution(UserRole.FAMILY_VIEWER),
                1_000L,
            ),
        )
        assertEquals(
            YatraRoute.DriverDashboard,
            NavigationGuard.resolveAuthorizedRoute(
                YatraRoute.BusSeatPlanner,
                auth,
                activeResolution(UserRole.DRIVER),
                1_000L,
            ),
        )
    }

    @Test
    fun liveTrackingIsAvailableToApprovedTourRolesButTeamRequiresPermission() {
        val auth = AuthState.Authenticated(validSession, profile)
        listOf(
            UserRole.SUPER_ADMIN,
            UserRole.DRIVER,
            UserRole.PASSENGER,
            UserRole.FAMILY_VIEWER,
        ).forEach { role ->
            assertEquals(
                YatraRoute.LiveTracking,
                NavigationGuard.resolveAuthorizedRoute(
                    YatraRoute.LiveTracking,
                    auth,
                    activeResolution(role),
                    1_000L,
                ),
            )
        }
        assertEquals(
            YatraRoute.TeamDashboard,
            NavigationGuard.resolveAuthorizedRoute(
                YatraRoute.LiveTracking,
                auth,
                activeResolution(UserRole.TEAM_MEMBER),
                1_000L,
            ),
        )
        assertEquals(
            YatraRoute.LiveTracking,
            NavigationGuard.resolveAuthorizedRoute(
                YatraRoute.LiveTracking,
                auth,
                activeResolution(UserRole.TEAM_MEMBER, permissions = setOf(Permission.LOCATION_VIEW)),
                1_000L,
            ),
        )
    }

    @Test
    fun onlyPassengersCanOpenPassengerSharingAndOnlyWithSharePermission() {
        val auth = AuthState.Authenticated(validSession, profile)
        assertEquals(
            YatraRoute.PassengerLocationSharing,
            NavigationGuard.resolveAuthorizedRoute(
                YatraRoute.PassengerLocationSharing,
                auth,
                activeResolution(UserRole.PASSENGER),
                1_000L,
            ),
        )
        assertEquals(
            YatraRoute.FamilyDashboard,
            NavigationGuard.resolveAuthorizedRoute(
                YatraRoute.PassengerLocationSharing,
                auth,
                activeResolution(UserRole.FAMILY_VIEWER),
                1_000L,
            ),
        )
        assertEquals(
            YatraRoute.TeamDashboard,
            NavigationGuard.resolveAuthorizedRoute(
                YatraRoute.PassengerLocationSharing,
                auth,
                activeResolution(UserRole.TEAM_MEMBER),
                1_000L,
            ),
        )
    }

    @Test
    fun pendingAndRestrictedMembershipsAreBlockedFromDashboards() {
        val auth = AuthState.Authenticated(validSession, profile)
        val pendingMembership = TourMembership(
            id = "m-1",
            userId = "user-1",
            tourId = "tour-1",
            tourName = "Tour",
            role = UserRole.SUPER_ADMIN,
            status = MembershipStatus.PENDING,
        )
        assertEquals(
            YatraRoute.PendingApproval,
            NavigationGuard.resolveAuthorizedRoute(
                requestedRoute = YatraRoute.AdminDashboard,
                authState = auth,
                membershipResolution = MembershipResolution.PendingApproval(listOf(pendingMembership)),
                nowEpochMillis = 1_000L,
            ),
        )

        val suspendedMembership = pendingMembership.copy(status = MembershipStatus.SUSPENDED)
        assertEquals(
            YatraRoute.AccessRestricted,
            NavigationGuard.resolveAuthorizedRoute(
                requestedRoute = YatraRoute.AdminDashboard,
                authState = auth,
                membershipResolution = MembershipResolution.AccessRestricted(listOf(suspendedMembership)),
                nowEpochMillis = 1_000L,
            ),
        )
    }

    @Test
    fun requiresVerificationRedirectsProtectedRouteToOtp() {
        val resolved = NavigationGuard.resolveAuthorizedRoute(
            requestedRoute = YatraRoute.PassengerDashboard,
            authState = AuthState.RequiresVerification("+919825041230", VerificationFlow.SIGN_UP_OTP),
            membershipResolution = MembershipResolution.Loading,
            nowEpochMillis = 1_000L,
        )
        assertEquals(YatraRoute.OtpVerification, resolved)
    }
}
