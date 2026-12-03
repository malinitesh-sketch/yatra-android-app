package com.yatra.app.seatplanner.domain

import com.yatra.app.familybooking.domain.model.BookingPaymentStatus
import com.yatra.app.familybooking.domain.model.SeatAllocationStatus
import com.yatra.app.seatplanner.domain.model.BusLayout
import com.yatra.app.seatplanner.domain.model.BusSeatPlan
import com.yatra.app.seatplanner.domain.model.SeatAuditAction
import com.yatra.app.seatplanner.domain.model.SeatLayoutType
import com.yatra.app.seatplanner.domain.model.SeatPosition
import com.yatra.app.seatplanner.domain.model.UnassignedPassenger
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SeatPlannerEngineTest {
    private val coach2x3 = BusLayout(
        id = "bus-1",
        tourId = "tour-1",
        busNumber = "GJ-06-AZ-4512",
        busName = "Saurashtra Express",
        layoutType = SeatLayoutType.TWO_BY_THREE,
        totalSeats = 56,
        driverName = "Ramesh",
    )

    private val coach2x2 = BusLayout(
        id = "bus-2",
        tourId = "tour-1",
        busNumber = "GJ-06-AZ-8899",
        busName = "Dwarka Deluxe",
        layoutType = SeatLayoutType.TWO_BY_TWO,
        totalSeats = 40,
    )

    private fun initialPlan(bus: BusLayout = coach2x3): BusSeatPlan =
        BusSeatPlan(bus = bus, seats = SeatPlannerEngine.generateSeats(bus))

    @Test
    fun generatesConfigurableTwoByThreeAndTwoByTwoLayouts() {
        val seats2x3 = SeatPlannerEngine.generateSeats(coach2x3)
        assertEquals(56, seats2x3.size)
        assertEquals("1A", seats2x3.first().seatLabel)
        assertEquals(SeatPosition.WINDOW, seats2x3.first().position)
        assertEquals("1B", seats2x3[1].seatLabel)
        assertEquals(SeatPosition.AISLE, seats2x3[1].position)
        assertEquals("1D", seats2x3[3].seatLabel)
        assertEquals(SeatPosition.MIDDLE, seats2x3[3].position)

        val seats2x2 = SeatPlannerEngine.generateSeats(coach2x2)
        assertEquals(40, seats2x2.size)
        assertEquals("1A", seats2x2.first().seatLabel)
        assertEquals("1D", seats2x2[3].seatLabel)
        assertEquals(SeatPosition.WINDOW, seats2x2[3].position)
        assertEquals(10, seats2x2.last().rowNumber)
    }

    @Test
    fun singleSeatAssignmentPreventsDoubleBookingSeatOrPassenger() {
        val passengerA = UnassignedPassenger(
            bookingPassengerId = "p-1",
            bookingId = "b-1",
            passengerName = "Sureshbhai Mali",
            familyId = "fam-1",
            familyName = "Mali Family",
            paymentStatus = BookingPaymentStatus.PAID,
        )
        val passengerB = UnassignedPassenger(
            bookingPassengerId = "p-2",
            bookingId = "b-2",
            passengerName = "Asha Patel",
            familyId = "fam-2",
            familyName = "Patel Family",
            paymentStatus = BookingPaymentStatus.PENDING,
        )

        val plan1 = SeatPlannerEngine.assignSingleSeat(
            plan = initialPlan(),
            seatId = "bus-1-1A",
            passenger = passengerA,
            actorUserId = "admin-1",
        ).getOrThrow()

        val assignedSeat = plan1.seats.first { it.id == "bus-1-1A" }
        assertEquals(SeatAllocationStatus.OCCUPIED, assignedSeat.allocationStatus)
        assertEquals("Sureshbhai Mali", assignedSeat.assignment?.passengerName)

        // Cannot double-book the same seat with another passenger
        val doubleBookSeat = SeatPlannerEngine.assignSingleSeat(
            plan = plan1,
            seatId = "bus-1-1A",
            passenger = passengerB,
            actorUserId = "admin-1",
        )
        assertTrue(doubleBookSeat.isFailure)

        // Cannot double-book the same passenger onto another available seat
        val doubleBookPassenger = SeatPlannerEngine.assignSingleSeat(
            plan = plan1,
            seatId = "bus-1-1B",
            passenger = passengerA,
            actorUserId = "admin-1",
        )
        assertTrue(doubleBookPassenger.isFailure)
    }

    @Test
    fun pendingOrPartialPaymentsReserveSeatAndNeverAutoRelease() {
        val pendingPassenger = UnassignedPassenger(
            bookingPassengerId = "p-pending",
            bookingId = "b-mali",
            passengerName = "Kavitaben Mali",
            familyId = "fam-1",
            familyName = "Mali Family",
            paymentStatus = BookingPaymentStatus.PARTIAL,
        )

        val plan = SeatPlannerEngine.assignSingleSeat(
            plan = initialPlan(),
            seatId = "bus-1-2A",
            passenger = pendingPassenger,
            actorUserId = "admin-1",
        ).getOrThrow()

        val seat = plan.seats.first { it.id == "bus-1-2A" }
        assertEquals(SeatAllocationStatus.RESERVED, seat.allocationStatus)
        assertEquals(SeatAllocationStatus.RESERVED, SeatPlannerEngine.seatStatusForPayment(BookingPaymentStatus.PENDING))
        assertEquals(SeatAllocationStatus.RESERVED, SeatPlannerEngine.seatStatusForPayment(BookingPaymentStatus.PARTIAL))
    }

    @Test
    fun bulkAssignFamilySeatsAssignsAllAtomicallyAndRejectsUnavailableSeats() {
        val family = listOf(
            UnassignedPassenger("p1", "b1", "Sureshbhai Mali", "fam-1", "Mali Family", BookingPaymentStatus.PARTIAL),
            UnassignedPassenger("p2", "b1", "Kavitaben Mali", "fam-1", "Mali Family", BookingPaymentStatus.PARTIAL),
            UnassignedPassenger("p3", "b1", "Rohan Mali", "fam-1", "Mali Family", BookingPaymentStatus.PARTIAL),
        )
        val base = SeatPlannerEngine.setSeatBlocked(initialPlan(), "bus-1-1C", blocked = true, reason = "Staff", actorUserId = "admin-1").getOrThrow()

        val conflict = SeatPlannerEngine.bulkAssignFamilySeats(
            plan = base,
            seatIds = listOf("bus-1-1A", "bus-1-1B", "bus-1-1C"),
            passengers = family,
            actorUserId = "admin-1",
        )
        assertTrue(conflict.isFailure)

        val success = SeatPlannerEngine.bulkAssignFamilySeats(
            plan = base,
            seatIds = listOf("bus-1-2A", "bus-1-2B", "bus-1-2C"),
            passengers = family,
            actorUserId = "admin-1",
        ).getOrThrow()

        assertEquals(3, success.seats.count { it.assignment?.familyId == "fam-1" })
        assertEquals(SeatAuditAction.BULK_ASSIGN, success.auditLogs.first().action)
    }

    @Test
    fun reassignAndSwapPreventDoubleBookingAndRecordAuditLogs() {
        val p1 = UnassignedPassenger("p1", "b1", "Sureshbhai Mali", "fam-1", "Mali Family", BookingPaymentStatus.PARTIAL)
        val p2 = UnassignedPassenger("p2", "b2", "Asha Patel", "fam-2", "Patel Family", BookingPaymentStatus.PAID)

        var plan = SeatPlannerEngine.assignSingleSeat(initialPlan(), "bus-1-1A", p1, "admin-1").getOrThrow()
        plan = SeatPlannerEngine.assignSingleSeat(plan, "bus-1-1B", p2, "admin-1").getOrThrow()

        // Reassign p1 from 1A to available 1C
        val reassigned = SeatPlannerEngine.reassignOrSwapSeat(plan, "bus-1-1A", "bus-1-1C", "admin-1").getOrThrow()
        assertNull(reassigned.seats.first { it.id == "bus-1-1A" }.assignment)
        assertEquals(SeatAllocationStatus.AVAILABLE, reassigned.seats.first { it.id == "bus-1-1A" }.allocationStatus)
        assertEquals("Sureshbhai Mali", reassigned.seats.first { it.id == "bus-1-1C" }.assignment?.passengerName)
        assertEquals(SeatAllocationStatus.RESERVED, reassigned.seats.first { it.id == "bus-1-1C" }.allocationStatus)
        assertEquals(SeatAuditAction.REASSIGN, reassigned.auditLogs.first().action)
        assertEquals("1A", reassigned.auditLogs.first().oldSeatLabel)
        assertEquals("1C", reassigned.auditLogs.first().newSeatLabel)

        // Swap p1 (1C, RESERVED) and p2 (1B, OCCUPIED)
        val swapped = SeatPlannerEngine.reassignOrSwapSeat(reassigned, "bus-1-1C", "bus-1-1B", "admin-1").getOrThrow()
        val seat1B = swapped.seats.first { it.id == "bus-1-1B" }
        val seat1C = swapped.seats.first { it.id == "bus-1-1C" }
        assertEquals("Sureshbhai Mali", seat1B.assignment?.passengerName)
        assertEquals(SeatAllocationStatus.RESERVED, seat1B.allocationStatus)
        assertEquals("Asha Patel", seat1C.assignment?.passengerName)
        assertEquals(SeatAllocationStatus.OCCUPIED, seat1C.allocationStatus)
        assertEquals(1, swapped.seats.count { it.assignment?.bookingPassengerId == "p1" })
        assertEquals(1, swapped.seats.count { it.assignment?.bookingPassengerId == "p2" })
        assertEquals(SeatAuditAction.SWAP, swapped.auditLogs.first().action)
    }

    @Test
    fun blockingProtectsAssignedSeatsAndSearchMatchesNameOrFamily() {
        val p1 = UnassignedPassenger("p1", "b1", "Kavitaben Mali", "fam-1", "Mali Family", BookingPaymentStatus.PAID)
        val plan = SeatPlannerEngine.assignSingleSeat(initialPlan(), "bus-1-1A", p1, "admin-1").getOrThrow()

        val blockAssigned = SeatPlannerEngine.setSeatBlocked(plan, "bus-1-1A", blocked = true, reason = "Broken", actorUserId = "admin-1")
        assertTrue(blockAssigned.isFailure)

        val blocked = SeatPlannerEngine.setSeatBlocked(plan, "bus-1-1E", blocked = true, reason = "Staff", actorUserId = "admin-1").getOrThrow()
        assertEquals(SeatAllocationStatus.BLOCKED, blocked.seats.first { it.id == "bus-1-1E" }.allocationStatus)
        assertEquals(SeatAuditAction.BLOCK, blocked.auditLogs.first().action)

        val seat1A = blocked.seats.first { it.id == "bus-1-1A" }
        val seat1B = blocked.seats.first { it.id == "bus-1-1B" }
        assertTrue(SeatPlannerEngine.matchesSearch(seat1A, "Kavita"))
        assertTrue(SeatPlannerEngine.matchesSearch(seat1A, "Mali"))
        assertFalse(SeatPlannerEngine.matchesSearch(seat1B, "Kavita"))
    }
}
