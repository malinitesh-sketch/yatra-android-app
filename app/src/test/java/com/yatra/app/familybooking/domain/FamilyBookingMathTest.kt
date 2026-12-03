package com.yatra.app.familybooking.domain

import com.yatra.app.familybooking.domain.model.BookingPaymentStatus
import com.yatra.app.familybooking.domain.model.BookingPayment
import com.yatra.app.familybooking.domain.model.FamilyBooking
import com.yatra.app.familybooking.domain.model.PaymentMethod
import com.yatra.app.familybooking.domain.model.SeatAllocationStatus
import java.math.BigDecimal
import org.junit.Assert.assertEquals
import org.junit.Test

class FamilyBookingMathTest {
    @Test
    fun familyBookingCalculatesTotalAndBalanceUsingInrAmounts() {
        val totals = FamilyBookingMath.calculate(
            seatCount = 3,
            pricePerSeat = BigDecimal("3000.00"),
            approvedExtras = BigDecimal("500.00"),
            discountAmount = BigDecimal("200.00"),
            paidAmount = BigDecimal("1000.00"),
        )

        assertEquals(BigDecimal("9300.00"), totals.totalAmount)
        assertEquals(BigDecimal("1000.00"), totals.paidAmount)
        assertEquals(BigDecimal("8300.00"), totals.remainingBalance)
        assertEquals(BookingPaymentStatus.PARTIAL, totals.paymentStatus)
    }

    @Test
    fun partialCashPaymentsAreSummedAndMarkBookingPartial() {
        val payments = listOf(
            BookingPayment("cash-1", BigDecimal("400.00"), PaymentMethod.CASH, "2026-12-01", null, "admin-1"),
            BookingPayment("cash-2", BigDecimal("600.00"), PaymentMethod.CASH, "2026-12-02", null, "admin-1"),
        )
        val paid = FamilyBookingMath.paidAmountFromPayments(
            payments.map { it.amount },
        )
        val totals = FamilyBookingMath.calculate(
            seatCount = 3,
            pricePerSeat = BigDecimal("3000.00"),
            approvedExtras = BigDecimal.ZERO,
            discountAmount = BigDecimal.ZERO,
            paidAmount = paid,
        )

        assertEquals(BigDecimal("1000.00"), paid)
        assertEquals(BigDecimal("8000.00"), totals.remainingBalance)
        assertEquals(BookingPaymentStatus.PARTIAL, totals.paymentStatus)
    }

    @Test
    fun pendingDuesDoNotChangeReservedSeatAllocation() {
        val booking = FamilyBooking(
            id = "booking-1",
            tourId = "tour-1",
            familyCode = "FAM-001",
            familyName = "Mali Family",
            bookingCode = "BOOK-001",
            seatCount = 3,
            pricePerSeat = BigDecimal("3000.00"),
            approvedExtras = BigDecimal.ZERO,
            discountAmount = BigDecimal.ZERO,
            totalAmount = BigDecimal("9000.00"),
            paidAmount = BigDecimal.ZERO,
            remainingBalance = BigDecimal("9000.00"),
            paymentStatus = BookingPaymentStatus.PENDING,
            seatAllocationStatus = SeatAllocationStatus.RESERVED,
            passengers = emptyList(),
            payments = emptyList(),
        )
        val totals = FamilyBookingMath.calculate(
            seatCount = booking.seatCount,
            pricePerSeat = booking.pricePerSeat,
            approvedExtras = booking.approvedExtras,
            discountAmount = booking.discountAmount,
            paidAmount = booking.paidAmount,
        )
        val updatedBooking = booking.copy(paymentStatus = totals.paymentStatus)

        assertEquals(BookingPaymentStatus.PENDING, updatedBooking.paymentStatus)
        assertEquals(SeatAllocationStatus.RESERVED, updatedBooking.seatAllocationStatus)
    }
}
