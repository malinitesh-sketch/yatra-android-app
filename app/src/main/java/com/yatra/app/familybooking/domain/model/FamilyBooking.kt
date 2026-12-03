package com.yatra.app.familybooking.domain.model

import java.math.BigDecimal

enum class BookingPaymentStatus(val displayLabel: String) {
    PENDING("Pending"),
    PARTIAL("Partial"),
    PAID("Paid");

    companion object {
        fun fromWireValue(value: String?): BookingPaymentStatus? =
            entries.firstOrNull { it.name.equals(value?.trim(), ignoreCase = true) }
    }
}

enum class SeatAllocationStatus(val displayLabel: String) {
    AVAILABLE("Available"),
    RESERVED("Reserved"),
    OCCUPIED("Occupied"),
    BLOCKED("Blocked");

    companion object {
        fun fromWireValue(value: String?): SeatAllocationStatus? =
            entries.firstOrNull { it.name.equals(value?.trim(), ignoreCase = true) }
    }
}

enum class PaymentMethod(val displayLabel: String) {
    CASH("Cash"),
    BANK_TRANSFER("Bank transfer"),
    UPI("UPI");

    companion object {
        fun fromWireValue(value: String?): PaymentMethod? =
            entries.firstOrNull { it.name.equals(value?.trim(), ignoreCase = true) }
    }
}

data class BookingPassenger(
    val id: String,
    val passengerUserId: String?,
    val name: String,
    val seatLabel: String?,
)

data class BookingPayment(
    val id: String,
    val amount: BigDecimal,
    val method: PaymentMethod,
    val paidAt: String,
    val referenceNote: String?,
    val recordedBy: String,
)

data class FamilyBooking(
    val id: String,
    val tourId: String,
    val familyCode: String,
    val familyName: String,
    val bookingCode: String,
    val seatCount: Int,
    val pricePerSeat: BigDecimal,
    val approvedExtras: BigDecimal,
    val discountAmount: BigDecimal,
    val totalAmount: BigDecimal,
    val paidAmount: BigDecimal,
    val remainingBalance: BigDecimal,
    val paymentStatus: BookingPaymentStatus,
    val seatAllocationStatus: SeatAllocationStatus,
    val passengers: List<BookingPassenger>,
    val payments: List<BookingPayment>,
)

data class RecordPaymentCommand(
    val bookingId: String,
    val tourId: String,
    val amount: BigDecimal,
    val method: PaymentMethod,
    val paidAt: String,
    val referenceNote: String?,
)

data class BookingFinancials(
    val totalAmount: BigDecimal,
    val paidAmount: BigDecimal,
    val remainingBalance: BigDecimal,
    val paymentStatus: BookingPaymentStatus,
)
