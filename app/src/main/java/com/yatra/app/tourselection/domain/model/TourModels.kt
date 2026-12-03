package com.yatra.app.tourselection.domain.model

import com.yatra.app.permissions.Permission
import com.yatra.app.roles.UserRole

enum class TourStatus(val wireValue: String, val displayLabel: String) {
    UPCOMING("upcoming", "Upcoming"),
    ACTIVE("active", "Active"),
    COMPLETED("completed", "Completed"),
    CANCELLED("cancelled", "Cancelled");

    companion object {
        fun fromWireValue(raw: String?): TourStatus =
            entries.firstOrNull {
                it.wireValue.equals(raw?.trim(), ignoreCase = true) ||
                    it.name.equals(raw?.trim(), ignoreCase = true)
            } ?: UPCOMING
    }
}

enum class MembershipStatus(val wireValue: String, val displayLabel: String) {
    PENDING("pending", "Pending Approval"),
    APPROVED("approved", "Approved"),
    SUSPENDED("suspended", "Suspended"),
    REVOKED("revoked", "Revoked");

    val grantsAccess: Boolean
        get() = this == APPROVED

    companion object {
        /**
         * Fails closed: unrecognized statuses are never treated as APPROVED.
         */
        fun fromWireValue(raw: String?): MembershipStatus? {
            if (raw.isNullOrBlank()) return null
            val normalized = raw.trim().lowercase()
            return entries.firstOrNull {
                it.wireValue == normalized || it.name.lowercase() == normalized
            }
        }
    }
}

data class Tour(
    val id: String,
    val name: String,
    val description: String,
    val startLocation: String,
    val destination: String,
    val startDate: String,
    val endDate: String,
    val status: TourStatus = TourStatus.UPCOMING,
    val busCount: Int = 1,
    val passengerCount: Int = 0,
)

data class TourMembership(
    val id: String,
    val userId: String,
    val tourId: String,
    val tourName: String,
    val role: UserRole,
    val status: MembershipStatus,
    val assignedPermissions: Set<Permission> = emptySet(),
    val canRecordPayments: Boolean = false,
    val canManageSeats: Boolean = false,
    val assignedBusNumber: String? = null,
    val joinedAt: String? = null,
    val statusReason: String? = null,
)
