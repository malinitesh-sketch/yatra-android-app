package com.yatra.app.auth.domain.model

enum class AccountStatus(val wireValue: String, val displayLabel: String) {
    ACTIVE("active", "Active"),
    UNVERIFIED("unverified", "Verification Required"),
    SUSPENDED("suspended", "Suspended"),
    DEACTIVATED("deactivated", "Deactivated");

    companion object {
        fun fromWireValue(raw: String?): AccountStatus =
            entries.firstOrNull {
                it.wireValue.equals(raw?.trim(), ignoreCase = true) ||
                    it.name.equals(raw?.trim(), ignoreCase = true)
            } ?: UNVERIFIED
    }
}

enum class AuthMethod {
    PASSWORD,
    OTP,
}

enum class VerificationFlow {
    SIGN_UP_OTP,
    LOGIN_OTP,
    PASSWORD_RECOVERY_OTP,
}

data class UserProfile(
    val id: String,
    val fullName: String,
    val phoneNumber: String,
    val avatarUrl: String? = null,
    val accountStatus: AccountStatus = AccountStatus.ACTIVE,
    val emergencyContact: String? = null,
) {
    val initials: String
        get() = fullName
            .trim()
            .split(Regex("\\s+"))
            .filter { it.isNotBlank() }
            .take(2)
            .joinToString("") { it.first().uppercaseChar().toString() }
            .ifBlank { "YT" }
}

/**
 * Authenticated user session. [toString] deliberately redacts tokens so they cannot leak into logs.
 */
data class AuthSession(
    val userId: String,
    val accessToken: String,
    val refreshToken: String?,
    val expiresAtEpochMillis: Long,
) {
    fun isExpired(nowEpochMillis: Long = System.currentTimeMillis()): Boolean =
        accessToken.isBlank() || expiresAtEpochMillis <= nowEpochMillis

    override fun toString(): String =
        "AuthSession(userId=$userId, accessToken=<redacted>, refreshToken=${if (refreshToken.isNullOrBlank()) "<none>" else "<redacted>"}, expiresAtEpochMillis=$expiresAtEpochMillis)"
}

sealed interface AuthState {
    data object Loading : AuthState
    data object Unauthenticated : AuthState
    data class RequiresVerification(
        val phoneNumber: String,
        val flow: VerificationFlow,
        val message: String? = null,
    ) : AuthState

    data class Authenticated(
        val session: AuthSession,
        val profile: UserProfile,
    ) : AuthState

    data class Error(
        val message: String,
        val recoverable: Boolean = true,
    ) : AuthState
}

sealed interface AuthError {
    val message: String

    data class Validation(override val message: String) : AuthError
    data class InvalidCredentials(override val message: String) : AuthError
    data class InvalidOtp(override val message: String) : AuthError
    data class UserNotVerified(
        val phoneNumber: String,
        override val message: String,
    ) : AuthError

    data class SessionExpired(override val message: String) : AuthError
    data class BackendNotConfigured(override val message: String) : AuthError
    data class AccountRestricted(override val message: String) : AuthError
    data class Network(override val message: String) : AuthError
    data class Unknown(override val message: String) : AuthError
}

sealed interface AuthResult<out T> {
    data class Success<T>(val data: T) : AuthResult<T>
    data class RequiresVerification(
        val phoneNumber: String,
        val flow: VerificationFlow,
        val message: String,
    ) : AuthResult<Nothing>

    data class Failure(val error: AuthError) : AuthResult<Nothing>
}
