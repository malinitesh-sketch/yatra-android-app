package com.yatra.app.auth.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.yatra.app.auth.domain.model.AuthResult
import com.yatra.app.auth.domain.model.AuthState
import com.yatra.app.auth.domain.model.VerificationFlow
import com.yatra.app.auth.domain.repository.AuthRepository
import com.yatra.app.auth.domain.validation.AuthValidators
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class RegisterUiState(
    val fullName: String = "",
    val phoneNumber: String = "",
    val password: String = "",
    val confirmPassword: String = "",
    val avatarUri: String? = null,
    val acceptedTerms: Boolean = false,
    val passwordVisible: Boolean = false,
    val confirmPasswordVisible: Boolean = false,
    val fullNameError: String? = null,
    val phoneError: String? = null,
    val passwordError: String? = null,
    val confirmPasswordError: String? = null,
    val termsError: String? = null,
    val errorMessage: String? = null,
    val isLoading: Boolean = false,
    val isBackendConfigured: Boolean = false,
)

class RegisterViewModel(
    private val authRepository: AuthRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        RegisterUiState(isBackendConfigured = authRepository.isBackendConfigured),
    )
    val uiState = _uiState.asStateFlow()

    fun updateFullName(value: String) {
        _uiState.value = _uiState.value.copy(fullName = value, fullNameError = null, errorMessage = null)
    }

    fun updatePhoneNumber(value: String) {
        _uiState.value = _uiState.value.copy(
            phoneNumber = value.filter(Char::isDigit).take(10),
            phoneError = null,
            errorMessage = null,
        )
    }

    fun updatePassword(value: String) {
        _uiState.value = _uiState.value.copy(password = value, passwordError = null, errorMessage = null)
    }

    fun updateConfirmPassword(value: String) {
        _uiState.value = _uiState.value.copy(
            confirmPassword = value,
            confirmPasswordError = null,
            errorMessage = null,
        )
    }

    fun updateAvatarUri(uri: String?) {
        _uiState.value = _uiState.value.copy(avatarUri = uri)
    }

    fun toggleAcceptedTerms(accepted: Boolean) {
        _uiState.value = _uiState.value.copy(acceptedTerms = accepted, termsError = null, errorMessage = null)
    }

    fun togglePasswordVisibility() {
        _uiState.value = _uiState.value.copy(passwordVisible = !_uiState.value.passwordVisible)
    }

    fun toggleConfirmPasswordVisibility() {
        _uiState.value = _uiState.value.copy(confirmPasswordVisible = !_uiState.value.confirmPasswordVisible)
    }

    fun submitRegistration(
        onRequiresOtp: (phoneNumber: String, flow: VerificationFlow) -> Unit,
    ) {
        val current = _uiState.value
        val validation = AuthValidators.validateRegistration(
            fullName = current.fullName,
            phoneNumber = current.phoneNumber,
            password = current.password,
            confirmPassword = current.confirmPassword,
            acceptedTerms = current.acceptedTerms,
        )
        if (!validation.isValid) {
            _uiState.value = current.copy(
                fullNameError = validation.fullNameError,
                phoneError = validation.phoneError,
                passwordError = validation.passwordError,
                confirmPasswordError = validation.confirmPasswordError,
                termsError = validation.termsError,
                errorMessage = null,
            )
            return
        }

        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, errorMessage = null)
            when (
                val result = authRepository.register(
                    fullName = current.fullName,
                    phoneNumber = current.phoneNumber,
                    password = current.password,
                    avatarUri = current.avatarUri,
                )
            ) {
                is AuthResult.Success -> {
                    _uiState.value = _uiState.value.copy(isLoading = false, password = "", confirmPassword = "")
                    if (authRepository.authState.value !is AuthState.Authenticated) {
                        val e164 = AuthValidators.toE164IndianPhone(current.phoneNumber) ?: current.phoneNumber
                        onRequiresOtp(e164, VerificationFlow.SIGN_UP_OTP)
                    }
                }
                is AuthResult.RequiresVerification -> {
                    _uiState.value = _uiState.value.copy(isLoading = false, password = "", confirmPassword = "")
                    onRequiresOtp(result.phoneNumber, result.flow)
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
                    return RegisterViewModel(authRepository) as T
                }
            }
    }
}
