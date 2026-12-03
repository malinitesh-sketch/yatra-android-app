package com.yatra.app.seatplanner.domain.repository

import com.yatra.app.auth.domain.model.AuthResult
import com.yatra.app.auth.domain.model.AuthSession
import com.yatra.app.seatplanner.domain.model.BusSeatPlan

interface SeatPlannerRepository {
    suspend fun fetchBusSeatPlans(
        session: AuthSession,
        tourId: String,
    ): AuthResult<List<BusSeatPlan>>

    suspend fun assignSeat(
        session: AuthSession,
        tourId: String,
        busId: String,
        seatId: String,
        bookingPassengerId: String,
    ): AuthResult<BusSeatPlan>

    suspend fun bulkAssignFamilySeats(
        session: AuthSession,
        tourId: String,
        busId: String,
        seatIds: List<String>,
        bookingPassengerIds: List<String>,
    ): AuthResult<BusSeatPlan>

    suspend fun reassignOrSwapSeat(
        session: AuthSession,
        tourId: String,
        busId: String,
        fromSeatId: String,
        toSeatId: String,
    ): AuthResult<BusSeatPlan>

    suspend fun setSeatBlocked(
        session: AuthSession,
        tourId: String,
        busId: String,
        seatId: String,
        blocked: Boolean,
        reason: String?,
    ): AuthResult<BusSeatPlan>
}
