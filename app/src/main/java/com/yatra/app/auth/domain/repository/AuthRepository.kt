package com.yatra.app.auth.domain.repository

import com.yatra.app.auth.domain.model.AuthResult
import com.yatra.app.auth.domain.model.AuthSession
import com.yatra.app.auth.domain.model.AuthState
import com.yatra.app.auth.domain.model.UserProfile
import com.yatra.app.auth.domain.model.VerificationFlow
import kotlinx.coroutines.flow.StateFlow

interface AuthRepository {
    val authState: StateFlow<AuthState>
    val isBackendConfigured: Boolean

    suspend fun restoreSession()

    suspend fun signInWithPassword(
        phoneNumber: String,
        password: String,
    ): AuthResult<AuthSession>

    suspend fun requestLoginOtp(
        phoneNumber: String,
    ): AuthResult<Unit>

    suspend fun register(
        fullName: String,
        phoneNumber: String,
        password: String,
        avatarUri: String? = null,
    ): AuthResult<Unit>

    suspend fun verifyOtp(
        phoneNumber: String,
        otp: String,
        flow: VerificationFlow,
    ): AuthResult<AuthSession>

    suspend fun resendOtp(
        phoneNumber: String,
        flow: VerificationFlow,
    ): AuthResult<Unit>

    suspend fun requestPasswordReset(
        phoneNumber: String,
    ): AuthResult<Unit>

    suspend fun completePasswordReset(
        phoneNumber: String,
        otp: String,
        newPassword: String,
    ): AuthResult<Unit>

    suspend fun refreshUserProfile(): AuthResult<UserProfile>

    suspend fun signOut()

    suspend fun handleSessionExpired(reason: String = "Your session has expired. Please sign in again.")
}
