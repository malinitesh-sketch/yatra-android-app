package com.yatra.app.seatplanner.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.yatra.app.auth.domain.model.AuthResult
import com.yatra.app.auth.domain.model.AuthSession
import com.yatra.app.permissions.Permission
import com.yatra.app.permissions.PermissionEvaluator
import com.yatra.app.seatplanner.domain.SeatPlannerEngine
import com.yatra.app.seatplanner.domain.model.BusSeat
import com.yatra.app.seatplanner.domain.model.BusSeatPlan
import com.yatra.app.seatplanner.domain.model.CabinCameraState
import com.yatra.app.seatplanner.domain.model.SeatViewMode
import com.yatra.app.seatplanner.domain.model.UnassignedPassenger
import com.yatra.app.seatplanner.domain.repository.SeatPlannerRepository
import com.yatra.app.tourselection.domain.model.TourMembership
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SeatPlannerUiState(
    val tourId: String? = null,
    val canManageSeats: Boolean = false,
    val canInspectPassengerDetails: Boolean = false,
    val canViewPayments: Boolean = false,
    val plans: List<BusSeatPlan> = emptyList(),
    val selectedBusId: String? = null,
    val searchQuery: String = "",
    val inspectedSeatId: String? = null,
    val reassignSourceSeatId: String? = null,
    val bulkSelectionMode: Boolean = false,
    val selectedBulkSeatIds: Set<String> = emptySet(),
    val viewMode: SeatViewMode = SeatViewMode.TWO_D,
    val cameraState: CabinCameraState = CabinCameraState(),
    val isLowMemoryFallback: Boolean = false,
    val fallbackNotice: String? = null,
    val isLoading: Boolean = false,
    val isSubmitting: Boolean = false,
    val errorMessage: String? = null,
    val successMessage: String? = null,
) {
    val activePlan: BusSeatPlan?
        get() = plans.firstOrNull { it.bus.id == selectedBusId } ?: plans.firstOrNull()

    val inspectedSeat: BusSeat?
        get() = activePlan?.seats?.firstOrNull { it.id == inspectedSeatId }

    val reassignSourceSeat: BusSeat?
        get() = activePlan?.seats?.firstOrNull { it.id == reassignSourceSeatId }

    val selectedSeatIds: Set<String>
        get() = buildSet {
            inspectedSeatId?.let(::add)
            reassignSourceSeatId?.let(::add)
            addAll(selectedBulkSeatIds)
        }

    val searchMatchingSeatIds: Set<String>
        get() {
            val plan = activePlan ?: return emptySet()
            if (searchQuery.isBlank()) return emptySet()
            return plan.seats
                .filter { SeatPlannerEngine.matchesSearch(it, searchQuery) }
                .mapTo(mutableSetOf()) { it.id }
        }
}

class SeatPlannerViewModel(
    private val repository: SeatPlannerRepository,
    initialState: SeatPlannerUiState = SeatPlannerUiState(),
) : ViewModel() {

    private val mutableUiState = MutableStateFlow(initialState)
    val uiState: StateFlow<SeatPlannerUiState> = mutableUiState.asStateFlow()

    fun loadPlans(session: AuthSession, membership: TourMembership) {
        val canView = PermissionEvaluator.hasPermission(membership, membership.tourId, Permission.SEAT_VIEW) ||
            PermissionEvaluator.canManageSeats(membership, membership.tourId)
        if (!canView) {
            mutableUiState.value = SeatPlannerUiState(
                tourId = membership.tourId,
                errorMessage = "2D bus seat planner access is not enabled for this tour membership.",
            )
            return
        }
        val canManage = PermissionEvaluator.canManageSeats(membership, membership.tourId)
        val canInspect = PermissionEvaluator.canInspectSeatPassengerDetails(membership, membership.tourId)
        val canPay = PermissionEvaluator.canViewTourPayments(membership, membership.tourId)

        if (mutableUiState.value.tourId == membership.tourId &&
            mutableUiState.value.plans.isNotEmpty() &&
            !mutableUiState.value.isLoading
        ) {
            return
        }

        mutableUiState.update {
            it.copy(
                tourId = membership.tourId,
                canManageSeats = canManage,
                canInspectPassengerDetails = canInspect,
                canViewPayments = canPay,
                isLoading = true,
                errorMessage = null,
                successMessage = null,
            )
        }
        viewModelScope.launch {
            when (val result = repository.fetchBusSeatPlans(session, membership.tourId)) {
                is AuthResult.Success -> mutableUiState.update { state ->
                    val chosenBusId = state.selectedBusId?.takeIf { id ->
                        result.data.any { it.bus.id == id }
                    } ?: result.data.firstOrNull()?.bus?.id
                    state.copy(
                        plans = result.data,
                        selectedBusId = chosenBusId,
                        isLoading = false,
                        errorMessage = null,
                    )
                }
                is AuthResult.Failure -> mutableUiState.update {
                    it.copy(isLoading = false, errorMessage = result.error.message)
                }
                is AuthResult.RequiresVerification -> mutableUiState.update {
                    it.copy(isLoading = false, errorMessage = result.message)
                }
            }
        }
    }

    fun refresh(session: AuthSession, membership: TourMembership) {
        mutableUiState.update {
            it.copy(
                plans = emptyList(),
                inspectedSeatId = null,
                reassignSourceSeatId = null,
                bulkSelectionMode = false,
                selectedBulkSeatIds = emptySet(),
            )
        }
        loadPlans(session, membership)
    }

    fun selectBus(busId: String) {
        mutableUiState.update {
            it.copy(
                selectedBusId = busId,
                inspectedSeatId = null,
                reassignSourceSeatId = null,
                bulkSelectionMode = false,
                selectedBulkSeatIds = emptySet(),
                errorMessage = null,
                successMessage = null,
            )
        }
    }

    fun updateSearchQuery(query: String) {
        mutableUiState.update { it.copy(searchQuery = query) }
    }

    fun setViewMode(mode: SeatViewMode) {
        mutableUiState.update { state ->
            if (mode == SeatViewMode.THREE_D && state.isLowMemoryFallback) {
                state.copy(
                    viewMode = SeatViewMode.TWO_D,
                    fallbackNotice = "3D Cabin View is disabled on low-memory/constrained rendering; showing 2D View.",
                )
            } else {
                state.copy(
                    viewMode = mode,
                    fallbackNotice = if (mode == SeatViewMode.THREE_D) null else state.fallbackNotice,
                )
            }
        }
    }

    fun rotateCamera(deltaYaw: Float, deltaPitch: Float = 0f) {
        mutableUiState.update { it.copy(cameraState = it.cameraState.rotateBy(deltaYaw, deltaPitch)) }
    }

    fun zoomCamera(deltaZoom: Float) {
        mutableUiState.update { it.copy(cameraState = it.cameraState.zoomBy(deltaZoom)) }
    }

    fun resetCamera() {
        mutableUiState.update { it.copy(cameraState = it.cameraState.reset()) }
    }

    fun triggerLowMemoryFallback(reason: String = "Switched to 2D View automatically due to low-memory or rendering limits.") {
        mutableUiState.update {
            it.copy(
                viewMode = SeatViewMode.TWO_D,
                isLowMemoryFallback = true,
                fallbackNotice = reason,
            )
        }
    }

    fun dismissFallbackNotice() {
        mutableUiState.update { it.copy(fallbackNotice = null) }
    }

    fun onSeatTapped(session: AuthSession, membership: TourMembership, seat: BusSeat) {
        val state = mutableUiState.value
        val sourceId = state.reassignSourceSeatId
        if (sourceId != null) {
            if (sourceId == seat.id) {
                mutableUiState.update { it.copy(reassignSourceSeatId = null) }
            } else {
                reassignOrSwapSeat(session, membership, sourceId, seat.id)
            }
            return
        }

        if (state.bulkSelectionMode) {
            if (seat.assignment == null &&
                seat.allocationStatus == com.yatra.app.familybooking.domain.model.SeatAllocationStatus.AVAILABLE
            ) {
                mutableUiState.update { current ->
                    val next = if (seat.id in current.selectedBulkSeatIds) {
                        current.selectedBulkSeatIds - seat.id
                    } else {
                        current.selectedBulkSeatIds + seat.id
                    }
                    current.copy(selectedBulkSeatIds = next, errorMessage = null)
                }
            } else {
                mutableUiState.update {
                    it.copy(errorMessage = "Only available seats can be selected for family bulk assignment.")
                }
            }
            return
        }

        mutableUiState.update { it.copy(inspectedSeatId = seat.id, errorMessage = null, successMessage = null) }
    }

    fun dismissInspector() {
        mutableUiState.update { it.copy(inspectedSeatId = null) }
    }

    fun startReassignMode(seatId: String) {
        mutableUiState.update {
            it.copy(
                inspectedSeatId = null,
                reassignSourceSeatId = seatId,
                bulkSelectionMode = false,
                selectedBulkSeatIds = emptySet(),
                errorMessage = null,
                successMessage = null,
            )
        }
    }

    fun cancelReassignMode() {
        mutableUiState.update { it.copy(reassignSourceSeatId = null) }
    }

    fun toggleBulkSelectionMode() {
        mutableUiState.update {
            it.copy(
                bulkSelectionMode = !it.bulkSelectionMode,
                selectedBulkSeatIds = emptySet(),
                inspectedSeatId = null,
                reassignSourceSeatId = null,
                errorMessage = null,
            )
        }
    }

    fun assignSingleSeat(
        session: AuthSession,
        membership: TourMembership,
        seatId: String,
        passenger: UnassignedPassenger,
    ) {
        val plan = mutableUiState.value.activePlan ?: return
        if (!PermissionEvaluator.canManageSeats(membership, plan.bus.tourId)) {
            mutableUiState.update { it.copy(errorMessage = "You are not authorized to assign seats.") }
            return
        }
        val validation = SeatPlannerEngine.assignSingleSeat(plan, seatId, passenger, session.userId)
        if (validation.isFailure) {
            mutableUiState.update { it.copy(errorMessage = validation.exceptionOrNull()?.message) }
            return
        }
        submitPlanUpdate(
            successMessage = "Assigned ${passenger.passengerName} to seat.",
        ) {
            repository.assignSeat(session, plan.bus.tourId, plan.bus.id, seatId, passenger.bookingPassengerId)
        }
    }

    fun bulkAssignFamilySeats(
        session: AuthSession,
        membership: TourMembership,
        passengers: List<UnassignedPassenger>,
    ) {
        val state = mutableUiState.value
        val plan = state.activePlan ?: return
        if (!PermissionEvaluator.canManageSeats(membership, plan.bus.tourId)) {
            mutableUiState.update { it.copy(errorMessage = "You are not authorized to assign seats.") }
            return
        }
        val seatIds = state.selectedBulkSeatIds.toList()
        val validation = SeatPlannerEngine.bulkAssignFamilySeats(plan, seatIds, passengers, session.userId)
        if (validation.isFailure) {
            mutableUiState.update { it.copy(errorMessage = validation.exceptionOrNull()?.message) }
            return
        }
        submitPlanUpdate(
            successMessage = "Assigned ${passengers.size} family seats.",
            clearBulk = true,
        ) {
            repository.bulkAssignFamilySeats(
                session = session,
                tourId = plan.bus.tourId,
                busId = plan.bus.id,
                seatIds = seatIds,
                bookingPassengerIds = passengers.map { it.bookingPassengerId },
            )
        }
    }

    fun reassignOrSwapSeat(
        session: AuthSession,
        membership: TourMembership,
        fromSeatId: String,
        toSeatId: String,
    ) {
        val plan = mutableUiState.value.activePlan ?: return
        if (!PermissionEvaluator.canManageSeats(membership, plan.bus.tourId)) {
            mutableUiState.update { it.copy(errorMessage = "You are not authorized to reassign seats.") }
            return
        }
        val validation = SeatPlannerEngine.reassignOrSwapSeat(plan, fromSeatId, toSeatId, session.userId)
        if (validation.isFailure) {
            mutableUiState.update {
                it.copy(
                    reassignSourceSeatId = null,
                    errorMessage = validation.exceptionOrNull()?.message,
                )
            }
            return
        }
        submitPlanUpdate(
            successMessage = "Seat reassignment saved and logged to audit trail.",
            clearReassign = true,
        ) {
            repository.reassignOrSwapSeat(session, plan.bus.tourId, plan.bus.id, fromSeatId, toSeatId)
        }
    }

    fun setSeatBlocked(
        session: AuthSession,
        membership: TourMembership,
        seatId: String,
        blocked: Boolean,
        reason: String? = null,
    ) {
        val plan = mutableUiState.value.activePlan ?: return
        if (!PermissionEvaluator.canManageSeats(membership, plan.bus.tourId)) {
            mutableUiState.update { it.copy(errorMessage = "You are not authorized to block or unblock seats.") }
            return
        }
        val validation = SeatPlannerEngine.setSeatBlocked(plan, seatId, blocked, reason, session.userId)
        if (validation.isFailure) {
            mutableUiState.update { it.copy(errorMessage = validation.exceptionOrNull()?.message) }
            return
        }
        submitPlanUpdate(
            successMessage = if (blocked) "Seat blocked." else "Seat unblocked.",
        ) {
            repository.setSeatBlocked(session, plan.bus.tourId, plan.bus.id, seatId, blocked, reason)
        }
    }

    private fun submitPlanUpdate(
        successMessage: String,
        clearBulk: Boolean = false,
        clearReassign: Boolean = false,
        action: suspend () -> AuthResult<BusSeatPlan>,
    ) {
        mutableUiState.update { it.copy(isSubmitting = true, errorMessage = null, successMessage = null) }
        viewModelScope.launch {
            when (val result = action()) {
                is AuthResult.Success -> mutableUiState.update { state ->
                    state.copy(
                        plans = state.plans.map { if (it.bus.id == result.data.bus.id) result.data else it },
                        isSubmitting = false,
                        inspectedSeatId = null,
                        reassignSourceSeatId = if (clearReassign) null else state.reassignSourceSeatId,
                        bulkSelectionMode = if (clearBulk) false else state.bulkSelectionMode,
                        selectedBulkSeatIds = if (clearBulk) emptySet() else state.selectedBulkSeatIds,
                        successMessage = successMessage,
                    )
                }
                is AuthResult.Failure -> mutableUiState.update {
                    it.copy(
                        isSubmitting = false,
                        reassignSourceSeatId = if (clearReassign) null else it.reassignSourceSeatId,
                        errorMessage = result.error.message,
                    )
                }
                is AuthResult.RequiresVerification -> mutableUiState.update {
                    it.copy(isSubmitting = false, errorMessage = result.message)
                }
            }
        }
    }

    companion object {
        fun factory(repository: SeatPlannerRepository): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return SeatPlannerViewModel(repository) as T
                }
            }
    }
}
