package com.yatra.app.permissions

import com.yatra.app.roles.UserRole
import com.yatra.app.tourselection.domain.model.MembershipStatus
import com.yatra.app.tourselection.domain.model.TourMembership

/**
 * Evaluates tour-scoped permissions using default-deny rules.
 *
 * Security notes:
 * - Client-side checks only govern local UI/navigation gating and MUST NOT be treated as
 *   authoritative security. Supabase PostgreSQL Row Level Security (RLS) policies must
 *   enforce identical tour-membership, status, and permission checks server-side.
 * - Cross-tour access is strictly denied: permissions from Tour A never apply to Tour B.
 * - Pending, suspended, and revoked memberships always evaluate to an empty permission set.
 */
object PermissionEvaluator {
    private val driverPermissions: Set<Permission> = setOf(
        Permission.TOUR_VIEW,
        Permission.BUS_VIEW,
        Permission.ROUTE_VIEW,
        Permission.ROUTE_UPDATE,
        Permission.LOCATION_VIEW,
        Permission.LOCATION_SHARE,
        Permission.ALERT_VIEW,
    )

    private val passengerPermissions: Set<Permission> = setOf(
        Permission.TOUR_VIEW,
        Permission.SEAT_VIEW,
        Permission.PAYMENT_VIEW,
        Permission.ROUTE_VIEW,
        Permission.LOCATION_VIEW,
        Permission.LOCATION_SHARE,
        Permission.ALERT_VIEW,
    )

    private val familyViewerPermissions: Set<Permission> = setOf(
        Permission.TOUR_VIEW,
        Permission.ROUTE_VIEW,
        Permission.LOCATION_VIEW,
        Permission.ALERT_VIEW,
    )

    fun effectivePermissions(membership: TourMembership?): Set<Permission> {
        if (membership == null || membership.status != MembershipStatus.APPROVED) {
            return emptySet()
        }
        return when (membership.role) {
            UserRole.SUPER_ADMIN -> Permission.entries.toSet()
            UserRole.TEAM_MEMBER -> membership.assignedPermissions
                .filterNot { it == Permission.PAYMENT_RECORD || it == Permission.SEAT_ASSIGN }
                .toSet() +
                (if (membership.canRecordPayments) setOf(Permission.PAYMENT_RECORD) else emptySet()) +
                (if (membership.canManageSeats) setOf(Permission.SEAT_ASSIGN) else emptySet())
            UserRole.DRIVER -> driverPermissions
            UserRole.PASSENGER -> passengerPermissions
            UserRole.FAMILY_VIEWER -> familyViewerPermissions
        }
    }

    fun hasPermission(
        membership: TourMembership?,
        targetTourId: String,
        permission: Permission,
    ): Boolean {
        if (membership == null) return false
        if (membership.status != MembershipStatus.APPROVED) return false
        if (membership.tourId != targetTourId) return false
        return permission in effectivePermissions(membership)
    }

    fun canViewPrivatePassengerRecords(
        membership: TourMembership?,
        targetTourId: String,
    ): Boolean = hasPermission(membership, targetTourId, Permission.PASSENGER_VIEW)

    fun canManagePayments(
        membership: TourMembership?,
        targetTourId: String,
    ): Boolean {
        if (membership?.role == UserRole.TEAM_MEMBER && !membership.canRecordPayments) return false
        return hasPermission(membership, targetTourId, Permission.PAYMENT_RECORD)
    }

    fun canManageSeats(
        membership: TourMembership?,
        targetTourId: String,
    ): Boolean {
        if (membership?.role == UserRole.TEAM_MEMBER && !membership.canManageSeats) return false
        return hasPermission(membership, targetTourId, Permission.SEAT_ASSIGN)
    }

    fun canInspectSeatPassengerDetails(
        membership: TourMembership?,
        targetTourId: String,
    ): Boolean {
        if (membership == null || membership.status != MembershipStatus.APPROVED) return false
        if (membership.tourId != targetTourId) return false
        if (membership.role == UserRole.SUPER_ADMIN) return true
        return membership.role == UserRole.TEAM_MEMBER &&
            (membership.canManageSeats || Permission.PASSENGER_VIEW in effectivePermissions(membership))
    }

    fun canViewTourPayments(
        membership: TourMembership?,
        targetTourId: String,
    ): Boolean {
        if (membership == null || membership.status != MembershipStatus.APPROVED) return false
        if (membership.tourId != targetTourId) return false
        // Family viewers are explicitly barred from payment visibility; passengers see own booking only.
        if (membership.role == UserRole.FAMILY_VIEWER || membership.role == UserRole.DRIVER) return false
        return Permission.PAYMENT_VIEW in effectivePermissions(membership)
    }

    fun canManageAdminActions(
        membership: TourMembership?,
        targetTourId: String,
    ): Boolean {
        if (membership == null || membership.status != MembershipStatus.APPROVED) return false
        if (membership.tourId != targetTourId) return false
        return membership.role == UserRole.SUPER_ADMIN ||
            Permission.TEAM_MANAGE in effectivePermissions(membership)
    }
}
