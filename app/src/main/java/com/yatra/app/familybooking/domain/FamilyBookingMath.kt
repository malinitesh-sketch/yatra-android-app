package com.yatra.app.familybooking.domain

import com.yatra.app.familybooking.domain.model.BookingFinancials
import com.yatra.app.familybooking.domain.model.BookingPaymentStatus
import java.math.BigDecimal
import java.math.RoundingMode

object FamilyBookingMath {
    fun paidAmountFromPayments(amounts: Iterable<BigDecimal>): BigDecimal {
        val total = amounts.fold(BigDecimal.ZERO) { sum, amount ->
            require(amount.signum() >= 0) { "Payment amounts cannot be negative." }
            sum.add(amount)
        }
        return total.setScale(2, RoundingMode.HALF_UP)
    }

    fun calculate(
        seatCount: Int,
        pricePerSeat: BigDecimal,
        approvedExtras: BigDecimal,
        discountAmount: BigDecimal,
        paidAmount: BigDecimal,
    ): BookingFinancials {
        require(seatCount > 0) { "A family booking must contain at least one seat." }
        require(pricePerSeat.signum() > 0) { "Price per seat must be greater than zero." }
        require(approvedExtras.signum() >= 0) { "Approved extras cannot be negative." }
        require(discountAmount.signum() >= 0) { "Discount cannot be negative." }
        require(paidAmount.signum() >= 0) { "Paid amount cannot be negative." }

        val total = pricePerSeat
            .multiply(BigDecimal.valueOf(seatCount.toLong()))
            .add(approvedExtras)
            .subtract(discountAmount)
            .setScale(2, RoundingMode.HALF_UP)
        require(total.signum() > 0) { "Booking total must be greater than zero." }
        require(paidAmount <= total) { "Payments cannot exceed the booking total." }

        val paid = paidAmount.setScale(2, RoundingMode.HALF_UP)
        val status = when {
            paid.signum() == 0 -> BookingPaymentStatus.PENDING
            paid == total -> BookingPaymentStatus.PAID
            else -> BookingPaymentStatus.PARTIAL
        }
        return BookingFinancials(
            totalAmount = total,
            paidAmount = paid,
            remainingBalance = total.subtract(paid).setScale(2, RoundingMode.HALF_UP),
            paymentStatus = status,
        )
    }
}
