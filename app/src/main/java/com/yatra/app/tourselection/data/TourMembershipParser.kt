package com.yatra.app.tourselection.data

import com.yatra.app.permissions.Permission
import com.yatra.app.roles.UserRole
import com.yatra.app.tourselection.domain.model.MembershipStatus
import com.yatra.app.tourselection.domain.model.Tour
import com.yatra.app.tourselection.domain.model.TourMembership
import com.yatra.app.tourselection.domain.model.TourStatus

/**
 * Pure-Kotlin fail-closed parser for tour membership records.
 * Unknown roles or statuses are rejected (return null) rather than elevated.
 */
object TourMembershipParser {
    fun parseMembership(
        id: String,
        userId: String,
        tourId: String,
        tourName: String,
        rawRole: String?,
        rawStatus: String?,
        rawPermissions: List<String> = emptyList(),
        canRecordPayments: Boolean = false,
        canManageSeats: Boolean = false,
        assignedBusNumber: String? = null,
        joinedAt: String? = null,
        statusReason: String? = null,
    ): TourMembership? {
        val role = UserRole.fromWireValue(rawRole) ?: return null
        val status = MembershipStatus.fromWireValue(rawStatus) ?: return null
        val permissions = rawPermissions.mapNotNull(Permission::fromWireValue).toSet()
        return TourMembership(
            id = id,
            userId = userId,
            tourId = tourId,
            tourName = tourName,
            role = role,
            status = status,
            assignedPermissions = permissions,
            canRecordPayments = canRecordPayments,
            canManageSeats = canManageSeats,
            assignedBusNumber = assignedBusNumber,
            joinedAt = joinedAt,
            statusReason = statusReason,
        )
    }

    fun parseTour(
        id: String,
        name: String,
        description: String,
        startLocation: String,
        destination: String,
        startDate: String,
        endDate: String,
        rawStatus: String?,
        busCount: Int = 1,
        passengerCount: Int = 0,
    ): Tour = Tour(
        id = id,
        name = name,
        description = description,
        startLocation = startLocation,
        destination = destination,
        startDate = startDate,
        endDate = endDate,
        status = TourStatus.fromWireValue(rawStatus),
        busCount = busCount,
        passengerCount = passengerCount,
    )
}
