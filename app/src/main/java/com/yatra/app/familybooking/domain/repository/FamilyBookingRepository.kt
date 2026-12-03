package com.yatra.app.familybooking.domain.repository

import com.yatra.app.auth.domain.model.AuthResult
import com.yatra.app.auth.domain.model.AuthSession
import com.yatra.app.familybooking.domain.model.FamilyBooking
import com.yatra.app.familybooking.domain.model.RecordPaymentCommand

interface FamilyBookingRepository {
    suspend fun fetchBookings(
        session: AuthSession,
        tourId: String,
    ): AuthResult<List<FamilyBooking>>

    suspend fun fetchBooking(
        session: AuthSession,
        bookingId: String,
        tourId: String,
    ): AuthResult<FamilyBooking>

    suspend fun recordPayment(
        session: AuthSession,
        command: RecordPaymentCommand,
    ): AuthResult<FamilyBooking>
}
