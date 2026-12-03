package com.yatra.app.seatplanner.domain

import com.yatra.app.familybooking.domain.model.BookingPaymentStatus
import com.yatra.app.familybooking.domain.model.SeatAllocationStatus
import com.yatra.app.seatplanner.domain.model.BusLayout
import com.yatra.app.seatplanner.domain.model.BusSeat
import com.yatra.app.seatplanner.domain.model.BusSeatPlan
import com.yatra.app.seatplanner.domain.model.SeatAssignment
import com.yatra.app.seatplanner.domain.model.SeatAuditAction
import com.yatra.app.seatplanner.domain.model.SeatAuditLogEntry
import com.yatra.app.seatplanner.domain.model.SeatLayoutType
import com.yatra.app.seatplanner.domain.model.SeatPosition
import com.yatra.app.seatplanner.domain.model.SeatVisualState
import com.yatra.app.seatplanner.domain.model.UnassignedPassenger

/**
 * Pure domain engine for 2D bus seat floorplan generation, conflict-free assignment,
 * atomic reassignment/swap, family bulk assignment, and audit trail recording.
 */
object SeatPlannerEngine {

    fun generateSeats(bus: BusLayout): List<BusSeat> {
        require(bus.totalSeats > 0) { "Bus total seats must be greater than zero." }
        val columns = bus.layoutType.seatsPerRow
        val colLetters = listOf('A', 'B', 'C', 'D', 'E')
        val seats = mutableListOf<BusSeat>()
        var created = 0
        var row = 1
        while (created < bus.totalSeats) {
            for (col in 0 until columns) {
                if (created >= bus.totalSeats) break
                val label = "$row${colLetters[col]}"
                val position = positionFor(bus.layoutType, col)
                seats.add(
                    BusSeat(
                        id = "${bus.id}-$label",
                        busId = bus.id,
                        tourId = bus.tourId,
                        seatLabel = label,
                        rowNumber = row,
                        seatColumn = col,
                        position = position,
                        allocationStatus = SeatAllocationStatus.AVAILABLE,
                    ),
                )
                created++
            }
            row++
        }
        return seats
    }

    fun positionFor(layoutType: SeatLayoutType, col: Int): SeatPosition = when (layoutType) {
        SeatLayoutType.TWO_BY_THREE -> when (col) {
            0, 4 -> SeatPosition.WINDOW
            1, 2 -> SeatPosition.AISLE
            else -> SeatPosition.MIDDLE
        }
        SeatLayoutType.TWO_BY_TWO -> when (col) {
            0, 3 -> SeatPosition.WINDOW
            else -> SeatPosition.AISLE
        }
    }

    fun seatStatusForPayment(paymentStatus: BookingPaymentStatus): SeatAllocationStatus = when (paymentStatus) {
        BookingPaymentStatus.PAID -> SeatAllocationStatus.OCCUPIED
        // Pending and partial payments MUST keep the seat reserved; never auto-release!
        BookingPaymentStatus.PENDING,
        BookingPaymentStatus.PARTIAL,
        -> SeatAllocationStatus.RESERVED
    }

    fun visualStateFor(seat: BusSeat, selectedSeatIds: Set<String>): SeatVisualState {
        if (seat.id in selectedSeatIds) return SeatVisualState.SELECTED
        return when (seat.allocationStatus) {
            SeatAllocationStatus.AVAILABLE -> SeatVisualState.AVAILABLE
            SeatAllocationStatus.RESERVED -> SeatVisualState.RESERVED
            SeatAllocationStatus.OCCUPIED -> SeatVisualState.OCCUPIED
            SeatAllocationStatus.BLOCKED -> SeatVisualState.BLOCKED
        }
    }

    fun matchesSearch(seat: BusSeat, query: String): Boolean {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return false
        if (seat.seatLabel.contains(trimmed, ignoreCase = true)) return true
        val assignment = seat.assignment ?: return false
        return assignment.passengerName.contains(trimmed, ignoreCase = true) ||
            (assignment.familyName?.contains(trimmed, ignoreCase = true) == true)
    }

    fun assignSingleSeat(
        plan: BusSeatPlan,
        seatId: String,
        passenger: UnassignedPassenger,
        actorUserId: String,
        timestamp: String = "Just now",
    ): Result<BusSeatPlan> {
        val targetSeat = plan.seats.firstOrNull { it.id == seatId }
            ?: return Result.failure(IllegalArgumentException("Selected seat was not found on this bus."))

        if (targetSeat.allocationStatus != SeatAllocationStatus.AVAILABLE || targetSeat.assignment != null) {
            return Result.failure(
                IllegalStateException("Seat ${targetSeat.seatLabel} is ${targetSeat.allocationStatus.displayLabel} and cannot be double-booked."),
            )
        }

        if (plan.seats.any { it.assignment?.bookingPassengerId == passenger.bookingPassengerId }) {
            return Result.failure(
                IllegalStateException("${passenger.passengerName} is already assigned to a seat. Use Reassign instead."),
            )
        }

        val newStatus = seatStatusForPayment(passenger.paymentStatus)
        val assignment = SeatAssignment(
            id = "assign-${targetSeat.id}-${passenger.bookingPassengerId}",
            seatId = targetSeat.id,
            seatLabel = targetSeat.seatLabel,
            bookingId = passenger.bookingId,
            bookingPassengerId = passenger.bookingPassengerId,
            passengerName = passenger.passengerName,
            familyId = passenger.familyId,
            familyName = passenger.familyName,
            paymentStatus = passenger.paymentStatus,
        )

        val updatedSeats = plan.seats.map { seat ->
            if (seat.id == targetSeat.id) {
                seat.copy(allocationStatus = newStatus, blockReason = null, assignment = assignment)
            } else {
                seat
            }
        }
        val remainingUnassigned = plan.unassignedPassengers.filterNot {
            it.bookingPassengerId == passenger.bookingPassengerId
        }
        val audit = SeatAuditLogEntry(
            id = "audit-${plan.auditLogs.size + 1}-${targetSeat.seatLabel}",
            tourId = plan.bus.tourId,
            busId = plan.bus.id,
            action = SeatAuditAction.ASSIGN,
            actorUserId = actorUserId,
            summary = "Assigned ${passenger.passengerName} to seat ${targetSeat.seatLabel} (${newStatus.displayLabel}).",
            oldSeatLabel = null,
            newSeatLabel = targetSeat.seatLabel,
            passengerName = passenger.passengerName,
            createdAt = timestamp,
        )

        return Result.success(
            plan.copy(
                seats = updatedSeats,
                unassignedPassengers = remainingUnassigned,
                auditLogs = listOf(audit) + plan.auditLogs,
            ),
        )
    }

    fun bulkAssignFamilySeats(
        plan: BusSeatPlan,
        seatIds: List<String>,
        passengers: List<UnassignedPassenger>,
        actorUserId: String,
        timestamp: String = "Just now",
    ): Result<BusSeatPlan> {
        if (passengers.isEmpty()) {
            return Result.failure(IllegalArgumentException("Select at least one family passenger to assign."))
        }
        val distinctSeatIds = seatIds.distinct()
        if (distinctSeatIds.size != seatIds.size) {
            return Result.failure(IllegalArgumentException("Duplicate seats selected for family assignment."))
        }
        if (distinctSeatIds.size != passengers.size) {
            return Result.failure(
                IllegalArgumentException("Select ${passengers.size} available seats for ${passengers.size} family passengers."),
            )
        }

        val seatMap = plan.seats.associateBy { it.id }
        val targetSeats = distinctSeatIds.map { id ->
            seatMap[id] ?: return Result.failure(IllegalArgumentException("Seat $id does not exist on this bus."))
        }

        val unavailable = targetSeats.firstOrNull {
            it.allocationStatus != SeatAllocationStatus.AVAILABLE || it.assignment != null
        }
        if (unavailable != null) {
            return Result.failure(
                IllegalStateException("Seat ${unavailable.seatLabel} is ${unavailable.allocationStatus.displayLabel} and cannot be assigned."),
            )
        }

        val alreadyAssigned = passengers.firstOrNull { p ->
            plan.seats.any { it.assignment?.bookingPassengerId == p.bookingPassengerId }
        }
        if (alreadyAssigned != null) {
            return Result.failure(
                IllegalStateException("${alreadyAssigned.passengerName} is already assigned to another seat."),
            )
        }

        val newAssignmentsBySeatId = targetSeats.zip(passengers).associate { (seat, passenger) ->
            val assignment = SeatAssignment(
                id = "assign-${seat.id}-${passenger.bookingPassengerId}",
                seatId = seat.id,
                seatLabel = seat.seatLabel,
                bookingId = passenger.bookingId,
                bookingPassengerId = passenger.bookingPassengerId,
                passengerName = passenger.passengerName,
                familyId = passenger.familyId,
                familyName = passenger.familyName,
                paymentStatus = passenger.paymentStatus,
            )
            seat.id to (seatStatusForPayment(passenger.paymentStatus) to assignment)
        }

        val assignedPassengerIds = passengers.mapTo(mutableSetOf()) { it.bookingPassengerId }
        val updatedSeats = plan.seats.map { seat ->
            val pair = newAssignmentsBySeatId[seat.id]
            if (pair != null) {
                seat.copy(allocationStatus = pair.first, blockReason = null, assignment = pair.second)
            } else {
                seat
            }
        }
        val remainingUnassigned = plan.unassignedPassengers.filterNot { it.bookingPassengerId in assignedPassengerIds }
        val familyTitle = passengers.firstNotNullOfOrNull { it.familyName } ?: "Family Group"
        val seatLabels = targetSeats.joinToString(", ") { it.seatLabel }
        val audit = SeatAuditLogEntry(
            id = "audit-${plan.auditLogs.size + 1}-bulk",
            tourId = plan.bus.tourId,
            busId = plan.bus.id,
            action = SeatAuditAction.BULK_ASSIGN,
            actorUserId = actorUserId,
            summary = "Bulk-assigned $familyTitle (${passengers.size} passengers) to seats $seatLabels.",
            oldSeatLabel = null,
            newSeatLabel = seatLabels,
            passengerName = passengers.joinToString(", ") { it.passengerName },
            createdAt = timestamp,
        )

        return Result.success(
            plan.copy(
                seats = updatedSeats,
                unassignedPassengers = remainingUnassigned,
                auditLogs = listOf(audit) + plan.auditLogs,
            ),
        )
    }

    fun reassignOrSwapSeat(
        plan: BusSeatPlan,
        fromSeatId: String,
        toSeatId: String,
        actorUserId: String,
        timestamp: String = "Just now",
    ): Result<BusSeatPlan> {
        if (fromSeatId == toSeatId) {
            return Result.failure(IllegalArgumentException("Select a different target seat."))
        }
        val sourceSeat = plan.seats.firstOrNull { it.id == fromSeatId }
            ?: return Result.failure(IllegalArgumentException("Source seat not found."))
        val targetSeat = plan.seats.firstOrNull { it.id == toSeatId }
            ?: return Result.failure(IllegalArgumentException("Target seat not found."))

        val sourceAssignment = sourceSeat.assignment
            ?: return Result.failure(IllegalStateException("Seat ${sourceSeat.seatLabel} has no assigned passenger to move."))

        if (targetSeat.allocationStatus == SeatAllocationStatus.BLOCKED) {
            return Result.failure(
                IllegalStateException("Seat ${targetSeat.seatLabel} is blocked. Unblock it before assigning a passenger."),
            )
        }

        val targetAssignment = targetSeat.assignment
        return if (targetAssignment == null) {
            // Reassign into available seat while preserving payment-based seat status
            val preservedStatus = seatStatusForPayment(sourceAssignment.paymentStatus)
            val movedAssignment = sourceAssignment.copy(
                seatId = targetSeat.id,
                seatLabel = targetSeat.seatLabel,
            )
            val updatedSeats = plan.seats.map { seat ->
                when (seat.id) {
                    sourceSeat.id -> seat.copy(allocationStatus = SeatAllocationStatus.AVAILABLE, assignment = null)
                    targetSeat.id -> seat.copy(allocationStatus = preservedStatus, blockReason = null, assignment = movedAssignment)
                    else -> seat
                }
            }
            val audit = SeatAuditLogEntry(
                id = "audit-${plan.auditLogs.size + 1}-${sourceSeat.seatLabel}-${targetSeat.seatLabel}",
                tourId = plan.bus.tourId,
                busId = plan.bus.id,
                action = SeatAuditAction.REASSIGN,
                actorUserId = actorUserId,
                summary = "Reassigned ${sourceAssignment.passengerName} from ${sourceSeat.seatLabel} to ${targetSeat.seatLabel}.",
                oldSeatLabel = sourceSeat.seatLabel,
                newSeatLabel = targetSeat.seatLabel,
                passengerName = sourceAssignment.passengerName,
                createdAt = timestamp,
            )
            Result.success(plan.copy(seats = updatedSeats, auditLogs = listOf(audit) + plan.auditLogs))
        } else {
            // Atomic swap without double-booking
            val newSourceStatus = seatStatusForPayment(targetAssignment.paymentStatus)
            val newTargetStatus = seatStatusForPayment(sourceAssignment.paymentStatus)
            val movedToSource = targetAssignment.copy(seatId = sourceSeat.id, seatLabel = sourceSeat.seatLabel)
            val movedToTarget = sourceAssignment.copy(seatId = targetSeat.id, seatLabel = targetSeat.seatLabel)
            val updatedSeats = plan.seats.map { seat ->
                when (seat.id) {
                    sourceSeat.id -> seat.copy(allocationStatus = newSourceStatus, assignment = movedToSource)
                    targetSeat.id -> seat.copy(allocationStatus = newTargetStatus, assignment = movedToTarget)
                    else -> seat
                }
            }
            val audit = SeatAuditLogEntry(
                id = "audit-${plan.auditLogs.size + 1}-swap-${sourceSeat.seatLabel}-${targetSeat.seatLabel}",
                tourId = plan.bus.tourId,
                busId = plan.bus.id,
                action = SeatAuditAction.SWAP,
                actorUserId = actorUserId,
                summary = "Swapped ${sourceAssignment.passengerName} (${sourceSeat.seatLabel}) <-> ${targetAssignment.passengerName} (${targetSeat.seatLabel}).",
                oldSeatLabel = sourceSeat.seatLabel,
                newSeatLabel = targetSeat.seatLabel,
                passengerName = "${sourceAssignment.passengerName} / ${targetAssignment.passengerName}",
                createdAt = timestamp,
            )
            Result.success(plan.copy(seats = updatedSeats, auditLogs = listOf(audit) + plan.auditLogs))
        }
    }

    fun setSeatBlocked(
        plan: BusSeatPlan,
        seatId: String,
        blocked: Boolean,
        reason: String? = null,
        actorUserId: String,
        timestamp: String = "Just now",
    ): Result<BusSeatPlan> {
        val seat = plan.seats.firstOrNull { it.id == seatId }
            ?: return Result.failure(IllegalArgumentException("Selected seat was not found."))

        if (blocked) {
            if (seat.assignment != null ||
                seat.allocationStatus == SeatAllocationStatus.RESERVED ||
                seat.allocationStatus == SeatAllocationStatus.OCCUPIED
            ) {
                return Result.failure(
                    IllegalStateException("Seat ${seat.seatLabel} is assigned to a passenger. Reassign the passenger before blocking."),
                )
            }
            if (seat.allocationStatus == SeatAllocationStatus.BLOCKED) {
                return Result.failure(IllegalStateException("Seat ${seat.seatLabel} is already blocked."))
            }
            val blockLabel = reason?.trim()?.takeIf { it.isNotEmpty() } ?: "Staff Reserve"
            val updatedSeats = plan.seats.map {
                if (it.id == seatId) it.copy(allocationStatus = SeatAllocationStatus.BLOCKED, blockReason = blockLabel) else it
            }
            val audit = SeatAuditLogEntry(
                id = "audit-${plan.auditLogs.size + 1}-block-${seat.seatLabel}",
                tourId = plan.bus.tourId,
                busId = plan.bus.id,
                action = SeatAuditAction.BLOCK,
                actorUserId = actorUserId,
                summary = "Blocked seat ${seat.seatLabel} ($blockLabel).",
                oldSeatLabel = seat.seatLabel,
                newSeatLabel = seat.seatLabel,
                passengerName = null,
                createdAt = timestamp,
            )
            return Result.success(plan.copy(seats = updatedSeats, auditLogs = listOf(audit) + plan.auditLogs))
        } else {
            if (seat.allocationStatus != SeatAllocationStatus.BLOCKED) {
                return Result.failure(IllegalStateException("Seat ${seat.seatLabel} is not blocked."))
            }
            val updatedSeats = plan.seats.map {
                if (it.id == seatId) it.copy(allocationStatus = SeatAllocationStatus.AVAILABLE, blockReason = null) else it
            }
            val audit = SeatAuditLogEntry(
                id = "audit-${plan.auditLogs.size + 1}-unblock-${seat.seatLabel}",
                tourId = plan.bus.tourId,
                busId = plan.bus.id,
                action = SeatAuditAction.UNBLOCK,
                actorUserId = actorUserId,
                summary = "Unblocked seat ${seat.seatLabel}.",
                oldSeatLabel = seat.seatLabel,
                newSeatLabel = seat.seatLabel,
                passengerName = null,
                createdAt = timestamp,
            )
            return Result.success(plan.copy(seats = updatedSeats, auditLogs = listOf(audit) + plan.auditLogs))
        }
    }
}
