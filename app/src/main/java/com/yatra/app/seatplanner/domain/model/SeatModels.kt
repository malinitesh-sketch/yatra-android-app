package com.yatra.app.seatplanner.domain.model

import com.yatra.app.familybooking.domain.model.BookingPaymentStatus
import com.yatra.app.familybooking.domain.model.SeatAllocationStatus

enum class SeatLayoutType(
    val wireValue: String,
    val displayLabel: String,
    val leftColumns: Int,
    val rightColumns: Int,
) {
    TWO_BY_THREE("2+3", "2 + 3 Coach", leftColumns = 2, rightColumns = 3),
    TWO_BY_TWO("2+2", "2 + 2 Coach", leftColumns = 2, rightColumns = 2);

    val seatsPerRow: Int
        get() = leftColumns + rightColumns

    companion object {
        fun fromWireValue(raw: String?): SeatLayoutType =
            entries.firstOrNull {
                it.wireValue.equals(raw?.trim(), ignoreCase = true) ||
                    it.name.equals(raw?.trim(), ignoreCase = true)
            } ?: TWO_BY_THREE
    }
}

enum class SeatPosition(val displayLabel: String) {
    WINDOW("Window"),
    MIDDLE("Middle"),
    AISLE("Aisle"),
}

enum class SeatVisualState(val displayLabel: String) {
    AVAILABLE("Available"),
    RESERVED("Reserved"),
    OCCUPIED("Occupied"),
    BLOCKED("Blocked"),
    SELECTED("Selected"),
}

enum class SeatAuditAction(val wireValue: String, val displayLabel: String) {
    ASSIGN("ASSIGN", "Assigned"),
    REASSIGN("REASSIGN", "Reassigned"),
    SWAP("SWAP", "Swapped"),
    BULK_ASSIGN("BULK_ASSIGN", "Family Bulk Assigned"),
    BLOCK("BLOCK", "Blocked"),
    UNBLOCK("UNBLOCK", "Unblocked"),
    UNASSIGN("UNASSIGN", "Unassigned");

    companion object {
        fun fromWireValue(raw: String?): SeatAuditAction =
            entries.firstOrNull {
                it.wireValue.equals(raw?.trim(), ignoreCase = true) ||
                    it.name.equals(raw?.trim(), ignoreCase = true)
            } ?: ASSIGN
    }
}

data class BusLayout(
    val id: String,
    val tourId: String,
    val busNumber: String,
    val busName: String,
    val layoutType: SeatLayoutType,
    val totalSeats: Int,
    val driverName: String? = null,
)

data class SeatAssignment(
    val id: String,
    val seatId: String,
    val seatLabel: String,
    val bookingId: String,
    val bookingPassengerId: String,
    val passengerName: String,
    val familyId: String?,
    val familyName: String?,
    val paymentStatus: BookingPaymentStatus,
) {
    val initials: String
        get() = passengerName
            .trim()
            .split(Regex("\\s+"))
            .filter { it.isNotBlank() }
            .take(2)
            .joinToString("") { it.first().uppercaseChar().toString() }
            .ifBlank { "PA" }
}

data class BusSeat(
    val id: String,
    val busId: String,
    val tourId: String,
    val seatLabel: String,
    val rowNumber: Int,
    val seatColumn: Int,
    val position: SeatPosition,
    val allocationStatus: SeatAllocationStatus,
    val blockReason: String? = null,
    val assignment: SeatAssignment? = null,
)

data class UnassignedPassenger(
    val bookingPassengerId: String,
    val bookingId: String,
    val passengerName: String,
    val familyId: String?,
    val familyName: String?,
    val paymentStatus: BookingPaymentStatus,
)

data class SeatAuditLogEntry(
    val id: String,
    val tourId: String,
    val busId: String,
    val action: SeatAuditAction,
    val actorUserId: String,
    val summary: String,
    val oldSeatLabel: String?,
    val newSeatLabel: String?,
    val passengerName: String?,
    val createdAt: String,
)

enum class SeatViewMode(val displayLabel: String) {
    TWO_D("2D View"),
    THREE_D("3D View"),
}

data class CabinCameraState(
    val pitchDegrees: Float = DEFAULT_PITCH,
    val yawDegrees: Float = DEFAULT_YAW,
    val zoomScale: Float = DEFAULT_ZOOM,
) {
    fun rotateBy(deltaYaw: Float, deltaPitch: Float = 0f): CabinCameraState = copy(
        yawDegrees = (yawDegrees + deltaYaw).coerceIn(MIN_YAW, MAX_YAW),
        pitchDegrees = (pitchDegrees + deltaPitch).coerceIn(MIN_PITCH, MAX_PITCH),
    )

    fun zoomBy(deltaZoom: Float): CabinCameraState = copy(
        zoomScale = (zoomScale + deltaZoom).coerceIn(MIN_ZOOM, MAX_ZOOM),
    )

    fun reset(): CabinCameraState = CabinCameraState()

    companion object {
        const val DEFAULT_PITCH = 26f
        const val DEFAULT_YAW = 0f
        const val DEFAULT_ZOOM = 1.0f
        const val MIN_PITCH = 8f
        const val MAX_PITCH = 42f
        const val MIN_YAW = -24f
        const val MAX_YAW = 24f
        const val MIN_ZOOM = 0.82f
        const val MAX_ZOOM = 1.25f
    }
}

data class BusSeatPlan(
    val bus: BusLayout,
    val seats: List<BusSeat>,
    val unassignedPassengers: List<UnassignedPassenger> = emptyList(),
    val auditLogs: List<SeatAuditLogEntry> = emptyList(),
)
