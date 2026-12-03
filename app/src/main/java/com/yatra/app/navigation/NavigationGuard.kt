package com.yatra.app.navigation

import com.yatra.app.YatraRoute
import com.yatra.app.auth.domain.model.AuthState
import com.yatra.app.permissions.Permission
import com.yatra.app.permissions.PermissionEvaluator
import com.yatra.app.roles.UserRole
import com.yatra.app.tourselection.domain.MembershipResolution
import com.yatra.app.tourselection.domain.model.MembershipStatus

/**
 * Enforces unauthorized navigation protection, expired session redirection,
 * membership status gating, and role-to-dashboard isolation.
 */
object NavigationGuard {
    fun resolveAuthorizedRoute(
        requestedRoute: YatraRoute,
        authState: AuthState,
        membershipResolution: MembershipResolution,
        nowEpochMillis: Long = System.currentTimeMillis(),
    ): YatraRoute {
        if (requestedRoute == YatraRoute.Splash) {
            return YatraRoute.Splash
        }

        if (authState is AuthState.RequiresVerification) {
            return when (requestedRoute) {
                YatraRoute.OtpVerification,
                YatraRoute.ForgotPassword,
                YatraRoute.Login,
                YatraRoute.Register,
                YatraRoute.Welcome,
                -> requestedRoute
                else -> YatraRoute.OtpVerification
            }
        }

        val authenticated = authState as? AuthState.Authenticated
        if (authenticated == null || authenticated.session.isExpired(nowEpochMillis)) {
            return if (requestedRoute.isProtectedRoute) YatraRoute.Login else requestedRoute
        }

        // User is authenticated with a non-expired session.
        val defaultDestination = defaultPostAuthDestination(membershipResolution)

        if (!requestedRoute.isProtectedRoute) {
            // Once authenticated, auth-entry routes flow forward to the authorized post-auth destination.
            return defaultDestination
        }

        if (requestedRoute == YatraRoute.UserProfile) {
            return YatraRoute.UserProfile
        }

        if (requestedRoute == YatraRoute.JoinTour) {
            return YatraRoute.JoinTour
        }

        if (requestedRoute == YatraRoute.TourSelection) {
            return when (membershipResolution) {
                is MembershipResolution.RequiresTourSelection,
                is MembershipResolution.ActiveTourSelected,
                -> YatraRoute.TourSelection
                else -> defaultDestination
            }
        }

        if (requestedRoute == YatraRoute.PendingApproval) {
            return when (membershipResolution) {
                is MembershipResolution.PendingApproval -> YatraRoute.PendingApproval
                is MembershipResolution.RequiresTourSelection -> {
                    if (membershipResolution.pendingMemberships.isNotEmpty()) YatraRoute.PendingApproval else defaultDestination
                }
                else -> defaultDestination
            }
        }

        if (requestedRoute == YatraRoute.AccessRestricted) {
            return if (membershipResolution is MembershipResolution.AccessRestricted) {
                YatraRoute.AccessRestricted
            } else {
                defaultDestination
            }
        }

        if (requestedRoute.isDashboardRoute) {
            val active = membershipResolution as? MembershipResolution.ActiveTourSelected
                ?: return defaultDestination
            if (active.activeMembership.status != MembershipStatus.APPROVED) {
                return defaultDestination
            }
            val expectedDashboard = YatraRoute.dashboardForRole(active.activeMembership.role)
            return if (requestedRoute == expectedDashboard) requestedRoute else expectedDashboard
        }

        if (requestedRoute == YatraRoute.FamilyBookingList ||
            requestedRoute == YatraRoute.FamilyBookingDetails
        ) {
            val active = membershipResolution as? MembershipResolution.ActiveTourSelected
                ?: return defaultDestination
            return if (
                active.activeMembership.status == MembershipStatus.APPROVED &&
                PermissionEvaluator.canManagePayments(
                    active.activeMembership,
                    active.activeMembership.tourId,
                )
            ) {
                requestedRoute
            } else {
                defaultDestination
            }
        }

        if (requestedRoute == YatraRoute.BusSeatPlanner) {
            val active = membershipResolution as? MembershipResolution.ActiveTourSelected
                ?: return defaultDestination
            val membership = active.activeMembership
            val canOpenSeats = membership.status == MembershipStatus.APPROVED &&
                (PermissionEvaluator.canManageSeats(membership, membership.tourId) ||
                    PermissionEvaluator.hasPermission(membership, membership.tourId, Permission.SEAT_VIEW))
            return if (canOpenSeats) requestedRoute else defaultDestination
        }

        if (requestedRoute == YatraRoute.LiveTracking) {
            val active = membershipResolution as? MembershipResolution.ActiveTourSelected
                ?: return defaultDestination
            val membership = active.activeMembership
            val canView = membership.status == MembershipStatus.APPROVED &&
                when (membership.role) {
                    UserRole.SUPER_ADMIN,
                    UserRole.DRIVER,
                    UserRole.PASSENGER,
                    UserRole.FAMILY_VIEWER,
                    -> PermissionEvaluator.hasPermission(
                        membership,
                        membership.tourId,
                        Permission.LOCATION_VIEW,
                    )
                    UserRole.TEAM_MEMBER -> PermissionEvaluator.hasPermission(
                        membership,
                        membership.tourId,
                        Permission.LOCATION_VIEW,
                    )
                }
            return if (canView) requestedRoute else defaultDestination
        }

        if (requestedRoute == YatraRoute.PassengerLocationSharing) {
            val active = membershipResolution as? MembershipResolution.ActiveTourSelected
                ?: return defaultDestination
            val membership = active.activeMembership
            val canShare = membership.role == UserRole.PASSENGER &&
                PermissionEvaluator.hasPermission(
                    membership,
                    membership.tourId,
                    Permission.LOCATION_SHARE,
                )
            return if (canShare) requestedRoute else defaultDestination
        }

        return defaultDestination
    }

    fun defaultPostAuthDestination(resolution: MembershipResolution): YatraRoute = when (resolution) {
        MembershipResolution.Loading -> YatraRoute.TourSelection
        MembershipResolution.NoMemberships -> YatraRoute.JoinTour
        is MembershipResolution.PendingApproval -> YatraRoute.PendingApproval
        is MembershipResolution.AccessRestricted -> YatraRoute.AccessRestricted
        is MembershipResolution.RequiresTourSelection -> YatraRoute.TourSelection
        is MembershipResolution.ActiveTourSelected -> {
            if (resolution.activeMembership.status == MembershipStatus.APPROVED) {
                YatraRoute.dashboardForRole(resolution.activeMembership.role)
            } else {
                YatraRoute.PendingApproval
            }
        }
        is MembershipResolution.Error -> YatraRoute.TourSelection
    }
}
