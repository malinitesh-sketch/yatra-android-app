package com.yatra.app.auth.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.yatra.app.auth.domain.model.AuthResult
import com.yatra.app.auth.domain.repository.AuthRepository
import com.yatra.app.auth.domain.validation.AuthValidators
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class ForgotPasswordUiState(
    val phoneNumber: String = "",
    val otpCode: String = "",
    val newPassword: String = "",
    val confirmPassword: String = "",
    val newPasswordVisible: Boolean = false,
    val confirmPasswordVisible: Boolean = false,
    val otpRequested: Boolean = false,
    val phoneError: String? = null,
    val otpError: String? = null,
    val newPasswordError: String? = null,
    val confirmPasswordError: String? = null,
    val errorMessage: String? = null,
    val successMessage: String? = null,
    val isLoading: Boolean = false,
    val isBackendConfigured: Boolean = false,
)

class ForgotPasswordViewModel(
    private val authRepository: AuthRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        ForgotPasswordUiState(isBackendConfigured = authRepository.isBackendConfigured),
    )
    val uiState = _uiState.asStateFlow()

    fun updatePhoneNumber(value: String) {
        _uiState.value = _uiState.value.copy(
            phoneNumber = value.filter(Char::isDigit).take(10),
            phoneError = null,
            errorMessage = null,
            successMessage = null,
        )
    }

    fun updateOtpCode(value: String) {
        _uiState.value = _uiState.value.copy(
            otpCode = value.filter(Char::isDigit).take(6),
            otpError = null,
            errorMessage = null,
        )
    }

    fun updateNewPassword(value: String) {
        _uiState.value = _uiState.value.copy(
            newPassword = value,
            newPasswordError = null,
            errorMessage = null,
        )
    }

    fun updateConfirmPassword(value: String) {
        _uiState.value = _uiState.value.copy(
            confirmPassword = value,
            confirmPasswordError = null,
            errorMessage = null,
        )
    }

    fun toggleNewPasswordVisibility() {
        _uiState.value = _uiState.value.copy(newPasswordVisible = !_uiState.value.newPasswordVisible)
    }

    fun toggleConfirmPasswordVisibility() {
        _uiState.value = _uiState.value.copy(confirmPasswordVisible = !_uiState.value.confirmPasswordVisible)
    }

    fun requestRecoveryOtp() {
        val current = _uiState.value
        val phoneError = AuthValidators.validatePhone(current.phoneNumber)
        if (phoneError != null) {
            _uiState.value = current.copy(phoneError = phoneError, errorMessage = null, successMessage = null)
            return
        }

        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, errorMessage = null, successMessage = null)
            when (val result = authRepository.requestPasswordReset(current.phoneNumber)) {
                is AuthResult.Success -> {
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        otpRequested = true,
                        successMessage = "Recovery OTP sent. Enter the OTP and your new password below.",
                    )
                }
                is AuthResult.RequiresVerification -> {
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        otpRequested = true,
                        successMessage = result.message,
                    )
                }
                is AuthResult.Failure -> {
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        errorMessage = result.error.message,
                    )
                }
            }
        }
    }

    fun submitPasswordReset(onResetComplete: () -> Unit = {}) {
        val current = _uiState.value
        val validation = AuthValidators.validatePasswordResetCompletion(
            phoneNumber = current.phoneNumber,
            otp = current.otpCode,
            newPassword = current.newPassword,
            confirmPassword = current.confirmPassword,
        )
        if (!validation.isValid) {
            _uiState.value = current.copy(
                phoneError = validation.phoneError,
                otpError = validation.otpError,
                newPasswordError = validation.newPasswordError,
                confirmPasswordError = validation.confirmPasswordError,
                errorMessage = null,
            )
            return
        }

        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, errorMessage = null, successMessage = null)
            when (
                val result = authRepository.completePasswordReset(
                    phoneNumber = current.phoneNumber,
                    otp = current.otpCode,
                    newPassword = current.newPassword,
                )
            ) {
                is AuthResult.Success -> {
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        otpCode = "",
                        newPassword = "",
                        confirmPassword = "",
                        successMessage = "Password updated successfully.",
                    )
                    onResetComplete()
                }
                is AuthResult.RequiresVerification -> {
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        errorMessage = result.message,
                    )
                }
                is AuthResult.Failure -> {
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        errorMessage = result.error.message,
                    )
                }
            }
        }
    }

    companion object {
        fun factory(authRepository: AuthRepository): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return ForgotPasswordViewModel(authRepository) as T
                }
            }
    }
}
