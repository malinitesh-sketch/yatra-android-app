package com.yatra.app.auth.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.yatra.app.auth.domain.model.AuthResult
import com.yatra.app.auth.domain.model.VerificationFlow
import com.yatra.app.auth.domain.repository.AuthRepository
import com.yatra.app.auth.domain.validation.AuthValidators
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class OtpUiState(
    val phoneNumber: String = "",
    val flow: VerificationFlow = VerificationFlow.LOGIN_OTP,
    val otpCode: String = "",
    val otpError: String? = null,
    val errorMessage: String? = null,
    val infoMessage: String? = null,
    val resendSecondsRemaining: Int = 0,
    val isLoading: Boolean = false,
    val isResending: Boolean = false,
    val isBackendConfigured: Boolean = false,
) {
    val canResend: Boolean
        get() = resendSecondsRemaining <= 0 && !isLoading && !isResending
}

class OtpVerificationViewModel(
    private val authRepository: AuthRepository,
    initialPhoneNumber: String = "",
    initialFlow: VerificationFlow = VerificationFlow.LOGIN_OTP,
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        OtpUiState(
            phoneNumber = initialPhoneNumber,
            flow = initialFlow,
            isBackendConfigured = authRepository.isBackendConfigured,
        ),
    )
    val uiState = _uiState.asStateFlow()

    private var timerJob: Job? = null

    fun setContext(phoneNumber: String, flow: VerificationFlow) {
        val current = _uiState.value
        if (current.phoneNumber != phoneNumber || current.flow != flow) {
            _uiState.value = current.copy(
                phoneNumber = phoneNumber,
                flow = flow,
                otpCode = "",
                otpError = null,
                errorMessage = null,
                infoMessage = null,
            )
            if (phoneNumber.isNotBlank() && authRepository.isBackendConfigured) {
                startResendCooldown()
            }
        }
    }

    fun updateOtpCode(value: String) {
        _uiState.value = _uiState.value.copy(
            otpCode = value.filter(Char::isDigit).take(6),
            otpError = null,
            errorMessage = null,
        )
    }

    fun verifyOtp(onVerified: () -> Unit = {}) {
        val current = _uiState.value
        if (current.phoneNumber.isBlank()) {
            _uiState.value = current.copy(
                errorMessage = "No mobile number provided for OTP verification. Go back and enter your mobile number first.",
            )
            return
        }
        val otpError = AuthValidators.validateOtp(current.otpCode)
        if (otpError != null) {
            _uiState.value = current.copy(otpError = otpError, errorMessage = null)
            return
        }

        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, errorMessage = null, infoMessage = null)
            when (val result = authRepository.verifyOtp(current.phoneNumber, current.otpCode, current.flow)) {
                is AuthResult.Success -> {
                    _uiState.value = _uiState.value.copy(isLoading = false, otpCode = "")
                    onVerified()
                }
                is AuthResult.RequiresVerification -> {
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        infoMessage = result.message,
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

    fun resendOtp() {
        val current = _uiState.value
        if (!current.canResend) return
        if (current.phoneNumber.isBlank()) {
            _uiState.value = current.copy(errorMessage = "Enter your mobile number before requesting an OTP.")
            return
        }

        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isResending = true, errorMessage = null, infoMessage = null)
            when (val result = authRepository.resendOtp(current.phoneNumber, current.flow)) {
                is AuthResult.Success -> {
                    _uiState.value = _uiState.value.copy(
                        isResending = false,
                        infoMessage = "A new OTP has been sent to ${current.phoneNumber}.",
                    )
                    startResendCooldown()
                }
                is AuthResult.RequiresVerification -> {
                    _uiState.value = _uiState.value.copy(isResending = false, infoMessage = result.message)
                    startResendCooldown()
                }
                is AuthResult.Failure -> {
                    _uiState.value = _uiState.value.copy(
                        isResending = false,
                        errorMessage = result.error.message,
                    )
                }
            }
        }
    }

    fun startResendCooldown(seconds: Int = RESEND_COOLDOWN_SECONDS) {
        timerJob?.cancel()
        timerJob = viewModelScope.launch {
            for (remaining in seconds downTo 0) {
                _uiState.value = _uiState.value.copy(resendSecondsRemaining = remaining)
                if (remaining > 0) delay(1_000L)
            }
        }
    }

    override fun onCleared() {
        timerJob?.cancel()
        super.onCleared()
    }

    companion object {
        const val RESEND_COOLDOWN_SECONDS = 30

        fun factory(authRepository: AuthRepository): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return OtpVerificationViewModel(authRepository) as T
                }
            }
    }
}
