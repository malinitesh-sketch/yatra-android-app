package com.yatra.app.familybooking.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.yatra.app.auth.domain.model.AuthResult
import com.yatra.app.auth.domain.model.AuthSession
import com.yatra.app.familybooking.domain.model.FamilyBooking
import com.yatra.app.familybooking.domain.model.PaymentMethod
import com.yatra.app.familybooking.domain.model.RecordPaymentCommand
import com.yatra.app.familybooking.domain.repository.FamilyBookingRepository
import com.yatra.app.permissions.PermissionEvaluator
import com.yatra.app.tourselection.domain.model.TourMembership
import kotlinx.coroutines.launch
import java.math.BigDecimal
import java.math.RoundingMode
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.Date
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class FamilyBookingUiState(
    val tourId: String? = null,
    val canRecordPayments: Boolean = false,
    val bookings: List<FamilyBooking> = emptyList(),
    val selectedBooking: FamilyBooking? = null,
    val isLoading: Boolean = false,
    val isRecordingPayment: Boolean = false,
    val errorMessage: String? = null,
    val successMessage: String? = null,
)

class FamilyBookingViewModel(
    private val repository: FamilyBookingRepository,
) : ViewModel() {
    private val mutableUiState = MutableStateFlow(FamilyBookingUiState())
    val uiState: StateFlow<FamilyBookingUiState> = mutableUiState.asStateFlow()

    fun loadBookings(session: AuthSession, membership: TourMembership) {
        val canRecord = PermissionEvaluator.canManagePayments(membership, membership.tourId)
        if (!canRecord) {
            mutableUiState.value = FamilyBookingUiState(
                tourId = membership.tourId,
                errorMessage = "Payment recording access is not enabled for this tour membership.",
            )
            return
        }
        if (mutableUiState.value.tourId == membership.tourId &&
            mutableUiState.value.bookings.isNotEmpty() &&
            !mutableUiState.value.isLoading
        ) {
            return
        }
        mutableUiState.update {
            it.copy(
                tourId = membership.tourId,
                canRecordPayments = true,
                isLoading = true,
                errorMessage = null,
                successMessage = null,
            )
        }
        viewModelScope.launch {
            when (val result = repository.fetchBookings(session, membership.tourId)) {
                is AuthResult.Success -> mutableUiState.update {
                    it.copy(bookings = result.data, isLoading = false, errorMessage = null)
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
        mutableUiState.update { it.copy(bookings = emptyList(), selectedBooking = null) }
        loadBookings(session, membership)
    }

    fun refreshSelectedBooking(session: AuthSession, membership: TourMembership) {
        val selected = mutableUiState.value.selectedBooking
        if (selected == null) {
            refresh(session, membership)
            return
        }
        if (!PermissionEvaluator.canManagePayments(membership, selected.tourId)) {
            mutableUiState.update {
                it.copy(errorMessage = "Payment recording access is not enabled for this tour membership.")
            }
            return
        }
        mutableUiState.update { it.copy(isLoading = true, errorMessage = null) }
        viewModelScope.launch {
            when (val result = repository.fetchBooking(session, selected.id, membership.tourId)) {
                is AuthResult.Success -> mutableUiState.update { state ->
                    state.copy(
                        bookings = state.bookings.map { if (it.id == result.data.id) result.data else it },
                        selectedBooking = result.data,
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

    fun selectBooking(bookingId: String) {
        mutableUiState.update { state ->
            state.copy(
                selectedBooking = state.bookings.firstOrNull { it.id == bookingId },
                errorMessage = null,
            )
        }
    }

    fun clearError() {
        mutableUiState.update { it.copy(errorMessage = null) }
    }

    fun recordPayment(
        session: AuthSession,
        membership: TourMembership,
        booking: FamilyBooking,
        amountInput: String,
        paidAt: String,
        method: PaymentMethod,
        referenceNote: String,
    ) {
        if (!PermissionEvaluator.canManagePayments(membership, booking.tourId)) {
            mutableUiState.update {
                it.copy(errorMessage = "You are not authorized to record payments for this tour.")
            }
            return
        }
        val amount = amountInput.trim().toBigDecimalOrNull()?.setScale(2, RoundingMode.HALF_UP)
        if (amount == null || amount.signum() <= 0) {
            mutableUiState.update { it.copy(errorMessage = "Enter a valid payment amount greater than zero.") }
            return
        }
        if (amount > booking.remainingBalance) {
            mutableUiState.update {
                it.copy(errorMessage = "Payment cannot exceed the remaining balance of ${booking.remainingBalance}.")
            }
            return
        }
        if (!isValidDate(paidAt)) {
            mutableUiState.update { it.copy(errorMessage = "Enter the payment date in YYYY-MM-DD format.") }
            return
        }
        val command = RecordPaymentCommand(
            bookingId = booking.id,
            tourId = booking.tourId,
            amount = amount,
            method = method,
            paidAt = paidAt,
            referenceNote = referenceNote.trim().takeIf(String::isNotBlank),
        )
        mutableUiState.update { it.copy(isRecordingPayment = true, errorMessage = null, successMessage = null) }
        viewModelScope.launch {
            when (val result = repository.recordPayment(session, command)) {
                is AuthResult.Success -> mutableUiState.update { state ->
                    state.copy(
                        bookings = state.bookings.map { if (it.id == result.data.id) result.data else it },
                        selectedBooking = result.data,
                        isRecordingPayment = false,
                        successMessage = "Payment recorded successfully.",
                    )
                }
                is AuthResult.Failure -> mutableUiState.update {
                    it.copy(isRecordingPayment = false, errorMessage = result.error.message)
                }
                is AuthResult.RequiresVerification -> mutableUiState.update {
                    it.copy(isRecordingPayment = false, errorMessage = result.message)
                }
            }
        }
    }

    private fun isValidDate(value: String): Boolean {
        val formatter = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { isLenient = false }
        val parsed = formatter.parse(value) ?: return false
        return formatter.format(parsed) == value
    }

    companion object {
        fun todayDate(): String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

        fun factory(repository: FamilyBookingRepository): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return FamilyBookingViewModel(repository) as T
                }
            }
    }
}
