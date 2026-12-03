package com.yatra.app.ui.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.yatra.app.auth.domain.model.AuthMethod
import com.yatra.app.auth.domain.model.AuthResult
import com.yatra.app.auth.domain.model.VerificationFlow
import com.yatra.app.auth.domain.repository.AuthRepository
import com.yatra.app.auth.domain.validation.AuthValidators
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class LoginUiState(
    val phoneNumber: String = "",
    val password: String = "",
    val authMethod: AuthMethod = AuthMethod.PASSWORD,
    val passwordVisible: Boolean = false,
    val phoneError: String? = null,
    val passwordError: String? = null,
    val errorMessage: String? = null,
    val infoMessage: String? = null,
    val isLoading: Boolean = false,
    val isBackendConfigured: Boolean = false,
) {
    // Kept for backwards compatibility with earlier UI state consumers
    val message: String?
        get() = errorMessage ?: infoMessage
}

class LoginViewModel(
    private val authRepository: AuthRepository? = null,
) : ViewModel() {
    private val _uiState = MutableStateFlow(
        LoginUiState(
            isBackendConfigured = authRepository?.isBackendConfigured ?: false,
        ),
    )
    val uiState = _uiState.asStateFlow()

    fun updatePhoneNumber(value: String) {
        _uiState.value = _uiState.value.copy(
            phoneNumber = value.filter(Char::isDigit).take(10),
            phoneError = null,
            errorMessage = null,
            infoMessage = null,
        )
    }

    fun updatePassword(value: String) {
        _uiState.value = _uiState.value.copy(
            password = value,
            passwordError = null,
            errorMessage = null,
            infoMessage = null,
        )
    }

    fun selectAuthMethod(method: AuthMethod) {
        _uiState.value = _uiState.value.copy(
            authMethod = method,
            passwordError = null,
            errorMessage = null,
            infoMessage = null,
        )
    }

    fun togglePasswordVisibility() {
        _uiState.value = _uiState.value.copy(passwordVisible = !_uiState.value.passwordVisible)
    }

    fun submitLogin(
        onRequiresOtp: (phoneNumber: String, flow: VerificationFlow) -> Unit = { _, _ -> },
    ) {
        val state = _uiState.value
        if (state.authMethod == AuthMethod.OTP) {
            val phoneError = AuthValidators.validatePhone(state.phoneNumber)
            if (phoneError != null) {
                _uiState.value = state.copy(phoneError = phoneError, errorMessage = null, infoMessage = null)
                return
            }
            val repo = authRepository
            if (repo == null) {
                _uiState.value = state.copy(
                    infoMessage = "Authentication is not connected yet. No OTP request was sent.",
                    isLoading = false,
                )
                return
            }
            viewModelScope.launch {
                _uiState.value = _uiState.value.copy(isLoading = true, errorMessage = null, infoMessage = null)
                when (val result = repo.requestLoginOtp(state.phoneNumber)) {
                    is AuthResult.Success -> {
                        _uiState.value = _uiState.value.copy(isLoading = false)
                        onRequiresOtp(
                            AuthValidators.toE164IndianPhone(state.phoneNumber) ?: state.phoneNumber,
                            VerificationFlow.LOGIN_OTP,
                        )
                    }
                    is AuthResult.RequiresVerification -> {
                        _uiState.value = _uiState.value.copy(isLoading = false)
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
            return
        }

        val validation = LoginFormValidator.validate(state.phoneNumber, state.password)
        if (!validation.isValid) {
            _uiState.value = state.copy(
                phoneError = validation.phoneError,
                passwordError = validation.passwordError,
                errorMessage = null,
                infoMessage = null,
            )
            return
        }

        val repo = authRepository
        if (repo == null) {
            _uiState.value = state.copy(
                phoneError = null,
                passwordError = null,
                infoMessage = "Authentication is not connected yet. No sign-in request was sent.",
                isLoading = false,
            )
            return
        }

        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(
                phoneError = null,
                passwordError = null,
                errorMessage = null,
                infoMessage = null,
                isLoading = true,
            )
            when (val result = repo.signInWithPassword(state.phoneNumber, state.password)) {
                is AuthResult.Success -> {
                    _uiState.value = _uiState.value.copy(isLoading = false, password = "")
                }
                is AuthResult.RequiresVerification -> {
                    _uiState.value = _uiState.value.copy(isLoading = false)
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
                    return LoginViewModel(authRepository) as T
                }
            }
    }
}
