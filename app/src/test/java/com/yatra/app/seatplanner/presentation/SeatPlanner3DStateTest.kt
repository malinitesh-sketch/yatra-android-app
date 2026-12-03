package com.yatra.app.seatplanner.presentation

import com.yatra.app.auth.domain.model.AuthError
import com.yatra.app.auth.domain.model.AuthResult
import com.yatra.app.auth.domain.model.AuthSession
import com.yatra.app.familybooking.domain.model.BookingPaymentStatus
import com.yatra.app.roles.UserRole
import com.yatra.app.seatplanner.domain.SeatPlannerEngine
import com.yatra.app.seatplanner.domain.model.BusLayout
import com.yatra.app.seatplanner.domain.model.BusSeatPlan
import com.yatra.app.seatplanner.domain.model.CabinCameraState
import com.yatra.app.seatplanner.domain.model.SeatLayoutType
import com.yatra.app.seatplanner.domain.model.SeatViewMode
import com.yatra.app.seatplanner.domain.model.SeatVisualState
import com.yatra.app.seatplanner.domain.model.UnassignedPassenger
import com.yatra.app.seatplanner.domain.repository.SeatPlannerRepository
import com.yatra.app.tourselection.domain.model.MembershipStatus
import com.yatra.app.tourselection.domain.model.TourMembership
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SeatPlanner3DStateTest {

    private class StubSeatPlannerRepository : SeatPlannerRepository {
        override suspend fun fetchBusSeatPlans(session: AuthSession, tourId: String): AuthResult<List<BusSeatPlan>> =
            AuthResult.Failure(AuthError.Unknown("stub"))

        override suspend fun assignSeat(
            session: AuthSession,
            tourId: String,
            busId: String,
            seatId: String,
            bookingPassengerId: String,
        ): AuthResult<BusSeatPlan> = AuthResult.Failure(AuthError.Unknown("stub"))

        override suspend fun bulkAssignFamilySeats(
            session: AuthSession,
            tourId: String,
            busId: String,
            seatIds: List<String>,
            bookingPassengerIds: List<String>,
        ): AuthResult<BusSeatPlan> = AuthResult.Failure(AuthError.Unknown("stub"))

        override suspend fun reassignOrSwapSeat(
            session: AuthSession,
            tourId: String,
            busId: String,
            fromSeatId: String,
            toSeatId: String,
        ): AuthResult<BusSeatPlan> = AuthResult.Failure(AuthError.Unknown("stub"))

        override suspend fun setSeatBlocked(
            session: AuthSession,
            tourId: String,
            busId: String,
            seatId: String,
            blocked: Boolean,
            reason: String?,
        ): AuthResult<BusSeatPlan> = AuthResult.Failure(AuthError.Unknown("stub"))
    }

    private val session = AuthSession("admin-1", "tok", "ref", 2_000_000_000_000L)
    private val membership = TourMembership(
        id = "m-1",
        userId = "admin-1",
        tourId = "tour-1",
        tourName = "Saurashtra Yatra",
        role = UserRole.SUPER_ADMIN,
        status = MembershipStatus.APPROVED,
        canManageSeats = true,
    )

    private fun sampleViewModel(): SeatPlannerViewModel {
        val bus1 = BusLayout(
            id = "bus-1",
            tourId = "tour-1",
            busNumber = "GJ-06-AZ-4512",
            busName = "Shivshakti Coach",
            layoutType = SeatLayoutType.TWO_BY_THREE,
            totalSeats = 25,
            driverName = "Rameshbhai",
        )
        val bus2 = BusLayout(
            id = "bus-2",
            tourId = "tour-1",
            busNumber = "GJ-06-AZ-9901",
            busName = "Girnar Express",
            layoutType = SeatLayoutType.TWO_BY_TWO,
            totalSeats = 20,
        )
        val base1 = BusSeatPlan(bus = bus1, seats = SeatPlannerEngine.generateSeats(bus1))
        val plan1 = SeatPlannerEngine.assignSingleSeat(
            plan = base1,
            seatId = "bus-1-2B",
            passenger = UnassignedPassenger(
                bookingPassengerId = "p-kavita",
                bookingId = "b-mali",
                passengerName = "Kavitaben Mali",
                familyId = "fam-1",
                familyName = "Mali Family",
                paymentStatus = BookingPaymentStatus.PARTIAL,
            ),
            actorUserId = "admin-1",
        ).getOrThrow()
        val plan2 = BusSeatPlan(bus = bus2, seats = SeatPlannerEngine.generateSeats(bus2))

        return SeatPlannerViewModel(
            repository = StubSeatPlannerRepository(),
            initialState = SeatPlannerUiState(
                tourId = "tour-1",
                canManageSeats = true,
                canInspectPassengerDetails = true,
                canViewPayments = true,
                plans = listOf(plan1, plan2),
                selectedBusId = "bus-1",
            ),
        )
    }

    @Test
    fun togglingBetween2DAnd3DPreservesBusSearchAndSelectedSeat() {
        val vm = sampleViewModel()
        vm.updateSearchQuery("Kavita")

        val seat2B = vm.uiState.value.activePlan!!.seats.first { it.id == "bus-1-2B" }
        vm.onSeatTapped(session, membership, seat2B)

        assertEquals(SeatViewMode.TWO_D, vm.uiState.value.viewMode)
        assertEquals("bus-1-2B", vm.uiState.value.inspectedSeatId)
        assertTrue("bus-1-2B" in vm.uiState.value.searchMatchingSeatIds)

        // Switch to 3D View: bus, search highlight, and selected seat remain synced
        vm.setViewMode(SeatViewMode.THREE_D)
        val stateIn3D = vm.uiState.value
        assertEquals(SeatViewMode.THREE_D, stateIn3D.viewMode)
        assertEquals("bus-1", stateIn3D.selectedBusId)
        assertEquals("Kavita", stateIn3D.searchQuery)
        assertEquals("bus-1-2B", stateIn3D.inspectedSeatId)
        assertEquals(SeatVisualState.SELECTED, SeatPlannerEngine.visualStateFor(seat2B, stateIn3D.selectedSeatIds))

        // Tap another seat while in 3D View, then switch back to 2D View
        val seat1A = stateIn3D.activePlan!!.seats.first { it.id == "bus-1-1A" }
        vm.onSeatTapped(session, membership, seat1A)
        vm.setViewMode(SeatViewMode.TWO_D)

        val stateBackIn2D = vm.uiState.value
        assertEquals(SeatViewMode.TWO_D, stateBackIn2D.viewMode)
        assertEquals("bus-1-1A", stateBackIn2D.inspectedSeatId)
        assertNotNull(stateBackIn2D.inspectedSeat)
        assertEquals("1A", stateBackIn2D.inspectedSeat?.seatLabel)
    }

    @Test
    fun cameraControlsClampBoundsAndResetCleanly() {
        val vm = sampleViewModel()
        vm.setViewMode(SeatViewMode.THREE_D)

        vm.rotateCamera(deltaYaw = 100f, deltaPitch = 100f)
        vm.zoomCamera(deltaZoom = 5f)
        val maxed = vm.uiState.value.cameraState
        assertEquals(CabinCameraState.MAX_YAW, maxed.yawDegrees)
        assertEquals(CabinCameraState.MAX_PITCH, maxed.pitchDegrees)
        assertEquals(CabinCameraState.MAX_ZOOM, maxed.zoomScale)

        vm.rotateCamera(deltaYaw = -200f, deltaPitch = -200f)
        vm.zoomCamera(deltaZoom = -5f)
        val minned = vm.uiState.value.cameraState
        assertEquals(CabinCameraState.MIN_YAW, minned.yawDegrees)
        assertEquals(CabinCameraState.MIN_PITCH, minned.pitchDegrees)
        assertEquals(CabinCameraState.MIN_ZOOM, minned.zoomScale)

        vm.resetCamera()
        assertEquals(CabinCameraState(), vm.uiState.value.cameraState)
    }

    @Test
    fun lowMemoryFallbackSwitchesTo2DAndPreventsReEntering3D() {
        val vm = sampleViewModel()
        vm.setViewMode(SeatViewMode.THREE_D)
        assertEquals(SeatViewMode.THREE_D, vm.uiState.value.viewMode)

        vm.triggerLowMemoryFallback("Low memory detected")
        assertEquals(SeatViewMode.TWO_D, vm.uiState.value.viewMode)
        assertTrue(vm.uiState.value.isLowMemoryFallback)
        assertNotNull(vm.uiState.value.fallbackNotice)

        vm.setViewMode(SeatViewMode.THREE_D)
        assertEquals(SeatViewMode.TWO_D, vm.uiState.value.viewMode)

        vm.dismissFallbackNotice()
        assertNull(vm.uiState.value.fallbackNotice)
    }
}
