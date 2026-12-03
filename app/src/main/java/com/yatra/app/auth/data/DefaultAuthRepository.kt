package com.yatra.app.auth.data

import com.yatra.app.auth.domain.model.AccountStatus
import com.yatra.app.auth.domain.model.AuthError
import com.yatra.app.auth.domain.model.AuthResult
import com.yatra.app.auth.domain.model.AuthSession
import com.yatra.app.auth.domain.model.AuthState
import com.yatra.app.auth.domain.model.UserProfile
import com.yatra.app.auth.domain.model.VerificationFlow
import com.yatra.app.auth.domain.repository.AuthRepository
import com.yatra.app.auth.domain.validation.AuthValidators
import com.yatra.app.core.config.SupabaseConfig
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Default [AuthRepository] coordinating [SessionStorage] and [AuthRemoteDataSource].
 *
 * Security guarantees:
 * - Never stores raw passwords.
 * - Never hardcodes OTPs or simulates successful verification when backend is unconfigured.
 * - Clears persisted session tokens on expiry or sign-out.
 */
class DefaultAuthRepository(
    private val config: SupabaseConfig,
    private val sessionStorage: SessionStorage,
    private val remoteDataSource: AuthRemoteDataSource,
    private val nowProvider: () -> Long = { System.currentTimeMillis() },
) : AuthRepository {

    private val _authState = MutableStateFlow<AuthState>(AuthState.Loading)
    override val authState: StateFlow<AuthState> = _authState.asStateFlow()

    override val isBackendConfigured: Boolean
        get() = config.isConfigured

    override suspend fun restoreSession() {
        _authState.value = AuthState.Loading
        val stored = sessionStorage.load()
        if (stored == null) {
            _authState.value = AuthState.Unauthenticated
            return
        }

        if (stored.session.isExpired(nowProvider())) {
            val refreshToken = stored.session.refreshToken
            if (config.isConfigured && !refreshToken.isNullOrBlank()) {
                when (val refreshed = remoteDataSource.refreshSession(refreshToken)) {
                    is AuthResult.Success -> {
                        val payload = refreshed.data
                        sessionStorage.save(StoredSessionRecord(payload.session, payload.profile))
                        _authState.value = AuthState.Authenticated(payload.session, payload.profile)
                        return
                    }
                    is AuthResult.Failure -> {
                        if (refreshed.error is AuthError.Network) {
                            _authState.value = AuthState.Error(
                                message = "Unable to refresh your session. Check your internet connection and try again.",
                                recoverable = true,
                            )
                            return
                        }
                    }
                    is AuthResult.RequiresVerification -> Unit
                }
            }
            sessionStorage.clear()
            _authState.value = AuthState.Unauthenticated
            return
        }

        if (stored.profile.accountStatus == AccountStatus.SUSPENDED ||
            stored.profile.accountStatus == AccountStatus.DEACTIVATED
        ) {
            sessionStorage.clear()
            _authState.value = AuthState.Error(
                message = "Your account is currently ${stored.profile.accountStatus.displayLabel.lowercase()}. Contact your tour organizer.",
                recoverable = true,
            )
            return
        }

        _authState.value = AuthState.Authenticated(stored.session, stored.profile)
    }

    override suspend fun signInWithPassword(
        phoneNumber: String,
        password: String,
    ): AuthResult<AuthSession> {
        val validation = AuthValidators.validateLogin(phoneNumber, password)
        if (!validation.isValid) {
            val msg = validation.phoneError ?: validation.passwordError ?: "Invalid login details."
            return AuthResult.Failure(AuthError.Validation(msg))
        }
        val phoneE164 = AuthValidators.toE164IndianPhone(phoneNumber)
            ?: return AuthResult.Failure(AuthError.Validation("Enter a valid 10-digit Indian mobile number."))

        if (!config.isConfigured) {
            return backendNotConfiguredFailure()
        }

        return when (val result = remoteDataSource.signInWithPassword(phoneE164, password)) {
            is AuthResult.Success -> applyAuthenticatedPayload(result.data)
            is AuthResult.RequiresVerification -> {
                _authState.value = AuthState.RequiresVerification(
                    phoneNumber = result.phoneNumber,
                    flow = result.flow,
                    message = result.message,
                )
                result
            }
            is AuthResult.Failure -> {
                if (result.error is AuthError.UserNotVerified) {
                    _authState.value = AuthState.RequiresVerification(
                        phoneNumber = result.error.phoneNumber,
                        flow = VerificationFlow.SIGN_UP_OTP,
                        message = result.error.message,
                    )
                }
                result
            }
        }
    }

    override suspend fun requestLoginOtp(phoneNumber: String): AuthResult<Unit> {
        val phoneError = AuthValidators.validatePhone(phoneNumber)
        if (phoneError != null) {
            return AuthResult.Failure(AuthError.Validation(phoneError))
        }
        val phoneE164 = AuthValidators.toE164IndianPhone(phoneNumber)
            ?: return AuthResult.Failure(AuthError.Validation("Enter a valid 10-digit Indian mobile number."))

        if (!config.isConfigured) {
            return backendNotConfiguredFailure()
        }

        return when (val result = remoteDataSource.requestOtp(phoneE164, createUser = false)) {
            is AuthResult.Success -> {
                _authState.value = AuthState.RequiresVerification(
                    phoneNumber = phoneE164,
                    flow = VerificationFlow.LOGIN_OTP,
                    message = "OTP sent to $phoneE164.",
                )
                result
            }
            is AuthResult.RequiresVerification -> result
            is AuthResult.Failure -> result
        }
    }

    override suspend fun register(
        fullName: String,
        phoneNumber: String,
        password: String,
        avatarUri: String?,
    ): AuthResult<Unit> {
        val validation = AuthValidators.validateRegistration(
            fullName = fullName,
            phoneNumber = phoneNumber,
            password = password,
            confirmPassword = password,
            acceptedTerms = true,
        )
        if (!validation.isValid) {
            val msg = validation.fullNameError
                ?: validation.phoneError
                ?: validation.passwordError
                ?: "Invalid registration inputs."
            return AuthResult.Failure(AuthError.Validation(msg))
        }
        val phoneE164 = AuthValidators.toE164IndianPhone(phoneNumber)
            ?: return AuthResult.Failure(AuthError.Validation("Enter a valid 10-digit Indian mobile number."))

        if (!config.isConfigured) {
            return backendNotConfiguredFailure()
        }

        return when (val result = remoteDataSource.signUp(fullName.trim(), phoneE164, password, avatarUri)) {
            is AuthResult.Success -> {
                _authState.value = AuthState.RequiresVerification(
                    phoneNumber = phoneE164,
                    flow = VerificationFlow.SIGN_UP_OTP,
                    message = "Verify your mobile number with the OTP sent to $phoneE164.",
                )
                result
            }
            is AuthResult.RequiresVerification -> {
                _authState.value = AuthState.RequiresVerification(
                    phoneNumber = result.phoneNumber,
                    flow = result.flow,
                    message = result.message,
                )
                result
            }
            is AuthResult.Failure -> result
        }
    }

    override suspend fun verifyOtp(
        phoneNumber: String,
        otp: String,
        flow: VerificationFlow,
    ): AuthResult<AuthSession> {
        val phoneE164 = AuthValidators.toE164IndianPhone(phoneNumber)
            ?: return AuthResult.Failure(AuthError.Validation("Enter a valid 10-digit Indian mobile number."))
        val otpError = AuthValidators.validateOtp(otp)
        if (otpError != null) {
            return AuthResult.Failure(AuthError.Validation(otpError))
        }
        if (!config.isConfigured) {
            return backendNotConfiguredFailure()
        }

        return when (val result = remoteDataSource.verifyOtp(phoneE164, otp.filter(Char::isDigit), flow)) {
            is AuthResult.Success -> applyAuthenticatedPayload(result.data)
            is AuthResult.RequiresVerification -> result
            is AuthResult.Failure -> result
        }
    }

    override suspend fun resendOtp(phoneNumber: String, flow: VerificationFlow): AuthResult<Unit> {
        val phoneE164 = AuthValidators.toE164IndianPhone(phoneNumber)
            ?: return AuthResult.Failure(AuthError.Validation("Enter a valid 10-digit Indian mobile number."))
        if (!config.isConfigured) {
            return backendNotConfiguredFailure()
        }
        return when (flow) {
            VerificationFlow.PASSWORD_RECOVERY_OTP -> remoteDataSource.requestPasswordReset(phoneE164)
            VerificationFlow.LOGIN_OTP, VerificationFlow.SIGN_UP_OTP ->
                remoteDataSource.requestOtp(phoneE164, createUser = flow == VerificationFlow.SIGN_UP_OTP)
        }
    }

    override suspend fun requestPasswordReset(phoneNumber: String): AuthResult<Unit> {
        val phoneE164 = AuthValidators.toE164IndianPhone(phoneNumber)
            ?: return AuthResult.Failure(AuthError.Validation("Enter a valid 10-digit Indian mobile number."))
        if (!config.isConfigured) {
            return backendNotConfiguredFailure()
        }
        return remoteDataSource.requestPasswordReset(phoneE164)
    }

    override suspend fun completePasswordReset(
        phoneNumber: String,
        otp: String,
        newPassword: String,
    ): AuthResult<Unit> {
        val validation = AuthValidators.validatePasswordResetCompletion(
            phoneNumber = phoneNumber,
            otp = otp,
            newPassword = newPassword,
            confirmPassword = newPassword,
        )
        if (!validation.isValid) {
            val msg = validation.phoneError ?: validation.otpError ?: validation.newPasswordError ?: "Invalid details."
            return AuthResult.Failure(AuthError.Validation(msg))
        }
        val phoneE164 = AuthValidators.toE164IndianPhone(phoneNumber)
            ?: return AuthResult.Failure(AuthError.Validation("Enter a valid 10-digit Indian mobile number."))
        if (!config.isConfigured) {
            return backendNotConfiguredFailure()
        }

        val verifyResult = remoteDataSource.verifyOtp(
            phoneE164 = phoneE164,
            otp = otp.filter(Char::isDigit),
            flow = VerificationFlow.PASSWORD_RECOVERY_OTP,
        )
        return when (verifyResult) {
            is AuthResult.Success -> {
                val updateResult = remoteDataSource.updatePassword(
                    accessToken = verifyResult.data.session.accessToken,
                    newPassword = newPassword,
                )
                if (updateResult is AuthResult.Success) {
                    applyAuthenticatedPayload(verifyResult.data)
                }
                updateResult
            }
            is AuthResult.RequiresVerification -> AuthResult.Failure(AuthError.Unknown("Verification incomplete."))
            is AuthResult.Failure -> verifyResult
        }
    }

    override suspend fun refreshUserProfile(): AuthResult<UserProfile> {
        val current = _authState.value
        if (current !is AuthState.Authenticated) {
            return AuthResult.Failure(AuthError.SessionExpired("No active session."))
        }
        if (current.session.isExpired(nowProvider())) {
            handleSessionExpired()
            return AuthResult.Failure(AuthError.SessionExpired("Session expired."))
        }
        if (!config.isConfigured) {
            return AuthResult.Success(current.profile)
        }
        return when (val result = remoteDataSource.fetchUser(current.session.accessToken)) {
            is AuthResult.Success -> {
                sessionStorage.save(StoredSessionRecord(current.session, result.data))
                _authState.value = current.copy(profile = result.data)
                result
            }
            is AuthResult.Failure -> {
                if (result.error is AuthError.SessionExpired) {
                    handleSessionExpired(result.error.message)
                }
                result
            }
            is AuthResult.RequiresVerification -> AuthResult.Failure(AuthError.Unknown("Unexpected response."))
        }
    }

    override suspend fun signOut() {
        val current = _authState.value
        if (current is AuthState.Authenticated && config.isConfigured) {
            runCatching { remoteDataSource.signOut(current.session.accessToken) }
        }
        sessionStorage.clear()
        _authState.value = AuthState.Unauthenticated
    }

    override suspend fun handleSessionExpired(reason: String) {
        sessionStorage.clear()
        _authState.value = AuthState.Error(message = reason, recoverable = true)
    }

    private fun applyAuthenticatedPayload(payload: AuthenticatedPayload): AuthResult<AuthSession> {
        if (payload.profile.accountStatus == AccountStatus.SUSPENDED ||
            payload.profile.accountStatus == AccountStatus.DEACTIVATED
        ) {
            sessionStorage.clear()
            return AuthResult.Failure(
                AuthError.AccountRestricted(
                    "Account is ${payload.profile.accountStatus.displayLabel.lowercase()}. Contact your organizer.",
                ),
            )
        }
        sessionStorage.save(StoredSessionRecord(payload.session, payload.profile))
        _authState.value = AuthState.Authenticated(payload.session, payload.profile)
        return AuthResult.Success(payload.session)
    }

    private fun backendNotConfiguredFailure(): AuthResult.Failure = AuthResult.Failure(
        AuthError.BackendNotConfigured(
            "Supabase authentication is not configured yet. Configure SUPABASE_URL and SUPABASE_ANON_KEY to enable live sign-in and OTP.",
        ),
    )
}
